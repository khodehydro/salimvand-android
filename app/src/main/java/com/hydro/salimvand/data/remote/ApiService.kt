package com.hydro.salimvand.data.remote

import android.util.Log
import com.hydro.salimvand.data.SecureStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class ApiException(val statusCode: Int, override val message: String) : Exception(message)

/**
 * استخراج پیام خوانای سرور از بدنهٔ خطا.
 * شکل رسمی خطا: {"statusCode":400,"message":"...","error":"..."} — اگر بدنه JSON
 * نباشد رشتهٔ خالی برمی‌گردد تا فراخواننده از پیام پیش‌فرض فارسی استفاده کند.
 */
fun ApiException.serverMessage(): String {
    val raw = message.trim()
    if (raw.isEmpty()) return ""
    return runCatching {
        val obj = kotlinx.serialization.json.Json
            .parseToJsonElement(raw) as? kotlinx.serialization.json.JsonObject
            ?: return ""
        fun pick(key: String): String =
            (obj[key] as? kotlinx.serialization.json.JsonPrimitive)?.content.orEmpty()
        pick("message").ifBlank { pick("error") }
    }.getOrDefault("")
}

/**
 * لایهٔ ارتباط با سرور.
 *
 * قواعد نقشهٔ راه که اینجا پیاده شده‌اند:
 *  - هدر `Authorization: Bearer <access-token>` برای درخواست‌های احراز هویت‌شده
 *  - هدر `x-device-id` برای همهٔ درخواست‌های Sync
 *  - در صورت ۴۰۱: یک بار تلاش برای گرفتن توکن جدید با Refresh Token و سپس تکرار همان درخواست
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
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    // ------------------------------------------------------------------ زیرساخت

    private fun requestBuilder(url: String, token: String?): Request.Builder {
        val builder = Request.Builder()
            .url(url)
            .addHeader("Accept", "application/json")
            .addHeader("x-device-id", store.deviceId)
        if (!token.isNullOrBlank()) builder.addHeader("Authorization", "Bearer $token")
        return builder
    }

    private suspend fun call(url: String, method: String, body: String?): Response =
        withContext(Dispatchers.IO) {
            fun build(token: String?): Request {
                val builder = requestBuilder(url, token)
                if (method == "GET") {
                    builder.get()
                } else {
                    builder.post((body ?: "{}").toRequestBody(JSON_MEDIA))
                }
                return builder.build()
            }
            var response = client.newCall(build(store.accessToken)).execute()
            if (response.code == 401 && refreshAccessToken()) {
                response.close()
                response = client.newCall(build(store.accessToken)).execute()
            }
            response
        }

    private inline fun <reified T> parse(response: Response): T {
        val raw = response.body?.string().orEmpty()
        if (!response.isSuccessful) throw ApiException(response.code, raw)
        if (T::class == Unit::class) return Unit as T
        val element = if (raw.isBlank()) JsonObject(emptyMap()) else json.parseToJsonElement(raw)
        return json.decodeFromJsonElement(json.serializersModule.serializer<T>(), dataNode(element))
    }

    private fun buildUrl(path: String, query: Map<String, String> = emptyMap()): String {
        if (query.isEmpty()) return ApiConfig.url(path)
        val qs = query.entries.joinToString("&") { "${it.key}=${URLEncoder.encode(it.value, "UTF-8")}" }
        return ApiConfig.url(path) + "?" + qs
    }

    private suspend inline fun <reified T> get(path: String, query: Map<String, String> = emptyMap()): T =
        call(buildUrl(path, query), "GET", null).use { parse<T>(it) }

    private suspend inline fun <reified T, reified B : Any> post(path: String, body: B): T {
        val payload = json.encodeToString<B>(body)
        return call(ApiConfig.url(path), "POST", payload).use { parse<T>(it) }
    }

    /** استخراج فهرست ردیف‌ها از پاسخ‌های لیستی (فاکتورها، تراکنش‌ها، مشتریان و…) */
    private suspend fun rows(path: String, query: Map<String, String> = emptyMap()): List<JsonElement> =
        call(buildUrl(path, query), "GET", null).use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw ApiException(response.code, raw)
            val element = if (raw.isBlank()) JsonObject(emptyMap()) else json.parseToJsonElement(raw)
            JsonPick.rows(dataNode(element))
        }

    // ------------------------------------------------------------------ احراز هویت

    /** خروج از سرور (بهترین تلاش؛ خطا نادیده گرفته می‌شود چون نشست محلی حتماً پاک می‌شود) */
    suspend fun logout() {
        try {
            // کاتالوگ رسمی: خروج با بدنهٔ {"refreshToken": "..."} تا نشست سمت سرور هم بسته شود
            val body = store.refreshToken?.let { "{\"refreshToken\":\"$it\"}" } ?: "{}"
            call(ApiConfig.url(ApiConfig.AUTH_LOGOUT), "POST", body).use { it.close() }
        } catch (_: Exception) {
        }
    }

    suspend fun login(username: String, password: String) {
        val payload = json.encodeToString(LoginRequest(username, password))
        val raw = call(ApiConfig.url(ApiConfig.AUTH_LOGIN), "POST", payload).use { it.body?.string().orEmpty() }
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
    suspend fun me(): UserDto {
        val raw = call(ApiConfig.url(ApiConfig.AUTH_ME), "GET", null).use { it.body?.string().orEmpty() }
        return json.decodeFromString(dataNode(json.parseToJsonElement(raw)).toString())
    }

    /** فقط یک بار پس از ۴۰۱ صدا زده می‌شود؛ در صورت شکست باید کاربر دوباره وارد شود */
    /**
     * تمدید نشست با Refresh Token — تنها مسیر رسمی (قرارداد بک‌اند 5d71ef4):
     * POST /auth/refresh با بدنه {"refreshToken": "..."}.
     * سرور Refresh Token جدید هم می‌دهد (چرخش) و جایگزین قبلی می‌شود.
     * فقط یک بار برای هر درخواستِ 401خورده صدا زده می‌شود.
     */
    private fun refreshAccessToken(): Boolean {
        val current = store.refreshToken
        if (current.isNullOrBlank()) {
            Log.w(TAG, "توکن Refresh در دسترس نیست؛ تمدید نشست ممکن نیست")
            return false
        }
        return try {
            val builder = requestBuilder(ApiConfig.url(ApiConfig.AUTH_REFRESH), null)
            builder.post(json.encodeToString(RefreshRequest(current)).toRequestBody(JSON_MEDIA))
            val response = client.newCall(builder.build()).execute()
            val code = response.code
            val raw = response.use { it.body?.string().orEmpty() }
            Log.i(TAG, "تمدید نشست ${ApiConfig.AUTH_REFRESH}: کد پاسخ $code")
            if (!response.isSuccessful) return false
            val tokens = json.decodeFromString<AuthTokens>(dataNode(json.parseToJsonElement(raw)).toString())
            val access = tokens.access
            if (access.isNullOrBlank()) return false
            store.accessToken = access
            // چرخش توکن: Refresh جدید جایگزین قبلی می‌شود
            tokens.refresh?.let { store.refreshToken = it }
            tokens.userName?.let { store.userName = it }
            Log.i(TAG, "نشست با موفقیت تمدید شد")
            true
        } catch (e: Exception) {
            Log.w(TAG, "تمدید نشست ناموفق بود", e)
            false
        }
    }

    // ------------------------------------------------------------------ Sync

    suspend fun registerDevice(name: String = "Android Admin") {
        post<Unit, DeviceRequest>(ApiConfig.SYNC_DEVICES, DeviceRequest(store.deviceId, name))
    }

    suspend fun bootstrap(): BootstrapData = get(ApiConfig.SYNC_BOOTSTRAP)

    /**
     * ردیف‌های موجودی (تب محصولات).
     * هر ردیف شامل اطلاعات محصول، دسته، برند، بارکد، تعداد، قیمت خرید، قیمت فروش،
     * مکان و قفسه است (داکیومنت رسمی API). مبالغ رشته‌ای و به ریال هستند.
     */
    suspend fun inventoryItems(query: Map<String, String> = emptyMap()): List<JsonElement> =
        rows(ApiConfig.INVENTORY_ITEMS, query)

    /**
     * مشخصات کامل یک محصول: GET /products/{id}.
     * برای ویرایش دوطرفه (نمایش آخرین وضعیت سرور قبل از ارسال product.update).
     */
    suspend fun productDetail(productId: String): JsonObject =
        get(ApiConfig.productDetail(productId))

    /**
     * جست‌وجو با بارکد: GET /inventory/barcode/{barcode}.
     * پاسخ معمولاً یک ردیف موجودی/محصول است.
     */
    suspend fun barcodeLookup(barcode: String): JsonObject =
        get(ApiConfig.barcodeLookup(barcode))

    /** تاریخچهٔ تغییرات یک قلم: GET /inventory/items/{id}/transactions */
    suspend fun itemTransactions(itemId: String): List<JsonElement> =
        rows(ApiConfig.itemTransactions(itemId))

    /** اقلام کم‌موجود و ناموجود: GET /inventory/low-stock */
    suspend fun lowStock(): List<JsonElement> =
        rows(ApiConfig.INVENTORY_LOW_STOCK)

    // ------------------------------------------------------------------ فاکتورها (دریافت)

    /**
     * فهرست فاکتورهای صادرشده: GET /invoices.
     * نتیجه در کش محلی ذخیره می‌شود تا آفلاین هم دیده شوند.
     */
    suspend fun invoices(query: Map<String, String> = emptyMap()): List<JsonElement> =
        rows(ApiConfig.INVOICES, query)

    /** جزئیات یک فاکتور صادرشده: GET /invoices/{id} */
    suspend fun invoiceDetail(invoiceId: String): JsonObject =
        get(ApiConfig.invoiceDetail(invoiceId))

    /**
     * گزینه‌های فرم فاکتور: GET /invoices/options.
     * data آرایهٔ اقلام قابل فروش است؛ مشخصات فروشگاه (storeAddress/Phone/LogoUrl)
     * در سطح اصلی پاسخ است — بیرون از data — پس جداگانه خوانده می‌شود.
     */
    suspend fun invoiceOptions(): InvoiceOptions =
        call(ApiConfig.url(ApiConfig.INVOICES_OPTIONS), "GET", null).use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw ApiException(response.code, raw)
            val root = if (raw.isBlank()) JsonObject(emptyMap())
            else json.parseToJsonElement(raw) as? JsonObject ?: JsonObject(emptyMap())
            val items = JsonPick.rows(dataNode(root)).mapNotNull { it as? JsonObject }
            fun top(key: String): String = (root[key] as? JsonPrimitive)?.content.orEmpty()
            InvoiceOptions(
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
     * آپلود تصویر محصولِ «ثبت‌شده» (قرارداد 5d71ef4): فقط بعد از applied شدن
     * product.create، به‌صورت multipart روی POST /media/products/{id}/upload.
     * خروجی: imageUrl نهایی (رشتهٔ خالی یعنی آپلود موفق ولی آدرس برنگشت).
     * نکتهٔ قراردادی: نام فیلد multipart در سند سرور مشخص نشده؛ «image» فرض شده است.
     */
    suspend fun uploadProductImage(productId: String, file: java.io.File): String =
        withContext(Dispatchers.IO) {
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    "image",
                    file.name,
                    file.asRequestBody("image/*".toMediaType())
                )
                .build()
            val request = requestBuilder(ApiConfig.url(ApiConfig.productImageUpload(productId)), store.accessToken)
                .post(body)
                .build()
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) throw ApiException(response.code, raw)
                val node = dataNode(json.parseToJsonElement(raw.ifBlank { "{}" }))
                // پاسخ سرور شکل ثابتِ مستندی ندارد؛ همهٔ حالت‌های محتمل خوانده می‌شود
                (node as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
                    ?: ((node as? JsonObject)?.let { obj ->
                        JsonPick.text(obj, "imageUrl", "url", "image", "src")
                            ?: JsonPick.text(obj, "path").let { path ->
                                if (path.isNullOrBlank()) null
                                else if (path.startsWith("http")) path
                                else ApiConfig.WEB_BASE + path
                            }
                    } ?: "")
            }
        }

    /** آمار کل انبار: تعداد اقلام، مجموع موجودی، ارزش خرید و فروش، کم‌موجود و ناموجود */
    suspend fun inventorySummary(): JsonObject =
        get<JsonObject>(ApiConfig.INVENTORY_SUMMARY)

    suspend fun pull(cursor: String, limit: Int = 200): PullData =
        get(ApiConfig.SYNC_PULL, mapOf("cursor" to cursor, "limit" to limit.toString()))

    suspend fun sendOperation(request: OperationRequest): OperationAck =
        post(ApiConfig.SYNC_OPERATIONS, request)

    suspend fun operationStatuses(operationIds: List<String>): List<OperationStatusDto> {
        val raw = call(
            ApiConfig.url(ApiConfig.SYNC_OPERATIONS_STATUS),
            "POST",
            json.encodeToString(StatusRequest(operationIds))
        ).use { it.body?.string().orEmpty() }
        val node = dataNode(json.parseToJsonElement(raw))
        val list = if (node is JsonObject && node["operations"] != null) node["operations"]!! else node
        return json.decodeFromJsonElement(
            json.serializersModule.serializer<List<OperationStatusDto>>(),
            list
        )
    }

    suspend fun conflicts(status: String = "open"): List<ConflictDto> {
        val raw = call(ApiConfig.url(ApiConfig.SYNC_CONFLICTS) + "?status=$status", "GET", null)
            .use { it.body?.string().orEmpty() }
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
