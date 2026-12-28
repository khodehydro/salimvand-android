package com.hydro.salimvand.util

/**
 * مقیاس متن اختصاصی اپلیکیشن. مقدار این مقیاس از fontScale سیستم جدا است و
 * فقط از طریق تنظیمات درون اپ تغییر می‌کند.
 */
object AppTextScale {
    const val DEFAULT = 1f
    const val MIN = 0.85f
    const val MAX = 1.30f

    val RANGE: ClosedFloatingPointRange<Float> = MIN..MAX

    /** مقادیر نامعتبر یا خارج از بازه را به مقدار امن برمی‌گرداند. */
    fun coerce(value: Float): Float {
        if (value.isNaN()) return DEFAULT
        return value.coerceIn(MIN, MAX)
    }
}
