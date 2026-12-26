package com.hydro.salimvand.data.search

/**
 * نرمال‌سازی و تطبیق توکنی متن فارسی — آینهٔ منطق سرور (بخش ۷ راهنمای جست‌وجوی
 * محصول) برای جست‌وجوی آفلاین روی کش Room، تا رفتار آنلاین و آفلاین یکی باشد:
 * «هر توکن باید جایی در نام/کد/شماره فنی/بارکد باشد» و ترتیب کلمات مهم نباشد.
 *
 * این فایل خالص JVM است (بدون وابستگی اندروید) تا در تست‌های sandbox قابل اجرا باشد.
 *
 * مرز دقت: امتیازدهی سرور (مترادف «شاگرد≡راست»، غلط یک‌حرفی، کلمهٔ چسبیده) فقط
 * روی سرور انجام می‌شود؛ آفلاین فقط همان قرارداد «همهٔ توکن‌ها جایی باشند» را
 * تضمین می‌کند — وقتی اینترنت هست، نتایج از API سرور می‌آید.
 */
object FaSearch {

    /**
     * همان normalizeFa سرور:
     *  - ارقام فارسی/عربی → لاتین («۲۰۶» = «206» = «٢٠٦»)
     *  - «ي»/«ى» → «ی»، «ك» → «ک»، «ة» → «ه»، «أ»/«إ» → «ا»
     *  - نیم‌فاصله (ZWNJ) → فاصله («می‌رود» = «می رود»)
     *  - حذف اعراب (U+064B تا U+065F)
     *  - علائم دیگر → فاصله؛ فاصله‌های تکراری فشرده؛ حروف لاتین کوچک می‌شوند
     */
    fun normalize(input: String): String {
        val mapped = StringBuilder(input.length)
        for (ch in input) {
            when {
                ch in '۰'..'۹' -> mapped.append('0' + (ch - '۰'))
                ch in '٠'..'٩' -> mapped.append('0' + (ch - '٠'))
                ch == 'ي' || ch == 'ى' -> mapped.append('ی')
                ch == 'ك' -> mapped.append('ک')
                ch == 'ة' -> mapped.append('ه')
                ch == 'أ' || ch == 'إ' -> mapped.append('ا')
                ch == '\u200C' -> mapped.append(' ')
                ch in '\u064B'..'\u065F' -> { /* اعراب حذف می‌شود */ }
                else -> mapped.append(ch)
            }
        }
        return mapped.toString()
            .replace(Regex("[^\\u0621-\\u064A\\u066E-\\u06D3a-zA-Z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .lowercase()
    }

    /** توکن‌های نرمال‌شدهٔ عبارت جست‌وجو */
    fun tokens(input: String): List<String> =
        normalize(input).split(' ').filter { it.isNotBlank() }

    /**
     * قرارداد تطبیق سرور: همهٔ توکن‌های عبارت باید جایی در یکی از فیلدهای داده‌شده
     * پیدا شوند (AND، مستقل از ترتیب کلمات). عبارت خالی همهٔ ردیف‌ها را می‌پذیرد.
     */
    fun matchesAllTokens(query: String, vararg fields: String?): Boolean =
        matchesAllTokens(tokens(query), fields.joinToString(" "))

    /** نسخهٔ توکن‌شده برای فراخوانی‌های پرتکرار که توکن‌ها یک‌بار محاسبه می‌شوند */
    fun matchesAllTokens(tokens: List<String>, haystack: String): Boolean {
        if (tokens.isEmpty()) return true
        val hay = normalize(haystack)
        if (hay.isEmpty()) return false
        return tokens.all { hay.contains(it) }
    }
}
