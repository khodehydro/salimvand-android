package com.hydro.salimvand

import com.hydro.salimvand.data.remote.OperationPayloads
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** تست قرارداد Payload عملیات‌ها با سرور (بک‌اند 5d71ef4) */
class OperationPayloadsTest {

    @Test
    fun `موجودی دریافت و اصلاح`() {
        val receive = OperationPayloads.inventoryReceive("item-1", 10, "دریافت از تأمین‌کننده")
        assertEquals("item-1", receive.getValue("itemId").jsonPrimitive.content)
        assertEquals(10, receive.getValue("quantity").jsonPrimitive.content.toInt())

        // اصلاح، دلتاست (مثبت یا منفی)
        val adjust = OperationPayloads.inventoryAdjust("item-1", -2, "کسری شمارش")
        assertEquals(-2, adjust.getValue("quantity").jsonPrimitive.content.toInt())
    }

    @Test
    fun `انتقال فقط شناسه مقصد دارد`() {
        val transfer = OperationPayloads.inventoryTransfer("item-1", "loc-9")
        assertEquals("loc-9", transfer.getValue("locationId").jsonPrimitive.content)
        assertNull(transfer["quantity"])
        // بدون انتخاب سبد، فیلد اصلاً ارسال نمی‌شود (سازگار با سرور قدیمی)
        assertNull(transfer["basketId"])
    }

    @Test
    fun `انتقال با سبد مقصد basketId را می‌فرستد`() {
        val transfer = OperationPayloads.inventoryTransfer("item-1", "loc-9", "bas-2")
        assertEquals("loc-9", transfer.getValue("locationId").jsonPrimitive.content)
        assertEquals("bas-2", transfer.getValue("basketId").jsonPrimitive.content)
    }

    @Test
    fun `انتقال با basketId خالی فیلد را حذف می‌کند`() {
        val transfer = OperationPayloads.inventoryTransfer("item-1", "loc-9", "")
        assertNull(transfer["basketId"])
        val transferNull = OperationPayloads.inventoryTransfer("item-1", "loc-9", null)
        assertNull(transferNull["basketId"])
    }

    @Test
    fun `ایجاد فاکتور با قیمت ریال رشته‌ای`() {
        val payload = OperationPayloads.invoiceCreate(
            items = listOf(Triple("item-1", 2, 2_450_000L)),
            customerId = "c-1",
            notes = "ثبت از اندروید"
        )
        val items = payload.getValue("items").jsonArray
        assertEquals(1, items.size)
        val first = items[0].jsonObject
        assertEquals("item-1", first.getValue("inventoryItemId").jsonPrimitive.content)
        assertEquals(2, first.getValue("quantity").jsonPrimitive.content.toInt())
        assertEquals("2450000", first.getValue("unitPrice").jsonPrimitive.content)
        assertEquals("c-1", payload.getValue("customerId").jsonPrimitive.content)
    }

    @Test
    fun `فاکتور حضوری نام و موبایل می‌فرستد نه شناسه نامعتبر`() {
        val payload = OperationPayloads.invoiceCreate(
            items = listOf(Triple("item-1", 1, 1_000_000L)),
            customerId = null,
            notes = null,
            customerName = "حسن رضایی",
            customerMobile = "09123456789"
        )
        assertNull(payload["customerId"])
        assertEquals("حسن رضایی", payload.getValue("customerName").jsonPrimitive.content)
        assertEquals("09123456789", payload.getValue("customerMobile").jsonPrimitive.content)
        assertNull(payload["customerPhone"])
    }

    @Test
    fun `ویرایش محصول فقط فیلدهای قابل ذخیره در کاتالوگ را می‌فرستد`() {
        val fields = mapOf("name" to "نام جدید", "sellPrice" to "۲۴۵٬۰۰۰", "status" to "active")
        val payload = OperationPayloads.productUpdate("p-1", fields)
        assertEquals("p-1", payload.getValue("productId").jsonPrimitive.content)
        assertEquals("نام جدید", payload.getValue("name").jsonPrimitive.content)
        assertEquals("active", payload.getValue("status").jsonPrimitive.content)
        // sellPrice متعلق به InventoryItem است و Backend آن را در product.update اعمال نمی‌کند.
        assertNull(payload["sellPrice"])
        assertEquals(setOf("sellPrice"), OperationPayloads.unsupportedInventoryProductFields(fields))
    }

