package com.hydro.salimvand

import com.hydro.salimvand.data.Shelf
import com.hydro.salimvand.data.ShelfTargets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** قفسه‌ها فقط از سرور می‌آیند و مقصد انتقال باید شناسهٔ سرور داشته باشد. */
class ShelfTargetsTest {

    private val warehouse = Shelf(code = "MAIN", id = "wh-1", name = "پایین اصلی", type = "warehouse")
    private val shelf11 = Shelf(code = "1.1", id = "loc-11", name = "۱.۱", parentId = "wh-1", type = "shelf")
    private val shelf12 = Shelf(code = "1.2", id = "loc-12", name = "۱.۲", parentId = "wh-1", type = "shelf")
    private val demoShelf = Shelf(code = "A-01", name = "قفسهٔ نمونه")  // شناسهٔ سرور ندارد
    private val shelves = listOf(warehouse, shelf11, shelf12)

    @Test
    fun resolveAcceptsServerShelfByCode() {
        assertEquals("loc-11", ShelfTargets.resolve(shelves, "1.1")?.id)
    }

    @Test
    fun resolveAcceptsPersianName() {
        assertEquals("loc-12", ShelfTargets.resolve(shelves, "۱.۲")?.id)
    }

    @Test
    fun resolveAcceptsId() {
        assertEquals("loc-12", ShelfTargets.resolve(shelves, "loc-12")?.id)
    }

    @Test
    fun warehouseIsNotATransferDestination() {
        assertNull(ShelfTargets.resolve(shelves, "MAIN"))
        assertNull(ShelfTargets.resolve(shelves, "wh-1"))
        assertFalse(ShelfTargets.isShelf(warehouse))
    }

    @Test
    fun demoOrBlankDestinationIsRejected() {
        assertNull(ShelfTargets.resolve(shelves, "A-01"))
        assertNull(ShelfTargets.resolve(shelves + demoShelf, "A-01"))
        assertNull(ShelfTargets.resolve(shelves, null))
        assertNull(ShelfTargets.resolve(shelves, "  "))
        assertNull(ShelfTargets.resolve(shelves, "20.7"))
    }

    @Test
    fun hasSelectableShelvesRequiresServerIdentity() {
        assertTrue(ShelfTargets.hasSelectableShelves(shelves))
        assertFalse(ShelfTargets.hasSelectableShelves(listOf(warehouse)))
        assertFalse(ShelfTargets.hasSelectableShelves(listOf(demoShelf)))
        assertFalse(ShelfTargets.hasSelectableShelves(emptyList()))
    }

    @Test
    fun matchesDetectsSameShelfByCodeNameOrId() {
        assertTrue(ShelfTargets.matches(shelf11, "1.1"))
        assertTrue(ShelfTargets.matches(shelf11, "۱.۱"))
        assertTrue(ShelfTargets.matches(shelf11, "loc-11"))
        assertFalse(ShelfTargets.matches(shelf11, "1.2"))
        assertFalse(ShelfTargets.matches(shelf11, null))
        assertFalse(ShelfTargets.matches(null, "1.1"))
    }

    @Test
    fun unknownTypeIsTreatedAsShelfForLegacyRows() {
        assertTrue(ShelfTargets.isShelf(Shelf(code = "B-2", id = "loc-legacy", name = "ب-۲")))
    }
}
