package com.hydro.salimvand

import com.hydro.salimvand.data.LocationOrder
import com.hydro.salimvand.data.Shelf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationOrderTest {
    private fun location(id: String, code: String, parentId: String = "", type: String = "shelf") =
        Shelf(id = id, code = code, name = "نام نمایشی $id", parentId = parentId, type = type)

    @Test
    fun naturalCodeUsesDigitsInsteadOfDisplayName() {
        assertTrue(LocationOrder.compareNaturalCode("A2", "A10") < 0)
        assertTrue(LocationOrder.compareNaturalCode("قفسه ۲", "قفسه ۱۰") < 0)
        assertTrue(LocationOrder.compareNaturalCode("A٢", "A10") < 0)
        assertTrue(LocationOrder.compareNaturalCode("A1", "A01") < 0)
    }

    @Test
    fun flatTreeGroupsWarehousesAndOrdersShelvesAndBaskets() {
        val rows = listOf(
            location("a10", "A10", "wh1"),
            location("wh2", "WH2", type = "warehouse"),
            location("b10", "B10", "a2", "basket"),
            location("wh1", "WH1", type = "warehouse"),
            location("b2", "B2", "a2", "basket"),
            location("a2", "A2", "wh1")
        )
        assertEquals(
            listOf("wh1", "a2", "b2", "b10", "a10", "wh2"),
            LocationOrder.sortFlat(rows).map { it.id }
        )
        // ورودی اصلی تغییر نمی‌کند.
        assertEquals("a10", rows.first().id)
    }

    @Test
    fun blankCodeUsesServerIdForStableNaturalOrdering() {
        val rows = listOf(
            location("10", ""),
            location("2", "")
        )
        assertEquals(listOf("2", "10"), LocationOrder.sortFlat(rows).map { it.id })
    }

    @Test
    fun missingParentDoesNotPreventNaturalOrdering() {
        val rows = listOf(location("ten", "A10"), location("two", "A2"))
        assertEquals(listOf("two", "ten"), LocationOrder.sortFlat(rows).map { it.id })
    }
}
