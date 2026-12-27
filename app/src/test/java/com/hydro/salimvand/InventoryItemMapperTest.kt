package com.hydro.salimvand

import com.hydro.salimvand.data.local.InventorySupplierEntity
import com.hydro.salimvand.data.local.ProductCachePreservation
import com.hydro.salimvand.data.local.ProductEntity
import com.hydro.salimvand.data.local.ProductLocalState
import com.hydro.salimvand.data.remote.ApiEnvelope
import com.hydro.salimvand.data.remote.BootstrapData
import com.hydro.salimvand.data.remote.InventoryItemMapper
import com.hydro.salimvand.data.remote.InventoryItemRow
import com.hydro.salimvand.data.remote.PullData
import com.hydro.salimvand.data.remote.cacheItemId
import com.hydro.salimvand.data.remote.cacheProductId
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InventoryItemMapperTest {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        isLenient = true
    }

    @Test
    fun `inventory envelope و ردیف تودرتو مستقیم decode و map می‌شوند`() {
        val raw = """
            {
              "ok": true,
              "data": [{
                "id": "item-1",
                "productId": "product-1",
                "brandId": "brand-1",
                "barcode": "6261234567890",
                "quantity": 24,
                "purchasePrice": "1850000",
                "salePrice": "2450000",
                "minStock": 2,
                "isActive": true,
                "locationId": "shelf-1",
                "basketId": "basket-1",
                "priceUpdatedAt": "2026-09-20T08:30:00.000Z",
                "brand": {"id": "brand-1", "name": "الیگ"},
                "location": {
                  "id": "shelf-1", "code": "A-01", "name": "A-01", "parentId": "warehouse-1",
                  "parent": {"id": "warehouse-1", "name": "انبار مرکزی"}
                },
                "basket": {"id": "basket-1", "name": "سبد ۲"},
                "product": {
                  "id": "product-1", "code": "SKU-1", "name": "لنت ترمز",
                  "categoryId": "category-1", "partNumber": "PN-1", "description": "توضیح",
                  "status": "active", "category": {"id": "category-1", "name": "ترمز"},
                  "images": [{"path": "/uploads/products/product-1/large.webp"}]
                }
              }],
              "hasMore": true,
              "nextCursor": "item-1"
            }
        """.trimIndent()

        val envelope = json.decodeFromString<ApiEnvelope<List<InventoryItemRow>>>(raw)
        assertTrue(envelope.ok)
        assertTrue(envelope.hasMore)
        assertEquals("item-1", envelope.nextCursor)
        val row = envelope.data?.single() ?: error("missing inventory row")
        assertEquals("brand-1", row.brandId)
        val entity = InventoryItemMapper.product(
            row,
            locationNames = mapOf("shelf-1" to "قفسه ۱", "basket-1" to "سبد ۲"),
            now = 1_000L
        )

        assertEquals("product-1", entity.id)
        assertEquals("item-1", entity.itemId)
        assertEquals(24, entity.stock)
        assertEquals(1_850_000L, entity.buyPrice)
        assertEquals(2_450_000L, entity.sellPrice)
        assertEquals("الیگ", entity.brand)
        assertEquals("قفسه ۱", entity.shelf)
        assertEquals("انبار مرکزی", entity.warehouse)
        assertEquals("سبد ۲", entity.basket)
        assertEquals("category-1", entity.categoryId)
        assertTrue(entity.imageUrl.endsWith("/uploads/products/product-1/large.webp"))
        assertTrue(entity.thumbUrl.endsWith("/uploads/products/product-1/small.webp"))
        assertFalse(entity.priceUpdatedAtJalali.isBlank())
    }

    @Test
    fun `شناسه batch lookup از ردیف و product fallback می‌گیرد`() {
        val row = json.decodeFromString<InventoryItemRow>(
            """{"id":"item-1","product":{"id":"product-1"}}"""
        )
        assertEquals("product-1", row.cacheProductId())
        assertEquals("item-1", row.cacheItemId())

        val legacyProduct = json.decodeFromString<InventoryItemRow>(
            """{"id":"product-simple","name":"محصول ساده"}"""
        )
        assertEquals("product-simple", legacyProduct.cacheProductId())
        assertEquals(null, legacyProduct.cacheItemId())
    }

    @Test
    fun `bootstrap و pull envelope بدون درخت JSON میانی decode می‌شوند`() {
        val bootstrap = json.decodeFromString<ApiEnvelope<BootstrapData>>(
            """{"ok":true,"data":{"products":[],"inventory":[],"cursor":"7"}}"""
        )
        assertEquals("7", bootstrap.data?.cursor)

        val pull = json.decodeFromString<ApiEnvelope<PullData>>(
            """{"ok":true,"data":{"changes":[{"entityType":"inventory_item","entityId":"i1","payload":{"quantity":4}}],"cursor":"8","hasMore":false}}"""
        )
        assertEquals("8", pull.data?.cursor)
        assertEquals(1, pull.data?.changes?.size)
        assertEquals("inventory_item", pull.data?.changes?.single()?.entityType)
    }

    @Test
    fun `مبالغ ريال رشته‌ای بدون تبدیل float و null relationها امن می‌مانند`() {
        val row = json.decodeFromString<InventoryItemRow>(
            """{"id":"item-large","productId":"product-large","quantity":1,"purchasePrice":"9007199254740993","salePrice":"9007199254740995","minStock":null,"basketId":null,"product":{"id":"product-large","name":"کالای بزرگ"},"brand":null,"location":null,"basket":null}"""
        )
        val entity = InventoryItemMapper.product(row, now = 1_000L)

        assertEquals("9007199254740993", row.purchasePrice)
        assertEquals(9_007_199_254_740_993L, entity.buyPrice)
        assertEquals(9_007_199_254_740_995L, entity.sellPrice)
        assertEquals(0, entity.minStock)
        assertEquals("", entity.basketId)
        assertEquals("", entity.brand)
    }

    @Test
    fun `merge batch state operation تصویر و supplier fallback را حفظ می‌کند`() {
        val remote = ProductEntity(
            id = "product-1",
            name = "server name",
            unit = "",
            priceUpdatedAtJalali = ""
        )
        val preservation = ProductCachePreservation(
            id = "product-1",
            pendingImagePath = "/tmp/pending.webp",
            priceUpdatedAtJalali = "۱۴۰۵/۰۶/۲۹"
        )
        val local = ProductLocalState(
            id = "product-1",
            pendingOperationId = "operation-1",
            supplierId = "supplier-1",
            supplierName = "تأمین‌کنندهٔ قبلی",
            unit = "کیلو",
            isLocalDraft = true
        )

        val merged = InventoryItemMapper.mergeCacheState(
            remote = remote,
            preservation = preservation,
            localState = local,
            supplier = "supplier-1" to "تأمین‌کنندهٔ قبلی"
        )

        assertEquals("operation-1", merged.pendingOperationId)
        assertEquals("/tmp/pending.webp", merged.pendingImagePath)
        assertEquals("۱۴۰۵/۰۶/۲۹", merged.priceUpdatedAtJalali)
        assertEquals("کیلو", merged.unit)
        assertTrue(merged.isLocalDraft)
        assertEquals("supplier-1", merged.supplierId)
    }

    @Test
    fun `supplier از assignment دسته‌ای و نام catalog fallback می‌گیرد`() {
        val remote = ProductEntity(id = "product-1")
        val local = ProductLocalState(
            id = "product-1",
            supplierId = "legacy-supplier",
            supplierName = "نام قدیمی"
        )
        val assignments = listOf(
            InventorySupplierEntity(
                itemId = "item-1",
                productId = "product-1",
                supplierId = "supplier-2",
                supplierName = "نام assignment"
            )
        )

        val resolved = InventoryItemMapper.resolveSupplier(
            remote = remote,
            localState = local,
            assignments = assignments,
            supplierNames = mapOf("supplier-2" to "نام سرور")
        )

        assertEquals("supplier-2", resolved.first)
        assertEquals("نام assignment", resolved.second)
    }
}
