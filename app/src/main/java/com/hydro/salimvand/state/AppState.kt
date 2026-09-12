package com.hydro.salimvand.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.hydro.salimvand.data.CartLine
import com.hydro.salimvand.data.CategoryIcon
import com.hydro.salimvand.data.ProductStatus
import com.hydro.salimvand.data.SecureStore
import com.hydro.salimvand.data.ServiceLocator
import com.hydro.salimvand.data.SyncRepository
import com.hydro.salimvand.data.local.ProductEntity
import com.hydro.salimvand.data.remote.ApiConfig
import com.hydro.salimvand.data.remote.ApiException
import com.hydro.salimvand.data.remote.OperationPayloads
import com.hydro.salimvand.data.Category
import com.hydro.salimvand.data.ConflictDecision
import com.hydro.salimvand.data.Customer
import com.hydro.salimvand.data.SyncConflict
import com.hydro.salimvand.data.DemoData
import com.hydro.salimvand.data.OperationLog
import com.hydro.salimvand.data.PaymentMethod
import com.hydro.salimvand.data.Product
import com.hydro.salimvand.data.ProductDraft
import com.hydro.salimvand.data.Shelf
import com.hydro.salimvand.data.StockMode
import com.hydro.salimvand.data.StockReason
import com.hydro.salimvand.data.SyncStatus
import com.hydro.salimvand.util.money
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.hydro.salimvand.data.local.DraftInvoiceEntity
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import kotlin.random.Random

/** تب‌های اصلی اپلیکیشن — فقط سه بخش پرکاربرد */
enum class AppTab { PRODUCTS, INVOICE, CREATE }

/** وضعیت ورود کاربر */
enum class AuthState { LOGGED_OUT, LOGGING_IN, LOGGED_IN }

/** شیت‌های بازشونده */
sealed class AppSheetState {
    data class Stock(val productId: String, val mode: StockMode = StockMode.RECEIVE) : AppSheetState()
    object ProductPicker : AppSheetState()
    object CustomerPicker : AppSheetState()
    /** صف عملیات و تضادهای همگام‌سازی */
    object Queue : AppSheetState()
}

/**
 * نگه‌دارندهٔ وضعیت کل اپلیکیشن.
 *
 * ارسال عملیات‌ها با WorkManager و POST /api/v1/sync/operations انجام می‌شود و
 * در زمانی که برنامه جلوی صفحه است، هر ۱۵ ثانیه وضعیت با سرور مبادله می‌گردد
 * (رفتار رِیل‌تایم). قراردادها (operationId ثابت، نوع عملیات، وضعیت‌ها و تضادها)
 * مطابق نقشهٔ راه و کاتالوگ رسمی API است.
 */
/** فاصلهٔ نوسازیِ پیوسته (میلی‌ثانیه) — رفتار رِیل‌تایم هنگامی که برنامه جلوی صفحه است */
private const val REALTIME_POLL_MS = 15_000L

class AppState(private val scope: CoroutineScope) {

    // ---------- پوسته و ناوبری ----------
    var darkTheme by mutableStateOf(false)
        private set
    var tab by mutableStateOf(AppTab.PRODUCTS)
    var activeSheet by mutableStateOf<AppSheetState?>(null)
        private set
    var toast by mutableStateOf<String?>(null)
        private set

    // ---------- داده ----------
    var products by mutableStateOf(DemoData.products)
        private set

    val categories = mutableStateListOf<Category>().apply { addAll(DemoData.categories) }
    val shelves = mutableStateListOf<Shelf>().apply { addAll(DemoData.shelves) }
    val customers = mutableStateListOf<Customer>().apply { addAll(DemoData.customers) }

    /** صف عملیات محلی (SyncQueue) */
    val operations = mutableStateListOf<OperationLog>()

    // ---------- فاکتور ----------
    val cart = mutableStateListOf<CartLine>()
    var customer by mutableStateOf<Customer?>(null)
    var paymentMethod by mutableStateOf(PaymentMethod.CASH)
    var invoiceNotes by mutableStateOf("")
    var draftNumber by mutableStateOf<String?>(null)
        private set
    var officialNumber by mutableStateOf<String?>(null)
        private set
    var invoiceStatus by mutableStateOf(SyncStatus.NONE)
        private set
    var paymentStatus by mutableStateOf(SyncStatus.NONE)
        private set
    var lastInvoiceTotal by mutableStateOf(0L)
        private set

    /** شناسهٔ فاکتور در سرور — فقط بعد از تأیید invoice.create مقدار می‌گیرد */
    var lastInvoiceServerId by mutableStateOf<String?>(null)
        private set

    private var lastDraftId: String? = null

    /** برای ذخیرهٔ خطوط سبد در پیش‌نویس محلی */
    private val draftJson = Json { }

    /** تضادهای همگام‌سازی (بخش ۱۵ نقشهٔ راه) */
    val conflicts = mutableStateListOf<SyncConflict>()
    var isRefreshing by mutableStateOf(false)
        private set

