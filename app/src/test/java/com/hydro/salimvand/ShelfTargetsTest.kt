package com.hydro.salimvand

import com.hydro.salimvand.data.Shelf
import com.hydro.salimvand.data.ShelfSyncReport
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
    fun nonShelfLocationTypesAreTransferTargets() {
        // سرور پنج نوع مکان می‌پذیرد: warehouse | aisle | shelf | level | box
        assertTrue(ShelfTargets.isShelf(Shelf(code = "R-1", id = "a-1", name = "راهرو ۱", type = "aisle")))
        assertTrue(ShelfTargets.isShelf(Shelf(code = "B-1", id = "b-1", name = "جعبه ۱", type = "box")))
        assertTrue(ShelfTargets.isShelf(Shelf(code = "L-3", id = "l-3", name = "طبقه ۳", type = "level")))
        assertEquals("b-1", ShelfTargets.resolve(listOf(Shelf(code = "B-1", id = "b-1", type = "box")), "B-1")?.id)
        assertFalse(ShelfTargets.isShelf(Shelf(code = "W", id = "w-1", name = "انبار", type = "warehouse")))
    }

    @Test
    fun locationWithoutCodeIsSelectableByItsName() {
        val noCode = Shelf(code = "", id = "loc-x", name = "۵.۶", type = "shelf")
        assertEquals("۵.۶", noCode.key)
        assertEquals("loc-x", ShelfTargets.resolve(listOf(noCode), "۵.۶")?.id)
    }

    @Test
    fun locationWithoutCodeAndNameIsSelectableById() {
        // ردیف بی‌برچسب از فهرست حذف نمی‌شود؛ با شناسه انتخاب/ارسال می‌شود
        val blank = Shelf(code = "", id = "loc-blank", name = "", type = "shelf")
        assertTrue(ShelfTargets.isShelf(blank))
        assertEquals("loc-blank", ShelfTargets.resolve(listOf(blank), "loc-blank")?.id)
    }

    @Test
    fun labelsCoverNamedCodedAndUntitledRows() {
        assertEquals("۱.۱ (1.1)", ShelfTargets.label(Shelf(code = "1.1", name = "۱.۱", type = "shelf")))
        assertEquals("قفسهٔ الف", ShelfTargets.label(Shelf(code = "", name = "قفسهٔ الف", type = "shelf")))
        assertEquals("B-2", ShelfTargets.label(Shelf(code = "B-2", name = "", type = "box")))
        // ردیف بدون کد و نام نباید خالی/نامفهوم بماند
        val untitled = Shelf(code = "", name = "", id = "loc-9f3a", type = "box")
        val label = ShelfTargets.label(untitled)
        assertTrue(label.contains("جعبه"))
        assertTrue(label.contains("9f3a"))
        assertTrue(ShelfTargets.shortLabel(untitled).contains("9f3a"))
    }

    @Test
    fun reportSummaryExplainsTheGap() {
        val report = ShelfSyncReport(
            total = 238,
            deleted = 86,
            blankText = 12,
            byType = mapOf("shelf" to 140, "box" to 10, "warehouse" to 1)
        )
        assertEquals(152, report.active)
        assertTrue(report.summary.contains("۲۳۸"))
        assertTrue(report.summary.contains("۸۶"))
        assertTrue(report.summary.contains("قفسه ۱۴۰"))
        assertFalse(report.summary.contains("انبار ۱"))
    }

    @Test
    fun unknownTypeIsTreatedAsShelfForLegacyRows() {
        assertTrue(ShelfTargets.isShelf(Shelf(code = "B-2", id = "loc-legacy", name = "ب-۲")))
    }
}
