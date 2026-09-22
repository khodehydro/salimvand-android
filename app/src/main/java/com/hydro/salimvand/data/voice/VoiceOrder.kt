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
 * محک تست‌پذیر برای رفتار پایه.
 *
 * طراحی برای گفتار طبیعی فروشنده:
 * - تعداد می‌تواند **قبل** از نام بیاید («دو عدد تسمه تایم سمند») یا **بعد** از آن
 *   («تسمه تایم سمند دو عدد»، «دینام پژو ۴۰۵ سه تا»).
 * - در یک نفس چند قلم گفته می‌شود: «و»، ویرگول، نقطه‌ویرگول و مکث خط جدید مرز
 *   قلم‌ها هستند.
 * - عدد بدون شمارنده که **آخر** قلم بیاید تعداد است («دیسک ۲۰» → ۲۰ تا)، ولی عدد
 *   داخل نام کالا (۲۰۶، ۴۰۵، NGK) بخشی از نام می‌ماند؛ برای همین عدد بدون شمارنده
 *   فقط وقتی آخرین کلمه و کوچک (۱..۶۰) باشد تعداد خوانده می‌شود.
 * - شمارنده‌ها («تا»، «عدد»، «جفت»، «دست»، …) از نام حذف می‌شوند. عدد بر شمارنده
 *   مقدم است، پس «یک جفت کمک فنر» یعنی تعداد ۱.
 */
object VoiceRuleParser {

    private val NUMBER_WORDS: Map<String, Int> = mapOf(
        "یک" to 1, "يك" to 1, "یه" to 1, "دو" to 2, "سه" to 3, "چهار" to 4, "پنج" to 5,
        "شش" to 6, "شیش" to 6, "هفت" to 7, "هشت" to 8, "نه" to 9, "ده" to 10,
        "یازده" to 11, "دوازده" to 12, "سیزده" to 13, "چهارده" to 14, "پانزده" to 15,
        "پونزده" to 15, "شانزده" to 16, "شونزده" to 16, "هفده" to 17, "هجده" to 18,
        "نوزده" to 19, "بیست" to 20, "سی" to 30, "چهل" to 40, "پنجاه" to 50,
        "شصت" to 60, "هفتاد" to 70, "هشتاد" to 80, "نود" to 90
    )

    private val COUNTERS = setOf(
        "تا", "عدد", "دونه", "دانه", "جفت", "دست", "دسته", "بسته", "حلقه", "شاخه", "سری", "ست"
    )

    /** «۲عدد» / «۴تا» چسبیده */
    private val GLUED = Regex("^(\\d+)(عدد|تا|دونه|دانه|جفت|دست|دسته|بسته|حلقه|شاخه|سری|ست)$")