    // ---------- احراز هویت ----------
    private val storeOrNull: SecureStore?
        get() = if (ServiceLocator.isReady()) ServiceLocator.store() else null

    private val repositoryOrNull: SyncRepository?
        get() = if (ServiceLocator.isReady()) ServiceLocator.repository() else null

    var authState by mutableStateOf(
        if (repositoryOrNull?.isLoggedIn() == true) AuthState.LOGGED_IN else AuthState.LOGGED_OUT
    )
        private set
    /** آیا دادهٔ واقعی (یا نتیجهٔ قطعی همگام‌سازی) آماده است؟ برای نمایش اسکلتون */
    var dataLoaded by mutableStateOf(false)
        private set

    var authError by mutableStateOf<String?>(null)
        private set

    // ---------- ورود سریع ----------
    /** نام کاربریِ ذخیره‌شده (فقط برای پر کردن خودکار فرم) */
    val rememberedUsername: String get() = storeOrNull?.savedUsername.orEmpty()
    val rememberedPassword: String get() = storeOrNull?.savedPassword.orEmpty()
    val rememberCredentials: Boolean get() = storeOrNull?.rememberCredentials ?: true

    fun forgetCredentials() {
        storeOrNull?.clearCredentials()
        storeOrNull?.rememberCredentials = false
    }

    init {
        if (authState == AuthState.LOGGED_IN) {
            observeLocalData()
            refreshProducts(silent = true)
        }
    }

    // ---------- شناسه‌ها ----------
    val deviceId: String = "android-${UUID.randomUUID()}"
    private var operationCounter = 0
    private var invoiceCounter = 0

    val pendingCount: Int
        get() = operations.count {
            it.status == SyncStatus.PENDING || it.status == SyncStatus.SENDING ||
                it.status == SyncStatus.CONFLICT || it.status == SyncStatus.FAILED
        }

    /** تعداد تضادهای باز — باید در رابط دیده شوند و هرگز خودکار حل نشوند */
    val openConflictCount: Int get() = conflicts.count { it.isOpen }

    val cartCount: Int get() = cart.sumOf { it.quantity }
    val cartTotal: Long get() = cart.sumOf { it.unitPrice * it.quantity }

    // ---------- اقدامات عمومی ----------
    fun toggleTheme() {
        darkTheme = !darkTheme
        showToast(if (darkTheme) "پوستهٔ تاریک فعال شد." else "پوستهٔ روشن فعال شد.")
    }

    fun showToast(message: String) {
        toast = message
    }

    fun dismissToast() {
        toast = null
    }

    fun openSheet(sheet: AppSheetState) {
        activeSheet = sheet
    }

    fun closeSheet() {
        activeSheet = null
    }

    fun productById(id: String): Product? = products.firstOrNull { it.id == id }
    fun categoryById(id: String): Category? = categories.firstOrNull { it.id == id }

    // ---------- موجودی ----------
    /**
     * ثبت تغییر موجودی. هر تغییر یک Command مستقل با operationId یکتاست و
     * در Retryها همان operationId حفظ می‌شود.
     */
    fun submitStockChange(
        productId: String,
        mode: StockMode,
        quantity: Int,
        reason: StockReason,
        note: String,
        destination: String?
    ): Boolean {
        val product = productById(productId) ?: return false
        val delta = when (mode) {
            StockMode.RECEIVE -> quantity
            StockMode.ADJUST -> -quantity
            StockMode.TRANSFER -> 0
        }
        if (mode != StockMode.TRANSFER && product.stock + delta < 0) {
            showToast("موجودی نمی‌تواند منفی شود.")
            return false
        }
        val newShelf = if (mode == StockMode.TRANSFER && !destination.isNullOrBlank()) {
            destination
        } else {
            product.shelf
        }

        // نمایش خوش‌بینانهٔ محلی؛ مقدار قطعی بعد از تأیید سرور اعمال می‌شود
        updateProduct(productId) {
            it.copy(stock = it.stock + delta, shelf = newShelf, syncStatus = SyncStatus.PENDING)
        }

        val title = when (mode) {
            StockMode.RECEIVE -> "دریافت ${quantity.farsi()} ${product.unit} ${product.name}"
            StockMode.ADJUST -> "اصلاح ${quantity.farsi()} ${product.unit} ${product.name}"
            StockMode.TRANSFER -> "انتقال ${product.name} به قفسهٔ ${newShelf.farsi()}"
        }

        val repository = repositoryOrNull
        if (repository == null) {
            // حالت نمونه (بدون اتصال به سرور)
            enqueue(mode.operationType, title) {
                updateProduct(productId) { it.copy(syncStatus = SyncStatus.APPLIED) }
                showToast("$title ثبت شد.")
                clearStatusLater(productId)
            }
            showToast("عملیات در صف همگام‌سازی قرار گرفت.")
            return true
        }

        if (product.itemId.isBlank()) {
            // سرور منبع حقیقت است؛ بدون شناسهٔ آیتم موجودی نمی‌توان عملیات معتبر فرستاد
            updateProduct(productId) {
                it.copy(stock = it.stock - delta, shelf = product.shelf, syncStatus = SyncStatus.NONE)
            }
            showToast("این کالا هنوز شناسهٔ موجودی سرور را ندارد؛ پس از همگام‌سازی دوباره تلاش کنید.")
            return false
        }

        val detail = if (note.isBlank()) reason.label else "${reason.label} — $note"
        val locationId = shelves.firstOrNull { it.code == newShelf || it.name == newShelf }?.id?.takeIf { it.isNotBlank() } ?: newShelf
        val payload = when (mode) {
            StockMode.RECEIVE -> OperationPayloads.inventoryReceive(product.itemId, quantity, detail)
            StockMode.ADJUST -> OperationPayloads.inventoryAdjust(product.itemId, -quantity, detail)
            StockMode.TRANSFER -> OperationPayloads.inventoryTransfer(product.itemId, locationId)
        }

        scope.launch {
            try {
                // operationId در خود مخزن ساخته می‌شود و در همهٔ تلاش‌ها ثابت می‌ماند
                repository.enqueue(
                    type = mode.operationType,
                    payload = payload,
                    title = title,
                    relatedId = productId
                )
                showToast("عملیات در صف همگام‌سازی قرار گرفت.")
                // ارسال بی‌درنگ به سرور و دریافت مقدار قطعی (رِیل‌تایم)
                runCatching { repository.pushNow() }
            } catch (e: Exception) {
                updateProduct(productId) {
                    it.copy(stock = it.stock - delta, shelf = product.shelf, syncStatus = SyncStatus.FAILED)
                }
                showToast("ثبت عملیات ناموفق بود: ${errorMessage(e)}")
            }
        }
        return true
    }

