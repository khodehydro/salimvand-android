package com.hydro.salimvand.data.remote

/**
 * تنظیمات اتصال به سرور.
 *
 * برای تغییر محیط (Production / Staging / تست محلی با隧道) فقط BASE_URL را عوض کن.
 * طبق نقشهٔ راه: اپلیکیشن نباید به localhost یا 127.0.0.1 متصل شود و API از HTTPS استفاده می‌کند.
 */
object ApiConfig {

    // TODO: آدرس واقعی سرور را اینجا تأیید کن
    const val BASE_URL = "https://api.salimvand.ir"

    /** آدرس وب‌سایت — برای ساخت URL مطلق تصاویر وقتی سرور مسیر نسبی /uploads/... می‌دهد */
    const val WEB_BASE = "https://salimvand.ir"

    const val API_PREFIX = "/api/v1"

    /** ساخت URL کامل از مسیر نسبی (مثلاً "/sync/bootstrap") */
    fun url(path: String): String =
        BASE_URL.trimEnd('/') + API_PREFIX + path

    // ---- مسیرها ----
    const val AUTH_LOGIN = "/auth/login"
    const val AUTH_LOGOUT = "/auth/logout"
    const val AUTH_ME = "/auth/me"
    /** تنها مسیر رسمی تمدید نشست (قرارداد بک‌اند 5d71ef4): بدنه {"refreshToken": "..."} */
    const val AUTH_REFRESH = "/auth/refresh"

    const val SYNC_DEVICES = "/sync/devices"
    const val SYNC_BOOTSTRAP = "/sync/bootstrap"
    const val SYNC_PULL = "/sync/pull"
    const val SYNC_OPERATIONS = "/sync/operations"
    /** فاز ۳: تخلیهٔ صف در یک رفت‌وبرگشت (حداکثر ۵۰ عملیات، FIFO تضمین‌شده) */
    const val SYNC_OPERATIONS_BATCH = "/sync/operations/batch"
    /** سقف رسمی سرور برای اندازهٔ هر دسته */
    const val SYNC_BATCH_LIMIT = 50
    const val SYNC_OPERATIONS_STATUS = "/sync/operations/status"
    const val SYNC_CONFLICTS = "/sync/conflicts"
    // ممنوع (قرارداد 5d71ef4): GET /sync/operations وجود ندارد و
    // POST /sync/operations/recover فقط مدیریتیِ بک‌اند است؛ اندروید صدا نمی‌زند.

    // ---- کاتالوگ و موجودی (داکیومنت رسمی API) ----
    const val INVENTORY_ITEMS = "/inventory/items"
    /** سقف رسمی صفحه‌بندی cursor این endpoint؛ ترتیب id desc سمت سرور حفظ می‌شود. */
    const val INVENTORY_ITEMS_PAGE_LIMIT = 500
    const val INVENTORY_SUMMARY = "/inventory/summary"
    const val INVENTORY_LOW_STOCK = "/inventory/low-stock"

    /**
     * فهرست مکان‌ها/قفسه‌ها: GET /locations (نقش‌های manager و warehouse).
     * قبلاً قفسه‌ها فقط از bootstrap (که یک‌بار در عمر نصب اجرا می‌شود) می‌آمدند؛
     * با این اندپوینت فهرست قفسه‌ها مستقل از bootstrap به‌روزرسانی می‌شود.
     */
    const val LOCATIONS = "/locations"
    const val PRODUCTS = "/products"
    const val CATEGORIES = "/categories"
    const val BRANDS = "/brands"
    const val SUPPLIERS = "/suppliers"

    /** ایجاد مرجع داده آنلاین؛ update/delete همچنان فقط برای مدیر است. */
    val BRAND_CREATE_ROLES = setOf("super_admin", "manager", "warehouse", "accountant", "seller")
    val SUPPLIER_CREATE_ROLES = setOf("super_admin", "manager", "accountant", "warehouse")

    fun isBrandCreateRoleAllowed(role: String?): Boolean =
        role.isNullOrBlank() || role.trim().lowercase() in BRAND_CREATE_ROLES

