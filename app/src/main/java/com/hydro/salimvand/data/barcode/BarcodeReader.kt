package com.hydro.salimvand.data.barcode

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer

/**
 * یک بارکد خوانده‌شده.
 *
 * @param text محتوای بارکد (برای EAN/UPC ارقام، برای QR هر متنی)
 * @param format فرمت تشخیص‌داده‌شده — فقط برای نمایش به کاربر
 */
data class DecodedBarcode(
    val text: String,
    val format: String
)

/**
 * خواندن بارکد از فریم خام دوربین با ZXing.
 *
 * چرا NV21 خام و نه Bitmap: صفحهٔ Y در فریم NV21 عملاً همان تصویر خاکستری است، پس
 * مستقیم به ZXing داده می‌شود؛ تبدیل به Bitmap در هر فریم، روی گوشی‌های متوسط
 * کند و پرمصرف است.
 *
 * چرخش: `PlanarYUVLuminanceSource` در ZXing 3.5 دیگر از چرخش پشتیبانی نمی‌کند، پس
 * خودمان فریم را می‌چرخانیم. بافر چرخش یک‌بار ساخته و بین فریم‌ها بازاستفاده
 * می‌شود تا فشار روی GC صفر باشد. این کلاس **تک‌رشته‌ای** است (یک نمونه برای هر
 * دوربین) چون بافر مشترک دارد.
 *
 * ترتیب تلاش برای هر فریم: نوار میانی (سریع‌تر، مثل بارکدخوان فروشگاهی) و بعد کل
 * فریم (برای وقتی بارکد گوشهٔ تصویر است).
 */
class BarcodeReader {

    /** بافر کمکی برای فریم چرخیده — میان فریم‌ها بازاستفاده می‌شود */
    private var rotatedBuffer = ByteArray(0)

    /**
     * @param yPlane صفحهٔ روشنایی (اولین `width * height` بایت فریم NV21)
     * @param rotationDegrees چرخش پادساعت‌گرد لازم برای صاف‌شدن تصویر (خروجی محاسبهٔ دوربین)
     * @param bandFraction نسبت ارتفاع نوار میانی برای تلاش اول (۰.۳ تا ۱)
     */
    fun decodeYuv(
        yPlane: ByteArray,
        width: Int,
        height: Int,
        rotationDegrees: Int = 0,
        bandFraction: Double = 0.75
    ): DecodedBarcode? {
        if (width <= 0 || height <= 0) return null
        if (yPlane.size < width * height) return null
        val rotation = normalizeRotation(rotationDegrees)
        var frame = yPlane
        var frameWidth = width
        var frameHeight = height
        if (rotation != 0) {
            // نود درجه: ابعاد عوض نمی‌شود؛ ۹۰/۲۷۰: عرض و ارتفاع جابه‌جا می‌شوند
            val rotatedWidth = if (rotation == 180) width else height
            val rotatedHeight = if (rotation == 180) height else width
            val needed = rotatedWidth * rotatedHeight
            if (rotatedBuffer.size < needed) rotatedBuffer = ByteArray(needed)
            rotateInto(yPlane, width, height, rotation, rotatedBuffer)
            frame = rotatedBuffer
            frameWidth = rotatedWidth
            frameHeight = rotatedHeight
        }
        val attempts = buildList {
            add(rotation)
            // برای فریم عمودی، جهت مخالف هم امتحان می‌شود تا خواندن قطعی باشد
            if (rotation == 90) add(270) else if (rotation == 270) add(90)
        }
        for (index in attempts.indices) {
            val candidate = attempts[index]
            val buffer: ByteArray
            if (index == 0) {
                buffer = frame
            } else {
                // چرخش جهت مخالف روی همان بافر کمکی
                if (rotatedBuffer.size < width * height) rotatedBuffer = ByteArray(width * height)
                rotateInto(yPlane, width, height, candidate, rotatedBuffer)
                buffer = rotatedBuffer
                frameWidth = if (candidate == 180) width else height
                frameHeight = if (candidate == 180) height else width
            }
            // ۱) نوار میانی، ۲) کل فریم
            val bandHeight = (frameHeight * bandFraction.coerceIn(0.3, 1.0))
                .toInt().coerceIn(1, frameHeight)
            val bandTop = (frameHeight - bandHeight) / 2
            decodeRegion(buffer, frameWidth, frameHeight, bandTop, bandHeight)?.let { return it }
            decodeRegion(buffer, frameWidth, frameHeight, 0, frameHeight)?.let { return it }
        }
        return null
    }

    private fun decodeRegion(
        data: ByteArray,
        width: Int,
        height: Int,
        top: Int,
        regionHeight: Int
    ): DecodedBarcode? {
        if (regionHeight <= 0 || top < 0 || top + regionHeight > height) return null
        val source = PlanarYUVLuminanceSource(data, width, height, 0, top, width, regionHeight, false)
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        return try {
            val result = MultiFormatReader().decode(bitmap, HINTS)
            val text = result.text?.trim().orEmpty()
            if (text.isEmpty()) null else DecodedBarcode(text, result.barcodeFormat?.name ?: "")
        } catch (e: Exception) {
            // NotFoundException/ChecksumException/FormatException = این ناحیه بارکد نداشت
            null
        }
    }

    /**
     * چرخش پادساعت‌گرد صفحهٔ Y به بافر مقصد.
     * - ۹۰: پیکسل (x,y) → (y, width-1-x) و ابعاد مقصد (height × width)
     * - ۲۷۰ (معادل ۹۰ ساعت‌گرد): (x,y) → (height-1-y, x)
     * - ۱۸۰: (x,y) → (width-1-x, height-1-y)
     */
    private fun rotateInto(src: ByteArray, width: Int, height: Int, degrees: Int, dst: ByteArray) {
        when (degrees) {
            90 -> {
                // مقصد: عرض = height، ارتفاع = width
                for (y in 0 until height) {
                    val srcRow = y * width
                    for (x in 0 until width) {
                        dst[(width - 1 - x) * height + y] = src[srcRow + x]
                    }
                }
            }
            270 -> {
                for (y in 0 until height) {
                    val srcRow = y * width
                    val shift = height - 1 - y
                    for (x in 0 until width) {
                        dst[x * height + shift] = src[srcRow + x]
                    }
                }
            }
            180 -> {
                val last = width * height - 1
                for (i in 0 until width * height) {
                    dst[last - i] = src[i]
                }
            }
        }
    }

    private fun normalizeRotation(degrees: Int): Int {
        val normalized = ((degrees % 360) + 360) % 360
        return if (normalized == 90 || normalized == 180 || normalized == 270) normalized else 0
    }

    companion object {
        /** فرمت‌های رایج: بارکد کالا (EAN/UPC/Code128/Code39/ITF) و کدهای QR/DataMatrix */
        private val FORMATS = listOf(
            BarcodeFormat.EAN_13,
            BarcodeFormat.EAN_8,
            BarcodeFormat.UPC_A,
            BarcodeFormat.UPC_E,
            BarcodeFormat.CODE_128,
            BarcodeFormat.CODE_39,
            BarcodeFormat.CODE_93,
            BarcodeFormat.ITF,
            BarcodeFormat.CODABAR,
            BarcodeFormat.QR_CODE,
            BarcodeFormat.DATA_MATRIX,
            BarcodeFormat.PDF_417,
            BarcodeFormat.AZTEC
        )

        private val HINTS: Map<DecodeHintType, Any?> = mapOf(
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.POSSIBLE_FORMATS to FORMATS,
            DecodeHintType.CHARACTER_SET to "UTF-8"
        )
    }
}