    // ---------- ایجاد محصول ----------
    fun createProduct(draft: ProductDraft): Boolean {
        val id = "local-${System.currentTimeMillis()}"
        val codeNumber = 1000 + products.size + 1
        val product = Product(
            id = id,
            name = draft.name.trim(),
            code = "PRD-$codeNumber",
            partNumber = draft.partNumber.trim().ifBlank { "—" },
            barcode = draft.barcode.trim().ifBlank { generateBarcode() },
            categoryId = draft.categoryId,
            brand = draft.brand.trim().ifBlank { "بدون برند" },
            shelf = draft.shelf.ifBlank { shelves.first().code },
            buyPrice = draft.buyPrice.filter(Char::isDigit).toLongOrNull() ?: 0L,
            sellPrice = draft.sellPrice.filter(Char::isDigit).toLongOrNull() ?: 0L,
            stock = draft.stock.filter(Char::isDigit).toIntOrNull() ?: 0,
            minStock = draft.minStock.filter(Char::isDigit).toIntOrNull() ?: 0,
            status = draft.status,
            syncStatus = SyncStatus.PENDING,
            isLocalDraft = true
        )
        products = listOf(product) + products

        val repository = repositoryOrNull
        if (repository == null) {
            // حالت نمونه (بدون اتصال به سرور)
            enqueue("product.create", "ایجاد محصول ${product.name}") {
                updateProduct(id) { it.copy(isLocalDraft = false, syncStatus = SyncStatus.APPLIED) }
                showToast("محصول «${product.name}» در سرور ثبت شد.")
                clearStatusLater(id)
            }
            showToast("محصول جدید در صف ارسال قرار گرفت.")
            return true
        }

        scope.launch {
            try {
                val operationId = repository.enqueue(
                    type = ApiConfig.OP_PRODUCT_CREATE,
                    payload = OperationPayloads.productCreate(
                        name = product.name,
                        categoryId = product.categoryId.ifBlank { null },
                        partNumber = product.partNumber.takeIf { it.isNotBlank() && it != "—" },
                        barcode = product.barcode.takeIf { it.isNotBlank() },
                        buyPrice = product.buyPrice.takeIf { it > 0 },
                        sellPrice = product.sellPrice.takeIf { it > 0 },
                        initialStock = product.stock.takeIf { it > 0 },
                        locationId = shelves.firstOrNull { it.code == product.shelf || it.name == product.shelf }
                            ?.id?.takeIf { it.isNotBlank() },
                        minStock = product.minStock.takeIf { it > 0 },
                        description = null
                    ),
                    title = "ایجاد محصول ${product.name}",
                    relatedId = id
                )
                // پیش‌نویس محلی تا تأیید سرور در پایگاه داده می‌ماند
                repository.saveLocalProduct(
                    ProductEntity(
                        id = id,
                        name = product.name,
                        code = product.code,
                        partNumber = product.partNumber,
                        barcode = product.barcode,
                        categoryId = product.categoryId,
                        brand = product.brand,
                        shelf = product.shelf,
                        buyPrice = product.buyPrice,
                        sellPrice = product.sellPrice,
                        stock = product.stock,
                        minStock = product.minStock,
                        status = product.status.name.lowercase(),
                        updatedAt = System.currentTimeMillis(),
                        isLocalDraft = true,
                        pendingOperationId = operationId
                    )
                )
                showToast("محصول جدید در صف ارسال قرار گرفت.")
                repository.pushNow()
            } catch (e: Exception) {
                updateProduct(id) { it.copy(syncStatus = SyncStatus.FAILED) }
                showToast("ثبت محصول ناموفق بود: ${errorMessage(e)}")
            }
        }
        return true
    }

