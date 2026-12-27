package com.hydro.salimvand.data

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.hydro.salimvand.data.local.AppDatabase
import com.hydro.salimvand.data.local.CategoryEntity
import com.hydro.salimvand.data.local.CustomerEntity
import com.hydro.salimvand.data.local.DraftInvoiceEntity
import com.hydro.salimvand.data.local.InventorySupplierEntity
import com.hydro.salimvand.data.local.ProductEntity
import com.hydro.salimvand.data.local.ProductCachePreservation
import com.hydro.salimvand.data.local.ProductLocalState
import com.hydro.salimvand.data.local.summarizeInventorySuppliers
import com.hydro.salimvand.data.local.ShelfEntity
import com.hydro.salimvand.data.local.SyncConflictEntity
import com.hydro.salimvand.data.local.SyncQueueEntity
import com.hydro.salimvand.data.local.SyncStateEntity
import com.hydro.salimvand.data.remote.ApiConfig
import com.hydro.salimvand.data.remote.ApiException
import com.hydro.salimvand.data.remote.SyncErrorRoute
import com.hydro.salimvand.data.remote.routeForApiError
import com.hydro.salimvand.data.remote.serverMessage
import com.hydro.salimvand.data.remote.ApiService
import com.hydro.salimvand.data.CartLine
import com.hydro.salimvand.data.InventorySummary
import com.hydro.salimvand.data.StockTransaction
import com.hydro.salimvand.data.PriceHistoryEntry
import com.hydro.salimvand.data.remote.BrandCreateRequest
import com.hydro.salimvand.data.remote.CategoryCreateRequest
import com.hydro.salimvand.data.remote.CategoryDto
import com.hydro.salimvand.data.remote.ChangeDto
import com.hydro.salimvand.data.remote.SupplierCreateRequest
import com.hydro.salimvand.data.remote.CustomerDto
import com.hydro.salimvand.data.remote.EntityMapper
import com.hydro.salimvand.data.remote.InventoryDto
import com.hydro.salimvand.data.remote.InvoiceOptions
import com.hydro.salimvand.data.remote.InventoryItemMapper
import com.hydro.salimvand.data.remote.InventoryItemRow
import com.hydro.salimvand.data.remote.JsonPick
import com.hydro.salimvand.data.remote.cacheItemId
import com.hydro.salimvand.data.remote.cacheProductId
import com.hydro.salimvand.data.remote.MobileProduct
import com.hydro.salimvand.data.remote.MobileProductSearchCriteria
import com.hydro.salimvand.data.remote.MobileSearchPage
import com.hydro.salimvand.data.remote.MobileSearchResponse
import com.hydro.salimvand.data.remote.OperationAck
import com.hydro.salimvand.data.remote.OperationRequest
import com.hydro.salimvand.data.remote.ProductDto
import com.hydro.salimvand.data.remote.asIntOrNull
import com.hydro.salimvand.data.remote.asLongOrNull
import com.hydro.salimvand.sync.SyncScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import com.hydro.salimvand.util.normalizeDigits
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.jsonObject
import java.util.UUID

/** خلاصهٔ کار محلی که نباید هنگام خروج یا تعویض حساب بی‌هشدار حذف شود. */
data class PendingLocalWork(
    val operations: Int = 0,
    val invoiceDrafts: Int = 0,
    val productDrafts: Int = 0,
    val pendingImages: Int = 0,
    val conflicts: Int = 0
) {
    val hasWork: Boolean
        get() = operations + invoiceDrafts + productDrafts + pendingImages + conflicts > 0
}

class AccountSwitchBlockedException(
    val pendingWork: PendingLocalWork,
    /** false یعنی پس از بازیابی/نصب قدیمی، مالک قبلی از روی دادهٔ امن قابل تشخیص نیست. */
    val previousOwnerKnown: Boolean = true
) : IllegalStateException("برای تعویض حساب، دادهٔ حل‌نشدهٔ این دستگاه باید تعیین‌تکلیف شود.")

/**
 * مغز همگام‌سازی آفلاین-اول.
 *
 * اصول رعایت‌شده از نقشهٔ راه:
 *  - هیچ عملیاتی Last-Write-Wins نیست؛ همه به‌صورت Command با operationId ثابت ثبت می‌شوند.
 *  - موجودی محلی فقط Cache است و مقدار معتبر را سرور تعیین می‌کند.
 *  - Cursor تنها پس از اعمال موفق تغییرات جلو می‌رود.
 *  - تضادها هرگز خودکار حل نمی‌شوند؛ تا تأیید سرور، محلاً resolved نمی‌شوند.
 *  - تلاش مجدد با Backoff؛ برای خطای اعتبارسنجی تلاش بی‌انتها انجام نمی‌شود.
 */
class SyncRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val api: ApiService,
    private val store: SecureStore
) {

    private val syncDao get() = db.syncDao()
    private val catalogDao get() = db.catalogDao()
    private val json get() = api.json

    /** UI، Worker و polling ممکن است هم‌زمان push را درخواست کنند؛ صف فقط یک مصرف‌کننده دارد. */
    private val pushMutex = Mutex()

    /** login/logout را با Worker سریال می‌کند تا نشست جدید صف حساب قبلی را مصرف نکند. */
    private val accountTransitionMutex = Mutex()

    /** کارهای تک‌درخواستی UI نیز با خروج/تعویض حساب سریال می‌شوند. */
    suspend fun <T> withAccountTransition(
        expectedAccountKey: String? = store.accountKey,
        action: suspend SyncRepository.() -> T
    ): T {
        accountTransitionMutex.lock()
        try {
            if (store.isLoggedIn() && store.accountKey.isNullOrBlank()) ensureAccountScope()
            check(store.isLoggedIn() && !store.accountKey.isNullOrBlank() && store.accountKey == expectedAccountKey) {
                "نشست کاربر تغییر کرده یا فعال نیست."
            }
            return action(this@SyncRepository)
        } finally {
            accountTransitionMutex.unlock()
        }
    }

    /**
     * فاز ۳: اگر سرور /operations/batch را نداشت (404)، تا پایان عمر پروسه به
     * مسیر تکی برمی‌گردیم؛ راه‌اندازی بعدی اپ دوباره batch را امتحان می‌کند.
     */
    @Volatile
    private var batchSupported = true

    // ------------------------------------------------------------------ مشاهده (برای UI)

    fun observeQueue(): Flow<List<SyncQueueEntity>> = syncDao.observeQueue()
    fun observePendingCount(): Flow<Int> = syncDao.observePendingCount()
    fun observeOpenConflicts(): Flow<List<SyncConflictEntity>> = syncDao.observeOpenConflicts()
    fun observeProducts() = catalogDao.observeProducts()
    fun observeCategories() = catalogDao.observeCategories()
    fun observeBrands() = catalogDao.observeBrands()
    fun observeSuppliers() = catalogDao.observeSuppliers()
    fun observeServerInvoices() = catalogDao.observeServerInvoices()
    fun observeShelves() = catalogDao.observeShelves()
    fun observeCustomers() = catalogDao.observeCustomers()
    fun observeDrafts() = catalogDao.observeDrafts()

    fun isLoggedIn(): Boolean = store.isLoggedIn()

    /** Snapshot هم‌زمان برای bind کردن callbackهای UI به مالک فعلی صف. */
    val accountKeySnapshot: String? get() = store.accountKey

    // ------------------------------------------------------------------ چرخهٔ کامل

    suspend fun syncOnce(expectedAccountKey: String? = store.accountKey) = accountTransitionMutex.withLock {
        if (!store.isLoggedIn()) return@withLock
        check(store.accountKey == expectedAccountKey) { "نشست کاربر تغییر کرده است؛ همگام‌سازی متوقف شد." }
        syncOnceLocked()
    }

    /** اجرای همان sync جامع برای refresh جلوی صفحه، با همان قفلِ خروج/تعویض حساب. */
    suspend fun syncForUi(
        expectedAccountKey: String? = store.accountKey,
        onSynced: (InventorySummary?) -> Unit = {}
    ): InventorySummary? = accountTransitionMutex.withLock {
        check(store.isLoggedIn() && store.accountKey == expectedAccountKey) {
            "نشست کاربر تغییر کرده یا فعال نیست."
        }
        syncOnceLocked()
        val summary = fetchInventorySummary()
        onSynced(summary)
        summary
    }

    private suspend fun syncOnceLocked() = measureSyncStage("syncOnce") {
        // هویت legacy قبل از registration/status/صف باید تعیین تکلیف شود؛ در غیر این
        // صورت ممکن است عملیات حساب قبلی با token حساب تازه ارسال شود.
        ensureAccountScope()
        measureSyncStage("register") { registerDeviceIfNeeded() }
        measureSyncStage("recover") { recoverStuckOperations() }
        // bootstrap در نخستین اجرا (یا force) تنها اسنپ‌شات کامل موجودی را می‌گیرد.
        // در سینک عادی، pull دلتا موجودی و قیمت را به‌روز نگه می‌دارد و نباید دوباره
        // کل /inventory/items دانلود شود.
        measureSyncStage("bootstrap") { bootstrapIfNeeded() }
        measureSyncStage("pull-1") { pull() }
        // بعد از pull اول فقط دو زنجیرهٔ مستقل موازی می‌شوند؛ هیچ pull کرسوری داخلشان نیست.
        // قفل accountTransitionMutex همچنان در syncOnceLocked نگه داشته می‌شود.
        runIndependentSyncChains(
            first = {
                measureSyncStage("push") { pushPending() }
                measureSyncStage("upload-images") { runCatchingSync { uploadPendingImages() } }
                Unit
            },
            second = {
                // syncInvoices در این زنجیره pull داخلی ندارد؛ صفحات cursor قبلاً ترتیبی اعمال شده‌اند.
                measureSyncStage("invoices") { syncInvoices(pullBeforeRefresh = false) }
                measureSyncStage("conflicts") { refreshConflicts() }
                Unit
            },
            onError = { chain, error ->
                Log.w(TAG, "زنجیرهٔ مستقل $chain ناموفق بود: ${safeErrorLabel(error)}")
            }
        )
        measureSyncStage("pull-2") { pull() }
        measureSyncStage("reconcile") { reconcilePending() }
    }

    /**
     * همگام‌سازی سبکِ رِیل‌تایم (برای polling جلوی صفحه).
     * هر مرحله بهترین تلاش است تا خطای یکی، بقیه را متوقف نکند؛
     * این‌گونه تغییرِ پنل وب روی گوشی و تغییر گوشی روی پنل دیده می‌شود.
     */
    suspend fun syncRealtime() = accountTransitionMutex.withLock {
        if (!store.isLoggedIn()) return@withLock
        if (store.accountKey.isNullOrBlank()) ensureAccountScope()
        if (!store.isLoggedIn() || store.accountKey.isNullOrBlank()) return@withLock
        measureSyncStage("realtime") {
            // delta pull، آزادسازی عملیات stuck، push و آپلود تصویر. recovery فقط
            // وقتی stuck وجود داشته باشد شبکه می‌زند؛ در حالت عادی یک query محلی است.
            measureSyncStage("pull") { runCatchingSync { pull(maxPages = 3) } }
            measureSyncStage("recover") { runCatchingSync { recoverStuckOperations() } }
            measureSyncStage("push") { runCatchingSync { pushPending() } }
            measureSyncStage("upload-images") { runCatchingSync { uploadPendingImages() } }
            Unit
        }
    }

    /** ورود امنِ چندحسابی: عملیات حساب قبلی هرگز با token حساب جدید ارسال نمی‌شود. */
    suspend fun login(username: String, password: String): Boolean = accountTransitionMutex.withLock {
        SyncScheduler.cancelForAccountChange(context)
        api.login(username, password)

        // پروفایل بهترین مرجع برای شناسهٔ پایدار است؛ اگر endpoint قدیمی باشد، نام
        // کاربریِ واردشده fallback می‌شود و رمز هرگز ذخیره نمی‌شود.
        val me = try {
            api.me()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "دریافت پروفایل انجام نشد: ${safeErrorLabel(e)}")
            null
        }
        val nextUsername = me?.username?.trim()?.takeIf { it.isNotBlank() } ?: username.trim()
        val previousKey = store.accountKey
        val previousUsername = store.savedUsername.orEmpty()
        val hasLegacyCache = syncDao.state(KEY_BOOTSTRAP) != null
        val pendingBeforeLogin = pendingLocalWork()
        val hasLocalData = hasLegacyCache || pendingBeforeLogin.hasWork || hasAnyLocalData()
        val unknownOwner = AccountScope.isOwnerUnknown(previousKey, previousUsername, hasLocalData)
        val changedAccount = AccountScope.isDifferent(
            previousKey = previousKey,
            previousUsername = previousUsername,
            nextUserId = me?.id.orEmpty(),
            nextUsername = nextUsername
        ) || unknownOwner

        if (changedAccount) {
            val pending = pendingBeforeLogin
            if (pending.hasWork) {
                // نشست حساب جدید را تا حد ممکن revoke می‌کنیم؛ accountKey/DB قبلی
                // حفظ می‌ماند تا کاربر بتواند با حساب مالک دوباره وارد شود.
                runCatchingSync { api.logout() }
                store.clearSession()
                throw AccountSwitchBlockedException(pending, previousOwnerKnown = !unknownOwner)
            }
            try {
                db.clearAllTables()
                store.clearAccountIdentity()
            } catch (e: Exception) {
                store.clearSession()
                throw e
            }
        }

        store.accountKey = AccountScope.key(me?.id.orEmpty(), nextUsername)
        store.savedUsername = username.trim()
        me?.let { profile ->
            if (profile.displayName.isNotBlank()) store.userName = profile.displayName
            if (profile.role.isNotBlank()) store.userRole = profile.role
        }
        registerDeviceIfNeeded()
        SyncScheduler.enqueuePeriodic(context)
        changedAccount
    }

    /** فقط کارهای واقعاً محلی و حل‌نشده؛ دادهٔ cache قابل‌بازیابی در این شمارش نیست. */
    suspend fun pendingLocalWork(): PendingLocalWork = PendingLocalWork(
        operations = syncDao.outstandingOperationCount(),
        invoiceDrafts = catalogDao.outstandingDraftInvoiceCount(),
        productDrafts = catalogDao.pendingProductDraftCount(),
        pendingImages = catalogDao.pendingImageCount(),
        conflicts = syncDao.outstandingConflictCount()
    )

    private suspend fun hasAnyLocalData(): Boolean =
        syncDao.localSyncDataCount() + catalogDao.localAccountDataCount() > 0

    private fun safeErrorLabel(error: Throwable): String =
        if (error is ApiException) "HTTP ${error.statusCode}" else error.javaClass.simpleName

    private suspend fun <T> measureSyncStage(
        name: String,
        block: suspend SyncMetrics.() -> T
    ): T = SyncMetrics.track(
        stage = name,
        onComplete = { metric ->
            Log.i(
                TAG,
                "SyncStage ${metric.stage} duration=${metric.durationMs}ms " +
                    "rows=${metric.rows} bytes=${metric.bytes} requests=${metric.requests}"
            )
        },
        block = block
    )

    /** جلوگیری از تکرار لاگ خلاصهٔ شمارشیِ bootstrap در همین نمونهٔ repository. */
    private var sampleLogged = false

    /** آیا تاکنون بوت‌استرپ موفق داشته‌ایم؟ */
    suspend fun hasBootstrapped(): Boolean = syncDao.state(KEY_BOOTSTRAP) != null

    suspend fun registerDeviceIfNeeded() {
        if (store.deviceRegistered) return
        try {
            api.registerDevice("Android Admin")
            store.deviceRegistered = true
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "ثبت دستگاه انجام نشد" + ": ${safeErrorLabel(e)}")
        }
    }

    // ------------------------------------------------------------------ بوت‌استرپ و Pull

    /** نصب‌های قدیمی را با auth/me به هویت حساب فعلی متصل می‌کند. */
    private suspend fun ensureAccountScope() {
        if (!store.isLoggedIn() || !store.accountKey.isNullOrBlank()) return
        val profile = try {
            api.me()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            // قطع موقت شبکه مانع استفاده از cache همان نشست نمی‌شود؛ ورودهای جدید
            // همچنان در login() به‌صورت سخت‌گیرانه بررسی می‌شوند.
            return
        }
        val username = profile.username.trim().ifBlank { store.savedUsername.orEmpty().trim() }
        val previousUsername = store.savedUsername.orEmpty()
        val hasLegacyCache = syncDao.state(KEY_BOOTSTRAP) != null
        val pendingBeforeScope = pendingLocalWork()
        val hasLocalData = hasLegacyCache || pendingBeforeScope.hasWork || hasAnyLocalData()
        val unknownOwner = AccountScope.isOwnerUnknown(store.accountKey, previousUsername, hasLocalData)
        val changedAccount = if (previousUsername.isNotBlank() && username.isNotBlank()) {
            AccountScope.normalizeUsername(previousUsername) != AccountScope.normalizeUsername(username)
        } else {
            hasLegacyCache || pendingBeforeScope.hasWork || unknownOwner
        }
        if (changedAccount) {
            val pending = pendingBeforeScope
            if (pending.hasWork) {
                runCatchingSync { api.logout() }
                store.clearSession()
                throw AccountSwitchBlockedException(pending, previousOwnerKnown = !unknownOwner)
            }
            try {
                db.clearAllTables()
            } catch (e: Exception) {
                store.clearSession()
                throw e
            }
        }
        store.accountKey = AccountScope.key(profile.id, username)
        if (profile.displayName.isNotBlank()) store.userName = profile.displayName
        if (profile.role.isNotBlank()) store.userRole = profile.role
    }

    suspend fun bootstrapIfNeeded(force: Boolean = false) {
        ensureAccountScope()
        check(store.isLoggedIn() && !store.accountKey.isNullOrBlank()) {
            "هویت حساب هنوز قابل‌تأیید نیست؛ همگام‌سازی برای جلوگیری از ارسال صف متوقف شد."
        }
        // نسخهٔ اول برنامه این تاریخ را در cache نداشت. یک bootstrap کم‌هزینه پس
        // از ارتقا لازم است تا badgeهای کالاهای قدیمی هم تاریخ شمسی سرور بگیرند.
        val alreadyBootstrapped = syncDao.state(KEY_BOOTSTRAP) != null
        val hasPriceDates = syncDao.state(KEY_PRICE_DATE_BOOTSTRAP) != null
        val hasSupplierBootstrap = syncDao.state(KEY_SUPPLIER_BOOTSTRAP) != null
        if (!force && alreadyBootstrapped && hasPriceDates && hasSupplierBootstrap) {
            // نصب‌های قدیمی‌تر چیدمان قفسه‌ها را نداشتند؛ به‌جای اسنپ‌شات کامل، فقط
            // فهرست مکان‌ها را سبک می‌گیریم (قفسهٔ تازه از sync-change نمی‌آید).
            syncShelfLayoutIfNeeded()
            return
        }
        Log.i(TAG, "در حال دریافت bootstrap از سرور…")
        val data = try {
            measureSyncStage("bootstrap-payload") { api.bootstrap() }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "bootstrap ناموفق بود" + ": ${safeErrorLabel(e)}")
            throw e
        }
        db.withTransaction {
            data.suppliers?.let { applySuppliers(it) }
            applyProducts(data.products, data.inventory, data.locations)
            applyCategories(data.categories)
            applyBrands(data.brands)
            applyShelves(data.locations)
            applyCustomers(data.customers)
            syncDao.upsertState(SyncStateEntity(KEY_CURSOR, data.cursor))
            syncDao.upsertState(SyncStateEntity(KEY_BOOTSTRAP, System.currentTimeMillis().toString()))
            syncDao.upsertState(SyncStateEntity(KEY_PRICE_DATE_BOOTSTRAP, "1"))
            syncDao.upsertState(SyncStateEntity(KEY_SUPPLIER_BOOTSTRAP, "1"))
        }
        Log.i(TAG, "bootstrap کامل شد: products=${data.products.size} inventory=${data.inventory.size} customers=${data.customers.size}")
        syncShelfLayoutIfNeeded()
        // bootstrap پایهٔ محصولات/موجودی را می‌دهد، اما /inventory/items روابط غنی
        // محصول، برند و مکان را هم دارد. به همین دلیل این تنها traversal صفحه‌بندی‌شدهٔ
        // کامل در مسیر syncOnce است؛ caller پس از آن فقط pull دلتا می‌کند و syncInventory()
        // دیگری ندارد. دو payload جدا لاگ می‌شوند تا حجم و نیاز فیلدهای غنی قابل مقایسه باشد.
        // حذف این فراخوانی بدون logcat واقعی اولین bootstrap و parity فیلدها انجام نمی‌شود؛
        // جزئیات و قالب اندازه‌گیری در docs/sync-bootstrap-audit.md ثبت شده است.
        measureSyncStage("inventory-payload") { syncInventory() }
    }

    /**
     * دریافت ردیف‌های موجودی از GET /inventory/items — منبع اصلی دادهٔ تب محصولات
     * برای نقش‌های warehouse/accountant.
     *
     * هر ردیف شامل اطلاعات محصول، دسته، برند، بارکد، تعداد، قیمت خرید، قیمت فروش،
     * مکان و قفسه است. مبالغ ریال‌اند و دقیق (ریال) در کش نگه داشته می‌شوند.
     *
     * برای نقش seller که دسترسی /inventory/items ندارد، این متد به
     * syncInventoryFromInvoiceOptions() fallback می‌کند تا کاتالوگ فروشنده
     * همچنان از GET /invoices/options پر شود.
     */
    suspend fun syncInventory(): Boolean {
        val fromInventory = fetchInventoryItems(emptyMap())
        if (fromInventory) return true
        Log.i(TAG, "دسترسی به /inventory/items مقدور نبود؛ کاتالوگ از /invoices/options پر می‌شود")
        return syncInventoryFromInvoiceOptions()
    }

    /**
     * دریافت موجودی با فیلتر سروری (قرارداد 5d71ef4 §۶):
     * q (جست‌وجو)، brandId، locationId، status=low|out.
     * نتیجه فقط Upsert می‌شود (کشِ بقیه دست نمی‌خورد) و تعداد ردیف‌ها برمی‌گردد.
     */
    suspend fun fetchInventoryItems(query: Map<String, String>): Boolean {
        if (!store.isLoggedIn()) return false
        val isFullSnapshot = query.isEmpty()
        val snapshotIds = InventoryRowIds()
        // جست‌وجوی سروری برای نقش seller که /inventory/items را نمی‌بیند روی
        // کش محلی انجام می‌شود (loadInvoiceOptions و bootstrap قبلاً آن را پر کرده‌اند).
        return try {
            api.inventoryItems(query) { rows ->
                // هر صفحه جدا و بدون markServerProductsMissing upsert می‌شود.
                // شناسه‌ها برای finalize بعد از آخرین صفحه نگه داشته می‌شوند.
                snapshotIds.add(upsertFetchedInventory(rows))
            }
            // اگر هر صفحه خطا بدهد، کنترل به catch می‌رود و markComplete اجرا نمی‌شود.
            snapshotIds.markComplete()
            if (isFullSnapshot && snapshotIds.canFinalizeSnapshot()) {
                // این خط فقط بعد از اتمام موفق همهٔ صفحات و با شناسهٔ معتبر اجرا می‌شود؛
                // در خطای میانی یا data:[] هیچ محصولی نرم‌حذف نمی‌شود.
                finalizeInventorySnapshot(snapshotIds, System.currentTimeMillis())
            } else if (isFullSnapshot) {
                Log.w(TAG, "snapshot موجودی خالی یا بدون شناسه بود؛ finalize انجام نشد")
            }
            true
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: ApiException) {
            if (e.statusCode == 403) {
                if (isFullSnapshot) {
                    Log.i(TAG, "دسترسی به /inventory/items (403)؛ کاتالوگ از /invoices/options پر می‌شود")
                    syncInventoryFromInvoiceOptions()
                } else {
                    Log.i(TAG, "جست‌وجوی سروری برای نقش seller مقدور نیست؛ از نتیجهٔ محلی استفاده می‌شود")
                    true
                }
            } else {
                Log.w(TAG, "دریافت ردیف‌های موجودی ناموفق بود" + ": ${safeErrorLabel(e)}")
                false
            }
        } catch (e: Exception) {
            Log.w(TAG, "دریافت ردیف‌های موجودی ناموفق بود" + ": ${safeErrorLabel(e)}")
            false
        }
    }

    private suspend fun markServerProductsMissing(ids: InventoryRowIds, deletedAt: Long) {
        val missingIds = ids.missingProductIds(catalogDao.activeServerProductIds())
        // Avoid SQLite's bind-parameter limit for large product catalogs.
        missingIds.chunked(500).forEach { catalogDao.softDeleteServerProducts(it, deletedAt) }
    }

    private suspend fun upsertFetchedInventory(
        rows: List<InventoryItemRow>
    ): InventoryRowIds {
        val locationNames = buildLocationNames()
        val supplierNames = catalogDao.suppliersOnce().associate { it.id to it.name }
        val initialAssignments = catalogDao.inventorySuppliersOnce()
        val assignmentsByItem = initialAssignments.associateBy { it.itemId }.toMutableMap()
        val assignmentsByProduct = initialAssignments.groupBy { it.productId }
            .mapValues { (_, assignments) -> assignments.toMutableList() }
            .toMutableMap()
        val productIds = rows.mapNotNull { it.cacheProductId() }.distinct()
        // یک batch کامل برای حفظ inventory و projectionهای سبک برای state محلی؛
        // هیچ queryای داخل حلقهٔ ردیف‌ها وجود ندارد.
        val cachedById = loadProductsById(productIds)
        val preservationById = cachedById.mapValues { (_, product) ->
            ProductCachePreservation(
                id = product.id,
                pendingImagePath = product.pendingImagePath,
                priceUpdatedAtJalali = product.priceUpdatedAtJalali
            )
        }
        val localStateById = cachedById.mapValues { (_, product) ->
            ProductLocalState(
                id = product.id,
                pendingOperationId = product.pendingOperationId,
                supplierId = product.supplierId,
                supplierName = product.supplierName,
                unit = product.unit,
                isLocalDraft = product.isLocalDraft
            )
        }.toMutableMap()
        val now = System.currentTimeMillis()
        val mapped = rows.mapNotNull { raw ->
            InventoryItemMapper.product(raw, locationNames = locationNames, now = now)
                .takeIf { it.id.isNotBlank() }
                ?.let { raw to it }
        }
        val ids = InventoryRowIds(
            // شناسهٔ خام ردیف حتی اگر mapping نامعتبر باشد هم از finalize حذف نمی‌شود.
            productIds = rows.mapNotNullTo(mutableSetOf()) { it.cacheProductId() },
            itemIds = rows.mapNotNullTo(mutableSetOf()) { it.cacheItemId() },
            rowCount = rows.size
        )
        db.withTransaction {
            val changedAssignments = mutableMapOf<String, InventorySupplierEntity>()
            val productsNeedingSupplierSummary = linkedSetOf<String>()
            // supplier explicit در پاسخ‌های قدیم را در حافظه اعمال می‌کنیم تا summary
            // همهٔ ردیف‌های همین صفحه با assignment تازه محاسبه شود.
            mapped.forEach { (_, remote) ->
                if (remote.itemId.isNotBlank() && remote.supplierId.isNotBlank()) {
                    val previous = assignmentsByItem[remote.itemId]
                    if (previous != null && previous.productId != remote.id) {
                        productsNeedingSupplierSummary += previous.productId
                    }
                    productsNeedingSupplierSummary += remote.id
                    val assignment = InventorySupplierEntity(
                        itemId = remote.itemId,
                        productId = remote.id,
                        supplierId = remote.supplierId,
                        supplierName = remote.supplierName.ifBlank {
                            supplierNames[remote.supplierId].orEmpty()
                        }.ifBlank { previous?.supplierName.orEmpty() }
                    )
                    previous?.let { old ->
                        assignmentsByProduct[old.productId]?.removeAll { it.itemId == remote.itemId }
                    }
                    assignmentsByItem[remote.itemId] = assignment
                    assignmentsByProduct.getOrPut(remote.id) { mutableListOf() }.apply {
                        removeAll { it.itemId == remote.itemId }
                        add(assignment)
                    }
                    changedAssignments[remote.itemId] = assignment
                }
            }
            val workingByProduct = cachedById.toMutableMap()
            val entities = mapped.map { (raw, remote) ->
                val localState = localStateById[remote.id]
                val productAssignments = assignmentsByProduct[remote.id].orEmpty()
                val supplier = InventoryItemMapper.resolveSupplier(
                    remote = remote,
                    localState = localState,
                    assignments = productAssignments,
                    supplierNames = supplierNames
                )
                val merged = InventoryItemMapper.mergeCacheState(
                    remote = remote,
                    preservation = preservationById[remote.id],
                    localState = localState,
                    supplier = supplier,
                    cached = workingByProduct[remote.id],
                    raw = raw
                )
                val result = if (productAssignments.isEmpty()) merged else {
                    val summary = summarizeInventorySuppliers(productAssignments)
                    merged.copy(supplierId = summary.supplierId, supplierName = summary.supplierName)
                }
                workingByProduct[remote.id] = result
                localStateById[remote.id] = ProductLocalState(
                    id = result.id,
                    pendingOperationId = result.pendingOperationId,
                    supplierId = result.supplierId,
                    supplierName = result.supplierName,
                    unit = result.unit,
                    isLocalDraft = result.isLocalDraft
                )
                result
            }
            // چند قلم برای یک محصول، آخرین merge را به‌عنوان یک row upsert می‌کنیم.
            val entitiesById = entities.associateBy { it.id }.toMutableMap()
            // اگر assignment از محصول قدیمی به محصول تازه منتقل شده باشد، محصول
            // قدیمی هم summary را از دست می‌دهد؛ حتی اگر ردیف تازه‌ای نداشته باشد.
            val missingSummaryProducts = productsNeedingSupplierSummary
                .filter { it !in workingByProduct }
            workingByProduct.putAll(loadProductsById(missingSummaryProducts))
            productsNeedingSupplierSummary.forEach { productId ->
                val product = workingByProduct[productId] ?: return@forEach
                val summary = summarizeInventorySuppliers(assignmentsByProduct[productId].orEmpty())
                val updated = product.copy(
                    supplierId = summary.supplierId,
                    supplierName = summary.supplierName
                )
                workingByProduct[productId] = updated
                entitiesById[productId] = updated
            }
            if (entitiesById.isNotEmpty()) {
                catalogDao.upsertProducts(entitiesById.values.toList())
            }
            changedAssignments.values.toList().chunked(500).forEach {
                catalogDao.upsertInventorySuppliers(it)
            }
        }
        // finalize فقط توسط fetchInventoryItems و بعد از اتمام موفق کل cursor انجام می‌شود.
        if (!sampleLogged && mapped.isNotEmpty()) {
            sampleLogged = true
            if (com.hydro.salimvand.BuildConfig.DEBUG) {
                Log.d(TAG, "دریافت موجودی انجام شد؛ rows=${rows.size} (بدون ثبت مقادیر ردیف‌ها)")
            }
        }
        return ids
    }

    /** حذف نرم و بازسازی supplier فقط با snapshot واقعاً کامل و یکپارچه. */
    private suspend fun finalizeInventorySnapshot(ids: InventoryRowIds, deletedAt: Long) {
        if (!ids.canFinalizeSnapshot()) {
            Log.w(TAG, "شناسهٔ snapshot موجودی کافی نیست؛ soft-delete انجام نشد")
            return
        }
        db.withTransaction {
            markServerProductsMissing(ids, deletedAt)
            if (ids.itemIds.isNotEmpty()) {
                reconcileInventorySuppliersByItemIds(ids.itemIds.toList())
            }
        }
    }

    /**
     * پر کردن کاتالوگ فروشنده از GET /invoices/options (برای نقش seller که به
     * /inventory/items دسترسی ندارد). این endpoint فقط اقلام قابل فروش فعال را
     * برمی‌گرداند و فیلدهای کم‌حجم دارد — برای صدور فاکتور و نمایش لیست محصولات
     * کافی است. فیلدهای غایب (مثل خرید قیمت یا partNumber) روی cache محلی با مقدار
     * قبلی خود حفظ می‌شوند تا از فروشنده هیچ اطلاعاتی پاک نشود.
     */
    suspend fun syncInventoryFromInvoiceOptions(): Boolean {
        if (!store.isLoggedIn()) return false
        return try {
            val options = api.invoiceOptions()
            applyInvoiceOptionsCatalog(options.items)
            true
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "دریافت کاتالوگ از /invoices/options ناموفق بود" + ": ${safeErrorLabel(e)}")
            false
        }
    }

    private suspend fun applyInvoiceOptionsCatalog(items: List<JsonObject>) {
        if (items.isEmpty()) return
        val locationNames = buildLocationNames()
        val now = System.currentTimeMillis()
        val rows = items.mapNotNull { raw ->
            val itemId = JsonPick.text(raw, "id", "_id").orEmpty()
            if (itemId.isBlank()) null else raw to itemId
        }
        val productIds = rows.map { (raw, itemId) ->
            val product = raw["product"] as? JsonObject
            product?.let { JsonPick.text(it, "id", "_id") }.orEmpty()
                .ifBlank { "sale-$itemId" }
        }.distinct()
        db.withTransaction {
            val workingByProduct = loadProductsById(productIds).toMutableMap()
            val updatedProducts = mutableMapOf<String, ProductEntity>()
            for ((raw, itemId) in rows) {
                val product = raw["product"] as? JsonObject
                val brand = raw["brand"] as? JsonObject
                val location = raw["location"] as? JsonObject
                val productId = product?.let { JsonPick.text(it, "id", "_id") }.orEmpty()
                    .ifBlank { "sale-$itemId" }
                val name = product?.let { JsonPick.text(it, "name", "title") }.orEmpty()
                val code = product?.let { JsonPick.text(it, "code") }.orEmpty()
                val imageUrl = product?.let { JsonPick.text(it, "imageUrl", "image") }.orEmpty()
                val thumbUrl = product?.let { JsonPick.text(it, "thumbUrl", "thumb_url") }.orEmpty()
                val brandName = brand?.let { JsonPick.text(it, "name") }.orEmpty()
                val shelfName = location?.let { JsonPick.text(it, "name") }
                    ?: location?.let { JsonPick.text(it, "code") }.orEmpty()
                val locationId = location?.let { JsonPick.text(it, "id") }.orEmpty()
                val stock = JsonPick.count(raw, "quantity", "qty") ?: 0
                val sellPrice = JsonPick.number(raw, "salePrice", "price") ?: 0L
                val barcode = JsonPick.text(raw, "barcode").orEmpty()
                val existing = workingByProduct[productId]
                val entity = ProductEntity(
                    id = productId,
                    name = name.ifBlank { existing?.name ?: "" },
                    code = code.ifBlank { existing?.code ?: "" },
                    partNumber = existing?.partNumber ?: "",
                    barcode = barcode.ifBlank { existing?.barcode ?: "" },
                    categoryId = existing?.categoryId ?: "",
                    brand = brandName.ifBlank { existing?.brand ?: "" },
                    supplierId = existing?.supplierId ?: "",
                    supplierName = existing?.supplierName ?: "",
                    shelf = shelfName.ifBlank { locationNames[locationId] ?: existing?.shelf ?: "" },
                    warehouse = existing?.warehouse ?: "",
                    // invoice options سبد ندارد؛ آدرس قفسه/سبدِ cache نباید پاک شود
                    basket = existing?.basket ?: "",
                    basketId = existing?.basketId ?: "",
                    buyPrice = existing?.buyPrice ?: 0L,
                    sellPrice = if (sellPrice > 0) sellPrice else existing?.sellPrice ?: 0L,
                    priceUpdatedAtJalali = existing?.priceUpdatedAtJalali ?: "",
                    stock = stock,
                    minStock = existing?.minStock ?: 0,
                    unit = existing?.unit ?: "عدد",
                    status = "active",
                    itemId = itemId,
                    locationId = locationId.ifBlank { existing?.locationId ?: "" },
                    imageUrl = imageUrl.ifBlank { existing?.imageUrl ?: "" },
                    // thumb خالی را با همان قاعدهٔ سرور از imageUrl می‌سازیم.
                    thumbUrl = thumbUrl
                        .ifBlank { existing?.thumbUrl ?: "" }
                        .ifBlank { EntityMapper.thumbFromImageUrl(imageUrl.ifBlank { existing?.imageUrl ?: "" }) },
                    pendingImagePath = existing?.pendingImagePath ?: "",
                    description = existing?.description ?: "",
                    updatedAt = now,
                    deletedAt = null,
                    isLocalDraft = existing?.isLocalDraft ?: false,
                    pendingOperationId = existing?.pendingOperationId
                )
                workingByProduct[productId] = entity
                updatedProducts[productId] = entity
            }
            updatedProducts.values.toList().chunked(500).forEach { catalogDao.upsertProducts(it) }
        }
    }

    /**
     * دادهٔ سرور authoritative است، جز فایل تصویرِ دستگاه و تاریخ شمسی price badge.
     * GET /inventory/items تاریخ ISO خام دارد اما date Jalali را ندارد؛ پس مقدار
     * cache فقط با sync payloadی که آن کلید را دارد بازنویسی می‌شود.
     */
    private suspend fun preservePendingImage(remote: ProductEntity): ProductEntity {
        val current = catalogDao.product(remote.id) ?: return remote
        return remote.copy(
            pendingImagePath = current.pendingImagePath,
            priceUpdatedAtJalali = remote.priceUpdatedAtJalali.ifBlank { current.priceUpdatedAtJalali },
            pendingOperationId = current.pendingOperationId,
            isLocalDraft = current.isLocalDraft
        )
    }

    /** نسخهٔ batchِ preservation برای bootstrap؛ هیچ queryای به ازای هر محصول نیست. */
    private suspend fun preservePendingImages(remotes: List<ProductEntity>): List<ProductEntity> {
        val currentById = loadProductsById(remotes.map { it.id })
        return remotes.map { remote ->
            val current = currentById[remote.id]
            if (current == null) remote else remote.copy(
                pendingImagePath = current.pendingImagePath,
                priceUpdatedAtJalali = remote.priceUpdatedAtJalali.ifBlank { current.priceUpdatedAtJalali },
                pendingOperationId = current.pendingOperationId,
                isLocalDraft = current.isLocalDraft
            )
        }
    }

    private suspend fun loadProductsById(productIds: List<String>): Map<String, ProductEntity> {
        val ids = productIds.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return emptyMap()
        return ids.chunked(500)
            .flatMap { catalogDao.productsByIds(it) }
            .associateBy { it.id }
    }

    private suspend fun loadInventorySuppliersByProductIds(
        productIds: List<String>
    ): List<InventorySupplierEntity> {
        val ids = productIds.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return emptyList()
        return ids.chunked(500).flatMap { catalogDao.inventorySuppliersForProducts(it) }
    }

    /** نامِ خوانای مکان‌ها بر اساس شناسه یا کد (برای نمایش قفسه روی کارت محصول) */
    private suspend fun buildLocationNames(): Map<String, String> {
        val map = mutableMapOf<String, String>()
        catalogDao.shelvesOnce().forEach { shelf ->
            val label = shelf.name.ifBlank { shelf.code }
            if (label.isBlank()) return@forEach
            if (shelf.id.isNotBlank()) map[shelf.id] = label
            if (shelf.code.isNotBlank()) map[shelf.code] = label
        }
        return map
    }

    /**
     * ارسال فوری عملیات‌های آماده و سپس دریافت موجودیِ به‌روز از سرور.
     *
     * این متد برای رفتارِ رِیل‌تایم است: هم عملیاتِ ثبت‌شده را بی‌درنگ
     * می‌فرستد و هم مقدار قطعی موجودی را از سرور می‌گیرد. خطاها به عهدهٔ
     * فراخوان است (در لاگ ثبت می‌شود و صف عملیات دست‌نخورده می‌ماند).
     */
    suspend fun pushNow(expectedAccountKey: String? = store.accountKey) = accountTransitionMutex.withLock {
        if (!store.isLoggedIn()) return@withLock
        if (store.accountKey.isNullOrBlank()) ensureAccountScope()
        if (!store.isLoggedIn() || store.accountKey.isNullOrBlank() || store.accountKey != expectedAccountKey) {
            return@withLock
        }
        recoverStuckOperations()
        pushPending()
        runCatchingSync { uploadPendingImages() }
        // قیمتِ تأییدشده و تاریخ مؤثر آن در sync change می‌آید؛ همین pull دلتا بعد
        // از ارسال badge را تازه می‌کند و نباید با syncInventory() اسنپ‌شات کامل دوم بسازد.
        runCatchingSync { pull(maxPages = 3) }
        // pull بالا cursor را جلو برده است؛ syncInvoices دوباره همان delta را نگیرد.
        runCatchingSync { syncInvoices(pullBeforeRefresh = false) }
    }

    /**
     * به‌روزرسانی فاکتورهای صادرشده.
     *
     * کانال اصلی sync/pull تغییرات افزایشی (incremental) را می‌آورد و به‌روزرسانی‌های
     * زنده (وضعیت پرداخت، مرجوعی،…) را push می‌کند. از آن‌جا که در نخستین اجرا
     * (یا پس از مدت‌ها بی‌استفاده بودن) ممکن است cursor لزوماً تمام فاکتورهای
     * اخیر را نداشته باشد، یک GET سبک از صفحهٔ اول لیست سرور (حداکثر ۲۰۰ فاکتور)
     * هم کشیده می‌شود تا فهرست «فاکتورها» خالی به‌نظر نرسد.
     *
     * قرارداد جدید سرور: GET /invoices خلاصه و paginated است (itemCount / returnedTotal /
     * netTotal) و items/returns را نمی‌دهد — این همان چیزی است که لیست نیاز دارد.
     * جزئیات کامل (آیتم‌ها، مرجوعی‌ها) در صورت باز کردن شیت از GET /invoices/:id کشیده می‌شود.
     */
    suspend fun syncInvoices(pullBeforeRefresh: Boolean = true): Boolean {
        if (!store.isLoggedIn()) return false
        var ok = true
        // فراخوان‌های جامع معمولاً pull را قبل از این متد انجام داده‌اند. در آن مسیر
        // pullBeforeRefresh=false می‌گیرد تا cursor هم‌زمان یا دو بار جلو نرود.
        if (pullBeforeRefresh) {
            runCatchingSync { pull(maxPages = 3) }
                .onFailure {
                    Log.w(TAG, "pull برای به‌روزرسانی فاکتورها ناموفق بود: ${safeErrorLabel(it)}")
                    ok = false
                }
        }
        // بعد لیست خلاصهٔ اخیر را می‌کشیم تا از وجود حداقل ۲۰۰ فاکتور اخیر در cache مطمئن شویم
        try {
            val rows = api.invoices(mapOf("limit" to "200"))
            val now = System.currentTimeMillis()
            val entities = rows.map { EntityMapper.serverInvoice(it, now) }
                .filter { it.id.isNotBlank() }
            if (entities.isNotEmpty()) {
                db.withTransaction {
                    // ردیف‌های خلاصهٔ سرور نباید cache کامل (با آیتم/مرجوعی) را که از pull یا
                    // از GET /invoices/:id آمده‌اند پاک کنند. preserveInvoiceReturns برای
                    // تک‌رکود pull وجود دارد؛ اینجا هم برای لیست همان منطق را اعمال می‌کنیم.
                    val merged = entities.map { remote ->
                        preserveInvoiceReturns(remote,
                            // یک payload ساختگی که می‌گوید دادهٔ returns/items نداریم
                            buildJsonObject { put("itemCount", remote.itemCount) }
                        )
                    }
                    catalogDao.upsertServerInvoices(merged)
                }
                Log.i(TAG, "لیست فاکتورها به‌روز شد: ${entities.size} فاکتور از سرور دریافت شد")
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "دریافت لیست خلاصه فاکتورها ناموفق بود" + ": ${safeErrorLabel(e)}")
            ok = false
        }
        return ok
    }

    suspend fun pull(maxPages: Int = 20) {
        var pages = 0
        while (pages < maxPages) {
            val cursor = syncDao.state(KEY_CURSOR)?.stateValue ?: "0"
            val data = try {
                api.pull(cursor)
            } catch (e: Exception) {
                Log.e(TAG, "pull در صفحهٔ $pages ناموفق بود" + ": ${safeErrorLabel(e)}")
                throw e
            }
            // Backend فعلی supplier را به‌شکل invalidation-only می‌فرستد؛ snapshot را
            // پیش از تراکنش DB می‌گیریم تا نام‌ها به‌روز شوند و خطای شبکه cursor را جلو نبرد.
            val supplierSnapshot = if (data.changes.any { it.invalidatesSupplierSnapshot() }) {
                try {
                    refreshSupplierSnapshot()
                } catch (e: Exception) {
                    Log.w(TAG, "به‌روزرسانی تأمین‌کنندگان ناموفق بود؛ cursor جلو نمی‌رود: ${safeErrorLabel(e)}")
                    throw e
                }
            } else null

            // Cursor فقط بعد از اعمال موفق تغییرات و snapshotهای لازم جلو می‌رود.
            db.withTransaction {
                applyChanges(data.changes)
                supplierSnapshot?.let { applySuppliers(it) }
                syncDao.upsertState(SyncStateEntity(KEY_CURSOR, data.cursor))
            }
            pages++
            if (pages % 5 == 0) {
                Log.i(TAG, "pull صفحه $pages انجام شد hasMore=${data.hasMore} changes=${data.changes.size}")
            }
            if (!data.hasMore || data.changes.isEmpty()) break
        }
    }

    private fun ChangeDto.invalidatesSupplierSnapshot(): Boolean =
        (entityType.equals("supplier", ignoreCase = true) ||
            entityType.equals("suppliers", ignoreCase = true)) && payload !is JsonObject

    private suspend fun refreshSupplierSnapshot(): List<JsonElement> = try {
        api.suppliers()
    } catch (e: ApiException) {
        if (e.statusCode == 403 || e.statusCode == 404) {
            // Some roles cannot call /suppliers; bootstrap is available to all Sync roles.
            api.bootstrap().suppliers
                ?: throw IllegalStateException("Backend bootstrap omitted the supplier snapshot")
        } else {
            throw e
        }
    }

    private suspend fun applyChanges(changes: List<ChangeDto>) {
        val now = System.currentTimeMillis()
        changes.forEach { change ->
            val payload = change.payload as? JsonObject
            val deleted = change.action.equals("deleted", ignoreCase = true) ||
                change.action.equals("delete", ignoreCase = true) ||
                change.action.equals("removed", ignoreCase = true)
            when (change.entityType.lowercase()) {
                "product" -> when {
                    deleted || payload?.let { EntityMapper.isDeleted(it) } == true -> {
                        catalogDao.softDeleteProduct(change.entityId, now)
                        catalogDao.deleteInventorySuppliersForProduct(change.entityId)
                    }
                    payload != null -> applyCatalogProductChange(payload, now)
                }
                "category" -> when {
                    deleted -> catalogDao.softDeleteCategory(change.entityId, now)
                    payload != null -> catalogDao.upsertCategories(listOf(EntityMapper.category(payload, now)))
                }
                "customer" -> if (payload != null) {
                    catalogDao.upsertCustomers(listOf(EntityMapper.customer(payload, now)))
                }
                "brand" -> if (payload != null) {
                    catalogDao.upsertBrands(listOf(EntityMapper.brand(payload, now)))
                }
                "supplier", "suppliers" -> applySupplierChange(
                    entityId = change.entityId,
                    payload = payload,
                    deleted = deleted || payload?.let { EntityMapper.isDeleted(it) } == true
                )
                "invoice" -> if (payload != null) {
                    val remote = EntityMapper.serverInvoice(payload, now)
                    if (remote.id.isNotBlank()) {
                        // invoice sync payloadهای فعلی totals اولیه را دارند اما جزئیات
                        // مرجوعی را ندارند؛ cache مرجوعیِ کاملِ GET /invoices نباید پاک شود.
                        val entity = preserveInvoiceReturns(remote, payload)
                        catalogDao.upsertServerInvoices(listOf(entity))
                    }
                }
                // Backend قلم‌های موجودی را با نام رسمی inventory_item منتشر می‌کند.
                // نسخه‌های قدیمی‌ترِ قرارداد نام inventory را داشتند، بنابراین هر دو
                // شکل را می‌پذیریم. بدون این حالت، Cursor جلو می‌رفت اما تغییر تعداد
                // (مثلاً ۹ به ۱۰ از پنل وب) هرگز روی کش Room اعمال نمی‌شد.
                "inventory", "inventory_item" -> when {
                    deleted || payload?.let { EntityMapper.isDeleted(it) } == true -> {
                        val itemId = JsonPick.text(payload, "id", "_id", "itemId", "inventoryItemId")
                            .orEmpty().ifBlank { change.entityId }
                        removeInventorySupplier(itemId)
                    }
                    payload != null -> applyInventory(listOf(payload), now, buildLocationNames())
                }
                "location", "shelf" -> if (payload != null) {
                    catalogDao.upsertShelves(listOf(EntityMapper.shelf(payload, now)))
                }
            }
        }
    }

    /**
     * وقتی یک snapshot مختصر (summary sync change یا لیست صفحه‌بندی‌شده) می‌آید
     * که returnedTotal/returns یا آیتم‌های خطی را ندارد، داده‌های غنی cache
     * (آیتم‌ها، مرجوعی‌ها، موبایل مشتری) را نگه می‌داریم تا نمایش جزئیات تا
     * GET بعدی /invoices/:id خراب نشود.
     */
    private suspend fun preserveInvoiceReturns(
        remote: com.hydro.salimvand.data.local.ServerInvoiceEntity,
        payload: JsonObject
    ): com.hydro.salimvand.data.local.ServerInvoiceEntity {
        val hasReturnData = payload.containsKey("returnedTotal") || payload.containsKey("returns")
        val hasItemsData = payload.containsKey("items") || payload.containsKey("lines")
        val hasTotalsData = payload.containsKey("subtotal") || payload.containsKey("discount")
        val cached = catalogDao.serverInvoice(remote.id)
        if (hasReturnData && hasItemsData) {
            return remote.copy(customerPhone = remote.customerPhone.ifBlank { cached?.customerPhone.orEmpty() })
        }
        if (cached == null) return remote
        val cachedHasReturnDetails = cached.returnedTotal > 0L || cached.returnsJson != "[]"
        val cachedHasItems = cached.itemCount > 0 && cached.itemsJson != "[]"
        return remote.copy(
            // موبایل مشتری را نگه می‌داریم (ممکن است در پاسخ خلاصه نباشد)
            customerPhone = remote.customerPhone.ifBlank { cached.customerPhone },
            // مقدار بازگشتی (returnedTotal) فقط در صورتی که پاسخ سرور صریحاً آورده باشد به‌روز می‌شود
            returnedTotal = if (hasReturnData) remote.returnedTotal else cached.returnedTotal,
            returnsJson = if (hasReturnData) remote.returnsJson else cached.returnsJson,
            // آیتم‌های فاکتور را نگه می‌داریم اگر پاسخ خلاصه باشد و cache قبلاً آنها را دارد
            itemsJson = if (hasItemsData) remote.itemsJson else (
                if (cachedHasItems) cached.itemsJson else remote.itemsJson
            ),
            // جمع و تخفیف در cacheهای قدیمی/خلاصه ممکن است صفر باشد — مقدار معتبر قبلی را نگه می‌داریم
            subtotal = if (hasTotalsData && remote.subtotal > 0L) remote.subtotal else (
                if (cached.subtotal > 0L) cached.subtotal else remote.subtotal
            ),
            discount = if (hasTotalsData) remote.discount else cached.discount,
            // total همیشه authoritative است (ممکن است با پرداخت/مرجوعی عوض شود)
            total = remote.total,
            // تعداد آیتم‌ها از سرور دقیق‌تر است مگر اینکه صفر باشد و ما داده‌ای در cache داشته باشیم
            itemCount = if (remote.itemCount > 0) remote.itemCount else cached.itemCount
        )
    }

    /**
     * `product` change از سرور، اطلاعات کاتالوگ مانند نام و تصویر را دارد، اما
     * فیلدهای inventory را ندارد. upsert مستقیم آن stock، itemId و قیمت cache را
     * با پیش‌فرض‌ها پاک می‌کرد؛ مثلاً افزودن تصویر باعث نمایش موجودی صفر می‌شد.
     */
    private suspend fun applyCatalogProductChange(payload: JsonObject, now: Long) {
        val remote = EntityMapper.product(payload, emptyMap(), emptyMap(), emptyMap(), now)
        if (remote.id.isBlank()) return
        val current = catalogDao.product(remote.id)
        val merged = if (current == null) remote else EntityMapper.mergeCatalogSnapshot(remote, current)
        catalogDao.upsertProducts(listOf(merged))
    }

    private suspend fun applyProducts(
        products: List<JsonElement>,
        inventory: List<JsonElement>,
        locations: List<JsonElement>
    ) {
        val now = System.currentTimeMillis()
        val (stockMap, itemMap) = EntityMapper.inventoryIndex(inventory)
        val locationNames = EntityMapper.locationIndex(locations)
        val entities = products
            .map { EntityMapper.product(it, stockMap, itemMap, locationNames, now) }
            .filter { it.id.isNotBlank() }
        val preserved = preservePendingImages(entities)
        if (preserved.isNotEmpty()) catalogDao.upsertProducts(preserved)
        // Bootstrap inventory payload includes the server-formatted price date.
        // Apply it after product snapshots exist so no badge is lost on first launch.
        // locationNames همان نمایهٔ locations بوت‌استرپ است تا برچسب سبد (basketId)
        // حتی قبل از نوشتن جدول shelves هم به‌درستی حل شود.
        applyInventory(inventory, now, locationNames)
        reconcileInventorySuppliers(inventory)
        if (entities.isNotEmpty() && !sampleLogged) {
            sampleLogged = true
            if (com.hydro.salimvand.BuildConfig.DEBUG) {
                Log.d(TAG, "bootstrap products=${entities.size} inventory=${inventory.size}; row values omitted")
            }
        }
    }

    /**
     * اعمال snapshot/change قلم موجودی بدون پاک‌کردن مشخصات کاتالوگ. تغییر قیمت
     * باید هم مبلغ و هم تاریخ شمسیِ مؤثر را با هم بروز کند؛ product payload این
     * دو فیلد را ندارد و نباید جایگزین این منبع حقیقت شود.
     */
    private suspend fun applyInventory(
        inventory: List<JsonElement>,
        now: Long = System.currentTimeMillis(),
        locationNames: Map<String, String> = emptyMap()
    ) {
        if (inventory.isEmpty()) return
        val supplierNames = catalogDao.suppliersOnce().associate { it.id to it.name }
        val initialAssignments = catalogDao.inventorySuppliersOnce()
        val assignmentsByItem = initialAssignments.associateBy { it.itemId }.toMutableMap()
        val assignmentsByProduct = initialAssignments
            .groupBy { it.productId }
            .mapValues { (_, rows) -> rows.toMutableList() }
            .toMutableMap()

        // حال و آیندهٔ هر محصول فقط در حافظه نگه داشته می‌شود. حتی وقتی چند قلم
        // برای یک محصول می‌آید، query و upsert به ازای ردیف انجام نمی‌شود.
        val productIds = inventory.mapNotNull { raw ->
            val obj = raw as? JsonObject ?: return@mapNotNull null
            val productNode = obj["product"]
            JsonPick.text(obj, "productId", "product_id").orEmpty()
                .ifBlank { JsonPick.text(productNode, "id", "_id").orEmpty() }
        }.filter { it.isNotBlank() }.distinct()
        val workingByProduct = loadProductsById(productIds).toMutableMap()
        val updatedProducts = mutableMapOf<String, ProductEntity>()
        val changedAssignments = mutableMapOf<String, InventorySupplierEntity>()
        val deletedAssignments = mutableSetOf<String>()
        val productsNeedingSupplierSummary = linkedSetOf<String>()

        for (raw in inventory) {
            val rawObject = raw as? JsonObject ?: continue
            val productNode = rawObject["product"]
            val productId = JsonPick.text(raw, "productId", "product_id").orEmpty()
                .ifBlank { JsonPick.text(productNode, "id", "_id").orEmpty() }
            if (productId.isBlank()) continue
            val current = workingByProduct[productId] ?: continue
            val mapped = EntityMapper.product(raw, emptyMap(), emptyMap(), emptyMap(), now)
            val itemId = mapped.itemId.trim()
            val previousAssignment = itemId.takeIf { it.isNotBlank() }
                ?.let(assignmentsByItem::get)
            val currentAssignments = assignmentsByProduct[productId].orEmpty()

            // نبود کلید یعنی payload قدیمی/جزئی و باید مقدار همان قلم حفظ شود؛
            // null یا رشتهٔ خالی صریحاً یعنی «بدون تأمین‌کننده».
            val supplierKey = listOf("supplierId", "supplier_id", "supplier")
                .firstOrNull { rawObject.containsKey(it) }
            val supplierFieldPresent = supplierKey != null
            val supplierElement = supplierKey?.let { rawObject[it] }
            val explicitSupplierId = when (supplierElement) {
                null, JsonNull -> ""
                is JsonObject -> JsonPick.text(supplierElement, "id", "_id").orEmpty()
                is JsonPrimitive -> supplierElement.content.trim()
                else -> mapped.supplierId
            }.takeUnless { it == "null" }.orEmpty()
            val supplierId = when {
                supplierFieldPresent -> explicitSupplierId
                previousAssignment != null -> previousAssignment.supplierId
                mapped.supplierId.isNotBlank() -> mapped.supplierId
                currentAssignments.isEmpty() -> current.supplierId
                else -> ""
            }.trim().takeUnless { it == "null" }.orEmpty()
            val supplierName = when {
                supplierId.isBlank() -> ""
                mapped.supplierName.isNotBlank() -> mapped.supplierName
                !supplierNames[supplierId].isNullOrBlank() -> supplierNames[supplierId].orEmpty()
                previousAssignment?.supplierId == supplierId -> previousAssignment.supplierName
                current.supplierId == supplierId -> current.supplierName
                else -> ""
            }
            val basketElement = rawObject["basketId"]
            val (basketId, basketLabel) = when {
                basketElement == null -> current.basketId to current.basket
                basketElement is JsonNull -> "" to ""
                else -> {
                    val id = (basketElement as? JsonPrimitive)?.content?.trim().orEmpty()
                        .takeIf { it.isNotBlank() && it != "null" }.orEmpty()
                    val label = if (id.isBlank()) "" else {
                        locationNames[id] ?: if (id == current.basketId) current.basket else ""
                    }
                    id to label
                }
            }

            if (itemId.isNotBlank()) {
                val nextAssignment = supplierId.takeIf { it.isNotBlank() }?.let {
                    InventorySupplierEntity(
                        itemId = itemId,
                        productId = productId,
                        supplierId = it,
                        supplierName = supplierName
                    )
                }
                if (previousAssignment != null && previousAssignment.productId != productId) {
                    assignmentsByProduct[previousAssignment.productId]
                        ?.removeAll { it.itemId == itemId }
                    productsNeedingSupplierSummary += previousAssignment.productId
                }
                if (nextAssignment == null) {
                    if (previousAssignment != null) {
                        deletedAssignments += itemId
                        changedAssignments.remove(itemId)
                    }
                    assignmentsByItem.remove(itemId)
                    assignmentsByProduct[productId]?.removeAll { it.itemId == itemId }
                } else {
                    deletedAssignments.remove(itemId)
                    changedAssignments[itemId] = nextAssignment
                    assignmentsByItem[itemId] = nextAssignment
                    val rowsForProduct = assignmentsByProduct.getOrPut(productId) { mutableListOf() }
                    rowsForProduct.removeAll { it.itemId == itemId }
                    rowsForProduct += nextAssignment
                }
                productsNeedingSupplierSummary += productId
            }

            val updated = current.copy(
                stock = JsonPick.count(raw, "quantity", "qty", "stock") ?: current.stock,
                itemId = mapped.itemId.ifBlank { current.itemId },
                supplierId = if (itemId.isBlank() && currentAssignments.isEmpty()) supplierId else current.supplierId,
                supplierName = if (itemId.isBlank() && currentAssignments.isEmpty()) supplierName else current.supplierName,
                buyPrice = JsonPick.number(raw, "purchasePrice", "buyPrice") ?: current.buyPrice,
                sellPrice = JsonPick.number(raw, "salePrice", "sellPrice") ?: current.sellPrice,
                minStock = JsonPick.count(raw, "minStock", "minimumStock") ?: current.minStock,
                locationId = JsonPick.text(raw, "locationId", "location_id").orEmpty()
                    .ifBlank { current.locationId },
                // غیبت basketId یعنی عدم تغییر؛ null صریح یعنی حذف.
                basketId = basketId,
                basket = basketLabel,
                priceUpdatedAtJalali = mapped.priceUpdatedAtJalali
                    .ifBlank { current.priceUpdatedAtJalali },
                updatedAt = now
            )
            workingByProduct[productId] = updated
            updatedProducts[productId] = updated
        }

        // summary محصول‌هایی که assignmentشان جابه‌جا شده ولی ردیف تازه ندارند هم
        // با همین batch خوانده و یک‌بار نوشته می‌شوند.
        val missingSummaryProducts = productsNeedingSupplierSummary
            .filter { it !in workingByProduct }
        workingByProduct.putAll(loadProductsById(missingSummaryProducts))
        productsNeedingSupplierSummary.forEach { productId ->
            val product = workingByProduct[productId] ?: return@forEach
            val summary = summarizeInventorySuppliers(assignmentsByProduct[productId].orEmpty())
            updatedProducts[productId] = product.copy(
                supplierId = summary.supplierId,
                supplierName = summary.supplierName
            )
        }

        updatedProducts.values.toList().chunked(500).forEach { catalogDao.upsertProducts(it) }
        deletedAssignments.toList().chunked(500).forEach { catalogDao.deleteInventorySuppliers(it) }
        changedAssignments.values.toList().chunked(500).forEach {
            catalogDao.upsertInventorySuppliers(it)
        }
    }

    private suspend fun refreshSupplierSummary(productId: String) {
        refreshSupplierSummaries(listOf(productId))
    }

    /** به‌روزرسانی summary چند محصول با دو batch query، نه query به ازای هر محصول. */
    private suspend fun refreshSupplierSummaries(productIds: List<String>) {
        val ids = productIds.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return
        val products = loadProductsById(ids)
        if (products.isEmpty()) return
        val assignmentsByProduct = loadInventorySuppliersByProductIds(ids)
            .groupBy { it.productId }
        products.values.map { product ->
            val summary = summarizeInventorySuppliers(assignmentsByProduct[product.id].orEmpty())
            product.copy(supplierId = summary.supplierId, supplierName = summary.supplierName)
        }.chunked(500).forEach { catalogDao.upsertProducts(it) }
    }

    private suspend fun applySupplierChange(
        entityId: String,
        payload: JsonObject?,
        deleted: Boolean
    ) {
        val mapped = payload?.let { EntityMapper.supplier(it) }
        val supplierId = mapped?.id?.takeIf { it.isNotBlank() }.orEmpty().ifBlank { entityId.trim() }
        if (supplierId.isBlank()) return
        val affectedProducts = catalogDao.productsUsingSupplier(supplierId)
        if (deleted) {
            catalogDao.deleteSupplier(supplierId)
            // نگاشت شناسه را نگه می‌داریم تا اگر supplier دوباره فعال شد،
            // نام جدید به همان ردیف‌های موجودی برگردد.
            catalogDao.updateInventorySupplierName(supplierId, "")
            catalogDao.updateLegacyProductSupplierName(supplierId, "")
        } else {
            val supplier = mapped?.takeIf { it.name.isNotBlank() } ?: return
            catalogDao.upsertSuppliers(listOf(supplier))
            catalogDao.updateInventorySupplierName(supplierId, supplier.name)
            catalogDao.updateLegacyProductSupplierName(supplierId, supplier.name)
        }
        refreshSupplierSummaries(affectedProducts)
    }

    private suspend fun removeInventorySupplier(itemId: String) {
        if (itemId.isBlank()) return
        val assignment = catalogDao.inventorySupplier(itemId) ?: return
        catalogDao.deleteInventorySupplier(itemId)
        refreshSupplierSummary(assignment.productId)
    }

    /** Keep per-inventory supplier assignments in lockstep with an authoritative full snapshot. */
    private suspend fun reconcileInventorySuppliers(inventory: List<JsonElement>) {
        val itemIds = inventory.mapNotNull { raw ->
            JsonPick.text(raw, "id", "_id", "itemId", "inventoryItemId", "inventory_item_id")
                ?.takeIf { it.isNotBlank() }
        }
        reconcileInventorySuppliersByItemIds(itemIds)
    }

    private suspend fun reconcileInventorySuppliersByItemIds(itemIds: List<String>) {
        val before = catalogDao.inventorySupplierProductIds()
        val keepIds = itemIds.toHashSet()
        val staleIds = catalogDao.inventorySuppliersOnce()
            .asSequence()
            .map { it.itemId }
            .filterNot { it in keepIds }
            .distinct()
            .toList()
        staleIds.chunked(500).forEach { catalogDao.deleteInventorySuppliers(it) }
        val after = catalogDao.inventorySupplierProductIds()
        refreshSupplierSummaries(before + after)
    }

    private suspend fun applyCategories(items: List<JsonElement>) {
        val now = System.currentTimeMillis()
        catalogDao.upsertCategories(items.map { EntityMapper.category(it, now) })
    }

    private suspend fun applyBrands(items: List<JsonElement>) {
        val now = System.currentTimeMillis()
        val entities = items.map { EntityMapper.brand(it, now) }.filter { it.name.isNotBlank() }
        if (entities.isNotEmpty()) catalogDao.upsertBrands(entities)
    }

    private suspend fun applySuppliers(items: List<JsonElement>) {
        val entities = items.map { EntityMapper.supplier(it) }
            .filter { it.id.isNotBlank() && it.name.isNotBlank() }
            .distinctBy { it.id }
        catalogDao.clearSuppliers()
        if (entities.isNotEmpty()) catalogDao.upsertSuppliers(entities)
        catalogDao.refreshLegacyProductSupplierNames()

        // Bootstrap فهرست تأمین‌کنندگان را کامل می‌فرستد؛ نام snapshot ردیف‌های
        // موجودی را با آن هم‌راستا می‌کنیم، اما ارتباط item→supplier حفظ می‌شود.
        val names = entities.associate { it.id to it.name }
        val assignments = catalogDao.inventorySuppliersOnce()
        val refreshed = assignments.map { it.copy(supplierName = names[it.supplierId].orEmpty()) }
        if (refreshed.isNotEmpty()) catalogDao.upsertInventorySuppliers(refreshed)
        refreshSupplierSummaries(assignments.map { it.productId })
    }

    private suspend fun applyShelves(items: List<JsonElement>) {
        val now = System.currentTimeMillis()
        val mapped = items.map { EntityMapper.shelf(it, now) }
            // ردیف بدون شناسه و بدون کد/نام قابل نگه‌داشتن نیست
            .filter { it.id.isNotBlank() }
        // ردیف‌های حذف‌نرم‌شده از سرور دیگر نباید در کش بمانند
        val (removed, active) = mapped.partition { it.deletedAt != null }
        if (active.isNotEmpty()) catalogDao.upsertShelves(active)
        if (removed.isNotEmpty()) catalogDao.deleteShelves(removed.map { it.id })
    }

    private fun shelvesReport(items: List<JsonElement>): ShelfSyncReport {
        var deleted = 0
        var blankText = 0
        val types = mutableMapOf<String, Int>()
        items.forEach { row ->
            if (EntityMapper.isDeleted(row)) {
                deleted++
                return@forEach
            }
            val type = JsonPick.text(row, "type").orEmpty()
            types[type] = (types[type] ?: 0) + 1
            if (JsonPick.text(row, "code", "name", "title").isNullOrBlank()) blankText++
        }
        return ShelfSyncReport(
            total = items.size,
            deleted = deleted,
            blankText = blankText,
            byType = types
        )
    }

    /**
     * یک‌بار پس از ارتقا: چیدمان قفسه‌هاشاید در سرور بعد از bootstrap اولیه ساخته
     * شده باشد و از مسیر sync-change هم منتشر نمی‌شود؛ پس یک بار از /locations
     * گرفته و در کش نشانده می‌شود. اگر سرور فهرستی برنگرداند یا خطا بدهد، نشانه
     * ثبت نمی‌شود تا در اجرای بعدی دوباره تلاش شود.
     */
    private suspend fun syncShelfLayoutIfNeeded() {
        if (syncDao.state(KEY_SHELF_LAYOUT) != null) return
        val report = try {
            refreshShelves()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.i(TAG, "دریافت چیدمان قفسه‌ها در این اجرا ناموفق بود؛ اجرای بعدی تلاش می‌کند" + ": ${safeErrorLabel(e)}")
            return
        }
        // نشانه تنها وقتی ثبت می‌شود که مکان فعالی از سرور آمده باشد
        if (report.active > 0) syncDao.upsertState(SyncStateEntity(KEY_SHELF_LAYOUT, "1"))
    }

    /**
     * به‌روزرسانی فهرست مکان‌ها از GET /locations (مستقل از bootstrap).
     *
     * چرا لازم است: bootstrap فقط یک‌بار در عمر نصب اجرا می‌شود، ولی چیدمان
     * مکان‌ها در سرور می‌تواند بعداً ساخته/تغییر کند و از مسیر sync-change منتشر
     * نمی‌شود. این متد همان فهرست را می‌گیرد و در کش محلی Upsert می‌کند.
     *
     * @return گزارش شمارش ردیف‌ها (total=۰ یعنی سرور فهرستی برنگرداند)
     */
    suspend fun refreshShelves(): ShelfSyncReport {
        val items = api.locations()
        val report = shelvesReport(items)
        if (items.isNotEmpty()) applyShelves(items)
        Log.i(
            TAG,
            "مکان‌ها از /locations: total=${report.total} active=${report.active} " +
                "deleted=${report.deleted} blank=${report.blankText} types=${report.byType}"
        )
        return report
    }

    private suspend fun applyCustomers(items: List<JsonElement>) {
        val now = System.currentTimeMillis()
        catalogDao.upsertCustomers(items.map { EntityMapper.customer(it, now) })
    }

    // ------------------------------------------------------------------ صف عملیات

    /**
     * ثبت یک Command جدید در صف.
     * operationId یکتا ساخته می‌شود و در تمام تلاش‌های مجدد ثابت می‌ماند.
     */
    /** شناسهٔ سروری مشتری با موبایل — برای عدم تکرار customer.create */
    suspend fun findCustomerIdByPhone(
        phone: String,
        expectedAccountKey: String? = store.accountKey
    ): String? = accountTransitionMutex.withLock {
        if (!store.isLoggedIn() || store.accountKey.isNullOrBlank() || store.accountKey != expectedAccountKey) {
            return@withLock null
        }
        catalogDao.findCustomerIdByPhone(phone)
    }

    suspend fun enqueue(
        type: String,
        payload: JsonObject,
        title: String = "",
        relatedId: String = "",
        expectedAccountKey: String? = store.accountKey
    ): String = enqueueInternal(
        type = type,
        payload = payload,
        title = title,
        relatedId = relatedId,
        expectedAccountKey = expectedAccountKey
    )

    /**
     * product.create و Draft محلی را اتمیک ثبت می‌کند. زمان‌بندی Worker فقط پس
     * از commit انجام می‌شود؛ بنابراین حتی Worker خیلی سریع هم محصولی را که
     * هنوز در Room ذخیره نشده applied نمی‌کند.
     */
    suspend fun enqueueProductCreate(
        payload: JsonObject,
        title: String,
        localProduct: ProductEntity,
        expectedAccountKey: String? = store.accountKey
    ): String = enqueueInternal(
        type = ApiConfig.OP_PRODUCT_CREATE,
        payload = payload,
        title = title,
        relatedId = localProduct.id,
        expectedAccountKey = expectedAccountKey
    ) { operationId ->
        catalogDao.upsertProducts(
            listOf(
                localProduct.copy(
                    pendingOperationId = operationId,
                    isLocalDraft = true,
                    updatedAt = System.currentTimeMillis()
                )
            )
        )
    }

    /** Draft فاکتور و invoice.create را اتمیک به PENDING متصل می‌کند. */
    suspend fun enqueueInvoiceCreate(
        payload: JsonObject,
        title: String,
        draft: DraftInvoiceEntity,
        expectedAccountKey: String? = store.accountKey
    ): String = enqueueInternal(
        type = ApiConfig.OP_INVOICE_CREATE,
        payload = payload,
        title = title,
        relatedId = draft.id,
        expectedAccountKey = expectedAccountKey
    ) { operationId ->
        catalogDao.upsertDraft(
            draft.copy(
                operationId = operationId,
                status = ApiConfig.STATUS_PENDING,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    private suspend fun enqueueInternal(
        type: String,
        payload: JsonObject,
        title: String,
        relatedId: String,
        expectedAccountKey: String?,
        afterQueueInsert: suspend (operationId: String) -> Unit = {}
    ): String = accountTransitionMutex.withLock {
        if (store.isLoggedIn() && store.accountKey.isNullOrBlank()) ensureAccountScope()
        check(store.isLoggedIn() && !store.accountKey.isNullOrBlank() && store.accountKey == expectedAccountKey) {
            "نشست کاربر تغییر کرده است؛ عملیات در صف حساب تازه ثبت نشد."
        }
        // خواندن شمارنده + افزایش + insert + دادهٔ وابسته باید یک تراکنش باشند؛
        // در غیر این صورت دو coroutine هم‌زمان می‌توانند operationId تکراری بسازند
        // یا Worker قبل از ذخیرهٔ Draft اجرا شود.
        val operationId = db.withTransaction {
            val counter = nextCounter()
            val id = "${store.deviceId}-op-${counter.toString().padStart(6, '0')}"
            val now = System.currentTimeMillis()
            syncDao.insert(
                SyncQueueEntity(
                    id = UUID.randomUUID().toString(),
                    operationId = id,
                    deviceId = store.deviceId,
                    type = type,
                    payloadJson = payload.toString(),
                    title = title,
                    relatedId = relatedId,
                    status = ApiConfig.STATUS_PENDING,
                    createdAt = now,
                    updatedAt = now
                )
            )
            afterQueueInsert(id)
            id
        }
        SyncScheduler.enqueueImmediate(context)
        operationId
    }

    private suspend fun nextCounter(): Long {
        val current = syncDao.state(KEY_COUNTER)?.stateValue?.toLongOrNull() ?: 0L
        val next = current + 1
        syncDao.upsertState(SyncStateEntity(KEY_COUNTER, next.toString()))
        return next
    }

    /**
     * ارسال صف به‌صورت FIFO. Worker، polling و دکمهٔ ارسال فوری تنها از یک
     * مصرف‌کننده می‌گذرند تا یک عملیات pending دوبار هم‌زمان POST نشود.
     */
    suspend fun pushPending(limit: Int = 25) = pushMutex.withLock {
        pushPendingLocked(limit)
    }

    private suspend fun pushPendingLocked(limit: Int) {
        val now = System.currentTimeMillis()
        val items = syncDao.dueOperations(now, limit)
        SyncMetrics.current()?.recordRows(items.size)
        if (items.isEmpty()) return
        // فاز ۳ (سرور da76fb2): صف چندتایی در یک RTT با /operations/batch تخلیه
        // می‌شود؛ تک‌آیتم همان مسیر تک‌عملیاتی می‌ماند. اگر سرور قدیمی بود (404)،
        // برای این نصب به مسیر تک‌به‌تک برمی‌گردیم.
        if (items.size > 1 && batchSupported) {
            if (pushBatch(items)) return
        }
        for (item in items) {
            sendSingle(item)
        }
    }

    /**
     * ارسال دسته‌ای (فاز ۳): ترتیب results همان ترتیب ارسال است و هر آیتم ack
     * کامل خودش (شامل changes/cursor فاز ۲) را می‌گیرد؛ آیتم خراب فقط خودش
     * failed می‌شود. برگشت false یعنی مسیر batch در دسترس نیست و باید
     * تک‌به‌تک ارسال شود.
     */
    private suspend fun pushBatch(items: List<SyncQueueEntity>): Boolean {
        val chunk = items.take(ApiConfig.SYNC_BATCH_LIMIT)
        chunk.forEach { item ->
            syncDao.update(item.copy(status = ApiConfig.STATUS_SENDING, updatedAt = System.currentTimeMillis()))
        }
        Log.i(TAG, "ارسال دسته‌ای عملیات: count=${chunk.size}")
        val requests = chunk.map { item ->
            OperationRequest(
                operationId = item.operationId,
                deviceId = item.deviceId,
                type = item.type,
                payload = runCatching { json.parseToJsonElement(item.payloadJson).jsonObject }
                    .getOrElse { JsonObject(emptyMap()) }
            )
        }
        val results = try {
            api.sendOperationsBatch(requests)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: ApiException) {
            if (e.statusCode == 404) {
                // سرور هنوز فاز ۳ را ندارد؛ تا پایان عمر این پروسه تک‌به‌تک بفرست
                batchSupported = false
                Log.w(TAG, "batch endpoint در سرور نیست (404)؛ بازگشت به ارسال تکی")
                return false
            }
            return when (routeForApiError(e.statusCode, e.message)) {
                // نشست نامعتبر یا خطای گذرا: یک تصمیم برای کل دسته کافی و درست است
                SyncErrorRoute.WAITING_AUTH -> { chunk.forEach { markWaitingAuth(it, e.message) }; true }
                SyncErrorRoute.RETRY -> { chunk.forEach { scheduleRetry(it, e.serverMessage().ifBlank { e.message.take(300) }) }; true }
                // 4xx در سطح envelope دسته (نه آیتم): حکم قطعی fail/conflict برای
                // تک‌تک آیتم‌ها ناعادلانه است؛ ارسال تکی به هر آیتم حکم دقیق خودش
                // را می‌دهد (idempotent، پس ارسال دوباره امن است).
                else -> false
            }
        } catch (e: Exception) {
            chunk.forEach { item -> scheduleRetry(item, e.message ?: "خطای شبکه") }
            return true
        }
        // تطبیق نتیجه‌ها: اول با operationId، بعد به‌عنوان پشتیبان با اندیس (ترتیب تضمین‌شده)
        val byId = results.associateBy { it.operationId }
        chunk.forEachIndexed { index, item ->
            val ack = byId[item.operationId] ?: results.getOrNull(index)
            if (ack == null) {
                // سرور برای این آیتم نتیجه نداد؛ ارسال دوباره امن است (idempotent)
                scheduleRetry(item, "پاسخ دسته‌ای نتیجهٔ این عملیات را نداشت")
            } else {
                try {
                    handleAck(item, ack)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "پردازش پاسخ دسته‌ای نوع ${item.type} ناموفق بود: ${safeErrorLabel(e)}")
                    scheduleRetry(item, e.message ?: "خطای پردازش پاسخ")
                }
            }
        }
        return true
    }

    private suspend fun sendSingle(item: SyncQueueEntity) {
        // لاگ بدون شناسهٔ دستگاه، operationId، payload یا URL شامل شناسهٔ رکورد.
        Log.i(TAG, "ارسال عملیات type=${item.type} وضعیت=${item.status} تلاش=${item.attempts}")
        syncDao.update(item.copy(status = ApiConfig.STATUS_SENDING, updatedAt = System.currentTimeMillis()))
        try {
            val payload = runCatching { json.parseToJsonElement(item.payloadJson).jsonObject }
                .getOrElse { JsonObject(emptyMap()) }
            val ack = api.sendOperation(
                OperationRequest(
                    operationId = item.operationId,
                    deviceId = item.deviceId,
                    type = item.type,
                    payload = payload
                )
            )
            handleAck(item, ack)
        } catch (e: ApiException) {
            routeSendException(item, e)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "خطای شبکه هنگام ارسال نوع ${item.type}: ${safeErrorLabel(e)}")
            scheduleRetry(item, e.message ?: "خطای شبکه")
        }
    }

    /** پردازش ack یک عملیات — مشترک بین مسیر تکی و دسته‌ای (فاز ۳) */
    private suspend fun handleAck(item: SyncQueueEntity, ack: OperationAck) {
        if (ack.duplicate) {
            Log.i(TAG, "عملیات نوع ${item.type} تکراری بود؛ وضعیت واقعی از سرور استعلام می‌شود.")
        }
        when (ack.status?.lowercase()) {
            // سرور می‌تواند تضاد را داخل ack اعلام کند، نه فقط با 409
            "conflict", "conflicted" -> {
                // markConflict همان refresh تضادها را یک‌بار انجام می‌دهد.
                markConflict(item, ack.conflictId ?: "تضاد اعلام‌شده در پاسخ سرور")
            }
            // برای تکراری‌ها همیشه از /operations/status وضعیت قطعی را بپرسیم،
            // چون ack دوبلیکیت برای رکوردهای failed پیام خطا را در خود ندارد.
            "failed", "rejected", "error" -> {
                if (ack.duplicate) {
                    resolveDuplicateStatus(item)
                } else {
                    val errorMsg = ack.error?.takeIf { it.isNotBlank() } ?: "سرور عملیات را رد کرد"
                    Log.e(TAG, "سرور عملیات نوع ${item.type} را رد کرد")
                    markFailed(item, errorMsg)
                }
            }
            // applied / success / خالی (پاسخ قدیمی) → ثبت موفقیت
            else -> {
                val resultObj = ack.result?.jsonObjectOrNull()
                // تکراری با result خالی (یا ack اصلاً result نداشته) باید استعلام شود
                if (ack.duplicate && (resultObj == null || resultObj.isEmpty())) {
                    resolveDuplicateStatus(item)
                } else {
                    val resultJson = runCatching { json.encodeToString(ack) }.getOrNull()
                    syncDao.update(
                        item.copy(
                            status = ApiConfig.STATUS_APPLIED,
                            resultJson = resultJson,
                            lastError = null,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    Log.i(TAG, "عملیات نوع ${item.type} تأیید شد: ${ack.status ?: "applied"} تکراری=${ack.duplicate}")
                    // فاز ۲: ack غنی‌شده — اول onApplied شناسه‌ها را جابه‌جا می‌کند
                    // (draft → server id)، سپس changes های ack روی کش اعمال می‌شوند
                    // تا snapshot authoritative سرور حرفِ آخر را بزند و cursor فقط
                    // بعد از اعمال موفق جلو برود؛ دیگر pull/refetch کامل لازم نیست.
                    onApplied(item, ack.serverId, ack.result, ackChangesApplied = ack.changes.isNotEmpty())
                    applyAckChanges(ack)
                }
            }
        }
    }

    /**
     * سیاست مسیریابی خطاهای HTTP — مشترک بین ارسال تکی و دسته‌ای (فاز ۳).
     * منطق در routeForApiError (ApiError.kt) متمرکز است و تست‌های JVM همان
     * مسیر production را پوشش می‌دهند:
     *  401→WAITING_AUTH، 408/429/5xx→RETRY،
     *  409 INSUFFICIENT_STOCK→CONFLICT، 409 دیگر (P2002 تکراری) و سایر 4xx→FAILED
     */
    private suspend fun routeSendException(item: SyncQueueEntity, e: ApiException) {
        // متن بدنه ممکن است دادهٔ مشتری داشته باشد؛ فقط status/type مجاز به Logcat است.
        Log.e(TAG, "HTTP ${e.statusCode} هنگام ارسال نوع ${item.type}")
        val serverMsg = e.serverMessage().ifBlank { e.message.take(300) }
        when (routeForApiError(e.statusCode, e.message)) {
            SyncErrorRoute.WAITING_AUTH -> markWaitingAuth(item, e.message)
            SyncErrorRoute.RETRY -> scheduleRetry(item, serverMsg)
            SyncErrorRoute.CONFLICT -> markConflict(item, serverMsg)
            SyncErrorRoute.FAILED -> markFailed(
                item,
                serverMsg.ifBlank {
                    if (e.statusCode == 409) "مقدار تکراری است؛ رکوردی با این مشخصات قبلاً ثبت شده"
                    else "سرور درخواست را نپذیرفت (HTTP ${e.statusCode})"
                }
            )
        }
    }

    /**
     * فاز ۲ (سرور 3fef116): اعمال changes های ack غنی‌شده روی کش — همان parser
     * مسیر pull. برمی‌گرداند آیا تغییری واقعاً اعمال شد (برای تصمیم refetch).
     * cursor محلی فقط با سیاست پیوستگی AckCursorPolicy جلو می‌رود تا تغییرات
     * میانی دستگاه‌های دیگر از قلم نیفتد.
     */
    private suspend fun applyAckChanges(ack: OperationAck): Boolean {
        if (ack.changes.isEmpty() && ack.cursor == null) return false
        return try {
            val supplierSnapshot = if (ack.changes.any { it.invalidatesSupplierSnapshot() }) {
                refreshSupplierSnapshot()
            } else null
            db.withTransaction {
                if (ack.changes.isNotEmpty()) applyChanges(ack.changes)
                supplierSnapshot?.let { applySuppliers(it) }
                val next = com.hydro.salimvand.data.remote.AckCursorPolicy.nextCursor(
                    localCursor = syncDao.state(KEY_CURSOR)?.stateValue,
                    changeRevisions = ack.changes.map { it.revision },
                    ackCursor = ack.cursor
                )
                if (next != null) syncDao.upsertState(SyncStateEntity(KEY_CURSOR, next))
                Log.i(TAG, "ack-changes اعمال شد: n=${ack.changes.size} cursorUpdated=${next != null}")
            }
            ack.changes.isNotEmpty()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // شکست اعمال ack نباید عملیات applied را خراب کند؛ pull بعدی جبران می‌کند
            Log.w(TAG, "اعمال changes های ack ناموفق بود؛ به pull بعدی موکول شد" + ": ${safeErrorLabel(e)}")
            false
        }
    }

    /** پس از تأیید سرور: پیش‌نویس مرتبط به‌روزرسانی و بخشی از نتیجه در کش اعمال می‌شود */
    private suspend fun onApplied(
        item: SyncQueueEntity,
        ackServerId: String?,
        result: kotlinx.serialization.json.JsonElement?,
        ackChangesApplied: Boolean = false
    ) {
        try {
            val node = result?.jsonObjectOrNull()
            when (item.type) {
                ApiConfig.OP_INVOICE_CREATE -> {
                    // applied یعنی سرور قبول کرد — حتی با result خالی (حالت duplicate)،
                    // پیش‌نویس محلی APPLIED می‌شود؛ شناسه‌ها فقط وقتی باشند به‌روز
                    // می‌شوند و هرگز با خالی رونویسی نمی‌شوند.
                    // مسیر رسمی پاسخ: data.status و data.result.id و data.result.number
                    val invoiceId = ackServerId?.takeIf { it.isNotBlank() }
                        ?: node?.primText("invoiceId", "id", "serverInvoiceId")
                    val official = node?.primText("number", "invoiceNumber", "officialNumber")
                    val draft = catalogDao.draftByOperationId(item.operationId)
                    if (draft != null) {
                        catalogDao.upsertDraft(
                            draft.copy(
                                status = ApiConfig.STATUS_APPLIED,
                                serverInvoiceId = invoiceId?.takeIf { it.isNotBlank() } ?: draft.serverInvoiceId,
                                officialNumber = official?.takeIf { it.isNotBlank() } ?: draft.officialNumber,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    }
                }

                ApiConfig.OP_CUSTOMER_CREATE -> {
                    // مشتری جدید تأیید شد: شناسهٔ سرور را در کش ذخیره می‌کنیم تا در
                    // فاکتورهای بعدی «مشتری سروری» شناخته شود و دوباره ثبت نشود
                    val customerId = ackServerId?.takeIf { it.isNotBlank() }
                        ?: node?.primText("customerId", "id")
                    if (!customerId.isNullOrBlank()) {
                        val sent = runCatching {
                            kotlinx.serialization.json.Json.parseToJsonElement(item.payloadJson)
                                .jsonObjectOrNull()
                        }.getOrNull()
                        catalogDao.upsertCustomers(
                            listOf(
                                com.hydro.salimvand.data.local.CustomerEntity(
                                    id = customerId,
                                    name = sent?.primText("name") ?: item.title,
                                    phone = sent?.primText("mobile", "phone").orEmpty(),
                                    address = sent?.primText("address").orEmpty(),
                                    notes = sent?.primText("notes").orEmpty(),
                                    updatedAt = System.currentTimeMillis()
                                )
                            )
                        )
                    }
                }

                ApiConfig.OP_PRODUCT_CREATE -> {
                    // پیش‌نویس محلی با شناسهٔ اصلی سرور جایگزین می‌شود
                    val productId = ackServerId?.takeIf { it.isNotBlank() }
                        ?: node?.primText("productId", "id", "serverProductId")
                    if (!productId.isNullOrBlank() && item.relatedId.isNotBlank() && productId != item.relatedId) {
                        val draft = catalogDao.product(item.relatedId)
                        if (draft != null) {
                            // هرچند سرور حالا inventory را داخل product.create می‌سازد،
                            // پاسخ ack لزوماً snapshot کامل InventoryItem ندارد.
                            // داده‌های موقت Draft پس از تعویض شناسه پاک می‌شوند و بلافاصله
                            // با fetchInventoryItems/pull با snapshot authoritative سرور
                            // جایگزین می‌گردند تا مقادیر غلط/خالی به UI راه پیدا نکنند.
                            val swapped = draft.copy(
                                id = productId,
                                isLocalDraft = false,
                                pendingOperationId = null,
                                updatedAt = System.currentTimeMillis(),
                                // این فیلدها از snapshot authoritative سرور (چند خط پایین)
                                // دوباره پر می‌شوند؛ مقداردهی اولیهٔ خالی برای جلوگیری از نمایش
                                // موفقیتِ کاذب در فاصلهٔ بین ack و pull است.
                                barcode = draft.barcode,
                                itemId = draft.itemId
                            )
                            catalogDao.upsertProducts(listOf(swapped))
                            catalogDao.softDeleteProduct(item.relatedId, System.currentTimeMillis())
                            // اگر کاربر هنگام ارسال create ویرایش کرده باشد، update با
                            // local-id قبلی ساخته شده است. اکنون همان payload (و نه یک
                            // Command جدید) به productId واقعی متصل می‌شود.
                            rewriteDependentProductUpdates(item.relatedId, productId)
                            // تصویرِ در انتظار: چون آنلاین هستیم، همان‌جا آپلود می‌شود؛
                            // اگر شکست خورد، مسیر می‌ماند و در چرخه‌های بعدی Retry می‌شود
                            if (swapped.pendingImagePath.isNotBlank()) {
                                runCatchingSync { uploadSingleImage(swapped) }
                            }
                            // اگر ack غنی‌شده changes داشت، همان‌جا اعمال شده است. در پاسخ
                            // قدیمی بدون changes هم pull بعدی همان چرخه delta را از cursor می‌گیرد؛
                            // fetchInventoryItems(emptyMap()) اینجا اسنپ‌شات کامل دوم می‌ساخت.
                            if (!ackChangesApplied) {
                                Log.d(TAG, "ack بدون changes؛ موجودی با pull دلتا بعد از push به‌روز می‌شود")
                            }
                        }
                    }
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "به‌روزرسانی نتیجه روی کش انجام نشد" + ": ${safeErrorLabel(e)}")
        }
    }

    /**
     * product.updateهایی که هنگام ایجاد آفلاین محصول ساخته شدند، ممکن است هنوز
     * local-id را داشته باشند. بعد از applied شدن create، همان operationId حفظ
     * می‌شود ولی شناسهٔ هدف با شناسهٔ قطعی سرور جایگزین می‌گردد.
     */
    private suspend fun rewriteDependentProductUpdates(localProductId: String, serverProductId: String) {
        val updates = syncDao.relatedOpenOperations(localProductId, ApiConfig.OP_PRODUCT_UPDATE)
        if (updates.isEmpty()) return
        val now = System.currentTimeMillis()
        updates.forEach { update ->
            val payload = runCatching { json.parseToJsonElement(update.payloadJson).jsonObject }.getOrNull()
                ?: return@forEach
            val rewritten = buildJsonObject {
                payload.forEach { (key, value) ->
                    if (key == "productId") put(key, serverProductId) else put(key, value)
                }
                if (payload["productId"] == null) put("productId", serverProductId)
            }
            syncDao.update(
                update.copy(
                    relatedId = serverProductId,
                    payloadJson = rewritten.toString(),
                    status = ApiConfig.STATUS_PENDING,
                    attempts = 0,
                    nextRetryAt = 0,
                    lastError = null,
                    updatedAt = now
                )
            )
        }
    }

    private fun kotlinx.serialization.json.JsonObject.primText(vararg keys: String): String? {
        keys.forEach { key ->
            val text = (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.content?.trim()
            if (!text.isNullOrBlank()) return text
        }
        return null
    }

    private fun kotlinx.serialization.json.JsonElement.jsonObjectOrNull(): kotlinx.serialization.json.JsonObject? =
        this as? kotlinx.serialization.json.JsonObject

    // ------------------------------------------------------------------ آپلود تصویر محصول

    /**
     * آپلود تصویرهای در انتظار (قرارداد 5d71ef4 §۷): فقط برای محصول‌هایی که
     * شناسهٔ سروری دارند (applied شده‌اند). پیش‌نویس‌های محلی صبر می‌کنند تا
     * onApplied بعد از گرفتن productId همان‌جا آپلودشان کند.
     * اگر فایل محلی نباشد، مسیر پاک می‌شود تا صف گیر نکند.
     */
    suspend fun uploadPendingImages() {
        if (!store.isLoggedIn()) return
        val items = catalogDao.productsWithPendingImages()
            .filter { !it.isLocalDraft && it.pendingOperationId.isNullOrBlank() }
        SyncMetrics.current()?.recordRows(items.size)
        // حلقهٔ for (نه forEach) چون بدنه suspend است
        for (entity in items) {
            runCatchingSync { uploadSingleImage(entity) }
        }
    }

    private suspend fun uploadSingleImage(entity: ProductEntity) {
        val path = entity.pendingImagePath
        if (path.isBlank()) return
        val file = java.io.File(path)
        if (!file.exists()) {
            catalogDao.upsertProducts(listOf(entity.copy(pendingImagePath = "", updatedAt = System.currentTimeMillis())))
            return
        }
        val imageUrl = api.uploadProductImage(entity.id, file, alt = entity.name)
        catalogDao.upsertProducts(
            listOf(
                entity.copy(
                    imageUrl = imageUrl.ifBlank { entity.imageUrl },
                    // فاز ۳: بلافاصله پس از آپلود، thumb با همان قاعدهٔ سرور مشتق
                    // می‌شود تا فهرست‌ها بدون منتظر ماندن برای pull بعدی سبک بمانند
                    thumbUrl = EntityMapper.thumbFromImageUrl(imageUrl.ifBlank { entity.imageUrl }),
                    pendingImagePath = "",
                    updatedAt = System.currentTimeMillis()
                )
            )
        )
        runCatching { file.delete() }
        Log.i(TAG, "تصویر محصول با موفقیت آپلود شد")
    }

    private suspend fun markWaitingAuth(item: SyncQueueEntity, message: String) {
        // ApiService یک refresh و retry را قبلاً انجام داده است؛ 401 اینجا یعنی
        // نشست واقعاً نامعتبر است. صف حفظ می‌شود، اما UI باید ورود دوباره بخواهد.
        store.accessToken = null
        syncDao.update(
            item.copy(
                status = ApiConfig.STATUS_WAITING_AUTH,
                lastError = message,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    private suspend fun markFailed(item: SyncQueueEntity, message: String) {
        syncDao.update(
            item.copy(
                status = ApiConfig.STATUS_FAILED,
                lastError = message,
                updatedAt = System.currentTimeMillis()
            )
        )
        // متن خطای سرور ممکن است شامل دادهٔ ورودی کاربر باشد؛ جزئیات فقط در UI صف می‌ماند.
        Log.e(TAG, "عملیات از نوع ${item.type} ناموفق شد")
    }

    private suspend fun scheduleRetry(item: SyncQueueEntity, message: String) {
        val attempts = item.attempts + 1
        val delayMs = backoffDelay(attempts)
        syncDao.update(
            item.copy(
                status = ApiConfig.STATUS_PENDING,
                attempts = attempts,
                nextRetryAt = System.currentTimeMillis() + delayMs,
                lastError = message,
                updatedAt = System.currentTimeMillis()
            )
        )
        Log.i(TAG, "تلاش مجدد نوع ${item.type} شماره=$attempts بعد از حدود ${delayMs / 1000} ثانیه")
    }

    private suspend fun markConflict(item: SyncQueueEntity, message: String) {
        syncDao.update(
            item.copy(status = ApiConfig.STATUS_CONFLICT, lastError = message, updatedAt = System.currentTimeMillis())
        )
        syncDao.upsertConflict(
            SyncConflictEntity(
                id = "local-${item.operationId}",
                operationId = item.operationId,
                type = item.type,
                code = "SYNC_CONFLICT",
                title = item.title.ifBlank { item.type },
                payloadJson = item.payloadJson,
                serverStateJson = message,
                status = "open",
                createdAt = System.currentTimeMillis()
            )
        )
        // تضاد فاکتور: پیش‌نویس محلی هم CONFLICT می‌شود (حذف نمی‌شود) تا بنر UI قفل نماند
        if (item.type == ApiConfig.OP_INVOICE_CREATE) {
            runCatchingSync {
                val draft = catalogDao.draftByOperationId(item.operationId)
                if (draft != null) {
                    catalogDao.upsertDraft(
                        draft.copy(status = ApiConfig.STATUS_CONFLICT, updatedAt = System.currentTimeMillis())
                    )
                }
            }
        }
        // موجودی پس از تضاد با pull دلتا چرخهٔ جامع (یا polling بعدی) به‌روز می‌شود.
        // syncInventory() اینجا یک snapshot کامل داخل زنجیرهٔ push ایجاد می‌کرد.
        refreshConflicts()
    }

    /** بازیابی پس از بسته شدن برنامه در وضعیت sending (تست Crash در نقشهٔ راه) */
    private suspend fun recoverStuckOperations() {
        val stuck = syncDao.stuckOperations()
        if (stuck.isEmpty()) return
        val now = System.currentTimeMillis()
        try {
            val statuses = api.operationStatuses(stuck.map { it.operationId }).associateBy { it.operationId }
            stuck.forEach { op ->
                val remote = statuses[op.operationId]
                val status = remote?.status?.lowercase()
                syncDao.update(recoverStuckOperationEntity(op, remote, now))
                // Crash ممکن است دقیقاً بعد از پاسخ سرور رخ دهد. Status=applied
                // کافی نیست؛ نتیجه باید روی Draft/شناسهٔ محصول محلی هم اعمال شود.
                if (status == "applied") onApplied(op, null, remote?.result)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // اگر وضعیت را نتوانستیم بپرسیم، با همان operationId دوباره امتحان می‌کنیم
            stuck.forEach { op ->
                syncDao.update(op.copy(status = ApiConfig.STATUS_PENDING, nextRetryAt = 0, updatedAt = now))
            }
        }
    }

    // ------------------------------------------------------------------ مدیریت دستی صف

    /**
     * پس از ورود موفق: عملیات‌های منتظر احراز هویت (waiting_auth) دوباره
     * به صف برمی‌گردند (تبدیل معتبر WAITING_AUTH -> PENDING).
     */
    suspend fun requeueWaitingAuth() = accountTransitionMutex.withLock {
        if (!store.isLoggedIn()) return@withLock
        val items = syncDao.reconcilable().filter { it.status == ApiConfig.STATUS_WAITING_AUTH }
        if (items.isEmpty()) return@withLock
        val now = System.currentTimeMillis()
        items.forEach { op ->
            syncDao.update(
                op.copy(
                    status = ApiConfig.STATUS_PENDING,
                    attempts = 0,
                    nextRetryAt = 0,
                    lastError = null,
                    updatedAt = now
                )
            )
        }
        SyncScheduler.enqueueImmediate(context)
    }

    /** تلاش مجدد دستی برای یک عملیات ناموفق (FAILED -> PENDING) */
    suspend fun retryOperation(
        operationId: String,
        expectedAccountKey: String? = store.accountKey
    ): Boolean = accountTransitionMutex.withLock {
        if (!store.isLoggedIn() || store.accountKey.isNullOrBlank() || store.accountKey != expectedAccountKey) {
            return@withLock false
        }
        val op = syncDao.byOperationId(operationId) ?: return@withLock false
        if (op.status != ApiConfig.STATUS_FAILED) return@withLock false
        syncDao.update(
            op.copy(
                status = ApiConfig.STATUS_PENDING,
                attempts = 0,
                nextRetryAt = 0,
                lastError = null,
                updatedAt = System.currentTimeMillis()
            )
        )
        SyncScheduler.enqueueImmediate(context)
        true
    }

    /** تلاش مجدد همهٔ عملیات‌های ناموفق؛ تعداد برگردانده‌شده را برمی‌گرداند */
    suspend fun retryAllFailed(expectedAccountKey: String? = store.accountKey): Int = accountTransitionMutex.withLock {
        if (!store.isLoggedIn() || store.accountKey.isNullOrBlank() || store.accountKey != expectedAccountKey) {
            return@withLock 0
        }
        val items = syncDao.failedOperations()
        val now = System.currentTimeMillis()
        items.forEach { op ->
            syncDao.update(
                op.copy(
                    status = ApiConfig.STATUS_PENDING,
                    attempts = 0,
                    nextRetryAt = 0,
                    lastError = null,
                    updatedAt = now
                )
            )
        }
        if (items.isNotEmpty()) SyncScheduler.enqueueImmediate(context)
        items.size
    }

    /** حذف یک عملیات ناموفق از صف (فقط برای مواردی که کاربر دیگر نمی‌خواهد) */
    suspend fun dismissOperation(
        operationId: String,
        expectedAccountKey: String? = store.accountKey
    ) = accountTransitionMutex.withLock {
        if (!store.isLoggedIn() || store.accountKey.isNullOrBlank() || store.accountKey != expectedAccountKey) {
            return@withLock
        }
        val op = syncDao.byOperationId(operationId) ?: return@withLock
        if (op.status == ApiConfig.STATUS_FAILED) {
            syncDao.deleteByOperationId(operationId)
        }
    }

    /**
     * قرارداد بک‌اند: اگر ack با duplicate=true و result خالی آمد، وضعیت واقعی
     * عملیات از POST /sync/operations/status استعلام می‌شود و همان operationId
     * تعیین‌تکلیف می‌گردد (عملیات جدید ساخته نمی‌شود).
     */
    private suspend fun resolveDuplicateStatus(item: SyncQueueEntity) {
        try {
            val remote = api.operationStatuses(listOf(item.operationId)).firstOrNull()
            val remoteErr = remote?.error?.takeIf { it.isNotBlank() }
            when (remote?.status?.lowercase()) {
                "applied", "success", "done", "completed" -> {
                    syncDao.update(
                        item.copy(
                            status = ApiConfig.STATUS_APPLIED,
                            resultJson = remote.result?.toString() ?: item.resultJson,
                            lastError = null,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    Log.i(TAG, "وضعیت عملیات نوع ${item.type} از سرور applied است.")
                    onApplied(item, null, remote?.result)
                }
                "conflict", "conflicted" -> markConflict(item, remoteErr ?: "تضاد اعلام‌شده در استعلام وضعیت")
                "failed", "rejected", "error" -> {
                    val errorMsg = remoteErr ?: "سرور عملیات را رد کرد"
                    Log.e(TAG, "استعلام وضعیت برای نوع ${item.type} نشان داد که عملیات رد شده است")
                    markFailed(item, errorMsg)
                }
                "pending", "sending", "processing" -> {
                    if (item.attempts >= 6) {
                        markFailed(item, "عملیات در سرور بلاتکلیف مانده است؛ لطفاً وضعیت را از پنل بررسی کنید.")
                    } else {
                        scheduleRetry(item, "عملیات در سرور در حال پردازش است")
                    }
                }
                else -> {
                    Log.w(TAG, "وضعیت ناشناخته برای نوع ${item.type}; payload پاسخ ثبت نشد")
                    if (item.attempts >= 6) {
                        markFailed(item, remoteErr ?: "وضعیت عملیات در سرور نامشخص است")
                    } else {
                        scheduleRetry(item, "وضعیت عملیات در سرور مشخص نشد؛ تلاش مجدد")
                    }
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "استعلام وضعیت نوع ${item.type} ناموفق بود: ${safeErrorLabel(e)}")
            scheduleRetry(item, e.message ?: "خطا در استعلام وضعیت عملیات")
        }
    }

    /**
     * تطبیق وضعیت عملیات‌های باز با سرور.
     * برای وقتی که پاسخ ارسال به گوشی نرسیده (Timeout/قطعی) ولی سرور اعمال کرده است؛
     * در این حالت همان operationId تأیید می‌شود و عملیات جدید ساخته نمی‌گردد.
     */
    suspend fun reconcilePending() {
        val local = syncDao.reconcilable()
            .filter { it.status == ApiConfig.STATUS_PENDING || it.status == ApiConfig.STATUS_SENDING }
        SyncMetrics.current()?.recordRows(local.size)
        if (local.isEmpty()) return
        try {
            val statuses = api.operationStatuses(local.map { it.operationId }).associateBy { it.operationId }
            val now = System.currentTimeMillis()
            local.forEach { op ->
                val remote = statuses[op.operationId] ?: return@forEach
                when (remote.status?.lowercase()) {
                    "applied", "success", "done", "completed" -> {
                        syncDao.update(
                            op.copy(
                                status = ApiConfig.STATUS_APPLIED,
                                resultJson = remote.result?.toString() ?: op.resultJson,
                                lastError = null,
                                updatedAt = now
                            )
                        )
                        onApplied(op, null, remote.result)
                    }
                    "conflict", "conflicted" -> markConflict(op, "تضاد ثبت‌شده در سرور")
                    "failed", "rejected", "error" -> markFailed(op, "سرور عملیات را رد کرد")
                    // pending/processing/sending → دست نزن؛ در چرخهٔ عادی ارسال می‌شود
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "تطبیق وضعیت عملیات با سرور ناموفق بود" + ": ${safeErrorLabel(e)}")
        }
    }

    // ------------------------------------------------------------------ تضادها

    suspend fun refreshConflicts() {
        try {
            val list = api.conflicts("open")
            SyncMetrics.current()?.recordRows(list.size)
            list.forEach { c ->
                syncDao.upsertConflict(
                    SyncConflictEntity(
                        id = c.id,
                        operationId = c.operationId.orEmpty(),
                        type = c.type.orEmpty(),
                        code = c.code.orEmpty(),
                        title = titleForType(c.type),
                        payloadJson = c.payload?.toString(),
                        serverStateJson = c.serverState?.toString(),
                        status = "open"
                    )
                )
                // Backend برای 409 همین operationId یک conflict پایدار می‌سازد.
                // placeholder محلی دیگر نباید یک تضاد تکراری در UI نشان دهد.
                if (!c.operationId.isNullOrBlank()) {
                    syncDao.deleteLocalConflictForOperation(c.operationId)
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "دریافت تضادها ناموفق بود" + ": ${safeErrorLabel(e)}")
        }
    }

    suspend fun resolveConflict(conflictId: String, decision: String, reason: String? = null) {
        val entity = syncDao.conflict(conflictId) ?: return
        // تضادهای محلی (از 409 هنگام ارسال) رکورد سروری ندارند؛ فقط محلی حل می‌شوند
        if (!conflictId.startsWith("local-")) {
            api.resolveConflict(conflictId, decision, reason)
        }
        syncDao.upsertConflict(
            entity.copy(status = "resolved", resolutionJson = decision, serverStateJson = entity.serverStateJson)
        )
        val op = syncDao.byOperationId(entity.operationId) ?: return
        when (decision) {
            // Backend فعلی پس از resolve، operation اصلی را failed نگه می‌دارد.
            // بازگرداندن محلی به pending فقط duplicateِ failed می‌گرفت و هرگز retry
            // واقعی نبود. تا وقتی سرور rebase/new-operation برنگرداند، این تصمیم
            // صرفاً ثبت می‌شود و اپراتور باید از «پیش‌نویس جدید» استفاده کند.
            ApiConfig.DECISION_RETRY -> syncDao.update(
                op.copy(
                    status = ApiConfig.STATUS_FAILED,
                    lastError = "سرور برای اجرای دوباره شناسهٔ عملیات جدید برنگرداند؛ پیش‌نویس جدید بسازید.",
                    updatedAt = System.currentTimeMillis()
                )
            )
            ApiConfig.DECISION_REJECT, ApiConfig.DECISION_ACCEPT_SERVER -> syncDao.update(
                op.copy(
                    status = ApiConfig.STATUS_FAILED,
                    lastError = "تصمیم کاربر: $decision",
                    updatedAt = System.currentTimeMillis()
                )
            )
            ApiConfig.DECISION_NEW_DRAFT -> {
                syncDao.update(
                    op.copy(
                        status = ApiConfig.STATUS_FAILED,
                        lastError = "پیش‌نویس جدید ساخته شد",
                        updatedAt = System.currentTimeMillis()
                    )
                )
                // برای فاکتور، از روی همان عملیات یک پیش‌نویس جدید می‌سازیم تا کاربر اصلاح و دوباره ثبت کند
                if (op.type == ApiConfig.OP_INVOICE_CREATE) {
                    createDraftFromOperation(op)
                }
            }
        }
        SyncScheduler.enqueueImmediate(context)
    }

    /** ساخت پیش‌نویس فاکتور از روی عملیاتِ دارای تضاد (تصمیم create_new_draft) */
    private suspend fun createDraftFromOperation(op: SyncQueueEntity) {
        try {
            val payload = json.parseToJsonElement(op.payloadJson).jsonObject
            val items = (payload["items"] as? JsonArray)?.toList().orEmpty()
            val lines = items.mapNotNull { element ->
                val obj = element as? JsonObject ?: return@mapNotNull null
                val itemId = JsonPick.text(obj, "inventoryItemId", "itemId").orEmpty()
                val quantity = JsonPick.count(obj, "quantity", "qty") ?: return@mapNotNull null
                val unitRial = JsonPick.number(obj, "unitPrice", "price") ?: 0L
                val productId = catalogDao.productByItemId(itemId)?.id ?: itemId
                // مبلغ payload ریال است و دامین هم ریال؛ بدون تبدیل (باگ ۱۰برابری)
                CartLine(productId = productId, quantity = quantity, unitPrice = unitRial)
            }
            if (lines.isEmpty()) return
            val now = System.currentTimeMillis()
            val subtotal = lines.sumOf { it.unitPrice * it.quantity }
            val discount = JsonPick.number(payload, "discount", "discountAmount") ?: 0L
            val total = (subtotal - discount.coerceAtMost(subtotal)).coerceAtLeast(0L)
            catalogDao.upsertDraft(
                DraftInvoiceEntity(
                    id = UUID.randomUUID().toString(),
                    localNumber = "LOCAL-${store.deviceId.takeLast(8)}-retry-${(now % 100000).toString().padStart(5, '0')}",
                    customerId = JsonPick.text(payload, "customerId").orEmpty(),
                    customerName = "",
                    customerAddress = JsonPick.text(payload, "customerAddress", "address").orEmpty(),
                    itemsJson = json.encodeToString(lines),
                    subtotal = subtotal,
                    discount = discount.coerceIn(0L, subtotal),
                    total = total,
                    notes = JsonPick.text(payload, "notes").orEmpty(),
                    status = ApiConfig.STATUS_DRAFT,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "ساخت پیش‌نویس جدید از روی عملیات ناموفق بود" + ": ${safeErrorLabel(e)}")
        }
    }

    // ------------------------------------------------------------------ پیش‌نویس فاکتور

    suspend fun saveDraft(
        draft: DraftInvoiceEntity,
        expectedAccountKey: String? = store.accountKey
    ) = accountTransitionMutex.withLock {
        check(store.isLoggedIn() && !store.accountKey.isNullOrBlank() && store.accountKey == expectedAccountKey) {
            "نشست کاربر تغییر کرده است؛ پیش‌نویس در حساب تازه ذخیره نشد."
        }
        catalogDao.upsertDraft(draft)
    }

    /**
     * ذخیرهٔ محصولی که روی خود دستگاه ساخته شده است.
     * تا زمان تأیید سرور به‌عنوان پیش‌نویس محلی باقی می‌ماند (بخش ۱۲ نقشهٔ راه).
     */
    suspend fun saveLocalProduct(
        entity: ProductEntity,
        expectedAccountKey: String? = store.accountKey
    ) = accountTransitionMutex.withLock {
        check(store.isLoggedIn() && !store.accountKey.isNullOrBlank() && store.accountKey == expectedAccountKey) {
            "نشست کاربر تغییر کرده است؛ پیش‌نویس در حساب تازه ذخیره نشد."
        }
        catalogDao.upsertProducts(listOf(entity))
    }

    suspend fun draft(
        id: String,
        expectedAccountKey: String? = store.accountKey
    ): DraftInvoiceEntity? = accountTransitionMutex.withLock {
        if (!store.isLoggedIn() || store.accountKey.isNullOrBlank() || store.accountKey != expectedAccountKey) {
            return@withLock null
        }
        catalogDao.draft(id)
    }

    suspend fun deleteDraft(id: String, expectedAccountKey: String? = store.accountKey) =
        accountTransitionMutex.withLock {
            if (!store.isLoggedIn() || store.accountKey.isNullOrBlank() || store.accountKey != expectedAccountKey) {
                return@withLock
            }
            catalogDao.deleteDraft(id)
        }

    // ------------------------------------------------------------------ دریافت‌های آنلاینِ تک‌موردی

    /**
     * ایجاد آنلاین دسته و upsert فوری پاسخ در کش. این عملیات در صف sync قرار نمی‌گیرد.
     * قفل حساب همانند سایر درخواست‌های تک‌موردی رعایت می‌شود.
     */
    suspend fun createCategory(
        name: String,
        code: String,
        parentId: String? = null,
        sort: Int? = null,
        expectedAccountKey: String? = store.accountKey
    ): CategoryEntity = withAccountTransition(expectedAccountKey) {
        val raw = api.createCategory(
            CategoryCreateRequest(
                name = name.trim(),
                code = CategoryCreateRules.normalizeCode(code),
                parentId = parentId?.trim()?.takeIf { it.isNotBlank() },
                sort = sort
            )
        )
        val entity = EntityMapper.category(raw, System.currentTimeMillis())
        check(entity.id.isNotBlank() && entity.name.isNotBlank()) {
            "پاسخ ایجاد دسته شامل شناسه یا نام نبود."
        }
        catalogDao.upsertCategories(listOf(entity))
        entity
    }

    /**
     * ایجاد آنلاین برند و upsert فوری پاسخ در کش. این عملیات هرگز به صف sync
     * اضافه نمی‌شود؛ خطای شبکه نیز به معنی ثبت آفلاین نیست.
     */
    suspend fun createBrand(
        name: String,
        expectedAccountKey: String? = store.accountKey
    ): com.hydro.salimvand.data.local.BrandEntity = withAccountTransition(expectedAccountKey) {
        val raw = api.createBrand(BrandCreateRequest(name = name.trim()))
        val entity = EntityMapper.brand(raw, System.currentTimeMillis())
        check(entity.id.isNotBlank() && entity.name.isNotBlank()) {
            "پاسخ ایجاد برند شامل شناسه یا نام نبود."
        }
        catalogDao.upsertBrands(listOf(entity))
        entity
    }

    /** ایجاد آنلاین تأمین‌کننده؛ seller و حالت آفلاین به صف نمی‌روند. */
    suspend fun createSupplier(
        name: String,
        mobile: String? = null,
        phone: String? = null,
        expectedAccountKey: String? = store.accountKey
    ): com.hydro.salimvand.data.local.SupplierEntity = withAccountTransition(expectedAccountKey) {
        val request = SupplierCreateRequest(
            name = name.trim(),
            mobile = mobile?.trim()?.takeIf { it.isNotBlank() },
            phone = phone?.trim()?.takeIf { it.isNotBlank() }
        )
        val raw = api.createSupplier(request)
        val entity = EntityMapper.supplier(raw)
        check(entity.id.isNotBlank() && entity.name.isNotBlank()) {
            "پاسخ ایجاد تأمین‌کننده شامل شناسه یا نام نبود."
        }
        catalogDao.upsertSuppliers(listOf(entity))
        entity
    }

    /** آمار کل انبار (برای کارت بالای تب محصولات) */
    suspend fun fetchInventorySummary(): InventorySummary? = try {
        EntityMapper.inventorySummary(api.inventorySummary())
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "دریافت آمار انبار ناموفق بود" + ": ${safeErrorLabel(e)}")
        null
    }

    /** تاریخچهٔ تغییرات یک قلم موجودی (آنلاین) */
    suspend fun fetchTransactions(itemId: String): List<StockTransaction> =
        api.itemTransactions(itemId).map { EntityMapper.transaction(it) }

    /** تاریخچهٔ قیمت فروش یک قلم موجودی (آنلاین، با تاریخ شمسی سرور). */
    suspend fun fetchPriceHistory(itemId: String): List<PriceHistoryEntry> =
        api.itemPriceHistory(itemId).map { EntityMapper.priceHistory(it) }

    /** ارسال اعلان یک محصول به کانال‌های فعال، با endpoint مستقیم مشابه پنل سایت. */
    suspend fun publishProduct(productId: String) = api.publishProduct(productId)

    /**
     * جست‌وجوی بارکد: اول کش محلی، بعد endpoint جدید محصول‌محور (بخش ۴ راهنمای
     * جست‌وجوی محصول)، بعد مسیر قدیمی قلم انبار برای بک‌اند‌های قبل از endpoint جدید.
     * نتیجهٔ سرور برای دفعات بعد کش می‌شود.
     *
     * بارکد ناشناخته در endpoint جدید خطا نیست ({ok:true, data:null}) → مسیر قدیمی
     * هم یک‌بار امتحان می‌شود (مثلاً کالای پنهان که جست‌وجوی موبایل نمی‌بیند) و در
     * نهایت null یعنی «پیدا نشد».
     */
    suspend fun lookupBarcode(barcode: String): ProductEntity? {
        catalogDao.productByBarcode(barcode)?.let { return it }

        // ۱) endpoint جدید: پاسخ کامل محصول؛ ارقام فارسی/عربی هم سرور نرمال می‌کند.
        //    فقط 404/405 (مسیر غایب در بک‌اند قدیمی) به مسیر قدیمی می‌افتد؛
        //    خطاهای دیگر (401/شبکه/500) همان‌طور که هست به فراخواننده پرتاب می‌شوند.
        val mobile = try {
            api.mobileProductByBarcode(barcode)
        } catch (e: ApiException) {
            if (e.statusCode == 404 || e.statusCode == 405) null else throw e
        }
        if (mobile != null) return cacheMobileBarcode(mobile)

        // ۲) مسیر قدیمی؛ خطایش نادیده گرفته می‌شود چون endpoint جدید مرجع است و
        //    «پیدا نشد» نباید به پیام خطای شبکه تبدیل شود.
        val legacyObj = runCatchingSync { api.barcodeLookup(barcode) }.getOrNull()
        if (legacyObj != null && legacyObj.isNotEmpty()) {
            val mapped = EntityMapper.product(
                legacyObj, emptyMap(), emptyMap(), buildLocationNames(), System.currentTimeMillis()
            )
            if (mapped.id.isNotBlank() || mapped.name.isNotBlank()) {
                val entity = preservePendingImage(mapped)
                runCatchingSync { catalogDao.upsertProducts(listOf(entity)) }
                return entity
            }
        }
        return null
    }

    /** نتیجهٔ endpoint بارکد موبایل → کش؛ خروجی بدون شناسه/نام نادیده گرفته می‌شود */
    private suspend fun cacheMobileBarcode(product: MobileProduct): ProductEntity? {
        val mapped = EntityMapper.mobileProduct(product, System.currentTimeMillis())
        if (mapped.id.isBlank() && mapped.name.isBlank()) return null
        // پاسخ بارکد سرور تاریخ شمسی قیمت را ندارد؛ نباید badge کش‌شده را پاک کند
        val entity = preservePendingImage(mapped)
        runCatchingSync { catalogDao.upsertProducts(listOf(entity)) }
        return entity
    }

    /**
     * جست‌وجوی هوشمند محصول: GET /mobile/products/search (بخش ۳ راهنمای جست‌وجوی
     * محصول). توکن‌محور و مستقل از ترتیب کلمات؛ سرور نرمال‌سازی فارسی/عربی/ارقام و
     * رتبه‌بندی را انجام می‌دهد. فقط صفحهٔ اول در کش insert-if-absent می‌شود تا
     * شیت جزئیات و عملیات موجودی برای محصولاتی که هنوز در کش نیستند هم کار کنند؛
     * ردیف‌های موجودِ کش بازنویسی نمی‌شوند. قفل حساب با فراخواننده است
     * (withAccountTransition در AppState) — این تابع قفل دوباره نمی‌گیرد.
     */
    suspend fun mobileProductSearch(query: String, page: Int = 1): MobileSearchPage =
        mobileSearchPage(
            api.mobileProductSearch(q = query.ifBlank { null }, page = page),
            page
        )

    /** درخواست کامل فیلتر دیالوگ؛ صفحهٔ بعدی با همین criteria ادامه می‌یابد. */
    suspend fun mobileProductSearch(
        criteria: MobileProductSearchCriteria,
        page: Int = 1
    ): MobileSearchPage = mobileSearchPage(
        api.mobileProductSearch(criteria, page = page),
        page
    )

    private suspend fun mobileSearchPage(response: MobileSearchResponse, page: Int): MobileSearchPage {
        val entities = response.rows
            .map { EntityMapper.mobileProduct(it, System.currentTimeMillis()) }
            .filter { it.id.isNotBlank() && it.name.isNotBlank() }
        if (page == 1 && entities.isNotEmpty()) {
            runCatchingSync { catalogDao.insertProductsIfAbsent(entities) }
                .onFailure { Log.w(TAG, "کش‌کردن نتیجهٔ جست‌وجوی موبایل ناموفق بود: ${safeErrorLabel(it)}") }
        }
        return MobileSearchPage(
            products = entities,
            page = response.meta.page,
            pageSize = response.meta.pageSize,
            total = response.meta.total,
            totalPages = response.meta.totalPages
        )
    }

    /** مشخصات کامل یک محصول از سرور + به‌روزرسانی کش */
    suspend fun fetchProductDetail(productId: String): ProductEntity? {
        return try {
            val obj = api.productDetail(productId)
            if (obj.isEmpty()) return catalogDao.product(productId)
            val mapped = EntityMapper.product(obj, emptyMap(), emptyMap(), buildLocationNames(), System.currentTimeMillis())
            if (mapped.id.isBlank()) return catalogDao.product(productId)
            // GET /products/:id تاریخ شمسی قیمت را ندارد؛ badge کش‌شده حفظ می‌شود
            val entity = preservePendingImage(mapped)
            catalogDao.upsertProducts(listOf(entity))
            entity
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "دریافت مشخصات محصول ناموفق بود" + ": ${safeErrorLabel(e)}")
            catalogDao.product(productId)
        }
    }

    /** جست‌وجوی سروری مشتری برای فرم فاکتور */
    suspend fun searchServerCustomers(query: String): List<com.hydro.salimvand.data.local.CustomerEntity> = try {
        val now = System.currentTimeMillis()
        api.invoiceCustomers(query)
            .map { EntityMapper.customer(it, now) }
            .filter { it.id.isNotBlank() && it.name.isNotBlank() }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "جست‌وجوی مشتری در سرور ناموفق بود" + ": ${safeErrorLabel(e)}")
        emptyList()
    }

    /**
     * گزینه‌های فرم فاکتور از GET /invoices/options: اقلام قابل فروش + مشخصات فروشگاه.
     * موفق آنلاین → در کش ذخیره می‌شود؛ ناموفق/آفلاین → از کش خوانده می‌شود تا
     * فرم قفل نماند. قرارداد: فرم فقط وقتی فعال است که این تابع غیر-null بدهد.
     */
    suspend fun loadInvoiceOptions(): InvoiceOptions? {
        val fresh = try {
            api.invoiceOptions().takeIf { it.items.isNotEmpty() }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "دریافت گزینه‌های فاکتور ناموفق بود" + ": ${safeErrorLabel(e)}")
            null
        }
        if (fresh != null) {
            runCatchingSync { syncDao.upsertState(SyncStateEntity(KEY_INVOICE_OPTIONS, encodeInvoiceOptions(fresh))) }
            // به‌روزرسانی سبک کاتالوگ از /invoices/options — برای نقش seller که
            // /inventory/items را نمی‌بیند حکم refresh کاتالوگ را دارد؛ برای بقیه
            // نقش‌ها هم price/mوجودی لحظهٔ صدور فاکتور را تازه نگه می‌دارد.
            runCatchingSync { applyInvoiceOptionsCatalog(fresh.items) }
                .onFailure { Log.w(TAG, "اعمال کاتالوگ از invoiceOptions ناموفق بود: ${safeErrorLabel(it)}") }
            return fresh
        }
        return runCatchingSync { decodeInvoiceOptions(syncDao.state(KEY_INVOICE_OPTIONS)?.stateValue.orEmpty()) }
            .getOrNull()
    }

    private fun encodeInvoiceOptions(options: InvoiceOptions): String =
        buildJsonObject {
            put("items", JsonArray(options.items))
            put("storeAddress", options.storeAddress)
            put("storePhone", options.storePhone)
            put("storeLogoUrl", options.storeLogoUrl)
        }.toString()

    private fun decodeInvoiceOptions(cached: String): InvoiceOptions? {
        if (cached.isBlank()) return null
        val obj = runCatching { json.parseToJsonElement(cached) as? JsonObject }.getOrNull()
            ?: return null
        val items = (obj["items"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        if (items.isEmpty()) return null
        fun pick(key: String): String =
            (obj[key] as? kotlinx.serialization.json.JsonPrimitive)?.content.orEmpty()
        return InvoiceOptions(
            items = items,
            storeAddress = pick("storeAddress"),
            storePhone = pick("storePhone"),
            storeLogoUrl = pick("storeLogoUrl")
        )
    }

    /**
     * مرجوعی یک ردیف فاکتور با endpoint تراکنشی پنل. سرور برای این عملیات هنوز
     * Sync command/idempotency منتشر نکرده است؛ بنابراین فقط آنلاین ثبت می‌شود و
     * پس از پاسخ موفق، فاکتور و موجودی از منبع حقیقت تازه می‌شوند.
     */
    suspend fun returnInvoiceItem(
        invoiceId: String,
        invoiceItemId: String,
        quantity: Int,
        reason: String,
        restock: Boolean
    ): com.hydro.salimvand.data.local.ServerInvoiceEntity? {
        // تنها فراخوانی تعیین‌کنندهٔ موفقیت مالی همین POST اتمی است. GETهای بعدی
        // صرفاً برای تازه‌سازی cache هستند؛ شکست‌شان نباید یک مرجوعی ثبت‌شده را
        // در UI «ناموفق» جلوه دهد یا کاربر را به تکرار یک عملیات غیر-idempotent سوق دهد.
        api.returnInvoiceItem(invoiceId, invoiceItemId, quantity, reason, restock)
        // همان payload حداقلی که warehouse نیز اجازهٔ خواندنش را دارد. این باعث
        // می‌شود نتیجهٔ مرجوعی بدون نیاز به GET کامل فاکتور هم تازه شود.
        val refreshed = invoiceReturnContext(invoiceId)
        // موجودی restock با delta pull به‌روز می‌شود؛ snapshot کامل فقط bootstrap/force است.
        runCatchingSync { pull(maxPages = 3) }
            .onFailure { Log.w(TAG, "تازه‌سازی موجودی بعد از مرجوعی ناموفق بود: ${safeErrorLabel(it)}") }
        runCatchingSync { syncInvoices(pullBeforeRefresh = false) }
            .onFailure { Log.w(TAG, "تازه‌سازی فهرست فاکتورها بعد از مرجوعی ناموفق بود: ${safeErrorLabel(it)}") }
        return refreshed
    }

    /** جزئیات یک فاکتور صادرشده: کش + تلاش آنلاین برای نسخهٔ کامل */
    suspend fun serverInvoice(id: String): com.hydro.salimvand.data.local.ServerInvoiceEntity? {
        val cached = catalogDao.serverInvoice(id)
        return try {
            val obj = api.invoiceDetail(id)
            if (obj.isEmpty()) return cached
            val entity = EntityMapper.serverInvoice(obj, System.currentTimeMillis())
            if (entity.id.isBlank()) return cached
            catalogDao.upsertServerInvoices(listOf(entity))
            entity
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "دریافت جزئیات فاکتور ناموفق بود" + ": ${safeErrorLabel(e)}")
            cached
        }
    }

    /**
     * دادهٔ حداقلی موردنیاز مرجوعی. این endpoint برای warehouse نیز مجاز است و
     * PII مشتری/پرداخت را برنمی‌گرداند. فیلدهای هویتی cache قبلی حفظ می‌شوند تا
     * بازخوانی context، کارت‌های فاکتور مدیر/حسابدار را ناقص نکند.
     */
    suspend fun invoiceReturnContext(id: String): com.hydro.salimvand.data.local.ServerInvoiceEntity? {
        val cached = catalogDao.serverInvoice(id)
        return try {
            val obj = api.invoiceReturnContext(id)
            if (obj.isEmpty()) return cached
            val remote = EntityMapper.serverInvoice(obj, System.currentTimeMillis())
            if (remote.id.isBlank()) return cached
            val entity = cached?.let {
                remote.copy(
                    customerId = it.customerId,
                    customerName = it.customerName,
                    customerPhone = it.customerPhone,
                    createdAt = it.createdAt.takeIf { value -> value > 0L } ?: remote.createdAt
                )
            } ?: remote
            catalogDao.upsertServerInvoices(listOf(entity))
            entity
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "دریافت context مرجوعی فاکتور ناموفق بود" + ": ${safeErrorLabel(e)}")
            cached
        }
    }

    /** خواندن لینک فعال با GET؛ این مسیر لینک قبلی را باطل نمی‌کند. */
    suspend fun getInvoicePublicLink(invoiceId: String): InvoicePublicLink? =
        api.getInvoicePublicLink(invoiceId)

    /**
     * صدور لینک عمومی فاکتور یک درخواست فوری و آنلاین است، نه یک Sync operation.
     * لینک/توکن در Room یا payload صف ذخیره نمی‌شود؛ UI فقط در حافظه نگهش می‌دارد.
     */
    suspend fun createInvoicePublicLink(invoiceId: String): InvoicePublicLink =
        api.createInvoicePublicLink(invoiceId)

    // ------------------------------------------------------------------ ادغام ویرایش در عملیات در صف

    /**
     * اگر محصول هنوز در صف ایجاد (product.create) است، ویرایش روی همان
     * عملیات Merge می‌شود تا چند عملیات غیرضروری ساخته نشود.
     * همان operationId حفظ می‌گردد. true یعنی ادغام شد و عملیات جدید لازم نیست.
     */
    suspend fun mergePendingProductCreate(
        localProductId: String,
        fields: Map<String, String>,
        expectedAccountKey: String? = store.accountKey
    ): Boolean = accountTransitionMutex.withLock {
        check(store.isLoggedIn() && !store.accountKey.isNullOrBlank() && store.accountKey == expectedAccountKey) {
            "نشست کاربر تغییر کرده است؛ ویرایش ثبت نشد."
        }
        mergePendingProductCreateLocked(localProductId, fields)
    }

    private suspend fun mergePendingProductCreateLocked(
        localProductId: String,
        fields: Map<String, String>
    ): Boolean {
        val product = catalogDao.product(localProductId) ?: return false
        val opId = product.pendingOperationId?.takeIf { it.isNotBlank() } ?: return false
        val op = syncDao.byOperationId(opId) ?: return false
        if (op.type != ApiConfig.OP_PRODUCT_CREATE) return false
        if (op.status != ApiConfig.STATUS_PENDING && op.status != ApiConfig.STATUS_FAILED) return false
        val now = System.currentTimeMillis()

        var updated = product
        fields.forEach { (key, value) ->
            updated = when (key) {
                "name" -> updated.copy(name = value)
                "brand" -> updated.copy(brand = value)
                "partNumber" -> updated.copy(partNumber = value)
                "barcode" -> updated.copy(barcode = value)
                "categoryId" -> updated.copy(categoryId = value)
                // ورودی ویرایش تومان است (حتی با ارقام فارسی)؛ موجودیت ریال نگه می‌دارد
                "buyPrice" -> updated.copy(
                    buyPrice = value.normalizeDigits().filter(Char::isDigit).toLongOrNull()
                        ?.let { EntityMapper.tomanToRial(it) } ?: updated.buyPrice
                )
                "sellPrice" -> updated.copy(
                    sellPrice = value.normalizeDigits().filter(Char::isDigit).toLongOrNull()
                        ?.let { EntityMapper.tomanToRial(it) } ?: updated.sellPrice
                )
                "minStock" -> updated.copy(
                    minStock = value.normalizeDigits().filter(Char::isDigit).toIntOrNull()
                        ?: updated.minStock
                )
                "stock", "initialStock" -> updated.copy(
                    stock = value.normalizeDigits().filter(Char::isDigit).toIntOrNull()
                        ?: updated.stock
                )
                "status" -> updated.copy(status = value)
                "description" -> updated.copy(description = value)
                // فاز ۳: فهرست‌ها thumbUrl را می‌خوانند؛ برای ویرایش محلی همان
                // مقدار (مشتق‌شده با قاعدهٔ سرور) در هر دو فیلد می‌نشیند
                "imageUrl" -> updated.copy(imageUrl = value, thumbUrl = EntityMapper.thumbFromImageUrl(value))
                "unit" -> updated.copy(unit = value)
                else -> updated
            }
        }

        // ادغام در payload همان عملیات (تصویر فقط محلی است و به سرور فرستاده نمی‌شود)
        val oldPayload = runCatching { json.parseToJsonElement(op.payloadJson).jsonObject }
            .getOrElse { JsonObject(emptyMap()) }
        val merged = buildJsonObject {
            oldPayload.forEach { (key, value) -> put(key, value) }
            fields.forEach { (key, value) ->
                val digits = value.normalizeDigits().filter(Char::isDigit)
                when (key) {
                    "imageUrl" -> { /* فقط محلی */ }
                    "buyPrice", "purchasePrice", "sellPrice", "salePrice", "price" -> {
                        val toman = digits.toLongOrNull()
                        if (toman != null) put(key, EntityMapper.tomanToRial(toman).toString())
                        else put(key, value)
                    }
                    "stock" -> {
                        val number = digits.toIntOrNull()
                        if (number != null) put("initialStock", number)
                    }
                    "minStock", "initialStock" -> {
                        val number = digits.toIntOrNull()
                        if (number != null) put(key, number) else put(key, value)
                    }
                    else -> put(key, value)
                }
            }
        }
        db.withTransaction {
            catalogDao.upsertProducts(listOf(updated.copy(updatedAt = now)))
            syncDao.update(
                op.copy(
                    payloadJson = merged.toString(),
                    status = ApiConfig.STATUS_PENDING,
                    attempts = 0,
                    nextRetryAt = 0,
                    lastError = null,
                    updatedAt = now
                )
            )
        }
        SyncScheduler.enqueueImmediate(context)
        return true
    }

    /**
     * خروج عادی فقط وقتی مجاز است که کاری برای sync باقی نمانده باشد؛ force=true
     * تنها پس از تأیید صریح و هشدارِ UI اجازهٔ حذف صف/پیش‌نویس را می‌دهد.
     * مقدار غیرnull یعنی خروج انجام نشد و باید همان خلاصه در UI نمایش داده شود.
     */
    suspend fun logout(
        discardPendingWork: Boolean = false,
        expectedAccountKey: String? = store.accountKey,
        beforeLocalClear: suspend () -> Unit = {}
    ): PendingLocalWork? = accountTransitionMutex.withLock {
        check(store.accountKey == expectedAccountKey) {
            "نشست کاربر تغییر کرده است؛ خروج حساب دیگری انجام نشد."
        }
        val pending = pendingLocalWork()
        if (pending.hasWork && !discardPendingWork) return@withLock pending
        // زیر همان قفل، ابتدا خروج سمت سرور و سپس پاک‌سازی محلی؛ اگر صف در این
        // فاصله تغییر کرده باشد، نشست سرور هم بی‌دلیل باطل نمی‌شود.
        beforeLocalClear()
        SyncScheduler.cancelForAccountChange(context)
        store.clearSession()
        db.clearAllTables()
        store.clearAccountIdentity()
        null
    }

    /** حذفِ دادهٔ حساب قبلی فقط پس از تأیید صریح کاربر در گفت‌وگوی تعویض حساب. */
    suspend fun discardLocalAccountDataForSwitch() = accountTransitionMutex.withLock {
        SyncScheduler.cancelForAccountChange(context)
        store.clearSession()
        db.clearAllTables()
        store.clearAccountIdentity()
        store.savedUsername = null
    }

    companion object {
        private const val TAG = "SyncRepository"
        private const val KEY_CURSOR = "cursor"
        private const val KEY_COUNTER = "operation_counter"
        private const val KEY_INVOICE_OPTIONS = "invoice_options"
        private const val KEY_BOOTSTRAP = "last_bootstrap_at"
        /** نسخهٔ bootstrap لازم برای پرکردن badge قیمت در cacheهای قدیمی. */
        private const val KEY_PRICE_DATE_BOOTSTRAP = "price_date_bootstrap_v1"
        /** نسخهٔ bootstrap لازم برای آوردن تأمین‌کنندگان روی نصب‌های قبلی اپ. */
        private const val KEY_SUPPLIER_BOOTSTRAP = "supplier_bootstrap_v1"

        /**
         * نشانهٔ دریافت یک‌بارهٔ چیدمان مکان‌ها (نصب‌های قدیمی بدون قفسه).
         * v3: با افزودن سبد به درخت مکان‌ها، نصب‌هایی که قبلاً یک‌بار این فهرست
         * را گرفته‌اند باید دوباره GET /locations را بگیرند تا سبدها دیده شوند.
         */
        private const val KEY_SHELF_LAYOUT = "shelf_layout_v3"

        /** Backoff پیشنهادی نقشهٔ راه: ۱، ۲، ۵، ۱۵، ۳۰ و ۶۰ دقیقه */
        private val BACKOFF_MS = longArrayOf(60_000L, 120_000L, 300_000L, 900_000L, 1_800_000L, 3_600_000L)

        fun backoffDelay(attempts: Int): Long {
            val index = (attempts - 1).coerceIn(0, BACKOFF_MS.lastIndex)
            return BACKOFF_MS[index]
        }

        fun titleForType(type: String?): String = when (type) {
            ApiConfig.OP_INVENTORY_RECEIVE -> "افزایش موجودی"
            ApiConfig.OP_INVENTORY_ADJUST -> "اصلاح موجودی"
            ApiConfig.OP_INVENTORY_TRANSFER -> "انتقال موجودی"
            ApiConfig.OP_INVENTORY_UPDATE_METADATA -> "ویرایش قیمت فروش"
            ApiConfig.OP_PRODUCT_CREATE -> "ایجاد محصول"
            ApiConfig.OP_PRODUCT_UPDATE -> "ویرایش محصول"
            ApiConfig.OP_INVOICE_CREATE -> "صدور فاکتور"
            ApiConfig.OP_INVOICE_PAY -> "پرداخت فاکتور"
            ApiConfig.OP_CUSTOMER_CREATE -> "ثبت مشتری"
            else -> type ?: "عملیات"
        }
    }
}

// --------------------------------------------------------------------------- نگاشت DTO به Entity

private fun ProductDto.toEntity(now: Long, serverStock: Int? = null, itemId: String = ""): ProductEntity =
    ProductEntity(
        id = id,
        name = name,
        code = code.orEmpty(),
        partNumber = partNumber.orEmpty(),
        barcode = barcode.orEmpty(),
        categoryId = categoryId.orEmpty(),
        brand = brand.orEmpty(),
        supplierId = supplierId.orEmpty(),
        shelf = shelfId ?: locationId.orEmpty(),
        buyPrice = buyPrice.asLongOrNull() ?: 0L,
        sellPrice = (sellPrice ?: price).asLongOrNull() ?: 0L,
        stock = serverStock ?: ((stock ?: quantity).asIntOrNull() ?: 0),
        minStock = minStock.asIntOrNull() ?: 0,
        unit = unit ?: "عدد",
        status = status ?: "active",
        itemId = itemId,
        locationId = locationId.orEmpty(),
        imageUrl = imageUrl ?: image.orEmpty(),
        thumbUrl = thumbUrl.orEmpty()
            .ifBlank { EntityMapper.thumbFromImageUrl(imageUrl ?: image.orEmpty()) },
        updatedAt = now,
        deletedAt = if (deletedAt.isNullOrBlank()) null else now,
        isLocalDraft = false
    )

private fun CategoryDto.toEntity(now: Long): CategoryEntity =
    CategoryEntity(
        id = id,
        name = name,
        icon = safeIcon(icon),
        updatedAt = now,
        deletedAt = if (deletedAt.isNullOrBlank()) null else now,
        code = code.orEmpty(),
        parentId = parentId?.takeIf { it.isNotBlank() },
        sort = sort ?: 0
    )

private fun CustomerDto.toEntity(now: Long): CustomerEntity =
    CustomerEntity(
        id = id,
        name = name,
        phone = phoneValue.orEmpty(),
        address = address.orEmpty(),
        notes = notes.orEmpty(),
        balance = balance ?: 0L,
        updatedAt = now,
        deletedAt = if (deletedAt.isNullOrBlank()) null else now
    )

private fun safeIcon(raw: String?): String = EntityMapper.categoryIconFor(null, raw)
