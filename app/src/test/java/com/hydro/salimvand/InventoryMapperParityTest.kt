package com.hydro.salimvand

import com.hydro.salimvand.data.local.ProductEntity
import com.hydro.salimvand.data.remote.EntityMapper
import com.hydro.salimvand.data.remote.InventoryItemMapper
import com.hydro.salimvand.data.remote.InventoryItemRow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Test

/** قفل parity دو mapper برای همان ردیف واقعی /inventory/items. */
class InventoryMapperParityTest {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        isLenient = true
    }
    private val now = 1_000_000L
    private val locationNames = mapOf(
        "shelf-1" to "قفسه ۱",
        "A-01" to "قفسه ۱",
        "basket-1" to "سبد ۲",
        "warehouse-1" to "انبار مرکزی"
    )

    private fun row(): JsonObject = buildJsonObject {
        put("id", "item-1")
        put("productId", "product-1")
        put("barcode", "6261234567890")
        put("quantity", 24)
        put("purchasePrice", "1850000")
        put("salePrice", "2450000")
        put("minStock", 3)
        put("isActive", true)
        put("brandId", "brand-1")
        put("brand", buildJsonObject {
            put("id", "brand-1")
            put("name", "الیگ")
        })
        put("location", buildJsonObject {
            put("id", "shelf-1")
            put("code", "A-01")
            put("name", "A-01")
            put("parentId", "warehouse-1")
            put("parent", buildJsonObject {
                put("id", "warehouse-1")
                put("name", "انبار مرکزی")
            })
        })
        put("basketId", "basket-1")
        put("basket", buildJsonObject {
            put("id", "basket-1")
            put("name", "سبد ۲")
        })
        put("supplierId", "supplier-1")
        put("supplier", buildJsonObject {
            put("id", "supplier-1")
            put("name", "تامین‌کننده")
        })
        put("product", buildJsonObject {
            put("id", "product-1")
            put("code", "SKU-1")
            put("name", "لنت ترمز")
            put("categoryId", "category-1")
            put("partNumber", "PN-1")
            put("description", "توضیح")
            put("status", "active")
            put("category", buildJsonObject {
                put("id", "category-1")
                put("name", "ترمز")
            })
            put("images", kotlinx.serialization.json.buildJsonArray {
                add(buildJsonObject { put("path", "/uploads/products/product-1/large.webp") })
            })
        })
    }

    private fun mapBoth(raw: JsonObject): Pair<ProductEntity, ProductEntity> {
        val typedRow = json.decodeFromString(InventoryItemRow.serializer(), raw.toString())
        val typed = InventoryItemMapper.product(
            typedRow,
            locationNames = locationNames,
            now = now
        )
        // parity این‌جا قبل از upsert است. mergeCacheState و preservation عمداً
        // تفاوت دارند: فیلد غایب/null سرور با کش محلی جابه‌جا نمی‌شود، صفرِ صریح
        // اعمال می‌شود و pending image/operation/draft فقط حالت محلی را حفظ می‌کنند.
        val legacy = EntityMapper.product(
            raw,
            stockByProduct = emptyMap(),
            itemByProduct = emptyMap(),
            locationNames = locationNames,
            now = now
        )
        return typed to legacy
    }

    private fun assertParity(expected: ProductEntity, actual: ProductEntity) {
        assertEquals("id", expected.id, actual.id)
        assertEquals("itemId", expected.itemId, actual.itemId)
        assertEquals("stock", expected.stock, actual.stock)
        assertEquals("buyPrice", expected.buyPrice, actual.buyPrice)
        assertEquals("sellPrice", expected.sellPrice, actual.sellPrice)
        assertEquals("minStock", expected.minStock, actual.minStock)
        assertEquals("barcode", expected.barcode, actual.barcode)
        assertEquals("brand", expected.brand, actual.brand)
        assertEquals("shelf", expected.shelf, actual.shelf)
        assertEquals("warehouse", expected.warehouse, actual.warehouse)
        assertEquals("basket", expected.basket, actual.basket)
        assertEquals("basketId", expected.basketId, actual.basketId)
        assertEquals("locationId", expected.locationId, actual.locationId)
        assertEquals("categoryId", expected.categoryId, actual.categoryId)
        assertEquals("imageUrl", expected.imageUrl, actual.imageUrl)
        assertEquals("thumbUrl", expected.thumbUrl, actual.thumbUrl)
        assertEquals("status", expected.status, actual.status)
        assertEquals("deletedAt", expected.deletedAt, actual.deletedAt)
        assertEquals("supplierId", expected.supplierId, actual.supplierId)
        assertEquals("supplierName", expected.supplierName, actual.supplierName)
    }

    @Test
    fun `typed و JsonElement mapper فیلدهای کلیدی یک ردیف واقعی را برابر می‌سازند`() {
        val (typed, legacy) = mapBoth(row())
        assertParity(typed, legacy)
    }

    @Test
    fun `deactivation و deletedAt در دو mapper یکسان تفسیر می‌شوند`() {
        val deactivated = JsonObject(row() + ("isActive" to JsonPrimitive(false)))
        val (typedInactive, legacyInactive) = mapBoth(deactivated)
        assertParity(typedInactive, legacyInactive)

        val deleted = JsonObject(row() + ("deletedAt" to JsonPrimitive("2026-12-01T00:00:00Z")))
        val (typedDeleted, legacyDeleted) = mapBoth(deleted)
        assertParity(typedDeleted, legacyDeleted)

        val nestedProduct = row()["product"] as JsonObject
        val nestedDeleted = JsonObject(
            row() + ("product" to JsonObject(nestedProduct + ("deletedAt" to JsonPrimitive("2026-12-01T00:00:00Z"))))
        )
        val (typedNested, legacyNested) = mapBoth(nestedDeleted)
        assertParity(typedNested, legacyNested)
    }

    @Test
    fun `supplier id-only، relation و null در دو مسیر برابر می‌مانند`() {
        val idOnly = JsonObject(row() - "supplier")
        val (typedIdOnly, legacyIdOnly) = mapBoth(idOnly)
        assertParity(typedIdOnly, legacyIdOnly)

        val withoutSupplier = JsonObject((row() - "supplier" - "supplierId") + ("supplier" to JsonNull))
        val (typedNull, legacyNull) = mapBoth(withoutSupplier)
        assertParity(typedNull, legacyNull)
    }

    @Test
    fun `شناسه محصول تودرتو بدون productId هم parity دارد`() {
        val nestedOnly = JsonObject(row() - "productId")
        val (typed, legacy) = mapBoth(nestedOnly)
        assertParity(typed, legacy)
        assertEquals("product-1", typed.id)
        assertEquals("item-1", typed.itemId)
    }

    @Test
    fun `mergeCacheState تفاوت حضور فیلد را عمدی حفظ می‌کند`() {
        val cached = ProductEntity(
            id = "product-1",
            stock = 7,
            buyPrice = 70L,
            sellPrice = 90L,
            minStock = 4
        )
        val partial = JsonObject(row() - "quantity" - "purchasePrice" - "salePrice" - "minStock")
        val raw = json.decodeFromString(InventoryItemRow.serializer(), partial.toString())
        val remote = InventoryItemMapper.product(raw, locationNames = locationNames, now = now)
        val merged = InventoryItemMapper.mergeCacheState(
            remote = remote,
            preservation = null,
            localState = null,
            supplier = remote.supplierId to remote.supplierName,
            cached = cached,
            raw = raw
        )

        // صفرِ پیش‌فرض mapper برای فیلد غایب authoritative نیست؛ cache حفظ می‌شود.
        assertEquals(7, merged.stock)
        assertEquals(70L, merged.buyPrice)
        assertEquals(90L, merged.sellPrice)
        assertEquals(4, merged.minStock)
    }
}
