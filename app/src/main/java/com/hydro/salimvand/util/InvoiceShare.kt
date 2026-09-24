package com.hydro.salimvand.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.hydro.salimvand.data.InvoiceItemView
import com.hydro.salimvand.data.ServerInvoice
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/**
 * ساخت PNG فاکتور مطابق ظاهر InvoiceDocument در وب (apps/website/app/InvoiceDocument.tsx).
 *
 * ساختار:
 *   1) نوار تیره برند (brand-900 #071c30) — نام فروشگاه + «فاکتور فروش»
 *   2) کارت meta روی نوار (روی هم افتاده با margin-top منفی): شماره فاکتور + وضعیت + اطلاعات مشتری
 *   3) کارت اقلام با جدول (#، شرح، تعداد، فی، جمع)
 *   4) پایین: کارت تیره totals در سمت چپ (برای تصویر موبایل عرض کامل)
 */
object InvoiceShare {

    // پالت رنگ دقیقاً مطابق tokens وب
    private const val BRAND_900 = 0xFF071C30.toInt()  // نوار بالا + کارت totals
    private const val BRAND_600 = 0xFF175894.toInt()
    private const val BRAND_500 = 0xFF1F6FBE.toInt()
    private const val BRAND_50  = 0xFFF1F6FD.toInt()
    private const val OK       = 0xFF1F9D55.toInt()
    private const val OK_SOFT  = 0xFFE6F4EC.toInt()
    private const val WARN     = 0xFFB45309.toInt()
    private const val WARN_SOFT= 0xFFFDF0D9.toInt()
    private const val DANGER   = 0xFFC8383C.toInt()
    private const val DANGER_SOFT=0xFFFBE7E8.toInt()
    private const val SURFACE  = Color.WHITE
    private const val SURFACE_2= 0xFFF5F7FB.toInt()
    private const val PAGE_BG  = 0xFFE5EAF0.toInt()
    private const val BORDER   = 0xFFD7DEE8.toInt()
    private const val TEXT     = 0xFF071C30.toInt()
    private const val TEXT_2   = 0xFF4B5969.toInt()
    private const val TEXT_3   = 0xFF8A94A6.toInt()
    private const val WHITE    = Color.WHITE
    private const val WHITE_60 = 0x99FFFFFF.toInt()
    private const val WHITE_75 = 0xBFFFFFFF.toInt()
    private const val GREEN_TOT= 0xFF7EE2A8.toInt()  // پرداخت شده در کارت تیره
    private const val AMBER_TOT= 0xFFFFD08A.toInt()  // بدهی در کارت تیره
    private const val DASHED   = 0xFFC8D4E3.toInt()

    // عرض طراحی (مانند max-width 840px وب، اما به پیکسل 2x برای وضوح)
    private const val W = 1080
    private const val S = 1f                         // scale factor (می‌توان 1.5 گذاشت)

