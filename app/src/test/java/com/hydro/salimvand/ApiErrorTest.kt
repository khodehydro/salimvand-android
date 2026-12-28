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
    fun `پیام‌های آرایه‌ای اعتبارسنجی سرور هم به فارسی نمایش داده می‌شوند`() {
        val e = ApiException(
            400,
            """{"statusCode":400,"message":["نام دسته الزامی است","کد دسته تکراری است"]}"""
        )
        assertEquals("نام دسته الزامی است، کد دسته تکراری است", e.serverMessage())
    }

    @Test
    fun `بدنهٔ غیر JSON رشتهٔ خالی می‌دهد تا پیام پیش‌فرض فارسی نمایش داده شود`() {
        val e = ApiException(500, "Internal Server Error")
        assertEquals("", e.serverMessage())
    }

    @Test
    fun `فقط seller و manager و super_admin اجازه صدور فاکتور دارند`() {
        val config = com.hydro.salimvand.data.remote.ApiConfig
        assertEquals(true, config.isInvoiceRoleAllowed("seller"))
        assertEquals(true, config.isInvoiceRoleAllowed("manager"))
        assertEquals(true, config.isInvoiceRoleAllowed("super_admin"))
        assertEquals(false, config.isInvoiceRoleAllowed("warehouse"))
        assertEquals(false, config.isInvoiceRoleAllowed("accountant"))
        assertEquals(false, config.isInvoiceRoleAllowed("wholesale"))
    }

    @Test
    fun `نقش خالی قفل نمی‌شود و تصمیم با سرور است`() {
        val config = com.hydro.salimvand.data.remote.ApiConfig
        assertEquals(true, config.isInvoiceRoleAllowed(null))
        assertEquals(true, config.isInvoiceRoleAllowed(""))
    }
}
