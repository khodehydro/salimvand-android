package com.hydro.salimvand.data.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * سازنده‌های Payload برای هر نوع عملیات، مطابق با قرارداد سرور (بخش‌های ۹ تا ۱۲ نقشهٔ راه).
 *
 * مبالغ در برنامه تومان هستند و مطابق داکیومنت با واحد ریال ارسال می‌شوند.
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

    fun productCreate(
        name: String,
        categoryId: String?,
        partNumber: String?,
        barcode: String?,
        buyPrice: Long?,
        sellPrice: Long?,
        initialStock: Int?,
        locationId: String?,
        minStock: Int?,
        description: String?
    ): JsonObject = buildJsonObject {
        put("name", name)
        if (!categoryId.isNullOrBlank()) put("categoryId", categoryId)
        if (!partNumber.isNullOrBlank()) put("partNumber", partNumber)
        if (!barcode.isNullOrBlank()) put("barcode", barcode)
        if (buyPrice != null) put("buyPrice", EntityMapper.tomanToRial(buyPrice).toString())
        if (sellPrice != null) put("sellPrice", EntityMapper.tomanToRial(sellPrice).toString())
        if (initialStock != null) put("initialStock", initialStock)
        if (!locationId.isNullOrBlank()) put("locationId", locationId)
        if (minStock != null) put("minStock", minStock)
        if (!description.isNullOrBlank()) put("description", description)
    }

    fun productUpdate(productId: String, fields: Map<String, String>): JsonObject =
        buildJsonObject {
            put("productId", productId)
            fields.forEach { (key, value) -> put(key, value) }
        }

    /** items: سه‌تایی (شناسهٔ آیتم موجودی، تعداد، قیمت واحد) */
    fun invoiceCreate(
        items: List<Triple<String, Int, Long>>,
        customerId: String?,
        notes: String?
    ): JsonObject {
        val itemsArray = JsonArray(
            items.map { (itemId, quantity, unitPrice) ->
                buildJsonObject {
                    put("inventoryItemId", itemId)
                    put("quantity", quantity)
                    put("unitPrice", EntityMapper.tomanToRial(unitPrice).toString())
                }
            }
        )
        return buildJsonObject {
            put("items", itemsArray)
            if (!customerId.isNullOrBlank()) put("customerId", customerId)
            if (!notes.isNullOrBlank()) put("notes", notes)
        }
    }

    /** method یکی از: cash | card | transfer | credit */
    fun invoicePay(invoiceId: String, amount: Long, method: String, notes: String? = null): JsonObject =
        buildJsonObject {
            put("invoiceId", invoiceId)
            put("amount", EntityMapper.tomanToRial(amount).toString())
            put("method", method)
            if (!notes.isNullOrBlank()) put("notes", notes)
        }
}