    /** ویرایش محصول: فقط فیلدهای تغییر یافته به‌صورت Command ارسال می‌شود */
    fun updateProductOnServer(productId: String, fields: Map<String, String>) {
        val repository = repositoryOrNull ?: return
        scope.launch {
            try {
                repository.enqueue(
                    type = ApiConfig.OP_PRODUCT_UPDATE,
                    payload = OperationPayloads.productUpdate(productId, fields),
                    title = "ویرایش محصول",
                    relatedId = productId
                )
                showToast("ویرایش در صف ارسال قرار گرفت.")
                repository.pushNow()
            } catch (e: Exception) {
                showToast("ثبت ویرایش ناموفق بود: ${errorMessage(e)}")
            }
        }
    }

    // ---------- فاکتور ----------
    fun addToCart(product: Product, quantity: Int = 1) {
        val max = product.stock.coerceAtLeast(1)
        val index = cart.indexOfFirst { it.productId == product.id }
        if (index >= 0) {
            val line = cart[index]
            cart[index] = line.copy(quantity = (line.quantity + quantity).coerceAtMost(max))
        } else {
            cart.add(CartLine(product.id, quantity.coerceAtMost(max), product.sellPrice))
        }
    }

    fun setCartQuantity(productId: String, quantity: Int) {
        val index = cart.indexOfFirst { it.productId == productId }
        if (index < 0) return
        if (quantity <= 0) {
            cart.removeAt(index)
            return
        }
        val max = productById(productId)?.stock?.coerceAtLeast(1) ?: Int.MAX_VALUE
        cart[index] = cart[index].copy(quantity = quantity.coerceAtMost(max))
    }

    fun removeFromCart(productId: String) {
        cart.removeAll { it.productId == productId }
    }

    fun selectCustomer(customer: Customer) {
        this.customer = customer
        closeSheet()
        showToast("مشتری «${customer.name}» انتخاب شد.")
    }

    /**
     * ثبت فاکتور: ابتدا پیش‌نویس محلی با شمارهٔ موقت، و فقط بعد از تأیید سرور
     * شمارهٔ رسمی صادر می‌شود.
     */
    fun submitInvoice() {
        if (cart.isEmpty()) {
            showToast("سبد خرید خالی است.")
            return
        }
        if (invoiceStatus == SyncStatus.PENDING || invoiceStatus == SyncStatus.SENDING) {
            showToast("فاکتور در حال ارسال است؛ کمی صبر کنید.")
            return
        }
        invoiceCounter += 1
        val temp = "local-${deviceId.takeLast(8)}-${invoiceCounter.toString().padStart(4, '0')}"
        draftNumber = temp
        invoiceStatus = SyncStatus.PENDING
        officialNumber = null
        paymentStatus = SyncStatus.NONE
        lastInvoiceServerId = null
        val lines = cart.toList()
        val total = lines.sumOf { it.unitPrice * it.quantity }
        lastInvoiceTotal = total

        val repository = repositoryOrNull
        if (repository == null) {
            // حالت نمونه (بدون اتصال به سرور)
            enqueue("invoice.create", "صدور فاکتور ${lines.size} قلمی") {
                invoiceStatus = SyncStatus.APPLIED
                officialNumber = "SLM-${(1400 + invoiceCounter)}-${(1000 + invoiceCounter)}"
                cart.clear()
                customer = null
                invoiceNotes = ""
                showToast("فاکتور با شمارهٔ $officialNumber صادر شد.")
                scope.launch {
                    delay(3400)
                    invoiceStatus = SyncStatus.NONE
                    draftNumber = null
                    officialNumber = null
                }
            }
            showToast("پیش‌نویس فاکتور ثبت شد؛ شمارهٔ رسمی بعد از تأیید سرور نمایش داده می‌شود.")
            return
        }

        // حالت واقعی: هر قلم باید شناسهٔ آیتم موجودیِ سرور را داشته باشد
        val items = lines.mapNotNull { line ->
            val itemId = productById(line.productId)?.itemId
            if (itemId.isNullOrBlank()) null else Triple(itemId, line.quantity, line.unitPrice)
        }
        if (items.size != lines.size) {
            invoiceStatus = SyncStatus.NONE
            draftNumber = null
            showToast("یکی از کالاها شناسهٔ موجودیِ سرور را ندارد؛ پس از همگام‌سازی دوباره تلاش کنید.")
            return
        }

        scope.launch {
            try {
                // پیش‌نویس محلی: تا تأیید سرور رسمی نیست (بخش ۱۱ نقشهٔ راه)
                val draftId = UUID.randomUUID().toString()
                val draft = DraftInvoiceEntity(
                    id = draftId,
                    localNumber = temp,
                    customerId = customer?.id.orEmpty(),
                    customerName = customer?.name.orEmpty(),
                    itemsJson = draftJson.encodeToString(lines),
                    total = total,
                    notes = invoiceNotes,
                    paymentMethod = paymentMethod.apiValue,
                    status = ApiConfig.STATUS_PENDING
                )
                repository.saveDraft(draft)
                val operationId = repository.enqueue(
                    type = ApiConfig.OP_INVOICE_CREATE,
                    payload = OperationPayloads.invoiceCreate(
                        items = items,
                        customerId = customer?.id,
                        notes = invoiceNotes.ifBlank { null }
                    ),
                    title = "صدور فاکتور ${lines.size} قلمی",
                    relatedId = draftId
                )
                repository.saveDraft(draft.copy(operationId = operationId))
                lastDraftId = draftId
                showToast("پیش‌نویس فاکتور ثبت شد؛ شمارهٔ رسمی بعد از تأیید سرور نمایش داده می‌شود.")
                // ارسال بی‌درنگ
                repository.pushNow()
            } catch (e: Exception) {
                invoiceStatus = SyncStatus.FAILED
                showToast("ثبت فاکتور ناموفق بود: ${errorMessage(e)}")
            }
        }
    }