    @Test
    fun `ایجاد مشتری با نام، موبایل، آدرس و توضیحات`() {
        val payload = OperationPayloads.customerCreate(
            name = "رضا",
            mobile = "09120000000",
            address = "تهران، خیابان آزادی",
            notes = "مشتری تعمیرگاه"
        )
        assertEquals("رضا", payload.getValue("name").jsonPrimitive.content)
        assertEquals("09120000000", payload.getValue("mobile").jsonPrimitive.content)
        assertEquals("تهران، خیابان آزادی", payload.getValue("address").jsonPrimitive.content)
        assertEquals("مشتری تعمیرگاه", payload.getValue("notes").jsonPrimitive.content)
    }

    @Test
    fun `آدرس خالی در payload مشتری برای پاک کردن فیلد ارسال می‌شود`() {
        val payload = OperationPayloads.customerCreate(
            name = "رضا",
            mobile = "09120000000",
            address = "",
            notes = null
        )
        // آدرس صریحاً خالی ارسال می‌شود تا سرور آن را پاک کند (قرارداد بک‌اند)
        assertEquals("", payload.getValue("address").jsonPrimitive.content)
        // notes وقتی null باشد اصلاً ارسال نمی‌شود → بدون تغییر
        assertNull(payload["notes"])
    }

    @Test
    fun `صدور فاکتور شامل customerAddress snapshot می‌شود`() {
        val payload = OperationPayloads.invoiceCreate(
            items = listOf(Triple("item-1", 1, 1_000_000L)),
            customerId = null,
            notes = null,
            customerName = "حسن رضایی",
            customerMobile = "09123456789",
            customerAddress = "تهران، پلاک ۱۲"
        )
        assertEquals("حسن رضایی", payload.getValue("customerName").jsonPrimitive.content)
        assertEquals("09123456789", payload.getValue("customerMobile").jsonPrimitive.content)
        assertEquals("تهران، پلاک ۱۲", payload.getValue("customerAddress").jsonPrimitive.content)
    }

    @Test
    fun `پرداخت اعتباری شامل آرایه checks می‌شود`() {
        val payload = OperationPayloads.invoicePay(
            "inv-1", 1_000_000L, "credit",
            checks = listOf(
                com.hydro.salimvand.data.remote.PayCheck(
                    checkNumber = "123", bank = "ملی", amountRial = 600_000L, dueDate = "2026-10-01"
                ),
                com.hydro.salimvand.data.remote.PayCheck(amountRial = 400_000L, dueDate = "2026-11-01")
            )
        )
        val checks = payload.getValue("checks").jsonArray
        assertEquals(2, checks.size)
        assertEquals("600000", (checks[0] as JsonObject)["amount"]!!.jsonPrimitive.content)
        assertEquals("2026-11-01", (checks[1] as JsonObject)["dueDate"]!!.jsonPrimitive.content)
    }

    @Test
    fun `برای روش غیرچکی checks ارسال نمی‌شود`() {
        val payload = OperationPayloads.invoicePay(
            "inv-1", 1_000_000L, "cash",
            checks = listOf(
                com.hydro.salimvand.data.remote.PayCheck(amountRial = 1_000_000L, dueDate = "2026-10-01")
            )
        )
        assertEquals(false, payload.containsKey("checks"))
    }

    @Test
    fun `اعتبارسنجی چک‌های پرداخت اعتباری`() {
        val valid = listOf(
            com.hydro.salimvand.data.remote.PayCheck(amountRial = 1_000_000L, dueDate = "2030-10-01")
        )
        assertNull(OperationPayloads.validateChecks(valid, 1_000_000L))
        assertEquals(false, OperationPayloads.validateChecks(emptyList(), 1_000_000L) == null)
        assertEquals(false, OperationPayloads.validateChecks(valid, 999_000L) == null)
        val badDate = listOf(
            com.hydro.salimvand.data.remote.PayCheck(amountRial = 1_000_000L, dueDate = "01/10/2026")
        )
        assertEquals(false, OperationPayloads.validateChecks(badDate, 1_000_000L) == null)
        // تاریخ گذشته (قبل از امروز ایران) با پیام دقیق قرارداد رد می‌شود
        val past = listOf(
            com.hydro.salimvand.data.remote.PayCheck(amountRial = 1_000_000L, dueDate = "2020-01-01")
        )
        assertEquals(
            "تاریخ سررسید چک نمی‌تواند گذشته باشد.",
            OperationPayloads.validateChecks(past, 1_000_000L)
        )
    }

