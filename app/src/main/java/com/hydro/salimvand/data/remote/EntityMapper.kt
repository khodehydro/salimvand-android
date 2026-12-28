package com.hydro.salimvand.data.remote

import com.hydro.salimvand.data.CategoryIcon
import com.hydro.salimvand.data.InventorySummary
import com.hydro.salimvand.data.Product
import com.hydro.salimvand.data.ProductStatus
import com.hydro.salimvand.data.PriceHistoryEntry
import com.hydro.salimvand.data.StockTransaction
import com.hydro.salimvand.data.local.BrandEntity
import com.hydro.salimvand.data.local.CategoryEntity
import com.hydro.salimvand.data.local.CustomerEntity
import com.hydro.salimvand.data.local.ProductEntity
import com.hydro.salimvand.data.local.ServerInvoiceEntity
import com.hydro.salimvand.data.local.ShelfEntity
import com.hydro.salimvand.data.local.SupplierEntity
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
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

        // شناسهٔ محصول (ردیف موجودی: productId؛ در payload تودرتو idِ product،
        // و برای محصول ساده idِ خود ردیف).
        val nestedProductId = (raw as? JsonObject)
            ?.let { JsonPick.child(it, "product") }
            ?.let(::idOf).orEmpty()
        val id = pickText(scopes, "productId", "product_id")
            ?: nestedProductId.ifBlank { null }
            ?: JsonPick.text(raw, "id", "_id").orEmpty()

        // در ردیف موجودی، شناسهٔ خودِ ردیف همان itemId است (برای inventory.* لازم است)
        val isInventoryRow = JsonPick.text(raw, "productId", "product_id") != null ||
            JsonPick.count(raw, *STOCK_KEYS) != null ||
            (raw as? JsonObject)?.let { JsonPick.child(it, "product") is JsonObject } == true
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

        // قیمت‌ها: رشته‌ای و به ریال؛ در دامین دقیق (ریال) نگه داشته می‌شوند و
        // فقط در UI به تومان تبدیل می‌گردند (قرارداد بک‌اند 5d71ef4)
        val sellPrice = pickAmount(scopes, *SELL_PRICE_KEYS) ?: 0L
        val buyPrice = pickAmount(scopes, *BUY_PRICE_KEYS) ?: 0L
        // Backend تاریخ را از خود InventoryItem می‌فرستد، نه از product snapshot.
        // فقط sync payloadها نسخهٔ فرمت‌شدهٔ شمسی را دارند؛ bootstrap و
        // GET /inventory/items تنها priceUpdatedAt خام (ISO) را می‌فرستند —
        // بدون تبدیل محلی، badge بعد از هر full-refresh خالی می‌شد.
        val priceUpdatedAtJalali = pickText(scopes, "priceUpdatedAtJalali", "salePriceUpdatedAtJalali")
            .orEmpty()
            .ifBlank {
                com.hydro.salimvand.util.Jalali.fromIso(
                    pickText(scopes, "priceUpdatedAt", "price_updated_at")
                )
            }
        val minStock = pickCount(scopes, *MIN_STOCK_KEYS) ?: 0

        // قفسه: یا نام/کد مستقیم، یا شناسه‌ای که به نام ترجمه می‌شود
        val shelfValue = pickText(scopes, *SHELF_KEYS)
        val shelf = locationNames[shelfValue] ?: shelfValue.orEmpty()

        val categoryNode = pickChild(scopes, "category", "categoryInfo")
        val locationNode = pickChild(scopes, "location", "shelf", "locationInfo")
        val supplierNode = pickChild(scopes, "supplier")
        val supplierId = pickText(scopes, "supplierId", "supplier_id")
            .orEmpty().ifBlank { idOf(supplierNode) }
        val supplierName = (supplierNode as? JsonObject)
            ?.let { JsonPick.text(it, "name", "title", "label") }.orEmpty()

        // سبد: شناسه از basketId (یا شیء تو در توی basket) و برچسب از نمایهٔ مکان‌ها؛
        // نامِ داخل خود payload (GET /inventory/items سبد را include می‌کند) پشتیبان
        // است تا آدرس بدون bootstrap هم خوانا بماند.
        val basketNode = pickChild(scopes, "basket")
        val basketId = pickText(scopes, "basketId", "basket_id")
            ?: idOf(basketNode).ifBlank { null }
        val basket = if (basketId.isNullOrBlank()) {
            ""
        } else {
            locationNames[basketId]
                ?: basketNode?.let { JsonPick.text(it, "name", "title", "label", "code") }
                ?: ""
        }

        // انبار: عبارت مستقیم، وگرنه والدِ قفسه (شیء parent یا parentId زیر location)؛
        // پنل سرور آدرس را «انبار · قفسه · سبد» نشان می‌دهد و اپ همان را می‌سازد.
        val warehouse = pickText(
            scopes, "warehouse", "warehouseName", "parentLocation", "parentLocationName", "locationParent"
        ).orEmpty().ifBlank {
            // فقط وقتی location شیء است؛ اگر رشتهٔ ساده (فرمت‌های قدیمی) باشد
            // نباید همان قفسه به‌جای انبار خوانده شود.
            val locationObject = locationNode as? JsonObject
            val parentFromNode = locationObject?.let { JsonPick.child(it, "parent") }
            val nameOfParent = parentFromNode?.let { JsonPick.text(it, "name", "code") }
            val nameOfParentId = locationObject
                ?.let { JsonPick.text(it, "parentId", "parent_id") }
                ?.let { parentId -> locationNames[parentId] }
            nameOfParent ?: nameOfParentId ?: ""
        }

        // تصویر: اول فیلد مستقیم imageUrl، بعد اولین عضو آرایهٔ images (طبق کاتالوگ رسمی API)
        val directImage = pickText(scopes, "imageUrl", "image", "thumbnail", "photo", "picture")
        val arrayImage = scopes.firstNotNullOfOrNull { scope ->
            val arr = (scope as? JsonObject)?.let { JsonPick.child(it, "images", "photos", "pictures") } as? JsonArray
            arr?.firstOrNull()?.let { JsonPick.text(it, "url", "path", "src", "image", "thumbnail") }
        }
        // فاز ۳ (سرور da76fb2): نسخهٔ ۴۰۰px برای فهرست/گرید — null یعنی بدون تصویر
        val thumb = pickText(scopes, "thumbUrl", "thumb_url")

        return ProductEntity(
            id = id,
            name = pickText(scopes, "name", "title", "productName", "label").orEmpty(),
            code = pickText(scopes, "code", "sku", "productCode", "serial").orEmpty(),
            partNumber = pickText(scopes, "partNumber", "part_number", "partNo", "oem").orEmpty(),
            barcode = pickText(scopes, "barcode", "barCode", "ean", "qrCode").orEmpty(),
            categoryId = JsonPick.text(raw, "categoryId", "category_id").orEmpty()
                .ifBlank { idOf(categoryNode) },
            brand = pickText(scopes, "brand", "brandName", "brandTitle", "manufacturer", "make").orEmpty(),
            supplierId = supplierId,
            supplierName = supplierName,
            shelf = shelf,
            warehouse = warehouse,
            basket = basket,
            basketId = basketId.orEmpty(),
            buyPrice = buyPrice,
            sellPrice = sellPrice,
            priceUpdatedAtJalali = priceUpdatedAtJalali,
            stock = stock,
            minStock = minStock,
            unit = pickText(scopes, "unit", "unitName", "uom").orEmpty().ifBlank { "عدد" },
            status = pickText(scopes, "status", "state") ?: "active",
            itemId = itemId,
            locationId = pickText(scopes, "locationId", "location_id", "shelfId").orEmpty()
                .ifBlank { idOf(locationNode) },
            imageUrl = absImageUrl(directImage ?: arrayImage),
            // اگر سرور thumbUrl نداد (endpoint های قدیمی/غیر sync)، خودمان با
            // همان قاعدهٔ سرور از imageUrl مشتق می‌کنیم تا فهرست هرگز بی‌تصویر نماند
            thumbUrl = absImageUrl(thumb).ifBlank {
                thumbFromImageUrl(absImageUrl(directImage ?: arrayImage))
            },
            description = pickText(scopes, "description", "desc", "details", "comment").orEmpty(),
            updatedAt = now,
            deletedAt = productDeletedAt(raw, now),
            isLocalDraft = false
        )
    }

    /**
     * نگاشت ردیف جست‌وجوی هوشمند موبایل (GET /mobile/products/search و
     * /mobile/products/barcode/{barcode}) به موجودیت کش.
     *
     * `matchedItems` قلم مرتبط با فیلتر فعلی است؛ اگر خالی باشد از اولین قلم
     * `items` استفاده می‌کنیم. قیمت نمایش محصول از `price` سرور (ارزان‌ترین
     * قیمت فعال) گرفته می‌شود، نه لزوماً قیمت همان قلم نمایشی.
     *
     * در مخزن فقط وقتی در کش نیستند insert می‌شوند
     * (CatalogDao.insertProductsIfAbsent) تا ردیف کاملِ همگام‌شده از
     * /inventory/items بازنویسی نشود. مبالغ رشتهٔ عددی ریال‌اند و با
     * toLongOrNull خوانده می‌شوند؛ تبدیل به تومان فقط در UI انجام می‌شود.
     */
    fun mobileProduct(raw: MobileProduct, now: Long): ProductEntity {
        val item = raw.matchedItems.firstOrNull() ?: raw.items.firstOrNull()
        val primaryImage = raw.images.firstOrNull { it.isPrimary } ?: raw.images.firstOrNull()
        // imageUrl مطلق است، اما path نسبی هم می‌آید؛ هر دو با absImageUrl به URL کامل تبدیل می‌شوند
        val directImage = primaryImage?.imageUrl?.takeIf { it.isNotBlank() } ?: primaryImage?.path
        val imageUrl = absImageUrl(directImage)
        val thumb = absImageUrl(primaryImage?.thumbUrl)
        val sellPrice = raw.price?.toLongOrNull() ?: item?.salePrice?.toLongOrNull() ?: 0L
        val buyPrice = item?.purchasePrice?.toLongOrNull() ?: 0L
        val brand = item?.brand?.name?.takeIf { it.isNotBlank() }
            ?: raw.brands.firstOrNull()?.name?.takeIf { it.isNotBlank() }
            .orEmpty()
        val location = item?.location
        val basket = item?.basket
        val shelf = location?.name?.takeIf { it.isNotBlank() }
            ?: location?.code.orEmpty()
        val basketName = basket?.name?.takeIf { it.isNotBlank() }
            ?: basket?.code.orEmpty()
        return ProductEntity(
            id = raw.id,
            name = raw.name,
            code = raw.code,
            partNumber = raw.partNumber.orEmpty(),
            barcode = item?.barcode.orEmpty(),
            categoryId = raw.category?.id.orEmpty(),
            brand = brand,
            shelf = shelf,
            // پاسخ mobile فقط نام مکان والد را ندارد؛ warehouse را حدس نمی‌زنیم.
            warehouse = "",
            basket = basketName,
            basketId = item?.basketId?.takeIf { it.isNotBlank() }
                ?: basket?.id.orEmpty(),
            supplierId = "",
            supplierName = "",
            buyPrice = buyPrice,
            sellPrice = sellPrice,
            priceUpdatedAtJalali = com.hydro.salimvand.util.Jalali.fromIso(raw.priceUpdatedAt),
            stock = raw.totalQuantity,
            minStock = item?.minStock ?: 0,
            unit = "عدد",
            status = raw.status.ifBlank { "active" },
            itemId = item?.id.orEmpty(),
            locationId = item?.locationId?.takeIf { it.isNotBlank() }
                ?: location?.id.orEmpty(),
            imageUrl = imageUrl,
            thumbUrl = thumb.ifBlank { thumbFromImageUrl(imageUrl) },
            description = "",
            updatedAt = now,
            deletedAt = null,
            isLocalDraft = false
        )
    }

    /**
     * نگاشت موجودیت کش به مدل رابط کاربری — نقطهٔ واحد نگاشت ProductEntity→Product
     * (هم برای observerهای Room و هم برای نتایج جست‌وجوی موبایل).
     */
    fun productView(entity: ProductEntity): Product = Product(
        id = entity.id,
        name = entity.name,
        code = entity.code,
        partNumber = entity.partNumber,
        barcode = entity.barcode,
        categoryId = entity.categoryId,
        brand = entity.brand,
        supplierId = entity.supplierId,
        supplierName = entity.supplierName,
        shelf = entity.shelf,
        warehouse = entity.warehouse,
        itemId = entity.itemId,
        buyPrice = entity.buyPrice,
        sellPrice = entity.sellPrice,
        stock = entity.stock,
        minStock = entity.minStock,
        unit = entity.unit,
        status = if (entity.status.equals("hidden", ignoreCase = true) ||
            entity.status.equals("inactive", ignoreCase = true)
        ) {
            ProductStatus.HIDDEN
        } else {
            ProductStatus.ACTIVE
        },
        isLocalDraft = entity.isLocalDraft,
        imageUrl = entity.imageUrl,
        thumbUrl = entity.thumbUrl,
        basket = entity.basket,
        basketId = entity.basketId,
        locationId = entity.locationId,
        pendingImagePath = entity.pendingImagePath,
        description = entity.description,
        priceUpdatedAtJalali = entity.priceUpdatedAtJalali
    )

    /**
     * رویدادهای `product` در Sync Pull فقط snapshot کاتالوگ‌اند؛ موجودی، قیمت،
     * بارکد و محل در موجودیت جداگانهٔ `inventory_item` منتشر می‌شوند. بنابراین
     * هنگام به‌روزرسانی تصویر یا نام محصول، بخش موجودیِ cache قبلی باید دست‌نخورده
     * بماند. در غیر این صورت فیلدهای غایب payload با مقدار پیش‌فرض (از جمله صفر)
     * جایگزین می‌شوند.
     */
    fun mergeCatalogSnapshot(remote: ProductEntity, cached: ProductEntity): ProductEntity = remote.copy(
        barcode = cached.barcode,
        brand = cached.brand,
        shelf = cached.shelf,
        warehouse = cached.warehouse,
        basket = cached.basket,
        basketId = cached.basketId,
        buyPrice = cached.buyPrice,
        sellPrice = cached.sellPrice,
        priceUpdatedAtJalali = cached.priceUpdatedAtJalali,
        stock = cached.stock,
        minStock = cached.minStock,
        unit = cached.unit,
        itemId = cached.itemId,
        locationId = cached.locationId,
        supplierId = cached.supplierId,
        supplierName = cached.supplierName,
        pendingImagePath = cached.pendingImagePath,
        pendingOperationId = cached.pendingOperationId,
        isLocalDraft = cached.isLocalDraft
    )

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

    fun category(raw: JsonElement, now: Long): CategoryEntity {
        if (raw is JsonPrimitive) {
            val name = raw.content.trim()
            return CategoryEntity(id = name, name = name, icon = categoryIconFor(name, null), updatedAt = now)
        }
        val name = JsonPick.text(raw, "name", "title", "label").orEmpty()
        val hint = JsonPick.text(raw, "icon", "code", "slug")
        val parentId = JsonPick.text(raw, "parentId", "parent_id")
            ?.takeIf { it.isNotBlank() }
        return CategoryEntity(
            id = JsonPick.text(raw, "id", "_id").orEmpty().ifBlank { name },
            name = name,
            icon = categoryIconFor(name, hint),
            updatedAt = now,
            deletedAt = deletedAt(raw, now),
            code = JsonPick.text(raw, "code").orEmpty(),
            parentId = parentId,
            sort = JsonPick.count(raw, "sort") ?: 0
        )
    }

    /** نگاشت هوشمند نام/کد دستهٔ سرور به آیکون (فارسی و انگلیسی) */
    fun categoryIconFor(name: String?, hint: String?): String {
        val h = hint?.trim().orEmpty()
        if (h.isNotBlank()) {
            runCatching { CategoryIcon.valueOf(h.uppercase()) }.getOrNull()?.let {
                if (it != CategoryIcon.ALL) return it.name
            }
            when (h.lowercase()) {
                "brake", "brakes", "lent" -> return CategoryIcon.BRAKE.name
                "filter", "filters" -> return CategoryIcon.FILTER.name
                "oil", "oils", "fluid", "lubricant" -> return CategoryIcon.OIL.name
                "battery", "batteries" -> return CategoryIcon.BATTERY.name
                "belt", "belts" -> return CategoryIcon.BELT.name
                "suspension" -> return CategoryIcon.SUSPENSION.name
                "electrical", "electric" -> return CategoryIcon.ELECTRICAL.name
                "body" -> return CategoryIcon.BODY.name
            }
        }
        val n = name?.trim().orEmpty()
        return when {
            n.contains("ترمز") || n.contains("لنت") || n.contains("دیسک") -> CategoryIcon.BRAKE.name
            n.contains("فیلتر") -> CategoryIcon.FILTER.name
            n.contains("روغن") || n.contains("سیال") || n.contains("ضدیخ") ||
                n.contains("گریس") || n.contains("واسکازین") -> CategoryIcon.OIL.name
            n.contains("باتری") || n.contains("باطری") -> CategoryIcon.BATTERY.name
            n.contains("تسمه") -> CategoryIcon.BELT.name
            n.contains("کمک") || n.contains("فنر") || n.contains("جلوبندی") ||
                n.contains("تعلیق") || n.contains("سیبک") || n.contains("طبق") -> CategoryIcon.SUSPENSION.name
            n.contains("شمع") || n.contains("لامپ") || n.contains("برق") ||
                n.contains("دینام") || n.contains("استارت") -> CategoryIcon.ELECTRICAL.name
            n.contains("آینه") || n.contains("سپر") || n.contains("بدنه") ||
                n.contains("گلگیر") || n.contains("چراغ") -> CategoryIcon.BODY.name
            else -> CategoryIcon.ALL.name
        }
    }

    fun brand(raw: JsonElement, now: Long): BrandEntity {
        if (raw is JsonPrimitive) {
            val name = raw.content.trim()
            return BrandEntity(id = name, name = name, updatedAt = now)
        }
        val name = JsonPick.text(raw, "name", "title", "label").orEmpty()
        return BrandEntity(
            id = JsonPick.text(raw, "id", "_id").orEmpty().ifBlank { name },
            name = name,
            updatedAt = now,
            deletedAt = deletedAt(raw, now)
        )
    }

    fun supplier(raw: JsonElement): SupplierEntity {
        if (raw is JsonPrimitive) {
            val name = raw.content.trim()
            return SupplierEntity(id = name, name = name)
        }
        val name = JsonPick.text(raw, "name", "title", "label").orEmpty()
        return SupplierEntity(
            id = JsonPick.text(raw, "id", "_id").orEmpty().ifBlank { name },
            name = name
        )
    }

    /**
     * نگاشت یک ردیف GET /invoices/options به قلم قابل فروش در فاکتور.
     * قرارداد ایجنت سرور:
     * - inventoryItemId از data[i].id ــ قیمت اولیه از data[i].salePrice (ریال، رشته)
     * - نام/کد از data[i].product ــ موجودی از data[i].quantity
     * - برند از data[i].brand.name ــ قفسه از data[i].location.name
     */
    fun invoiceSaleItem(raw: JsonObject): Product {
        val itemId = JsonPick.text(raw, "id", "_id").orEmpty()
        val product = raw["product"] as? JsonObject
        val brand = raw["brand"] as? JsonObject
        val location = raw["location"] as? JsonObject
        return Product(
            id = "sale-$itemId",
            name = product?.let { JsonPick.text(it, "name", "title") }.orEmpty(),
            code = product?.let { JsonPick.text(it, "code") }.orEmpty(),
            partNumber = "",
            barcode = JsonPick.text(raw, "barcode").orEmpty(),
            categoryId = "",
            brand = brand?.let { JsonPick.text(it, "name") }.orEmpty(),
            shelf = location?.let { JsonPick.text(it, "name") }
                ?: location?.let { JsonPick.text(it, "code") }.orEmpty(),
            buyPrice = 0L,
            sellPrice = JsonPick.number(raw, "salePrice", "price") ?: 0L,
            stock = JsonPick.count(raw, "quantity", "qty") ?: 0,
            minStock = 0,
            itemId = itemId
        )
    }

    fun shelf(raw: JsonElement, now: Long): ShelfEntity {
        if (raw is JsonPrimitive) {
            val name = raw.content.trim()
            return ShelfEntity(id = name, name = name, code = name, updatedAt = now)
        }
        val name = JsonPick.text(raw, "name", "title", "label")
            ?: JsonPick.text(raw, "code").orEmpty()
        val code = JsonPick.text(raw, "code", "name", "title") ?: name
        // ردیف بدون شناسه نباید با ردیف‌های دیگر در یک کلید اصلی Room ادغام شود.
        val id = JsonPick.text(raw, "id", "_id").orEmpty()
            .ifBlank { if (code.isBlank()) "" else "code:$code" }
        return ShelfEntity(
            id = id,
            name = name,
            code = code,
            parentId = JsonPick.text(raw, "parentId", "parent_id").orEmpty(),
            type = JsonPick.text(raw, "type").orEmpty(),
            updatedAt = now,
            deletedAt = deletedAt(raw, now)
        )
    }

    // ------------------------------------------------------------------ فاکتور و تراکنش

    /** آمار کل انبار از GET /inventory/summary (مبالغ ریال، دقیق در دامین) */
    fun inventorySummary(raw: JsonObject): InventorySummary = InventorySummary(
        itemCount = JsonPick.count(raw, "itemCount", "items", "totalItems") ?: 0,
        totalQuantity = JsonPick.count(raw, "totalQuantity", "totalStock", "quantity") ?: 0,
        purchaseValue = JsonPick.number(raw, "purchaseValue", "buyValue", "costValue") ?: 0L,
        saleValue = JsonPick.number(raw, "saleValue", "sellValue", "retailValue") ?: 0L,
        lowStockCount = JsonPick.count(raw, "lowStockCount", "lowStock") ?: 0,
        outOfStockCount = JsonPick.count(raw, "outOfStockCount", "outOfStock") ?: 0
    )

    /** فاکتور صادرشدهٔ سرور (مبالغ ریال، دقیق در دامین) */
    fun serverInvoice(raw: JsonElement, now: Long): ServerInvoiceEntity {
        val obj = raw as? JsonObject
        val id = JsonPick.text(raw, "id", "_id", "invoiceId").orEmpty()
        val number = JsonPick.text(raw, "number", "invoiceNumber", "code", "factorNumber").orEmpty()
            .ifBlank { id }
        val customerNode = obj?.let { JsonPick.child(it, "customer", "customerInfo") }
        val customerId = JsonPick.text(raw, "customerId", "customer_id").orEmpty()
            .ifBlank { idOf(customerNode) }
        val customerName = JsonPick.text(customerNode ?: raw, "name", "title", "fullName", "displayName").orEmpty()
            .ifBlank { JsonPick.text(raw, "customerName", "customer_name").orEmpty() }
        val customerPhone = JsonPick.text(raw, "customerMobile", "customerPhone", "mobile", "phone").orEmpty()
            .ifBlank { JsonPick.text(customerNode, "mobile", "phone", "phoneNumber").orEmpty() }
        val itemsNode = obj?.let { JsonPick.child(it, "items", "lines", "invoiceItems", "rows") } as? JsonArray
        val items = itemsNode?.toList().orEmpty()
        val returnsNode = obj?.let { JsonPick.child(it, "returns", "returnRecords") } as? JsonArray
        val returns = returnsNode?.toList().orEmpty()
        // Detail responses carry raw return records, while list responses also
        // carry returnedQuantity per line. Normalize both forms into one cache.
        val returnedPerLine = returns.groupBy { JsonPick.text(it, "invoiceItemId", "invoice_item_id").orEmpty() }
            .mapValues { (_, records) -> records.sumOf { JsonPick.count(it, "quantity", "qty") ?: 0 } }
        val normalized = JsonArray(items.map { line ->
            val lineId = JsonPick.text(line, "id", "invoiceItemId", "invoice_item_id").orEmpty()
            normalizeInvoiceItem(line, returnedPerLine[lineId])
        })
        val returnedTotal = JsonPick.number(raw, "returnedTotal", "refundTotal")
            ?: returns.sumOf { JsonPick.number(it, "refundAmount", "amount") ?: 0L }
        val normalizedReturns = JsonArray(returns.map { normalizeInvoiceReturn(it) })
        // subtotal جمع اقلام قبل از تخفیف است؛ سرورهای قدیمی ممکن است آن را نفرستاده
        // باشند که در این صورت با total+discount و در غیاب discount با خود total
        // پر می‌شود تا UI خطای عددی ندهد.
        val rawSubtotal = JsonPick.number(raw, "subtotal", "subTotal", "itemsTotal", "grossTotal")
        val rawDiscount = JsonPick.number(raw, "discount", "discountAmount") ?: 0L
        val rawTotal = JsonPick.number(raw, "total", "totalAmount", "grandTotal", "amount", "finalAmount", "sum") ?: 0L
        val subtotal = when {
            rawSubtotal != null && rawSubtotal > 0L -> rawSubtotal
            rawDiscount > 0L -> rawTotal + rawDiscount
            else -> rawTotal
        }
        return ServerInvoiceEntity(
            id = id,
            number = number,
            customerId = customerId,
            customerName = customerName,
            customerPhone = customerPhone,
            itemsJson = normalized.toString(),
            itemCount = JsonPick.count(raw, "itemCount", "linesCount").let {
                if (it != null && it > 0) it else items.size
            },
            subtotal = subtotal,
            discount = rawDiscount,
            total = rawTotal,
            returnedTotal = returnedTotal,
            returnsJson = normalizedReturns.toString(),
            paidAmount = JsonPick.number(raw, "paidAmount", "paid", "totalPaid", "payedAmount") ?: 0L,
            status = JsonPick.text(raw, "status", "state", "paymentStatus").orEmpty(),
            createdAt = parseTime(JsonPick.text(raw, "createdAt", "created_at", "date", "issuedAt")) ?: now,
            updatedAt = now
        )
    }

    private fun normalizeInvoiceItem(raw: JsonElement, returnedFromRecords: Int? = null): JsonObject {
        val nested = (raw as? JsonObject)?.let { JsonPick.child(it, "product", "item") }
        val name = JsonPick.text(raw, "productName", "name", "title", "label")
            ?: JsonPick.text(nested, "name", "title").orEmpty().ifBlank { "کالا" }
        return buildJsonObject {
            JsonPick.text(raw, "id", "invoiceItemId", "invoice_item_id")?.let { put("id", it) }
            put("productName", name)
            put("quantity", JsonPick.count(raw, "quantity", "qty", "count") ?: 0)
            put("unitPrice", JsonPick.number(raw, "unitPrice", "price", "sellPrice", "salePrice") ?: 0L)
            put(
                "returnedQuantity",
                returnedFromRecords ?: JsonPick.count(raw, "returnedQuantity", "returnedQty") ?: 0
            )
            JsonPick.text(raw, "productId", "product_id")
                ?.ifBlank { JsonPick.text(nested, "id", "_id").orEmpty() }
                ?.let { put("productId", it) }
            JsonPick.text(raw, "inventoryItemId", "inventory_item_id")?.let {
                put("inventoryItemId", it)
            }
        }
    }

    private fun normalizeInvoiceReturn(raw: JsonElement): JsonObject = buildJsonObject {
        JsonPick.text(raw, "id", "_id")?.let { put("id", it) }
        JsonPick.text(raw, "invoiceItemId", "invoice_item_id")?.let { put("invoiceItemId", it) }
        put("quantity", JsonPick.count(raw, "quantity", "qty") ?: 0)
        put("refundAmount", JsonPick.number(raw, "refundAmount", "amount") ?: 0L)
        JsonPick.text(raw, "reason", "note")?.let { put("reason", it) }
        val restock = JsonPick.text(raw, "restock")?.toBooleanStrictOrNull() ?: true
        put("restock", restock)
        JsonPick.text(raw, "createdAt", "created_at", "date")?.let { put("createdAt", it) }
    }

    /** یک رکورد تاریخچهٔ تغییرات موجودی */
    fun transaction(raw: JsonElement): StockTransaction = StockTransaction(
        id = JsonPick.text(raw, "id", "_id").orEmpty(),
        type = JsonPick.text(raw, "type", "kind", "action", "operationType").orEmpty(),
        quantity = JsonPick.number(raw, "quantity", "qty", "delta", "change", "amount")?.toInt() ?: 0,
        balance = JsonPick.number(raw, "balance", "stockAfter", "remaining", "onHand")?.toInt(),
        reason = JsonPick.text(raw, "reason", "description", "note", "notes").orEmpty(),
        actor = JsonPick.text(raw, "actor", "actorName", "user", "userName", "createdBy").orEmpty(),
        createdAt = parseTime(JsonPick.text(raw, "createdAt", "created_at", "date", "at"))
            ?: System.currentTimeMillis()
    )

    /** تاریخچهٔ قیمت فروش؛ مبلغ‌ها دقیق و ریالی‌اند و تاریخ شمسی از سرور می‌آید. */
    fun priceHistory(raw: JsonElement): PriceHistoryEntry = PriceHistoryEntry(
        id = JsonPick.text(raw, "id", "_id").orEmpty(),
        oldSalePrice = JsonPick.number(raw, "oldSalePrice", "oldPrice"),
        newSalePrice = JsonPick.number(raw, "newSalePrice", "salePrice", "newPrice") ?: 0L,
        changedAtJalali = JsonPick.text(raw, "changedAtJalali", "priceUpdatedAtJalali").orEmpty()
            .ifBlank { "تاریخ نامشخص" },
        source = JsonPick.text(raw, "source").orEmpty(),
        userName = JsonPick.text(raw, "userName", "actor", "actorName").orEmpty()
    )

    /** تبدیل زمان ISO سرور به میلی‌ثانیه */
    fun parseTime(raw: String?): Long? {
        val text = raw?.trim().orEmpty()
        if (text.isBlank()) return null
        runCatching { return java.time.Instant.parse(text).toEpochMilli() }.getOrNull()
        return runCatching {
            java.time.LocalDate.parse(text.take(10))
                .atStartOfDay(java.time.ZoneId.systemDefault())
                .toInstant().toEpochMilli()
        }.getOrNull()
    }

    fun customer(raw: JsonElement, now: Long): CustomerEntity = CustomerEntity(
        id = JsonPick.text(raw, "id", "_id").orEmpty(),
        name = JsonPick.text(raw, "name", "title", "fullName", "displayName", "label").orEmpty(),
        phone = JsonPick.text(raw, "phone", "mobile", "phoneNumber", "tel").orEmpty(),
        address = JsonPick.text(raw, "address", "addr", "customerAddress").orEmpty(),
        notes = JsonPick.text(raw, "notes", "note", "description", "desc").orEmpty(),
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

    // ------------------------------------------------------------------ ابزارها

    /** تبدیل ریال به تومان (مبالغ سرور به ریال هستند) */
    fun rialToToman(rials: Long?): Long = (rials ?: 0L) / RIALS_PER_TOMAN

    /** تبدیل تومان به ریال برای ارسال به سرور */
    fun tomanToRial(tomans: Long): Long = tomans * RIALS_PER_TOMAN

    /**
     * ساخت آدرس مطلق تصویر.
     * طبق کاتالوگ، imageUrl معمولاً مطلق است؛ اگر مسیر نسبی /uploads/... آمد،
     * به دامنهٔ وب‌سایت الصاق می‌شود و هرگز به localhost تبدیل نمی‌گردد.
     */
    fun absImageUrl(raw: String?): String {
        val value = raw?.trim().orEmpty()
        if (value.isBlank()) return ""
        if (value.startsWith("http://") || value.startsWith("https://")) return value
        return if (value.startsWith("/")) ApiConfig.WEB_BASE + value else ApiConfig.WEB_BASE + "/" + value
    }

    /**
     * فاز ۳: مشتق‌کردن آدرس thumb از imageUrl با همان قاعدهٔ سرور
     * (productThumbUrl): سرویس مدیا کنار هر large.webp یک small.webp (۴۰۰px)
     * می‌سازد. اگر الگو نخورد (URL خارجی/legacy) همان آدرس اصلی برمی‌گردد.
     */
    fun thumbFromImageUrl(imageUrl: String): String {
        if (imageUrl.isBlank()) return ""
        return if (imageUrl.endsWith("/large.webp")) {
            imageUrl.removeSuffix("/large.webp") + "/small.webp"
        } else imageUrl
    }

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

    /**
     * حذف محصول در payload موجودی می‌تواند روی خود ردیف (`deletedAt`/`isActive`)
     * یا روی relation محصول (`product.deletedAt`) باشد. همین سیاست را typed mapper
     * هم به‌کار می‌برد تا دو مسیر decode رفتار یکسانی داشته باشند.
     */
    private fun productDeletedAt(raw: JsonElement, now: Long): Long? {
        if (isDeleted(raw)) return now
        val obj = raw as? JsonObject ?: return null
        if (JsonPick.text(raw, "isActive")?.toBooleanStrictOrNull() == false) return now
        val nestedProduct = JsonPick.child(obj, "product") ?: return null
        return if (isDeleted(nestedProduct)) now else null
    }
}
