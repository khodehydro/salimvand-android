package com.hydro.salimvand

import com.hydro.salimvand.data.search.FaSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * تست آینهٔ نرمال‌سازی سرور برای جست‌وجوی آفلاین روی کش Room
 * (بخش ۷ راهنمای جست‌وجوی محصول): ارقام، حروف عربی/فارسی، نیم‌فاصله و
 * قرارداد «همهٔ توکن‌ها جایی باشند».
 */
class FaSearchTest {

    // ---------- نرمال‌سازی ----------

    @Test
    fun `persian arabic and latin digits normalize identically`() {
        assertEquals("206", FaSearch.normalize("۲۰۶"))
        assertEquals("206", FaSearch.normalize("٢٠٦"))  // ارقام عربی
        assertEquals("206", FaSearch.normalize("206"))
    }

    @Test
    fun `arabic letters map to persian`() {
        // «يدكي» با ي/ک عربی باید به «یدکی» فارسی نرمال شود
        assertEquals(FaSearch.normalize("یدکی"), FaSearch.normalize("يدكي"))
        assertEquals(FaSearch.normalize("يه"), FaSearch.normalize("یه"))
        assertTrue(FaSearch.matchesAllTokens("يدكي", "لنت یدکی پژو"))
    }

    @Test
    fun `zwnj behaves like space`() {
        assertEquals(FaSearch.normalize("می رود"), FaSearch.normalize("می‌رود"))
        // نیم‌فاصلهٔ چسبیده در کلمهٔ مرکب هم مثل فاصله رفتار می‌شود
        assertTrue(FaSearch.matchesAllTokens("برف پاک کن", "تیغهٔ برف‌پاک‌کن سمند"))
    }

    @Test
    fun `diacritics are stripped`() {
        assertEquals(FaSearch.normalize("دستگیره"), FaSearch.normalize("دَستگِیره"))
    }

    @Test
    fun `latin letters lowercased and punctuation becomes space`() {
        // علائم (خط تیره) به فاصله تبدیل می‌شوند؛ «SAM-0042» دو توکن می‌شود
        assertEquals("sam 42", FaSearch.normalize("SAM-42"))
        assertEquals("sam 0042", FaSearch.normalize("SAM-0042"))
        // پس جست‌وجوی «SAM-0042» روی کدِ همان شکل هم تطابق می‌دهد
        assertTrue(FaSearch.matchesAllTokens("SAM-0042", "SAM-0042"))
        assertTrue(FaSearch.matchesAllTokens("sam0042", "sam 0042") == false)
    }

    // ---------- قرارداد تطبیق توکنی ----------

    @Test
    fun `order independent token matching`() {
        val name = "دستگیره سقف سمند راست بژ روشن"
        // دو ترتیب متفاوت باید یکی باشند (قرارداد بخش ۱ راهنما)
        assertTrue(FaSearch.matchesAllTokens("دستگیره سقف سمند راست بژ روشن", name))
        assertTrue(FaSearch.matchesAllTokens("سقف سمند دستگیره بژ روشن راست", name))
        assertFalse(FaSearch.matchesAllTokens("سقف سمند دستگیره چپ", name))
    }

    @Test
    fun `every token must appear somewhere in the fields`() {
        val fields = arrayOf(
            "دستگیره سقف سمند راست",  // name
            "SAM-0042",                // code
            "98012345"                 // partNumber
        )
        // هر توکن در یکی از فیلدها باشد کافی است (AND بین توکن‌ها، OR بین فیلدها)
        assertTrue(FaSearch.matchesAllTokens("سمند 0042", *fields))
        assertTrue(FaSearch.matchesAllTokens("دستگیره 98012345", *fields))
        assertFalse(FaSearch.matchesAllTokens("سمند لنت", *fields))
    }

    @Test
    fun `empty query matches everything`() {
        assertTrue(FaSearch.matchesAllTokens("", "هر کالایی"))
        assertTrue(FaSearch.matchesAllTokens(emptyList(), ""))
    }

    @Test
    fun `empty haystack with nonempty tokens does not match`() {
        assertFalse(FaSearch.matchesAllTokens(listOf("سمند"), "  "))
    }

    @Test
    fun `single char typo is not matched offline by design`() {
        // غلط یک‌حرفی فقط روی سرور (فاصلهٔ ویرایش) تحمل می‌شود؛ آفلاین تطابق لفظی است.
        // این تست مرز دقت حالت آفلاین را مستند می‌کند.
        assertFalse(FaSearch.matchesAllTokens("دستگره سقف سمند", "دستگیره سقف سمند راست"))
        // اما همان عبارت توکن‌به‌توکن (با توکن درست) تطابق می‌دهد
        assertTrue(FaSearch.matchesAllTokens("دستگیره سقف سمند", "دستگیره سقف سمند راست"))
    }

    @Test
    fun `tokens split on any whitespace`() {
        assertEquals(listOf("سقف", "سمند"), FaSearch.tokens("  سقف   سمند  "))
        assertEquals(listOf("206", "دستگیره"), FaSearch.tokens("۲۰۶ دستگیره"))
    }

    @Test
    fun `punctuation-only local name filter does not match everything`() {
        val nameFilter = "!!!"
        val nameTokens = FaSearch.tokens(nameFilter)

        assertTrue(nameTokens.isEmpty())
        // خود FaSearch برای q خالی true می‌ماند؛ guard محلی nameFilter است.
        assertTrue(FaSearch.matchesAllTokens(nameTokens, "هر کالایی"))
        assertFalse(
            nameFilter.isBlank() ||
                (nameTokens.isNotEmpty() && FaSearch.matchesAllTokens(nameTokens, "هر کالایی"))
        )
        val blankNameFilter = ""
        val blankNameTokens = FaSearch.tokens(blankNameFilter)
        assertTrue(
            blankNameFilter.isBlank() ||
                (blankNameTokens.isNotEmpty() &&
                    FaSearch.matchesAllTokens(blankNameTokens, "هر کالایی"))
        )
    }
}
