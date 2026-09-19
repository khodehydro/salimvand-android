package com.hydro.salimvand

import com.hydro.salimvand.data.remote.ApiException
import com.hydro.salimvand.data.remote.SyncErrorRoute
import com.hydro.salimvand.data.remote.parseServerTimeMs
import com.hydro.salimvand.data.remote.routeForApiError
import com.hydro.salimvand.data.remote.serverCode
import com.hydro.salimvand.data.remote.serverMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * پوشش رگرسیون زنجیرهٔ باگ‌های P2002 (سه‌گانهٔ slug/barcode/code):
 *  - سرور از کامیت 3a2ac00 به بعد، P2002 را به‌شکل
 *    {"ok":false,"error":{"code":"CONFLICT","message":"مقدار تکراری برای …","detail":"P2002"}}
 *    با HTTP 409 برمی‌گرداند.
 *  - اندروید (کامیت e04cb1b) باید این 409 را «شکست کاربری» (Toast) بداند،
 *    نه «تضاد» (پنل حل تضاد) و نه «تلاش مجدد» (حلقهٔ retry بی‌پایان).
 */
class SyncErrorRoutingTest {

    /** بدنهٔ واقعی پاسخ سرور برای P2002 روی products.slug — عین production */
    private val p2002Body =
        """{"ok":false,"error":{"code":"CONFLICT","message":"مقدار تکراری برای products.slug؛ رکوردی با این مشخصات از قبل ثبت شده است","detail":"P2002"}}"""

    /** بدنهٔ واقعی تضاد موجودی — باید همچنان به پنل conflict برود */
    private val insufficientStockBody =
        """{"ok":false,"error":{"code":"INSUFFICIENT_STOCK","message":"موجودی کافی نیست","itemId":"i1"}}"""

    // ---- مسیریابی 409 ----

    @Test
    fun `409 با P2002 به FAILED می‌رود نه پنل تضاد`() {
        assertEquals(SyncErrorRoute.FAILED, routeForApiError(409, p2002Body))
    }

    @Test
    fun `409 با INSUFFICIENT_STOCK به CONFLICT می‌رود`() {
        assertEquals(SyncErrorRoute.CONFLICT, routeForApiError(409, insufficientStockBody))
    }

    @Test
    fun `409 با INSUFFICIENT_STOCK در قالب NestJS خام هم CONFLICT است`() {
        val nest = """{"statusCode":409,"message":"موجودی کافی نیست","error":"INSUFFICIENT_STOCK"}"""
        assertEquals(SyncErrorRoute.CONFLICT, routeForApiError(409, nest))
    }

    @Test
    fun `409 با بدنهٔ خالی FAILED است تا در حلقهٔ retry نماند`() {
        assertEquals(SyncErrorRoute.FAILED, routeForApiError(409, ""))
    }

    // ---- بقیهٔ نگاشت‌ها (بخش ۱۶ نقشهٔ راه) ----

    @Test
    fun `401 به WAITING_AUTH می‌رود`() {
        assertEquals(SyncErrorRoute.WAITING_AUTH, routeForApiError(401, ""))
    }

    @Test
    fun `408 و 429 و 5xx به RETRY می‌روند`() {
        assertEquals(SyncErrorRoute.RETRY, routeForApiError(408, ""))
        assertEquals(SyncErrorRoute.RETRY, routeForApiError(429, ""))
        assertEquals(SyncErrorRoute.RETRY, routeForApiError(500, ""))
        assertEquals(SyncErrorRoute.RETRY, routeForApiError(502, ""))
        assertEquals(SyncErrorRoute.RETRY, routeForApiError(503, ""))
    }

    @Test
    fun `سایر 4xx به FAILED می‌روند`() {
        assertEquals(SyncErrorRoute.FAILED, routeForApiError(400, ""))
        assertEquals(SyncErrorRoute.FAILED, routeForApiError(403, ""))
        assertEquals(SyncErrorRoute.FAILED, routeForApiError(404, ""))
        assertEquals(SyncErrorRoute.FAILED, routeForApiError(422, ""))
    }

    // ---- استخراج پیام و کد از پاکت استاندارد ----

    @Test
    fun `پیام فارسی P2002 از پاکت استاندارد استخراج می‌شود تا در Toast دیده شود`() {
        val e = ApiException(409, p2002Body)
        assertEquals(
            "مقدار تکراری برای products.slug؛ رکوردی با این مشخصات از قبل ثبت شده است",
            e.serverMessage()
        )
        assertEquals("CONFLICT", e.serverCode())
    }

    @Test
    fun `شکل خام NestJS همچنان پشتیبانی می‌شود`() {
        val e = ApiException(400, """{"statusCode":400,"message":"موجودی کافی نیست","error":"Bad Request"}""")
        assertEquals("موجودی کافی نیست", e.serverMessage())
    }

    @Test
    fun `اگر message نبود از error رشته‌ای استفاده می‌شود`() {
        val e = ApiException(403, """{"statusCode":403,"error":"Forbidden"}""")
        assertEquals("Forbidden", e.serverMessage())
    }

    @Test
    fun `بدنهٔ غیر JSON پیام خالی می‌دهد تا پیام پیش‌فرض فارسی نمایش داده شود`() {
        val e = ApiException(500, "Internal Server Error")
        assertEquals("", e.serverMessage())
        assertEquals("", e.serverCode())
    }

    // ---- هدر X-Response-Time (فاز ۱ بهینه‌سازی سرور: تفکیک زمان سرور از شبکه) ----

    @Test
    fun `قالب‌های رایج X-Response-Time به میلی‌ثانیه پارس می‌شوند`() {
        assertEquals(12L, parseServerTimeMs("12ms"))
        assertEquals(12L, parseServerTimeMs("12.5 ms"))
        assertEquals(12L, parseServerTimeMs("0.012s"))
        assertEquals(12L, parseServerTimeMs("12"))
        assertEquals(1500L, parseServerTimeMs("1.5s"))
        assertEquals(340L, parseServerTimeMs("340.7ms"))
    }

    @Test
    fun `هدر غایب یا نامعتبر X-Response-Time به‌جای crash مقدار null می‌دهد`() {
        assertNull(parseServerTimeMs(null))
        assertNull(parseServerTimeMs(""))
        assertNull(parseServerTimeMs("   "))
        assertNull(parseServerTimeMs("fast"))
    }
}
