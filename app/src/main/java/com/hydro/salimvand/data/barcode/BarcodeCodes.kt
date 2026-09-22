package com.hydro.salimvand.data.barcode

import com.hydro.salimvand.data.Product

/**
 * نرمال‌سازی و تطبیق کد اسکن‌شده با کاتالوگ محلی.
 *
 * در عمل یک برچسب ممکن است به چند شکل خوانده شود: با فاصله/خط‌تیره («626-000-1000014»)،
 * با رقم پیشوند صفر (UPC-A دوازده‌رقمی در برابر EAN-13 سیزده‌رقمی)، یا با حروف بزرگ و
 * کوچک متفاوت. پس چند «نامزد» ساخته می‌شود و همه امتحان می‌شوند.
 */
object BarcodeCodes {

    /** حداکثر تعداد نامزدها برای جلوگیری از جست‌وجوی بی‌فایده */
    private const val MAX_VARIANTS = 8

    /** کد خام → فهرست نامزدهای جست‌وجو (بدون تکرار، به‌ترتیب اولویت) */
    fun variants(raw: String): List<String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()
        val out = LinkedHashSet<String>()
        out.add(trimmed)
        // جداکننده‌های رایج روی برچسب‌ها
        val compact = trimmed.replace(Regex("[\\s\\-_/.]"), "")
        if (compact.isNotEmpty()) out.add(compact)
        val upper = trimmed.uppercase()
        if (upper != trimmed) out.add(upper)
        val compactUpper = compact.uppercase()
        if (compactUpper.isNotEmpty() && compactUpper != compact) out.add(compactUpper)
        // UPC-A ↔ EAN-13: برچسب دوازده‌رقمی در کاتالوگ ممکن است سیزده‌رقمی ذخیره شده باشد
        if (compact.all { it.isDigit() }) {
            when (compact.length) {
                12 -> out.add("0$compact")
                13 -> if (compact.startsWith("0")) out.add(compact.substring(1))
                14 -> if (compact.startsWith("0")) out.add(compact.substring(1))
            }
        }
        return out.take(MAX_VARIANTS)
    }

    /**
     * جست‌وجو در کاتالوگ محلی: اول بارکد، بعد کد کالا، بعد شمارهٔ فنی — همه
     * بدون حساسیت به بزرگی/کوچکی حرف و با نادیده‌گرفتن فاصله/خط‌تیره.
     * QR برخی فروشگاه‌ها کد داخلی یا شمارهٔ فنی را نگه می‌دارد، پس این ترتیب
     * به‌کار می‌آید.
     */
    fun matchLocal(raw: String, products: List<Product>): Product? {
        val candidates = variants(raw)
        if (candidates.isEmpty() || products.isEmpty()) return null
        val folded = candidates.map { fold(it) }.toSet()
        products.firstOrNull { p -> fold(p.barcode).let { it.isNotEmpty() && it in folded } }
            ?.let { return it }
        products.firstOrNull { p -> fold(p.code).let { it.isNotEmpty() && it in folded } }
            ?.let { return it }
        return products.firstOrNull { p -> fold(p.partNumber).let { it.isNotEmpty() && it in folded } }
    }

    /** برای مقایسه: بدون فاصله/خط‌تیره، حروف کوچک، ارقام لاتین */
    fun fold(value: String): String = com.hydro.salimvand.data.voice.VoiceRuleParser
        .normalizeDigits(value)
        .trim()
        .lowercase()
        .replace(Regex("[\\s\\-_/.]"), "")

    /** نمایش کوتاه کد برای UI (QR ممکن است متن بلند باشد) */
    fun display(code: String, max: Int = 24): String =
        if (code.length <= max) code else code.take(max - 1) + "…"
}
