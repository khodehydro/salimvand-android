package com.hydro.salimvand.data.remote

import com.hydro.salimvand.util.normalizeDigits
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * سازنده‌های Payload برای Commandهای Sync.
 *
 * مبالغ دامین همیشه ریال‌اند و به‌صورت رشتهٔ دقیق فرستاده می‌شوند. OperationId
 * بیرون از این کلاس ساخته می‌شود و در retry هرگز تغییر نمی‌کند.
 */
object OperationPayloads {

    fun inventoryReceive(itemId: String, quantity: Int, reason: String?): JsonObject =
        buildJsonObject {
            put("itemId", itemId)
            put("quantity", quantity)
            if (!reason.isNullOrBlank()) put("reason", reason.trim())
        }

    /** مقدار adjust یک delta است و می‌تواند منفی باشد. */
    fun inventoryAdjust(itemId: String, quantity: Int, reason: String?): JsonObject =
        buildJsonObject {
            put("itemId", itemId)
            put("quantity", quantity)
            if (!reason.isNullOrBlank()) put("reason", reason.trim())
        }

    /**
     * انتقال به قفسه/مکان جدید. `basketId` اختیاری است و فقط وقتی فرستاده می‌شود
     * که کاربر سبد مقصد را انتخاب کرده باشد؛ سرور (قرارداد inventory-baskets)
     * سبد باید متعلق به همان قفسهٔ مقصد باشد و حذف فیلد یعنی «بدون سبد».
     * سرورهای قدیمی فیلد ناشناخته را با 400 رد می‌کنند (forbidNonWhitelisted)،
     * پس فقط در انتخابِ واقعیِ سبد — که خودش به سرور جدید نیاز دارد — ارسال می‌شود.
     */
    fun inventoryTransfer(itemId: String, locationId: String, basketId: String? = null): JsonObject =
        buildJsonObject {
            put("itemId", itemId)
            put("locationId", locationId)
            if (!basketId.isNullOrBlank()) put("basketId", basketId)
        }

    /**
     * ویرایش متادیتای یک قلم موجودی. قیمت فروش بر حسب ریال و به‌صورت رشتهٔ
     * دقیق ارسال می‌شود تا در صف آفلاین هیچ‌وقت دقت مبلغ از دست نرود.
     */
    fun inventoryUpdateMetadata(itemId: String, salePriceRial: Long): JsonObject =
        buildJsonObject {
            put("itemId", itemId)
            put("salePrice", salePriceRial.toString())
        }

    /**
     * تصویر جزو create نیست و بعد از applied شدن محصول آپلود می‌شود.
     *
     * از نسخهٔ جدید سرور (commit e65ee40) آرایهٔ `items` می‌پذیرد؛ هر عضو یک
     * قلم موجودی (برند/بارکد/قیمت/قفسه/موجودی) است و همه اتمیک در یک تراکنش
     * ساخته می‌شوند. اگر brandId تکراری باشد یا inventory و items همزمان
     * فرستاده شود سرور 400 می‌دهد. barcode خالی = تولید خودکار EAN-13.
     */
    fun productCreate(
        name: String,
        categoryId: String?,
        partNumber: String?,
        description: String?,
        status: String? = null,
        supplierId: String? = null,
        items: List<InventoryDraft> = emptyList()
    ): JsonObject = buildJsonObject {
        put("name", name.trim())
        if (!categoryId.isNullOrBlank()) put("categoryId", categoryId)
        if (!partNumber.isNullOrBlank()) put("partNumber", partNumber.trim())
        if (!description.isNullOrBlank()) put("description", description.trim())
        if (!status.isNullOrBlank()) put("status", status)
        if (!supplierId.isNullOrBlank()) put("supplierId", supplierId)
        if (items.isNotEmpty()) {
            putJsonArray("items") {
                items.forEach { inv ->
                    addJsonObject {
                        if (!inv.brandId.isNullOrBlank()) put("brandId", inv.brandId)
                        if (!inv.supplierId.isNullOrBlank()) put("supplierId", inv.supplierId)
                        if (!inv.barcode.isNullOrBlank()) {
                            val digits = inv.barcode.filter(Char::isDigit)
                            if (digits.length in 4..20) put("barcode", digits)
                        }
                        if (inv.purchasePrice != null && inv.purchasePrice > 0)
                            put("purchasePrice", inv.purchasePrice.toString())
                        if (inv.salePrice != null && inv.salePrice > 0)
                            put("salePrice", inv.salePrice.toString())
                        if (inv.minStock != null && inv.minStock >= 0)
                            put("minStock", inv.minStock)
                        if (!inv.locationId.isNullOrBlank()) put("locationId", inv.locationId)
                        // سبدِ زیر همان قفسه (قرارداد inventory-baskets)؛ فقط وقتی
                        // انتخاب شده باشد ارسال می‌شود تا سرور قدیمی 400 ندهد.
                        if (!inv.basketId.isNullOrBlank()) put("basketId", inv.basketId)
                        put("initialQuantity", inv.initialQuantity ?: 0)
                    }
                }
            }
        }
    }

    /** یک ردیف موجودی (برند/بارکد/قیمت/قفسه/سبد/موجودی) در آرایه items برای product.create. */
    data class InventoryDraft(
        val brandId: String? = null,
        val supplierId: String? = null,
        val barcode: String? = null,
        val purchasePrice: Long? = null,
        val salePrice: Long? = null,
        val minStock: Int? = null,
        val locationId: String? = null,
        val basketId: String? = null,
        val initialQuantity: Int? = 0
    )

    /** فیلدهایی که CatalogAdminService در `product.update` واقعاً persist می‌کند. */
    private val PRODUCT_UPDATE_KEYS = setOf("name", "description", "partNumber", "categoryId", "status")

