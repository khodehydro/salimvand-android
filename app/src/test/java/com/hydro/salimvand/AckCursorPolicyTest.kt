package com.hydro.salimvand

import com.hydro.salimvand.data.remote.AckCursorPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * فاز ۲ بهینه‌سازی (سرور 3fef116): ack غنی‌شدهٔ applied حاوی changes + cursor است.
 * cursor محلی فقط وقتی جلو می‌رود که تغییرات ack به cursor فعلی «پیوسته» باشند؛
 * وگرنه تغییرات میانیِ پنل وب/دستگاه‌های دیگر از pull بعدی حذف می‌شدند.
 */
class AckCursorPolicyTest {

    @Test
    fun `حالت عادی - تغییرات پیوسته cursor را جلو می‌برد`() {
        // cursor محلی 124، عملیات ما revisions 125..127 را منتشر کرده
        assertEquals(
            "127",
            AckCursorPolicy.nextCursor("124", listOf("125", "126", "127"), "127")
        )
    }

    @Test
    fun `تغییر تکی درست بعد از cursor محلی هم پیوسته است`() {
        assertEquals("125", AckCursorPolicy.nextCursor("124", listOf("125"), "125"))
    }

    @Test
    fun `شکاف در revision یعنی تغییرات دیگران بین راه است - cursor ثابت می‌ماند`() {
        // cursor محلی 100 ولی تغییرات ما از 125 شروع می‌شود؛ 101..124 متعلق به
        // پنل وب است و هنوز pull نشده — جلو بردن cursor یعنی از دست دادنشان
        assertNull(AckCursorPolicy.nextCursor("100", listOf("125", "126"), "126"))
    }

    @Test
    fun `ack بدون تغییر watermark سراسری است و cursor را جابه‌جا نمی‌کند`() {
        // سرور برای عملیات بدون انتشار، watermark کل جدول را می‌فرستد
        assertNull(AckCursorPolicy.nextCursor("100", emptyList(), "500"))
    }

    @Test
    fun `cursor عقب‌تر یا مساوی نادیده گرفته می‌شود`() {
        assertNull(AckCursorPolicy.nextCursor("127", listOf("125", "126"), "126"))
        assertNull(AckCursorPolicy.nextCursor("127", listOf("127"), "127"))
    }

    @Test
    fun `مقادیر غایب یا خراب امن هستند`() {
        assertNull(AckCursorPolicy.nextCursor("100", listOf("101"), null))
        assertNull(AckCursorPolicy.nextCursor("100", listOf(null, "abc"), "102"))
        // cursor محلی نامعتبر → صفر فرض می‌شود؛ تغییر از 1 پیوسته است
        assertEquals("1", AckCursorPolicy.nextCursor(null, listOf("1"), "1"))
        assertEquals("2", AckCursorPolicy.nextCursor("junk", listOf("1", "2"), "2"))
    }

    @Test
    fun `revision های نامرتب هم درست ارزیابی می‌شوند`() {
        // پیوستگی با کمینهٔ revisions سنجیده می‌شود نه اولین عضو
        assertEquals("127", AckCursorPolicy.nextCursor("124", listOf("127", "125", "126"), "127"))
    }
}
