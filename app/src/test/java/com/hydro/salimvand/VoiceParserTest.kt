package com.hydro.salimvand

import com.hydro.salimvand.data.voice.VoiceProductMatcher
import com.hydro.salimvand.data.voice.VoiceRuleParser
import com.hydro.salimvand.data.voice.VoiceSearchQuery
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
    fun parsesQuantityAfterName() {
        // نمونهٔ خود کاربر: تعداد بعد از نام کالا گفته می‌شود
        val items = VoiceRuleParser.parse("تسمه تایم سمند دو عدد دینام پژو 405 سه عدد")
        assertEquals(2, items.size)
        assertEquals("تسمه تایم سمند", items[0].query)
        assertEquals(2, items[0].quantity)
        assertEquals("دینام پژو 405", items[1].query)
        assertEquals(3, items[1].quantity)
    }

    @Test
    fun parsesQuantityAfterNameWithoutCounter() {
        val items = VoiceRuleParser.parse("دینام پژو ۴۰۵ سه و لنت ترمز پراید دو")
        assertEquals(2, items.size)
        assertEquals("دینام پژو ۴۰۵", items[0].query)
        assertEquals(3, items[0].quantity)
        assertEquals("لنت ترمز پراید", items[1].query)
        assertEquals(2, items[1].quantity)
    }

    @Test
    fun compoundNumberWordsAreOneQuantity() {
        val items = VoiceRuleParser.parse("بیست و سه عدد پیچ سرسیلندر")
        assertEquals(1, items.size)
        assertEquals(23, items[0].quantity)
        assertEquals("پیچ سرسیلندر", items[0].query)
    }

    @Test
    fun modelNumberStaysPartOfName() {
        val items = VoiceRuleParser.parse("وایر شمع 405 بوش")
        assertEquals(1, items.size)
        assertEquals(1, items[0].quantity)
        assertEquals("وایر شمع 405 بوش", items[0].query)
    }

    @Test
    fun trailingSmallNumberIsQuantity() {
        val items = VoiceRuleParser.parse("دیسک صفحه پراید ۲۰")
        assertEquals(1, items.size)
        assertEquals(20, items[0].quantity)
        assertEquals("دیسک صفحه پراید", items[0].query)
    }

    @Test
    fun threeItemsInOneUtterance() {
        val items = VoiceRuleParser.parse("دو عدد تسمه تایم سمند، یک عدد دینام پژو ۲۰۶ و ۴ تا وایر شمع")
        assertEquals(3, items.size)
        assertEquals(2, items[0].quantity)
        assertEquals("تسمه تایم سمند", items[0].query)
        assertEquals(1, items[1].quantity)
        assertEquals("دینام پژو ۲۰۶", items[1].query)
        assertEquals(4, items[2].quantity)
        assertEquals("وایر شمع", items[2].query)
    }

    @Test
    fun gluedDigitAndCounter() {
        val items = VoiceRuleParser.parse("۲عدد فیلتر روغن پژو ۴۰۵")
        assertEquals(1, items.size)
        assertEquals(2, items[0].quantity)
        assertEquals("فیلتر روغن پژو ۴۰۵", items[0].query)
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

    // ---------- VoiceSearchQuery (جست‌وجوی صوتی در تب محصولات) ----------

    @Test
    fun searchPhraseDropsQuantityAndCounters() {
        assertEquals("لنت ترمز پراید", VoiceSearchQuery.phrase("سه تا لنت ترمز پراید"))
        assertEquals("فیلتر روغن", VoiceSearchQuery.phrase("۲ عدد فیلتر روغن"))
    }

    @Test
    fun searchPhraseKeepsModelNumberAndConvertsDigits() {
        // «۴۰۵» در انتهای عبارت عدد مدل است، نه تعداد
        assertEquals("فیلتر روغن پژو 405", VoiceSearchQuery.phrase("فیلتر روغن پژو ۴۰۵"))
    }

    @Test
    fun searchPhraseJoinsMultipleItems() {
        assertEquals(
            "لنت ترمز فیلتر روغن",
            VoiceSearchQuery.phrase("لنت ترمز و فیلتر روغن")
        )
    }

    @Test
    fun searchPhraseKeepsBrandPhrasesAndBlanks() {
        // عبارتی که پارسر قلمی از آن نمی‌سازد، خام می‌ماند
        assertEquals("بوش", VoiceSearchQuery.phrase(" بوش "))
        assertEquals("", VoiceSearchQuery.phrase("   "))
    }

    @Test
    fun searchPhraseMatchesCatalogEntry() {
        // عبارت صوتی باید همان کالای کاتالوگ را پیدا کند
        val phrase = VoiceSearchQuery.phrase("دو تا وایر شمع ۴۰۵ بوش")
        assertEquals("وایر شمع 405 بوش", phrase)
        val result = match(phrase)
        assertEquals("وایر شمع پژو 405", result.first().product.name)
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

    // ---------- جست‌وجوی «همهٔ واژه‌ها» (رفتار مشابه سرچ دستی) ----------

    private fun matchAll(query: String) = VoiceProductMatcher.matchAll(
        query = query,
        products = catalog,
        haystackOf = { VoiceProductMatcher.Haystack(name = it.name, brand = it.brand, code = it.code) }
    )

    @Test
    fun strictSearchKeepsOnlyProductsWithAllWords() {
        // «شمع پژو» باید فقط شمع‌های پژو را بیاورد، نه هر کالای پژو
        val result = matchAll("شمع پژو")
        assertEquals(1, result.size)
        assertEquals("وایر شمع پژو 405", result.first().product.name)
    }

    @Test
    fun strictSearchStillFiltersByModelNumber() {
        assertEquals(
            "وایر شمع پژو 405",
            matchAll("شمع 405").firstOrNull()?.product?.name
        )
        // شمع ۲۰۶ در کاتالوگ نیست → نتیجه‌ای نباید باشد (UI نزدیک‌ترین‌ها را نشان می‌دهد)
        assertTrue(matchAll("شمع 206").isEmpty())
    }

    @Test
    fun strictSearchIgnoresWordOrderAndArabicChars() {
        val result = matchAll("پژو شمع ۴۰۵")
        assertEquals(1, result.size)
        assertEquals("وایر شمع پژو 405", result.first().product.name)
    }

    @Test
    fun strictSearchReturnsEmptyWhenNoProductHasAllWords() {
        assertTrue(matchAll("شمع بنز").isEmpty())
    }

    @Test
    fun strictSearchRanksMoreSpecificProductFirst() {
        data class Row(val name: String, val brand: String = "", val code: String = "")
        val rows = listOf(
            Row("وایر شمع پژو 405 درجه یک اصلی شرکتی"),
            Row("شمع پژو 405")
        )
        val result = VoiceProductMatcher.matchAll(
            query = "شمع پژو",
            products = rows,
            haystackOf = { VoiceProductMatcher.Haystack(name = it.name, brand = it.brand, code = it.code) }
        )
        assertEquals(2, result.size)
        assertEquals("شمع پژو 405", result.first().product.name)
    }

    @Test
    fun partialSearchStillAvailableForFallback() {
        // fallback صفحهٔ محصولات: وقتی تطبیق کامل نبود، نزدیک‌ترین‌ها با matchNear
        // می‌آیند و در تساوی امتیاز، کالای با واژه‌های متنی بیشتر جلو می‌افتد
        val near = VoiceProductMatcher.matchNear(
            query = "شمع پژو 206",
            products = catalog,
            haystackOf = { VoiceProductMatcher.Haystack(name = it.name, brand = it.brand, code = it.code) }
        )
        assertTrue(near.isNotEmpty())
        assertEquals("وایر شمع پژو 405", near.first().product.name)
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
