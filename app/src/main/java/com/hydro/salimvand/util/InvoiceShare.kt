package com.hydro.salimvand.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.hydro.salimvand.data.InvoiceItemView
import com.hydro.salimvand.data.ServerInvoice
import com.hydro.salimvand.util.dateTimeFa
import com.hydro.salimvand.util.moneyRial
import com.hydro.salimvand.util.num
import java.io.File
import java.io.FileOutputStream

/**
 * ساخت عکس PNG فاکتور برای اشتراک‌گذاری در واتساپ/تلگرام و غیره.
 *
 * تصویر مستقیماً با Canvas اندروید کشیده می‌شود و در cache/images ذخیره
 * می‌گردد تا FileProvider بتواند آن را به صورت read-only در اختیار
 * اپ‌های دیگر بگذارد.
 */
object InvoiceShare {

    private const val CARD_BG = -0x1           // White
    private const val PAGE_BG = -0xb9c68        // very light grey
    private const val TEXT = -0x101010          // near black
    private const val MUTED = -0x5d5d5e         // grey
    private const val BRAND = -0xc75300         // brand-600
    private const val LINE = -0x1e1e1f          // divider
    private const val GREEN = -0x72a600
    private const val RED = -0x387090          // هشدار قرمز

    /**
     * یک بیت‌مپ A4-like portrait (نسبت ~ √۲) از فاکتور می‌سازد.
     * هر چیزی که نیاز باشد به فارسی/لاتین در عکس ظاهر شود، از همین‌جا
     * کشیده می‌شود؛ از Paint.ALIGN_RIGHT و RTL استفاده می‌شود.
     */
    fun renderBitmap(invoice: ServerInvoice, storeName: String = "سالیم‌وند"): Bitmap {
        val width = 800
        val density = 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            isAntiAlias = true
            textSize = 28f * density
            color = TEXT
        }
        val titlePaint = Paint(paint).apply {
            textSize = 40f * density
            typeface = Typeface.DEFAULT_BOLD
            color = BRAND
        }
        val h2Paint = Paint(paint).apply {
            textSize = 30f * density
            typeface = Typeface.DEFAULT_BOLD
        }
        val smallPaint = Paint(paint).apply {
            textSize = 22f * density
            color = MUTED
        }
        val mutedPaint = Paint(paint).apply {
            color = MUTED
            textSize = 24f * density
        }
        val itemNamePaint = Paint(paint).apply { textSize = 26f * density }
        val itemPricePaint = Paint(paint).apply { textSize = 26f * density }
        val totalPaint = Paint(paint).apply {
            textSize = 34f * density
            typeface = Typeface.DEFAULT_BOLD
            color = BRAND
        }

        // ارتفاع را به صورت پویا محاسبه می‌کنیم
        val headerH = 160f * density
        val metaH = 160f * density
        val colHeaderH = 60f * density
        val itemH = 80f * density
        val itemsH = itemH * invoice.items.size.coerceAtLeast(1)
        val totalsH = 320f * density
        val footerH = 100f * density
        val padding = 40f * density
        val height = (headerH + metaH + colHeaderH + itemsH + totalsH + footerH + padding * 3).toInt() + 40

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(PAGE_BG)

