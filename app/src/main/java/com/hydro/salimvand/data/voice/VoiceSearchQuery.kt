package com.hydro.salimvand.data.voice

/**
 * عبارت گفتاری کاربر → عبارت جست‌وجو.
 *
 * جست‌وجوی صوتی نباید تعداد و شمارنده را داخل متن بگذارد: کاربر می‌گوید «سه تا لنت
 * ترمز پراید» ولی چیزی که باید در کاتالوگ جست‌وجو شود «لنت ترمز پراید» است. از
 * پارسر فارسی موجود استفاده می‌کنیم تا همان قواعد دیکته‌ٔ اقلام فاکتور (شمارنده،
 * عدد حروفی، مرز «و») اینجا هم اعمال شود؛ ارقام هم به لاتین تبدیل می‌شوند تا با
 * نام/کد کالا جور دربیایند.
 *
 * اگر پارسر چیزی پیدا نکرد (مثلاً فقط اسم برند گفته شده)، متن خام برگردانده می‌شود
 * تا جست‌وجو بی‌نتیجه نماند.
 */
object VoiceSearchQuery {

    fun phrase(spoken: String): String {
        val raw = spoken.trim()
        if (raw.isBlank()) return ""
        val cleaned = VoiceRuleParser.parse(raw)
            .joinToString(" ") { it.query }
            .trim()
        val phrase = if (cleaned.isBlank()) raw else cleaned
        return VoiceRuleParser.normalizeDigits(phrase)
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
