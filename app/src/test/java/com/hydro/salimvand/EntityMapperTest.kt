package com.hydro.salimvand

import com.hydro.salimvand.data.local.ProductEntity
import com.hydro.salimvand.data.remote.EntityMapper
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * تست نگاشت پاسخ سرور به موجودیت‌های محلی.
 * قرارداد بک‌اند 5d71ef4: مبالغ در دامین «ریال» دقیق می‌مانند و فقط در UI به تومان می‌روند.
 */
class EntityMapperTest {

    @Test
    fun `ردیف options به قلم قابل فروش فاکتور نگاشت می‌شود`() {
        val row = buildJsonObject {
            put("id", "item-1")
            put("barcode", "6261234567890")
            put("quantity", 12)
            put("salePrice", "2450000")
            put("product", buildJsonObject {
                put("name", "لنت ترمز پژو 206")
                put("code", "PRODUCT-000123")
            })
            put("brand", buildJsonObject { put("name", "برند نمونه") })
            put("location", buildJsonObject {
                put("code", "SHELF-01")
                put("name", "قفسه ۱")
            })
        }
        val product = EntityMapper.invoiceSaleItem(row)
        assertEquals("item-1", product.itemId)
        assertEquals("لنت ترمز پژو 206", product.name)
        assertEquals("PRODUCT-000123", product.code)
        assertEquals(2_450_000L, product.sellPrice)
        assertEquals(12, product.stock)
        assertEquals("برند نمونه", product.brand)
        assertEquals("قفسه ۱", product.shelf)
    }

    @Test
    fun `تبدیل ریال به تومان و برعکس`() {
        assertEquals(250_000L, EntityMapper.rialToToman(2_500_000L))
        assertEquals(0L, EntityMapper.rialToToman(null))
        assertEquals(2_500_000L, EntityMapper.tomanToRial(250_000L))
    }

    @Test
    fun `ردیف موجودی به محصول نگاشت می‌شود و قیمت ریال دقیق می‌ماند`() {
        val row = buildJsonObject {
            put("id", "row-1")
            put("productId", "p-1")
            put("name", "لنت ترمز جلو پژو ۲۰۶")
            put("quantity", 24)
            put("salePrice", "2450000")
            put("purchasePrice", "1850000")
            put("shelf", "A-01")
            put("brand", "الیگ")
            put("warehouse", "انبار مرکزی")
        }
        val entity = EntityMapper.product(row, emptyMap(), emptyMap(), emptyMap(), 1000L)
        assertEquals("p-1", entity.id)
        assertEquals("row-1", entity.itemId)
        assertEquals(24, entity.stock)
        assertEquals(2_450_000L, entity.sellPrice)
        assertEquals(1_850_000L, entity.buyPrice)
        assertEquals("A-01", entity.shelf)
        assertEquals("انبار مرکزی", entity.warehouse)
        assertEquals("الیگ", entity.brand)
    }

    @Test
    fun `رویداد کاتالوگ تصویر جدید را می‌گیرد اما موجودی کش‌شده را پاک نمی‌کند`() {
        val cached = ProductEntity(
            id = "product-timing-samand",
            name = "تسمه تایم سمند",
            barcode = "6260000000123",
            brand = "ایساکو",
            shelf = "A-01",
            warehouse = "انبار مرکزی",
            buyPrice = 1_850_000L,
            sellPrice = 2_450_000L,
            stock = 9,
            minStock = 2,
            unit = "عدد",
            itemId = "item-timing-samand",
            locationId = "shelf-a1",
            pendingImagePath = "/data/user/0/app/cache/waiting.webp",
            pendingOperationId = "operation-local",
            isLocalDraft = true
        )
        val productChange = buildJsonObject {
            put("id", "product-timing-samand")
            put("name", "تسمه تایم سمند — به‌روزرسانی‌شده")
            put("code", "TIM-100")
            put("categoryId", "belts")
            put("status", "active")
            put("imageUrl", "https://salimvand.ir/uploads/products/timing/large.webp")
        }
        val remote = EntityMapper.product(productChange, emptyMap(), emptyMap(), emptyMap(), 1_000L)

        val merged = EntityMapper.mergeCatalogSnapshot(remote, cached)

        assertEquals("تسمه تایم سمند — به‌روزرسانی‌شده", merged.name)
        assertEquals("https://salimvand.ir/uploads/products/timing/large.webp", merged.imageUrl)
        assertEquals(9, merged.stock)
        assertEquals("item-timing-samand", merged.itemId)
        assertEquals(2_450_000L, merged.sellPrice)
        assertEquals("6260000000123", merged.barcode)
        assertEquals("/data/user/0/app/cache/waiting.webp", merged.pendingImagePath)
        assertEquals("operation-local", merged.pendingOperationId)
        assertTrue(merged.isLocalDraft)
    }

