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

    const val API_PREFIX = "/api/v1"

    /** ساخت URL کامل از مسیر نسبی (مثلاً "/sync/bootstrap") */
    fun url(path: String): String =
        BASE_URL.trimEnd('/') + API_PREFIX + path

    // ---- مسیرها ----
    const val AUTH_LOGIN = "/auth/login"
    const val AUTH_REFRESH = "/auth/refresh"
    /** مسیرهای رایج برای تمدید نشست؛ تا زمان قطعی شدن قرارداد، همه امتحان می‌شوند */
    val AUTH_REFRESH_PATHS = listOf("/auth/refresh", "/auth/refresh-token", "/auth/token/refresh")

    const val SYNC_DEVICES = "/sync/devices"
    const val SYNC_BOOTSTRAP = "/sync/bootstrap"
    const val SYNC_PULL = "/sync/pull"
    const val SYNC_OPERATIONS = "/sync/operations"
    const val SYNC_OPERATIONS_STATUS = "/sync/operations/status"
    const val SYNC_CONFLICTS = "/sync/conflicts"

    fun conflictResolve(conflictId: String): String = "/sync/conflicts/$conflictId/resolve"

    // ---- انواع عملیات (طبق قرارداد سرور) ----
    const val OP_INVENTORY_RECEIVE = "inventory.receive"
    const val OP_INVENTORY_ADJUST = "inventory.adjust"
    const val OP_INVENTORY_TRANSFER = "inventory.transfer"
    const val OP_PRODUCT_CREATE = "product.create"
    const val OP_PRODUCT_UPDATE = "product.update"
    const val OP_INVOICE_CREATE = "invoice.create"
    const val OP_INVOICE_PAY = "invoice.pay"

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
