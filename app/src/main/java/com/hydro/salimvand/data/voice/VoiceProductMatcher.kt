package com.hydro.salimvand.data.voice

/**
 * تطبیق قلم گفتاری با کاتالوگ محلی (Room) — کاملاً آفلاین.
 *
 * ورودی جست‌وجو نام/برند/کد گفته‌شده است («دیسک صفحه ۲۰۶»، «وایر شمع ۴۰۵ بوش»)
 * و خروجی بهترین کاندیدها بر اساس امتیاز همپوشانی توکن‌هاست تا UI بتواند
 * بهترین را پیش‌فرض انتخاب کند و بقیه را به‌عنوان گزینهٔ جایگزین نشان دهد.
 */
object VoiceProductMatcher {

    data class Candidate<T>(val product: T, val score: Double)

    /** رشتهٔ قابل جست‌وجوی هر محصول: نام + برند + کد + شماره فنی */
    data class Haystack(
        val name: String,
        val brand: String = "",
        val code: String = "",
        val partNumber: String = ""
    )

    private val EQUIVALENTS = mapOf(
        // خطاهای رایج گفتار/نگارش فارسی
        "ي" to "ی", "ك" to "ک", "ۀ" to "ه", "ة" to "ه", "آ" to "ا", "أ" to "ا", "إ" to "ا"
    )

    fun normalize(text: String): String {
        var out = VoiceRuleParser.normalizeDigits(text.lowercase())
        EQUIVALENTS.forEach { (from, to) -> out = out.replace(from, to) }
        // نیم‌فاصله → فاصله؛ علائم → فاصله
        return out.replace('\u200c', ' ')
            .replace(Regex("[^\\p{L}\\p{Nd} ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun tokens(text: String): List<String> =
        normalize(text).split(' ').filter { it.isNotBlank() }

    /**
     * امتیاز ۰..۱: چه کسری از توکن‌های گفته‌شده در متن محصول پیدا می‌شوند.
     * توکن عددی (مثل «206») باید دقیق باشد؛ توکن متنی شامل‌بودن هم کافی است
     * («دیسک» در «دیسک‌صفحه») تا لهجه/چسبیدگی کلمات جست‌وجو را نشکند.
     */
    fun <T> match(
        query: String,
        products: List<T>,
        haystackOf: (T) -> Haystack,
        limit: Int = 5
    ): List<Candidate<T>> {
        val queryTokens = tokens(query)
        if (queryTokens.isEmpty()) return emptyList()
        val scored = products.mapNotNull { product ->
            val hay = haystackOf(product)
            val hayText = normalize("${hay.name} ${hay.brand} ${hay.code} ${hay.partNumber}")
            val hayTokens = hayText.split(' ').filter { it.isNotBlank() }
            if (hayTokens.isEmpty()) return@mapNotNull null
            var hit = 0.0
            for (token in queryTokens) {
                val isNumber = token.all { it.isDigit() }
                val found = if (isNumber) {
                    hayTokens.any { it == token } || hayText.contains(token)
                } else {
                    hayTokens.any { it == token || it.contains(token) || token.contains(it) }
                }
                if (found) hit += 1.0
            }
            val score = hit / queryTokens.size
            if (score <= 0.0) null else Candidate(product, score)
        }
        return scored
            .sortedByDescending { it.score }
            .take(limit)
    }

    /**
     * آستانهٔ پذیرش خودکار: امتیاز کامل «بدون رقیبِ هم‌امتیاز»، یا حداقل ~دوسوم
     * با فاصلهٔ معنادار از نفر دوم. تساوی = ابهام = انتخاب خودکار ممنوع.
     */
    fun <T> bestOrNull(candidates: List<Candidate<T>>): Candidate<T>? {
        val best = candidates.firstOrNull() ?: return null
        val second = candidates.getOrNull(1)
        if (second != null && second.score >= best.score - 0.001) return null
        if (best.score >= 0.99) return best
        return if (best.score >= 0.66 && (second == null || best.score - second.score >= 0.2)) best else null
    }
}