    @Test
    fun `payload قلم موجودی Sync Pull شناسه و تعداد محصول را نگاشت می‌کند`() {
        // شکل دقیق buildInventoryItemSyncPayload در Backend. SyncRepository این payload
        // را برای entityType=inventory_item به applyInventory می‌فرستد.
        val payload = buildJsonObject {
            put("id", "item-timing-samand")
            put("productId", "product-timing-samand")
            put("quantity", 10)
            put("purchasePrice", "1850000")
            put("salePrice", "2450000")
            put("minStock", 2)
            put("locationId", "shelf-a1")
            put("isActive", true)
        }

        val (stockByProduct, itemByProduct) = EntityMapper.inventoryIndex(listOf(payload))

        assertEquals(10, stockByProduct["product-timing-samand"])
        assertEquals("item-timing-samand", itemByProduct["product-timing-samand"])
    }

    @Test
    fun `تأمین‌کنندهٔ قلم موجودی از شناسه و relation نام‌دار نگاشت می‌شود`() {
        val row = buildJsonObject {
            put("id", "item-1")
            put("productId", "product-1")
            put("supplierId", "supplier-1")
            put("supplier", buildJsonObject {
                put("id", "supplier-1")
                put("name", "تأمین قطعهٔ نمونه")
            })
        }

        val entity = EntityMapper.product(row, emptyMap(), emptyMap(), emptyMap(), 1L)

        assertEquals("supplier-1", entity.supplierId)
        assertEquals("تأمین قطعهٔ نمونه", entity.supplierName)
    }

    @Test
    fun `تصویر از imageUrl یا آرایه images خوانده و مطلق می‌شود`() {
        val direct = buildJsonObject {
            put("id", "p-1")
            put("imageUrl", "https://salimvand.ir/uploads/a.webp")
        }
        assertEquals(
            "https://salimvand.ir/uploads/a.webp",
            EntityMapper.product(direct, emptyMap(), emptyMap(), emptyMap(), 0L).imageUrl
        )

        val nested = buildJsonObject {
            put("id", "p-2")
            put("images", buildJsonArray {
                add(buildJsonObject { put("path", "/uploads/products/x/large.webp") })
            })
        }
        assertEquals(
            "https://salimvand.ir/uploads/products/x/large.webp",
            EntityMapper.product(nested, emptyMap(), emptyMap(), emptyMap(), 0L).imageUrl
        )

        assertEquals("", EntityMapper.absImageUrl(null))
        assertEquals("", EntityMapper.absImageUrl("  "))
    }

    @Test
    fun `پاسخ ایجاد دسته فیلدهای کد والد و ترتیب را در کش نگه می‌دارد`() {
        val raw = buildJsonObject {
            put("id", "category-1")
            put("name", "دستهٔ داخلی")
            put("code", "INT-01")
            put("parentId", "category-root")
            put("sort", 7)
        }
        val entity = EntityMapper.category(raw, 1L)
        assertEquals("INT-01", entity.code)
        assertEquals("category-root", entity.parentId)
        assertEquals(7, entity.sort)
    }

    @Test
    fun `آیکون دسته از روی نام فارسی تشخیص داده می‌شود`() {
        assertEquals("BRAKE", EntityMapper.categoryIconFor("لنت و ترمز", null))
        assertEquals("FILTER", EntityMapper.categoryIconFor("فیلتر روغن", null))
        assertEquals("OIL", EntityMapper.categoryIconFor("روغن موتور", "custom-slug"))
        assertEquals("BATTERY", EntityMapper.categoryIconFor(null, "battery"))
        assertEquals("ALL", EntityMapper.categoryIconFor("دستهٔ ناشناختهٔ عجیب", null))
    }

    @Test
    fun `برند رشته‌ای هم پشتیبانی می‌شود`() {
        val entity = EntityMapper.brand(
            kotlinx.serialization.json.JsonPrimitive("الیگ"),
            0L
        )
        assertEquals("الیگ", entity.id)
        assertEquals("الیگ", entity.name)
    }

