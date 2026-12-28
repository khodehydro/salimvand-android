package com.hydro.salimvand.data.remote

import com.hydro.salimvand.data.InvoicePublicLink
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** نگاشت پاسخ GET/POST /invoices/{id}/link بدون نگه‌داری توکن در Room. */
object InvoicePublicLinkMapper {
    /** کد کوتاه سرور فقط حروف/عدد لاتین و طول ۶ تا ۳۲ دارد. */
    private val shortCodePattern = Regex("^[A-Za-z0-9]{6,32}$")

    /**
     * GET می‌تواند `available=false` یا shortCode=null برگرداند؛ در هر دو حالت
     * یعنی لینک فعال وجود ندارد و نباید به‌صورت پنهان POST ساخت.
     */
    fun fromResponse(invoiceId: String, root: JsonElement): InvoicePublicLink? {
        val node = dataNode(root) as? JsonObject ?: return null
        val available = JsonPick.text(node, "available")
            ?.equals("false", ignoreCase = true) == true
        if (available) return null
        val shortCode = JsonPick.text(node, "publicShortCode")?.trim().orEmpty()
        if (!shortCodePattern.matches(shortCode)) return null
        val link = InvoicePublicLink(
            invoiceId = invoiceId,
            url = ApiConfig.publicInvoiceUrl(shortCode),
            expiresAt = JsonPick.text(node, "linkExpiresAt")
        )
        // تاریخ غلط را به عنوان «لینک بدون انقضا» قبول نکنیم؛ فقط تاریخ خالی/غایب
        // برای سازگاری با سرورهای قدیمی مجاز است.
        return link.takeIf {
            it.expiresAt.isNullOrBlank() || it.expiresAtEpochMillis != null
        }
    }
}
