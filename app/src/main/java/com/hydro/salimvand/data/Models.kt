package com.hydro.salimvand.data

import com.hydro.salimvand.util.fa

/**
 * وضعیت‌های محلی یک عملیات — دقیقاً مطابق بخش ۱۶ نقشهٔ راه
 * (DRAFT -> PENDING -> SENDING -> APPLIED / CONFLICT / FAILED / WAITING_AUTH)
 */
enum class SyncStatus { NONE, DRAFT, PENDING, SENDING, APPLIED, CONFLICT, FAILED, WAITING_AUTH }

enum class ProductStatus { ACTIVE, HIDDEN }

/** آیکون‌های دسته‌بندی (نگاشت به ImageVector در لایهٔ UI انجام می‌شود) */
enum class CategoryIcon { ALL, BRAKE, FILTER, OIL, BATTERY, BELT, SUSPENSION, ELECTRICAL, BODY }

/** فیلترهای فهرست محصولات */
enum class StockFilter { ALL, LOW, OUT }

/**نوع تغییر موجودی — هر کدام یک Command مستقل با operationId ثابت */
enum class StockMode(val label: String, val operationType: String) {
    RECEIVE("افزایش", "inventory.receive"),
    ADJUST("اصلاح", "inventory.adjust"),
    TRANSFER("انتقال", "inventory.transfer")
}

/** علت تغییر موجودی (برای اصلاح الزامی است) */
enum class StockReason(val label: String) {
    SUPPLIER("دریافت از تأمین‌کننده"),
    COUNT("کسری شمارش انبار"),
    RETURN("مرجوعی مشتری"),
    FIX("اصلاح اشتباه ثبت"),
    OTHER("سایر")
}

/** روش‌های پرداخت مطابق قرارداد API */
enum class PaymentMethod(val label: String, val apiValue: String) {
    CASH("نقدی", "cash"),
    CARD("کارت", "card"),
    TRANSFER("انتقال", "transfer"),
    CREDIT("اعتباری", "credit")
}

data class Category(
    val id: String,
    val name: String,
    val icon: CategoryIcon
)

/** برند — از data.brands در Bootstrap می‌آید */
data class Brand(
    val id: String,
    val name: String
)

/** تأمین‌کننده — از data.suppliers در Bootstrap می‌آید و برای ثبت آفلاین کش می‌شود. */
data class Supplier(
    val id: String,
    val name: String
)

/** مرتب‌سازی فهرست محصولات؛ مقادیر قدیمی STOCK و PRICE برای سازگاری با state ذخیره‌شده حفظ شده‌اند. */
enum class ProductSort(val label: String) {
    NAME("نام"),
    STOCK("بیشترین موجودی"),
    STOCK_ASC("کمترین موجودی"),
    PRICE("بیشترین قیمت"),
    PRICE_ASC("کمترین قیمت")
}

