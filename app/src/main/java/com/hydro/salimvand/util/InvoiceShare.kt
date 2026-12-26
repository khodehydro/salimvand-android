package com.hydro.salimvand.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import androidx.core.content.res.ResourcesCompat
import com.hydro.salimvand.R
import com.hydro.salimvand.data.InvoiceItemView
import com.hydro.salimvand.data.ServerInvoice
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * ساخت PNG فاکتور مطابق ظاهر InvoiceDocument وب.
 * ارتفاع به صورت پویا از روی محتوا محاسبه می‌شود؛ متن‌ها هرگز روی هم نمی‌افتند.
 */
object InvoiceShare {

    private const val BRAND_900 = 0xFF071C30.toInt()
    private const val BRAND_500 = 0xFF2E587D.toInt()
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
    private const val WHITE_75 = 0xBFFFFFFF.toInt()
    private const val GREEN_TOT= 0xFFB4C8DD.toInt()
    private const val AMBER_TOT= 0xFFFFD08A.toInt()
    private const val DASHED   = 0xFFC8D4E3.toInt()

    private const val W = 1080
    private const val PAD = 60f
    private const val CARD_R = 32f
    private const val DASH_ON = 16f
    private const val DASH_OFF = 12f
    private const val TALL_H = 8000

    // تایپ‌فیس استعداد (همان فونت رابط کاربری) — در renderBitmap از ریسورس‌ها بارگذاری می‌شود
    private var estedadRegular: Typeface? = null
    private var estedadBold: Typeface? = null

    private fun tp(sizeSp: Float, color: Int, bold: Boolean = false): TextPaint {
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG)
        p.isAntiAlias = true
        p.color = color
        p.textSize = sizeSp * 2.6f
        p.typeface = if (bold) {
            estedadBold ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        } else {
            estedadRegular ?: Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        return p
    }

    private fun rtl(text: String, paint: TextPaint, width: Int,
                    align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
                    spacingMul: Float = 1.25f): StaticLayout =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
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

    private fun ltr(text: String, paint: TextPaint, width: Int,
                    align: Layout.Alignment = Layout.Alignment.ALIGN_OPPOSITE): StaticLayout =
        rtl(text, paint, width, align)

    private fun roundRect(c: Canvas, l: Float, t: Float, r: Float, b: Float, radius: Float, paint: Paint) {
        c.drawRoundRect(RectF(l, t, r, b), radius, radius, paint)
    }

