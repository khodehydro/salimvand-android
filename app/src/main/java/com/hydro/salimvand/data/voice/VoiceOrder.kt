package com.hydro.salimvand.data.voice

/**
 * یک قلم استخراج‌شده از گفتار: «دو تا دیسک صفحه ۲۰۶» → query=«دیسک صفحه ۲۰۶», quantity=2
 */
data class VoiceOrderItem(
    val query: String,
    val quantity: Int
)

/**
 * پارس قاعده‌مند فارسی — هم fallback آفلاین برای وقتی جمینی در دسترس نیست و هم
 * محک تست‌پذیر برای رفتار پایه. جمله با «و / ویرگول / خط جدید» به قلم‌ها شکسته
 * می‌شود و ابتدای هر قلم عدد (رقمی یا حروفی) + شمارنده (تا/عدد/جفت/دست/بسته)
 * برداشته می‌شود.
 */
object VoiceRuleParser {

    private val NUMBER_WORDS = mapOf(
        "یک" to 1, "يك" to 1, "دو" to 2, "سه" to 3, "چهار" to 4, "پنج" to 5,
        "شش" to 6, "شیش" to 6, "هفت" to 7, "هشت" to 8, "نه" to 9, "ده" to 10,
        "یازده" to 11, "دوازده" to 12, "سیزده" to 13, "چهارده" to 14, "پانزده" to 15,
        "پونزده" to 15, "شانزده" to 16, "شونزده" to 16, "هفده" to 17, "هجده" to 18,
        "نوزده" to 19, "بیست" to 20, "سی" to 30, "چهل" to 40, "پنجاه" to 50
    )

    private val COUNTERS = setOf("تا", "عدد", "دونه", "دانه", "جفت", "دست", "بسته", "حلقه", "شاخه")

    /** جداکنندهٔ قلم‌ها: «و» به‌تنهایی، ویرگول (فارسی/لاتین)، نقطه‌ویرگول، خط جدید */
    fun parse(text: String): List<VoiceOrderItem> {
        val normalized = text.trim()
        if (normalized.isBlank()) return emptyList()
        val chunks = normalized
            .split(Regex("[\\n,،;؛]+|\\sو\\s"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
        return chunks.mapNotNull { chunk -> parseChunk(chunk) }
    }

    private fun parseChunk(chunk: String): VoiceOrderItem? {
        val words = chunk.split(Regex("\\s+")).filter { it.isNotBlank() }.toMutableList()
        if (words.isEmpty()) return null
        var quantity = 1
        // عدد ابتدای قلم: رقمی («۲») یا حروفی («دو»)
        val first = words.first()
        val numeric = normalizeDigits(first).toIntOrNull()
        val wordNum = NUMBER_WORDS[first]
        if (numeric != null && numeric in 1..999) {
            quantity = numeric
            words.removeAt(0)
        } else if (wordNum != null) {
            quantity = wordNum
            words.removeAt(0)
            // «بیست و سه» پیش از این با جداکنندهٔ «و» شکسته شده؛ حالت مرکب ساده:
            val next = words.firstOrNull()?.let { NUMBER_WORDS[it] }
            if (next != null && next in 1..9 && quantity % 10 == 0) {
                quantity += next
                words.removeAt(0)
            }
        }
        // شمارنده بعد از عدد حذف می‌شود: «دو تا دیسک» → «دیسک»
        if (words.firstOrNull() in COUNTERS) words.removeAt(0)
        val query = words.joinToString(" ").trim()
        if (query.isBlank()) return null
        return VoiceOrderItem(query = query, quantity = quantity)
    }

    fun normalizeDigits(value: String): String = buildString(value.length) {
        for (char in value) {
            append(
                when (char) {
                    in '۰'..'۹' -> (char - '۰' + '0'.code).toChar()
                    in '٠'..'٩' -> (char - '٠' + '0'.code).toChar()
                    else -> char
                }
            )
        }
    }
}