    fun isSupplierCreateRoleAllowed(role: String?): Boolean =
        role.isNullOrBlank() || role.trim().lowercase() in SUPPLIER_CREATE_ROLES

    /** انتشار محصول در تلگرام و بله: POST /products/{id}/publish */
    fun productPublish(productId: String): String = "/products/$productId/publish"

    /** جست‌وجو با بارکد: GET /inventory/barcode/{barcode} — API قدیمی قلم انبار؛
     *  فقط به‌عنوان fallback سرویس می‌شود؛ نمایش محصول از mobileProductBarcode می‌آید. */
    fun barcodeLookup(barcode: String): String = "/inventory/barcode/$barcode"

    // ---- جست‌وجوی هوشمند محصولات (docs/android-product-search-guide) ----

    /**
     * جست‌وجوی توکن‌محور محصول: GET /mobile/products/search
     * مستقل از ترتیب کلمات، با نرمال‌سازی فارسی/عربی/ارقام و مرتب‌سازی
     * «مرتب‌ترین اول». نقش‌های seller/warehouse/accountant و مدیران مجازند و
     * سقف نرخ ۳۰۰ درخواست در دقیقه دارد (کلاینت با debounce ۳۰۰ms امن است).
     */
    const val MOBILE_PRODUCTS_SEARCH = "/mobile/products/search"

    /**
     * جست‌وجو با بارکد اسکن‌شده: GET /mobile/products/barcode/{barcode}
     * بارکد ناشناخته خطا نیست: {ok:true, data:null} با HTTP 200 می‌آید تا اپ
     * خودش حالت «پیدا نشد» را نشان دهد. ارقام فارسی/عربی هم پذیرفته می‌شود.
     */
    fun mobileProductBarcode(barcode: String): String = "/mobile/products/barcode/$barcode"

    /** سقف رسمی طول عبارت جست‌وجو — بیشتر، سرور 400 می‌دهد؛ کلاینت همین‌جا می‌بُرد */
    const val MOBILE_SEARCH_QUERY_LIMIT = 100

    /** سقف رسمی pageSize در جست‌وجوی موبایل */
    const val MOBILE_SEARCH_PAGE_SIZE_LIMIT = 50

    /** تاریخچهٔ تغییرات یک قلم: GET /inventory/items/{id}/transactions */
    fun itemTransactions(inventoryItemId: String): String = "/inventory/items/$inventoryItemId/transactions"

    /** تاریخچهٔ قیمت فروش: GET /inventory/items/{id}/price-history */
    fun itemPriceHistory(inventoryItemId: String): String = "/inventory/items/$inventoryItemId/price-history"

    /** مشخصات یک محصول: GET /products/{id} */
    fun productDetail(productId: String): String = "/products/$productId"

    // ---- فاکتورها (تب ۲: صدور + فاکتورهای صادرشده) ----
    const val INVOICES = "/invoices"
    const val INVOICES_OPTIONS = "/invoices/options"
    const val INVOICES_CUSTOMERS = "/invoices/customers"

    /** جزئیات یک فاکتور صادرشده: GET /invoices/{id} */
    fun invoiceDetail(invoiceId: String): String = "/invoices/$invoiceId"

    /**
     * دادهٔ محدود و بدون اطلاعات حساس مشتری برای شیت مرجوعی:
     * GET /invoices/{id}/return-context. این route به warehouse نیز مجاز است.
     */
    fun invoiceReturnContext(invoiceId: String): String = "/invoices/$invoiceId/return-context"

    /** ثبت مرجوعی یک ردیف فاکتور: POST /invoices/{id}/returns */
    fun invoiceReturns(invoiceId: String): String = "/invoices/$invoiceId/returns"

    /**
     * صدور لینک عمومی کوتاه برای مشتری: POST /invoices/{id}/link.
     * این فراخوانی لینک قبلی را باطل می‌کند، پس فقط هنگام نیاز کاربر صدا زده می‌شود.
     */
    fun invoiceLink(invoiceId: String): String = "/invoices/$invoiceId/link"