    private fun tp(sizeDp: Float, color: Int, bold: Boolean = false): TextPaint {
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG)
        p.isAntiAlias = true
        p.color = color
        p.textSize = sizeDp * S * 2.6f   // 2.6x ≈ dp به px در این عرض
        p.typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
        return p
    }

    /**
     * RTL StaticLayout با تنظیم جهت و فاصله خطوط مناسب فارسی.
     * خروجی یک layout راست‌چین با FIRSTSTRONG_RTL برای اتصال صحیح حروف.
     */
    private fun rtl(
        text: String,
        paint: TextPaint,
        width: Int,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        spacingMul: Float = 1.25f
    ): StaticLayout {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(align)
                .setLineSpacing(0f, spacingMul)
                .setIncludePad(false)
                .setTextDirection(android.text.TextDirectionHeuristics.FIRSTSTRONG_RTL)
                .build()
        } else {
            @Suppress("DEPRECATION")
            StaticLayout(text, paint, width, align, spacingMul, 0f, false)
        }
    }

    /** اندازه متن LTR مثل مبلغ/عدد در سمت چپ. */
    private fun ltr(
        text: String,
        paint: TextPaint,
        width: Int,
        align: Layout.Alignment = Layout.Alignment.ALIGN_OPPOSITE
    ): StaticLayout = rtl(text, paint, width, align)

    private class Ctx(val canvas: Canvas) {
        var y: Float = 0f
    }

    private fun roundRect(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float,
                          radius: Float, paint: Paint) {
        canvas.drawRoundRect(RectF(left, top, right, bottom), radius, radius, paint)
    }

    fun renderBitmap(invoice: ServerInvoice): Bitmap {
        // Paintهای ثابت
        val bandH = 170f
        val padX = 60f    // حاشیه کناری صفحه
        val gap = 36f
        val cardRadius = 32f

        // ابتدا همه بخش‌ها را می‌سازیم و سپس ارتفاع کل را محاسبه می‌کنیم.
        // برای سادگی، هر بخش با یک height() و draw() مدل می‌شود.
        // اما برای پرهیز از پیچیدگی، ابتدا همهٔ ردیف‌ها را در یک بافر مجازی
        // محاسبه می‌کنیم و در پایان یک بوم ایجاد می‌کنیم و دوباره می‌کشیم.

        // ---- paintها ----
        val bandTitleP = tp(22f, WHITE, bold = true)  // فروشگاه سلیم‌وند
        val bandSubP   = tp(12f, WHITE_75)            // فاکتور فروش آنلاین
        val pillP      = tp(12.5f, BRAND_500, bold = true)
        val metaLabelP = tp(10.5f, TEXT_3)
        val metaValueP = tp(13f, TEXT, bold = true)
        val cardHeadP  = tp(15f, TEXT, bold = true)
        val chipP      = tp(11.5f, TEXT_2)
        val thP        = tp(11f, TEXT_3)
        val idxP       = tp(12.5f, TEXT_3)
        val rowNameP   = tp(13f, TEXT, bold = true)
        val rowMetaP   = tp(11f, TEXT_2)
        val rowNumP    = tp(13f, TEXT)
        val rowBoldP   = tp(13f, TEXT, bold = true)
        val totLabelP  = tp(13f, WHITE_75)
        val totValP    = tp(13f, WHITE, bold = true)
        val bigLabelP  = tp(15f, WHITE, bold = true)
        val bigValP    = tp(22f, WHITE, bold = true)
        val paidValP   = tp(13f, GREEN_TOT, bold = true)
        val debtValP   = tp(13f, AMBER_TOT, bold = true)
        val footP      = tp(11f, TEXT_3)

        val innerW = W - 2 * padX
        val cardX0 = padX
        val cardX1 = W - padX

        // --- محاسبه ارتفاع بخش‌ها ---
        // کارت meta (سربرگ فاکتور روی نوار)
        val statusLabel = when {
            invoice.remaining <= 0L -> "تسویه شده"
            invoice.paidAmount > 0L -> "پرداخت بخشی"
            else -> "پرداخت نشده"
        }
        val statusColor = when {
            invoice.remaining <= 0L -> OK
            invoice.paidAmount > 0L -> WARN
            else -> DANGER
        }
        val statusBg = when {
            invoice.remaining <= 0L -> OK_SOFT
            invoice.paidAmount > 0L -> WARN_SOFT
            else -> DANGER_SOFT
        }
        val noText = "فاکتور شمارهٔ ${invoice.number.fa()}"
        val pillTextWidth = (innerW - 300).toInt().coerceAtLeast(200)
        val noLayout = rtl(noText, pillP, pillTextWidth)
        val statusLayout = rtl(statusLabel, tp(12f, statusColor, bold = true), 280)

        val metaTopPad = 50f
        val metaHeadH = max(noLayout.height, statusLayout.height).toFloat() + 22f
        val dividerH = 36f
        // جدول ۳ ستونی اطلاعات مشتری
        val metaPairs = mutableListOf<Pair<String, String>>()
        metaPairs += "تاریخ صدور" to invoice.createdAt.dateTimeFa()
        metaPairs += "مشتری" to invoice.customerName.ifBlank { "مشتری حضوری" }
        if (invoice.customerPhone.isNotBlank()) metaPairs += "شماره تماس" to invoice.customerPhone
        // جمع‌آوری کارت meta: ۳ ستون
        val colGap = 28f
        val metaColW = ((innerW - 2 * 14) / 3).toInt()
        var metaRows = (metaPairs.size + 2) / 3
        if (metaRows == 0) metaRows = 1
        val metaRowH = 66f
        val metaBodyH = metaRows * metaRowH
        val metaCardH = metaTopPad + metaHeadH + dividerH + metaBodyH + 50f

        // کارت اقلام
        val itemsHeadH = 70f
        val rowH = 76f
        val nRows = invoice.items.size.coerceAtLeast(1)
        val itemsCardH = itemsHeadH + nRows * rowH + 10f

        // کارت totals (تیره)
        val totPadY = 48f
        val totLineH = 58f
        var totLines = 1
        if (invoice.discount > 0L) totLines++
        // برگشتی نداریم چون displayedTotal همان total است
        totLines++ // مبلغ قابل پرداخت
        if (invoice.paidAmount > 0L) totLines++ // پرداخت‌شده
        if (invoice.remaining > 0L) totLines++ // باقی‌مانده
        val totCardH = totPadY + totLines * totLineH + 36f

        // فوتر پایین
        val footH = 70f

        val pageTopPad = 30f
        val totalH = (pageTopPad + bandH + metaCardH - 40f + gap + itemsCardH + gap + totCardH + footH + 40f).toInt()

        val bitmap = Bitmap.createBitmap(W, totalH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(PAGE_BG)

        val ctx = Ctx(canvas)
        ctx.y = pageTopPad

        // ---- ۱) نوار تیره برند ----
        val bandTop = ctx.y
        val bandBottom = bandTop + bandH
        val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND_900 }
        canvas.drawRect(0f, bandTop, W.toFloat(), bandBottom, bandPaint)

        // brand-mark (دایرهٔ س)
        val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x24FFFFFF }
        val markBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x40FFFFFF; style = Paint.Style.STROKE; strokeWidth = 2f
        }
        val markCX = padX + 28f
        val markCY = bandTop + bandH / 2f
        canvas.drawCircle(markCX, markCY, 28f, markPaint)
        canvas.drawCircle(markCX, markCY, 28f, markBorder)
        val markTextP = tp(24f, WHITE, bold = true)
        val markText = "س"
        val mtl = rtl(markText, markTextP, 120)
        canvas.save()
        canvas.translate(markCX - mtl.width / 2f, markCY - mtl.height / 2f)
        mtl.draw(canvas)
        canvas.restore()

        // نام فروشگاه + زیرعنوان
        val storeName = "فروشگاه سلیم وند"
        val storeSub = "آذین خودرو · میاندوآب"
        val snL = rtl(storeName, bandTitleP, 600)
        val ssL = rtl(storeSub, bandSubP, 600)
        canvas.save()
        canvas.translate(markCX + 44f, bandTop + 36f)
        snL.draw(canvas)
        canvas.translate(0f, snL.height + 2f)
        ssL.draw(canvas)
        canvas.restore()

        // عنوان "فاکتور فروش آنلاین" در سمت راست نوار
        val onlineTitle = "فاکتور فروش"
        val otL = rtl(onlineTitle, tp(13f, WHITE_75), 300)
        canvas.save()
        canvas.translate(cardX1 - otL.width - 6f, bandTop + bandH / 2f - otL.height / 2f)
        otL.draw(canvas)
        canvas.restore()

        ctx.y = bandBottom - 40f

        // ---- ۲) کارت meta (روی نوار) ----
        val metaLeft = cardX0
        val metaTop = ctx.y
        val metaRight = cardX1
        val metaBottom = metaTop + metaCardH
        val metaCardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SURFACE }
        val metaBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BORDER; style = Paint.Style.STROKE; strokeWidth = 2f
        }
        val metaShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x0C0B1C2F }
        roundRect(canvas, metaLeft + 4f, metaTop + 12f, metaRight + 4f, metaBottom + 12f, cardRadius, metaShadow)
        roundRect(canvas, metaLeft, metaTop, metaRight, metaBottom, cardRadius, metaCardPaint)
        roundRect(canvas, metaLeft, metaTop, metaRight, metaBottom, cardRadius, metaBorderPaint)

        // سر کارت: شماره فاکتور pill + وضعیت
        val pillPadX = 22f
        val pillPadY = 12f
        val pillH = 48f
        // pill شماره فاکتور
        val pillLeft = metaRight - pillPadX - noLayout.width - 2 * pillPadX
        val pillTop = metaTop + metaTopPad - 10f
        val pillRight = metaRight - pillPadX
        val pillBottom = pillTop + pillH
        val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND_50 }
        roundRect(canvas, pillLeft, pillTop, pillRight, pillBottom, 999f, pillBg)
        canvas.save()
        canvas.translate(pillLeft + pillPadX, pillTop + pillPadY + 2f)
        noLayout.draw(canvas)
        canvas.restore()

        // status badge
        val stRight = pillLeft - 20f
        val stPadX = 22f
        val stLeft = stRight - statusLayout.width - 2 * stPadX
        val stBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = statusBg }
        roundRect(canvas, stLeft, pillTop, stRight, pillBottom, 999f, stBg)
        val stTextP = tp(12f, statusColor, bold = true)
        val stLayout = rtl(statusLabel, stTextP, 300)
        canvas.save()
        canvas.translate(stLeft + stPadX, pillTop + pillPadY + 4f)
        stLayout.draw(canvas)
        canvas.restore()

        // خط جداکننده dashed
        val divY = pillBottom + 18f
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DASHED; strokeWidth = 2f }
        val dashOn = 16f
        val dashOff = 12f
        var x = metaLeft + 50f
        while (x < metaRight - 50f) {
            canvas.drawLine(x, divY, minOf(x + dashOn, metaRight - 50f), divY, dashPaint)
            x += dashOn + dashOff
        }

        // اطلاعات مشتری (۳ ستون)
        var infoY = divY + 28f
        val cols = 3
        val cellW = (innerW - (cols - 1) * 20f) / cols
        metaPairs.forEachIndexed { idx, (label, value) ->
            val col = idx % cols
            val row = idx / cols
            val cellX = metaRight - 50f - (col + 1) * cellW - col * 20f
            val cellY = infoY + row * metaRowH
            val labelL = rtl(label, metaLabelP, cellW.toInt())
            val valL = rtl(value, metaValueP, cellW.toInt())
            canvas.save()
            canvas.translate(cellX, cellY)
            labelL.draw(canvas)
            canvas.translate(0f, labelL.height + 6f)
            valL.draw(canvas)
            canvas.restore()
        }

        ctx.y = metaBottom + gap

        // ---- ۳) کارت اقلام ----
        val itemsTop = ctx.y
        val itemsBottom = itemsTop + itemsCardH
        val itemsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SURFACE }
        val itemsBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BORDER; style = Paint.Style.STROKE; strokeWidth = 2f
        }
        roundRect(canvas, metaLeft + 4f, itemsTop + 10f, metaRight + 4f, itemsBottom + 10f, cardRadius, metaShadow)
        roundRect(canvas, metaLeft, itemsTop, metaRight, itemsBottom, cardRadius, itemsPaint)
        roundRect(canvas, metaLeft, itemsTop, metaRight, itemsBottom, cardRadius, itemsBorder)

        // هدر کارت
        val headTitle = "اقلام فاکتور"
        val hTitle = rtl(headTitle, cardHeadP, 400)
        canvas.save()
        canvas.translate(metaLeft + 46f, itemsTop + 20f)
        hTitle.draw(canvas)
        canvas.restore()

        val chipText = "${invoice.items.size.num()} قلم"
        val chipBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SURFACE_2 }
        val chipLayout = rtl(chipText, chipP, 200)
        val chipW = chipLayout.width + 40f
        val chipLeft = metaRight - 50f - chipW
        val chipRight = metaRight - 50f
        roundRect(canvas, chipLeft, itemsTop + 18f, chipRight, itemsTop + 18f + 46f, 999f, chipBg)
        canvas.save()
        canvas.translate(chipLeft + 20f, itemsTop + 28f)
        chipLayout.draw(canvas)
        canvas.restore()

        // خط زیر هدر
        canvas.drawRect(metaLeft, itemsTop + itemsHeadH - 4f, metaRight, itemsTop + itemsHeadH - 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BORDER })

        // سرستون جدول
        val tblLeft = metaLeft + 50f
        val tblRight = metaRight - 50f
        val tblW = tblRight - tblLeft
        // ستون‌ها: #(ردیف) شرح  تعداد  فی  جمع
        val colIdxW = 70f
        val colQtyW = 110f
        val colPriceW = 180f
        val colTotalW = 200f
        val colNameW = tblW - colIdxW - colQtyW - colPriceW - colTotalW - 4 * 20f
        fun colX(index: Int /* 0=idx,1=name,2=qty,3=price,4=total */): Float {
            // RTL: rightmost is name, then qty, price, total, leftmost is idx
            return when (index) {
                4 -> tblLeft                              // جمع (left LTR)
                3 -> tblLeft + colTotalW + 20f            // فی
                2 -> tblLeft + colTotalW + colPriceW + 40f // تعداد
                1 -> tblLeft + colTotalW + colPriceW + colQtyW + 60f // شرح
                0 -> tblRight - colIdxW                    // #
                else -> tblRight
            }
        }

        val thY = itemsTop + itemsHeadH + 6f
        fun drawTh(text: String, col: Int, paint: TextPaint, w: Float) {
            val l = rtl(text, paint, w.toInt(), Layout.Alignment.ALIGN_NORMAL)
            val x = colX(col)
            canvas.save()
            canvas.translate(x, thY)
            l.draw(canvas)
            canvas.restore()
        }
        drawTh("#", 0, thP, colIdxW)
        drawTh("شرح کالا", 1, thP, colNameW)
        drawTh("تعداد", 2, thP, colQtyW)
        drawTh("فی (تومان)", 3, thP, colPriceW)
        drawTh("جمع", 4, thP, colTotalW)

        // ردیف‌های اقلام
        val items = if (invoice.items.isEmpty()) emptyList() else invoice.items
        items.forEachIndexed { i, item ->
            val rowTop = itemsTop + itemsHeadH + 20f + i * rowH
            val rowMidY = rowTop + 10f
            // خط جداکننده
            if (i > 0) {
                canvas.drawLine(tblLeft, rowTop, tblRight, rowTop,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BORDER; strokeWidth = 1f })
            }
            // شماره ردیف
            val idxText = "${i + 1}".fa()
            val idxL = rtl(idxText, idxP, colIdxW.toInt())
            canvas.save()
            canvas.translate(colX(0), rowMidY + 4f)
            idxL.draw(canvas)
            canvas.restore()
            // نام کالا + زیرش (تعداد × فی)
            val nameL = rtl(item.productName, rowNameP, colNameW.toInt())
            canvas.save()
            canvas.translate(colX(1), rowMidY)
            nameL.draw(canvas)
            val meta = "${item.quantity.num()} × ${item.unitPrice.moneyRial()}"
            val metaL = rtl(meta, rowMetaP, colNameW.toInt())
            canvas.translate(0f, nameL.height + 2f)
            metaL.draw(canvas)
            canvas.restore()
            // تعداد
            val qtyL = rtl(item.quantity.num(), rowNumP, colQtyW.toInt())
            canvas.save()
            canvas.translate(colX(2), rowMidY + 14f)
            qtyL.draw(canvas)
            canvas.restore()
            // فی
            val priceL = ltr(item.unitPrice.moneyRial(), rowNumP, colPriceW.toInt())
            canvas.save()
            canvas.translate(colX(3), rowMidY + 14f)
            priceL.draw(canvas)
            canvas.restore()
            // جمع
            val totalAmt = item.unitPrice * item.quantity
            val totL = ltr(totalAmt.moneyRial(), rowBoldP, colTotalW.toInt())
            canvas.save()
            canvas.translate(colX(4), rowMidY + 14f)
            totL.draw(canvas)
            canvas.restore()
        }

        ctx.y = itemsBottom + gap

        // ---- ۴) کارت totals تیره ----
        // در نسخه موبایل (تصویر عمودی) totals عرض کامل می‌گیرد
        val totTop = ctx.y
        val totBottom = totTop + totCardH
        val totCardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND_900 }
        val totShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x240B1C2F }
        roundRect(canvas, metaLeft + 6f, totTop + 14f, metaRight + 6f, totBottom + 14f, cardRadius, totShadow)
        roundRect(canvas, metaLeft, totTop, metaRight, totBottom, cardRadius, totCardPaint)

        var ty = totTop + totPadY
        fun totLine(label: String, value: String, labelP: TextPaint, valueP: TextPaint,
                   dashedTop: Boolean = false) {
            if (dashedTop) {
                var xx = metaLeft + 50f
                val dP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x38FFFFFF; strokeWidth = 2f
                }
                while (xx < metaRight - 50f) {
                    canvas.drawLine(xx, ty - 12f, minOf(xx + dashOn, metaRight - 50f), ty - 12f, dP)
                    xx += dashOn + dashOff
                }
            }
            val labL = rtl(label, labelP, innerW.toInt() / 2)
            val valL = ltr(value, valueP, innerW.toInt() / 2 - 30)
            canvas.save()
            canvas.translate(metaRight - 50f - labL.width, ty)
            labL.draw(canvas)
            canvas.restore()
            canvas.save()
            canvas.translate(metaLeft + 50f, ty)
            valL.draw(canvas)
            canvas.restore()
            ty += totLineH
        }

        totLine("جمع اقلام", invoice.subtotalSafe.moneyRial(), totLabelP, totValP)
        if (invoice.discount > 0L) {
            val discLabel = if (false) "تخفیف فاکتور" else "تخفیف فاکتور"
            totLine(discLabel, "− " + invoice.discount.moneyRial(), totLabelP, totValP)
        }
        totLine("مبلغ قابل پرداخت", invoice.total.moneyRial(), bigLabelP, bigValP, dashedTop = true)
        if (invoice.paidAmount > 0L) {
            totLine("پرداخت‌شده", invoice.paidAmount.moneyRial(), totLabelP, paidValP)
        }
        if (invoice.remaining > 0L) {
            totLine("باقی‌مانده (بدهی)", invoice.remaining.moneyRial(), totLabelP, debtValP)
        }

        ctx.y = totBottom + gap

        // ---- ۵) فوتر ----
        val footerText = "برای پیگیری یا پرداخت با فروشگاه سلیم وند تماس بگیرید · قیمت نهایی هنگام صدور فاکتور قطعی است."
        val fL = rtl(footerText, footP, innerW.toInt())
        canvas.save()
        canvas.translate(metaLeft, ctx.y)
        fL.draw(canvas)
        canvas.restore()

        return bitmap
    }

    /** ساخت Intent اشتراک‌گذاری برای PNG فاکتور */
    fun shareInvoice(
        context: Context,
        invoice: ServerInvoice
    ): Intent {
        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        val file = File(dir, "invoice-${invoice.number}.png")
        val bitmap = renderBitmap(invoice)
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
                "فاکتور ${invoice.number} — ${invoice.customerName.ifBlank { "فروشگاه سلیم وند" }}"
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