    /**
     * متن گفتار → اقلام. هر قلم با تعداد خودش؛ اگر یک کالا دوبار گفته شود دو قلم
     * جدا برمی‌گردد و UI آن‌ها را به ردیف‌های جدا اضافه می‌کند.
     */
    fun parse(text: String): List<VoiceOrderItem> {
        val raw = text.trim()
        if (raw.isBlank()) return emptyList()
        // ویرگول/سمی‌کالن/خط جدید هم مرز قلم‌اند؛ یکدست‌سازی به «و» و بعد توکن‌بندی
        val tokens = raw
            .replace(Regex("[,\\n،;؛]+"), " و ")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
        if (tokens.isEmpty()) return emptyList()

        val result = mutableListOf<VoiceOrderItem>()
        var nameTokens = mutableListOf<String>()
        var pendingQty: Int? = null

        fun flush(explicit: Int? = null) {
            val quantity = (explicit ?: pendingQty ?: 1).coerceIn(1, 999)
            val query = nameTokens.joinToString(" ").trim()
            nameTokens = mutableListOf()
            pendingQty = null
            if (query.isNotBlank()) result.add(VoiceOrderItem(query = query, quantity = quantity))
        }

        var i = 0
        while (i < tokens.size) {
            val token = tokens[i]
            val look = lookup(token)
            val nextLook = tokens.getOrNull(i + 1)?.let { lookup(it) }
            val nextQty = quantityOf(nextLook)
            val isLast = i == tokens.lastIndex

            // «و» تنها: مرز قلم — مگر داخل عدد مرکب («بیست و سه عدد دیسک»)
            if (look == "و") {
                val continuesCompound = nameTokens.isEmpty() &&
                    pendingQty != null && pendingQty!! in 20..90 && pendingQty!! % 10 == 0 &&
                    nextQty != null && nextQty in 1..9
                if (!continuesCompound && nameTokens.isNotEmpty()) flush()
                i++
                continue
            }

            // «۲عدد»
            val glued = GLUED.find(look)
            if (glued != null) {
                val n = glued.groupValues[1].toIntOrNull()
                if (n != null) {
                    if (nameTokens.isNotEmpty()) flush(n) else pendingQty = n
                }
                i++
                continue
            }

            val numeric = look.toIntOrNull()
            val wordQty = NUMBER_WORDS[look]
            // «و»/ویرگول و پایان جمله، هر دو آخر قلم حساب می‌شوند
            val chunkEnds = isLast || nextLook == "و"

            if (numeric != null) {
                when {
                    // «۴ عدد شمع» / «دیسک ۴ عدد»
                    nextLook in COUNTERS -> {
                        if (nameTokens.isNotEmpty()) flush(numeric) else pendingQty = numeric
                        i += 2
                        continue
                    }
                    // عدد تنها: فقط به‌عنوان تعداد نگه داشته می‌شود
                    nameTokens.isEmpty() && chunkEnds -> {
                        pendingQty = numeric
                        i++
                        continue
                    }
                    // «دیسک ۲۰» → تعداد ۲۰ (عدد مدل خودرو معمولاً بزرگ‌تر است: ۲۰۶، ۴۰۵)
                    chunkEnds && numeric in 1..60 -> {
                        flush(numeric)
                        i++
                        continue
                    }
                    else -> nameTokens.add(token) // بخشی از نام: مدل خودرو / شمارهٔ فنی
                }
                i++
                continue
            }

            if (wordQty != null) {
                when {
                    // «دو تا تسمه تایم سمند» / «تسمه تایم سمند دو عدد»
                    nextLook in COUNTERS -> {
                        if (nameTokens.isNotEmpty()) flush(wordQty)
                        else pendingQty = compound(pendingQty, wordQty)
                        i += 2
                        continue
                    }
                    // پیش از نام کالا: «بیست و سه دیسک»
                    nameTokens.isEmpty() -> {
                        pendingQty = compound(pendingQty, wordQty)
                        i++
                        continue
                    }
                    // انتهای قلم بدون شمارنده: «دینام پژو ۴۰۵ سه، لنت پراید دو»
                    chunkEnds -> {
                        flush(wordQty)
                        i++
                        continue
                    }
                    else -> nameTokens.add(token) // بخشی از نام: «شمع دو پلاتین»
                }
                i++
                continue
            }

            // شمارندهٔ رابط بین دو قلم («دیسک ۲۰۶ تا ۲ تا») از نام حذف می‌شود
            if (look in COUNTERS && nameTokens.isNotEmpty() && nextQty != null) {
                i++
                continue
            }

            nameTokens.add(token)
            i++
        }

        if (nameTokens.isNotEmpty()) flush()
        return result
    }

    /** مقدار عددی یک توکن (رقمی یا حروفی) برای تشخیص «کمیت» */
    private fun quantityOf(look: String?): Int? {
        if (look == null) return null
        return look.toIntOrNull() ?: NUMBER_WORDS[look]
    }

    /** «بیست» + «سه» → ۲۳ (فقط ترکیب معتبر دهگان + یکان) */
    private fun compound(current: Int?, add: Int): Int =
        if (current != null && current in 20..90 && current % 10 == 0 && add in 1..9) current + add
        else add

    /** برای مقایسه: ارقام به لاتین، ی/ک عربی به فارسی، حروف کوچک */
    private fun lookup(token: String): String =
        normalizeDigits(token)
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .lowercase()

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