    /**
     * پرداخت فاکتور: فقط بعد از این‌که invoice.create در سرور با موفقیت ثبت شد
     * ارسال می‌شود (بخش ۱۱ نقشهٔ راه).
     */
    fun submitPayment() {
        if (paymentStatus == SyncStatus.PENDING || paymentStatus == SyncStatus.SENDING) {
            showToast("پرداخت در حال ارسال است؛ کمی صبر کنید.")
            return
        }
        val repository = repositoryOrNull
        if (repository == null) {
            // حالت نمونه (بدون اتصال به سرور)
            val demoNumber = officialNumber
            if (demoNumber == null || invoiceStatus != SyncStatus.APPLIED) {
                showToast("ابتدا باید فاکتور در سرور ثبت شود.")
                return
            }
            val amount = lastInvoiceTotal
            paymentStatus = SyncStatus.PENDING
            enqueue("invoice.pay", "پرداخت فاکتور $demoNumber") {
                paymentStatus = SyncStatus.APPLIED
                showToast("پرداخت ${amount.money()} تومان با روش «${paymentMethod.label}» ثبت شد.")
                scope.launch {
                    delay(3400)
                    paymentStatus = SyncStatus.NONE
                }
            }
            return
        }

        // حالت واقعی: پرداخت فقط بعد از Applied شدن invoice.create ارسال می‌شود
        val invoiceId = lastInvoiceServerId
        if (invoiceId.isNullOrBlank() || invoiceStatus != SyncStatus.APPLIED) {
            showToast("پرداخت فقط بعد از ثبت قطعی فاکتور در سرور ممکن است.")
            return
        }
        val amount = lastInvoiceTotal
        paymentStatus = SyncStatus.PENDING
        scope.launch {
            try {
                repository.enqueue(
                    type = ApiConfig.OP_INVOICE_PAY,
                    payload = OperationPayloads.invoicePay(invoiceId, amount, paymentMethod.apiValue),
                    title = "پرداخت فاکتور ${officialNumber ?: draftNumber.orEmpty()}",
                    relatedId = lastDraftId.orEmpty()
                )
                showToast("پرداخت ثبت شد و در صف ارسال قرار گرفت.")
                repository.pushNow()
            } catch (e: Exception) {
                paymentStatus = SyncStatus.FAILED
                showToast("ثبت پرداخت ناموفق بود: ${errorMessage(e)}")
            }
        }
    }

    // ---------- تضادها ----------
    /** ثبت یک تضاد نمونه برای تست رابط کاربری */
    fun simulateConflict() {
        val id = "conf-${System.currentTimeMillis()}"
        conflicts.add(
            0,
            SyncConflict(
                id = id,
                operationId = nextOperationId("inventory.adjust"),
                type = "inventory.adjust",
                code = "STOCK_MISMATCH",
                title = "موجودی این کالا در دستگاه دیگر تغییر کرده است",
                serverStateJson = "{\"stock\": 12, \"updatedAt\": \"${System.currentTimeMillis()}\"}"
            )
        )
        showToast("یک تضاد نمونه ثبت شد.")
    }