/** قفسه/مکان انبار — id برای ارسال عملیات به سرور لازم است */
data class Shelf(
    val code: String,
    val id: String = "",
    val name: String = "",
    /** شناسهٔ انبار/مکان والد (از سرور) — برای گروه‌بندی قفسه‌ها زیر انبار */
    val parentId: String = "",
    /** نوع مکان: warehouse | aisle | shelf | level | box | basket (خالی برای دادهٔ نمونهٔ قدیمی) */
    val type: String = ""
) {
    /**
     * انبار خودش مقصد انتقال نیست؛ سبد هم مقصدِ مستقل نیست (همیشه زیرِ یک قفسه
     * انتخاب می‌شود)؛ بقیهٔ انواع مکان (قفسه/راهرو/طبقه/جعبه) مقصد معتبرند —
     * سرور این انواع را می‌پذیرد و محدودکردن به «shelf» باعث می‌شد بخشی از
     * مکان‌های واقعی فروشگاه در فهرست اپ دیده نشوند.
     */
    val isWarehouse: Boolean
        get() = type.equals("warehouse", ignoreCase = true)

    /** سبد (ظرف) زیرِ یک قفسه — درخت مکان‌ها سه سطحی است: انبار › قفسه › سبد */
    val isBasket: Boolean
        get() = type.equals("basket", ignoreCase = true)

    /** آیا این مکان می‌تواند مقصد انتقال کالا باشد؟ (خودِ قفسه، نه سبد) */
    val isTransferTarget: Boolean
        get() = !isWarehouse && !isBasket

    /** کلید نمایش/انتخاب: کد، و اگر خالی بود نام (برچسب سرور) */
    val key: String
        get() = code.ifBlank { name }

    /** برچسب فارسی نوع مکان برای گروه‌بندی فهرست */
    val typeLabel: String
        get() = when (type.lowercase()) {
            "warehouse" -> "انبار"
            "shelf" -> "قفسه"
            "aisle" -> "راهرو"
            "level" -> "طبقه"
            "box" -> "جعبه"
            "basket" -> "سبد"
            "" -> "مکان"
            else -> type
        }
}

/**
 * گزارش یک‌بارِ دریافت مکان‌ها از GET /locations — برای نمایش وضعیت و عیب‌یابی.
 * سرور ممکن است ردیف‌های حذف‌نرم‌شده یا بدون کد را هم بفرستد؛ شمردنشان باعث
 * می‌شود تفاوت فهرست اپ با پنل قابل تشخیص باشد.
 */
data class ShelfSyncReport(
    val total: Int = 0,
    val deleted: Int = 0,
    val blankText: Int = 0,
    val byType: Map<String, Int> = emptyMap()
) {
    val active: Int get() = (total - deleted).coerceAtLeast(0)

    /** خلاصهٔ خوانا برای نمایش در شیت انتقال */
    val summary: String
        get() = buildString {
            append("${total.fa()} مکان از سرور: ")
            append("${active.fa()} فعال")
            if (deleted > 0) append("، ${deleted.fa()} حذف‌شده")
            if (blankText > 0) append("، ${blankText.fa()} بدون کد/نام")
            val types = byType.entries
                .filter { it.key != "warehouse" && it.value > 0 }
                .sortedByDescending { it.value }
                .joinToString(" · ") { "${typeLabelOf(it.key)} ${it.value.fa()}" }
            if (types.isNotBlank()) append(" — $types")
        }

    companion object {
        fun typeLabelOf(type: String): String = when (type.lowercase()) {
            "warehouse" -> "انبار"
            "shelf" -> "قفسه"
            "aisle" -> "راهرو"
            "level" -> "طبقه"
            "box" -> "جعبه"
            "basket" -> "سبد"
            "" -> "نامشخص"
            else -> type
        }
    }
}