    /** URL قابل ارسال به مشتری از short code برگشتیِ سرور ساخته می‌شود. */
    fun publicInvoiceUrl(publicShortCode: String): String =
        WEB_BASE.trimEnd('/') + "/i/" + publicShortCode

    /**
     * آپلود تصویر محصول: فقط «بعد» از applied شدن product.create،
     * به‌صورت multipart روی POST /media/products/{productId}/upload.
     * MediaController سمت سرور FileInterceptor("file") دارد؛ نام part قرارداد است.
     */
    const val PRODUCT_IMAGE_MULTIPART_FIELD = "file"
    fun productImageUpload(productId: String): String = "/media/products/$productId/upload"

    fun conflictResolve(conflictId: String): String = "/sync/conflicts/$conflictId/resolve"

    // ---- انواع عملیات (طبق قرارداد سرور) ----
    const val OP_INVENTORY_RECEIVE = "inventory.receive"
    const val OP_INVENTORY_ADJUST = "inventory.adjust"
    const val OP_INVENTORY_TRANSFER = "inventory.transfer"
    const val OP_INVENTORY_UPDATE_METADATA = "inventory.update_metadata"
    const val OP_PRODUCT_CREATE = "product.create"
    const val OP_PRODUCT_UPDATE = "product.update"
    const val OP_INVOICE_CREATE = "invoice.create"
    const val OP_INVOICE_PAY = "invoice.pay"
    const val OP_CUSTOMER_CREATE = "customer.create"

    /** نقش‌های مجاز صدور/پرداخت فاکتور طبق اعلام ایجنت سرور */
    val INVOICE_ALLOWED_ROLES = setOf("seller", "manager", "super_admin")

    /**
     * نقش‌های مجاز ثبت مرجوعی طبق InvoiceController بک‌اند. فروشنده اجازه ندارد؛
     * super_admin نیز طبق policy نقش‌ها به این عملیات دسترسی دارد.
     */
    val INVOICE_RETURN_ALLOWED_ROLES = setOf("warehouse", "accountant", "manager", "super_admin")

    /** نقش‌های مجاز برای تغییر قیمت و سایر metadata قلم موجودی. */
    val INVENTORY_ALLOWED_ROLES = setOf("warehouse", "manager", "super_admin")

    /**
     * آیا این نقش اجازهٔ صدور فاکتور دارد؟
     * نقش خالی یعنی هنوز از GET /auth/me خوانده نشده — در این حالت ارسال را
     * قفل نمی‌کنیم و تصمیم نهایی با سرور است (۴۰۳ مدیریت می‌شود).
     */
    fun isInvoiceRoleAllowed(role: String?): Boolean =
        role.isNullOrBlank() || role.trim().lowercase() in INVOICE_ALLOWED_ROLES

    /** نقش خالی فقط قبل از بارگیری پروفایل است؛ تصمیم نهایی همچنان با سرور می‌ماند. */
    fun isInvoiceReturnRoleAllowed(role: String?): Boolean =
        role.isNullOrBlank() || role.trim().lowercase() in INVOICE_RETURN_ALLOWED_ROLES

    /** نقش خالی فقط قبل از بارگیری پروفایل است؛ تصمیم نهایی همچنان با سرور می‌ماند. */
    fun isInventoryRoleAllowed(role: String?): Boolean =
        role.isNullOrBlank() || role.trim().lowercase() in INVENTORY_ALLOWED_ROLES

    // ---- وضعیت‌های محلی (طبق بخش ۱۶ نقشهٔ راه) ----
    const val STATUS_DRAFT = "draft"
    const val STATUS_PENDING = "pending"
    const val STATUS_SENDING = "sending"
    const val STATUS_APPLIED = "applied"
    const val STATUS_CONFLICT = "conflict"
    const val STATUS_FAILED = "failed"
    const val STATUS_WAITING_AUTH = "waiting_auth"

    // ---- تصمیم‌های تضاد ----
    const val DECISION_RETRY = "retry"
    const val DECISION_REJECT = "reject"
    const val DECISION_ACCEPT_SERVER = "accept_server_state"
    const val DECISION_NEW_DRAFT = "create_new_draft"
}
