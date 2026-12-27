package com.hydro.salimvand.data.remote

import com.hydro.salimvand.data.local.ProductEntity
import kotlinx.serialization.Serializable

/* ==========================================================================
   قرارداد جست‌وجوی هوشمند محصولات (docs/android-product-search-guide):
    - GET /mobile/products/search  → { ok, data: [MobileProduct…], meta }
    - GET /mobile/products/barcode/{barcode} → { ok, data: MobileProduct|null }
   بارکد ناشناخته خطا نیست و data:null با HTTP 200 برمی‌گردد.
   همهٔ فیلدها مقدار پیش‌فرض دارند و کلیدهای ناشناس نادیده گرفته می‌شوند؛
   مبالغ طبق قرارداد سرور «رشتهٔ عددی ریال» هستند و با toLongOrNull خوانده می‌شوند.
   ========================================================================== */

/** ردیف محصول در پاسخ جست‌وجوی موبایل (محصول‌محور، با اقلام و جای آن‌ها) */
@Serializable
data class MobileProduct(
    val id: String = "",
    val code: String = "",
    val slug: String = "",
    val name: String = "",
    val partNumber: String? = null,
    val status: String = "active",
    val category: MobileCategoryRef? = null,
    val brands: List<MobileBrandRef> = emptyList(),
    val compatibilities: List<MobileCompatibility> = emptyList(),
    val totalQuantity: Int = 0,
    /** in_stock | low_stock | out_of_stock | coming_soon | discontinued */
    val availability: String = "",
    /** ارزان‌ترین قیمت فروش قلم‌های فعال؛ رشتهٔ عددی ریال یا null */
    val price: String? = null,
    val wholesalePrice: String? = null,
    /** آخرین تغییر قیمت فروش (ISO-8601 UTC) یا null */
    val priceUpdatedAt: String? = null,
    val items: List<MobileInventoryItem> = emptyList(),
    /** اقلام منطبق با فیلترهای قلمی؛ items همچنان همهٔ اقلام فعال محصول است. */
    val matchedItems: List<MobileInventoryItem> = emptyList(),
    val images: List<MobileProductImage> = emptyList(),
    val updatedAt: String = "",
    /** امتیاز تطابق — فقط وقتی q ارسال شده باشد می‌آید */
    val score: Int? = null
)

@Serializable
data class MobileCategoryRef(val id: String = "", val name: String = "", val slug: String = "")

@Serializable
data class MobileBrandRef(val id: String = "", val name: String = "")

@Serializable
data class MobileVehicleMake(val name: String = "")

@Serializable
data class MobileVehicleModel(val name: String = "", val make: MobileVehicleMake? = null)

@Serializable
data class MobileVehicleTrim(val name: String = "")

@Serializable
data class MobileCompatibility(val model: MobileVehicleModel? = null, val trim: MobileVehicleTrim? = null)

/** قلم انبار داخل پاسخ محصول — برای itemId/بارکد/قیمت هر قلم */
@Serializable
data class MobileInventoryItem(
    val id: String = "",
    val barcode: String = "",
    val quantity: Int = 0,
    val minStock: Int? = null,
    val salePrice: String? = null,
    val purchasePrice: String? = null,
    val brandId: String? = null,
    val brand: MobileBrandRef? = null,
    /** فیلدهای additive جای قلم؛ سرور قدیمی آن‌ها را نمی‌فرستد. */
    val locationId: String? = null,
    val basketId: String? = null,
    val location: MobileLocationRef? = null,
    val basket: MobileLocationRef? = null
)

/** مرجع مکان/سبد/انبار که همراه قلم جست‌وجوی موبایل برمی‌گردد. */
@Serializable
data class MobileLocationRef(
    val id: String? = null,
    val code: String? = null,
    val name: String? = null,
    val type: String? = null,
    val parentId: String? = null
)

@Serializable
data class MobileProductImage(
    val id: String = "",
    val path: String = "",
    val alt: String? = null,
    val isPrimary: Boolean = false,
    /** URL مطلق آمادهٔ لودر تصویر */
    val imageUrl: String = "",
    /** نسخهٔ ۴۰۰px برای فهرست */
    val thumbUrl: String = ""
)

/** متا صفحه‌بندی جست‌وجو؛ توکن‌ها همان چیزی هستند که سرور از عبارت استخراج کرده */
@Serializable
data class MobileSearchMeta(
    val page: Int = 1,
    val pageSize: Int = 24,
    val total: Int = 0,
    val totalPages: Int = 1,
    val q: String = "",
    val tokens: List<String> = emptyList()
)

/** پاسخ خام لایهٔ شبکه، پیش از نگاشت به کش محلی */
data class MobileSearchResponse(
    val rows: List<MobileProduct>,
    val meta: MobileSearchMeta
)

/** نتیجهٔ یک صفحهٔ جست‌وجو پس از نگاشت به موجودیت کش محلی */
data class MobileSearchPage(
    val products: List<ProductEntity>,
    val page: Int,
    val pageSize: Int,
    val total: Int,
    val totalPages: Int
)
