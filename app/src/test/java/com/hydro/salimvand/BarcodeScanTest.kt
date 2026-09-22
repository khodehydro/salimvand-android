package com.hydro.salimvand

import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix
import com.hydro.salimvand.data.Product
import com.hydro.salimvand.data.ProductStatus
import com.hydro.salimvand.data.barcode.BarcodeCartRules
import com.hydro.salimvand.data.barcode.BarcodeCodes
import com.hydro.salimvand.data.barcode.BarcodeReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * تست اسکن بارکد: دیکودر روی تصاویر واقعی بارکد (که خود ZXing می‌سازد) امتحان
 * می‌شود تا مسیر دوربین‌→دیکود بدون نیاز به گوشی قابل اعتماد باشد؛ به‌علاوه
 * قواعد افزودن به فاکتور و نرمال‌سازی کد.
 */
class BarcodeScanTest {

    /** یک نمونه برای همهٔ تست‌های این کلاس (مثل زمان اجرا: هر دوربین یک نمونه) */
    private val reader = BarcodeReader()

    // ---------- ابزار ساخت فریم ----------

    /** چرخش ۹۰ درجهٔ ساعت‌گرد — شبیه‌سازی فریم سنسور در حالت پرتره */
    private fun rotateClockwise(src: BitMatrix): BitMatrix {
        val dst = BitMatrix(src.height, src.width)
        for (y in 0 until src.height) {
            for (x in 0 until src.width) {
                if (src.get(x, y)) dst.set(src.height - 1 - y, x)
            }
        }
        return dst
    }

    /** چرخش ۹۰ درجهٔ پادساعت‌گرد */
    private fun rotateCounterClockwise(src: BitMatrix): BitMatrix {
        val dst = BitMatrix(src.height, src.width)
        for (y in 0 until src.height) {
            for (x in 0 until src.width) {
                if (src.get(x, y)) dst.set(y, src.width - 1 - x)
            }
        }
        return dst
    }

