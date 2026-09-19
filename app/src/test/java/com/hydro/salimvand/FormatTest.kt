package com.hydro.salimvand

import com.hydro.salimvand.util.moneyInputFa
import com.hydro.salimvand.util.normalizeDigits
import com.hydro.salimvand.util.numInputFa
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

    @Test
    fun `ورودی تعداد با ارقام فارسی و بدون جداکننده نمایش داده می‌شود`() {
        assertEquals("۱۲", "12".numInputFa())
        assertEquals("۱۲", "۱۲".numInputFa())
        assertEquals("۳", "۳ عدد".numInputFa())
        assertEquals("", "".numInputFa())
        // تعداد جداکنندهٔ هزارگان نمی‌گیرد (برخلاف مبلغ)
        assertEquals("۱۲۳۴", "1234".numInputFa())
    }

    @Test
    fun `ورودی تعداد فرمت‌شده برای ارسال به سرور به رقم لاتین بازمی‌گردد`() {
        val apiDigits = "۱۲۳".numInputFa().normalizeDigits().filter(Char::isDigit)
        assertEquals("123", apiDigits)
        assertEquals(123, apiDigits.toIntOrNull())
    }

    @Test
    fun `چرخهٔ کامل قیمت فرم محصول - تایپ، نمایش فارسی سه‌رقمی، ارسال لاتین`() {
        // کاربر ۵۰۰۰۰۰۰ تایپ می‌کند → نمایش ۵٬۰۰۰٬۰۰۰ → سرور 5000000 می‌گیرد
        val typed = "5000000"
        val shown = typed.moneyInputFa()
        assertEquals("۵٬۰۰۰٬۰۰۰", shown)
        val sentToServer = shown.normalizeDigits().filter(Char::isDigit).toLongOrNull()
        assertEquals(5000000L, sentToServer)
        // تایپ رقم اضافه روی مقدار فرمت‌شده هم درست بازچینش می‌شود
        assertEquals("۵۰٬۰۰۰٬۰۰۰", (shown + "0").moneyInputFa())
    }
}