    @Test
    fun `پرداخت فاکتور با مبلغ ریال و روش مجاز`() {
        val payload = OperationPayloads.invoicePay("inv-1", 5_000_000L, "cash")
        assertEquals("inv-1", payload.getValue("invoiceId").jsonPrimitive.content)
        assertEquals("5000000", payload.getValue("amount").jsonPrimitive.content)
        assertEquals("cash", payload.getValue("method").jsonPrimitive.content)
    }

    @Test
    fun `ایجاد محصول فقط قرارداد کاتالوگ را می‌فرستد`() {
        val payload = OperationPayloads.productCreate(
            name = "  لنت ترمز  ",
            categoryId = "category-1",
            partNumber = null,
            description = null,
            status = "active"
        )
        assertEquals("لنت ترمز", payload.getValue("name").jsonPrimitive.content)
        assertEquals("category-1", payload.getValue("categoryId").jsonPrimitive.content)
        assertNull(payload["partNumber"])
        assertNull(payload["barcode"])
        assertNull(payload["buyPrice"])
        assertNull(payload["sellPrice"])
        assertNull(payload["initialStock"])
        assertNull(payload["locationId"])
        assertNull(payload["minStock"])
        assertEquals("active", payload.getValue("status").jsonPrimitive.content)
    }

    @Test
    fun `ایجاد محصول تامین‌کنندهٔ پیش‌فرض و override هر قلم را می‌فرستد`() {
        val payload = OperationPayloads.productCreate(
            name = "لنت ترمز",
            categoryId = "category-1",
            partNumber = null,
            description = null,
            supplierId = "supplier-default",
            items = listOf(
                OperationPayloads.InventoryDraft(supplierId = "supplier-specific"),
                OperationPayloads.InventoryDraft()
            )
        )
        assertEquals("supplier-default", payload.getValue("supplierId").jsonPrimitive.content)
        val items = payload.getValue("items").jsonArray
        assertEquals("supplier-specific", items[0].jsonObject.getValue("supplierId").jsonPrimitive.content)
        assertNull(items[1].jsonObject["supplierId"])
    }

    @Test
    fun `ایجاد محصول قفسه و سبد هر قلم را در items می‌فرستد`() {
        val payload = OperationPayloads.productCreate(
            name = "لنت ترمز",
            categoryId = "category-1",
            partNumber = null,
            description = null,
            status = "active",
            items = listOf(
                OperationPayloads.InventoryDraft(
                    brandId = "brand-1",
                    salePrice = 2_450_000L,
                    locationId = "loc-11",
                    basketId = "bas-2",
                    initialQuantity = 10
                ),
                OperationPayloads.InventoryDraft(
                    brandId = "brand-2",
                    locationId = "loc-11"
                    // بدون سبد → فیلد basketId در payload نیست
                )
            )
        )
        val items = payload.getValue("items").jsonArray
        assertEquals(2, items.size)
        val first = items[0].jsonObject
        assertEquals("loc-11", first.getValue("locationId").jsonPrimitive.content)
        assertEquals("bas-2", first.getValue("basketId").jsonPrimitive.content)
        val second = items[1].jsonObject
        assertEquals("loc-11", second.getValue("locationId").jsonPrimitive.content)
        assertNull(second["basketId"])
    }

    @Test
    fun `آپلود تصویر از نام multipart مورد انتظار Backend استفاده می‌کند`() {
        assertEquals("file", com.hydro.salimvand.data.remote.ApiConfig.PRODUCT_IMAGE_MULTIPART_FIELD)
    }

    @Test
    fun `تاریخ چک با ارقام فارسی به ISO ASCII نرمال می‌شود`() {
        val check = com.hydro.salimvand.data.remote.PayCheck(
            amountRial = 1_000_000L,
            dueDate = "۲۰۳۰-۱۰-۰۱"
        )
        assertEquals("2030-10-01", check.toJson().getValue("dueDate").jsonPrimitive.content)
        assertNull(OperationPayloads.validateChecks(listOf(check), 1_000_000L))
        assertEquals(true, Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(OperationPayloads.todayTehran()))
    }
}
