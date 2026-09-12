package com.hydro.salimvand.data.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import com.hydro.salimvand.util.normalizeDigits

/**
 * سازنده‌های Payload برای هر نوع عملیات (قرارداد بک‌اند 5d71ef4).
 *
 * قرارداد پول: مبالغ دامین «ریال»‌اند و همان‌طور (رشتهٔ ریالی) ارسال می‌شوند.
 * استثنا: ورودی‌های متنی کاربر (تومان) که در productUpdate/ادغام، همان‌جا به ریال می‌روند.
 *
 * هر Command یک Payload مشخص دارد؛ OperationId جداگانه و ثابت تولید می‌شود
 * و اینجا فقط بدنهٔ عملیات ساخته می‌شود.
 */
object OperationPayloads {

    fun inventoryReceive(itemId: String, quantity: Int, reason: String?): JsonObject =
        buildJsonObject {
            put("itemId", itemId)
            put("quantity", quantity)
            if (!reason.isNullOrBlank()) put("reason", reason)
        }

    /** مقدار می‌تواند منفی باشد (اصلاح کاهشی) */
    fun inventoryAdjust(itemId: String, quantity: Int, reason: String?): JsonObject =
        buildJsonObject {
            put("itemId", itemId)
            put("quantity", quantity)
            if (!reason.isNullOrBlank()) put("reason", reason)
        }

    fun inventoryTransfer(itemId: String, locationId: String): JsonObject =
        buildJsonObject {
            put("itemId", itemId)
            put("locationId", locationId)
        }

    /**
     * قیمت‌ها ورودی «ریال» می‌گیرند (از دامین) و همان‌طور رشته‌ای ارسال می‌شوند.
     * تصویر جزو create نیست و جداگانه آپلود می‌شود (قرارداد 5d71ef4 §۷).
     */
    fun productCreate(
        name: String,
        categoryId: String?,
        partNumber: String?,
        barcode: String?,
        buyPriceRial: Long?,
        sellPriceRial: Long?,
        initialStock: Int?,
        locationId: String?,
        minStock: Int?,
        description: String?,
        status: String? = null
    ): JsonObject = buildJsonObject {
        put("name", name)
        if (!categoryId.isNullOrBlank()) put("categoryId", categoryId)
        if (!partNumber.isNullOrBlank()) put("partNumber", partNumber)
        if (!barcode.isNullOrBlank()) put("barcode", barcode)
        if (buyPriceRial != null) put("buyPrice", buyPriceRial.toString())
        if (sellPriceRial != null) put("sellPrice", sellPriceRial.toString())
        if (initialStock != null) put("initialStock", initialStock)
        if (!locationId.isNullOrBlank()) put("locationId", locationId)
        if (minStock != null) put("minStock", minStock)
        if (!description.isNullOrBlank()) put("description", description)
        if (!status.isNullOrBlank()) put("status", status)
    }

    private val PRICE_KEYS = setOf("buyPrice", "purchasePrice", "sellPrice", "salePrice", "price")

    /**
     * ویرایش محصول: فقط فیلدهای تغییریافته.
     * قیمت‌ها در رابط تومان‌اند (حتی با ارقام فارسی) و به ریالِ رشته‌ای تبدیل می‌شوند.
     */
    fun productUpdate(productId: String, fields: Map<String, String>): JsonObject =
        buildJsonObject {
            put("productId", productId)
            fields.forEach { (key, value) ->
                if (key in PRICE_KEYS) {
                    val toman = value.normalizeDigits().filter(Char::isDigit).toLongOrNull()
                    if (toman != null) put(key, EntityMapper.tomanToRial(toman).toString())
                    else put(key, value)
                } else {
                    put(key, value)
                }
            }
        }

    /**
     * items: سه‌تایی (شناسهٔ آیتم موجودی، تعداد، قیمت واحد به «ریال» از سبد).
     * قرارداد رسمی: {items, customerName, customerMobile, notes}.
     * customerId فقط وقتی فرستاده می‌شود که مشتری واقعاً از سرور انتخاب شده باشد
     * (اگر سرور فیلد اضافه را نپذیرد، باید حذف شود — انحراف فرضی).
     */
    fun invoiceCreate(
        items: List<Triple<String, Int, Long>>,
        customerId: String?,
        notes: String?,
        customerName: String? = null,
        customerMobile: String? = null
    ): JsonObject {
        val itemsArray = JsonArray(
            items.map { (itemId, quantity, unitPriceRial) ->
                buildJsonObject {
                    put("inventoryItemId", itemId)
                    put("quantity", quantity)
                    put("unitPrice", unitPriceRial.toString())
                }
            }
        )
        return buildJsonObject {
            put("items", itemsArray)
            if (!customerId.isNullOrBlank()) put("customerId", customerId)
            if (!customerName.isNullOrBlank()) put("customerName", customerName)
            if (!customerMobile.isNullOrBlank()) put("customerMobile", customerMobile)
            if (!notes.isNullOrBlank()) put("notes", notes)
        }
    }

    /**
     * method یکی از: cash | card | transfer | credit — مبلغ ورودی «ریال» است.
     * قرارداد: روش credit به checks (اطلاعات چک) نیاز دارد.
     */
    fun invoicePay(
        invoiceId: String,
        amountRial: Long,
        method: String,
        notes: String? = null,
        checks: String? = null
    ): JsonObject =
        buildJsonObject {
            put("invoiceId", invoiceId)
            put("amount", amountRial.toString())
            put("method", method)
            if (!notes.isNullOrBlank()) put("notes", notes)
            if (!checks.isNullOrBlank()) put("checks", checks)
        }

    /**
     * ایجاد مشتری (کاتالوگ رسمی): هنگام صدور فاکتور برای مشتری جدید، «قبل» از
     * invoice.create در صف می‌رود (FIFO)؛ فاکتور همچنان نام/موبایل را inline دارد
     * پس طبق قرارداد منتظر applied شدن مشتری نمی‌ماند.
     */
    fun customerCreate(name: String, mobile: String?, notes: String? = null): JsonObject =
        buildJsonObject {
            put("name", name)
            if (!mobile.isNullOrBlank()) put("mobile", mobile)
            if (!notes.isNullOrBlank()) put("notes", notes)
        }
}