    /**
     * حل تضاد: تا زمانی که سرور تصمیم را نپذیرد، تضاد به‌صورت محلی resolved نمی‌شود
     * و با Last-Write-Wins ساده حل نمی‌گردد.
     */
    fun resolveConflict(id: String, decision: ConflictDecision) {
        val index = conflicts.indexOfFirst { it.id == id }
        if (index < 0) return
        if (conflicts[index].status != "open") return

        val repository = repositoryOrNull
        if (repository == null) {
            // حالت نمونه (بدون اتصال به سرور)
            scope.launch {
                conflicts[index] = conflicts[index].copy(status = "resolving")
                delay(850)
                conflicts[index] = conflicts[index].copy(
                    status = "resolved",
                    resolution = decision.apiValue
                )
                showToast("تصمیم «${decision.label}» برای سرور ارسال شد.")
                delay(2600)
                conflicts.removeAll { it.id == id }
            }
            return
        }

        scope.launch {
            val current = conflicts.indexOfFirst { it.id == id }
            if (current < 0) return@launch
            conflicts[current] = conflicts[current].copy(status = "resolving")
            try {
                // تا زمانی که سرور تصمیم را نپذیرد، تضاد محلاً حل‌شده تلقی نمی‌شود
                repository.resolveConflict(id, decision.apiValue)
                showToast("تصمیم «${decision.label}» ثبت شد؛ نتیجه از سرور دریافت می‌شود.")
                repository.refreshConflicts()
                repository.pushNow()
            } catch (e: Exception) {
                val retry = conflicts.indexOfFirst { it.id == id }
                if (retry >= 0) conflicts[retry] = conflicts[retry].copy(status = "open")
                showToast("ثبت تصمیم ناموفق بود: ${errorMessage(e)}")
            }
        }
    }

    // ---------- ورود و خروج ----------
    fun login(username: String, password: String, remember: Boolean = true) {
        if (authState == AuthState.LOGGING_IN) return
        val repository = repositoryOrNull
        if (repository == null) {
            showToast("لایهٔ داده آماده نیست.")
            return
        }
        authError = null
        authState = AuthState.LOGGING_IN
        scope.launch {
            try {
                repository.login(username, password)
                // ذخیرهٔ امنِ اطلاعات ورود فقط بعد از موفقیت (در Keystore، نه در بکاپ)
                val store = storeOrNull
                if (store != null) {
                    store.rememberCredentials = remember
                    if (remember) {
                        store.savedUsername = username
                        store.savedPassword = password
                    } else {
                        store.clearCredentials()
                    }
                }
                authState = AuthState.LOGGED_IN
                observeLocalData()
                showToast("ورود موفق؛ در حال دریافت اطلاعات از سرور…")
                refreshProducts(silent = true)
            } catch (e: Exception) {
                authState = AuthState.LOGGED_OUT
                authError = loginErrorMessage(e)
            }
        }
    }

    fun logout() {
        stopRealtimePolling()
        dataLoaded = false
        scope.launch {
            repositoryOrNull?.logout()
            authState = AuthState.LOGGED_OUT
            authError = null
            operations.clear()
            conflicts.clear()
            cart.clear()
            products = DemoData.products
            showToast("خروج انجام شد.")
        }
    }

    /** مشاهدهٔ جداول محلی (Room) و انعکاس آن‌ها در رابط کاربری */
    // ------------------------------------------------------------------ رِیل‌تایم

    /**
     * نوسازیِ پیوسته: هر ۱۵ ثانیه، در صورتی که برنامه جلوی صفحه باشد،
     * عملیات‌های در صف ارسال و موجودیِ قطعی از سرور دریافت می‌شود.
     * این یعنی تغییرِ پنل مدیریت روی گوشی دیده می‌شود و برعکس.
     */
    private var pollingJob: Job? = null

    private fun startRealtimePolling() {
        if (pollingJob?.isActive == true) return
        pollingJob = scope.launch {
            while (isActive) {
                delay(REALTIME_POLL_MS)
                if (authState != AuthState.LOGGED_IN) continue
                if (!AppForeground.visible) continue
                val repository = repositoryOrNull ?: continue
                // خطاها در خود مخزن ثبت می‌شوند؛ صف دست‌نخورده می‌ماند
                runCatching { repository.pushNow() }
            }
        }
    }

