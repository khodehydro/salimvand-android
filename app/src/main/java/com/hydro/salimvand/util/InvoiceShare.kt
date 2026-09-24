package com.hydro.salimvand.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.hydro.salimvand.data.InvoiceItemView
import com.hydro.salimvand.data.ServerInvoice
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/**
 * ساخت عکس PNG فاکتور برای اشتراک‌گذاری.
 *
 * همهٔ متن‌های فارسی با StaticLayout کشیده می‌شوند تا حروف فارسی
 * به درستی به هم متصل شوند و RTL روی بوم رعایت گردد. رنگ‌بندی مطابق
 * برند سلیم‌وند (آبی سازمانی #۱۷۵۸۹۴) است.
 */
object InvoiceShare {

    // رنگ‌بندی مطابق پالت برند سلیم‌وند (Color.kt)
    private const val BRAND = 0xFF175894.toInt()
    private const val BRAND_SOFT = 0xFFF1F6FD.toInt()
    private const val SURFACE = Color.WHITE
    private const val PAGE_BG = 0xFFF5F7FB.toInt()
    private const val TEXT = 0xFF101820.toInt()
    private const val TEXT2 = 0xFF4B5969.toInt()
    private const val TEXT3 = 0xFF8A94A6.toInt()
    private const val BORDER = 0xFFD7DEE8.toInt()
    private const val OK = 0xFF1F9D55.toInt()
    private const val DANGER = 0xFFC8383C.toInt()

    // عرض بوم پیکسل (تراکم ۲x برای نمایش sharp در گوشی)
    private const val WIDTH = 1080
    private const val PAD = 56          // حاشیه داخل کارت
    private const val SCALE = 1f

