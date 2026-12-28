package com.hydro.salimvand.data

/**
 * ترتیب طبیعی کد محل‌ها، هم‌راستا با `location-order.ts` سرور.
 *
 * کدها فقط در همان والد یکتا هستند؛ بنابراین مرتب‌کردن مسطح با `ORDER BY
 * code` هم A10 را قبل از A2 می‌گذارد و هم قفسه‌های انبارهای مختلف را مخلوط
 * می‌کند. اینجا مسیر انبار › قفسه › سبد مقایسه می‌شود و ارقام فارسی/عربی نیز
 * به رقم لاتین تبدیل می‌شوند.
 */
object LocationOrder {

    private fun latinDigits(value: String): String = buildString(value.length) {
        value.forEach { char ->
            val digit = when (char) {
                in '۰'..'۹' -> char.code - '۰'.code
                in '٠'..'٩' -> char.code - '٠'.code
                else -> null
            }
            append(if (digit == null) char else ('0'.code + digit).toChar())
        }
    }

    private data class Chunk(val value: String, val numeric: Boolean)

    private fun chunks(value: String): List<Chunk> =
        Regex("\\d+|\\D+").findAll(latinDigits(value)).map {
            Chunk(it.value, it.value.all(Char::isDigit))
        }.toList()

    /** مقایسهٔ طبیعی یک کد، بدون تکیه بر نام نمایشی محل. */
    fun compareNaturalCode(a: String, b: String): Int {
        if (a == b) return 0
        val left = chunks(a)
        val right = chunks(b)
        val shared = minOf(left.size, right.size)
        for (index in 0 until shared) {
            val x = left[index]
            val y = right[index]
            if (x.numeric && y.numeric) {
                // مثل سرور: ابتدا ارزش عددی، بعد شکل کوتاه‌تر (1 قبل از 01).
                val xDigits = x.value.trimStart('0')
                val yDigits = y.value.trimStart('0')
                if (xDigits.length != yDigits.length) {
                    return if (xDigits.length < yDigits.length) -1 else 1
                }
                if (xDigits != yDigits) return xDigits.compareTo(yDigits)
                if (x.value.length != y.value.length) {
                    return if (x.value.length < y.value.length) -1 else 1
                }
                continue
            }
            val xLower = x.value.lowercase()
            val yLower = y.value.lowercase()
            if (xLower != yLower) return xLower.compareTo(yLower)
            if (x.value != y.value) return x.value.compareTo(y.value)
        }
        if (left.size != right.size) return if (left.size < right.size) -1 else 1
        return a.compareTo(b)
    }

    private fun path(location: Shelf, byId: Map<String, Shelf>): List<String> {
        val codes = mutableListOf<String>()
        val seen = mutableSetOf<String>()
        var current: Shelf? = location
        while (true) {
            val node = current ?: break
            // همانند مسیر درختی سرور، هر شناسه فقط یک‌بار پیمایش می‌شود؛
            // در چرخهٔ parentId هم ترتیب پایدار و بدون بازگشت باقی می‌ماند.
            if (!seen.add(node.id)) break
            // نام نمایشی هرگز مبنای مرتب‌سازی نیست؛ برای ردیفِ بدون کد از
            // شناسهٔ سرور استفاده می‌شود تا ترتیب قابل‌تشخیص و پایدار بماند.
            codes.add(node.code.ifBlank { node.id })
            current = node.parentId.takeIf { it.isNotBlank() }?.let { byId[it] }
        }
        return codes.asReversed()
    }

    /**
     * ترتیب مسطح درخت: انبار، قفسه‌هایش به ترتیب کد، سپس سبدهای هر قفسه.
     * ورودی تغییر نمی‌کند و برای دادهٔ ناقص/چرخهٔ parent نیز متوقف می‌شود.
     */
    fun sortFlat(locations: List<Shelf>): List<Shelf> {
        if (locations.size < 2) return locations
        val byId = locations.filter { it.id.isNotBlank() }.associateBy { it.id }
        val paths = locations.associate { it to path(it, byId) }
        return locations.sortedWith { left, right ->
            val leftPath = paths.getValue(left)
            val rightPath = paths.getValue(right)
            val shared = minOf(leftPath.size, rightPath.size)
            var result = 0
            for (index in 0 until shared) {
                result = compareNaturalCode(leftPath[index], rightPath[index])
                if (result != 0) break
            }
            if (result == 0 && leftPath.size != rightPath.size) {
                result = if (leftPath.size < rightPath.size) -1 else 1
            }
            result
        }
    }
}
