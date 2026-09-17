package com.hydro.salimvand

import com.hydro.salimvand.util.moneyInputFa
import com.hydro.salimvand.util.normalizeDigits
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {

    @Test
    fun `ورودی مبلغ سه‌رقم سه‌رقم و با ارقام فارسی نمایش داده می‌شود`() {
        assertEquals("۱٬۲۳۴٬۵۶۷", "1234567".moneyInputFa())
        assertEquals("۹۸٬۷۶۵", "۹۸٬۷۶۵".moneyInputFa())
        assertEquals("۰", "000".moneyInputFa())
        assertEquals("", "".moneyInputFa())
    }

    @Test
    fun `مبلغ قالب‌بندی شده برای ارسال به سرور به رقم لاتین بازمی‌گردد`() {
        val apiDigits = "۱۲٬۳۴۵٬۶۷۸".moneyInputFa()
            .normalizeDigits()
            .filter(Char::isDigit)
        assertEquals("12345678", apiDigits)
    }
}
