package com.hydro.salimvand

import com.hydro.salimvand.data.remote.ApiException
import com.hydro.salimvand.data.remote.serverMessage
import org.junit.Assert.assertEquals
import org.junit.Test

/** شکل رسمی خطای سرور: {"statusCode":400,"message":"...","error":"..."} */
class ApiErrorTest {

    @Test
    fun `پیام سرور از شکل رسمی خطا استخراج می‌شود`() {
        val e = ApiException(
            400,
            """{"statusCode":400,"message":"موجودی کافی نیست","error":"Bad Request"}"""
        )
        assertEquals("موجودی کافی نیست", e.serverMessage())
    }

    @Test
    fun `اگر message نبود از error استفاده می‌شود`() {
        val e = ApiException(403, """{"statusCode":403,"error":"Forbidden"}""")
        assertEquals("Forbidden", e.serverMessage())
    }

    @Test
    fun `بدنهٔ غیر JSON رشتهٔ خالی می‌دهد تا پیام پیش‌فرض فارسی نمایش داده شود`() {
        val e = ApiException(500, "Internal Server Error")
        assertEquals("", e.serverMessage())
    }
}