        // کارت سفید اصلی
        val cardRect = Rect(20, 20, width - 20, height - 20)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CARD_BG }
        canvas.drawRoundRect(
            cardRect.left.toFloat(), cardRect.top.toFloat(),
            cardRect.right.toFloat(), cardRect.bottom.toFloat(),
            24f * density, 24f * density, cardPaint
        )

        var y = padding + 20f
        // سرصفحه: نام فروشگاه + شماره فاکتور
        canvas.drawText(storeName, padding, y + titlePaint.textSize, titlePaint)
        val invNum = "فاکتور ${invoice.number}"
        canvas.drawText(invNum, width - padding - titlePaint.measureText(invNum),
            y + titlePaint.textSize, titlePaint)

        y += titlePaint.textSize + 6f * density
        canvas.drawText("تاریخ: ${invoice.createdAt.dateTimeFa()}", padding,
            y + smallPaint.textSize, smallPaint)
        val customerLine = buildString {
            append("مشتری: ")
            append(invoice.customerName.ifBlank { "نقدی / حضوری" })
            if (invoice.customerPhone.isNotBlank()) {
                append(" — ")
                append(invoice.customerPhone)
            }
        }
        canvas.drawText(customerLine, width - padding - h2Paint.measureText(customerLine).coerceAtMost(width - padding * 2),
            y + smallPaint.textSize, smallPaint)

        y += metaH - 40f * density
        // خط جداکننده
        val linePaint = Paint().apply { color = LINE; strokeWidth = 1f * density }
        canvas.drawLine(padding, y, width - padding, y, linePaint)

        y += 30f * density
        // سرستون جدول اقلام
        canvas.drawText("شرح کالا", padding, y + h2Paint.textSize - 8f * density, h2Paint)
        val qtyW = "تعداد".let {
            canvas.drawText(it, width - padding - 320f * density - h2Paint.measureText(it),
                y + h2Paint.textSize - 8f * density, h2Paint)
            h2Paint.measureText(it)
        }
        val priceW = "قیمت".let {
            canvas.drawText(it, width - padding - 140f * density - h2Paint.measureText(it),
                y + h2Paint.textSize - 8f * density, h2Paint)
            h2Paint.measureText(it)
        }
        canvas.drawText("جمع", width - padding - h2Paint.measureText("جمع"),
            y + h2Paint.textSize - 8f * density, h2Paint)

        y += colHeaderH
        canvas.drawLine(padding, y, width - padding, y, linePaint)
        y += 18f * density

        // ردیف‌های اقلام
        if (invoice.items.isEmpty()) {
            canvas.drawText("— بدون اقلام —", padding, y + itemNamePaint.textSize, mutedPaint)
            y += itemH
        } else {
            invoice.items.forEach { item ->
                drawInvoiceItem(canvas, item, y, itemH, padding, width.toFloat(),
                    itemNamePaint, itemPricePaint, smallPaint, density)
                y += itemH
            }
        }

        y += 10f * density
        canvas.drawLine(padding, y, width - padding, y, linePaint)
        y += 30f * density

        // جمع‌بندی
        drawTotalLine(canvas, "جمع اقلام", invoice.subtotalSafe, y, padding, width.toFloat(), mutedPaint, itemPricePaint)
        y += 50f * density
        if (invoice.discount > 0L) {
            val p = Paint(itemPricePaint).apply { color = GREEN }
            drawTotalLine(canvas, "تخفیف", -invoice.discount, y, padding, width.toFloat(), mutedPaint, p)
            y += 50f * density
        }
        val finalLabel = if (invoice.hasReturns) "مبلغ نهایی (پیش از مرجوعی)" else "مبلغ نهایی"
        drawTotalLine(canvas, finalLabel, invoice.total, y, padding, width.toFloat(), h2Paint, totalPaint)
        y += 56f * density
        if (invoice.paidAmount > 0L) {
            drawTotalLine(canvas, "پرداخت شده", invoice.paidAmount, y, padding, width.toFloat(), mutedPaint, itemPricePaint)
            y += 50f * density
        }
        if (invoice.remaining > 0L) {
            val p = Paint(itemPricePaint).apply { color = RED }
            drawTotalLine(canvas, "مانده بدهی", invoice.remaining, y, padding, width.toFloat(), mutedPaint, p)
        }

        // پاورقی
        val footerY = (cardRect.bottom - footerH + 20f * density)
        canvas.drawLine(padding, footerY - 20f * density, width - padding, footerY - 20f * density, linePaint)
        canvas.drawText("با تشکر از خرید شما", padding, footerY + smallPaint.textSize, smallPaint)
        canvas.drawText("سالیم‌وند", width - padding - smallPaint.measureText("سالیم‌وند"),
            footerY + smallPaint.textSize, smallPaint)

        return bitmap
    }

    private fun drawInvoiceItem(
        canvas: Canvas,
        item: InvoiceItemView,
        y: Float,
        h: Float,
        padding: Float,
        width: Float,
        namePaint: Paint,
        pricePaint: Paint,
        smallPaint: Paint,
        density: Float
    ) {
        val lineTotal = item.unitPrice * item.quantity
        canvas.drawText(item.productName, padding, y + namePaint.textSize - 4f * density, namePaint)
        canvas.drawText(
            "${item.quantity.num()} × ${item.unitPrice.moneyRial()}",
            padding, y + namePaint.textSize + smallPaint.textSize - 2f * density,
            smallPaint
        )
        // تعداد، قیمت، جمع — در سمت راست
        val totalText = lineTotal.moneyRial()
        canvas.drawText(totalText, width - padding - pricePaint.measureText(totalText),
            y + namePaint.textSize + 8f * density - 4f * density, pricePaint)
    }

    private fun drawTotalLine(
        canvas: Canvas,
        label: String,
        amount: Long,
        y: Float,
        padding: Float,
        width: Float,
        labelPaint: Paint,
        valuePaint: Paint
    ) {
        canvas.drawText(label, padding, y + valuePaint.textSize, labelPaint)
        val sign = if (amount < 0) "− " else ""
        val valueText = sign + kotlin.math.abs(amount).moneyRial() + " تومان"
        canvas.drawText(valueText, width - padding - valuePaint.measureText(valueText),
            y + valuePaint.textSize, valuePaint)
    }

    /** عکس را می‌سازد، در cache/images ذخیره می‌کند و URI برای ارسال Intent برمی‌گرداند. */
    fun shareInvoice(context: Context, invoice: ServerInvoice, storeName: String = "سالیم‌وند"): Intent {
        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        val file = File(dir, "invoice-${invoice.number}.png")
        val bitmap = renderBitmap(invoice, storeName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "com.hydro.salimvand.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "فاکتور ${invoice.number}")
            putExtra(
                Intent.EXTRA_TEXT,
                "فاکتور ${invoice.number} — ${invoice.customerName.ifBlank { "فروشگاه" }}"
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
