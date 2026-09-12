package com.hydro.salimvand.data.remote

import com.hydro.salimvand.data.local.CategoryEntity
import com.hydro.salimvand.data.local.CustomerEntity
import com.hydro.salimvand.data.local.ProductEntity
import com.hydro.salimvand.data.local.ShelfEntity
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlin.math.absoluteValue

/**
 * نگاشتِ پاسخ سرور به موجودیت‌های محلی.
 *
 * نکته: سرور منبع حقیقت است؛ اینجا فقط داده را به شکل قابل‌نمایش تبدیل می‌کنیم
 * و هیچ محاسبهٔ مالی یا موجودی‌ای انجام نمی‌دهیم (بخش ۲۳ نقشهٔ راه).
 */
object EntityMapper {

    // ---------- نام‌های محتمل برای هر فیلد ----------
    private val SELL_PRICE_KEYS = arrayOf(
        "sellPrice", "salePrice", "sellingPrice", "retailPrice",
        "unitPrice", "price", "consumerPrice", "finalPrice", "publicPrice"
    )
    private val BUY_PRICE_KEYS = arrayOf(
        "buyPrice", "purchasePrice", "costPrice", "cost",
        "wholesalePrice", "supplierPrice", "primeCost", "lastPurchasePrice"
    )
    private val STOCK_KEYS = arrayOf(
        "stock", "quantity", "qty", "onHand", "available",
        "availableQuantity", "balance", "count", "remaining"
    )
    private val MIN_STOCK_KEYS = arrayOf(
        "minStock", "minimumStock", "minQuantity", "reorderPoint",
        "lowStockThreshold", "alertQuantity", "minAmount"
    )
    private val SHELF_KEYS = arrayOf(
        "shelf", "shelfName", "shelfCode", "shelfTitle",
        "location", "locationName", "locationCode", "shelfId", "locationId", "warehouse"
    )

    fun product(
        raw: JsonElement,
        stockByProduct: Map<String, Int>,
        itemByProduct: Map<String, String>,
        locationNames: Map<String, String>,
        now: Long
    ): ProductEntity {
        val obj = raw as? JsonObject
        val id = JsonPick.text(raw, "id", "_id", "productId").orEmpty()

        // موجودی: اول از جدول موجودی سرور، بعد از شیء تو در تو، بعد از خود محصول
        val nested = if (obj != null) JsonPick.child(obj, "inventory", "stockInfo", "inventoryItem") else null
        val stockFromNested = when (nested) {
            is JsonArray -> nested.sumOf { JsonPick.count(it, *STOCK_KEYS) ?: 0 }
            else -> JsonPick.count(nested, *STOCK_KEYS)
        }
        val stock = stockByProduct[id]
            ?: stockFromNested
            ?: JsonPick.count(raw, *STOCK_KEYS)
            ?: 0

        val sellPrice = firstAmount(raw, *SELL_PRICE_KEYS)
        val buyPrice = firstAmount(raw, *BUY_PRICE_KEYS)
        val minStock = JsonPick.count(raw, *MIN_STOCK_KEYS) ?: 0

        val shelfRaw = JsonPick.text(raw, *SHELF_KEYS)
        val shelf = locationNames[shelfRaw] ?: shelfRaw.orEmpty()

        val itemId = itemByProduct[id]
            ?: JsonPick.text(nested, "id", "_id", "itemId")
            ?: JsonPick.text(raw, "itemId", "inventoryItemId", "inventoryId").orEmpty()

        val name = JsonPick.text(raw, "name", "title", "productName", "label").orEmpty()

        return ProductEntity(
            id = id,
            name = name,
            code = JsonPick.text(raw, "code", "sku", "productCode", "serial").orEmpty(),
            partNumber = JsonPick.text(raw, "partNumber", "part_number", "partNo", "oem", "code").orEmpty(),
            barcode = JsonPick.text(raw, "barcode", "barCode", "ean", "qrCode").orEmpty(),
            categoryId = JsonPick.text(raw, "categoryId", "category_id", "category").orEmpty(),
            brand = JsonPick.text(raw, "brand", "brandName", "brandTitle", "manufacturer", "make").orEmpty(),
            shelf = shelf,
            buyPrice = buyPrice,
            sellPrice = sellPrice,
            stock = stock,
            minStock = minStock,
            unit = JsonPick.text(raw, "unit", "unitName", "uom").orEmpty().ifBlank { "عدد" },
            status = JsonPick.text(raw, "status", "state") ?: "active",
            itemId = itemId,
            locationId = JsonPick.text(raw, "locationId", "location_id").orEmpty(),
            imageUrl = JsonPick.text(raw, "imageUrl", "image", "thumbnail", "photo", "picture").orEmpty(),
            updatedAt = now,
            deletedAt = deletedAt(raw, now),
            isLocalDraft = false
        )
    }

