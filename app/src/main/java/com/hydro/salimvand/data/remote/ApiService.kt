package com.hydro.salimvand.data.remote

import android.util.Log
import com.hydro.salimvand.data.SecureStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class ApiException(val statusCode: Int, override val message: String) : Exception(message)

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

    private suspend inline fun <reified T> get(path: String, query: Map<String, String> = emptyMap()): T {
        val url = if (query.isEmpty()) {
            ApiConfig.url(path)
        } else {
            val qs = query.entries.joinToString("&") { "${it.key}=${URLEncoder.encode(it.value, "UTF-8")}" }
            ApiConfig.url(path) + "?" + qs
        }
        return call(url, "GET", null).use { parse<T>(it) }
    }

    private suspend inline fun <reified T, reified B : Any> post(path: String, body: B): T {
        val payload = json.encodeToString<B>(body)
        return call(ApiConfig.url(path), "POST", payload).use { parse<T>(it) }
    }

    // ------------------------------------------------------------------ احراز هویت

    suspend fun login(username: String, password: String) {
        val payload = json.encodeToString(LoginRequest(username, password))
        val raw = call(ApiConfig.url(ApiConfig.AUTH_LOGIN), "POST", payload).use { it.body?.string().orEmpty() }
        val tokens = json.decodeFromString<AuthTokens>(dataNode(json.parseToJsonElement(raw)).toString())
        val access = tokens.accessToken ?: tokens.token
        if (access.isNullOrBlank()) throw ApiException(200, "پاسخ ورود شامل توکن نبود")
        store.accessToken = access
        store.refreshToken = tokens.refreshToken
        store.deviceRegistered = false
    }

    /** فقط یک بار پس از ۴۰۱ صدا زده می‌شود؛ در صورت شکست باید کاربر دوباره وارد شود */
    private fun refreshAccessToken(): Boolean {
        val current = store.refreshToken
        if (current.isNullOrBlank()) return false
        return try {
            val payload = json.encodeToString(RefreshRequest(current))
            val request = requestBuilder(ApiConfig.url(ApiConfig.AUTH_REFRESH), null)
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()
            val raw = client.newCall(request).execute().use { it.body?.string().orEmpty() }
            val tokens = json.decodeFromString<AuthTokens>(dataNode(json.parseToJsonElement(raw)).toString())
            val access = tokens.accessToken ?: tokens.token
            if (access.isNullOrBlank()) {
                false
            } else {
                store.accessToken = access
                if (!tokens.refreshToken.isNullOrBlank()) store.refreshToken = tokens.refreshToken
                true
            }
        } catch (e: Exception) {
            Log.w(TAG, "دریافت توکن جدید ناموفق بود", e)
            false
        }
    }

    // ------------------------------------------------------------------ Sync

    suspend fun registerDevice(name: String = "Android") {
        post<Unit, DeviceRequest>(ApiConfig.SYNC_DEVICES, DeviceRequest(store.deviceId, name))
    }

    suspend fun bootstrap(): BootstrapData = get(ApiConfig.SYNC_BOOTSTRAP)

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
