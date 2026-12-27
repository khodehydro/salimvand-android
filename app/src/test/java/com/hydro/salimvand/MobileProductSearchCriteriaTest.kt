package com.hydro.salimvand

import com.hydro.salimvand.data.ProductSort
import com.hydro.salimvand.data.StockFilter
import com.hydro.salimvand.data.remote.MobileProductSearchCriteria
import com.hydro.salimvand.data.remote.MobileProductSearchContract
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** قرارداد pure-Kotlin درخواست دیالوگ؛ بدون Android/Compose اجرا می‌شود. */
class MobileProductSearchCriteriaTest {

    @Test
    fun `all dialog parameters use server values and rial strings`() {
        val criteria = MobileProductSearchCriteria(
            query = "  ۲۰۶  ",
            categoryId = "category-1",
            brandId = "brand-1",
            locationId = "location-1",
            stock = StockFilter.LOW,
            nameQuery = "  جلو  ",
            minPriceRial = "2500000",
            maxPriceRial = "9000000",
            sort = ProductSort.PRICE_ASC,
            inStock = true,
            status = "active"
        )

        val params = MobileProductSearchContract.queryParams(criteria, page = 2, pageSize = 60)

        assertEquals("206", params["q"])
        assertEquals("2", params["page"])
        assertEquals("50", params["pageSize"])
        assertEquals("category-1", params["categoryId"])
        assertEquals("brand-1", params["brandId"])
        assertEquals("location-1", params["locationId"])
        assertEquals("low", params["stock"])
        assertEquals("جلو", params["nameQuery"])
        assertEquals("2500000", params["minPrice"])
        assertEquals("9000000", params["maxPrice"])
        assertEquals("price-asc", params["sort"])
        assertEquals("true", params["inStock"])
        assertEquals("active", params["status"])
    }

    @Test
    fun `blank query still has an explicit filter and sort snapshot`() {
        val params = MobileProductSearchContract.queryParams(MobileProductSearchCriteria())

        assertFalse(params.containsKey("q"))
        assertEquals("1", params["page"])
        assertEquals("24", params["pageSize"])
        assertEquals("all", params["stock"])
        assertEquals("name", params["sort"])
        assertFalse(params.containsKey("nameQuery"))
        assertFalse(params.containsKey("minPrice"))
        assertFalse(params.containsKey("maxPrice"))
    }

    @Test
    fun `toman input becomes rial without floating point`() {
        assertEquals("10", MobileProductSearchContract.tomanToRial("1"))
        assertEquals("2500000", MobileProductSearchContract.tomanToRial("۲۵۰٬۰۰۰"))
        assertEquals("9999999999990", MobileProductSearchContract.tomanToRial("999999999999"))
        assertNull(MobileProductSearchContract.tomanToRial(" "))
    }

    @Test
    fun `stock and every sort map to the contract`() {
        assertEquals("all", MobileProductSearchContract.stockValue(StockFilter.ALL))
        assertEquals("low", MobileProductSearchContract.stockValue(StockFilter.LOW))
        assertEquals("out", MobileProductSearchContract.stockValue(StockFilter.OUT))
        assertEquals("name", MobileProductSearchContract.sortValue(ProductSort.NAME))
        assertEquals("stock-desc", MobileProductSearchContract.sortValue(ProductSort.STOCK))
        assertEquals("stock-asc", MobileProductSearchContract.sortValue(ProductSort.STOCK_ASC))
        assertEquals("price-desc", MobileProductSearchContract.sortValue(ProductSort.PRICE))
        assertEquals("price-asc", MobileProductSearchContract.sortValue(ProductSort.PRICE_ASC))
    }

    @Test
    fun `legacy demo identifiers are not treated as server UUIDs`() {
        assertTrue(MobileProductSearchContract.isServerId("8f2c42a4-1234-4abc-8def-1234567890ab"))
        assertFalse(MobileProductSearchContract.isServerId("brand-1"))
        assertFalse(MobileProductSearchContract.isServerId("A-01"))
        assertFalse(MobileProductSearchContract.isServerId(null))
    }

    @Test
    fun `criteria equality keeps pagination on the same filters`() {
        val first = MobileProductSearchCriteria(query = "لنت", brandId = "b-1").normalized()
        val same = first.copy()
        val changed = first.copy(brandId = "b-2")

        assertTrue(first == same)
        assertFalse(first == changed)
        assertEquals("لنت", first.query)
    }
}
