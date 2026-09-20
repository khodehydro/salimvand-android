package com.hydro.salimvand

import com.hydro.salimvand.util.Jalali
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * صحت تبدیل میلادی→شمسی با تاریخ‌های مرجع تقویم رسمی.
 * فرمت خروجی باید دقیقاً با formatJalaliDate سرور (fa-IR-u-ca-persian) یکی باشد.
 */
class JalaliTest {

    @Test
    fun `نوروزها درست تبدیل می‌شوند`() {
        assertEquals(Triple(1402, 1, 1), Jalali.gregorianToJalali(2023, 3, 21))
        assertEquals(Triple(1403, 1, 1), Jalali.gregorianToJalali(2024, 3, 20))
        assertEquals(Triple(1404, 1, 1), Jalali.gregorianToJalali(2025, 3, 21))
    }

    @Test
    fun `سال کبیسهٔ میلادی و نیمهٔ دوم سال شمسی`() {
        assertEquals(Triple(1402, 12, 10), Jalali.gregorianToJalali(2024, 2, 29))
        assertEquals(Triple(1405, 6, 29), Jalali.gregorianToJalali(2026, 9, 20))
    }

    @Test
    fun `ISO کامل با زمان به تاریخ شمسی با ارقام فارسی تبدیل می‌شود`() {
        // 2026-09-20 UTC → همان روز به وقت تهران → ۱۴۰۵/۰۶/۲۹
        assertEquals("۱۴۰۵/۰۶/۲۹", Jalali.fromIso("2026-09-20T08:30:00.000Z"))
        // فقط تاریخ (بدون زمان) هم پذیرفته می‌شود
        assertEquals("۱۴۰۳/۰۱/۰۱", Jalali.fromIso("2024-03-20"))
    }

    @Test
    fun `نیمه‌شب UTC که به وقت تهران روز بعد است`() {
        // 21:30 UTC = 01:00 بامداد تهران روز بعد → تاریخ شمسی باید روز بعد باشد
        assertEquals("۱۴۰۵/۰۶/۳۰", Jalali.fromIso("2026-09-20T21:30:00.000Z"))
    }

    @Test
    fun `ورودی نامعتبر یا خالی، رشتهٔ خالی برمی‌گرداند`() {
        assertEquals("", Jalali.fromIso(null))
        assertEquals("", Jalali.fromIso(""))
        assertEquals("", Jalali.fromIso("  "))
        assertEquals("", Jalali.fromIso("invalid"))
        assertEquals("", Jalali.fromIso("null"))
    }
}
