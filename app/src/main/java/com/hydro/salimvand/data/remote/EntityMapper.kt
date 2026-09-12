package com.hydro.salimvand.data.remote

import com.hydro.salimvand.data.local.CategoryEntity
import com.hydro.salimvand.data.local.CustomerEntity
import com.hydro.salimvand.data.local.ProductEntity
import com.hydro.salimvand.data.local.ShelfEntity
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.abs

/**
 * نگاشتِ پاسخ سرور به موجودیت‌های محلی.
 *
 * بر اساس «کاتالوگ رسمی API»:
 *  - ردیف‌های موجودی از GET /inventory/items می‌آیند و شامل اطلاعات محصول،
 *    دسته، برند، بارکد، تعداد، قیمت خرید، قیمت فروش، مکان و قفسه هستند.
 *  - تمام مبالغ رشته‌ای و با واحد «ریال» هستند.
 *
 * سرور منبع حقیقت است؛ اینجا فقط داده به شکل قابل‌نمایش تبدیل می‌شود و هیچ
 * محاسبهٔ مالی یا موجودی‌ای انجام نمی‌گیرد (بخش ۲۳ نقشهٔ راه).
 */
object EntityMapper {

    /** واحدِ مبلغ در سمت سرور ریال است و برنامه با تومان کار می‌کند */
    private const val RIALS_PER_TOMAN = 10L

    // ---------- نام‌های محتمل برای هر فیلد ----------
    private val SELL_PRICE_KEYS = arrayOf(
        "salePrice", "sellPrice", "sellingPrice", "retailPrice", "unitPrice",
        "price", "consumerPrice", "finalPrice", "publicPrice", "sale_price"
    )
    private val BUY_PRICE_KEYS = arrayOf(
        "purchasePrice", "buyPrice", "costPrice", "cost", "wholesalePrice",
        "supplierPrice", "primeCost", "lastPurchasePrice", "purchase_price"
    )
    private val STOCK_KEYS = arrayOf(
        "quantity", "qty", "stock", "onHand", "available",
        "availableQuantity", "balance", "count", "remaining"
    )
    private val MIN_STOCK_KEYS = arrayOf(
        "minStock", "minimumStock", "minQuantity", "reorderPoint",
        "lowStockThreshold", "alertQuantity", "minAmount"
    )
    private val SHELF_KEYS = arrayOf(
        "shelf", "shelfName", "shelfCode", "shelfTitle",
        "location", "locationName", "locationCode", "rack", "warehouse",
        "shelfId", "locationId"
    )
    /** کلیدهایی که ممکن است اطلاعات محصول داخل آن‌ها تو در تو باشد */
    private val PRODUCT_OBJECT_KEYS = arrayOf(
        "product", "item", "inventoryItem", "productInfo", "productData"
    )

    fun product(
        raw: JsonElement,
        stockByProduct: Map<String, Int>,
        itemByProduct: Map<String, String>,
        locationNames: Map<String, String>,
        now: Long
    ): ProductEntity {
        val obj = raw as? JsonObject
        val scopes = scopes(raw)

        // شناسهٔ محصول (ردیف موجودی: productId؛ محصول ساده: id)
        val id = pickText(scopes, "productId", "product_id")
            ?: JsonPick.text(raw, "id", "_id").orEmpty()

        // در ردیف موجودی، شناسهٔ خودِ ردیف همان itemId است (برای inventory.* لازم است)
        val isInventoryRow = JsonPick.text(raw, "productId", "product_id") != null ||
            JsonPick.count(raw, *STOCK_KEYS) != null
        val itemId = itemByProduct[id]
            ?: JsonPick.text(raw, "itemId", "inventoryItemId", "inventory_item_id").orEmpty()
                .ifBlank { if (isInventoryRow) JsonPick.text(raw, "id", "_id").orEmpty() else "" }

        // موجودی
        val nestedInventory = obj?.let { JsonPick.child(it, "inventory", "inventoryItems", "stockInfo") }
        val stockFromArray = if (nestedInventory is JsonArray) {
            nestedInventory.sumOf { JsonPick.count(it, *STOCK_KEYS) ?: 0 }
        } else {
            null
        }
        val stock = stockByProduct[id]
            ?: JsonPick.count(raw, *STOCK_KEYS)
            ?: stockFromArray
            ?: pickCount(scopes, *STOCK_KEYS)
            ?: 0

        // قیمت‌ها: رشته‌ای و به ریال
        val sellPrice = rialToToman(pickAmount(scopes, *SELL_PRICE_KEYS))
        val buyPrice = rialToToman(pickAmount(scopes, *BUY_PRICE_KEYS))
        val minStock = pickCount(scopes, *MIN_STOCK_KEYS) ?: 0

        // قفسه: یا نام/کد مستقیم، یا شناسه‌ای که به نام ترجمه می‌شود
        val shelfValue = pickText(scopes, *SHELF_KEYS)
        val shelf = locationNames[shelfValue] ?: shelfValue.orEmpty()

        val categoryNode = pickChild(scopes, "category", "categoryInfo")
        val locationNode = pickChild(scopes, "location", "shelf", "locationInfo")

        return ProductEntity(
            id = id,
            name = pickText(scopes, "name", "title", "productName", "label").orEmpty(),
            code = pickText(scopes, "code", "sku", "productCode", "serial").orEmpty(),
            partNumber = pickText(scopes, "partNumber", "part_number", "partNo", "oem").orEmpty(),
            barcode = pickText(scopes, "barcode", "barCode", "ean", "qrCode").orEmpty(),
            categoryId = JsonPick.text(raw, "categoryId", "category_id").orEmpty()
                .ifBlank { idOf(categoryNode) },
            brand = pickText(scopes, "brand", "brandName", "brandTitle", "manufacturer", "make").orEmpty(),
            shelf = shelf,
            buyPrice = buyPrice,
            sellPrice = sellPrice,
            stock = stock,
            minStock = minStock,
            unit = pickText(scopes, "unit", "unitName", "uom").orEmpty().ifBlank { "عدد" },
            status = pickText(scopes, "status", "state") ?: "active",
            itemId = itemId,
            locationId = JsonPick.text(raw, "locationId", "location_id").orEmpty()
                .ifBlank { idOf(locationNode) },
            imageUrl = pickText(scopes, "imageUrl", "image", "thumbnail", "photo", "picture").orEmpty(),
            updatedAt = now,
            deletedAt = deletedAt(raw, now),
            isLocalDraft = false
        )
    }

