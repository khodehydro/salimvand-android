package com.hydro.salimvand.data.remote

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * استخراج منعطفِ مقادیر از JSON سرور.
 *
 * چون نام فیلدها در نسخه‌های مختلف API ممکن است فرق کند، به‌جای تکیه بر یک نام
 * ثابت، چند نامِ محتمل به ترتیب امتحان می‌شود و مقدار از هر نوعی (عدد، رشته،
 * شیء تو در تو) به شکل مورد نیاز استخراج می‌گردد. ارقام فارسی/عربی، جداکنندهٔ
 * هزارگان و اعشار هم پشتیبانی می‌شوند.
 */
object JsonPick {

    /** اولین کلید موجود از میان نام‌های داده‌شده (با تطبیقِ ناحساس‌به‌بزرگیِ حروف) */
    fun child(obj: JsonObject?, vararg names: String): JsonElement? {
        if (obj == null) return null
        for (name in names) {
            val direct = obj[name]
            if (direct != null && direct !is JsonNull) return direct
            val key = obj.keys.firstOrNull { it.equals(name, ignoreCase = true) }
            if (key != null) {
                val value = obj[key]
                if (value != null && value !is JsonNull) return value
            }
        }
        return null
    }

    /** متن یک فیلد؛ اگر شیء تو در تو باشد نام/عنوان/کد آن برگردانده می‌شود */
    fun text(source: JsonElement?, vararg names: String): String? {
        val obj = source as? JsonObject ?: return primitiveText(source)
        val value = child(obj, *names) ?: return null
        return when (value) {
            is JsonObject -> text(value, "name", "title", "label", "code", "value")
            is JsonArray -> value.firstOrNull()?.let { text(it, "name", "title", "code") }
            else -> primitiveText(value)
        }
    }

    private fun primitiveText(value: JsonElement?): String? =
        (value as? JsonPrimitive)?.content?.trim()
            ?.takeIf { it.isNotBlank() && it != "null" && it != "undefined" }

    /** عددِ صحیحِ طولانی از یک فیلد (رشته یا عدد) */
    fun number(source: JsonElement?, vararg names: String): Long? {
        val value = if (source is JsonObject) child(source, *names) else source
        return toLong(primitiveText(value))
    }

    fun count(source: JsonElement?, vararg names: String): Int? = number(source, *names)?.toInt()

    /**
     * استخراج فهرست ردیف‌ها از پاسخ سرور:
     * اگر خودش آرایه باشد همان، وگرنه آرایه‌ای را پیدا می‌کند که داخل شیء است
     * (items / data / rows / results / inventory / …).
     */
    fun rows(node: JsonElement?): List<JsonElement> {
        when (node) {
            is JsonArray -> return node.toList()
            is JsonObject -> {
                listOf("items", "data", "rows", "results", "inventoryItems", "inventory", "content")
                    .forEach { key ->
                        val value = node[key]
                        if (value is JsonArray) return value.toList()
                        if (value is JsonObject) {
                            val nested = rows(value)
                            if (nested.isNotEmpty()) return nested
                        }
                    }
                return listOf(node)
            }
            else -> return emptyList()
        }
    }

    /** تبدیل متن به عدد: ارقام فارسی/عربی، جداکنندهٔ هزارگان و اعشار را هم می‌پذیرد */
    fun toLong(raw: String?): Long? {
        var text = raw ?: return null
        if (text.isBlank()) return null
        val persian = "۰۱۲۳۴۵۶۷۸۹"
        val arabic = "٠١٢٣٤٥٦٧٨٩"
        for (i in 0..9) {
            text = text.replace(persian[i], ('0'.code + i).toChar())
            text = text.replace(arabic[i], ('0'.code + i).toChar())
        }
        text = text.replace(",", "")
            .replace("٬", "")
            .replace(" ", "")
            .replace(" ", "")
        val match = Regex("-?\\d+(?:\\.\\d+)?").find(text) ?: return null
        // مبالغ سرور رشتهٔ دقیق ریال‌اند؛ عبور از Double حتی برای integer-string
        // دقت را از بین می‌برد. فقط شکل اعشاری legacy به fallback می‌رود.
        return match.value.toLongOrNull() ?: match.value.toDoubleOrNull()?.toLong()
    }
}
