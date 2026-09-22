package com.hydro.salimvand

import com.hydro.salimvand.data.CartLine
import com.hydro.salimvand.data.CartRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * سناریوی گزارش‌شدهٔ کاربر: «تسمه تایم سمند» یک‌بار با اسکن و یک‌بار با صوت
 * اضافه شده بود و در فاکتور دو ردیف یک‌عددی می‌شد؛ سرور نیز تکرار «شناسهٔ قلم
 * موجودی» را با خطا رد می‌کند. این تست‌ها همان مسیر را می‌سنجند.
 */
class CartRulesTest {

    // یک قلم موجودی با دو نمایش محلی متفاوت
    private val itemId = "6f0c1a44-1111-2222-3333-444455556666"
    private val fromOptions = "sale-$itemId"          // از /invoices/options
    private val fromCatalog = "9a8b7c6d-0000-1111-2222-333344445555" // UUID محصول

    @Test
    fun `قلم_یکسان_با_دو_شناسهٔ_محلی_یک_ردیف_می‌شود`() {
        val lines = listOf(fromOptions to itemId)
        // افزودن دوم فقط با شناسهٔ کاتالوگ و همان itemId
        assertEquals(0, CartRules.mergeIndex(lines, fromCatalog, itemId))
    }

    @Test
    fun `اسکن_پس_از_صوت_هم_همان_ردیف_را_می_شناسد`() {
        val lines = listOf(fromCatalog to itemId)
        assertEquals(0, CartRules.mergeIndex(lines, fromOptions, itemId))
    }

    @Test
    fun `شناسه_گزینه‌های_فاکتور_بدون_itemId_هم_شناخته_می‌شود`() {
        // ردیف با شناسهٔ فروش ولی بدون itemId ثبت‌شده: با شناسهٔ کاتالوگِ دارای itemId پیدا می‌شود
        assertEquals(0, CartRules.mergeIndex(listOf(fromOptions to ""), fromCatalog, itemId))
        // برعکسش ممکن نیست: ردیف کاتالوگی بدون itemId هیچ نشانه‌ای برای تطبیق ندارد
        assertEquals(-1, CartRules.mergeIndex(listOf(fromCatalog to ""), fromOptions, ""))
    }

    @Test
    fun `کالاهای_متفاوت_ادغام_نمی‌شوند`() {
        val other = "sale-00000000-9999-8888-7777-666655554444"
        assertEquals(-1, CartRules.mergeIndex(listOf(fromOptions to itemId), other, "00000000-9999-8888-7777-666655554444"))
        assertEquals(-1, CartRules.mergeIndex(listOf(fromOptions to itemId), fromCatalog, "another-item-id"))
        assertEquals(-1, CartRules.mergeIndex(emptyList(), fromCatalog, itemId))
        assertEquals(-1, CartRules.mergeIndex(listOf("" to ""), "", ""))
    }

    @Test
    fun `شناسهٔ_قابل_ارسال_جای_شناسهٔ_ناقص_نشسته_می‌شود`() {
        // ردیف فعلی itemId ندارد → شناسهٔ کالای تازه که قابل ارسال است جایگزین می‌شود
        assertEquals(fromOptions, CartRules.preferredProductId(fromCatalog, "", fromOptions, itemId))
        // ردیف فعلی itemId دارد → همان می‌ماند (شناسهٔ ارسالی سرور تغییری نمی‌کند)
        assertEquals(fromOptions, CartRules.preferredProductId(fromOptions, itemId, fromCatalog, itemId))
    }

    @Test
    fun `ادغام_تکراری‌ها_تعداد_را_جمع_می‌کند`() {
        val cart = listOf(
            CartLine(fromOptions, 1, 850_000L),
            CartLine(fromCatalog, 1, 850_000L),
            CartLine("sale-other", 2, 100L)
        )
        val itemIds = mapOf(
            fromOptions to itemId,
            fromCatalog to itemId,
            "sale-other" to "other"
        )
        val merged = CartRules.mergeDuplicates(cart) { itemIds[it] }
        assertEquals(2, merged.size)
        assertEquals(2, merged[0].quantity)
        assertEquals(fromOptions, merged[0].productId)
        assertEquals(850_000L, merged[0].unitPrice)
        assertEquals(2, merged[1].quantity)
    }

    @Test
    fun `بارکد_و_صوت_روی_هم_تعداد_دو_می‌شود`() {
        // شبیه‌سازی addToCart: ردیف اسکن‌شده، بعد افزودن صوتی همان قلم
        val cart = mutableListOf(CartLine(fromOptions, 1, 850_000L))
        val index = CartRules.mergeIndex(cart.map { it.productId to itemId }, fromCatalog, itemId)
        assertTrue(index >= 0)
        cart[index] = cart[index].copy(quantity = cart[index].quantity + 1)
        assertEquals(1, cart.size)
        assertEquals(2, cart[0].quantity)
        // و payload ارسالی فقط یک شناسهٔ قلم موجودی دارد
        val payloadItems = cart.map { it.productId.removePrefix(CartRules.SALE_PREFIX) }
        assertEquals(1, payloadItems.size)
        assertEquals(itemId, payloadItems[0])
    }
}
