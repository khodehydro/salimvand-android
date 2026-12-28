package com.hydro.salimvand

import com.hydro.salimvand.data.ProductStatus
import com.hydro.salimvand.data.local.ProductEntity
import com.hydro.salimvand.data.remote.EntityMapper
import com.hydro.salimvand.data.remote.MobileBrandRef
import com.hydro.salimvand.data.remote.MobileCategoryRef
import com.hydro.salimvand.data.remote.MobileInventoryItem
import com.hydro.salimvand.data.remote.MobileLocationRef
import com.hydro.salimvand.data.remote.MobileProduct
import com.hydro.salimvand.data.remote.MobileProductImage
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * تست نگاشت ردیف جست‌وجوی موبایل (GET /mobile/products/search و بارکد) به کش
 * محلی و مدل رابط کاربری — مبالغ رشتهٔ عددی ریال، تصویر اصلی، thumb مشتق‌شده
 * و نگاشت وضعیت.
 */
class MobileSearchMapperTest {

    private fun product(
        items: List<MobileInventoryItem> = listOf(
            MobileInventoryItem(
                id = "item-1",
                barcode = "6260000000042",
                quantity = 3,
                minStock = 1,
                salePrice = "1500000",
                purchasePrice = "1200000",
                brand = MobileBrandRef(id = "b1", name = "ایساکو")
            )
        ),
        images: List<MobileProductImage> = listOf(
            MobileProductImage(
                id = "img-2",
                path = "/uploads/2/large.webp",
                isPrimary = false,
                imageUrl = "https://salimvand.ir/uploads/2/large.webp",
                thumbUrl = "https://salimvand.ir/uploads/2/small.webp"
            ),
            MobileProductImage(
                id = "img-1",
                path = "/uploads/1/large.webp",
                isPrimary = true,
                imageUrl = "https://salimvand.ir/uploads/1/large.webp",
                thumbUrl = "https://salimvand.ir/uploads/1/small.webp"
            )
        ),
        status: String = "active"
    ) = MobileProduct(
        id = "p-1",
        code = "SAM-0042",
        slug = "dastgire-samand-rast",
        name = "دستگیره سقف سمند راست بژ روشن",
        partNumber = "98012345",
        status = status,
        category = MobileCategoryRef(id = "c-1", name = "داخلی", slug = "dakheli"),
        brands = listOf(MobileBrandRef(id = "b1", name = "ایساکو")),
        totalQuantity = 3,
        availability = "in_stock",
        price = "1500000",
        wholesalePrice = "900000",
        priceUpdatedAt = "2025-01-15T00:00:00.000Z",
        items = items,
        images = images,
        updatedAt = "2025-02-02T00:00:00.000Z",
        score = 512
    )

    @Test
    fun `mobile product maps to entity with item data`() {
        val entity = EntityMapper.mobileProduct(product(), now = 1000L)
        assertEquals("p-1", entity.id)
        assertEquals("دستگیره سقف سمند راست بژ روشن", entity.name)
        assertEquals("SAM-0042", entity.code)
        assertEquals("98012345", entity.partNumber)
        assertEquals("c-1", entity.categoryId)
        assertEquals("ایساکو", entity.brand)
        // بارکد و itemId از قلم انبار می‌آیند تا عملیات موجودی و سبد کار کنند
        assertEquals("6260000000042", entity.barcode)
        assertEquals("item-1", entity.itemId)
        assertEquals(3, entity.stock)
        assertEquals(1, entity.minStock)
        // مبالغ: رشتهٔ عددی ریال → Long
        assertEquals(1500000L, entity.sellPrice)
        assertEquals(1200000L, entity.buyPrice)
        // جست‌وجوی موبایل مکان/تأمین‌کننده ندارد
        assertEquals("", entity.shelf)
        assertEquals("", entity.warehouse)
        assertEquals("", entity.basket)
        assertEquals("", entity.supplierName)
    }

    @Test
    fun `primary image is preferred`() {
        val entity = EntityMapper.mobileProduct(product(), now = 1000L)
        assertEquals("https://salimvand.ir/uploads/1/large.webp", entity.imageUrl)
        assertEquals("https://salimvand.ir/uploads/1/small.webp", entity.thumbUrl)
    }

    @Test
    fun `thumb is derived from imageUrl when missing`() {
        val noThumb = listOf(
            MobileProductImage(
                id = "img-1",
                path = "/uploads/1/large.webp",
                isPrimary = true,
                imageUrl = "https://salimvand.ir/uploads/1/large.webp",
                thumbUrl = ""
            )
        )
        val entity = EntityMapper.mobileProduct(product(images = noThumb), now = 1000L)
        assertEquals("https://salimvand.ir/uploads/1/small.webp", entity.thumbUrl)
    }

    @Test
    fun `relative image path becomes absolute url`() {
        val relative = listOf(
            MobileProductImage(
                id = "img-1",
                path = "/uploads/1/large.webp",
                isPrimary = true,
                imageUrl = "",
                thumbUrl = ""
            )
        )
        val entity = EntityMapper.mobileProduct(product(images = relative), now = 1000L)
        assertEquals("https://salimvand.ir/uploads/1/large.webp", entity.imageUrl)
    }