data class Product(
    val id: String,
    val name: String,
    val code: String,
    val partNumber: String,
    val barcode: String,
    val categoryId: String,
    val brand: String,
    val shelf: String,
    /** انبار/مکان والد قفسه (از سرور) */
    val warehouse: String = "",
    /** سبدِ زیر قفسه — برچسب نمایشی؛ خالی یعنی کالا روی خودِ قفسه است */
    val basket: String = "",
    /** شناسهٔ سبد در سرور (برای payload انتقال) */
    val basketId: String = "",
    /** مبالغ دامین همیشه ریال‌اند؛ تبدیل به تومان فقط در UI */
    val buyPrice: Long,
    val sellPrice: Long,
    val stock: Int,
    val minStock: Int,
    val unit: String = "عدد",
    val status: ProductStatus = ProductStatus.ACTIVE,
    val syncStatus: SyncStatus = SyncStatus.NONE,
    val isLocalDraft: Boolean = false,
    /** شناسهٔ آیتم موجودی در سرور (برای inventory.*) */
    val itemId: String = "",
    /** آدرس مستقیم تصویر (قابل استفاده در Coil)؛ خالی یعنی بدون تصویر */
    val imageUrl: String = "",
    /**
     * فاز ۳: نسخهٔ ۴۰۰px تصویر (small.webp) مخصوص فهرست/گرید؛ خالی یعنی سرور
     * thumb نداده. صفحهٔ جزئیات همچنان imageUrl کامل را بارگذاری می‌کند.
     */
    val thumbUrl: String = "",
    /** مسیر فایل محلی تصویرِ در انتظار آپلود (پس از applied شدن آپلود می‌شود) */
    val pendingImagePath: String = "",
    val description: String = "",
    /** تاریخ شمسی‌ای که قیمت فروش فعلی از آن مؤثر است؛ از InventoryItem سرور می‌آید. */
    val priceUpdatedAtJalali: String = "",
    /** شناسه/نام تأمین‌کنندهٔ قلم نمایندهٔ این محصول؛ خالی یعنی ثبت نشده است. */
    val supplierId: String = "",
    val supplierName: String = "",
    /** شناسهٔ مکان/قفسهٔ قلم نماینده؛ برای fallback با locationId لازم است. */
    val locationId: String = ""
) {
    /**
     * آدرس کامل مکان کالا طبق قرارداد سرور: «انبار · قفسه · سبد»
     * (بخش‌های خالی کنار گذاشته می‌شوند).
     */
    val address: String
        get() = listOf(warehouse, shelf, basket)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
}

/** واحدهای شمارش کالا */
val PRODUCT_UNITS = listOf("عدد", "لیتر", "بسته", "کارتن", "متر", "کیلوگرم", "جفت", "حلقه")

/** آمار کل انبار — از GET /inventory/summary (مبالغ به تومان) */
data class InventorySummary(
    val itemCount: Int = 0,
    val totalQuantity: Int = 0,
    val purchaseValue: Long = 0L,
    val saleValue: Long = 0L,
    val lowStockCount: Int = 0,
    val outOfStockCount: Int = 0
)

/** یک رویداد از تاریخچهٔ قیمت فروش یک قلم موجودی (همهٔ مبالغ ریال‌اند). */
data class PriceHistoryEntry(
    val id: String,
    val oldSalePrice: Long?,
    val newSalePrice: Long,
    val changedAtJalali: String,
    val source: String = "",
    val userName: String = ""
)

/** یک قلم از فاکتور صادرشده (قیمت واحد به ریال؛ نمایش در UI به تومان) */
data class InvoiceItemView(
    /** شناسهٔ ردیف فاکتور؛ قرارداد مرجوعی با همین شناسه کار می‌کند. */
    val id: String = "",
    val productName: String,
    val quantity: Int,
    val unitPrice: Long,
    val productId: String = "",
    val inventoryItemId: String = "",
    /** جمع مرجوعی‌های قبلی این ردیف از سرور */
    val returnedQuantity: Int = 0
) {
    val returnableQuantity: Int get() = (quantity - returnedQuantity).coerceAtLeast(0)
}

/** یک سطر از سوابق مرجوعی فاکتور؛ مبلغ‌ها ریالی‌اند. */
data class InvoiceReturnRecord(
    val id: String = "",
    val invoiceItemId: String = "",
    val quantity: Int = 0,
    val refundAmount: Long = 0L,
    val reason: String = "",
    val restock: Boolean = true,
    val createdAt: Long = 0L
)

/**
 * فاکتور صادرشده در سرور (مبالغ به ریال؛ نمایش در UI به تومان).
 * کش محلی دارد تا در حالت آفلاین هم دیده شود.
 */
