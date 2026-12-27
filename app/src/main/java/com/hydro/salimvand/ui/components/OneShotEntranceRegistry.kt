package com.hydro.salimvand.ui.components

/**
 * حافظهٔ کوتاه‌مدت اجرای برنامه برای انیمیشن‌های ورود.
 *
 * Compose بعد از navigation یا بستن شیت composition را از بین می‌برد؛ بنابراین
 * `remember` به‌تنهایی نمی‌تواند بگوید این عنصر قبلاً دیده شده است. کلیدهای
 * معنادار (screen + item id) اینجا برای عمر همین process نگهداری می‌شوند.
 */
internal object OneShotEntranceRegistry {
    private val seenKeys = mutableSetOf<String>()

    /** اولین بار که یک عنصر دیده شود، true و کلید را ثبت می‌کند. */
    @Synchronized
    fun claim(key: String): Boolean = seenKeys.add(key)
}