    /** صفحهٔ Y یک فریم NV21: ۰ سیاه، ۲۵۵ سفید */
    private fun toGray(matrix: BitMatrix): ByteArray {
        val out = ByteArray(matrix.width * matrix.height)
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                out[y * matrix.width + x] = if (matrix.get(x, y)) 0 else 255.toByte()
            }
        }
        return out
    }

    /** تصویر خاکستری سفید با جای‌گذاری بارکد در مختصات دلخواه */
    private fun composeFrame(
        width: Int,
        height: Int,
        barcode: BitMatrix,
        left: Int,
        top: Int
    ): ByteArray {
        val out = ByteArray(width * height) { 255.toByte() }
        for (y in 0 until barcode.height) {
            val frameY = top + y
            if (frameY < 0 || frameY >= height) continue
            for (x in 0 until barcode.width) {
                val frameX = left + x
                if (frameX < 0 || frameX >= width) continue
                if (barcode.get(x, y)) out[frameY * width + frameX] = 0
            }
        }
        return out
    }

    private fun encode(format: BarcodeFormat, contents: String, width: Int, height: Int): BitMatrix =
        MultiFormatWriter().encode(contents, format, width, height)

    // ---------- دیکودر ----------

    @Test
    fun decodesEan13FromCameraFrame() {
        // ۱۲ رقم می‌دهیم؛ ZXing رقم کنترل را حساب می‌کند و ۱۳ رقمی خوانده می‌شود
        val matrix = encode(BarcodeFormat.EAN_13, "626000100001", 600, 240)
        val decoded = reader.decodeYuv(toGray(matrix), matrix.width, matrix.height, 0)
        assertNotNull(decoded)
        assertEquals("6260001000018", decoded!!.text)
        assertEquals("EAN_13", decoded.format)
    }

    @Test
    fun decodesEan13WhenSensorFrameIsRotated90() {
        val upright = encode(BarcodeFormat.EAN_13, "626000100001", 600, 240)
        val sensorFrame = rotateClockwise(upright) // در حافظه عمودی است
        val gray = toGray(sensorFrame)
        val decoded = reader.decodeYuv(gray, sensorFrame.width, sensorFrame.height, 90)
        assertNotNull(decoded)
        assertEquals("6260001000018", decoded!!.text)
    }

    @Test
    fun decodesEan13WhenSensorFrameIsRotated270() {
        val upright = encode(BarcodeFormat.EAN_13, "626000100001", 600, 240)
        val sensorFrame = rotateCounterClockwise(upright)
        val gray = toGray(sensorFrame)
        val decoded = reader.decodeYuv(gray, sensorFrame.width, sensorFrame.height, 270)
        assertNotNull(decoded)
        assertEquals("6260001000018", decoded!!.text)
    }

    @Test
    fun decodesBarcodeInCenterBandOfTallFrame() {
        val barcode = encode(BarcodeFormat.EAN_13, "626000100001", 600, 200)
        val frameWidth = 640
        val frameHeight = 1280
        val gray = composeFrame(
            frameWidth, frameHeight, barcode,
            left = (frameWidth - barcode.width) / 2,
            top = (frameHeight - barcode.height) / 2
        )
        val decoded = reader.decodeYuv(gray, frameWidth, frameHeight, 0, bandFraction = 0.75)
        assertNotNull(decoded)
        assertEquals("6260001000018", decoded!!.text)
    }

    @Test
    fun fallsBackToWholeFrameWhenBarcodeIsAtEdge() {
        val barcode = encode(BarcodeFormat.EAN_13, "626000100001", 600, 200)
        val frameWidth = 640
        val frameHeight = 1280
        // بارکد در لبهٔ بالای تصویر: نوار میانی (۳۰٪) آن را نمی‌بیند، کل فریم باید بگیرد
        val gray = composeFrame(frameWidth, frameHeight, barcode, left = 20, top = 4)
        val decoded = reader.decodeYuv(gray, frameWidth, frameHeight, 0, bandFraction = 0.3)
        assertNotNull(decoded)
        assertEquals("6260001000018", decoded!!.text)
    }

    @Test
    fun blankFrameDecodesNothing() {
        val gray = ByteArray(640 * 480) { 255.toByte() }
        assertNull(reader.decodeYuv(gray, 640, 480, 0))
    }

    @Test
    fun decodesCode128PartCode() {
        val matrix = encode(BarcodeFormat.CODE_128, "SKU-123456", 600, 200)
        val decoded = reader.decodeYuv(toGray(matrix), matrix.width, matrix.height, 0)
        assertNotNull(decoded)
        assertEquals("SKU-123456", decoded!!.text)
        assertEquals("CODE_128", decoded.format)
    }

    @Test
    fun decodesQrCodeText() {
        val matrix = encode(BarcodeFormat.QR_CODE, "PRD-9911", 300, 300)
        val decoded = reader.decodeYuv(toGray(matrix), matrix.width, matrix.height, 0)
        assertNotNull(decoded)
        assertEquals("PRD-9911", decoded!!.text)
        assertEquals("QR_CODE", decoded.format)
    }

    @Test
    fun rejectsTooShortBufferInsteadOfCrashing() {
        assertNull(reader.decodeYuv(ByteArray(10), 640, 480, 0))
        assertNull(reader.decodeYuv(ByteArray(0), 0, 0, 0))
    }

    // ---------- نرمال‌سازی کد ----------

    @Test
    fun variantsNormalizeSpacesHyphensAndCase() {
        val variants = BarcodeCodes.variants(" 626-000-1000014 ")
        assertTrue("6260001000014" in variants)
        val letters = BarcodeCodes.variants("sku-1234")
        assertTrue("SKU-1234" in letters)
        assertTrue("SKU1234" in letters)
    }

    @Test
    fun variantsBridgeUpcAAndEan13() {
        // برچسب ۱۲ رقمی که در کاتالوگ ۱۳ رقمی با صفر پیشوند ذخیره شده است
        assertTrue("0626000100001" in BarcodeCodes.variants("626000100001"))
        // و برعکس
        assertTrue("626000100001" in BarcodeCodes.variants("0626000100001"))
    }

    @Test
    fun variantsIgnoreEmptyInput() {
        assertTrue(BarcodeCodes.variants("   ").isEmpty())
    }

    // ---------- تطبیق با کاتالوگ ----------

    private fun product(
        id: String,
        name: String,
        barcode: String = "",
        code: String = "",
        partNumber: String = "",
        stock: Int = 5
    ) = Product(
        id = id,
        name = name,
        code = code,
        partNumber = partNumber,
        barcode = barcode,
        categoryId = "brake",
        brand = "تست",
        shelf = "A-01",
        buyPrice = 1_000_000,
        sellPrice = 1_500_000,
        stock = stock,
        minStock = 1,
        status = ProductStatus.ACTIVE
    )

    private val catalog = listOf(
        product("p1", "لنت ترمز جلو پراید", barcode = "6260001000018", code = "LNT-PRD"),
        product("p2", "فیلتر روغن پژو ۴۰۵", barcode = "6260001000025", code = "FLT-405", partNumber = "PR-405"),
        product("p3", "وایر شمع پژو ۴۰۵", code = "WR-405")
    )

    @Test
    fun matchLocalFindsProductByBarcode() {
        val found = BarcodeCodes.matchLocal("6260001000018", catalog)
        assertNotNull(found)
        assertEquals("p1", found!!.id)
    }

    @Test
    fun matchLocalFindsProductWhenScannerDropsSeparators() {
        // بارکدچخوان ممکن است کد را با فاصله/خط‌تیره بفرستد
        val found = BarcodeCodes.matchLocal("626 0001 00001-8", catalog)
        assertNotNull(found)
        assertEquals("p1", found!!.id)
    }

    @Test
    fun matchLocalFindsProductByInternalCodeOrPartNumber() {
        // QR برچسب داخلی فروشگاه: کد کالا یا شمارهٔ فنی (بدون حساسیت به بزرگی حرف)
        assertEquals("p2", BarcodeCodes.matchLocal("flt-405", catalog)?.id)
        assertEquals("p2", BarcodeCodes.matchLocal("pr-405", catalog)?.id)
    }

    @Test
    fun matchLocalReturnsNullForUnknownCode() {
        assertNull(BarcodeCodes.matchLocal("9999999999999", catalog))
    }

    @Test
    fun displayCodeShortensLongQrPayloads() {
        val short = BarcodeCodes.display("6260001000018")
        assertEquals("6260001000018", short)
        val long = BarcodeCodes.display("A".repeat(60), max = 10)
        assertEquals(10, long.length)
    }

    // ---------- قواعد افزودن به فاکتور ----------

    @Test
    fun firstScanAddsOneToInvoice() {
        val outcome = BarcodeCartRules.apply(existingQuantity = null, stock = 5)
        assertEquals(BarcodeCartRules.Outcome.Added(1), outcome)
    }

    @Test
    fun repeatedScanIncrementsSameLine() {
        // اسکن تکراری = تعداد بیشتر در همان ردیف، نه ردیف جدید
        assertEquals(BarcodeCartRules.Outcome.Incremented(2), BarcodeCartRules.apply(1, 5))
        assertEquals(BarcodeCartRules.Outcome.Incremented(3), BarcodeCartRules.apply(2, 5))
    }

    @Test
    fun scanStopsAtStockLimit() {
        assertEquals(BarcodeCartRules.Outcome.StockLimit(4), BarcodeCartRules.apply(4, 4))
    }

    @Test
    fun scanOfOutOfStockProductChangesNothing() {
        assertEquals(BarcodeCartRules.Outcome.OutOfStock, BarcodeCartRules.apply(null, 0))
        assertEquals(BarcodeCartRules.Outcome.OutOfStock, BarcodeCartRules.apply(2, 0))
    }

    @Test
    fun scanOfLineRemovedFromCartStartsOver() {
        // اگر کاربر ردیف را حذف کرده باشد، اسکن بعدی دوباره از ۱ شروع می‌کند
        assertEquals(BarcodeCartRules.Outcome.Added(1), BarcodeCartRules.apply(0, 5))
    }
}
