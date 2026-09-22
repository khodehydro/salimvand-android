package com.hydro.salimvand.data.barcode

/**
 * قواعد افزودن اسکن به فاکتور — منطق خالص و تست‌پذیر.
 *
 * رفتار دستگاه بارکدخوان فروشگاه: هر اسکن یک عدد اضافه می‌کند؛ اگر همان کالا قبلاً
 * در فاکتور باشد، تعداد همان ردیف بیشتر می‌شود (ردیف تکراری ساخته نمی‌شود). سقف
 * تعداد، موجودی انبار است.
 */
object BarcodeCartRules {

    sealed interface Outcome {
        /** کالا تازه به فاکتور اضافه شد */
        data class Added(val quantity: Int) : Outcome

        /** کالا در فاکتور بود و تعدادش یکی بیشتر شد */
        data class Incremented(val quantity: Int) : Outcome

        /** سقف موجودی پر است؛ تعداد تغییر نکرد */
        data class StockLimit(val quantity: Int) : Outcome

        /** کالا ناموجود است؛ چیزی اضافه نشد */
        object OutOfStock : Outcome
    }

    /**
     * @param existingQuantity تعداد فعلی همان کالا در فاکتور؛ null یعنی در فاکتور نیست
     * @param stock موجودی انبار (از کاتالوگ/گزینه‌های فاکتور)
     */
    fun apply(existingQuantity: Int?, stock: Int): Outcome {
        if (stock <= 0) return Outcome.OutOfStock
        if (existingQuantity == null || existingQuantity <= 0) return Outcome.Added(1)
        if (existingQuantity >= stock) return Outcome.StockLimit(existingQuantity)
        return Outcome.Incremented(existingQuantity + 1)
    }
}
