package com.hydro.salimvand.data.remote

import com.hydro.salimvand.data.ProductSort
import com.hydro.salimvand.data.StockFilter
import com.hydro.salimvand.util.normalizeDigits

/**
 * Snapshot کامل درخواست جست‌وجوی موبایل. page/pageSize خارج از این کلاس‌اند چون
 * برای ادامهٔ pagination فقط باید صفحه عوض شود و بقیهٔ فیلترها ثابت بمانند.
 *
 * قیمت‌ها در این کلاس ریال و به‌صورت رشته هستند؛ DTO و query string سرور هم
 * همان مقدار را بدون تبدیل floating-point می‌گیرند.
 */
data class MobileProductSearchCriteria(
    val query: String = "",
    val categoryId: String? = null,
    val brandId: String? = null,
    val locationId: String? = null,
    val stock: StockFilter = StockFilter.ALL,
    val nameQuery: String = "",
    val minPriceRial: String? = null,
    val maxPriceRial: String? = null,
    val sort: ProductSort? = null,
    val inStock: Boolean? = null,
    val status: String? = null
) {
    fun normalized(): MobileProductSearchCriteria = copy(
        query = query.normalizeDigits().trim().take(ApiConfig.MOBILE_SEARCH_QUERY_LIMIT),
        categoryId = categoryId?.trim()?.takeIf { it.isNotBlank() },
        brandId = brandId?.trim()?.takeIf { it.isNotBlank() },
        locationId = locationId?.trim()?.takeIf { it.isNotBlank() },
        nameQuery = nameQuery.normalizeDigits().trim()
            .take(ApiConfig.MOBILE_SEARCH_QUERY_LIMIT),
        minPriceRial = minPriceRial?.trim()?.takeIf { it.isNotBlank() },
        maxPriceRial = maxPriceRial?.trim()?.takeIf { it.isNotBlank() },
        status = status?.trim()?.takeIf { it.isNotBlank() }
    )
}

/** تبدیل‌های صریح قرارداد موبایل؛ اینجا هیچ عدد Double/Float استفاده نمی‌شود. */
object MobileProductSearchContract {

    private val SERVER_UUID = Regex(
        "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"
    )

    /** شناسه‌های کاتالوگ/مکان سرور UUID هستند؛ مقادیر demo/کش قدیمی ارسال نمی‌شوند. */
    fun isServerId(value: String?): Boolean = value != null && SERVER_UUID.matches(value)

    fun stockValue(filter: StockFilter): String = when (filter) {
        StockFilter.ALL -> "all"
        StockFilter.LOW -> "low"
        StockFilter.OUT -> "out"
    }

    fun sortValue(sort: ProductSort?): String? = when (sort) {
        null -> null
        ProductSort.NAME -> "name"
        ProductSort.STOCK -> "stock-desc"
        ProductSort.STOCK_ASC -> "stock-asc"
        ProductSort.PRICE -> "price-desc"
        ProductSort.PRICE_ASC -> "price-asc"
    }

    /**
     * ورودی دیالوگ تومان است و قرارداد سرور ریال. بیش از ۱۲ رقم ورودی معتبر
     * نیست و null برمی‌گردد؛ نتیجهٔ معتبر همچنان رشتهٔ عددی ریال است.
     */
    fun tomanToRial(value: String): String? {
        val digits = value.normalizeDigits().filter { it in '0'..'9' }
        if (digits.isEmpty() || digits.length > 12) return null
        val toman = digits.toLongOrNull() ?: return null
        return (toman * 10L).toString()
    }

    /** ساخت query params برای overload جدید ApiService؛ overload قدیمی بدون این params می‌ماند. */
    fun queryParams(
        criteria: MobileProductSearchCriteria,
        page: Int = 1,
        pageSize: Int = 24
    ): Map<String, String> {
        val c = criteria.normalized()
        return buildMap {
            if (c.query.isNotBlank()) put("q", c.query)
            put("page", page.coerceAtLeast(1).toString())
            put(
                "pageSize",
                pageSize.coerceIn(1, ApiConfig.MOBILE_SEARCH_PAGE_SIZE_LIMIT).toString()
            )
            if (c.inStock == true) put("inStock", "true")
            c.categoryId?.let { put("categoryId", it) }
            c.brandId?.let { put("brandId", it) }
            c.locationId?.let { put("locationId", it) }
            if (c.status != null) put("status", c.status)
            // stock=all صریح می‌ماند تا snapshot و total سرور بدون ابهام باشد.
            // sort فقط وقتی کاربر آن را در دیالوگ Apply کرده ارسال می‌شود؛ نبودن
            // آن یعنی حفظ relevance/newest-first پیش‌فرض سرور.
            put("stock", stockValue(c.stock))
            if (c.nameQuery.isNotBlank()) put("nameQuery", c.nameQuery)
            c.minPriceRial?.let { put("minPrice", it) }
            c.maxPriceRial?.let { put("maxPrice", it) }
            sortValue(c.sort)?.let { put("sort", it) }
        }
    }
}
