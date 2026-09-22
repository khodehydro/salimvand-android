package com.hydro.salimvand.data

/**
 * منطق انتخاب قفسهٔ مقصد برای انتقال کالا.
 *
 * سرور برای `inventory.transfer` فقط «شناسهٔ UUID مکان» را می‌پذیرد
 * (`payload.locationId`)، و اگر شناسه معتبر نباشد خطای 400
 * «موقعیت انبار نامعتبر است» برمی‌گردد. پس مقصد باید از فهرست مکان‌های سرور
 * (GET /locations یا bootstrap) انتخاب شود، نه از قفسهٔ نمونهٔ داخل برنامه.
 */
object ShelfTargets {

    /**
     * آیا این مکان می‌تواند مقصد انتقال باشد؟
     * انبار (type = warehouse) مقصد نیست؛ در ردیف‌هایی که نوع خالی است
     * (دادهٔ قدیمی/نمونه) همان کد به‌عنوان قفسه پذیرفته می‌شود.
     */
    fun isShelf(location: Shelf): Boolean = location.isShelfLocation

    /** تبدیل مقدار انتخابی کاربر (کد، نام یا شناسه) به خود مکان */
    fun find(shelves: List<Shelf>, value: String?): Shelf? {
        if (value.isNullOrBlank()) return null
        return shelves.firstOrNull { shelf ->
            isShelf(shelf) && (shelf.code == value || shelf.name == value || shelf.id == value)
        }
    }

    /**
     * قفسهٔ مقصد معتبر برای انتقال؛ `null` یعنی انتقال ممکن نیست
     * (فهرست همگام نشده، یا مکان انتخابی شناسهٔ سرور ندارد).
     */
    fun resolve(shelves: List<Shelf>, destination: String?): Shelf? =
        find(shelves, destination)?.takeIf { it.id.isNotBlank() }

    /**
     * آیا این مکان همان قفسه‌ای است که کالا الان در آن قرار دارد؟
     * (مقدار فعلی می‌تواند کد، نام یا شناسهٔ قفسه باشد.)
     */
    fun matches(location: Shelf?, reference: String?): Boolean {
        if (location == null || reference.isNullOrBlank()) return false
        return location.code == reference || location.name == reference || location.id == reference
    }

    /** آیا فهرست قفسه‌ها از سرور آمده و قفسهٔ قابل انتخاب دارد؟ */
    fun hasSelectableShelves(shelves: List<Shelf>): Boolean =
        shelves.any { isShelf(it) && it.id.isNotBlank() }
}