    @Test
    fun `فاکتور سرور با مبالغ ریال دقیق ذخیره می‌شود`() {
        val raw = buildJsonObject {
            put("id", "inv-1")
            put("number", "SLM-1403-1001")
            put("total", "10000000")
            put("paidAmount", "4000000")
            put("customerName", "تعمیرگاه سعید")
            put("customerMobile", "09121234567")
            put("createdAt", "2026-09-10T08:30:00.000Z")
            put("items", buildJsonArray {
                add(buildJsonObject {
                    put("productName", "لنت ترمز")
                    put("quantity", 2)
                    put("unitPrice", "2450000")
                })
            })
        }
        val entity = EntityMapper.serverInvoice(raw, 0L)
        assertEquals("inv-1", entity.id)
        assertEquals("SLM-1403-1001", entity.number)
        assertEquals(10_000_000L, entity.total)
        assertEquals(4_000_000L, entity.paidAmount)
        assertEquals("09121234567", entity.customerPhone)
        assertEquals(1, entity.itemCount)
        assertTrue(entity.createdAt > 0L)
        assertTrue(entity.itemsJson.contains("لنت ترمز"))
        assertTrue(entity.itemsJson.contains("2450000"))
    }

    @Test
    fun `خلاصه انبار نگاشت می‌شود`() {
        val raw = buildJsonObject {
            put("itemCount", 120)
            put("totalQuantity", "850")
            put("purchaseValue", "1250000000")
            put("saleValue", "1780000000")
            put("lowStockCount", 12)
            put("outOfStockCount", 4)
        }
        val summary = EntityMapper.inventorySummary(raw)
        assertEquals(120, summary.itemCount)
        assertEquals(850, summary.totalQuantity)
        assertEquals(1_250_000_000L, summary.purchaseValue)
        assertEquals(1_780_000_000L, summary.saleValue)
        assertEquals(12, summary.lowStockCount)
        assertEquals(4, summary.outOfStockCount)
    }

    @Test
    fun `مشتری با آدرس و توضیحات نگاشت می‌شود`() {
        val raw = buildJsonObject {
            put("id", "cust-1")
            put("name", "حسن رضایی")
            put("mobile", "09121234567")
            put("address", "تهران، خیابان آزادی، پلاک ۱۲")
            put("notes", "مشتری تعمیرگاه")
            put("isActive", true)
        }
        val entity = EntityMapper.customer(raw, 0L)
        assertEquals("cust-1", entity.id)
        assertEquals("حسن رضایی", entity.name)
        assertEquals("09121234567", entity.phone)
        assertEquals("تهران، خیابان آزادی، پلاک ۱۲", entity.address)
        assertEquals("مشتری تعمیرگاه", entity.notes)
    }

    // ---------------------------------------------------------------- فاز ۳: thumbUrl

    @Test
    fun `thumbUrl از payload محصول نگاشت می‌شود و نسبی مطلق می‌شود`() {
        val raw = buildJsonObject {
            put("id", "p-1")
            put("name", "روغن موتور")
            put("imageUrl", "/uploads/products/p-1/large.webp")
            put("thumbUrl", "/uploads/products/p-1/small.webp")
        }
        val entity = EntityMapper.product(raw, emptyMap(), emptyMap(), emptyMap(), 0L)
        assertTrue(entity.imageUrl.endsWith("/uploads/products/p-1/large.webp"))
        assertTrue(entity.thumbUrl.endsWith("/uploads/products/p-1/small.webp"))
        assertTrue(entity.thumbUrl.startsWith("http"))
    }

    @Test
    fun `بدون thumbUrl در payload، فیلد خالی می‌ماند (بدون تصویر در فهرست)`() {
        val raw = buildJsonObject {
            put("id", "p-2")
            put("name", "فیلتر هوا")
        }
        val entity = EntityMapper.product(raw, emptyMap(), emptyMap(), emptyMap(), 0L)
        assertEquals("", entity.thumbUrl)
    }