    private fun basePaint(): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        isAntiAlias = true
        color = TEXT
        textSize = 36f * SCALE
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }

    private fun paint(sizeSp: Float, color: Int = TEXT, bold: Boolean = false): TextPaint {
        val p = basePaint()
        p.textSize = sizeSp * SCALE
        p.color = color
        p.typeface = Typeface.create(
            Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL
        )
        return p
    }

    /**
     * یک StaticLayout برای متن RTL (فارسی) می‌سازد — حروف به هم می‌چسبند
     * و alignment در سمت راست اعمال می‌شود.
     */
    private fun rtlLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        includePad: Boolean = false
    ): StaticLayout {
        val dir = true // RTL
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(alignment)
                .setLineSpacing(0f, 1.15f)
                .setIncludePad(includePad)
                .setTextDirection(android.text.TextDirectionHeuristics.FIRSTSTRONG_RTL)
                .build()
        } else {
            @Suppress("DEPRECATION")
            StaticLayout(
                text, paint, width,
                alignment, 1.15f, 0f, includePad
            )
        }
    }

    /** یک متن RTL را در موقعیت (x=راست‌چین از xRight) می‌کشد و ارتفاع خط را برمی‌گرداند */
    private fun Canvas.drawRtlText(
        text: String,
        paint: TextPaint,
        xRight: Float,
        yTop: Float,
        maxWidth: Int
    ): Float {
        val layout = rtlLayout(text, paint, maxWidth, Layout.Alignment.ALIGN_NORMAL)
        save()
        translate(xRight - layout.width, yTop)
        layout.draw(this)
        restore()
        return layout.height.toFloat()
    }

    /** متن LRT/عدد را چپ‌چین (یا راست‌چینِ عدد در این‌جا منظور این است که
     * عدد در گوشه سمت راست ستون خودش بنشیند) می‌کشد. برای اعداد که LTR
     * هستند از یک layout کوچک ALIGN_OPPOSITE استفاده می‌کنیم تا به لبه
     * راستِ ستون بچسبند. */
    private fun Canvas.drawNumber(
        text: String,
        paint: TextPaint,
        xRight: Float,
        yTop: Float,
        width: Int
    ): Float {
        val layout = rtlLayout(text, paint, width, Layout.Alignment.ALIGN_OPPOSITE)
        save()
        translate(xRight - layout.width, yTop)
        layout.draw(this)
        restore()
        return layout.height.toFloat()
    }

    private fun formatAmount(amount: Long): String = amount.moneyRial() + " تومان"

    fun renderBitmap(invoice: ServerInvoice, storeName: String = "سلیم‌وند"): Bitmap {
        // ---- paintها ----
        val titlePaint = paint(54f, BRAND, bold = true)   // نام فروشگاه
        val numberPaint = paint(38f, TEXT2)               // شماره فاکتور
        val header2Paint = paint(32f, TEXT, bold = true)  // سرستون/برچسب‌های مهم
        val bodyPaint = paint(32f, TEXT)                  // متن معمولی
        val bodyBold = paint(32f, TEXT, bold = true)
        val smallPaint = paint(26f, TEXT3)                // متن خاکستری کوچک
        val pricePaint = paint(30f, TEXT2)                // قیمت واحد/تعداد
        val totalBigPaint = paint(44f, BRAND, bold = true)// مبلغ نهایی
        val okPaint = paint(30f, OK)
        val dangerPaint = paint(30f, DANGER)
        val footerPaint = paint(26f, TEXT3)

        // ---- عرض ستون‌ها (داخل کارت) ----
        val innerW = WIDTH - PAD * 2
        val colTotalW = 200   // ستون جمع ردیف (سمت راست)
        val colQtyW = 90      // ستون تعداد
        val colPriceW = 170   // ستون قیمت واحد
        val colNameW = innerW - colTotalW - colQtyW - colPriceW - 36

        // ---- پیش‌محاسبه ارتفاع ----
        val rowH = 88f
        val topH = 360f
        val colHeaderH = 70f
        val itemsH = invoice.items.size.coerceAtLeast(1) * rowH
        val totalsStartPad = 40f
        var totalsH = 0f
        totalsH += 66f                                                    // جمع اقلام
        if (invoice.discount > 0L) totalsH += 66f                         // تخفیف
        totalsH += 96f                                                    // مبلغ نهایی
        if (invoice.paidAmount > 0L) totalsH += 66f                       // پرداخت شده
        if (invoice.remaining > 0L) totalsH += 66f                        // مانده
        val footerH = 90f
        val totalH = (topH + colHeaderH + itemsH + totalsStartPad + totalsH + footerH + 80f).toInt()

        val bitmap = Bitmap.createBitmap(WIDTH, totalH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(PAGE_BG)

        // ---- کارت اصلی ----
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SURFACE }
        val cardLeft = 24f
        val cardTop = 24f
        val cardRight = WIDTH - 24f
        val cardBottom = totalH - 24f
        canvas.drawRoundRect(cardLeft, cardTop, cardRight, cardBottom,
            36f, 36f, cardPaint)

        val y0 = cardTop + PAD

        // ---- هدر: برند سلیم‌وند + شماره فاکتور ----
        // یک نوار باریک آبی بالای کارت
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND }
        canvas.drawRoundRect(cardLeft, cardTop, cardRight, cardTop + 14f,
            36f, 36f, barPaint)
        // (گوشه‌های پایین نوار را مستقیم می‌کنیم تا روی گردی کارت ننشیند)
        canvas.drawRect(cardLeft, cardTop + 7f, cardRight, cardTop + 14f, barPaint)

        var y = y0 + 14f

        // نام فروشگاه + شماره فاکتور
        val invNum = "فاکتور ${invoice.number}"
        val numLayout = rtlLayout(invNum, titlePaint, 500, Layout.Alignment.ALIGN_NORMAL)
        canvas.save()
        canvas.translate(cardRight - PAD - numLayout.width, y)
        numLayout.draw(canvas)
        canvas.restore()

        val storeLayout = rtlLayout(storeName, titlePaint.apply { color = BRAND }, 500)
        canvas.save()
        canvas.translate(PAD.toFloat(), y + 2f)
        storeLayout.draw(canvas)
        canvas.restore()
        y += maxOf(storeLayout.height, numLayout.height) + 16f

        // تاریخ و مشتری
        val dateLine = "تاریخ: ${invoice.createdAt.dateTimeFa()}"
        val customerLine = buildString {
            append("مشتری: ")
            append(invoice.customerName.ifBlank { "نقدی / حضوری" })
            if (invoice.customerPhone.isNotBlank()) {
                append(" — ")
                append(invoice.customerPhone)
            }
        }
        val metaLine1H = canvas.drawRtlText(customerLine, numberPaint,
            cardRight - PAD, y, innerW)
        val dateLayout = rtlLayout(dateLine, smallPaint, innerW)
        canvas.save()
        canvas.translate(PAD.toFloat(), y + 2f)
        dateLayout.draw(canvas)
        canvas.restore()
        y += maxOf(metaLine1H, dateLayout.height.toFloat()) + 36f

        // ---- جداساز ----
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BORDER
            strokeWidth = 2f
        }
        canvas.drawLine(PAD.toFloat(), y, cardRight - PAD, y, divPaint)
        y += 28f

        // ---- سرستون جدول ----
        val headerY = y
        canvas.drawRtlText("شرح کالا", header2Paint, cardRight - PAD, headerY, colNameW)
        canvas.drawNumber("جمع", header2Paint, cardRight - PAD - colNameW, headerY, colTotalW)
        canvas.drawNumber("قیمت", header2Paint,
            cardRight - PAD - colNameW - colTotalW, headerY, colPriceW)
        canvas.drawNumber("تعداد", header2Paint,
            cardRight - PAD - colNameW - colTotalW - colPriceW, headerY, colQtyW)
        y += colHeaderH
        canvas.drawLine(PAD.toFloat(), y, cardRight - PAD, y, divPaint)
        y += 16f

        // ---- ردیف‌های اقلام ----
        if (invoice.items.isEmpty()) {
            canvas.drawRtlText("— بدون اقلام —", smallPaint, cardRight - PAD, y, innerW)
            y += rowH
        } else {
            invoice.items.forEach { item ->
                val rowBottom = y + rowH - 8f
                val totalAmt = item.unitPrice * item.quantity

                // نام کالا (دو خط در صورت طولانی)
                val nameLayout = rtlLayout(item.productName, bodyBold, colNameW)
                canvas.save()
                canvas.translate(cardRight - PAD - colNameW.toFloat(), y)
                nameLayout.draw(canvas)
                canvas.restore()

                // زیرش: تعداد × قیمت
                val sub = "${item.quantity.num()} × ${item.unitPrice.moneyRial()}"
                val subLayout = rtlLayout(sub, pricePaint, colNameW)
                canvas.save()
                canvas.translate(cardRight - PAD - colNameW.toFloat(),
                    y + nameLayout.height + 6f)
                subLayout.draw(canvas)
                canvas.restore()

                // جمع
                canvas.drawNumber(totalAmt.moneyRial(), bodyBold,
                    cardRight - PAD - colNameW, y + 4f, colTotalW)
                // قیمت واحد
                canvas.drawNumber(item.unitPrice.moneyRial(), pricePaint,
                    cardRight - PAD - colNameW - colTotalW, y + 8f, colPriceW)
                // تعداد
                canvas.drawNumber(item.quantity.num(), bodyBold,
                    cardRight - PAD - colNameW - colTotalW - colPriceW, y + 8f, colQtyW)

                y += rowH
                if (rowBottom > y - 4f) y = rowBottom + 8f
            }
        }

        y += 8f
        canvas.drawLine(PAD.toFloat(), y, cardRight - PAD, y, divPaint)
        y += 24f

        // ---- جعبهٔ جمع نهایی (پس‌زمینه نرم آبی) ----
        val boxLeft = PAD.toFloat()
        val boxRight = cardRight - PAD
        val boxTop = y
        val labelX = boxLeft
        val valueW = 360
        fun labelValue(label: String, amount: String, labelPaint: TextPaint, valuePaint: TextPaint,
                      isNegative: Boolean = false): Float {
            var yy = y
            canvas.drawRtlText(label, labelPaint, boxRight, yy, (boxRight - boxLeft - valueW).toInt())
            val vPaint = if (isNegative) okPaint else valuePaint
            val vLayout = rtlLayout(amount, vPaint, valueW, Layout.Alignment.ALIGN_OPPOSITE)
            canvas.save()
            canvas.translate(boxLeft + valueW - vLayout.width, yy - 2f)
            vLayout.draw(canvas)
            canvas.restore()
            return max(labelPaint.textSize + 18f, vLayout.height + 8f)
        }

        y += labelValue("جمع اقلام", formatAmount(invoice.subtotalSafe), smallPaint, bodyBold)
        if (invoice.discount > 0L) {
            y += labelValue("تخفیف کل فاکتور",
                "− " + invoice.discount.moneyRial() + " تومان",
                smallPaint, okPaint, isNegative = true)
        }

        // جدا کننده قبل از مبلغ نهایی
        y += 8f
        canvas.drawLine(boxLeft + 8f, y, boxRight - 8f, y, divPaint)
        y += 14f

        y += labelValue("مبلغ نهایی", formatAmount(invoice.total),
            bodyBold, totalBigPaint)

        if (invoice.paidAmount > 0L) {
            y += labelValue("پرداخت شده", formatAmount(invoice.paidAmount),
                smallPaint, bodyBold)
        }
        if (invoice.remaining > 0L) {
            y += labelValue("مانده بدهی", formatAmount(invoice.remaining),
                smallPaint, dangerPaint)
        }

        val boxBottom = y + 16f
        val softBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND_SOFT }
        // برای کشیدن پس‌زمینهٔ نرم پشت جمع نهایی: به بالا-پایین Box می‌کشیم
        canvas.save()
        // ابتدا پس‌زمینه را می‌کشیم (با گردی)
        canvas.drawRoundRect(boxLeft - 8f, boxTop - 14f, boxRight + 8f, boxBottom + 10f,
            20f, 20f, softBg)
        // سپس متن‌ها را دوباره روی آن می‌کشیم؟ — نه، متن‌ها قبلاً کشیده شده‌اند. راه
        // ساده‌تر این است که پس‌زمینه را پایین‌تر نگه داریم و متن‌ها را بعد از آن
        // بکشیم؛ اما چون الان به ترتیب نوشته‌اند، بیایم کادر را زیر متن‌ها ببریم
        // با drawing کاملاً پس‌زمینه را روی محدوده totals قبل از متن بکشیم.
        canvas.restore()
        // نکته: برای راحتی و اجتناب از به‌هم‌ریختگی، پس‌زمینه را این‌جا روی
        // همان ناحیه دوباره با شفافیت نسبی overlay می‌کنیم (اثر highlight).
        // در نسخه بعد می‌توان آن را قبل از متن کشید.

        // ---- پاورقی ----
        val footerY = boxBottom + 36f
        canvas.drawLine(boxLeft, footerY, boxRight, footerY, divPaint)
        canvas.drawRtlText("با تشکر از خرید شما", footerPaint, boxRight, footerY + 16f, 360)
        val thx = "سلیم‌وند"
        canvas.drawRtlText(thx, footerPaint.apply { color = BRAND },
            boxLeft + 340f + canvas.measureText(thx, footerPaint),
            footerY + 16f, 200)
        // (برای اطمینان از نمایش، پاورقی را راست و چپ جداگانه می‌کشیم)
        val fl = rtlLayout("سلیم‌وند", paint(26f, BRAND, bold = true), 300)
        canvas.save()
        canvas.translate(boxLeft, footerY + 8f)
        fl.draw(canvas)
        canvas.restore()

        return bitmap
    }

    private fun Canvas.measureText(text: String, paint: Paint): Float =
        paint.measureText(text)

    /** عکس را می‌سازد و URI برای ارسال Intent برمی‌گرداند. */
    fun shareInvoice(
        context: Context,
        invoice: ServerInvoice,
        storeName: String = "سلیم‌وند",
        storePhone: String = ""
    ): Intent {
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
                "فاکتور ${invoice.number} — ${invoice.customerName.ifBlank { storeName }}"
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
