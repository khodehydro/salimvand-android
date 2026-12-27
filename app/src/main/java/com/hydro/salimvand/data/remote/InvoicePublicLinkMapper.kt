package com.hydro.salimvand.data.remote

import com.hydro.salimvand.data.InvoicePublicLink
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** نگاشت پاسخ GET/POST /invoices/{id}/link بدون نگه‌داری توکن در Room. */
object InvoicePublicLinkMapper {
    /**
     * GET می‌تواند `available=false` یا shortCode=null برگرداند؛ در هر دو حالت
     * یعنی لینک فعال وجود ندارد و نباید به‌صورت پنهان POST ساخت.
     */
    fun fromResponse(invoiceId: String, root: JsonElement): InvoicePublicLink? {
        val node = dataNode(root) as? JsonObject ?: return null
        val available = (node["available"] as? JsonPrimitive)?.content?.toBooleanStrictOrNull()
        if (available == false) return null
        val shortCode = JsonPick.text(node, "publicShortCode")?.trim().orEmpty()
        if (shortCode.isBlank()) return null
        return InvoicePublicLink(
            invoiceId = invoiceId,
            url = ApiConfig.publicInvoiceUrl(shortCode),
            expiresAt = JsonPick.text(node, "linkExpiresAt")
        )
    }
}
