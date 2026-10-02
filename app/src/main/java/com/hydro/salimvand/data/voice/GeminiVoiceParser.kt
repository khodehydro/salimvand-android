package com.hydro.salimvand.data.voice

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * پارس گفتار فارسی سفارش با Gemini (کلید رایگان aistudio.google.com).
 *
 * فقط «متنِ» تشخیص‌داده‌شده به جمینی می‌رود (نه صدا و نه هیچ دادهٔ فروشگاه) و
 * خروجی با responseSchema به JSON سخت‌گیرانه محدود شده تا مدل نتواند قالب را
 * بشکند. اگر جمینی در دسترس نبود (فیلترینگ/سهمیه/کلید غلط)، Exception بالا
 * می‌رود و caller به پارسر قاعده‌مند محلی fallback می‌کند.
 */
class GeminiVoiceParser(
    private val apiKeyProvider: () -> String?,
    private val modelName: String = DEFAULT_MODEL
) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            // کوتاه تا وقتی اینترنت/فیلترشکن مشکل دارد، دیکته معطل نشود و سریع به
            // پردازش محلی سقوط کند
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    class MissingKeyException : IllegalStateException("کلید Gemini تنظیم نشده است")

    /** «دو تا دیسک صفحه ۲۰۶ و سه تا وایر شمع ۴۰۵ بوش» → قلم‌های ساختاریافته */
    suspend fun parse(utterance: String): List<VoiceOrderItem> = withContext(Dispatchers.IO) {
        val key = apiKeyProvider()?.trim().orEmpty()
        if (key.isBlank()) throw MissingKeyException()
        val body = buildJsonObject {
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", PROMPT + "\n\nگفتار:\n" + utterance) })
                    })
                })
            })
            putJsonObject("generationConfig") {
                put("temperature", 0)
                put("responseMimeType", "application/json")
                putJsonObject("responseSchema") {
                    put("type", "ARRAY")
                    putJsonObject("items") {
                        put("type", "OBJECT")
                        putJsonObject("properties") {
                            putJsonObject("query") { put("type", "STRING") }
                            putJsonObject("quantity") { put("type", "INTEGER") }
                        }
                        put("required", buildJsonArray {
                            add(JsonPrimitive("query"))
                            add(JsonPrimitive("quantity"))
                        })
                    }
                }
            }
        }
        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent")
            .addHeader("x-goog-api-key", key)
            .addHeader("Content-Type", "application/json")
            .post(json.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), body).toRequestBody(JSON_TYPE))
            .build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                // Provider errors can echo request fragments or key metadata; never expose raw body.
                throw IllegalStateException("Gemini HTTP ${response.code}")
            }
            val text = json.parseToJsonElement(raw).jsonObject["candidates"]
                ?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("content")?.jsonObject
                ?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("text")?.jsonPrimitive?.content
                ?: throw IllegalStateException("پاسخ Gemini بدون متن بود")
            parseItemsJson(text)
        }
    }

    private fun parseItemsJson(text: String): List<VoiceOrderItem> {
        val element = json.parseToJsonElement(text.trim())
        return element.jsonArray.mapNotNull { row ->
            val obj = row.jsonObject
            val query = obj["query"]?.jsonPrimitive?.content?.trim().orEmpty()
            val quantity = obj["quantity"]?.jsonPrimitive?.int ?: 1
            if (query.isBlank()) null else VoiceOrderItem(query, quantity.coerceIn(1, 999))
        }
    }

    companion object {
        /** شناسهٔ پایدار فعلی Gemini Flash؛ 2.0 Flash در ۱ ژوئن ۲۰۲۶ خاموش شد. */
        const val DEFAULT_MODEL = "gemini-3.8-flash"
        private val JSON_TYPE = "application/json".toMediaType()
        private val PROMPT = """
تو دستیار ثبت فاکتور یک فروشگاه لوازم یدکی خودرو هستی.
گفتار فارسی فروشنده را به آرایهٔ JSON از اقلام تبدیل کن.
برای هر قلم:
- query: نام قطعه همراه مدل خودرو و برند اگر گفته شده (بدون عدد تعداد و بدون شمارنده‌هایی مثل «تا»، «عدد»، «جفت»)
- quantity: تعداد (عدد صحیح؛ اگر گفته نشده 1)
قواعد مهم:
- ممکن است در یک جمله چند قطعه پشت‌سرهم گفته شود؛ همه را به قلم‌های جدا تبدیل کن.
- تعداد می‌تواند بعد از نام قطعه بیاید («تسمه تایم سمند دو عدد») یا قبل از آن («دو عدد تسمه تایم سمند»).
- اعداد فارسی و حروفی (دو، سه، بیست و سه) را به رقم تبدیل کن.
- عددی که بخشی از نام قطعه است (مدل خودرو 206، 405، پراید) یا شمارهٔ فنی، تعداد نیست و باید داخل query بماند.
- «و» وسط دو قطعه یعنی قطعهٔ جدید، نه بخشی از نام قطعه.
فقط JSON خروجی بده.

مثال‌ها:
گفتار: «دو تا دیسک صفحه 206 و سه تا وایر شمع 405 بوش»
خروجی: [{"query":"دیسک صفحه 206","quantity":2},{"query":"وایر شمع 405 بوش","quantity":3}]

گفتار: «تسمه تایم سمند دو عدد دینام پژو 405 سه عدد»
خروجی: [{"query":"تسمه تایم سمند","quantity":2},{"query":"دینام پژو 405","quantity":3}]
""".trimIndent()
    }
}
