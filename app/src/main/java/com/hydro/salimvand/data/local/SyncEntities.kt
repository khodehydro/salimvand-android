package com.hydro.salimvand.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * جدول‌های محلی — مطابق بخش ۵ نقشهٔ راه.
 * اینجا فقط Cache، Draft و صف عملیات ذخیره می‌شود؛ هرگز توکن یا رمز عبور.
 */

/** وضعیت‌های کلی و Cursor در قالب کلید-مقدار (cursor، شمارندهٔ عملیات، زمان بوت‌استرپ) */
@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey val stateKey: String,
    val stateValue: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * صف ارسال عملیات.
 * مقدار operationId یکتا است و در تمام تلاش‌های مجدد ثابت می‌ماند (بخش ۲ و ۸ نقشهٔ راه).
 */
@Entity(
    tableName = "sync_queue",
    indices = [
        Index(value = ["operationId"], unique = true),
        Index(value = ["status", "nextRetryAt"]),
        Index(value = ["relatedId", "type"])
    ]
)
data class SyncQueueEntity(
    @PrimaryKey val id: String,
    val operationId: String,
    val deviceId: String,
    val type: String,
    val payloadJson: String,
    val title: String = "",
    /** شناسهٔ موجودیت مرتبط (مثلاً محصول) برای نمایش وضعیت در رابط کاربری */
    val relatedId: String = "",
    /** pending | sending | applied | conflict | failed | waiting_auth */
    val status: String = "pending",
    val attempts: Int = 0,
    val nextRetryAt: Long = 0,
    val lastError: String? = null,
    val resultJson: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/** تضادها — تا زمانی که سرور تصمیم را نپذیرفته، هرگز محلاً resolved نمی‌شوند */
@Entity(tableName = "sync_conflicts")
data class SyncConflictEntity(
    @PrimaryKey val id: String,
    val operationId: String = "",
    val type: String? = null,
    val code: String? = null,
    val title: String = "",
    val payloadJson: String? = null,
    val serverStateJson: String? = null,
    /** open | resolved */
    val status: String = "open",
    val resolutionJson: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

/** Projection سبک برای حفظ فیلدهای فقط محلی هنگام upsert snapshot سرور. */
data class ProductCachePreservation(
    val id: String,
    val pendingImagePath: String = "",
    val priceUpdatedAtJalali: String = ""
)

/**
 * حالت محلیِ خارج از payload سرور. این projection جدا از ProductCachePreservation
 * نگه داشته می‌شود تا query سبک درخواستی همان سه ستون باقی بماند، اما upsert
 * operation در انتظار و fallback کاتالوگ را پاک نکند.
 */
data class ProductLocalState(
    val id: String,
    val pendingOperationId: String? = null,
    val supplierId: String = "",
    val supplierName: String = "",
    val unit: String = "عدد",
    val isLocalDraft: Boolean = false
)

@Entity(
    tableName = "products",
    indices = [
        Index(value = ["deletedAt"]),
        Index(value = ["categoryId", "deletedAt"]),
        Index(value = ["barcode"]),
        Index(value = ["code"])
    ]
)
data class ProductEntity(
    @PrimaryKey val id: String,
    val name: String = "",
    val code: String = "",
    val partNumber: String = "",
    val barcode: String = "",
    val categoryId: String = "",
    val brand: String = "",
    /** شناسه و نام تأمین‌کنندهٔ قلم موجودی که برای این محصول در کش نمایش داده می‌شود. */
    val supplierId: String = "",
    val supplierName: String = "",
    val shelf: String = "",
    /** انبار/مکان والد قفسه */
    val warehouse: String = "",
    /** برچسب سبدِ زیر قفسه (خالی یعنی روی خود قفسه) */
    val basket: String = "",
    /** شناسهٔ سبد در سرور — برای انتقالِ قفسه+سبد لازم است */
    val basketId: String = "",
    /** قیمت‌ها به ریال (قرارداد بک‌اند 5d71ef4: تبدیل به تومان فقط در UI) */
    val buyPrice: Long = 0L,
    val sellPrice: Long = 0L,
    /** تاریخ شمسی مؤثر شدن قیمت فروش فعلی؛ از sync payload قلم موجودی می‌آید. */
    val priceUpdatedAtJalali: String = "",
    val stock: Int = 0,
    val minStock: Int = 0,
    val unit: String = "عدد",
    val status: String = "active",
    /** شناسهٔ آیتم موجودی در سرور — برای عملیات inventory.* لازم است */
    val itemId: String = "",
    val locationId: String = "",
    val imageUrl: String = "",
    /**
     * فاز ۳ (سرور da76fb2): نسخهٔ ۴۰۰ پیکسلی تصویر (small.webp) برای فهرست/گرید.
     * خالی یعنی سرور thumb نداده (بدون تصویر یا کش قدیمی)؛ imageUrl فقط برای
     * صفحهٔ جزئیات است.
     */
    val thumbUrl: String = "",
    /** مسیر فایل محلی تصویرِ در انتظار آپلود */
    val pendingImagePath: String = "",
    val description: String = "",
    val updatedAt: Long = 0L,
    /** حذف نرم سرور */
    val deletedAt: Long? = null,
    /** اگر محصول روی خود دستگاه ساخته شده و هنوز تأیید نشده باشد */
    val isLocalDraft: Boolean = false,
    val pendingOperationId: String? = null
)

@Entity(
    tableName = "categories",
    indices = [Index(value = ["deletedAt"])]
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String = "",
    val icon: String = "ALL",
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    /** فیلدهای ایجاد/درخت دسته که برای بازسازی انتخاب والد و همگام‌سازی نگه داشته می‌شوند. */
    val code: String = "",
    val parentId: String? = null,
    val sort: Int = 0
)

@Entity(tableName = "brands")
data class BrandEntity(
    @PrimaryKey val id: String,
    val name: String = "",
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null
)

/** گزینه‌های تأمین‌کننده برای انتخاب آفلاین در فرم ایجاد محصول. */
@Entity(tableName = "suppliers")
data class SupplierEntity(
    @PrimaryKey val id: String,
    val name: String = ""
)

/** تأمین‌کنندهٔ هر قلم موجودی؛ یک محصول می‌تواند چند تأمین‌کننده داشته باشد. */
@Entity(
    tableName = "inventory_suppliers",
    indices = [Index(value = ["productId"]), Index(value = ["supplierId"])]
)
data class InventorySupplierEntity(
    /** شناسهٔ یکتای ردیف موجودی سرور؛ کلید اصلی برای جلوگیری از ثبت تکراری */
    @PrimaryKey val itemId: String,
    val productId: String,
    val supplierId: String,
    /** نام snapshot برای نمایش آفلاین و به‌روزرسانی سریع پس از تغییر نام تأمین‌کننده */
    val supplierName: String = ""
)

/**
 * کش فاکتورهای صادرشدهٔ سرور (GET /invoices).
 * مبالغ به تومان ذخیره می‌شوند تا مستقیم نمایش داده شوند.
 */
@Entity(
    tableName = "server_invoices",
    indices = [Index(value = ["createdAt"]), Index(value = ["customerName"]), Index(value = ["customerPhone"])]
)
data class ServerInvoiceEntity(
    @PrimaryKey val id: String,
    val number: String = "",
    val customerId: String = "",
    val customerName: String = "",
    /** customerMobile پاسخ فهرست؛ برای جست‌وجو، نه نمایش عمومی. */
    val customerPhone: String = "",
    val itemsJson: String = "[]",
    val itemCount: Int = 0,
    /** جمع قیمت اقلام (قبل از تخفیف و قبل از مرجوعی) */
    val subtotal: Long = 0L,
    /** مبلغ تخفیف کل فاکتور (ریال) */
    val discount: Long = 0L,
    /** جمع نهایی پس از تخفیف (پیش از مرجوعی‌ها) */
    val total: Long = 0L,
    val returnedTotal: Long = 0L,
    /** سوابق مرجوعی به‌شکل JSON کوچک برای نمایش آفلاین */
    val returnsJson: String = "[]",
    val paidAmount: Long = 0L,
    val status: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

@Entity(tableName = "shelves")
data class ShelfEntity(
    @PrimaryKey val id: String,
    val name: String = "",
    val code: String = "",
    /** شناسهٔ مکان والد (انبار) از bootstrap */
    val parentId: String = "",
    /** نوع مکان (مثلاً warehouse/shelf) */
    val type: String = "",
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null
)

@Entity(
    tableName = "customers",
    indices = [Index(value = ["phone"], unique = true), Index(value = ["name"]), Index(value = ["deletedAt"])]
)
data class CustomerEntity(
    @PrimaryKey val id: String,
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val notes: String = "",
    val balance: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null
)

/** پیش‌نویس فاکتور آفلاین (بخش ۱۱ نقشهٔ راه) */
@Entity(
    tableName = "draft_invoices",
    indices = [Index(value = ["operationId"]), Index(value = ["status", "createdAt"])]
)
data class DraftInvoiceEntity(
    @PrimaryKey val id: String,
    val localNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerAddress: String = "",
    val itemsJson: String = "[]",
    val subtotal: Long = 0L,
    val discount: Long = 0L,
    val total: Long = 0L,
    val notes: String = "",
    val paymentMethod: String = "cash",
    /** draft | pending | applied | conflict | failed */
    val status: String = "draft",
    val operationId: String? = null,
    val serverInvoiceId: String? = null,
    val officialNumber: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