    /** نمایهٔ موجودی سرور: شناسهٔ محصول -> (مقدار موجودی، شناسهٔ آیتم موجودی) */
    fun inventoryIndex(inventory: List<JsonElement>): Pair<Map<String, Int>, Map<String, String>> {
        val stock = mutableMapOf<String, Int>()
        val items = mutableMapOf<String, String>()
        inventory.forEach { row ->
            val productId = JsonPick.text(row, "productId", "product_id", "product") ?: return@forEach
            val quantity = JsonPick.count(row, *STOCK_KEYS)
            val itemId = JsonPick.text(row, "id", "_id", "itemId", "inventoryItemId")
            if (quantity != null) stock[productId] = quantity
            if (!itemId.isNullOrBlank()) items[productId] = itemId
        }
        return stock to items
    }

    /** نمایهٔ مکان‌ها: شناسه یا کد -> نامِ خوانا */
    fun locationIndex(locations: List<JsonElement>): Map<String, String> {
        val map = mutableMapOf<String, String>()
        locations.forEach { row ->
            val id = JsonPick.text(row, "id", "_id")
            val name = JsonPick.text(row, "name", "title", "label")
                ?: JsonPick.text(row, "code")
            if (!id.isNullOrBlank() && !name.isNullOrBlank()) map[id] = name
            val code = JsonPick.text(row, "code")
            if (!code.isNullOrBlank() && !name.isNullOrBlank()) map[code] = name
        }
        return map
    }

    fun category(raw: JsonElement, now: Long): CategoryEntity = CategoryEntity(
        id = JsonPick.text(raw, "id", "_id").orEmpty(),
        name = JsonPick.text(raw, "name", "title", "label").orEmpty(),
        icon = JsonPick.text(raw, "icon", "code", "slug").orEmpty().ifBlank { "ALL" },
        updatedAt = now,
        deletedAt = deletedAt(raw, now)
    )

    fun shelf(raw: JsonElement, now: Long): ShelfEntity {
        val name = JsonPick.text(raw, "name", "title", "label")
            ?: JsonPick.text(raw, "code").orEmpty()
        return ShelfEntity(
            id = JsonPick.text(raw, "id", "_id").orEmpty(),
            name = name,
            code = JsonPick.text(raw, "code", "name", "title") ?: name,
            updatedAt = now,
            deletedAt = deletedAt(raw, now)
        )
    }

    fun customer(raw: JsonElement, now: Long): CustomerEntity = CustomerEntity(
        id = JsonPick.text(raw, "id", "_id").orEmpty(),
        name = JsonPick.text(raw, "name", "title", "fullName", "displayName", "label").orEmpty(),
        phone = JsonPick.text(raw, "phone", "mobile", "phoneNumber", "tel").orEmpty(),
        balance = JsonPick.number(raw, "balance", "credit", "accountBalance", "remaining") ?: 0L,
        updatedAt = now,
        deletedAt = deletedAt(raw, now)
    )

    /** آیا این رکورد در سرور حذف نرم شده است؟ */
    fun isDeleted(raw: JsonElement): Boolean {
        val flag = JsonPick.text(raw, "deletedAt", "deleted_at", "removedAt")
        if (!flag.isNullOrBlank()) return true
        return JsonPick.text(raw, "isDeleted", "deleted")?.toBooleanStrictOrNull() == true
    }

    private fun deletedAt(raw: JsonElement, now: Long): Long? = if (isDeleted(raw)) now else null

    /** اولین مقدار عددی معتبر از میان کلیدهای داده‌شده (با جستجوی هوشمندِ شبیه‌کلید) */
    private fun firstAmount(raw: JsonElement, vararg names: String): Long {
        names.forEach { name ->
            val value = JsonPick.number(raw, name)
            if (value != null) return value.absoluteValue
        }
        val obj = raw as? JsonObject ?: return 0L
        obj.keys.forEach { key ->
            val lower = key.lowercase()
            if (names.any { lower.contains(it.lowercase()) }) {
                val value = JsonPick.number(obj, key)
                if (value != null) return value.absoluteValue
            }
        }
        return 0L
    }
}
