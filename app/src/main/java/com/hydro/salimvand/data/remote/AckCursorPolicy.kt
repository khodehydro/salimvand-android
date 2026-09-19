package com.hydro.salimvand.data.remote

/**
 * سیاست جلو بردن cursor محلی بر اساس ack غنی‌شدهٔ فاز ۲ (سرور 3fef116).
 *
 * قاعدهٔ ایمنی: revision یک دنبالهٔ سراسری است که پنل وب و دستگاه‌های دیگر هم
 * در آن می‌نویسند. اگر بین cursor محلی و اولین تغییرِ این ack فاصله باشد
 * (revisionهای میانی متعلق به دیگران)، جلو بردن cursor آن تغییرات میانی را
 * برای همیشه از pull بعدی حذف می‌کند. پس cursor فقط وقتی جلو می‌رود که
 * تغییرات ack «پیوسته» به cursor محلی بچسبند؛ در غیر این صورت کش با ack
 * به‌روز می‌شود ولی cursor ثابت می‌ماند تا pull دوره‌ای میانی‌ها را بیاورد.
 */
object AckCursorPolicy {

    /** نتیجهٔ تصمیم: cursor جدید (برای ذخیره) یا null (دست نزن) */
    fun nextCursor(
        localCursor: String?,
        changeRevisions: List<String?>,
        ackCursor: String?
    ): String? {
        val local = localCursor?.toLongOrNull() ?: 0L
        val target = ackCursor?.toLongOrNull() ?: return null
        if (target <= local) return null
        // ack بدون تغییر: cursor آن watermark سراسری است، نه دنبالهٔ کار ما؛
        // جلو بردنش یعنی پریدن از روی تغییرات اعمال‌نشدهٔ دیگران.
        val revisions = changeRevisions.mapNotNull { it?.toLongOrNull() }
        if (revisions.isEmpty()) return null
        val min = revisions.min()
        // پیوستگی: هیچ revision میانیِ ندیده‌ای بین cursor محلی و این ack نیست
        return if (min <= local + 1) target.toString() else null
    }
}
