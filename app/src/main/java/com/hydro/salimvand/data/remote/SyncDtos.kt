package com.hydro.salimvand.data.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/* ==========================================================================
   مدل‌های انتقال داده با سرور
   نکتهٔ مهم: همهٔ فیلدها مقدار پیش‌فرض دارند و در هنگام خواندن، کلیدهای
   ناشناس نادیده گرفته می‌شوند؛ بنابراین اگر سرور فیلدی را اضافه یا حذف کند،
   برنامه نمی‌شکند. برای فیلدهایی که نوعشان قطعی نیست (مثلاً قیمت که ممکن است
   رشته یا عدد باشد) از JsonElement استفاده شده است.
   ========================================================================== */

private fun JsonElement?.asText(): String? = (this as? JsonPrimitive)?.content

fun JsonElement?.asLongOrNull(): Long? {
    val text = asText() ?: return null
    return text.toLongOrNull() ?: text.toDoubleOrNull()?.toLong()
}

fun JsonElement?.asIntOrNull(): Int? = asLongOrNull()?.toInt()

/** گرهٔ «data» را از پوشش استاندارد پاسخ استخراج می‌کند (در نبود آن، خود گره برگردانده می‌شود) */
fun dataNode(element: JsonElement): JsonElement =
    if (element is JsonObject && element["data"] != null && element["data"] !is JsonNull) {
        element["data"]!!
    } else element

// ---------- ثبت دستگاه ----------

@Serializable
data class DeviceRequest(val deviceId: String, val name: String)

// ---------- احراز هویت ----------

@Serializable
data class LoginRequest(val username: String, val password: String)

@Serializable
data class RefreshRequest(val refreshToken: String)

@Serializable
data class AuthTokens(
    val accessToken: String? = null,
    val access_token: String? = null,
    val token: String? = null,
    val refreshToken: String? = null,
    val refresh_token: String? = null,
    val user: JsonElement? = null
) {
    /** نام فیلدها در پیاده‌سازی‌های مختلف فرق می‌کند؛ همهٔ حالت‌های رایج پوشش داده می‌شود */
    val access: String? get() = accessToken ?: access_token ?: token
    val refresh: String? get() = refreshToken ?: refresh_token

    /** نام نمایشی کاربر از آبجکت user (برای نمایش «واردشده به‌عنوان …») */
    val userName: String?
        get() = (user as? JsonObject)?.let { obj ->
            (obj["name"] as? JsonPrimitive)?.content
                ?: (obj["username"] as? JsonPrimitive)?.content
        }
}

/** پاسخ GET /auth/me — پروفایل و نقش کاربر واردشده */
@Serializable
data class UserDto(
    val id: String = "",
    val username: String = "",
    val name: String = "",
    val role: String = ""
) {
    val displayName: String get() = name.ifBlank { username }
}

// ---------- پوشش استاندارد پاسخ ----------

/** envelope مشترک سرور؛ data می‌تواند object یا array باشد. */
@Serializable
data class ApiEnvelope<T>(
    val ok: Boolean = true,
    val data: T? = null,
    val hasMore: Boolean = false,
    val nextCursor: String? = null
)

// ---------- بوت‌استرپ ----------

@Serializable
data class BootstrapData(
    val deviceId: String? = null,
    val categories: List<JsonElement> = emptyList(),
    val brands: List<JsonElement> = emptyList(),
    /** در سرورهای جدید از Bootstrap می‌آید؛ null یعنی پاسخ قدیمی و empty یعنی فهرست خالی. */
    val suppliers: List<JsonElement>? = null,
    val locations: List<JsonElement> = emptyList(),
    val products: List<JsonElement> = emptyList(),
    val inventory: List<JsonElement> = emptyList(),
    val customers: List<JsonElement> = emptyList(),
    val cursor: String = "0"
)

@Serializable
data class CategoryCreateRequest(
    val name: String,
    val code: String,
    val parentId: String? = null,
    val sort: Int? = null
)

@Serializable
data class BrandCreateRequest(val name: String)

@Serializable
data class SupplierCreateRequest(
    val name: String,
    val mobile: String? = null,
    val phone: String? = null
)

@Serializable
data class CategoryDto(
    val id: String = "",
    val name: String = "",
    val icon: String? = null,
    val updatedAt: String? = null,
    val deletedAt: String? = null,
    val code: String? = null,
    val parentId: String? = null,
    val sort: Int? = null
)

@Serializable
data class BrandDto(
    val id: String = "",
    val name: String = "",
    val updatedAt: String? = null,
    val deletedAt: String? = null
)

@Serializable
data class LocationDto(
    val id: String = "",
    val name: String = "",
    val code: String? = null,
    val updatedAt: String? = null,
    val deletedAt: String? = null
)

@Serializable
data class CustomerDto(
    val id: String = "",
    val name: String = "",
    val phone: String? = null,
    val mobile: String? = null,
    val address: String? = null,
    val notes: String? = null,
    val balance: Long? = null,
    val isActive: Boolean? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val deletedAt: String? = null
) {
    /** یکسان‌سازی نام فیلد شماره تماس (bootstrap از phone، picker/pull از mobile استفاده می‌کنند). */
    val phoneValue: String? get() = phone ?: mobile
}

@Serializable
data class ProductDto(
    val id: String = "",
    val name: String = "",
    val code: String? = null,
    val barcode: String? = null,
    val partNumber: String? = null,
    val categoryId: String? = null,
    val brandId: String? = null,
    val brand: String? = null,
    val supplierId: String? = null,
    val locationId: String? = null,
    val shelfId: String? = null,
    val stock: JsonElement? = null,
    val quantity: JsonElement? = null,
    val minStock: JsonElement? = null,
    val buyPrice: JsonElement? = null,
    val sellPrice: JsonElement? = null,
    val price: JsonElement? = null,
    val imageUrl: String? = null,
    val image: String? = null,
    /** فاز ۳ (سرور da76fb2): نسخهٔ ۴۰۰px تصویر برای فهرست/گرید؛ null = بدون تصویر */
    val thumbUrl: String? = null,
    val unit: String? = null,
    val status: String? = null,
    val updatedAt: String? = null,
    val deletedAt: String? = null
)