    @Test
    fun `price falls back to product price without items`() {
        val entity = EntityMapper.mobileProduct(product(items = emptyList()), now = 1000L)
        assertEquals(1500000L, entity.sellPrice)
        assertEquals(0L, entity.buyPrice)
        assertEquals("", entity.barcode)
        assertEquals("", entity.itemId)
        assertEquals(3, entity.stock)
        // برند بدون قلم از brands محصول می‌آید
        assertEquals("ایساکو", entity.brand)
    }

    @Test
    fun `hidden status and unknown status map correctly to view`() {
        val active = EntityMapper.productView(EntityMapper.mobileProduct(product(), now = 1000L))
        assertEquals(ProductStatus.ACTIVE, active.status)
        val hidden = EntityMapper.productView(
            EntityMapper.mobileProduct(product(status = "hidden"), now = 1000L)
        )
        assertEquals(ProductStatus.HIDDEN, hidden.status)
        // view فیلدهای نمایشی را کامل حمل می‌کند
        assertEquals("دستگیره سقف سمند راست بژ روشن", hidden.name)
        assertEquals("6260000000042", hidden.barcode)
        assertEquals(1500000L, hidden.sellPrice)
        assertEquals("item-1", hidden.itemId)
    }

    @Test
    fun `sale price falls back to product price when item price is blank`() {
        val blankPrice = listOf(
            MobileInventoryItem(id = "item-1", barcode = "6260000000042", quantity = 3, salePrice = "")
        )
        val entity = EntityMapper.mobileProduct(product(items = blankPrice), now = 1000L)
        assertEquals(1500000L, entity.sellPrice)
        assertTrue(entity.itemId == "item-1")
        assertFalse(entity.imageUrl.isBlank())
    }

    @Test
    fun `blank identifier is preserved for caller filtering`() {
        // قرارداد مخزن: ردیف بدون id یا name به کش insert نمی‌شود؛ اینجا فقط
        // مطمئن می‌شویم نگاشت id خالی را حفظ می‌کند تا فیلترِ فراخواننده کار کند.
        val blank = EntityMapper.mobileProduct(product().copy(id = ""), now = 1000L)
        assertTrue(blank.id.isBlank())
        val named = EntityMapper.mobileProduct(product(), now = 1000L)
        assertTrue(named.id.isNotBlank() && named.name.isNotBlank())
        assertEquals("", blank.shelf)
    }

    @Test
    fun `matched item supplies placement while product price stays authoritative`() {
        val allItemsItem = MobileInventoryItem(
            id = "item-all",
            barcode = "000",
            salePrice = "1000000",
            brand = MobileBrandRef(id = "b1", name = "برند اول")
        )
        val matched = MobileInventoryItem(
            id = "item-matched",
            barcode = "626000000000042",
            salePrice = "9000000",
            purchasePrice = "8000000",
            brand = MobileBrandRef(id = "b2", name = "برند دوم"),
            locationId = "location-2",
            basketId = "basket-2",
            location = MobileLocationRef(
                id = "location-2", code = "A2", name = "قفسهٔ دوم", type = "shelf"
            ),
            basket = MobileLocationRef(id = "basket-2", code = "B2", name = "سبد دوم")
        )
        val raw = product(items = listOf(allItemsItem)).copy(
            price = "1500000",
            matchedItems = listOf(matched)
        )

        val entity = EntityMapper.mobileProduct(raw, now = 1000L)
        val view = EntityMapper.productView(entity)

        assertEquals("item-matched", entity.itemId)
        assertEquals("برند دوم", entity.brand)
        assertEquals("قفسهٔ دوم", entity.shelf)
        assertEquals("سبد دوم", entity.basket)
        assertEquals("location-2", entity.locationId)
        assertEquals("basket-2", entity.basketId)
        assertEquals("location-2", view.locationId)
        // matchedItems نمایش قلم مرتبط است، نه جایگزین price محصول.
        assertEquals(1500000L, entity.sellPrice)
        assertEquals(8000000L, entity.buyPrice)
    }

    @Test
    fun `additive placement fields decode and unknown fields are ignored`() {
        val decoded = Json { ignoreUnknownKeys = true }.decodeFromString(
            MobileProduct.serializer(),
            """
                {
                  "id": "p-1",
                  "name": "کالا",
                  "items": [],
                  "matchedItems": [{
                    "id": "item-1",
                    "locationId": "location-1",
                    "location": {"id": "location-1", "name": "قفسه", "type": "shelf"}
                  }],
                  "futureServerField": true
                }
            """.trimIndent()
        )

        assertEquals(1, decoded.matchedItems.size)
        assertEquals("location-1", decoded.matchedItems.first().locationId)
        assertEquals("قفسه", decoded.matchedItems.first().location?.name)
    }
}