data class ServerInvoice(
    val id: String,
    val number: String,
    val customerId: String = "",
    val customerName: String = "",
    /** شمارهٔ مشتری فقط برای جست‌وجوی محلی فاکتورهای صادرشده استفاده می‌شود. */
    val customerPhone: String = "",
    val items: List<InvoiceItemView> = emptyList(),
    val itemCount: Int = 0,
    /** جمع قیمت اقلام (قبل از تخفیف و قبل از مرجوعی) */
    val subtotal: Long = 0L,
    /** مبلغ تخفیف کل فاکتور (ریال) — از subtotal کم شده و total می‌سازد */
    val discount: Long = 0L,
    /** مبلغ نهایی پس از تخفیف (پیش از کسر مرجوعی‌ها) */
    val total: Long = 0L,
    /** مبلغی که با مرجوعی‌های ثبت‌شده از فاکتور کسر شده است */
    val returnedTotal: Long = 0L,
    val paidAmount: Long = 0L,
    val status: String = "",
    val createdAt: Long = 0L,
    val returns: List<InvoiceReturnRecord> = emptyList()
) {
    /**
     * مقدار subtotal برای نمایش در UI. چون سرورهای قدیمی ممکن است subtotal
     * نفرستاده باشند، از total+discount و در نهایت از جمع ردیف‌ها محاسبه می‌شود.
     */
    val subtotalSafe: Long
        get() = when {
            subtotal > 0L -> subtotal
            discount > 0L -> total + discount
            else -> maxOf(total, items.sumOf { it.unitPrice * it.quantity })
        }
    val netTotal: Long get() = (total - returnedTotal).coerceAtLeast(0L)
    val remaining: Long get() = (netTotal - paidAmount).coerceAtLeast(0L)
    val isPaid: Boolean get() = netTotal <= paidAmount
    val displayCount: Int get() = if (itemCount > 0) itemCount else items.size
    val hasReturns: Boolean get() = returnedTotal > 0L || returns.isNotEmpty()
}

/**
 * لینک کوتاه و عمومی یک فاکتور. این مقدار فقط در حافظه نگه داشته می‌شود؛ توکن‌ها
 * و hash آن‌ها هرگز در Room ذخیره نمی‌شوند. سرور لینک را ۳۰ روزه صادر می‌کند.
 */
data class InvoicePublicLink(
    val invoiceId: String,
    val url: String,
    val expiresAt: String? = null
) {
    /** تاریخ انقضای ISO سرور به میلی‌ثانیه؛ مقدار نامعتبر null می‌ماند. */
    val expiresAtEpochMillis: Long?
        get() = expiresAt?.trim()?.takeIf { it.isNotBlank() }?.let {
            runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull()
        }

    /** لینک کش‌شده فقط تا قبل از انقضا باید دوباره کپی یا نمایش داده شود. */
    fun isExpired(now: Long = System.currentTimeMillis()): Boolean =
        expiresAtEpochMillis?.let { it <= now } == true

    /**
     * اعتبار محلیِ شکل لینک و تاریخ آن. پاسخ نامعتبر هرگز به عنوان لینک آماده
     * کپی نمی‌شود؛ نبود تاریخ در نسخه‌های قدیمی سرور مجاز است.
     */
    fun isUsable(now: Long = System.currentTimeMillis()): Boolean {
        if (invoiceId.isBlank() || url.isBlank()) return false
        val expiry = expiresAt?.trim().orEmpty()
        if (expiry.isNotEmpty()) {
            val expiresAtMillis = expiresAtEpochMillis ?: return false
            if (expiresAtMillis <= now) return false
        }
        return true
    }
}

/** یک رکورد تاریخچهٔ تغییرات موجودی */
data class StockTransaction(
    val id: String = "",
    val type: String = "",
    val quantity: Int = 0,
    val balance: Int? = null,
    val reason: String = "",
    val actor: String = "",
    val createdAt: Long = 0L
) {
    /** برچسب فارسی نوع تراکنش */
    val typeFa: String get() = when (type.lowercase()) {
        "receive", "inventory.receive", "in", "increase", "add", "purchase" -> "دریافت"
        "adjust", "inventory.adjust", "correction", "fix" -> "اصلاح"
        "transfer", "inventory.transfer", "move" -> "انتقال"
        "sale", "sell", "invoice", "invoice.create", "out", "decrease" -> "فروش"
        "return", "refund" -> "مرجوعی"
        "pay", "invoice.pay", "payment" -> "پرداخت"
        else -> type.ifBlank { "تغییر" }
    }
}

