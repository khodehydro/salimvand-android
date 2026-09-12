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
     * قرارداد: method=credit به checks نیاز دارد؛ برای روش‌های غیرچکی checks
     * ارسال نمی‌شود (حتی اگر داده شده باشد).
     */
    fun invoicePay(
        invoiceId: String,
        amountRial: Long,
        method: String,
        notes: String? = null,
        checks: List<PayCheck>? = null
    ): JsonObject =
        buildJsonObject {
            put("invoiceId", invoiceId)
            put("amount", amountRial.toString())
            put("method", method)
            if (!notes.isNullOrBlank()) put("notes", notes)
            if (method == "credit" && !checks.isNullOrEmpty()) {
                put("checks", JsonArray(checks.map { it.toJson() }))
            }
        }

    /**
     * اعتبارسنجی چک‌های پرداخت اعتباری — null یعنی معتبر، وگرنه متن خطای فارسی.
     * قرارداد: حداقل یک چک، مبلغ هر چک مثبت، dueDate همه الزامی (YYYY-MM-DD)،
     * تاریخ سررسید نباید گذشته باشد (امروز یا آینده به تاریخ ایران)،
     * و جمع مبالغ دقیقاً برابر مبلغ پرداخت.
     */
    fun validateChecks(checks: List<PayCheck>, totalRial: Long): String? {
        if (checks.isEmpty()) return "برای پرداخت اعتباری، ثبت حداقل یک چک الزامی است."
        checks.forEachIndexed { index, check ->
            if (check.amountRial <= 0L) return "مبلغ چک ${index + 1} باید بزرگ‌تر از صفر باشد."
            if (!isValidDueDate(check.dueDate)) return "تاریخ سررسید چک ${index + 1} معتبر نیست (YYYY-MM-DD)."
            if (isPastDueDate(check.dueDate)) return "تاریخ سررسید چک نمی‌تواند گذشته باشد."
        }
        if (checks.sumOf { it.amountRial } != totalRial) {
            return "جمع مبالغ چک‌ها باید دقیقاً برابر مبلغ پرداخت باشد."
        }
        return null
    }

    /** بررسی ساختاری تاریخ YYYY-MM-DD (فقط قالب؛ اعتبارسنجی تقویمی با سرور است) */
    fun isValidDueDate(value: String): Boolean {
        val text = value.trim()
        if (text.length != 10 || text[4] != '-' || text[7] != '-') return false
        return text.filterIndexed { i, _ -> i != 4 && i != 7 }.all { it.isDigit() }
    }

    /** تاریخ امروز ایران (Asia/Tehran) به قالب YYYY-MM-DD — برای مقایسهٔ سررسید چک */
    fun todayTehran(): String {
        val zone = java.util.TimeZone.getTimeZone("Asia/Tehran")
        val calendar = java.util.Calendar.getInstance(zone)
        return "%04d-%02d-%02d".format(
            calendar.get(java.util.Calendar.YEAR),
            calendar.get(java.util.Calendar.MONTH) + 1,
            calendar.get(java.util.Calendar.DAY_OF_MONTH)
        )
    }

    /** آیا تاریخ سررسید قبل از امروز ایران است؟ (فرمت نامعتبر false می‌دهد) */
    fun isPastDueDate(value: String): Boolean {
        if (!isValidDueDate(value)) return false
        return value.trim() < todayTehran()
    }
}

/**
 * یک برگ چک برای پرداخت اعتباری (invoice.pay با method=credit).
 * مبلغ «ریال»؛ تاریخ سررسید Gregorian با فرمت YYYY-MM-DD.
 */
data class PayCheck(
    val checkNumber: String = "",
    val bank: String = "",
    val branch: String = "",
    val amountRial: Long = 0L,
    val dueDate: String = ""
) {
    fun toJson(): JsonObject = buildJsonObject {
        if (checkNumber.isNotBlank()) put("checkNumber", checkNumber)
        if (bank.isNotBlank()) put("bank", bank)
        if (branch.isNotBlank()) put("branch", branch)
        put("amount", amountRial.toString())
        put("dueDate", dueDate)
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