    private fun stopRealtimePolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    private fun observeLocalData() {
        val repository = repositoryOrNull ?: return
        startRealtimePolling()
        scope.launch {
            repository.observeProducts().collect { list ->
                val bootstrapped = repository.hasBootstrapped()
                if (list.isNotEmpty() || bootstrapped) {
                    products = list.map { it.toProduct() }
                    dataLoaded = true
                }
            }
        }
        scope.launch {
            repository.observeCategories().collect { list ->
                if (list.isNotEmpty()) {
                    categories.clear()
                    categories.addAll(
                        list.map {
                            Category(
                                id = it.id,
                                name = it.name,
                                icon = runCatching { CategoryIcon.valueOf(it.icon) }.getOrDefault(CategoryIcon.ALL)
                            )
                        }
                    )
                }
            }
        }
        scope.launch {
            repository.observeShelves().collect { list ->
                if (list.isNotEmpty()) {
                    shelves.clear()
                    shelves.addAll(list.map { Shelf(code = it.code.ifBlank { it.name }, name = it.name, id = it.id) })
                }
            }
        }
        scope.launch {
            repository.observeDrafts().collect { list ->
                // آخرین پیش‌نویس وضعیتِ فاکتور را تعیین می‌کند
                val latest = list.firstOrNull() ?: return@collect
                draftNumber = latest.localNumber
                officialNumber = latest.officialNumber
                lastInvoiceServerId = latest.serverInvoiceId
                lastInvoiceTotal = latest.total
                invoiceStatus = when (latest.status) {
                    ApiConfig.STATUS_APPLIED -> SyncStatus.APPLIED
                    ApiConfig.STATUS_CONFLICT -> SyncStatus.CONFLICT
                    ApiConfig.STATUS_FAILED -> SyncStatus.FAILED
                    ApiConfig.STATUS_SENDING -> SyncStatus.SENDING
                    ApiConfig.STATUS_WAITING_AUTH -> SyncStatus.WAITING_AUTH
                    ApiConfig.STATUS_PENDING, ApiConfig.STATUS_DRAFT -> SyncStatus.PENDING
                    else -> SyncStatus.NONE
                }
            }
        }
        scope.launch {
            repository.observeCustomers().collect { list ->
                if (list.isNotEmpty()) {
                    customers.clear()
                    customers.addAll(
                        list.map { Customer(id = it.id, name = it.name, phone = it.phone, balance = it.balance) }
                    )
                }
            }
        }
        scope.launch {
            repository.observeQueue().collect { list ->
                operations.clear()
                operations.addAll(
                    list.map { entity ->
                        OperationLog(
                            operationId = entity.operationId,
                            type = entity.type,
                            title = entity.title.ifBlank { SyncRepository.titleForType(entity.type) },
                            status = statusFrom(entity.status),
                            createdAt = entity.createdAt
                        )
                    }
                )
                applyOperationStatuses(list)
            }
        }
        scope.launch {
            repository.observeOpenConflicts().collect { list ->
                conflicts.clear()
                conflicts.addAll(
                    list.map { entity ->
                        SyncConflict(
                            id = entity.id,
                            operationId = entity.operationId,
                            type = entity.type.orEmpty(),
                            code = entity.code.orEmpty(),
                            title = entity.title,
                            serverStateJson = entity.serverStateJson,
                            status = entity.status,
                            resolution = entity.resolutionJson,
                            createdAt = entity.createdAt
                        )
                    }
                )
            }
        }
    }

    /**
     * وضعیت عملیات‌های جاری را روی کارت محصول منعکس می‌کند.
     * مقدار قطعی موجودی فقط از سرور می‌آید؛ این فقط نمایش وضعیت است.
     */
    private fun applyOperationStatuses(list: List<com.hydro.salimvand.data.local.SyncQueueEntity>) {
        val active = list.filter {
            it.relatedId.isNotBlank() && it.status != ApiConfig.STATUS_APPLIED
        }
        if (active.isEmpty()) {
            products = products.map {
                if (it.syncStatus != SyncStatus.NONE) it.copy(syncStatus = SyncStatus.NONE) else it
            }
            return
        }
        val statusByProduct = active.groupBy { it.relatedId }.mapValues { (_, items) ->
            val statuses = items.map { statusFrom(it.status) }
            when {
                statuses.any { it == SyncStatus.CONFLICT } -> SyncStatus.CONFLICT
                statuses.any { it == SyncStatus.FAILED } -> SyncStatus.FAILED
                statuses.any { it == SyncStatus.SENDING } -> SyncStatus.SENDING
                statuses.any { it == SyncStatus.WAITING_AUTH } -> SyncStatus.WAITING_AUTH
                else -> SyncStatus.PENDING
            }
        }
        products = products.map { product ->
            val status = statusByProduct[product.id]
            if (status != null) {
                product.copy(syncStatus = status)
            } else if (product.syncStatus != SyncStatus.NONE) {
                product.copy(syncStatus = SyncStatus.NONE)
            } else {
                product
            }
        }
    }

    private fun statusFrom(value: String): SyncStatus = when (value) {
        ApiConfig.STATUS_DRAFT -> SyncStatus.DRAFT
        ApiConfig.STATUS_PENDING -> SyncStatus.PENDING
        ApiConfig.STATUS_SENDING -> SyncStatus.SENDING
        ApiConfig.STATUS_APPLIED -> SyncStatus.APPLIED
        ApiConfig.STATUS_CONFLICT -> SyncStatus.CONFLICT
        ApiConfig.STATUS_FAILED -> SyncStatus.FAILED
        ApiConfig.STATUS_WAITING_AUTH -> SyncStatus.WAITING_AUTH
        else -> SyncStatus.NONE
    }

    /** وقتی سرور اعلام می‌کند توکن دیگر معتبر نیست، کاربر باید دوباره وارد شود */
    private fun handleUnauthorized() {
        if (authState == AuthState.LOGGED_IN) {
            stopRealtimePolling()
            dataLoaded = false
            authState = AuthState.LOGGED_OUT
            showToast("نشست منقضی شده؛ برای ادامه دوباره وارد شوید.")
        }
    }

