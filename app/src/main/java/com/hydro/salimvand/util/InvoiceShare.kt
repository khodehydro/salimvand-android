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
import com.hydro.salimvand.data.ServerInvoice
import java.io.File
import java.io.FileOutputStream
import kotlin.math.ceil
import kotlin.math.max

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
    private const val TOP_SAFE = 48f
    private const val BOTTOM_SAFE = 48f
    private const val MIN_HEIGHT = 900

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
            StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
                .setAlignment(align)
                .setLineSpacing(0f, spacingMul)
                .setIncludePad(false)
                .setTextDirection(android.text.TextDirectionHeuristics.FIRSTSTRONG_RTL)
                .build()
        } else {
            @Suppress("DEPRECATION")
            StaticLayout(text, paint, width.coerceAtLeast(1), align, spacingMul, 0f, false)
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
    private data class TotLineLayout(
        val line: TotLine,
        val label: StaticLayout,
        val value: StaticLayout,
        val height: Float
    )

    private fun colX(tblRight: Float, idxW: Float, qtyW: Float,
                     priceW: Float, totalW: Float, nameW: Float, columnGap: Float,
                     i: Int): Float {
        val nameX = tblRight - idxW - columnGap - nameW
        val qtyX = nameX - columnGap - qtyW
        val priceX = qtyX - columnGap - priceW
        val totalX = priceX - columnGap - totalW
        return when (i) {
            0 -> tblRight - idxW
            1 -> nameX
            2 -> qtyX
            3 -> priceX
            4 -> totalX
            else -> tblRight
        }
    }

    private fun paintOn(invoice: ServerInvoice, c: Canvas, logo: Bitmap?): Float {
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

        val padX = PAD
        val gap = 32f
        val innerW = W - 2 * padX
        val c0 = padX
        val c1 = W - padX
        var y = TOP_SAFE

        // هدر دو ستون مستقل دارد؛ عرض متن‌ها از همین bounds گرفته می‌شود تا
        // نام فروشگاه و عنوان فاکتور هیچ‌وقت روی هم نیفتند.
        val logoSize = 96f
        val logoLeft = padX
        val invoiceLabelW = 250f
        val invoiceLabelX = c1 - invoiceLabelW
        val storeTextX = if (logo != null) logoLeft + logoSize + 24f else padX
        val headerGap = 40f
        val storeTextW = (invoiceLabelX - headerGap - storeTextX).coerceAtLeast(1f)
        val snL = rtl("فروشگاه سلیم وند", bandTitleP, storeTextW.toInt())
        val ssL = rtl("آذین خودرو · میاندوآب", bandSubP, storeTextW.toInt())
        val otP = tp(17f, WHITE, true)
        val otSubP = tp(11f, WHITE_75)
        val otL = rtl("فاکتور فروش", otP, invoiceLabelW.toInt())
        val otSubL = rtl("سند فروش", otSubP, invoiceLabelW.toInt())
        val storeBlockH = snL.height + 10f + ssL.height
        val invoiceBlockH = otL.height + 10f + otSubL.height
        val bandH = (maxOf(logoSize, storeBlockH, invoiceBlockH) + 72f).coerceAtLeast(190f)

        val bandTop = y
        val bandBottom = bandTop + bandH
        c.drawRect(0f, bandTop, W.toFloat(), bandBottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND_900 })
        c.drawRect(0f, bandBottom - 4f, W.toFloat(), bandBottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND_500 })

        if (logo != null) {
            // نسبت تصویر لوگو حفظ می‌شود و در کادر ثابت هدر تحریف نمی‌شود.
            val logoScale = minOf(logoSize / logo.width, logoSize / logo.height)
            val drawnW = logo.width * logoScale
            val drawnH = logo.height * logoScale
            val logoLeftDraw = logoLeft + (logoSize - drawnW) / 2f
            val logoTop = bandTop + (bandH - drawnH) / 2f
            val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            c.drawBitmap(logo, null,
                RectF(logoLeftDraw, logoTop, logoLeftDraw + drawnW, logoTop + drawnH),
                logoPaint)
        }

        val storeY = bandTop + (bandH - storeBlockH) / 2f
        c.save()
        c.translate(storeTextX, storeY)
        snL.draw(c)
        c.translate(0f, snL.height + 10f)
        ssL.draw(c)
        c.restore()

        val invoiceY = bandTop + (bandH - invoiceBlockH) / 2f
        c.save()
        c.translate(invoiceLabelX, invoiceY)
        otL.draw(c)
        c.translate(0f, otL.height + 10f)
        otSubL.draw(c)
        c.restore()

        // کارت meta — فقط کمی روی باند می‌افتد (۲۰ پیکسل) برای حس برجسته
        y = bandBottom - 20f

        val status = statusFor(invoice)
        val noText = "فاکتور شمارهٔ ${invoice.number.fa()}".replace('\n', ' ')
        val pillPadX = 20f
        val pillPadY = 12f
        val stPadX = 20f
        val minBadgePadX = 8f
        val minBadgeTextSp = 9f
        val stPP = tp(11.5f, status.fg, true)
        val pillMinH = 44f
        val metaTopPad = 40f
        val divGap = 30f
        val badgeGap = 14f

        val pairs = mutableListOf<Pair<String, String>>()
        pairs += "تاریخ صدور" to invoice.createdAt.dateTimeFa()
        pairs += "مشتری" to invoice.customerName.ifBlank { "مشتری حضوری" }
        if (invoice.customerPhone.isNotBlank()) pairs += "شماره تماس" to invoice.customerPhone
        val cols = 3
        val colGap = 20f
        val metaContentLeft = c0 + 50f
        val metaContentRight = c1 - 50f
        val metaContentW = metaContentRight - metaContentLeft
        val cellW = (metaContentW - (cols - 1) * colGap) / cols
        val metaLayouts = pairs.map { (label, value) ->
            rtl(label, metaLabelP, cellW.toInt()) to rtl(value, metaValueP, cellW.toInt())
        }
        var metaRowH = 0f
        metaLayouts.forEach { (label, value) ->
            metaRowH = maxOf(metaRowH, label.height + 8f + value.height + 12f)
        }
        val metaRows = max(1, (pairs.size + cols - 1) / cols)
        val metaBodyH = metaRows * metaRowH

        val cardInnerRight = c1 - 28f
        val cardInnerLeft = c0 + 28f
        val avail = cardInnerRight - cardInnerLeft

        // عرض واقعی متن را با Paint می‌سنجیم؛ width یک StaticLayout همان
        // عرض درخواستی است و برای سنجش badge مناسب نیست.
        fun textWidth(text: String, p: TextPaint): Float = p.measureText(text)
        fun layoutWidth(text: String, p: TextPaint): Int =
            (ceil(textWidth(text, p)) + 8f).toInt().coerceAtLeast(1)

        var pillPadXCur = pillPadX
        var stPadXCur = stPadX
        var pillPCur = pillP
        var stPPCur = stPP
        var noTw = textWidth(noText, pillPCur)
        var stTw = textWidth(status.label, stPPCur)
        var noLayoutW = layoutWidth(noText, pillPCur)
        var stLayoutW = layoutWidth(status.label, stPPCur)
        var pillWcur = noLayoutW + 2 * pillPadXCur
        var stWcur = stLayoutW + 2 * stPadXCur

        // ابتدا حاشیهٔ داخلی را کم می‌کنیم و سپس در صورت نیاز فونت را کوچک‌تر.
        while (pillWcur + badgeGap + stWcur > avail &&
            (pillPadXCur > minBadgePadX || stPadXCur > minBadgePadX)) {
            pillPadXCur = (pillPadXCur - 2f).coerceAtLeast(minBadgePadX)
            stPadXCur = (stPadXCur - 2f).coerceAtLeast(minBadgePadX)
            pillWcur = noLayoutW + 2 * pillPadXCur
            stWcur = stLayoutW + 2 * stPadXCur
        }
        while (pillWcur + badgeGap + stWcur > avail &&
            pillPCur.textSize > minBadgeTextSp * 2.6f) {
            val currentSp = pillPCur.textSize / 2.6f
            val nextSp = (currentSp - 0.5f).coerceAtLeast(minBadgeTextSp)
            if (nextSp >= currentSp) break
            pillPCur = tp(nextSp, BRAND_500, true)
            stPPCur = tp(nextSp, status.fg, true)
            noTw = textWidth(noText, pillPCur)
            stTw = textWidth(status.label, stPPCur)
            noLayoutW = (ceil(noTw) + 8f).toInt().coerceAtLeast(1)
            stLayoutW = (ceil(stTw) + 8f).toInt().coerceAtLeast(1)
            pillWcur = noLayoutW + 2 * pillPadXCur
            stWcur = stLayoutW + 2 * stPadXCur
        }

        // برای شماره‌های بسیار طولانی، به جای بیرون زدن از کارت، متن‌ها wrap
        // می‌شوند. سهم هر badge از عرض موجود طوری تقسیم می‌شود که فاصله محفوظ بماند.
        if (pillWcur + badgeGap + stWcur > avail) {
            val textAvail = (avail - badgeGap - 2 * pillPadXCur - 2 * stPadXCur)
                .coerceAtLeast(2f)
            val desiredW = (noLayoutW + stLayoutW).toFloat().coerceAtLeast(1f)
            val maxNoLayoutW = (textAvail * (noLayoutW.toFloat() / desiredW)).toInt()
                .coerceAtLeast(1)
            noLayoutW = minOf(noLayoutW, maxNoLayoutW)
            val remainingStW = (textAvail - noLayoutW).toInt().coerceAtLeast(1)
            stLayoutW = minOf(stLayoutW, remainingStW)
            pillWcur = noLayoutW + 2 * pillPadXCur
            stWcur = stLayoutW + 2 * stPadXCur
        }

        val curNoLay = rtl(noText, pillPCur, noLayoutW)
        val curStLay = rtl(status.label, stPPCur, stLayoutW)
        val pillHCur = maxOf(
            pillMinH,
            maxOf(curNoLay.height, curStLay.height) + 2 * pillPadY
        )
        val metaHeadH = pillHCur + 18f
        val metaH = metaTopPad + metaHeadH + divGap + metaBodyH + 40f
        val metaTop = y
        val metaBottom = metaTop + metaH

        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x0C0B1C2F }
        val surf = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SURFACE }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BORDER; style = Paint.Style.STROKE; strokeWidth = 2f
        }
        roundRect(c, c0 + 4, metaTop + 12, c1 + 4, metaBottom + 12, CARD_R, shadow)
        roundRect(c, c0, metaTop, c1, metaBottom, CARD_R, surf)
        roundRect(c, c0, metaTop, c1, metaBottom, CARD_R, border)

        val pillTop = metaTop + metaTopPad
        val pillRight = cardInnerRight
        val pillLeft = pillRight - pillWcur
        roundRect(c, pillLeft, pillTop, pillRight, pillTop + pillHCur, pillHCur / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND_50 })
        c.save()
        c.translate(pillLeft + pillPadXCur, pillTop + (pillHCur - curNoLay.height) / 2f)
        curNoLay.draw(c)
        c.restore()
        val stRight = pillLeft - badgeGap
        val stLeft = stRight - stWcur
        roundRect(c, stLeft, pillTop, stRight, pillTop + pillHCur, pillHCur / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = status.bg })
        c.save()
        c.translate(stLeft + stPadXCur, pillTop + (pillHCur - curStLay.height) / 2f)
        curStLay.draw(c)
        c.restore()

        dashedLine(c, c0 + 50f, pillTop + pillHCur + 16f, c1 - 50f, DASHED)
        val infoY = pillTop + pillHCur + 28f
        metaLayouts.forEachIndexed { i, (ll, vl) ->
            val col = i % cols
            val row = i / cols
            val colRight = metaContentRight - col * (cellW + colGap)
            val cx = colRight - cellW
            val cy = infoY + row * metaRowH
            c.save()
            c.translate(cx, cy)
            ll.draw(c)
            c.translate(0f, ll.height + 8f)
            vl.draw(c)
            c.restore()
        }

        y = metaBottom + gap

        // کارت اقلام؛ ارتفاع هر ردیف از height واقعی StaticLayout محاسبه می‌شود.
        val itemsLeft = c0
        val itemsRight = c1
        val items = invoice.items
        val tblPad = 46f
        val tblLeft = itemsLeft + tblPad
        val tblRight = itemsRight - tblPad
        val tblW = tblRight - tblLeft
        val ciW = 60f
        val cqW = 100f
        val cpW = 170f
        val ctW = 190f
        val columnGap = 20f
        val cnW = tblW - ciW - cqW - cpW - ctW - 4 * columnGap
        fun cx(i: Int) = colX(tblRight, ciW, cqW, cpW, ctW, cnW, columnGap, i)

        // عنوان و شمارندهٔ کارت با عرض‌های جدا اندازه‌گیری می‌شوند تا در
        // فاکتورهای با تعداد زیاد نیز روی هم نیفتند.
        val chText = "${items.size.num()} قلم"
        val chLayoutW = minOf(
            220,
            (ceil(chipP.measureText(chText)) + 8f).toInt().coerceAtLeast(1)
        )
        val chL = rtl(chText, chipP, chLayoutW)
        val chW = chLayoutW + 36f
        val chLx = itemsRight - 28f - chW
        val titleX = itemsLeft + 40f
        val titleMaxW = (chLx - titleX - 24f).coerceAtLeast(1f)
        val htl = rtl("اقلام فاکتور", cardHeadP, titleMaxW.toInt())
        val itemsHeadH = maxOf(72f, htl.height + 24f, chL.height + 36f)

        val rows = items.mapIndexed { i, it ->
            val tot = it.unitPrice * it.quantity
            val nL = rtl(it.productName, rowNameP, cnW.toInt())
            val meta = "${it.quantity.num()} × ${it.unitPrice.moneyRial()}"
            val mL = rtl(meta, rowMetaP, cnW.toInt())
            val idxL = rtl("${i + 1}".fa(), idxP, ciW.toInt())
            val qtyL = rtl(it.quantity.num(), rowNumP, cqW.toInt())
            val priceL = ltr(it.unitPrice.moneyRial(), rowNumP, cpW.toInt())
            val totL = ltr(tot.moneyRial(), rowBoldP, ctW.toInt())
            val nameBlockH = nL.height + 8f + mL.height
            val h = maxOf(
                nameBlockH,
                idxL.height.toFloat(),
                qtyL.height.toFloat(),
                priceL.height.toFloat(),
                totL.height.toFloat()
            ) + 36f
            RowLays(
                idxL = idxL,
                nameL = nL,
                metaL = mL,
                qtyL = qtyL,
                priceL = priceL,
                totL = totL,
                height = h
            )
        }
        val thLayouts = listOf(
            0 to rtl("#", thP, ciW.toInt()),
            1 to rtl("شرح کالا", thP, cnW.toInt()),
            2 to rtl("تعداد", thP, cqW.toInt()),
            3 to rtl("فی (تومان)", thP, cpW.toInt()),
            4 to rtl("جمع", thP, ctW.toInt())
        )
        val thH = thLayouts.maxOf { it.second.height }.toFloat()
        val emptyL = rtl("اقلامی برای این فاکتور ثبت نشده است.", rowMetaP, tblW.toInt())
        val rowsTopOffset = itemsHeadH + 18f + thH + 18f
        val rowsContentH: Float = if (rows.isEmpty()) {
            emptyL.height.toFloat()
        } else {
            rows.sumOf { it.height.toDouble() }.toFloat()
        }
        val itemsH = rowsTopOffset + rowsContentH + 28f
        val itemsTop = y
        val itemsBottom = itemsTop + itemsH
        roundRect(c, itemsLeft + 4, itemsTop + 12, itemsRight + 4, itemsBottom + 12, CARD_R, shadow)
        roundRect(c, itemsLeft, itemsTop, itemsRight, itemsBottom, CARD_R, surf)
        roundRect(c, itemsLeft, itemsTop, itemsRight, itemsBottom, CARD_R, border)
        c.save()
        c.translate(titleX, itemsTop + (itemsHeadH - htl.height) / 2f)
        htl.draw(c)
        c.restore()
        val chY = itemsTop + (itemsHeadH - (chL.height + 18f)) / 2f
        roundRect(c, chLx, chY, chLx + chW, chY + chL.height + 18f, 999f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SURFACE_2 })
        c.save()
        c.translate(chLx + 18f, chY + 9f)
        chL.draw(c)
        c.restore()
        c.drawRect(itemsLeft, itemsTop + itemsHeadH - 1f, itemsRight, itemsTop + itemsHeadH,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BORDER })

        val thY = itemsTop + itemsHeadH + 18f
        thLayouts.forEach { (col, layout) ->
            c.save()
            c.translate(cx(col), thY)
            layout.draw(c)
            c.restore()
        }
        var ry = itemsTop + rowsTopOffset
        if (rows.isEmpty()) {
            c.save()
            c.translate(tblLeft, ry)
            emptyL.draw(c)
            c.restore()
        } else {
            rows.forEachIndexed { i, r ->
                if (i > 0) {
                    c.drawLine(
                        tblLeft, ry, tblRight, ry,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BORDER; strokeWidth = 1f }
                    )
                }
                val nameBlockH = r.nameL.height + 8f + r.metaL.height
                val nameY = ry + (r.height - nameBlockH) / 2f
                c.save()
                c.translate(cx(0), ry + (r.height - r.idxL.height) / 2f)
                r.idxL.draw(c)
                c.restore()
                c.save()
                c.translate(cx(1), nameY)
                r.nameL.draw(c)
                c.translate(0f, r.nameL.height + 8f)
                r.metaL.draw(c)
                c.restore()
                c.save()
                c.translate(cx(2), ry + (r.height - r.qtyL.height) / 2f)
                r.qtyL.draw(c)
                c.restore()
                c.save()
                c.translate(cx(3), ry + (r.height - r.priceL.height) / 2f)
                r.priceL.draw(c)
                c.restore()
                c.save()
                c.translate(cx(4), ry + (r.height - r.totL.height) / 2f)
                r.totL.draw(c)
                c.restore()
                ry += r.height
            }
        }
        y = itemsBottom + gap

        // totals
        val tlines = mutableListOf<TotLine>()
        tlines += TotLine("جمع اقلام", invoice.subtotalSafe.moneyRial())
        if (invoice.discount > 0L) tlines += TotLine("تخفیف فاکتور", "− " + invoice.discount.moneyRial())
        tlines += TotLine("مبلغ قابل پرداخت", invoice.total.moneyRial(), big = true, dashed = true)
        if (invoice.paidAmount > 0L) tlines += TotLine("پرداخت‌شده", invoice.paidAmount.moneyRial(), green = true)
        if (invoice.remaining > 0L) tlines += TotLine("باقی‌مانده (بدهی)", invoice.remaining.moneyRial(), amber = true)
        val tPadY = 42f
        val tGap = 16f
        val dashedGap = tGap
        val totalContentLeft = c0 + 50f
        val totalContentRight = c1 - 50f
        val totalColGap = 40f
        val totalColW = (totalContentRight - totalContentLeft - totalColGap) / 2f
        val totalLayouts = tlines.map { ln ->
            val lp = if (ln.big) bigLabelP else totLabelP
            val vp = when { ln.big -> bigValP; ln.green -> paidValP; ln.amber -> debtValP; else -> totValP }
            val ll = rtl(ln.label, lp, totalColW.toInt())
            val vl = ltr(ln.value, vp, totalColW.toInt())
            TotLineLayout(ln, ll, vl, maxOf(ll.height, vl.height).toFloat())
        }
        var tContentH = 0f
        totalLayouts.forEachIndexed { i, item ->
            tContentH += item.height + tGap
            if (item.line.dashed && i > 0) tContentH += dashedGap
        }
        val totH = tPadY + tContentH + 36f
        val totTop = y
        val totBottom = totTop + totH
        roundRect(c, c0 + 6, totTop + 14, c1 + 6, totBottom + 14, CARD_R, shadow)
        roundRect(c, c0, totTop, c1, totBottom, CARD_R,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND_900 })
        var ty = totTop + tPadY
        totalLayouts.forEach { item ->
            if (item.line.dashed) {
                // خط جداکننده در میان فاصلهٔ دو ردیف قرار می‌گیرد، نه کنار متن.
                dashedLine(c, totalContentLeft, ty, totalContentRight, WHITE, alpha = 56)
                ty += dashedGap
            }
            c.save()
            c.translate(totalContentRight - totalColW, ty)
            item.label.draw(c)
            c.restore()
            c.save()
            c.translate(totalContentLeft, ty)
            item.value.draw(c)
            c.restore()
            ty += item.height + tGap
        }
        y = totBottom + gap

        val ft = "برای پیگیری یا پرداخت با فروشگاه سلیم وند تماس بگیرید · قیمت نهایی هنگام صدور فاکتور قطعی است."
        val fL = rtl(ft, footP, innerW.toInt())
        c.save(); c.translate(c0, y); fL.draw(c); c.restore()
        y += fL.height + 32f
        return y + BOTTOM_SAFE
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
        // فقط برای اندازه‌گیری از یک canvas کم‌ارتفاع استفاده می‌کنیم؛ دیگر
        // bitmap موقت ۸۰۰۰ پیکسلی ساخته نمی‌شود و حافظهٔ گوشی آزاد می‌ماند.
        val measure = Bitmap.createBitmap(W, 1, Bitmap.Config.ARGB_8888)
        val contentBottom = try {
            paintOn(invoice, Canvas(measure), logo)
        } finally {
            measure.recycle()
        }
        val fh = ceil(contentBottom).toInt().coerceAtLeast(MIN_HEIGHT)
        val bm = Bitmap.createBitmap(W, fh, Bitmap.Config.ARGB_8888)
        try {
            paintOn(invoice, Canvas(bm), logo)
            return bm
        } catch (t: Throwable) {
            bm.recycle()
            throw t
        }
    }

    fun shareInvoice(context: Context, invoice: ServerInvoice): Intent {
        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        val f = File(dir, "invoice-${invoice.number}.png")
        val bm = renderBitmap(context, invoice)
        try {
            FileOutputStream(f).use { bm.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
            // بعد از نوشتن PNG، بیت‌مپ بزرگ دیگر لازم نیست و آزاد کردن آن
            // مصرف حافظهٔ گوشی را در اشتراک‌گذاری‌های مکرر کاهش می‌دهد.
            bm.recycle()
        }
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
