package com.hydro.salimvand.data.local

/** Compact display cache for a product whose inventory rows may have different suppliers. */
data class InventorySupplierSummary(
    /** Only populated when every non-empty assignment points to the same supplier. */
    val supplierId: String,
    /** Distinct supplier names in stable order, suitable for the product list/detail UI. */
    val supplierName: String
)

fun summarizeInventorySuppliers(items: List<InventorySupplierEntity>): InventorySupplierSummary {
    val supplierIds = items.map { it.supplierId.trim() }.filter { it.isNotBlank() }.distinct().sorted()
    val supplierNames = items.map { it.supplierName.trim() }.filter { it.isNotBlank() }.distinct().sorted()
    return InventorySupplierSummary(
        supplierId = supplierIds.singleOrNull().orEmpty(),
        supplierName = supplierNames.joinToString(" · ")
    )
}
