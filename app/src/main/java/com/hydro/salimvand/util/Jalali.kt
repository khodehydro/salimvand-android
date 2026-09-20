package com.hydro.salimvand.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * تبدیل تاریخ میلادی به شمسی — سمت کلاینت.
 *
 * چرا لازم است: endpoint های bootstrap و GET /inventory/items فقط
 * `priceUpdatedAt` خام (ISO-8601) را می‌فرستند؛ نسخهٔ فرمت‌شدهٔ شمسی
 * (`priceUpdatedAtJalali`) فقط در payloadهای sync pull هست. بدون تبدیل محلی،
 * badge «قیمت فعلی از ...» بعد از هر full-refresh خالی می‌ماند.
 *
 * خروجی دقیقاً هم‌فرمتِ سرور است (Intl fa-IR-u-ca-persian با ماه/روز دو رقمی):
 * «۱۴۰۵/۰۶/۲۹».
 */
object Jalali {

    private val TEHRAN = ZoneId.of("Asia/Tehran")

    /** ISO-8601 (با یا بدون زمان) → «۱۴۰۵/۰۶/۲۹»؛ ورودی نامعتبر/خالی → "" */
    fun fromIso(iso: String?): String {
        val value = iso?.trim().orEmpty()
        if (value.isBlank()) return ""
        val date: LocalDate = try {
            Instant.parse(value).atZone(TEHRAN).toLocalDate()
        } catch (_: Exception) {
            try {
                LocalDate.parse(value.take(10))
            } catch (_: Exception) {
                return ""
            }
        }
        val (jy, jm, jd) = gregorianToJalali(date.year, date.monthValue, date.dayOfMonth)
        return buildString {
            append(jy)
            append('/')
            if (jm < 10) append('0')
            append(jm)
            append('/')
            if (jd < 10) append('0')
            append(jd)
        }.fa()
    }

    /**
     * الگوریتم استاندارد تبدیل میلادی→جلالی (دورهٔ ۳۳ ساله).
     * صحت با تاریخ‌های مرجع تست شده: نوروز ۱۴۰۲/۱۴۰۳/۱۴۰۴ و سال کبیسهٔ میلادی.
     */
    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + 365 * gy + (gy2 + 3) / 4 - (gy2 + 99) / 100 +
            (gy2 + 399) / 400 + gd + gdm[gm - 1]
        var jy = -1595 + 33 * (days / 12053)
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + days / 31
            jd = 1 + days % 31
        } else {
            jm = 7 + (days - 186) / 30
            jd = 1 + (days - 186) % 30
        }
        return Triple(jy, jm, jd)
    }
}
