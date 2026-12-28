package com.hydro.salimvand

import com.hydro.salimvand.data.local.InventorySupplierEntity
import com.hydro.salimvand.data.local.summarizeInventorySuppliers
import org.junit.Assert.assertEquals
import org.junit.Test

class InventorySupplierSummaryTest {

    @Test
    fun combinesDistinctSuppliersWithoutPretendingThereIsOneDefault() {
        val summary = summarizeInventorySuppliers(
            listOf(
                InventorySupplierEntity("item-1", "product", "supplier-b", "B"),
                InventorySupplierEntity("item-2", "product", "supplier-a", "A"),
                InventorySupplierEntity("item-3", "product", "supplier-a", "A")
            )
        )

        assertEquals("", summary.supplierId)
        assertEquals("A · B", summary.supplierName)
    }

    @Test
    fun emptyAssignmentsClearTheCachedSummary() {
        val summary = summarizeInventorySuppliers(emptyList())

        assertEquals("", summary.supplierId)
        assertEquals("", summary.supplierName)
    }

    @Test
    fun preservesSingleSupplierAcrossMultipleInventoryRows() {
        val summary = summarizeInventorySuppliers(
            listOf(
                InventorySupplierEntity("item-1", "product", "supplier-a", "A"),
                InventorySupplierEntity("item-2", "product", "supplier-a", "A")
            )
        )

        assertEquals("supplier-a", summary.supplierId)
        assertEquals("A", summary.supplierName)
    }
}
