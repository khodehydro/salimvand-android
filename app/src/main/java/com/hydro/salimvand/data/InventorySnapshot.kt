package com.hydro.salimvand.data

/** فقط شناسه‌های pages دیده‌شده؛ کل پاسخ JSON در حافظه انباشته نمی‌شود. */
data class InventoryRowIds(
    val productIds: MutableSet<String> = mutableSetOf(),
    val itemIds: MutableSet<String> = mutableSetOf(),
    var rowCount: Int = 0,
    var complete: Boolean = false
) {
    fun add(other: InventoryRowIds) {
        productIds.addAll(other.productIds)
        itemIds.addAll(other.itemIds)
        rowCount += other.rowCount
        // complete فقط برای aggregate و پس از موفقیت همهٔ pages تنظیم می‌شود.
    }

    /** فقط پس از بازگشت موفق از همهٔ صفحات cursor صدا زده می‌شود. */
    fun markComplete() {
        complete = true
    }

    /**
     * یک پاسخ empty، ردیف بدون شناسه یا cursor ناقص نباید به soft-delete برسد.
     */
    fun canFinalizeSnapshot(): Boolean = complete && rowCount > 0 && productIds.isNotEmpty()

    /** فهرست نرم‌حذف؛ قبل از complete بودن snapshot همیشه خالی است. */
    fun missingProductIds(cachedProductIds: Collection<String>): List<String> =
        if (!canFinalizeSnapshot()) emptyList()
        else cachedProductIds.filterNot { it in productIds }
}