    fun supportedCatalogProductFields(fields: Map<String, String>): Map<String, String> =
        fields.filterKeys { it in PRODUCT_UPDATE_KEYS }

    fun unsupportedInventoryProductFields(fields: Map<String, String>): Set<String> =
        fields.keys - PRODUCT_UPDATE_KEYS

    /**
     * ویرایش محصول، فقط با فیلدهای قابل‌ذخیره در Catalog.
     *
     * قیمت، بارکد، برند، حداقل موجودی و قفسه متعلق به InventoryItem هستند؛ ارسال
     * آن‌ها با product.update در Backend فعلی اثری ندارد. برای قلم موجودیِ موجود
     * باید از inventory.update_metadata استفاده شود؛ محصول تازه هنوز ابتدا نیاز
     * به ایجاد قلم موجودی و شناسهٔ itemId در سرور دارد.
     */
    fun productUpdate(productId: String, fields: Map<String, String>): JsonObject =
        buildJsonObject {
            put("productId", productId)
            supportedCatalogProductFields(fields)
                .forEach { (key, value) -> put(key, value.trim()) }
        }

    /**
     * items: سه‌تاییِ inventoryItemId، تعداد و قیمت واحد به ریال.
     * customerId اختیاری است و سرور فعلی نام/موبایل inline را نیز پشتیبانی می‌کند.
     * customerAddress یک snapshot آدرس روی همین فاکتور است؛ تغییرش پروفایل مشتری
     * موجود را overwrite نمی‌کند.
     */
    fun invoiceCreate(
        items: List<Triple<String, Int, Long>>,
        customerId: String?,
        notes: String?,
        customerName: String? = null,
        customerMobile: String? = null,
        customerAddress: String? = null,
        discountRial: Long = 0L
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
            if (!customerName.isNullOrBlank()) put("customerName", customerName.trim())
            if (!customerMobile.isNullOrBlank()) put("customerMobile", customerMobile.normalizeDigits().trim())
            if (!customerAddress.isNullOrBlank()) put("customerAddress", customerAddress.trim())
            if (!notes.isNullOrBlank()) put("notes", notes.trim())
            // مبلغ تخفیف کل فاکتور به ریال؛ سرور خودش آن را در محدودهٔ [0, subtotal]
            // کلیپ می‌کند و امنیت را رعایت می‌کند. مقدار صفر معادل «بدون تخفیف» است.
            if (discountRial > 0L) put("discount", discountRial.toString())
        }
    }

    /**
     * method یکی از cash | card | transfer | credit است. برای روش غیرچکی checks
     * فرستاده نمی‌شود؛ برای credit فقط پس از validateChecks باید این سازنده صدا زده شود.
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
            if (!notes.isNullOrBlank()) put("notes", notes.trim())
            if (method == "credit" && !checks.isNullOrEmpty()) {
                put("checks", JsonArray(checks.map { it.toJson() }))
            }
        }

    /**
     * اعتبارسنجی چک‌های پرداخت اعتباری پیش از صف‌شدن.
     * تاریخ Gregorian و ASCII با قالب YYYY-MM-DD است؛ ارقام فارسی/عربی ورودی
     * ابتدا به ASCII نرمال می‌شوند تا همان مقداری باشد که Backend اعتبارسنجی می‌کند.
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

    /** تاریخ را برای ارسال و مقایسه با API به رقم ASCII تبدیل می‌کند. */
    fun normalizedDueDate(value: String): String = value.normalizeDigits().trim()

    /** بررسی ساختاری تاریخ Gregorian با قالب YYYY-MM-DD. */
    fun isValidDueDate(value: String): Boolean {
        val text = normalizedDueDate(value)
        if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(text)) return false
        return runCatching { java.time.LocalDate.parse(text) }.isSuccess
    }

    /** تاریخ امروز تهران در قالب ISO/ASCII؛ وابسته به Locale دستگاه نیست. */
    fun todayTehran(): String =
        java.time.LocalDate.now(java.time.ZoneId.of("Asia/Tehran")).toString()

    /** آیا تاریخ سررسید قبل از امروز تهران است؟ */
    fun isPastDueDate(value: String): Boolean {
        val normalized = normalizedDueDate(value)
        if (!isValidDueDate(normalized)) return false
        return normalized < todayTehran()
    }

    /**
     * ایجاد مشتری هنگام صدور فاکتور. فاکتور همچنان نام/موبایل inline دارد، پس
     * برای صدور آن منتظر applied شدن customer.create نمی‌ماند.
     *
     * آدرس/notes در payload صف آفلاین هم می‌آیند و توسط Backend در profile مشتری
     * ذخیره می‌شوند (خالی = پاک، حذف فیلد = بدون تغییر).
     */
    fun customerCreate(
        name: String,
        mobile: String?,
        address: String? = null,
        notes: String? = null
    ): JsonObject =
        buildJsonObject {
            put("name", name.trim())
            if (!mobile.isNullOrBlank()) put("mobile", mobile.normalizeDigits().trim())
            if (address != null) put("address", address.trim())
            if (notes != null) put("notes", notes.trim())
        }
}

/** یک برگ چک برای invoice.pay با method=credit. مبلغ ریال است. */
data class PayCheck(
    val checkNumber: String = "",
    val bank: String = "",
    val branch: String = "",
    val amountRial: Long = 0L,
    val dueDate: String = ""
) {
    fun toJson(): JsonObject = buildJsonObject {
        if (checkNumber.isNotBlank()) put("checkNumber", checkNumber.trim())
        if (bank.isNotBlank()) put("bank", bank.trim())
        if (branch.isNotBlank()) put("branch", branch.trim())
        put("amount", amountRial.toString())
        put("dueDate", OperationPayloads.normalizedDueDate(dueDate))
    }
}
