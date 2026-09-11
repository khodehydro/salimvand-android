package com.hydro.salimvand.data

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
    ADJUST("کاهش", "inventory.adjust"),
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

data class Shelf(val code: String)

data class Product(
    val id: String,
    val name: String,
    val code: String,
    val partNumber: String,
    val barcode: String,
    val categoryId: String,
    val brand: String,
    val shelf: String,
    val buyPrice: Long,
    val sellPrice: Long,
    val stock: Int,
    val minStock: Int,
    val unit: String = "عدد",
    val status: ProductStatus = ProductStatus.ACTIVE,
    val syncStatus: SyncStatus = SyncStatus.NONE,
    val isLocalDraft: Boolean = false
)

data class Customer(
    val id: String,
    val name: String,
    val phone: String = "",
    val balance: Long = 0L,
    val isWalkIn: Boolean = false
)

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
    val createdAt: Long = System.currentTimeMillis()
)

/** فرم ایجاد محصول */
data class ProductDraft(
    val name: String = "",
    val categoryId: String = "",
    val brand: String = "",
    val partNumber: String = "",
    val barcode: String = "",
    val buyPrice: String = "",
    val sellPrice: String = "",
    val stock: String = "",
    val minStock: String = "3",
    val shelf: String = "",
    val status: ProductStatus = ProductStatus.ACTIVE
)