    private fun dashedLine(c: Canvas, x1: Float, y: Float, x2: Float, color: Int, alpha: Int = 255) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; strokeWidth = 2f; this.alpha = alpha
        }
        var x = x1
        while (x < x2) {
            c.drawLine(x, y, minOf(x + DASH_ON, x2), y, p)
            x += DASH_ON + DASH_OFF
        }
    }

    private data class StatusStyle(val label: String, val fg: Int, val bg: Int)
    private fun statusFor(invoice: ServerInvoice): StatusStyle = when {
        invoice.remaining <= 0L -> StatusStyle("تسویه شده", OK, OK_SOFT)
        invoice.paidAmount > 0L -> StatusStyle("پرداخت بخشی", WARN, WARN_SOFT)
        else -> StatusStyle("پرداخت نشده", DANGER, DANGER_SOFT)
    }

    private data class RowLays(
        val idxL: StaticLayout, val nameL: StaticLayout, val metaL: StaticLayout,
        val qtyL: StaticLayout, val priceL: StaticLayout, val totL: StaticLayout,
        val height: Float
    )
    private data class TotLine(
        val label: String, val value: String,
        val big: Boolean = false, val green: Boolean = false,
        val amber: Boolean = false, val dashed: Boolean = false
    )

    private fun colX(tblLeft: Float, tblRight: Float, idxW: Float, qtyW: Float,
                     priceW: Float, totalW: Float, nameW: Float, i: Int): Float = when (i) {
        4 -> tblLeft
        3 -> tblLeft + totalW + 20f
        2 -> tblLeft + totalW + priceW + 40f
        1 -> tblLeft + totalW + priceW + qtyW + 60f
        0 -> tblRight - idxW
        else -> tblRight
    }

    private fun paintOn(invoice: ServerInvoice, canvas: Canvas?, logo: Bitmap?): Float {
        val c = canvas ?: Canvas(Bitmap.createBitmap(W, TALL_H, Bitmap.Config.ARGB_8888).also {})
        c.drawColor(PAGE_BG)

        val bandTitleP = tp(20f, WHITE, true)
        val bandSubP = tp(11.5f, WHITE_75)
        val pillP = tp(12f, BRAND_500, true)
        val metaLabelP = tp(10.5f, TEXT_3)
        val metaValueP = tp(12.5f, TEXT, true)
        val cardHeadP = tp(13f, TEXT, true)
        val chipP = tp(11f, TEXT_2)
        val thP = tp(11f, TEXT_3)
        val idxP = tp(12f, TEXT_3)
        val rowNameP = tp(12.5f, TEXT, true)
        val rowMetaP = tp(11f, TEXT_2)
        val rowNumP = tp(12.5f, TEXT)
        val rowBoldP = tp(12.5f, TEXT, true)
        val totLabelP = tp(13f, WHITE_75)
        val totValP = tp(13f, WHITE, true)
        val bigLabelP = tp(15f, WHITE, true)
        val bigValP = tp(21f, WHITE, true)
        val paidValP = tp(13f, GREEN_TOT, true)
        val debtValP = tp(13f, AMBER_TOT, true)
        val footP = tp(11f, TEXT_3)

        val bandH = 200f
        val padX = PAD
        val gap = 32f
        val innerW = W - 2 * padX
        val c0 = padX
        val c1 = W - padX
        var y = 30f

        // نوار تیره
        val bandTop = y
        val bandBottom = bandTop + bandH
        c.drawRect(0f, bandTop, W.toFloat(), bandBottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND_900 })

        // لوگوی اسپلش (SV)
        if (logo != null) {
            val logoSize = 110f
            val logoLeft = padX + 24f
            val logoTop = bandTop + (bandH - logoSize) / 2f
            val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            c.drawBitmap(logo, null,
                RectF(logoLeft, logoTop, logoLeft + logoSize, logoTop + logoSize),
                logoPaint)
            // عنوان فروشگاه کنار لوگو
            val snL = rtl("فروشگاه سلیم وند", bandTitleP, 600)
            val ssL = rtl("آذین خودرو · میاندوآب", bandSubP, 600)
            val textLeft = logoLeft + logoSize + 24f
            val blockH = snL.height + 6f + ssL.height
            c.save()
            c.translate(textLeft, bandTop + (bandH - blockH) / 2f)
            snL.draw(c)
            c.translate(0f, snL.height + 6f)
            ssL.draw(c)
            c.restore()
        } else {
            val snL = rtl("فروشگاه سلیم وند", bandTitleP, 600)
            val ssL = rtl("آذین خودرو · میاندوآب", bandSubP, 600)
            c.save(); c.translate(padX + 32f, bandTop + (bandH - snL.height - 6f - ssL.height) / 2f)
            snL.draw(c); c.translate(0f, snL.height + 6f); ssL.draw(c); c.restore()
        }

        val otP = tp(12f, WHITE_75)
        val otL = rtl("فاکتور فروش", otP, 300)
        c.save(); c.translate(c1 - otL.width - 32f, bandTop + (bandH - otL.height) / 2f); otL.draw(c); c.restore()

        // کارت meta — فقط کمی روی باند می‌افتد (۲۰ پیکسل) برای حس برجسته
        y = bandBottom - 20f

        val status = statusFor(invoice)
        val noText = "فاکتور شمارهٔ ${invoice.number.fa()}"
        val pillPadX = 20f; val pillPadY = 12f
        val stPadX = 20f
        val stPP = tp(11.5f, status.fg, true)
        val pillH = 44f
        val metaTopPad = 40f
        val metaHeadH = pillH + 18f
        val divGap = 30f

        val pairs = mutableListOf<Pair<String, String>>()
        pairs += "تاریخ صدور" to invoice.createdAt.dateTimeFa()
        pairs += "مشتری" to invoice.customerName.ifBlank { "مشتری حضوری" }
        if (invoice.customerPhone.isNotBlank()) pairs += "شماره تماس" to invoice.customerPhone
        val cols = 3; val colGap = 20f
        val cellW = (innerW - (cols - 1) * colGap) / cols
        var metaRowH = 0f
        for ((l, v) in pairs) {
            val ll = rtl(l, metaLabelP, cellW.toInt())
            val vl = rtl(v, metaValueP, cellW.toInt())
            metaRowH = max(metaRowH, ll.height + 6f + vl.height + 10f)
        }
        val metaRows = max(1, (pairs.size + cols - 1) / cols)
        val metaBodyH = metaRows * metaRowH
        val metaH = metaTopPad + metaHeadH + divGap + metaBodyH + 40f
        val metaTop = y; val metaBottom = metaTop + metaH

        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x0C0B1C2F }
        val surf = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SURFACE }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BORDER; style = Paint.Style.STROKE; strokeWidth = 2f
        }
        roundRect(c, c0 + 4, metaTop + 12, c1 + 4, metaBottom + 12, CARD_R, shadow)
        roundRect(c, c0, metaTop, c1, metaBottom, CARD_R, surf)
        roundRect(c, c0, metaTop, c1, metaBottom, CARD_R, border)

        // pill + status badge: همه در یک خط، داخل کارت، بدون wrap
        val cardInnerRight = c1 - 28f
        val cardInnerLeft = c0 + 28f
        val avail = cardInnerRight - cardInnerLeft
        val gapPillSt = 14f

        // روش درست برای سنجش عرض واقعی متن تک‌خط:
        // StaticLayout.width خودش برابر width پارامتر است نه عرض متن!
        fun textWidth(text: String, p: TextPaint): Float {
            val lay = rtl(text, p, 2000)
            return lay.getLineWidth(0)
        }
        val baseNoTw = textWidth(noText, pillP)
        val baseStTw = textWidth(status.label, stPP)
        var pillPadXCur = pillPadX
        var pillPadYCur = pillPadY
        var stPadXCur = stPadX
        var pillPCur = pillP
        var stPPCur = stPP
        var noTw = baseNoTw
        var stTw = baseStTw
        var pillWcur = noTw + 2 * pillPadXCur
        var stWcur = stTw + 2 * stPadXCur

        // اگر جا نشد، اول پدینگ‌ها را کم می‌کنیم
        while (pillWcur + gapPillSt + stWcur > avail && pillPadXCur > 8f) {
            pillPadXCur -= 2f
            stPadXCur -= 2f
            pillWcur = noTw + 2 * pillPadXCur
            stWcur = stTw + 2 * stPadXCur
        }
        // اگر بازهم جا نشد، فونت را کوچک می‌کنیم
        while (pillWcur + gapPillSt + stWcur > avail && pillPCur.textSize > 9f * 2.6f) {
            pillPCur = tp((pillPCur.textSize / 2.6f) - 0.5f, BRAND_500, true)
            stPPCur = tp((stPPCur.textSize / 2.6f) - 0.5f, status.fg, true)
            noTw = textWidth(noText, pillPCur)
            stTw = textWidth(status.label, stPPCur)
            pillWcur = noTw + 2 * pillPadXCur
            stWcur = stTw + 2 * stPadXCur
        }

        // حالا StaticLayout واقعی را در متناظر با همین عرض (noTw+کمی فضا) می‌سازیم
        val curNoLay = rtl(noText, pillPCur, (noTw + 4f).toInt())
        val curStLay = rtl(status.label, stPPCur, (stTw + 4f).toInt())
        val pillHCur = pillH
        val pillTop = metaTop + metaTopPad
        val pillRight = cardInnerRight
        val pillLeft = pillRight - pillWcur
        roundRect(c, pillLeft, pillTop, pillRight, pillTop + pillHCur, pillHCur / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND_50 })
        c.save()
        c.translate(pillLeft + pillPadXCur, pillTop + pillPadYCur)
        curNoLay.draw(c)
        c.restore()
        val stRight = pillLeft - gapPillSt
        val stLeft = stRight - stWcur
        roundRect(c, stLeft, pillTop, stRight, pillTop + pillHCur, pillHCur / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = status.bg })
        c.save()
        c.translate(stLeft + stPadXCur, pillTop + pillPadYCur + 2f)
        curStLay.draw(c)
        c.restore()

        dashedLine(c, c0 + 50f, pillTop + pillHCur + 16f, c1 - 50f, DASHED)
        val infoY = pillTop + pillHCur + 28f
        pairs.forEachIndexed { i, (l, v) ->
            val col = i % cols; val row = i / cols
            val cx = c1 - 50f - (col + 1) * cellW - col * colGap
            val cy = infoY + row * metaRowH
            val ll = rtl(l, metaLabelP, cellW.toInt())
            val vl = rtl(v, metaValueP, cellW.toInt())
            c.save(); c.translate(cx, cy); ll.draw(c); c.translate(0f, ll.height + 6f); vl.draw(c); c.restore()
        }

        y = metaBottom + gap

        // کارت اقلام
        val itemsLeft = c0; val itemsRight = c1
        val itemsHeadH = 60f
        val items = invoice.items
        val tblPad = 46f
        val tblLeft = itemsLeft + tblPad
        val tblRight = itemsRight - tblPad
        val tblW = tblRight - tblLeft
        val ciW = 60f; val cqW = 100f; val cpW = 170f; val ctW = 190f
        val cnW = tblW - ciW - cqW - cpW - ctW - 4 * 20f
        fun cx(i: Int) = colX(tblLeft, tblRight, ciW, cqW, cpW, ctW, cnW, i)

        val rows = items.mapIndexed { i, it ->
            val tot = it.unitPrice * it.quantity
            val nL = rtl(it.productName, rowNameP, cnW.toInt())
            val meta = "${it.quantity.num()} × ${it.unitPrice.moneyRial()}"
            val mL = rtl(meta, rowMetaP, cnW.toInt())
            val h = max(nL.height + 6f + mL.height + 6f, rowNumP.textSize + 10f) + 22f
            RowLays(
                idxL = rtl("${i + 1}".fa(), idxP, ciW.toInt()),
                nameL = nL, metaL = mL,
                qtyL = rtl(it.quantity.num(), rowNumP, cqW.toInt()),
                priceL = ltr(it.unitPrice.moneyRial(), rowNumP, cpW.toInt()),
                totL = ltr(tot.moneyRial(), rowBoldP, ctW.toInt()),
                height = h
            )
        }
        val itemsH = if (rows.isEmpty()) itemsHeadH + 80f
        else itemsHeadH + 18f + rows.sumOf { it.height.toDouble() }.toFloat() + 10f
        val itemsTop = y; val itemsBottom = itemsTop + itemsH
        roundRect(c, itemsLeft + 4, itemsTop + 12, itemsRight + 4, itemsBottom + 12, CARD_R, shadow)
        roundRect(c, itemsLeft, itemsTop, itemsRight, itemsBottom, CARD_R, surf)
        roundRect(c, itemsLeft, itemsTop, itemsRight, itemsBottom, CARD_R, border)
        val htl = rtl("اقلام فاکتور", cardHeadP, 400)
        c.save(); c.translate(itemsLeft + 40f, itemsTop + (itemsHeadH - htl.height) / 2f); htl.draw(c); c.restore()
        val chText = "${items.size.num()} قلم"
        val chL = rtl(chText, chipP, 200)
        val chW = chL.width + 36f
        val chLx = itemsRight - 28f - chW
        val chY = itemsTop + (itemsHeadH - (chL.height + 18f)) / 2f
        roundRect(c, chLx, chY, chLx + chW, chY + chL.height + 18f, 999f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SURFACE_2 })
        c.save(); c.translate(chLx + 18f, chY + 9f); chL.draw(c); c.restore()
        c.drawRect(itemsLeft, itemsTop + itemsHeadH - 2f, itemsRight, itemsTop + itemsHeadH,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BORDER })

        val thY = itemsTop + itemsHeadH + 10f
        fun drawTh(t: String, col: Int, p: TextPaint, w: Float) {
            val l = rtl(t, p, w.toInt())
            c.save(); c.translate(cx(col), thY); l.draw(c); c.restore()
        }
        drawTh("#", 0, thP, ciW); drawTh("شرح کالا", 1, thP, cnW); drawTh("تعداد", 2, thP, cqW)
        drawTh("فی (تومان)", 3, thP, cpW); drawTh("جمع", 4, thP, ctW)
        var ry = itemsTop + itemsHeadH + 26f
        rows.forEachIndexed { i, r ->
            if (i > 0) c.drawLine(tblLeft, ry - 8f, tblRight, ry - 8f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BORDER; strokeWidth = 1f })
            c.save(); c.translate(cx(0), ry + 6f); r.idxL.draw(c); c.restore()
            c.save(); c.translate(cx(1), ry + 2f); r.nameL.draw(c); c.translate(0f, r.nameL.height + 4f); r.metaL.draw(c); c.restore()
            c.save(); c.translate(cx(2), ry + (r.height - r.qtyL.height) / 2f); r.qtyL.draw(c); c.restore()
            c.save(); c.translate(cx(3), ry + (r.height - r.priceL.height) / 2f); r.priceL.draw(c); c.restore()
            c.save(); c.translate(cx(4), ry + (r.height - r.totL.height) / 2f); r.totL.draw(c); c.restore()
            ry += r.height
        }
        y = itemsBottom + gap

        // totals
        val tlines = mutableListOf<TotLine>()
        tlines += TotLine("جمع اقلام", invoice.subtotalSafe.moneyRial())
        if (invoice.discount > 0L) tlines += TotLine("تخفیف فاکتور", "− " + invoice.discount.moneyRial())
        tlines += TotLine("مبلغ قابل پرداخت", invoice.total.moneyRial(), big = true, dashed = true)
        if (invoice.paidAmount > 0L) tlines += TotLine("پرداخت‌شده", invoice.paidAmount.moneyRial(), green = true)
        if (invoice.remaining > 0L) tlines += TotLine("باقی‌مانده (بدهی)", invoice.remaining.moneyRial(), amber = true)
        val tPadY = 42f; val tGap = 14f
        var tContentH = 0f
        tlines.forEachIndexed { i, ln ->
            val lp = if (ln.big) bigLabelP else totLabelP
            val vp = when { ln.big -> bigValP; ln.green -> paidValP; ln.amber -> debtValP; else -> totValP }
            val ll = rtl(ln.label, lp, (innerW / 2).toInt())
            val vl = ltr(ln.value, vp, (innerW / 2 - 30).toInt())
            tContentH += max(ll.height, vl.height).toFloat() + tGap
            if (ln.dashed && i > 0) tContentH += 12f
        }
        val totH = tPadY + tContentH + 28f
        val totTop = y; val totBottom = totTop + totH
        roundRect(c, c0 + 6, totTop + 14, c1 + 6, totBottom + 14, CARD_R, shadow)
        roundRect(c, c0, totTop, c1, totBottom, CARD_R,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND_900 })
        var ty = totTop + tPadY
        tlines.forEachIndexed { i, ln ->
            val lp = if (ln.big) bigLabelP else totLabelP
            val vp = when { ln.big -> bigValP; ln.green -> paidValP; ln.amber -> debtValP; else -> totValP }
            if (ln.dashed) { dashedLine(c, c0 + 50f, ty - 8f, c1 - 50f, WHITE, alpha = 56); ty += 10f }
            val ll = rtl(ln.label, lp, (innerW / 2).toInt())
            val vl = ltr(ln.value, vp, (innerW / 2 - 30).toInt())
            val lh = max(ll.height, vl.height).toFloat()
            c.save(); c.translate(c1 - 50f - ll.width, ty); ll.draw(c); c.restore()
            c.save(); c.translate(c0 + 50f, ty); vl.draw(c); c.restore()
            ty += lh + tGap
        }
        y = totBottom + gap

        val ft = "برای پیگیری یا پرداخت با فروشگاه سلیم وند تماس بگیرید · قیمت نهایی هنگام صدور فاکتور قطعی است."
        val fL = rtl(ft, footP, innerW.toInt())
        c.save(); c.translate(c0, y); fL.draw(c); c.restore()
        y += fL.height + 30f
        return y
    }

    private fun loadLogo(context: Context): Bitmap? = try {
        val opts = BitmapFactory.Options().apply { inScaled = false }
        BitmapFactory.decodeResource(context.resources, R.drawable.splash_logo, opts)
    } catch (_: Throwable) { null }

    fun renderBitmap(context: Context, invoice: ServerInvoice): Bitmap {
        if (estedadRegular == null) {
            estedadRegular = ResourcesCompat.getFont(context, R.font.estedad_regular)
            estedadBold = ResourcesCompat.getFont(context, R.font.estedad_bold)
        }
        val logo = loadLogo(context)
        val h = paintOn(invoice, null, logo).toInt() + 40
        val fh = h.coerceAtLeast(900)
        val bm = Bitmap.createBitmap(W, fh, Bitmap.Config.ARGB_8888)
        paintOn(invoice, Canvas(bm), logo)
        return bm
    }

    fun shareInvoice(context: Context, invoice: ServerInvoice): Intent {
        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        val f = File(dir, "invoice-${invoice.number}.png")
        val bm = renderBitmap(context, invoice)
        FileOutputStream(f).use { bm.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, "com.hydro.salimvand.fileprovider", f)
        return Intent(Intent.ACTION_SEND).apply {
            type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "فاکتور ${invoice.number}")
            putExtra(Intent.EXTRA_TEXT,
                "فاکتور ${invoice.number} — ${invoice.customerName.ifBlank { "فروشگاه سلیم وند" }}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
