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
            val (hayTokens, hayText) = hayOf(product, haystackOf)
            if (hayTokens.isEmpty()) return@mapNotNull null
            val hit = queryTokens.count { token -> tokenFound(token, hayTokens, hayText) }
            val score = hit.toDouble() / queryTokens.size
            if (score <= 0.0) null else Candidate(product, score)
        }
        return scored
            .sortedByDescending { it.score }
            .take(limit)
    }

    /**
     * «نزدیک‌ترین» کالاها وقتی تطبیق کامل ممکن نیست (fallback جست‌وجوی صوتی).
     *
     * مثل [match] نسبت واژه‌های منطبق را امتیاز می‌دهد، ولی در تساوی امتیاز
     * کالایی که واژه‌های **متنی** بیشتری از گفتهٔ کاربر را دارد جلو می‌افتد؛
     * مثلاً برای «شمع پژو ۲۰۶» کالای «وایر شمع پژو ۴۰۵» (شمع + پژو) نزدیک‌تر از
     * «دیسک صفحه پژو ۲۰۶» (پژو + ۲۰۶) است، چون نوع قطعه مهم‌تر از شمارهٔ مدل است.
     *
     * این تابع جای [match] را در دیکتهٔ اقلام فاکتور نمی‌گیرد؛ آنجا همان امتیاز
     * ساده و آستانهٔ انتخاب خودکار لازم است.
     */
    fun <T> matchNear(
        query: String,
        products: List<T>,
        haystackOf: (T) -> Haystack,
        limit: Int = 200
    ): List<Candidate<T>> {
        val queryTokens = tokens(query)
        if (queryTokens.isEmpty()) return emptyList()
        val scored = products.mapNotNull { product ->
            val (hayTokens, hayText) = hayOf(product, haystackOf)
            if (hayTokens.isEmpty()) return@mapNotNull null
            var hits = 0
            var textHits = 0
            for (token in queryTokens) {
                if (tokenFound(token, hayTokens, hayText)) {
                    hits += 1
                    if (!token.all { it.isDigit() }) textHits += 1
                }
            }
            if (hits == 0) return@mapNotNull null
            val base = hits.toDouble() / queryTokens.size
            // recency کوچک فقط برای شکستن تساوی — ترتیب اصلی همان نسبت تطبیق است
            Candidate(product, base + textHits * 0.001)
        }
        return scored
            .sortedByDescending { it.score }
            .take(limit)
    }

    /**
     * جست‌وجوی سخت‌گیرانهٔ «همهٔ واژه‌ها» (AND) — رفتار مشابه جست‌وجوی دستی:
     * کالایی برمی‌گردد که **هر واژهٔ** گفته‌شده در نام/برند/کد/شمارهٔ فنی‌اش باشد.
     * «شمع پژو» فقط شمع‌های پژو را می‌آورد، نه هر کالای پژو.
     *
     * مرتب‌سازی برای حالتی که چند کالا همهٔ واژه‌ها را دارند: اول کالایی که عبارت
     * کامل را عیناً دارد، بعد کالای خاص‌تر (متن کوتاه‌تر = تطبیق نزدیک‌تر).
     *
     * امتیاز این تابع هم‌مقیاس [match] نیست (همیشه ≥ ۱ است) و فقط برای ترتیب است.
     */
    fun <T> matchAll(
        query: String,
        products: List<T>,
        haystackOf: (T) -> Haystack,
        limit: Int = 200
    ): List<Candidate<T>> {
        val queryTokens = tokens(query)
        if (queryTokens.isEmpty()) return emptyList()
        val phrase = normalize(query)
        val scored = products.mapNotNull { product ->
            val (hayTokens, hayText) = hayOf(product, haystackOf)
            if (hayTokens.isEmpty()) return@mapNotNull null
            val hits = queryTokens.count { token -> tokenFound(token, hayTokens, hayText) }
            if (hits < queryTokens.size) return@mapNotNull null
            // ترجیح: تطبیق عبارت کامل، سپس کالای خاص‌تر
            val phraseBonus = if (phrase.isNotBlank() && hayText.contains(phrase)) 0.5 else 0.0
            val specificity = 1.0 / (1.0 + hayTokens.size / 10.0)
            Candidate(product, 1.0 + phraseBonus + specificity)
        }
        return scored
            .sortedByDescending { it.score }
            .take(limit)
    }

    /** متن قابل‌جست‌وجوی هر کالا: توکن‌ها + متن یکپارچه */
    private fun <T> hayOf(product: T, haystackOf: (T) -> Haystack): Pair<List<String>, String> {
        val hay = haystackOf(product)
        val hayText = normalize("${hay.name} ${hay.brand} ${hay.code} ${hay.partNumber}")
        return hayText.split(' ').filter { it.isNotBlank() } to hayText
    }

    /** یک واژهٔ جست‌وجو در متن کالا هست؟ عدد باید دقیق باشد، متن شامل‌بودن هم کافی است */
    private fun tokenFound(token: String, hayTokens: List<String>, hayText: String): Boolean {
        val isNumber = token.all { it.isDigit() }
        return if (isNumber) {
            hayTokens.any { it == token } || hayText.contains(token)
        } else {
            hayTokens.any { it == token || it.contains(token) || token.contains(it) }
        }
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