/** پیش‌نویس فاکتور برای نمایش در رابط کاربری */
data class InvoiceDraftView(
    val id: String,
    val localNumber: String,
    val customerName: String,
    val itemCount: Int,
    val total: Long,
    val status: SyncStatus,
    val officialNumber: String?,
    val createdAt: Long
)

data class Customer(
    val id: String,
    val name: String,
    val phone: String = "",
    val address: String = "",
    val notes: String = "",
    val balance: Long = 0L,
    val isWalkIn: Boolean = false
)

@kotlinx.serialization.Serializable
data class CartLine(
    val productId: String,
    val quantity: Int,
    val unitPrice: Long
)

/** رکورد صف همگام‌سازی (معادل SyncQueue در نقشهٔ راه) */
data class OperationLog(
    val operationId: String,
    val type: String,
    val title: String,
    val status: SyncStatus,
    val createdAt: Long = System.currentTimeMillis(),
    /** پیام خوانای آخرین خطا (از سرور) — برای نمایش در صف */
    val lastError: String = ""
)

/** تضاد همگام‌سازی — مطابق بخش ۱۵ نقشهٔ راه */
data class SyncConflict(
    val id: String,
    val operationId: String,
    val type: String,
    val code: String,
    val title: String,
    val serverStateJson: String? = null,
    val status: String = "open", // open | resolving | resolved
    val resolution: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val isOpen: Boolean get() = status != "resolved"
}

/** تصمیم‌های مجاز برای حل تضاد */
enum class ConflictDecision(val label: String, val apiValue: String) {
    RETRY("تکرار تلاش", "retry"),
    REJECT("رد عملیات", "reject"),
    ACCEPT_SERVER("پذیرش وضعیت سرور", "accept_server_state"),
    NEW_DRAFT("ساخت پیش‌نویس جدید", "create_new_draft")
}

/** فرم ایجاد محصول (قیمت‌های ورودی کاربر به تومان‌اند و هنگام ارسال به ریال می‌روند) */
/** یک خط برند+قیمت+قفسه+بارکد+موجودی در فرم ساخت محصول */
data class InventoryLineDraft(
    val brandId: String = "",
    val brandName: String = "",
    val barcode: String = "",
    val buyPrice: String = "",
    val sellPrice: String = "",
    val stock: String = "",
    val minStock: String = "3",
    val shelfId: String = "",
    val shelfLabel: String = "",
    /** سبدِ انتخاب‌شدهٔ زیر همین قفسه (اختیاری) */
    val basketId: String = "",
    val basketLabel: String = "",
    /** تأمین‌کنندهٔ اختصاصی این قلم؛ خالی یعنی استفاده از تأمین‌کنندهٔ پیش‌فرض محصول. */
    val supplierId: String = ""
)

data class ProductDraft(
    val name: String = "",
    val categoryId: String = "",
    val partNumber: String = "",
    val status: ProductStatus = ProductStatus.ACTIVE,
    val description: String = "",
    /** مسیر فایل محلی تصویر انتخاب‌شده (در کش برنامه) برای آپلود پس از ثبت */
    val imagePath: String = "",
    val unit: String = "عدد",
    /** تأمین‌کنندهٔ پیش‌فرض محصول؛ روی قلم‌هایی اعمال می‌شود که override نشده‌اند. */
    val supplierId: String = "",
    /** چندین قلم (چند برند) برای محصول — حداقل یک قلم */
    val items: List<InventoryLineDraft> = listOf(InventoryLineDraft())
)
