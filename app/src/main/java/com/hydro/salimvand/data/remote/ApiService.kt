package com.hydro.salimvand.data.remote

import android.util.Log
import com.hydro.salimvand.BuildConfig
import com.hydro.salimvand.data.InvoicePublicLink
import com.hydro.salimvand.data.SecureStore
import com.hydro.salimvand.data.SyncMetrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

// ApiException و serverMessage()/serverCode()/routeForApiError() در ApiError.kt تعریف شده‌اند
// (فایل خالص بدون وابستگی اندروید تا در تست‌های JVM قابل استفاده باشد).

/**
 * لایهٔ ارتباط با سرور.
 *
 * قواعد مهم:
 *  - هدر Authorization برای هر درخواست خصوصی و x-device-id برای همهٔ درخواست‌ها.
 *  - هر 401 فقط یک refresh و یک retry دارد.
 *  - refresh هم‌زمان با Mutex سریال می‌شود؛ بنابراین چرخش refresh-token باعث
 *    شکست درخواست‌های هم‌زمان (Worker، refresh دستی و polling) نمی‌شود.
 */
class ApiService(private val store: SecureStore) {

    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = false
        isLenient = true
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(10, 5, TimeUnit.MINUTES))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            // عمداً Cache برای API پویا فعال نیست؛ موجودی و قیمت فقط از pull تازه می‌شوند.
            .build()
    }

    /** یک refresh-token در هر لحظه؛ برای جلوگیری از race در token rotation */
    private val refreshMutex = Mutex()

    // ------------------------------------------------------------------ زیرساخت

    private fun requestBuilder(url: String, token: String?): Request.Builder {
        val builder = Request.Builder()
            .url(url)
            .addHeader("Accept", "application/json")
            .addHeader("x-device-id", store.deviceId)
        if (!token.isNullOrBlank()) builder.addHeader("Authorization", "Bearer $token")
        return builder
    }

    private suspend fun execute(request: Request): Response = withContext(Dispatchers.IO) {
        client.newCall(request).execute()
    }

    /**
     * اجرای یک درخواست خصوصی با retry محدودِ 401.
     *
     * Request باید برای retry دوباره ساخته شود، چون bodyهای OkHttp یک Request
     * ممکن است یک‌بارمصرف باشند. اگر coroutine دیگری در فاصلهٔ 401 تا گرفتن Mutex
     * توکن را تازه کرده باشد، refresh دوم انجام نمی‌شود و فقط همان درخواست retry می‌شود.
     */
    private suspend fun executeAuthenticated(
        retryAuthentication: Boolean = true,
        requestBytes: Long = 0,
        requestFactory: (String?) -> Request
    ): Response {
        val tokenAtStart = store.accessToken
        suspend fun attempt(token: String?): Response {
            // هر attempt، حتی attemptِ 401 یا ناموفق در شبکه، یک request است.
            SyncMetrics.current()?.recordRequest(requestBytes)
            return execute(requestFactory(token))
        }

        val first = attempt(tokenAtStart)
        if (!retryAuthentication || first.code != 401) return first
        if (!refreshAccessToken(tokenAtStart)) {
            // همهٔ مسیرهای خصوصی (نه فقط صف) باید UI را از نشستِ واقعاً منقضی
            // مطلع کنند. refresh token برای ورود دوباره پاک نمی‌شود.
            store.accessToken = null
            return first
        }
        // پاسخ میانی 401 را می‌خوانیم و می‌بندیم؛ response نهایی توسط caller
        // خوانده و با recordResponse حساب می‌شود تا دوبار request نشمرد.
        val firstBytes: ByteArray = withContext(Dispatchers.IO) {
            first.use { response -> response.body?.bytes() ?: ByteArray(0) }
        }
        SyncMetrics.current()?.recordResponse(firstBytes.size.toLong())
        return attempt(store.accessToken)
    }

    private suspend fun call(
        url: String,
        method: String,
        body: String?,
        retryAuthentication: Boolean = true
    ): RawResponse {
        val startedAt = System.nanoTime()
        val requestBody = if (method == "GET") null else body ?: "{}"
        val requestBytes = requestBody?.toByteArray(Charsets.UTF_8)?.size?.toLong() ?: 0L
        val response = executeAuthenticated(retryAuthentication, requestBytes) { token ->
            val builder = requestBuilder(url, token)
            if (method == "GET") builder.get()
            else builder.post(requestBody.orEmpty().toRequestBody(JSON_MEDIA))
            builder.build()
        }
        // بلافاصله بدنه را در IO می‌خوانیم تا هیچ‌کس روی Main به .body.string() دست نزند.
        val (code, raw, bodyBytes) = withContext(Dispatchers.IO) {
            response.use { resp ->
                val bytes: ByteArray = resp.body?.bytes() ?: ByteArray(0)
                Triple(resp.code, String(bytes, Charsets.UTF_8), bytes.size)
            }
        }
        val totalMs = (System.nanoTime() - startedAt) / 1_000_000
        // فاز ۱ بهینه‌سازی سرور: هدر X-Response-Time زمان پردازش سمت سرور است؛
        // «کل − سرور» تقریب تأخیر شبکه (DNS/TLS/RTT/دانلود) می‌شود تا کندی‌ها
        // همیشه تفکیک‌شده در لاگ ثبت شوند (شبکه یا سرور؟).
        val serverMs = parseServerTimeMs(response.header("X-Response-Time"))
        logTiming(response.request.method, code, totalMs, serverMs, bodyBytes)
        SyncMetrics.current()?.recordResponse(bodyBytes.toLong())
        return RawResponse(code, raw, response.request.method)
    }

    private fun logTiming(method: String, code: Int, totalMs: Long, serverMs: Long?, bodyBytes: Int) {
        val network = serverMs?.let { (totalMs - it).coerceAtLeast(0) }
        val detail = if (serverMs != null) "total=${totalMs}ms server=${serverMs}ms network=${network}ms"
        else "total=${totalMs}ms server=? network=?"
        val line = "SalimvandNet ⏱ $method -> $code $detail size=${bodyBytes}B"
        // فقط metadata بی‌حساس ثبت می‌شود؛ مسیرهای حاوی شناسه هم وارد Logcat نمی‌شوند.
        if (BuildConfig.DEBUG) Log.d(TAG, line)
        if (totalMs >= 3000) Log.w(TAG, "درخواست شبکه کند بود: $method -> $code size=${bodyBytes}B")
    }

    /** بدنه را کامل می‌خواند و برای همهٔ endpointها خطای HTTP یک‌شکل می‌سازد. */
    private fun responseBodyOrThrow(raw: RawResponse): String {
        val code = raw.code
        val body = raw.body
        if (code !in 200..299) {
            // متن خام خطا ممکن است شماره/نام مشتری یا اطلاعات فاکتور داشته باشد؛ در Logcat نمی‌رود.
            Log.w(TAG, "HTTP $code ${raw.method}; responseBytes=${body.length}")
            throw ApiException(code, body)
        }
        return body
    }

    private data class RawResponse(
        val code: Int,
        val body: String,
        val method: String
    )

    private inline fun <reified T> parse(raw: RawResponse): T {
        val body = responseBodyOrThrow(raw)
        if (T::class == Unit::class) return Unit as T
        val element = if (body.isBlank()) JsonObject(emptyMap()) else json.parseToJsonElement(body)
        return json.decodeFromJsonElement(json.serializersModule.serializer<T>(), dataNode(element))
    }

    private fun buildUrl(path: String, query: Map<String, String> = emptyMap()): String {
        if (query.isEmpty()) return ApiConfig.url(path)
        val qs = query.entries.joinToString("&") { (key, value) ->
            "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
        }
        return ApiConfig.url(path) + "?" + qs
    }

    private suspend inline fun <reified T> get(
        path: String,
        query: Map<String, String> = emptyMap()
    ): T = parse<T>(call(buildUrl(path, query), "GET", null))

    /** decode مستقیم envelope برای مسیرهای داغ، بدون parseToJsonElement میانی. */
    private suspend inline fun <reified T> getData(
        path: String,
        query: Map<String, String> = emptyMap()
    ): T {
        val raw = responseBodyOrThrow(call(buildUrl(path, query), "GET", null))
        val body = raw.ifBlank { "{}" }
        val envelope = json.decodeFromString<ApiEnvelope<T>>(body)
        // برخی نسخه‌های قدیمی بدنه را مستقیم بدون envelope می‌فرستادند.
        return envelope.data ?: json.decodeFromString<T>(body)
    }

    private suspend inline fun <reified T, reified B : Any> post(path: String, body: B): T {
        val payload = json.encodeToString<B>(body)
        val url = ApiConfig.url(path)
        val isSyncOp = path == ApiConfig.SYNC_OPERATIONS || path == ApiConfig.SYNC_OPERATIONS_BATCH
        if (isSyncOp && BuildConfig.DEBUG) {
            Log.d(TAG, "Sync POST ${path.substringBefore('?')} payloadBytes=${payload.length}")
        }
        val raw: RawResponse = try {
            call(url, "POST", payload)
        } catch (e: ApiException) {
            if (isSyncOp) Log.w(TAG, "Sync POST rejected: HTTP ${e.statusCode}")
            throw e
        } catch (e: Exception) {
            if (isSyncOp) Log.w(TAG, "Sync POST failed: ${e.javaClass.simpleName}")
            throw e
        }
        if (isSyncOp && BuildConfig.DEBUG) {
            Log.d(TAG, "Sync response HTTP ${raw.code}; responseBytes=${raw.body.length}")
        }
        return parse<T>(raw)
    }

    /** استخراج فهرست ردیف‌ها از پاسخ‌های لیستی (فاکتورها، تراکنش‌ها، مشتریان و…) */
    private suspend fun rows(path: String, query: Map<String, String> = emptyMap()): List<JsonElement> {
        val raw = call(buildUrl(path, query), "GET", null)
        val body = responseBodyOrThrow(raw)
        val element = if (body.isBlank()) JsonObject(emptyMap()) else json.parseToJsonElement(body)
        return JsonPick.rows(dataNode(element))
    }

    // ------------------------------------------------------------------ احراز هویت

    /** خروج از سرور (بهترین تلاش؛ خطا نادیده گرفته می‌شود چون نشست محلی حتماً پاک می‌شود) */
    suspend fun logout() {
        try {
            val refresh = store.refreshToken
            val body = if (refresh.isNullOrBlank()) "{}" else json.encodeToString(RefreshRequest(refresh))
            // logout با refresh-token کار می‌کند؛ 401 آن نباید باعث یک refresh تازه شود.
            responseBodyOrThrow(
                call(ApiConfig.url(ApiConfig.AUTH_LOGOUT), "POST", body, retryAuthentication = false)
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    suspend fun login(username: String, password: String) {
        val payload = json.encodeToString(LoginRequest(username, password))
        // ورود نباید با token قبلی retry شود؛ خطای 401 همان خطای نام کاربری/رمز است.
        val raw = responseBodyOrThrow(
            call(
                ApiConfig.url(ApiConfig.AUTH_LOGIN),
                "POST",
                payload,
                retryAuthentication = false
            )
        )
        val tokens = json.decodeFromString<AuthTokens>(dataNode(json.parseToJsonElement(raw)).toString())
        val access = tokens.access
        if (access.isNullOrBlank()) throw ApiException(200, "پاسخ ورود شامل توکن نبود")
        store.accessToken = access
        store.refreshToken = tokens.refresh
        tokens.userName?.let { store.userName = it }
        store.deviceRegistered = false
        Log.i(TAG, "ورود موفق؛ توکن Refresh دریافت شد: ${tokens.refresh != null}")
    }

    /** پروفایل کاربر واردشده: نام نمایشی + نقش (بعد از ورود، بهترین تلاش) */
    suspend fun me(): UserDto = get(ApiConfig.AUTH_ME)

    /**
     * تمدید نشست با POST /auth/refresh و چرخش refresh-token.
     * اگر token دیگری پیش از گرفتن mutex نشست را تازه کرده باشد، همان نشست معتبر
     * تلقی می‌شود و refresh دوم (که token اول را باطل می‌کرد) انجام نمی‌شود.
     */
    private suspend fun refreshAccessToken(tokenThatReceived401: String?): Boolean = refreshMutex.withLock {
        val currentAccess = store.accessToken
        if (!tokenThatReceived401.isNullOrBlank() &&
            !currentAccess.isNullOrBlank() &&
            currentAccess != tokenThatReceived401
        ) {
            return@withLock true
        }

        val currentRefresh = store.refreshToken
        if (currentRefresh.isNullOrBlank()) {
            Log.w(TAG, "توکن Refresh در دسترس نیست؛ تمدید نشست ممکن نیست")
            return@withLock false
        }

        try {
            val payload = json.encodeToString(RefreshRequest(currentRefresh))
            val requestBytes = payload.toByteArray(Charsets.UTF_8).size.toLong()
            SyncMetrics.current()?.recordRequest(requestBytes)
            val request = requestBuilder(ApiConfig.url(ApiConfig.AUTH_REFRESH), null)
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()
            val (code, raw, responseBytes) = withContext(Dispatchers.IO) {
                execute(request).use { resp ->
                    val bytes: ByteArray = resp.body?.bytes() ?: ByteArray(0)
                    Triple(resp.code, String(bytes, Charsets.UTF_8), bytes.size)
                }
            }
            SyncMetrics.current()?.recordResponse(responseBytes.toLong())
            Log.i(TAG, "تمدید نشست ${ApiConfig.AUTH_REFRESH}: کد پاسخ $code")
            if (code !in 200..299) return@withLock false

            val tokens = json.decodeFromString<AuthTokens>(dataNode(json.parseToJsonElement(raw)).toString())
            val access = tokens.access
            if (access.isNullOrBlank()) return@withLock false
            store.accessToken = access
            // چرخش توکن: Refresh جدید جایگزین قبلی می‌شود.
            tokens.refresh?.let { store.refreshToken = it }
            tokens.userName?.let { store.userName = it }
            Log.i(TAG, "نشست با موفقیت تمدید شد")
            true
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "تمدید نشست ناموفق بود: ${e.javaClass.simpleName}")
            false
        }
    }

    // ------------------------------------------------------------------ Sync

    suspend fun registerDevice(name: String = "Android Admin") {
        post<Unit, DeviceRequest>(ApiConfig.SYNC_DEVICES, DeviceRequest(store.deviceId, name))
    }

    suspend fun bootstrap(): BootstrapData {
        val data = getData<BootstrapData>(ApiConfig.SYNC_BOOTSTRAP)
        SyncMetrics.current()?.recordRows(data.products.size + data.inventory.size)
        return data
    }

    /** Snapshot گزینه‌های تأمین‌کننده؛ تغییرات supplier در Sync فعلاً invalidation-only است. */
    suspend fun suppliers(): List<JsonElement> = rows(ApiConfig.SUPPLIERS)

    /** حلقهٔ مشترک cursor؛ decoder فقط شکل DTO هر مسیر را مشخص می‌کند. */
    private suspend fun <T> inventoryItemPages(
        query: Map<String, String>,
        decodePage: (String) -> CursorPage<T>,
        onPage: suspend (List<T>) -> Unit
    ) {
        forEachCursorPage(
            query = query,
            pageSize = ApiConfig.INVENTORY_ITEMS_PAGE_LIMIT,
            fetchPage = { params ->
                val raw = responseBodyOrThrow(
                    call(buildUrl(ApiConfig.INVENTORY_ITEMS, params), "GET", null)
                )
                val page = decodePage(raw.ifBlank { "{}" })
                SyncMetrics.current()?.recordRows(page.rows.size)
                page
            },
            onPage = onPage
        )
    }

    /**
     * ردیف‌های موجودی با cursor واقعی و DTO تایپ‌دار. هر صفحه پس از decode به onPage
     * تحویل می‌شود تا Room همان صفحه را upsert کند و کل پاسخ در حافظه انباشته نشود.
     */
    suspend fun inventoryItems(
        query: Map<String, String> = emptyMap(),
        onPage: suspend (List<InventoryItemRow>) -> Unit
    ) = inventoryItemPages(
        query = query,
        decodePage = { raw -> decodeCursorPage<InventoryItemRow>(json, raw) },
        onPage = onPage
    )

    /** مشخصات کامل یک محصول: GET /products/{id}. */
    suspend fun productDetail(productId: String): JsonObject = get(ApiConfig.productDetail(productId))

    /** ایجاد آنلاین دسته؛ پاسخ data همان آبجکت دستهٔ سروری است. */
    suspend fun createCategory(request: CategoryCreateRequest): JsonObject =
        post<JsonObject, CategoryCreateRequest>(ApiConfig.CATEGORIES, request)

    /** ایجاد آنلاین برند؛ پاسخ data همان آبجکت برند سروری است. */
    suspend fun createBrand(request: BrandCreateRequest): JsonObject =
        post<JsonObject, BrandCreateRequest>(ApiConfig.BRANDS, request)

    /** ایجاد آنلاین تأمین‌کننده؛ فیلدهای خالی optional حذف می‌شوند. */
    suspend fun createSupplier(request: SupplierCreateRequest): JsonObject =
        post<JsonObject, SupplierCreateRequest>(ApiConfig.SUPPLIERS, request)

    /** انتشار محصول در کانال‌های تلگرام و بله؛ endpoint مطابق پنل وب است. */
    suspend fun publishProduct(productId: String): ProductPublishResult {
        val raw = responseBodyOrThrow(
            call(ApiConfig.url(ApiConfig.productPublish(productId)), "POST", "{}")
        )
        val element = if (raw.isBlank()) JsonObject(emptyMap()) else json.parseToJsonElement(raw)
        return json.decodeFromJsonElement(
            json.serializersModule.serializer<ProductPublishResult>(),
            dataNode(element)
        )
    }

    /** جست‌وجو با بارکد: GET /inventory/barcode/{barcode} — مسیر قدیمی (fallback) */
    suspend fun barcodeLookup(barcode: String): JsonObject = get(ApiConfig.barcodeLookup(barcode))

    // ------------------------------------------------------------------ جست‌وجوی هوشمند موبایل

    /**
     * جست‌وجوی هوشمند محصولات: GET /mobile/products/search
     * پاسخ پوشش استاندارد دارد ولی متا (صفحه‌بندی و توکن‌ها) هم‌سطح data است؛
     * پس برخلاف get<T>، بدنه اینجا یک‌جا خوانده و data/meta جداگانه decode می‌شوند.
     *
     * این overload قدیمی فقط پارامترهای قبلی را می‌فرستد؛ بنابراین کلاینت‌های
     * موجود و مسیر legacy سرور بدون تغییر می‌مانند.
     */
    suspend fun mobileProductSearch(
        q: String?,
        page: Int = 1,
        pageSize: Int = 24,
        inStock: Boolean? = null,
        categoryId: String? = null,
        brandId: String? = null,
        status: String? = null
    ): MobileSearchResponse {
        val params = buildMap<String, String> {
            // سقف قرارداد ۱۰۰ کاراکتر است؛ بیشتر، سرور 400 می‌دهد — همین‌جا می‌بُریم
            if (!q.isNullOrBlank()) put("q", q.trim().take(ApiConfig.MOBILE_SEARCH_QUERY_LIMIT))
            put("page", page.coerceAtLeast(1).toString())
            put("pageSize", pageSize.coerceIn(1, ApiConfig.MOBILE_SEARCH_PAGE_SIZE_LIMIT).toString())
            if (inStock == true) put("inStock", "true")
            if (!categoryId.isNullOrBlank()) put("categoryId", categoryId)
            if (!brandId.isNullOrBlank()) put("brandId", brandId)
            if (!status.isNullOrBlank()) put("status", status)
        }
        return mobileProductSearch(params, page, pageSize)
    }

    /** نسخهٔ کامل دیالوگ فیلتر؛ همهٔ مقادیر جدید اختیاری‌اند و snapshot را می‌فرستند. */
    suspend fun mobileProductSearch(
        criteria: MobileProductSearchCriteria,
        page: Int = 1,
        pageSize: Int = 24
    ): MobileSearchResponse = mobileProductSearch(
        MobileProductSearchContract.queryParams(criteria, page, pageSize),
        page,
        pageSize
    )

    private suspend fun mobileProductSearch(
        params: Map<String, String>,
        page: Int,
        pageSize: Int
    ): MobileSearchResponse {
        val raw = responseBodyOrThrow(
            call(buildUrl(ApiConfig.MOBILE_PRODUCTS_SEARCH, params), "GET", null)
        )
        val root = if (raw.isBlank()) JsonObject(emptyMap()) else json.parseToJsonElement(raw)
        val rows = json.decodeFromJsonElement(
            json.serializersModule.serializer<List<MobileProduct>>(),
            dataNode(root)
        )
        val metaNode = (root as? JsonObject)?.get("meta")
        val meta = metaNode?.let {
            runCatching {
                json.decodeFromJsonElement(json.serializersModule.serializer<MobileSearchMeta>(), it)
            }.getOrNull()
        } ?: MobileSearchMeta(page = page, pageSize = pageSize)
        return MobileSearchResponse(rows = rows, meta = meta)
    }

    /**
     * جست‌وجوی محصول با بارکد اسکن‌شده: GET /mobile/products/barcode/{barcode}
     * بارکد ناشناخته با {ok:true, data:null} و HTTP 200 می‌آید → null برمی‌گردد
     * (خطا حساب نمی‌شود)؛ خطای شبکه/احراز همان‌طور که هست پرتاب می‌شود.
     */
    suspend fun mobileProductByBarcode(barcode: String): MobileProduct? {
        val encoded = URLEncoder.encode(barcode, "UTF-8")
        val raw = responseBodyOrThrow(
            call(ApiConfig.url(ApiConfig.mobileProductBarcode(encoded)), "GET", null)
        )
        if (raw.isBlank()) return null
        val node = dataNode(json.parseToJsonElement(raw))
        if (node is JsonNull) return null
        return json.decodeFromJsonElement(
            json.serializersModule.serializer<MobileProduct>(),
            node
        )
    }

    /** تاریخچهٔ تغییرات یک قلم: GET /inventory/items/{id}/transactions */
    suspend fun itemTransactions(itemId: String): List<JsonElement> = rows(ApiConfig.itemTransactions(itemId))

    /** تاریخچهٔ قیمت فروش یک قلم: GET /inventory/items/{id}/price-history */
    suspend fun itemPriceHistory(itemId: String): List<JsonElement> = rows(ApiConfig.itemPriceHistory(itemId))

    /** اقلام کم‌موجود و ناموجود: GET /inventory/low-stock */
    suspend fun lowStock(): List<JsonElement> = rows(ApiConfig.INVENTORY_LOW_STOCK)

    /**
     * فهرست مکان‌ها/قفسه‌ها: GET /locations
     * پاسخ {ok,data:[...]} است و ردیف‌های data شامل id/parentId/type/code/name هستند.
     * نقش‌های manager و warehouse مجازند؛ seller پاسخ 403 می‌گیرد.
     */
    suspend fun locations(): List<JsonElement> = rows(ApiConfig.LOCATIONS)

    // ------------------------------------------------------------------ فاکتورها (دریافت)

    /** فهرست فاکتورهای صادرشده: GET /invoices. */
    suspend fun invoices(query: Map<String, String> = emptyMap()): List<JsonElement> {
        val result = rows(ApiConfig.INVOICES, query)
        SyncMetrics.current()?.recordRows(result.size)
        return result
    }

    /** جزئیات یک فاکتور صادرشده: GET /invoices/{id} */
    suspend fun invoiceDetail(invoiceId: String): JsonObject = get(ApiConfig.invoiceDetail(invoiceId))

    /**
     * context محدود مرجوعی، بدون PII مشتری و پرداخت‌ها. برخلاف invoiceDetail این
     * endpoint برای نقش warehouse هم مجاز است و تنها read موردنیاز شیت است.
     */
    suspend fun invoiceReturnContext(invoiceId: String): JsonObject =
        get(ApiConfig.invoiceReturnContext(invoiceId))

    /**
     * ثبت مستقیم و آنلاین مرجوعی. Backend برای invoice.return Sync command ندارد؛
     * این دقیقاً همان endpoint اتمی پنل مدیریت است و کاربر نباید آن را آفلاین retry کند.
     */
    suspend fun returnInvoiceItem(
        invoiceId: String,
        invoiceItemId: String,
        quantity: Int,
        reason: String,
        restock: Boolean
    ) {
        post<Unit, ReturnInvoiceItemRequest>(
            ApiConfig.invoiceReturns(invoiceId),
            ReturnInvoiceItemRequest(invoiceItemId, quantity, reason.trim(), restock)
        )
    }

    /**
     * فقط لینک فعالِ قبلی را می‌خواند. GET هرگز لینک را rotate نمی‌کند و در
     * صورت نبود لینک فعال null برمی‌گرداند؛ caller باید صدور صریح را جدا کند.
     */
    suspend fun getInvoicePublicLink(invoiceId: String): InvoicePublicLink? {
        val raw = responseBodyOrThrow(
            call(ApiConfig.url(ApiConfig.invoiceLink(invoiceId)), "GET", null)
        )
        return InvoicePublicLinkMapper.fromResponse(
            invoiceId,
            json.parseToJsonElement(raw.ifBlank { "{}" })
        )
    }

    /**
     * صدور/چرخش صریح لینک عمومی. POST لینک قبلی را باطل می‌کند؛ بنابراین این
     * متد فقط از مسیر «ساخت/لینک جدید» با تأیید کاربر صدا زده می‌شود.
     */
    suspend fun createInvoicePublicLink(invoiceId: String): InvoicePublicLink {
        val raw = responseBodyOrThrow(
            call(ApiConfig.url(ApiConfig.invoiceLink(invoiceId)), "POST", "{}")
        )
        val link = InvoicePublicLinkMapper.fromResponse(
            invoiceId,
            json.parseToJsonElement(raw.ifBlank { "{}" })
        )
        if (link == null) {
            throw ApiException(200, "پاسخ سرور شامل لینک عمومی فاکتور نبود")
        }
        return link
    }

    /**
     * گزینه‌های فرم فاکتور: data آرایهٔ اقلام قابل فروش است و مشخصات فروشگاه
     * در سطح اصلی response قرار دارد.
     */
    suspend fun invoiceOptions(): InvoiceOptions {
        val raw = responseBodyOrThrow(
            call(ApiConfig.url(ApiConfig.INVOICES_OPTIONS), "GET", null)
        )
        val root = if (raw.isBlank()) JsonObject(emptyMap())
        else json.parseToJsonElement(raw) as? JsonObject ?: JsonObject(emptyMap())
        val items = JsonPick.rows(dataNode(root)).mapNotNull { it as? JsonObject }
        fun top(key: String): String = (root[key] as? JsonPrimitive)?.content.orEmpty()
        return InvoiceOptions(
            items = items,
            storeAddress = top("storeAddress"),
            storePhone = top("storePhone"),
            storeLogoUrl = top("storeLogoUrl")
        )
    }

    /** جست‌وجوی سروری مشتری: GET /invoices/customers?search={text} */
    suspend fun invoiceCustomers(search: String): List<JsonElement> =
        rows(ApiConfig.INVOICES_CUSTOMERS, mapOf("search" to search))

    // ------------------------------------------------------------------ آپلود تصویر محصول

    /**
     * آپلود تصویر محصولِ ثبت‌شده با قرارداد واقعی Backend:
     * `POST /media/products/{id}/upload` و multipart field با نام `file`.
     * این مسیر هم مانند بقیهٔ APIهای خصوصی یک بار refresh/retry می‌شود.
     */
    suspend fun uploadProductImage(productId: String, file: java.io.File, alt: String? = null): String {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                ApiConfig.PRODUCT_IMAGE_MULTIPART_FIELD,
                file.name,
                file.asRequestBody("image/*".toMediaType())
            )
            .apply {
                alt?.trim()?.takeIf { it.isNotBlank() }?.let { addFormDataPart("alt", it) }
            }
            .build()
        val startedAt = System.nanoTime()
        val requestBytes = runCatching { body.contentLength() }
            .getOrNull()
            ?.takeIf { it >= 0 }
            ?: file.length()
        val raw = withContext(Dispatchers.IO) {
            val resp = executeAuthenticated(requestBytes = requestBytes) { token ->
                requestBuilder(ApiConfig.url(ApiConfig.productImageUpload(productId)), token)
                    .post(body)
                    .build()
            }
            resp.use { r ->
                val code = r.code
                val bytes: ByteArray = r.body?.bytes() ?: ByteArray(0)
                val bodyStr = String(bytes, Charsets.UTF_8)
                val totalMs = (System.nanoTime() - startedAt) / 1_000_000
                logTiming(
                    r.request.method,
                    code,
                    totalMs,
                    parseServerTimeMs(r.header("X-Response-Time")),
                    bytes.size
                )
                SyncMetrics.current()?.recordResponse(bytes.size.toLong())
                if (code !in 200..299) {
                    Log.w(TAG, "HTTP $code ${r.request.method}; uploadResponseBytes=${bytes.size}")
                    throw ApiException(code, bodyStr)
                }
                bodyStr
            }
        }
        val node = dataNode(json.parseToJsonElement(raw.ifBlank { "{}" }))
        // پاسخ فعلی ProductImage است و path نسبی می‌دهد؛ حالت‌های قدیمی‌تر هم پوشش داده می‌شوند.
        return (node as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
            ?: ((node as? JsonObject)?.let { obj ->
                JsonPick.text(obj, "imageUrl", "url", "image", "src")
                    ?: JsonPick.text(obj, "path").let { path ->
                        if (path.isNullOrBlank()) null
                        else EntityMapper.absImageUrl(path)
                    }
            } ?: "")
    }

    /** آمار کل انبار: تعداد اقلام، مجموع موجودی، ارزش خرید و فروش، کم‌موجود و ناموجود */
    suspend fun inventorySummary(): JsonObject = get(ApiConfig.INVENTORY_SUMMARY)

    suspend fun pull(cursor: String, limit: Int = 500): PullData {
        val data = getData<PullData>(
            ApiConfig.SYNC_PULL,
            mapOf("cursor" to cursor, "limit" to limit.toString())
        )
        SyncMetrics.current()?.recordRows(data.changes.size)
        return data
    }

    suspend fun sendOperation(request: OperationRequest): OperationAck = post(ApiConfig.SYNC_OPERATIONS, request)

    /**
     * فاز ۳ (سرور da76fb2): ارسال دسته‌ای صف — یک RTT برای چند عملیات.
     * ترتیب results همان ترتیب operations است و هر عضو ack کامل خودش را دارد؛
     * آیتم خراب فقط خودش failed می‌شود، نه کل دسته.
     */
    suspend fun sendOperationsBatch(requests: List<OperationRequest>): List<OperationAck> =
        post<BatchOperationsResponse, BatchOperationsRequest>(
            ApiConfig.SYNC_OPERATIONS_BATCH,
            BatchOperationsRequest(requests)
        ).results

    suspend fun operationStatuses(operationIds: List<String>): List<OperationStatusDto> {
        val raw = responseBodyOrThrow(
            call(
                ApiConfig.url(ApiConfig.SYNC_OPERATIONS_STATUS),
                "POST",
                json.encodeToString(StatusRequest(operationIds))
            )
        )
        val node = dataNode(json.parseToJsonElement(raw))
        val list = if (node is JsonObject && node["operations"] != null) node["operations"]!! else node
        return json.decodeFromJsonElement(
            json.serializersModule.serializer<List<OperationStatusDto>>(),
            list
        )
    }

    suspend fun conflicts(status: String = "open"): List<ConflictDto> {
        val raw = responseBodyOrThrow(
            call(buildUrl(ApiConfig.SYNC_CONFLICTS, mapOf("status" to status)), "GET", null)
        )
        val node = dataNode(json.parseToJsonElement(raw))
        val list = if (node is JsonObject && node["conflicts"] != null) node["conflicts"]!! else node
        return json.decodeFromJsonElement(
            json.serializersModule.serializer<List<ConflictDto>>(),
            list
        )
    }

    suspend fun resolveConflict(conflictId: String, decision: String, reason: String?) {
        post<Unit, ResolveRequest>(ApiConfig.conflictResolve(conflictId), ResolveRequest(decision, reason))
    }

    companion object {
        private const val TAG = "SalimvandApi"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}