    private fun loginErrorMessage(e: Exception): String = when (e) {
        is ApiException -> when (e.statusCode) {
            401, 403 -> "نام کاربری یا رمز عبور اشتباه است."
            in 500..599 -> "سرور در دسترس نیست؛ کمی بعد دوباره تلاش کنید."
            else -> e.message.takeIf { !it.isNullOrBlank() } ?: "ورود ناموفق بود."
        }
        else -> "ارتباط با سرور برقرار نشد؛ اتصال اینترنت را بررسی کنید."
    }

    private fun errorMessage(e: Exception): String = when (e) {
        is ApiException -> when (e.statusCode) {
            401 -> "نشست منقضی شده؛ دوباره وارد شوید."
            403 -> "دسترسی به این حساب مجاز نیست."
            in 500..599 -> "سرور در دسترس نیست؛ کمی بعد دوباره تلاش کنید."
            else -> e.message.takeIf { !it.isNullOrBlank() } ?: "خطا در برقراری ارتباط با سرور."
        }
        else -> "ارتباط با سرور برقرار نشد؛ اتصال اینترنت را بررسی کنید."
    }

    // ---------- به‌روزرسانی ----------
    /**
     * اجرای Pull تغییرات از سرور (بخش‌های ۶ و ۷ نقشهٔ راه).
     * کِرسور تنها پس از اعمال موفق تغییرات جلو می‌رود.
     */
    fun refreshProducts(silent: Boolean = false) {
        if (isRefreshing) return
        val repository = repositoryOrNull
        if (repository == null) {
            scope.launch {
                isRefreshing = true
                delay(650)
                isRefreshing = false
                dataLoaded = true
                if (!silent) showToast("فهرست به‌روز شد (دادهٔ نمونه).")
            }
            return
        }
        scope.launch {
            isRefreshing = true
            try {
                repository.registerDeviceIfNeeded()
                repository.bootstrapIfNeeded()
                repository.syncInventory()
                repository.pull()
                repository.pushPending()
                repository.pull()
                repository.syncInventory()
                repository.refreshConflicts()
                dataLoaded = true
                if (!silent) showToast("موجودی و قیمت‌ها از سرور به‌روزرسانی شد.")
            } catch (e: Exception) {
                when {
                    e is ApiException && e.statusCode == 401 -> handleUnauthorized()
                    !silent -> showToast("به‌روزرسانی ناموفق: ${errorMessage(e)}")
                }
            } finally {
                isRefreshing = false
            }
        }
    }

    // ---------- صف عملیات (شبیه‌سازی ارسال) ----------
    private fun nextOperationId(type: String): String {
        operationCounter += 1
        val suffix = type.replace('.', '-')
        return "${deviceId.takeLast(12)}-$suffix-${operationCounter.toString().padStart(6, '0')}"
    }

    private fun enqueue(type: String, title: String, onApplied: () -> Unit) {
        val operationId = nextOperationId(type)
        operations.add(0, OperationLog(operationId, type, title, SyncStatus.PENDING))
        scope.launch {
            // TODO(فاز بعد): این بخش با WorkManager و POST /api/v1/sync/operations جایگزین می‌شود.
            // operationId در تمام تلاش‌ها ثابت می‌ماند تا ارسال مجدد duplicate نسازد.
            delay(350)
            updateOperation(operationId, SyncStatus.SENDING)
            delay(950)
            onApplied()
            updateOperation(operationId, SyncStatus.APPLIED)
            delay(3000)
            operations.removeAll { it.operationId == operationId }
        }
    }

    private fun updateOperation(operationId: String, status: SyncStatus) {
        val index = operations.indexOfFirst { it.operationId == operationId }
        if (index >= 0) {
            operations[index] = operations[index].copy(status = status)
        }
    }

    private fun updateProduct(id: String, transform: (Product) -> Product) {
        products = products.map { if (it.id == id) transform(it) else it }
    }

    private fun clearStatusLater(id: String) {
        scope.launch {
            delay(2600)
            updateProduct(id) { product ->
                if (product.syncStatus == SyncStatus.APPLIED) {
                    product.copy(syncStatus = SyncStatus.NONE)
                } else {
                    product
                }
            }
        }
    }

    private fun generateBarcode(): String =
        (1..12).map { Random.nextInt(0, 10) }.joinToString("")
}

private fun Int.farsi(): String {
    val digits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    return toString().map { if (it in '0'..'9') digits[it - '0'] else it }.joinToString("")
}

private fun String.farsi(): String {
    val digits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    return map { if (it in '0'..'9') digits[it - '0'] else it }.joinToString("")
}

private fun ProductEntity.toProduct(): Product = Product(
    id = id,
    name = name,
    code = code,
    partNumber = partNumber,
    barcode = barcode,
    categoryId = categoryId,
    brand = brand,
    shelf = shelf,
    itemId = itemId,
    buyPrice = buyPrice,
    sellPrice = sellPrice,
    stock = stock,
    minStock = minStock,
    unit = unit,
    status = if (status.equals("hidden", ignoreCase = true) || status.equals("inactive", ignoreCase = true)) {
        ProductStatus.HIDDEN
    } else {
        ProductStatus.ACTIVE
    },
    isLocalDraft = isLocalDraft
)
