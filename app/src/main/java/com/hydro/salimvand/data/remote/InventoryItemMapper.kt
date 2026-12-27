package com.hydro.salimvand.data.remote

import com.hydro.salimvand.data.local.InventorySupplierEntity
import com.hydro.salimvand.data.local.ProductCachePreservation
import com.hydro.salimvand.data.local.ProductEntity
import com.hydro.salimvand.data.local.ProductLocalState
import com.hydro.salimvand.data.local.summarizeInventorySuppliers
import com.hydro.salimvand.util.Jalali
import kotlin.math.abs

/** Mapper مستقیم ردیف تایپ‌دار GET /inventory/items، بدون ساخت درخت JsonElement. */
object InventoryItemMapper {

    fun product(
        raw: InventoryItemRow,
        stockByProduct: Map<String, Int> = emptyMap(),
        itemByProduct: Map<String, String> = emptyMap(),
        locationNames: Map<String, String> = emptyMap(),
        now: Long
    ): ProductEntity {
        val nested = raw.product
        val id = raw.cacheProductId().orEmpty()
        val itemId = itemByProduct[id] ?: raw.cacheItemId().orEmpty()
        val stock = stockByProduct[id]
            ?: raw.quantity ?: raw.qty ?: raw.stock ?: 0
        val buyPrice = amount(raw.purchasePrice, raw.buyPrice)
        val sellPrice = amount(raw.salePrice, raw.sellPrice, raw.price)
        val priceUpdatedAtJalali = text(raw.priceUpdatedAtJalali, raw.salePriceUpdatedAtJalali)
            .orEmpty()
            .ifBlank { Jalali.fromIso(text(raw.priceUpdatedAt, raw.price_updated_at)) }
        val minStock = raw.minStock ?: raw.minimumStock ?: 0

        val locationId = text(
            raw.locationId, raw.location_id, raw.shelfId, raw.location?.id, raw.location?._id
        ).orEmpty()
        val shelfValue = text(
            raw.shelf,
            raw.location?.name, raw.location?.title, raw.location?.label, raw.location?.code,
            locationId
        )
        val shelf = locationNames[shelfValue]
            ?: locationNames[locationId]
            ?: shelfValue.orEmpty()
        val parent = raw.location?.parent
        val warehouse = text(
            raw.warehouse,
            parent?.name, parent?.title, parent?.label, parent?.code,
            parent?.parentId?.let { locationNames[it] }
        ).orEmpty()

        val basketId = text(raw.basketId, raw.basket_id, raw.basket?.id, raw.basket?._id).orEmpty()
        val basket = locationNames[basketId]
            ?: text(raw.basket?.name, raw.basket?.title, raw.basket?.label, raw.basket?.code)
            .orEmpty()
        val categoryId = text(
            raw.categoryId, raw.category_id,
            nested?.categoryId, nested?.category_id, nested?.category?.id, nested?.category?._id
        ).orEmpty()
        val brand = text(raw.brand?.name, raw.brand?.title, raw.brand?.label).orEmpty()
        val supplierId = text(raw.supplierId, raw.supplier_id, raw.supplier?.id, raw.supplier?._id).orEmpty()
        val supplierName = text(raw.supplier?.name, raw.supplier?.title, raw.supplier?.label).orEmpty()

        val name = text(raw.name, raw.title, raw.productName, nested?.name, nested?.title).orEmpty()
        val code = text(raw.code, raw.sku, nested?.code, nested?.sku).orEmpty()
        val partNumber = text(raw.partNumber, nested?.partNumber).orEmpty()
        val barcode = text(raw.barcode, raw.barCode).orEmpty()
        val directImage = text(
            raw.imageUrl, raw.image, nested?.imageUrl, nested?.image
        )
        val arrayImage = nested?.images?.firstNotNullOfOrNull { image ->
            text(image.path, image.url, image.src, image.image, image.thumbnail)
        }
        val imageUrl = EntityMapper.absImageUrl(directImage ?: arrayImage)
        val thumb = text(raw.thumbUrl, raw.thumb_url, nested?.thumbUrl, nested?.thumb_url)
        val thumbUrl = EntityMapper.absImageUrl(thumb).ifBlank {
            EntityMapper.thumbFromImageUrl(imageUrl)
        }
        val deletedAt = if (raw.isActive == false || !nested?.deletedAt.isNullOrBlank()) now else null

        return ProductEntity(
            id = id,
            name = name,
            code = code,
            partNumber = partNumber,
            barcode = barcode,
            categoryId = categoryId,
            brand = brand,
            supplierId = supplierId,
            supplierName = supplierName,
            shelf = shelf,
            warehouse = warehouse,
            basket = basket,
            basketId = basketId,
            buyPrice = buyPrice,
            sellPrice = sellPrice,
            priceUpdatedAtJalali = priceUpdatedAtJalali,
            stock = stock,
            minStock = minStock,
            unit = text(raw.unit, nested?.unit).orEmpty(),
            status = text(raw.status, nested?.status).orEmpty().ifBlank { "active" },
            itemId = itemId,
            locationId = locationId,
            imageUrl = imageUrl,
            thumbUrl = thumbUrl,
            description = text(raw.description, nested?.description).orEmpty(),
            updatedAt = now,
            deletedAt = deletedAt,
            isLocalDraft = false
        )
    }

