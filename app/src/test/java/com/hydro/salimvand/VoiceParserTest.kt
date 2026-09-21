package com.hydro.salimvand

import com.hydro.salimvand.data.voice.VoiceProductMatcher
import com.hydro.salimvand.data.voice.VoiceRuleParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** تست پارسر قاعده‌مند و تطبیق‌گر کاتالوگ برای افزودن صوتی اقلام فاکتور */
class VoiceParserTest {

    // ---------- VoiceRuleParser ----------

    @Test
    fun parsesUserExampleSentence() {
        val items = VoiceRuleParser.parse("دو تا دیسک صفحه ۲۰۶ و سه تا وایر شمع ۴۰۵ بوش")
        assertEquals(2, items.size)
        assertEquals("دیسک صفحه ۲۰۶", items[0].query)
        assertEquals(2, items[0].quantity)
        assertEquals("وایر شمع ۴۰۵ بوش", items[1].query)
        assertEquals(3, items[1].quantity)
    }

    @Test
    fun defaultsQuantityToOne() {
        val items = VoiceRuleParser.parse("لنت ترمز پراید")
        assertEquals(1, items.size)
        assertEquals(1, items[0].quantity)
        assertEquals("لنت ترمز پراید", items[0].query)
    }

    @Test
    fun parsesAsciiAndPersianDigitQuantities() {
        val items = VoiceRuleParser.parse("۴ عدد شمع NGK، 10 تا فیلتر روغن")
        assertEquals(2, items.size)
        assertEquals(4, items[0].quantity)
        assertEquals("شمع NGK", items[0].query)
        assertEquals(10, items[1].quantity)
        assertEquals("فیلتر روغن", items[1].query)
    }

    @Test
    fun handlesCounterWords() {
        val items = VoiceRuleParser.parse("یک جفت کمک فنر جلو و دو دست لنت")
        assertEquals(2, items.size)
        assertEquals("کمک فنر جلو", items[0].query)
        assertEquals(1, items[0].quantity)
        assertEquals("لنت", items[1].query)
        assertEquals(2, items[1].quantity)
    }

    @Test
    fun blankInputYieldsNothing() {
        assertTrue(VoiceRuleParser.parse("   ").isEmpty())
    }

    // ---------- VoiceProductMatcher ----------

    private data class P(val name: String, val brand: String = "", val code: String = "")

    private val catalog = listOf(
        P("دیسک صفحه کلاچ پژو 206", brand = "والئو", code = "DSC-206"),
        P("دیسک صفحه کلاچ پژو 405", brand = "والئو", code = "DSC-405"),
        P("وایر شمع پژو 405", brand = "بوش", code = "WR-405"),
        P("وایر شمع پراید", brand = "NGK", code = "WR-PRD"),
        P("لنت ترمز جلو پراید", brand = "گلد", code = "LNT-PRD")
    )

    private fun match(query: String) = VoiceProductMatcher.match(
        query = query,
        products = catalog,
        haystackOf = { VoiceProductMatcher.Haystack(name = it.name, brand = it.brand, code = it.code) }
    )

    @Test
    fun matchesDiskByModelNumber() {
        val result = match("دیسک صفحه ۲۰۶")
        assertTrue(result.isNotEmpty())
        assertEquals("دیسک صفحه کلاچ پژو 206", result.first().product.name)
        assertTrue(result.first().score >= 0.999)
    }

    @Test
    fun matchesWireWithBrand() {
        val result = match("وایر شمع 405 بوش")
        assertEquals("وایر شمع پژو 405", result.first().product.name)
    }

    @Test
    fun bestOrNullRejectsAmbiguous() {
        // «دیسک صفحه» بدون مدل — هر دو دیسک هم‌امتیازند؛ انتخاب خودکار نباید انجام شود
        val candidates = match("دیسک صفحه")
        assertTrue(candidates.size >= 2)
        assertNull(VoiceProductMatcher.bestOrNull(candidates))
    }

    @Test
    fun bestOrNullAcceptsExact() {
        val best = VoiceProductMatcher.bestOrNull(match("لنت ترمز جلو پراید"))
        assertNotNull(best)
        assertEquals("لنت ترمز جلو پراید", best!!.product.name)
    }

    @Test
    fun noMatchReturnsEmpty() {
        assertTrue(match("گیربکس اتوماتیک بنز").isEmpty())
    }

    @Test
    fun normalizeUnifiesArabicCharsAndDigits() {
        assertEquals("دیسک 206", VoiceProductMatcher.normalize("ديسك ۲۰۶"))
    }
}