    @Test
    fun `payload بدون thumbUrl ولی با imageUrl، thumb با قاعدهٔ سرور مشتق می‌شود`() {
        // endpointهای غیر sync (مثل GET /inventory/items) هنوز thumbUrl نمی‌دهند؛
        // فهرست نباید بی‌تصویر بماند
        val raw = buildJsonObject {
            put("id", "p-3")
            put("name", "لنت ترمز")
            put("imageUrl", "/uploads/products/p-3/large.webp")
        }
        val entity = EntityMapper.product(raw, emptyMap(), emptyMap(), emptyMap(), 0L)
        assertTrue(entity.thumbUrl.endsWith("/uploads/products/p-3/small.webp"))
    }

    @Test
    fun `مشتق‌کردن thumb از imageUrl با قاعدهٔ سرور (large به small)`() {
        assertEquals(
            "https://cdn.example.com/x/small.webp",
            EntityMapper.thumbFromImageUrl("https://cdn.example.com/x/large.webp")
        )
        // URL بدون الگوی large.webp دست‌نخورده برمی‌گردد (رفتار productThumbUrl سرور)
        assertEquals(
            "https://other.example.com/photo.jpg",
            EntityMapper.thumbFromImageUrl("https://other.example.com/photo.jpg")
        )
        assertEquals("", EntityMapper.thumbFromImageUrl(""))
    }

    // ------------------------------------------------- badge تاریخ شمسی قیمت

    @Test
    fun `payload با priceUpdatedAtJalali فرمت‌شده همان را نگه می‌دارد`() {
        val raw = buildJsonObject {
            put("id", "item-1")
            put("productId", "p-1")
            put("priceUpdatedAtJalali", "۱۴۰۵/۰۶/۲۰")
            put("priceUpdatedAt", "2026-09-11T10:00:00.000Z")
        }
        val entity = EntityMapper.product(raw, emptyMap(), emptyMap(), emptyMap(), 0L)
        assertEquals("۱۴۰۵/۰۶/۲۰", entity.priceUpdatedAtJalali)
    }

    @Test
    fun `payload فقط با priceUpdatedAt خام (bootstrap و inventory items) محلی تبدیل می‌شود`() {
        // bootstrap و GET /inventory/items نسخهٔ شمسی نمی‌فرستند — نباید badge خالی بماند
        val raw = buildJsonObject {
            put("id", "item-2")
            put("productId", "p-2")
            put("priceUpdatedAt", "2026-09-20T08:30:00.000Z")
        }
        val entity = EntityMapper.product(raw, emptyMap(), emptyMap(), emptyMap(), 0L)
        assertEquals("۱۴۰۵/۰۶/۲۹", entity.priceUpdatedAtJalali)
    }

    @Test
    fun `payload بدون هیچ تاریخ قیمتی، فیلد خالی می‌ماند`() {
        val raw = buildJsonObject {
            put("id", "item-3")
            put("productId", "p-3")
        }
        val entity = EntityMapper.product(raw, emptyMap(), emptyMap(), emptyMap(), 0L)
        assertEquals("", entity.priceUpdatedAtJalali)
    }

    @Test
    fun `تراکنش موجودی با برچسب فارسی`() {
        val raw = buildJsonObject {
            put("type", "inventory.receive")
            put("quantity", 10)
            put("reason", "دریافت از تأمین‌کننده")
            put("balance", 34)
        }
        val tx = EntityMapper.transaction(raw)
        assertEquals(10, tx.quantity)
        assertEquals(34, tx.balance)
        assertEquals("دریافت", tx.typeFa)
    }

    @Test
    fun مکان_سرور_با_کد_و_نوع_و_والد_نگاشت_می_شود() {
        val raw = buildJsonObject {
            put("id", "loc-1")
            put("code", "12.5")
            put("name", "۱۲.۵")
            put("type", "shelf")
            put("parentId", "wh-1")
        }
        val shelf = EntityMapper.shelf(raw, 7L)
        assertEquals("loc-1", shelf.id)
        assertEquals("12.5", shelf.code)
        assertEquals("۱۲.۵", shelf.name)
        assertEquals("shelf", shelf.type)
        assertEquals("wh-1", shelf.parentId)
    }

    @Test
    fun مکان_بدون_کد_نام_به_جای_کد_می_نشیند() {
        val raw = buildJsonObject {
            put("id", "loc-2")
            put("name", "قفسهٔ الف")
            put("type", "shelf")
        }
        val shelf = EntityMapper.shelf(raw, 7L)
        assertEquals("قفسهٔ الف", shelf.code)
        assertEquals("قفسهٔ الف", shelf.name)
    }