    /**
     * supplier محصول از assignments جاری و state محلی حل می‌شود. payload واقعی
     * /inventory/items supplier ندارد؛ بنابراین خالی‌بودن آن به معنی حذف تأمین‌کننده نیست.
     */
    fun resolveSupplier(
        remote: ProductEntity,
        localState: ProductLocalState?,
        assignments: List<InventorySupplierEntity>,
        supplierNames: Map<String, String>
    ): Pair<String, String> {
        val cachedId = localState?.supplierId.orEmpty()
        val cachedName = localState?.supplierName.orEmpty()
        if (assignments.isNotEmpty() && remote.supplierId.isBlank()) {
            val summary = summarizeInventorySuppliers(assignments)
            return summary.supplierId to summary.supplierName.ifBlank {
                supplierNames[summary.supplierId].orEmpty()
            }
        }
        val supplierId = remote.supplierId.ifBlank { cachedId }
        val supplierName = remote.supplierName.ifBlank {
            supplierNames[supplierId].orEmpty().ifBlank {
                cachedName.takeIf { cachedId == supplierId }.orEmpty()
            }
        }
        return supplierId to supplierName
    }

    /** فقط حالت‌های محلی را به remote اضافه می‌کند؛ مقادیر authoritative سرور دست نمی‌خورند. */
    fun mergeCacheState(
        remote: ProductEntity,
        preservation: ProductCachePreservation?,
        localState: ProductLocalState?,
        supplier: Pair<String, String>
    ): ProductEntity = remote.copy(
        supplierId = supplier.first,
        supplierName = supplier.second,
        pendingImagePath = preservation?.pendingImagePath.orEmpty(),
        priceUpdatedAtJalali = remote.priceUpdatedAtJalali.ifBlank {
            preservation?.priceUpdatedAtJalali.orEmpty()
        },
        pendingOperationId = localState?.pendingOperationId ?: remote.pendingOperationId,
        unit = remote.unit.ifBlank { localState?.unit.orEmpty() }.ifBlank { "عدد" },
        isLocalDraft = localState?.isLocalDraft ?: remote.isLocalDraft
    )

    private fun text(vararg values: String?): String? =
        values.firstOrNull { !it.isNullOrBlank() }?.trim()

    /** مبالغ ریال‌اند؛ JsonPick هم ارقام فارسی و جداکننده را می‌پذیرد. */
    private fun amount(vararg values: String?): Long =
        values.firstNotNullOfOrNull { value -> JsonPick.toLong(value)?.let(::abs) } ?: 0L
}
