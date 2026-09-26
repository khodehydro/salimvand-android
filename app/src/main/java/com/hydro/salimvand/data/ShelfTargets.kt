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
     * هر مکان جز انبار (warehouse) — یعنی قفسه، راهرو، طبقه و جعبه. ردیف بدون
     * کد/نام هم رد نمی‌شود؛ کاربر آن را با شناسه‌اش انتخاب می‌کند.
     */
    fun isShelf(location: Shelf): Boolean = location.isTransferTarget

    /** تبدیل مقدار انتخابی کاربر (کد، نام یا شناسه) به خود مکان */
    fun find(shelves: List<Shelf>, value: String?): Shelf? {
        if (value.isNullOrBlank()) return null
        return shelves.firstOrNull { shelf ->
            isShelf(shelf) &&
                (shelf.key == value || shelf.code == value || shelf.name == value || shelf.id == value)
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

    // ---------------------------------------------------------------- سبدها

    /**
     * سبدهای یک قفسه (درخت سه‌سطحی انبار › قفسه › سبد). سبد فقط زیرِ همان
     * قفسه قابل انتخاب است — سرور «سبد انتخاب‌شده متعلق به این قفسه نیست» می‌گوید.
     */
    fun basketsOf(shelves: List<Shelf>, shelfId: String?): List<Shelf> =
        if (shelfId.isNullOrBlank()) emptyList()
        else shelves
            .filter { it.isBasket && it.parentId == shelfId }
            .sortedBy { it.key.lowercase() }

    /**
     * اعتبارسنجی سبد مقصد: باید سبد باشد و والدش همان قفسهٔ انتخابی باشد.
     * `null` برگردانده یعنی انتخاب نامعتبر است (نِه سبد است، نه متعلق به قفسه).
     */
    fun resolveBasket(shelves: List<Shelf>, basketId: String?, within: Shelf?): Shelf? {
        if (basketId.isNullOrBlank() || within == null) return null
        return shelves.firstOrNull { it.isBasket && it.id == basketId && it.parentId == within.id }
    }

    /**
     * آیا سبد انتخابی همان سبد فعلیِ کالاست؟ برای کش‌های قدیمی که فقط برچسب
     * دارند (basketId خالی)، برچسب نمایشی هم مقایسه می‌شود.
     */
    fun sameBasket(currentId: String, currentLabel: String, target: Shelf?): Boolean {
        if (target == null) return currentId.isBlank() && currentLabel.isBlank()
        if (currentId.isNotBlank()) return currentId == target.id
        if (currentLabel.isNotBlank()) return shortLabel(target) == currentLabel || target.key == currentLabel
        return false
    }

    /**
     * برچسب کامل مکان برای فهرست‌های انتخاب (مثل فرم ایجاد محصول):
     * «نام (کد)» و اگر یکی خالی بود همان یکی.
     *
     * ردیف‌هایی که در سرور نه کد دارند نه نام (دادهٔ ناقص؛ معمولاً واردشده با
     * اسکریپت/ایمپورت قدیمی) با نوع و چند رقم شناسه برچسب می‌گیرند تا کاربر
     * بتواند تشخیص دهد و «خانهٔ خالی» نبیند.
     */
    fun label(location: Shelf): String {
        val name = location.name.trim()
        val code = location.code.trim()
        return when {
            name.isNotBlank() && code.isNotBlank() && name != code -> "$name ($code)"
            name.isNotBlank() -> name
            code.isNotBlank() -> code
            else -> "بدون نام — ${location.typeLabel} ${shortId(location)}"
        }
    }

    /** برچسب کوتاه برای chipها (بدون کد در پرانتز) */
    fun shortLabel(location: Shelf): String {
        val name = location.name.trim()
        val code = location.code.trim()
        return when {
            name.isNotBlank() -> name
            code.isNotBlank() -> code
            else -> "بدون نام ${shortId(location)}"
        }
    }

    /** چهار رقم اول شناسه برای تشخیص ردیف‌های بی‌برچسب */
    private fun shortId(location: Shelf): String =
        location.id.filter { it.isLetterOrDigit() }.takeLast(4).ifBlank { "؟" }

    /** آیا فهرست مکان‌ها از سرور آمده و مکان قابل انتخاب (با شناسه) دارد؟ */
    fun hasSelectableShelves(shelves: List<Shelf>): Boolean =
        shelves.any { isShelf(it) && it.id.isNotBlank() }
}