    @Test
    fun مکان_بدون_شناسه_کلید_یکتا_می_گیرد_تا_در_room_ادغام_نشود() {
        val first = EntityMapper.shelf(buildJsonObject { put("code", "1.1") }, 7L)
        val second = EntityMapper.shelf(buildJsonObject { put("code", "1.2") }, 7L)
        assertTrue(first.id.isNotBlank())
        assertTrue(second.id.isNotBlank())
        assertTrue(first.id != second.id)
    }

    // ------------------------------------------------------------------ سبد

    @Test
    fun `سبد قلم موجودی از basketId و نمایهٔ مکان‌ها نگاشت می‌شود`() {
        // شکل دقیق buildInventoryItemSyncPayload: locationId + basketId صریح
        val row = buildJsonObject {
            put("id", "row-1")
            put("productId", "p-1")
            put("locationId", "shelf-a1")
            put("basketId", "basket-a1-2")
        }
        val entity = EntityMapper.product(
            row,
            emptyMap(),
            emptyMap(),
            mapOf("shelf-a1" to "A-01", "basket-a1-2" to "سبد ۲"),
            1_000L
        )
        assertEquals("shelf-a1", entity.locationId)
        assertEquals("basket-a1-2", entity.basketId)
        assertEquals("سبد ۲", entity.basket)
    }

    @Test
    fun `بدون کلید basketId یا با مقدار null صریح، سبد خالی است`() {
        val noKey = EntityMapper.product(
            buildJsonObject { put("id", "p-1") },
            emptyMap(), emptyMap(), emptyMap(), 1L
        )
        assertEquals("", noKey.basketId)
        assertEquals("", noKey.basket)

        val explicitNull = EntityMapper.product(
            buildJsonObject {
                put("id", "p-1")
                put("basketId", JsonNull)
            },
            emptyMap(), emptyMap(), emptyMap(), 1L
        )
        assertEquals("", explicitNull.basketId)
        assertEquals("", explicitNull.basket)
    }

    @Test
    fun `شیء تو در توی basket وقتی نمایهٔ مکان‌ها خالی برچسب می‌دهد`() {
        val row = buildJsonObject {
            put("id", "row-1")
            put("productId", "p-1")
            put("basketId", "basket-x")
            put("basket", buildJsonObject {
                put("id", "basket-x")
                put("name", "سبد ۳")
            })
        }
        val entity = EntityMapper.product(row, emptyMap(), emptyMap(), emptyMap(), 1L)
        assertEquals("basket-x", entity.basketId)
        assertEquals("سبد ۳", entity.basket)
    }

    @Test
    fun `رویداد کاتالوگ سبد کش‌شده را نگه می‌دارد`() {
        val cached = ProductEntity(
            id = "p-1",
            name = "قدیمی",
            supplierId = "supplier-1",
            supplierName = "تأمین‌کنندهٔ نمونه",
            shelf = "A-01",
            basket = "سبد ۲",
            basketId = "basket-2"
        )
        val remote = EntityMapper.product(
            buildJsonObject {
                put("id", "p-1")
                put("name", "جدید")
            },
            emptyMap(), emptyMap(), emptyMap(), 1L
        )
        val merged = EntityMapper.mergeCatalogSnapshot(remote, cached)
        assertEquals("جدید", merged.name)
        assertEquals("supplier-1", merged.supplierId)
        assertEquals("تأمین‌کنندهٔ نمونه", merged.supplierName)
        assertEquals("سبد ۲", merged.basket)
        assertEquals("basket-2", merged.basketId)
        assertEquals("A-01", merged.shelf)
    }

    @Test
    fun `انبار از والدِ قفسهٔ داخل payload حل می‌شود`() {
        // GET /inventory/items مکان را با parent (انبار) می‌فرستد
        val row = buildJsonObject {
            put("id", "row-1")
            put("productId", "p-1")
            put("location", buildJsonObject {
                put("id", "shelf-a1")
                put("name", "A-01")
                put("parentId", "wh-1")
                put("parent", buildJsonObject {
                    put("id", "wh-1")
                    put("name", "انبار اصلی")
                })
            })
        }
        val entity = EntityMapper.product(row, emptyMap(), emptyMap(), emptyMap(), 1L)
        assertEquals("انبار اصلی", entity.warehouse)
        assertEquals("shelf-a1", entity.locationId)
    }
}
