package com.hydro.salimvand.data

/**
 * قواعد یکتایی ردیف‌های سبد فاکتور.
 *
 * سرور برای هر ردیف فاکتور «شناسهٔ قلم موجودی» (`inventoryItemId`) می‌خواهد و
 * تکرار آن را رد می‌کند:
 *
 *     «قلم موجودی نمی‌تواند در چند ردیف تکرار شود»  (invoice.service.ts)
 *
 * اما یک قلم موجودی می‌تواند در اپ با **دو شناسهٔ محلی متفاوت** دیده شود:
 *  - از گزینه‌های فاکتور (`/invoices/options`): `id = "sale-<itemId>"`
 *  - از کاتالوگ/بوت‌استرپ (`/sync/bootstrap`, `/inventory/items`): `id = UUID محصول`
 *
 * پس یکتایی سبد باید بر پایهٔ «هویت قلم موجودی» باشد نه شناسهٔ محلی؛ وگرنه کالایی
 * که یک‌بار با اسکن (از گزینه‌های فاکتور) و یک‌بار با صوت (از کاتالوگ) اضافه شده،
 * دو ردیف یک‌عددی می‌سازد و هنگام صدور فاکتور خطای سرور می‌گیریم.
 */
object CartRules {

    /** پیشوند شناسهٔ کالاهایی که از گزینه‌های فاکتور آمده‌اند */
    const val SALE_PREFIX = "sale-"

    /**
     * کلیدهای هویتی یک کالا. اشتراک دست‌کم یک کلید یعنی «همان قلم موجودی».
     *
     * @param productId شناسهٔ محلی کالا (UUID محصول یا `sale-<itemId>`)
     * @param itemId شناسهٔ قلم موجودی سرور (اگر معلوم باشد)
     */
    fun keysOf(productId: String, itemId: String): Set<String> {
        val keys = mutableSetOf<String>()
        val id = productId.trim()
        if (id.isNotEmpty()) {
            keys += "p:$id"
            if (id.startsWith(SALE_PREFIX)) {
                val item = id.removePrefix(SALE_PREFIX)
                if (item.isNotEmpty()) keys += "i:$item"
            }
        }
        val item = itemId.trim()
        if (item.isNotEmpty()) {
            keys += "i:$item"
            // گزینه‌های فاکتور همین قلم را با این شناسه نشان می‌دهند
            keys += "p:$SALE_PREFIX$item"
        }
        return keys
    }

    /**
     * اندیس ردیفی از سبد که همین قلم موجودی است، یا `-1`.
     *
     * @param lines جفت‌های (شناسهٔ کالا، شناسهٔ قلم موجودی) به ترتیب سبد
     */
    fun mergeIndex(lines: List<Pair<String, String>>, productId: String, itemId: String): Int {
        val candidate = keysOf(productId, itemId)
        if (candidate.isEmpty()) return -1
        return lines.indexOfFirst { line ->
            keysOf(line.first, line.second).any { it in candidate }
        }
    }

    /**
     * شناسهٔ محلی‌ای که برای ردیف نگه داشته می‌شود: اگر ردیف فعلی شناسهٔ قلم
     * موجودی ندارد و کالای تازه دارد، همان (قابل ارسال به سرور) جایگزین می‌شود.
     */
    fun preferredProductId(
        currentId: String,
        currentItemId: String,
        incomingId: String,
        incomingItemId: String
    ): String = if (currentItemId.isBlank() && incomingItemId.isNotBlank()) incomingId else currentId

    /**
     * تور اطمینان پیش از ارسال: ردیف‌های تکراری (هم‌قلم) با جمع تعداد ادغام
     * می‌شوند تا حتی سبدی که از قبل تکراری است، در سرور خطا نگیرد.
     */
    fun mergeDuplicates(lines: List<CartLine>, itemIdOf: (String) -> String?): List<CartLine> {
        val merged = mutableListOf<CartLine>()
        lines.forEach { line ->
            val itemId = itemIdOf(line.productId).orEmpty()
            val index = mergeIndex(
                merged.map { it.productId to itemIdOf(it.productId).orEmpty() },
                line.productId,
                itemId
            )
            if (index < 0) {
                merged += line
            } else {
                val current = merged[index]
                merged[index] = current.copy(quantity = current.quantity + line.quantity)
            }
        }
        return merged
    }
}
