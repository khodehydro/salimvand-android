package com.hydro.salimvand.data.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** خطای HTTP با بدنهٔ خام پاسخ سرور */
class ApiException(val statusCode: Int, override val message: String) : Exception(message)

private val errorJson = Json { ignoreUnknownKeys = true; isLenient = true }

private fun parseBody(raw: String): JsonObject? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    return runCatching { errorJson.parseToJsonElement(trimmed) as? JsonObject }.getOrNull()
}

private fun JsonObject.text(key: String): String {
    return when (val value = this[key]) {
        is JsonPrimitive -> value.content
        is JsonArray -> value.mapNotNull { (it as? JsonPrimitive)?.content }
            .filter { it.isNotBlank() }
            .joinToString("، ")
        is JsonObject -> value.text("message")
            .ifBlank { value.text("detail") }
            .ifBlank { value.text("error") }
            .ifBlank { value.text("code") }
            .ifBlank { value.text("value") }
        else -> ""
    }
}

/**
 * استخراج پیام خوانای سرور از بدنهٔ خطا. دو شکل رسمی پشتیبانی می‌شود:
 *  1) قدیمی/NestJS خام:   {"statusCode":400,"message":"...","error":"Bad Request"}
 *  2) پاکت استاندارد API: {"ok":false,"error":{"code":"CONFLICT","message":"...","detail":"P2002"}}
 * اگر بدنه JSON نباشد رشتهٔ خالی برمی‌گردد تا فراخواننده از پیام پیش‌فرض فارسی استفاده کند.
 */
fun ApiException.serverMessage(): String {
    val obj = parseBody(message) ?: return ""
    val nested = obj["error"] as? JsonObject
    return obj.text("message")
        .ifBlank { nested?.text("message").orEmpty() }
        .ifBlank { obj.text("error") }
}

/**
 * کد ماشینی خطا (مثل INSUFFICIENT_STOCK یا CONFLICT) از پاکت استاندارد
 * {"ok":false,"error":{"code":"..."}} یا شکل تخت {"code":"..."}.
 */
fun ApiException.serverCode(): String {
    val obj = parseBody(message) ?: return ""
    val nested = obj["error"] as? JsonObject
    return obj.text("code").ifBlank { nested?.text("code").orEmpty() }
}

/**
 * پارس هدر X-Response-Time سرور (فاز ۱ بهینه‌سازی): زمان پردازش سمت سرور.
 * قالب‌های رایج پشتیبانی می‌شوند: «12ms»، «12.5 ms»، «0.012s»، «12».
 * مقدار برگشتی میلی‌ثانیه است؛ هدر غایب/نامعتبر → null.
 */
fun parseServerTimeMs(header: String?): Long? {
    val text = header?.trim().takeUnless { it.isNullOrEmpty() } ?: return null
    val number = Regex("""[\d.]+""").find(text)?.value?.toDoubleOrNull() ?: return null
    val isSeconds = text.endsWith("s", ignoreCase = true) && !text.endsWith("ms", ignoreCase = true)
    return if (isSeconds) (number * 1000).toLong() else number.toLong()
}

/** مقصد نهایی یک خطای HTTP در صف سینک */
enum class SyncErrorRoute { WAITING_AUTH, RETRY, CONFLICT, FAILED }

/**
 * سیاست مسیریابی خطاهای HTTP صف سینک — بخش ۱۶ نقشهٔ راه:
 *  - 401 → توقف تا ورود مجدد (WAITING_AUTH)
 *  - 408/429/5xx و خطای شبکه → تلاش مجدد با backoff (RETRY)
 *  - 409 با INSUFFICIENT_STOCK → پنل حل تضاد (CONFLICT)
 *  - 409 دیگر (P2002: slug/barcode/code تکراری) → شکست کاربری با Toast (FAILED)
 *  - سایر 4xx → شکست کاربری (FAILED)
 */
fun routeForApiError(statusCode: Int, body: String): SyncErrorRoute {
    val exception = ApiException(statusCode, body)
    return when (statusCode) {
        401 -> SyncErrorRoute.WAITING_AUTH
        408, 429 -> SyncErrorRoute.RETRY
        409 -> {
            val insufficientStock =
                exception.serverCode().equals("INSUFFICIENT_STOCK", ignoreCase = true) ||
                    body.contains("INSUFFICIENT_STOCK", ignoreCase = true)
            if (insufficientStock) SyncErrorRoute.CONFLICT else SyncErrorRoute.FAILED
        }
        in 400..499 -> SyncErrorRoute.FAILED
        else -> SyncErrorRoute.RETRY
    }
}