@Serializable
data class InventoryDto(
    val id: String = "",
    val productId: String? = null,
    val itemId: String? = null,
    val locationId: String? = null,
    /** سبدِ زیر قفسهٔ این قلم (null یعنی روی خود قفسه) — قرارداد inventory-baskets */
    val basketId: String? = null,
    val supplierId: String? = null,
    val quantity: JsonElement? = null,
    val updatedAt: String? = null,
    val deletedAt: String? = null
)

// ---------- Pull ----------

@Serializable
data class PullData(
    val changes: List<ChangeDto> = emptyList(),
    val cursor: String = "0",
    val hasMore: Boolean = false
)

@Serializable
data class ChangeDto(
    val revision: String? = null,
    val entityType: String = "",
    val entityId: String = "",
    val action: String = "",
    val payload: JsonElement? = null,
    val operationId: String? = null,
    val createdAt: String? = null
)

/**
 * پاسخ GET /invoices/options: اقلام قابل فروش در data (آرایه) + مشخصات
 * فروشگاه در سطح اصلی پاسخ (بیرون از data): storeAddress/storePhone/storeLogoUrl
 */
data class InvoiceOptions(
    val items: List<JsonObject>,
    val storeAddress: String = "",
    val storePhone: String = "",
    val storeLogoUrl: String = ""
)

/** نتیجهٔ ارسال اعلان محصول برای یکی از کانال‌های تلگرام یا بله. */
@Serializable
data class PublishChannelResult(
    val ok: Boolean = false,
    val skipped: Boolean = false,
    val reason: String? = null
)

/** پاسخ POST /products/{id}/publish مطابق پنل سایت. */
@Serializable
data class ProductPublishResult(
    val caption: String = "",
    val telegram: PublishChannelResult = PublishChannelResult(),
    val bale: PublishChannelResult = PublishChannelResult()
) {
    fun summary(productName: String): String {
        fun label(channelName: String, channel: PublishChannelResult): String = when {
            channel.skipped -> "$channelName: پیکربندی نشده"
            channel.ok -> "$channelName: ارسال شد ✓"
            else -> "$channelName: خطا — ${channel.reason?.takeIf { it.isNotBlank() } ?: "دلیل نامشخص"}"
        }
        return "انتشار «$productName» — ${label("تلگرام", telegram)} · ${label("بله", bale)}"
    }
}

/** درخواست آنلاین مرجوعی یک ردیف فاکتور (قرارداد POST /invoices/:id/returns). */
@Serializable
data class ReturnInvoiceItemRequest(
    val invoiceItemId: String,
    val quantity: Int,
    val reason: String,
    val restock: Boolean
)

// ---------- عملیات ----------

@Serializable
data class OperationRequest(
    val operationId: String,
    val deviceId: String,
    val type: String,
    val payload: JsonObject
)

@Serializable
data class OperationAck(
    val operationId: String? = null,
    val status: String? = null,
    val serverId: String? = null,
    val result: JsonElement? = null,
    val conflictId: String? = null,
    /** اگر true باشد یعنی همین operationId قبلاً اعمال شده (تکرار امن) */
    val duplicate: Boolean = false,
    /** پیام خطای سرور در صورت failed/rejected/error */
    val error: String? = null,
    /**
     * فاز ۲ بهینه‌سازی (سرور 3fef116): ack غنی‌شده — تغییراتی که همین عملیات
     * منتشر کرده، دقیقاً به شکل GET /sync/pull. با اعمال این‌ها روی کش، دیگر
     * pull یا refetch کامل بعد از هر عملیات لازم نیست.
     */
    val changes: List<ChangeDto> = emptyList(),
    /** آخرین revision منتشرشده توسط این عملیات؛ فقط بعد از اعمال موفق changes ذخیره شود */
    val cursor: String? = null
)

@Serializable
data class StatusRequest(val operationIds: List<String>)

/**
 * فاز ۳ (سرور da76fb2): تخلیهٔ صف در یک رفت‌وبرگشت.
 * POST /sync/operations/batch — حداکثر ۵۰ عملیات، ترتیب حفظ می‌شود و هر آیتم
 * همان ack تک‌عملیاتی (شامل changes/cursor فاز ۲) را در results می‌گیرد.
 */
@Serializable
data class BatchOperationsRequest(val operations: List<OperationRequest>)

@Serializable
data class BatchOperationsResponse(val results: List<OperationAck> = emptyList())

@Serializable
data class OperationStatusDto(
    val operationId: String = "",
    val status: String? = null,
    val result: JsonElement? = null,
    val error: String? = null
)

// ---------- تضادها ----------

@Serializable
data class ConflictDto(
    val id: String = "",
    val operationId: String? = null,
    val type: String? = null,
    val code: String? = null,
    val payload: JsonElement? = null,
    val serverState: JsonElement? = null,
    val status: String? = null,
    val createdAt: String? = null
)

@Serializable
data class ResolveRequest(val decision: String, val reason: String? = null)

// ---------- بازیابی ----------
// (حذف شد: POST /sync/operations/recover فقط مدیریتیِ بک‌اند است و اندروید
//  طبق قرارداد 5d71ef4 آن را صدا نمی‌زند؛ به‌جایش ارسال مجدد همان operationId
//  یا استعلام وضعیت با POST /sync/operations/status انجام می‌شود.)