    // ------------------------------------------------------------------ دسته و مکان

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
        balance = rialToToman(JsonPick.number(raw, "balance", "credit", "accountBalance", "remaining")),
        updatedAt = now,
        deletedAt = deletedAt(raw, now)
    )

    /** آیا این رکورد در سرور حذف نرم شده است؟ */
    fun isDeleted(raw: JsonElement): Boolean {
        val flag = JsonPick.text(raw, "deletedAt", "deleted_at", "removedAt")
        if (!flag.isNullOrBlank()) return true
        return JsonPick.text(raw, "isDeleted", "deleted")?.toBooleanStrictOrNull() == true
    }

    // ------------------------------------------------------------------ ابزارها

    /** تبدیل ریال به تومان (مبالغ سرور به ریال هستند) */
    fun rialToToman(rials: Long?): Long = (rials ?: 0L) / RIALS_PER_TOMAN

    /** تبدیل تومان به ریال برای ارسال به سرور */
    fun tomanToRial(tomans: Long): Long = tomans * RIALS_PER_TOMAN

    /** ردیف + اشیاء تو در توی محصول */
    private fun scopes(raw: JsonElement): List<JsonElement> {
        val obj = raw as? JsonObject ?: return listOf(raw)
        val result = mutableListOf<JsonElement>(raw)
        PRODUCT_OBJECT_KEYS.forEach { key ->
            val nested = JsonPick.child(obj, key)
            if (nested is JsonObject) result.add(nested)
        }
        return result
    }

    private fun pickText(scopes: List<JsonElement>, vararg names: String): String? =
        scopes.firstNotNullOfOrNull { JsonPick.text(it, *names) }

    private fun pickCount(scopes: List<JsonElement>, vararg names: String): Int? =
        scopes.firstNotNullOfOrNull { JsonPick.count(it, *names) }

    private fun pickChild(scopes: List<JsonElement>, vararg names: String): JsonElement? =
        scopes.firstNotNullOfOrNull { (it as? JsonObject)?.let { obj -> JsonPick.child(obj, *names) } }

    /** اولین مقدار عددی معتبر از میان کلیدها (با جستجوی هوشمندِ شبیه‌کلید) */
    private fun pickAmount(scopes: List<JsonElement>, vararg names: String): Long? {
        scopes.forEach { scope ->
            names.forEach { name ->
                val value = JsonPick.number(scope, name)
                if (value != null) return abs(value)
            }
        }
        scopes.forEach { scope ->
            val obj = scope as? JsonObject ?: return@forEach
            obj.keys.forEach { key ->
                val lower = key.lowercase()
                if (names.any { lower.contains(it.lowercase()) }) {
                    val value = JsonPick.number(obj, key)
                    if (value != null) return abs(value)
                }
            }
        }
        return null
    }

    private fun idOf(node: JsonElement?): String = when (node) {
        is JsonObject -> JsonPick.text(node, "id", "_id").orEmpty()
        is JsonPrimitive -> node.content
        else -> ""
    }

    private fun deletedAt(raw: JsonElement, now: Long): Long? = if (isDeleted(raw)) now else null
}
