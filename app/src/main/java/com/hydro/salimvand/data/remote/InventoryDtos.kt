package com.hydro.salimvand.data.remote

import kotlinx.serialization.Serializable

/**
 * ردیف واقعی GET /inventory/items. مبالغ BigInt سرور با JSON replacer به
 * رشتهٔ دقیق ریال تبدیل می‌شوند؛ بنابراین String? از گرد شدن float جلوگیری می‌کند.
 */
@Serializable
data class InventoryItemRow(
    val id: String = "",
    val _id: String? = null,
    val productId: String? = null,
    val product_id: String? = null,
    val brandId: String? = null,
    val brand_id: String? = null,
    val itemId: String? = null,
    val inventoryItemId: String? = null,
    val inventory_item_id: String? = null,
    val barcode: String? = null,
    val barCode: String? = null,
    val quantity: Int? = null,
    val qty: Int? = null,
    val stock: Int? = null,
    val purchasePrice: String? = null,
    val buyPrice: String? = null,
    val salePrice: String? = null,
    val sellPrice: String? = null,
    val price: String? = null,
    val minStock: Int? = null,
    val minimumStock: Int? = null,
    val locationId: String? = null,
    val location_id: String? = null,
    val shelfId: String? = null,
    val basketId: String? = null,
    val basket_id: String? = null,
    val priceUpdatedAt: String? = null,
    val price_updated_at: String? = null,
    val priceUpdatedAtJalali: String? = null,
    val salePriceUpdatedAtJalali: String? = null,
    val notes: String? = null,
    val isActive: Boolean? = null,
    // Deletion aliases accepted by the legacy JsonElement mapper as well.
    val deletedAt: String? = null,
    val deleted_at: String? = null,
    val removedAt: String? = null,
    val isDeleted: Boolean? = null,
    val deleted: Boolean? = null,
    val product: InventoryProductRow? = null,
    val brand: InventoryBrandRow? = null,
    val location: InventoryLocationRow? = null,
    val basket: InventoryLocationRow? = null,
    val supplierId: String? = null,
    val supplier_id: String? = null,
    val supplier: InventorySupplierRow? = null,
    // Aliasهای پاسخ‌های قدیمی که mapper منعطف فعلی هم می‌پذیرفت.
    val name: String? = null,
    val title: String? = null,
    val productName: String? = null,
    val code: String? = null,
    val sku: String? = null,
    val partNumber: String? = null,
    val categoryId: String? = null,
    val category_id: String? = null,
    val imageUrl: String? = null,
    val image: String? = null,
    val thumbUrl: String? = null,
    val thumb_url: String? = null,
    val status: String? = null,
    val state: String? = null,
    val unit: String? = null,
    val description: String? = null,
    val warehouse: String? = null,
    val shelf: String? = null
)

/** شناسهٔ محصول برای batch lookup قبل از mapping؛ fallbackهای پاسخ قدیمی هم پوشش داده می‌شوند. */
fun InventoryItemRow.cacheProductId(): String? =
    listOf(productId, product_id, product?.id, product?._id, id, _id)
        .firstOrNull { !it.isNullOrBlank() }
        ?.trim()

fun InventoryItemRow.cacheItemId(): String? {
    val explicit = listOf(itemId, inventoryItemId, inventory_item_id)
        .firstOrNull { !it.isNullOrBlank() }
        ?.trim()
    if (explicit != null) return explicit
    // در ردیف سادهٔ محصول legacy، id خود product است نه itemId؛ فقط وقتی
    // شکل ردیف موجودی داریم id را به‌عنوان itemId fallback می‌گیریم.
    val inventoryShape = productId != null || product_id != null || product != null ||
        quantity != null || qty != null || stock != null
    return if (inventoryShape) listOf(id, _id).firstOrNull { !it.isNullOrBlank() }?.trim() else null
}

@Serializable
data class InventoryProductRow(
    val id: String = "",
    val _id: String? = null,
    val code: String? = null,
    val sku: String? = null,
    val name: String? = null,
    val title: String? = null,
    val categoryId: String? = null,
    val category_id: String? = null,
    val partNumber: String? = null,
    val description: String? = null,
    val status: String? = null,
    val imageUrl: String? = null,
    val image: String? = null,
    val thumbUrl: String? = null,
    val thumb_url: String? = null,
    val unit: String? = null,
    val deletedAt: String? = null,
    val removedAt: String? = null,
    val isDeleted: Boolean? = null,
    val deleted: Boolean? = null,
    val barcode: String? = null,
    val barCode: String? = null,
    val state: String? = null,
    val category: InventoryCategoryRow? = null,
    val images: List<InventoryImageRow> = emptyList()
)

@Serializable
data class InventoryCategoryRow(
    val id: String = "",
    val _id: String? = null,
    val name: String? = null,
    val title: String? = null,
    val label: String? = null,
    val code: String? = null
)

@Serializable
data class InventoryBrandRow(
    val id: String = "",
    val _id: String? = null,
    val name: String? = null,
    val title: String? = null,
    val label: String? = null
)

@Serializable
data class InventorySupplierRow(
    val id: String = "",
    val _id: String? = null,
    val name: String? = null,
    val title: String? = null,
    val label: String? = null
)

@Serializable
data class InventoryLocationRow(
    val id: String = "",
    val _id: String? = null,
    val parentId: String? = null,
    val parent_id: String? = null,
    val type: String? = null,
    val code: String? = null,
    val name: String? = null,
    val title: String? = null,
    val label: String? = null,
    val parent: InventoryLocationRow? = null
)

@Serializable
data class InventoryImageRow(
    val id: String = "",
    val path: String? = null,
    val url: String? = null,
    val src: String? = null,
    val image: String? = null,
    val thumbnail: String? = null
)
