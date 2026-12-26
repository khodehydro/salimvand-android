package com.hydro.salimvand.ui.icons

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.unit.dp

/**
 * پک آیکون مرجع Drop (WalletApp.tsx) — پورت مستقیم SVGهای ‎ICONS‎ مرجع به
 * [ImageVector] اندروید: همان رشته‌های مسیر، همان viewport ‎24×24‎، همان
 * ضخامت خط ‎1.6–1.7‎ و گوشه/سرِ گرد (round caps/joins). رنگ با ‎Icon(tint)‎
 * اعمال می‌شود؛ در مرجع هم ‎stroke=currentColor‎ بود، پس رفتار یکسان است.
 *
 * آیکون‌های اصلی مرجع (Send … Search، به‌علاوهٔ Home و Scan ویژهٔ ناوبری/دکمهٔ
 * مرکزی) عیناً از ‎WalletApp.tsx‎ کپی شده‌اند. مفاهیم اضافهٔ خود اپ (میکروفون،
 * ویرایش، زباله، قفل و…) با همان زبان خطی مرجع طراحی شده‌اند تا کل پروژه یک
 * پک واحد داشته باشد و هیچ آیکون متریالی باقی نماند.
 */

// ---------- پارسر کوچک مسیر SVG روی PathBuilder ----------

private val SvgTokenRegex = Regex(
    """[-+]?(?:\d*\.\d+|\d+\.?)(?:[eE][-+]?\d+)?|[MmLlHhVvCcSsQqTtAaZz]"""
)

/** اجرای رشتهٔ مسیر SVG استاندارد (M/L/H/V/C/S/Q/T/A/Z و نسبی‌ها) روی این بیلدر. */
private fun PathBuilder.svgPath(d: String) {
    val tokens = SvgTokenRegex.findAll(d).map { it.value }.toList()
    var i = 0
    var cmd = 'M'
    var movePending = true
    var cx = 0f
    var cy = 0f
    var sx = 0f
    var sy = 0f
    var prevC2x = 0f
    var prevC2y = 0f
    var hasPrevCubic = false
    var prevQx = 0f
    var prevQy = 0f
    var hasPrevQuad = false

    fun num(): Float = tokens[i++].toFloat()

    while (i < tokens.size) {
        val tok = tokens[i]
        if (tok.length == 1 && tok[0].isLetter()) {
            cmd = tok[0]
            i++
            if (cmd == 'Z' || cmd == 'z') {
                close()
                cx = sx
                cy = sy
                hasPrevCubic = false
                hasPrevQuad = false
                continue
            }
            if (cmd == 'M' || cmd == 'm') movePending = true
            continue
        }
        val rel = cmd in 'a'..'z'
        when (cmd.uppercaseChar()) {
            'M' -> {
                val x = num(); val y = num()
                val px = if (rel) cx + x else x
                val py = if (rel) cy + y else y
                if (movePending) {
                    moveTo(px, py)
                    sx = px; sy = py
                    movePending = false
                } else {
                    lineTo(px, py)
                }
                cx = px; cy = py
                hasPrevCubic = false; hasPrevQuad = false
            }
            'L' -> {
                val x = num(); val y = num()
                val px = if (rel) cx + x else x
                val py = if (rel) cy + y else y
                lineTo(px, py)
                cx = px; cy = py
                hasPrevCubic = false; hasPrevQuad = false
            }
            'H' -> {
                val x = num()
                val px = if (rel) cx + x else x
                lineTo(px, cy)
                cx = px
                hasPrevCubic = false; hasPrevQuad = false
            }
            'V' -> {
                val y = num()
                val py = if (rel) cy + y else y
                lineTo(cx, py)
                cy = py
                hasPrevCubic = false; hasPrevQuad = false
            }
            'C' -> {
                val x1 = num(); val y1 = num(); val x2 = num(); val y2 = num(); val x = num(); val y = num()
                val ax1 = if (rel) cx + x1 else x1
                val ay1 = if (rel) cy + y1 else y1
                val ax2 = if (rel) cx + x2 else x2
                val ay2 = if (rel) cy + y2 else y2
                val px = if (rel) cx + x else x
                val py = if (rel) cy + y else y
                curveTo(ax1, ay1, ax2, ay2, px, py)
                prevC2x = ax2; prevC2y = ay2
                hasPrevCubic = true; hasPrevQuad = false
                cx = px; cy = py
            }
            'S' -> {
                val x2 = num(); val y2 = num(); val x = num(); val y = num()
                val ax1 = if (hasPrevCubic) 2f * cx - prevC2x else cx
                val ay1 = if (hasPrevCubic) 2f * cy - prevC2y else cy
                val ax2 = if (rel) cx + x2 else x2
                val ay2 = if (rel) cy + y2 else y2
                val px = if (rel) cx + x else x
                val py = if (rel) cy + y else y
                curveTo(ax1, ay1, ax2, ay2, px, py)
                prevC2x = ax2; prevC2y = ay2
                hasPrevCubic = true; hasPrevQuad = false
                cx = px; cy = py
            }
            'Q' -> {
                val x1 = num(); val y1 = num(); val x = num(); val y = num()
                val ax1 = if (rel) cx + x1 else x1
                val ay1 = if (rel) cy + y1 else y1
                val px = if (rel) cx + x else x
                val py = if (rel) cy + y else y
                curveTo(
                    cx + 2f / 3f * (ax1 - cx), cy + 2f / 3f * (ay1 - cy),
                    px + 2f / 3f * (ax1 - px), py + 2f / 3f * (ay1 - py),
                    px, py
                )
                prevQx = ax1; prevQy = ay1
                hasPrevQuad = true; hasPrevCubic = false
                cx = px; cy = py
            }
            'T' -> {
                val x = num(); val y = num()
                val ax1 = if (hasPrevQuad) 2f * cx - prevQx else cx
                val ay1 = if (hasPrevQuad) 2f * cy - prevQy else cy
                val px = if (rel) cx + x else x
                val py = if (rel) cy + y else y
                curveTo(
                    cx + 2f / 3f * (ax1 - cx), cy + 2f / 3f * (ay1 - cy),
                    px + 2f / 3f * (ax1 - px), py + 2f / 3f * (ay1 - py),
                    px, py
                )
                prevQx = ax1; prevQy = ay1
                hasPrevQuad = true; hasPrevCubic = false
                cx = px; cy = py
            }
            'A' -> {
                val rx = num(); val ry = num(); val rot = num()
                val large = num(); val sweep = num(); val x = num(); val y = num()
                val px = if (rel) cx + x else x
                val py = if (rel) cy + y else y
                arcTo(rx, ry, rot, large != 0f, sweep != 0f, px, py)
                hasPrevCubic = false; hasPrevQuad = false
                cx = px; cy = py
            }
            else -> {
                // فرمان ناشناخته: یک توکن رد شود تا حلقه گیر نکند
                i++
            }
        }
    }
}

/** مسیر دایره به‌صورت کمان SVG (معادل ‎<circle>‎ مرجع). */
private fun circlePath(cx: Float, cy: Float, r: Float): String =
    "M${cx - r} $cy a$r $r 0 1 0 ${2 * r} 0 a$r $r 0 1 0 ${-2 * r} 0"

/** مسیر مستطیل گوشه‌گرد به‌صورت کمان SVG (معادل ‎<rect rx>‎ مرجع). */
private fun roundRectPath(x: Float, y: Float, w: Float, h: Float, r: Float): String =
    "M${x + r} $y h${w - 2 * r} a$r $r 0 0 1 $r $r v${h - 2 * r} a$r $r 0 0 1 ${-r} $r " +
        "H${x + r} a$r $r 0 0 1 ${-r} ${-r} V${y + r} a$r $r 0 0 1 $r ${-r} Z"


/**
 * افزودن یک مسیر به بیلدر آیکون — همان الگوی ‎materialPath‎ در
 * material-icons-core (ساخت PathBuilder و تحویل ‎nodes‎ به ‎addPath‎).
 * ‎Builder.path‎ در نسخهٔ کامپوز پروژه عضو در دسترس نیست.
 */
private fun ImageVector.Builder.dropPath(
    fill: Brush?,
    stroke: Brush?,
    strokeLineWidth: Float = 1.7f,
    pathBuilder: PathBuilder.() -> Unit
): ImageVector.Builder {
    val pb = PathBuilder()
    pathBuilder(pb)
    addPath(
        pb.nodes,
        fill = fill,
        stroke = stroke,
        strokeLineWidth = strokeLineWidth,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
    return this
}

/** آیکون خطی هم‌سبک مرجع: فقط خط (fill خالی) با سر و گوشهٔ گرد. */
private fun strokeIcon(
    name: String,
    strokeWidth: Float = 1.7f,
    vararg paths: String
): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        for (p in paths) {
            dropPath(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = strokeWidth
            ) { svgPath(p) }
        }
    }.build()

/** آیکون توپر (مثل حالت فعال Home در ناوبری مرجع که fill می‌گیرد). */
private fun filledIcon(name: String, vararg paths: String): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        for (p in paths) {
            dropPath(fill = SolidColor(Color.Black), stroke = null) { svgPath(p) }
        }
    }.build()

/** کل پک آیکون برنامه — هستهٔ عینِ مرجع (رشته‌های مسیر زیر از WalletApp.tsx). */
object DropIcons {

    // ===== عین مرجع: ‎ICONS‎ در WalletApp.tsx (خطوط ۳۵–۵۰) =====
    val Send: ImageVector = strokeIcon("Send", "M7 17 17 7M8.5 7H17v8.5")
    val Request: ImageVector = strokeIcon("Request", "M17 7 7 17M15.5 17H7V8.5")
    val Payment: ImageVector = strokeIcon(
        "Payment",
        "M4 8.5V6a2 2 0 0 1 2-2h2.5M15.5 4H18a2 2 0 0 1 2 2v2.5M20 15.500V18a2 2 0 0 1-2 2h-2.500M8.500 20H6a2 2 0 0 1-2-2v-2.500M7.500 12h9"
    )
    val Withdraw: ImageVector = strokeIcon(
        "Withdraw",
        
            "M5 9H4a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1h16a1 1 0 0 1 1 1v3a1 1 0 0 1-1 1h-1",
            "M6.5 7.500h11V19a1.500 1.500 0 0 1-1.500 1.500H8A1.500 1.500 0 0 1 6.500 19Z",
            circlePath(12f, 14f, 2.2f)
        
    )
    val Trophy: ImageVector = strokeIcon(
        "Trophy",
        
            "M8 4h8v5a4 4 0 0 1-8 0ZM8 6H5v1a3 3 0 0 0 3 3M16 6h3v1a3 3 0 0 1-3 3M12 13v4M8.500 20h7M10 20v-3h4v3",
            "M12 6.500v3"
        
    )
    val Bell: ImageVector = strokeIcon(
        "Bell",
        "M6 16.500V11a6 6 0 0 1 12 0v5.500l1.500 1.500h-15ZM10 20.500a2.200 2.200 0 0 0 4 0"
    )
    val Eye: ImageVector = strokeIcon(
        "Eye",
        
            "M2.500 12S6 5.500 12 5.500 21.500 12 21.500 12 18 18.500 12 18.500 2.500 12 2.500 12Z",
            circlePath(12f, 12f, 3f)
        
    )
    val EyeOff: ImageVector = strokeIcon(
        "EyeOff",
        "M3 3l18 18M10 5.700c7-1.200 11.500 6.300 11.500 6.300a18 18 0 0 1-3.200 3.800M14 18.300C7 19.500 2.500 12 2.500 12a18 18 0 0 1 4-4.500M9.900 9.900a3 3 0 0 0 4.200 4.200"
    )
    val ChevronDown: ImageVector = strokeIcon("ChevronDown", "m6 9 6 6 6-6")
    val ChevronRight: ImageVector = strokeIcon("ChevronRight", strokeWidth = 2.1f, "m9 5 7 7-7 7")
    /** آینهٔ ChevronRight مرجع برای جهت «جلو» در RTL (همان ضخامت و فرم). */
    val ChevronLeft: ImageVector = strokeIcon("ChevronLeft", strokeWidth = 2.1f, "m15 5-7 7 7 7")
    val Plus: ImageVector = strokeIcon("Plus", "M12 4v16M4 12h16")
    val Card: ImageVector = strokeIcon(
        "Card",
        roundRectPath(3f, 5f, 18f, 14f, 4f), "M3 10h18M7 15h4"
    )
    val History: ImageVector = strokeIcon(
        "History",
        
            "M11 21H7a3 3 0 0 1-3-3V6a3 3 0 0 1 3-3h9a3 3 0 0 1 3 3v4M8 8h7M8 12h4",
            circlePath(16.5f, 17f, 4.5f),
            "M16.500 15v2l1.500 1"
        
    )
    val Search: ImageVector = strokeIcon(
        "Search",
        circlePath(11f, 11f, 7.5f), "m16.500 16.500 4 4"
    )

    // ===== عین مرجع: Home ویژهٔ ناوبری (fill در حالت فعال) و Scan دکمهٔ مرکزی =====
    val Home: ImageVector = strokeIcon(
        "Home",
        
            "M3.500 10.500c0-1 .4-1.700 1.200-2.300l5.500-4.400a3 3 0 0 1 3.600 0l5.500 4.400c.8.600 1.200 1.300 1.200 2.300V17a4 4 0 0 1-4 4h-9a4 4 0 0 1-4-4Z",
            "M9 16.500h6"
        
    )
    val HomeFilled: ImageVector = filledIcon(
        "HomeFilled",
        "M3.500 10.500c0-1 .4-1.700 1.200-2.300l5.500-4.400a3 3 0 0 1 3.600 0l5.500 4.400c.8.600 1.200 1.300 1.200 2.300V17a4 4 0 0 1-4 4h-9a4 4 0 0 1-4-4Z"
    )
    val Scan: ImageVector = strokeIcon(
        "Scan",
        
            "M2.500 7V5a2.500 2.500 0 0 1 2.500-2.500h2M17 2.500h2A2.500 2.500 0 0 1 21.500 5v2M21.500 17v2a2.500 2.500 0 0 1-2.500 2.500h-2M7 21.500H5A2.500 2.500 0 0 1 2.500 19v-2",
            roundRectPath(6.5f, 6.5f, 4f, 4f, 1f),
            roundRectPath(13.5f, 6.5f, 4f, 4f, 1f),
            roundRectPath(6.5f, 13.5f, 4f, 4f, 1f),
            "M14 14h.01M17.500 14v3.500H14"
        
    )

    // ===== ادامهٔ پک با همان زبان خطی مرجع (مفاهیم اختصاصی اپ) =====

    val Sun: ImageVector = strokeIcon(
        "Sun",
        
            circlePath(12f, 12f, 3.6f),
            "M12 3v2.2M12 18.8V21M3 12h2.2M18.8 12H21M5.6 5.6l1.6 1.6M16.8 16.8l1.6 1.6M18.4 5.6l-1.6 1.6M7.2 16.8l-1.6 1.6"
        
    )
    val Moon: ImageVector = strokeIcon(
        "Moon",
        "M20.2 14.2A8.3 8.3 0 1 1 9.8 3.8a6.8 6.8 0 0 0 10.4 10.4Z"
    )
    val Sync: ImageVector = strokeIcon(
        "Sync",
        
            "M4.8 8.2A8 8 0 0 1 19 7M19 3.5V7h-4",
            "M19.2 15.8A8 8 0 0 1 5 17M5 20.5v-3.5h4"
        
    )
    val Refresh: ImageVector = strokeIcon(
        "Refresh",
        "M20 12a8 8 0 1 1-2.3-5M17.7 3.4v3.6h-3.6"
    )
    val Mic: ImageVector = strokeIcon(
        "Mic",
        
            roundRectPath(9f, 3f, 6f, 11f, 3f),
            "M5.5 11a6.5 6.5 0 0 0 13 0",
            "M12 17.5V20M8.8 20.5h6.4"
        
    )
    val Camera: ImageVector = strokeIcon(
        "Camera",
        
            roundRectPath(3f, 7f, 18f, 13f, 3f),
            circlePath(12f, 13.5f, 3.2f),
            "M8.5 7 10 4.5h4L15.5 7"
        
    )
    val Edit: ImageVector = strokeIcon(
        "Edit",
        "M4.5 19.5l1-4L16 5a2.12 2.12 0 0 1 3 3L8.5 18.5l-4 1Z", "M14.8 6.2l3 3"
    )
    val Trash: ImageVector = strokeIcon(
        "Trash",
        
            "M4 7h16",
            "M9.5 7V4.8a.8.8 0 0 1 .8-.8h3.4a.8.8 0 0 1 .8.8V7",
            "M6.8 7l.9 12.5a1.5 1.5 0 0 0 1.5 1.4h5.6a1.5 1.5 0 0 0 1.5-1.4L17.2 7",
            "M10 11v5M14 11v5"
        
    )
    val User: ImageVector = strokeIcon(
        "User",
        circlePath(12f, 8.2f, 3.4f), "M5 20a7 7 0 0 1 14 0"
    )
    val UserPlus: ImageVector = strokeIcon(
        "UserPlus",
        
            circlePath(11f, 8f, 3.3f),
            "M4.5 20a6.8 6.8 0 0 1 11.4-4.8",
            "M18 13.5v5.5M15.3 16.3h5.5"
        
    )
    val Lock: ImageVector = strokeIcon(
        "Lock",
        
            roundRectPath(5f, 10.5f, 14f, 9.5f, 2.5f),
            "M8.5 10.5V8a3.5 3.5 0 0 1 7 0v2.5",
            "M12 14.8v2"
        
    )
    val Clock: ImageVector = strokeIcon(
        "Clock",
        circlePath(12f, 12f, 8.5f), "M12 7.5V12l3.2 2"
    )
    val Check: ImageVector = strokeIcon("Check", "M4.5 12.8 9.8 18 19.5 7")
    val CheckCircle: ImageVector = strokeIcon(
        "CheckCircle",
        circlePath(12f, 12f, 8.5f), "M8.5 12.4l2.6 2.6 4.6-5.2"
    )
    val Close: ImageVector = strokeIcon("Close", "M6 6l12 12M18 6L6 18")
    val Minus: ImageVector = strokeIcon("Minus", "M5.5 12h13")
    val Copy: ImageVector = strokeIcon(
        "Copy",
        
            roundRectPath(8.5f, 8.5f, 11f, 12f, 2.5f),
            "M15.5 4H7A2.5 2.5 0 0 0 4.5 6.5v9A2.5 2.5 0 0 0 7 18h1.5"
        
    )
    val Print: ImageVector = strokeIcon(
        "Print",
        
            "M7 8V4.5A1.5 1.5 0 0 1 8.5 3h7A1.5 1.5 0 0 1 17 4.5V8",
            roundRectPath(4f, 8f, 16f, 7f, 2f),
            "M7 13.5h10v6.5H7Z",
            "M17.3 10.8h.01"
        
    )
    val Image: ImageVector = strokeIcon(
        "Image",
        
            roundRectPath(3.5f, 4.5f, 17f, 15f, 2.5f),
            circlePath(9f, 10f, 1.6f),
            "M4.5 17.8 9 13.3l3 3 4-4 3.5 3.5"
        
    )
    val Settings: ImageVector = strokeIcon(
        "Settings",
        
            "M3.5 7h17M3.5 12h17M3.5 17h17",
            circlePath(15.5f, 7f, 2.1f),
            circlePath(8.5f, 12f, 2.1f),
            circlePath(14f, 17f, 2.1f)
        
    )
    val More: ImageVector = filledIcon(
        "More",
        circlePath(5.5f, 12f, 1.7f),
        circlePath(12f, 12f, 1.7f),
        circlePath(18.5f, 12f, 1.7f)
    )
    val Login: ImageVector = strokeIcon(
        "Login",
        
            "M14 4h4.5A1.5 1.5 0 0 1 20 5.5v13A1.5 1.5 0 0 1 18.5 20H14",
            "M3.5 12H14M10.5 8l4 4-4 4"
        
    )
    val Box: ImageVector = strokeIcon(
        "Box",
        
            "M4 13.5 6.2 5h11.6L20 13.5V19a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 4 19v-5.5Z",
            "M4 13.5h4.8l1.7 2.3h3l1.7-2.3H20"
        
    )
    val Warning: ImageVector = strokeIcon(
        "Warning",
        
            "M12 4.2 3.8 19a1.2 1.2 0 0 0 1 1.8h14.4a1.2 1.2 0 0 0 1-1.8L12 4.2Z",
            "M12 10v4.2",
            "M12 16.9h.01"
        
    )
    val Error: ImageVector = strokeIcon(
        "Error",
        circlePath(12f, 12f, 8.5f), "M12 7.8V13", "M12 16.2h.01"
    )
    val Info: ImageVector = strokeIcon(
        "Info",
        circlePath(12f, 12f, 8.5f), "M12 7.8h.01", "M12 11v5"
    )
    val Circle: ImageVector = strokeIcon("Circle", circlePath(12f, 12f, 8.5f))
    /** صفحهٔ دیسک ترمز: دایرهٔ بیرونی + توپی مرکزی (دستهٔ BRAKE). */
    val Disc: ImageVector = strokeIcon(
        "Disc",
        circlePath(12f, 12f, 8.5f), circlePath(12f, 12f, 3f)
    )
    val Filter: ImageVector = strokeIcon(
        "Filter",
        "M4 5h16l-6.2 7.2v5.6l-3.6 1.8v-7.4L4 5Z"
    )
    val TrendingDown: ImageVector = strokeIcon(
        "TrendingDown",
        "M3.5 5.5 9 11.5l3.2-3.2 6.3 5.2", "M14.5 13.5h4v-4"
    )
    val Basket: ImageVector = strokeIcon(
        "Basket",
        
            "M5 10h14l-1.6 9.2a1.8 1.8 0 0 1-1.8 1.5H8.4a1.8 1.8 0 0 1-1.8-1.5L5 10Z",
            "M8.5 10 12 4l3.5 6",
            "M9.2 13.5v3.3M12 13.5v3.3M14.8 13.5v3.3"
        
    )
    val Truck: ImageVector = strokeIcon(
        "Truck",
        
            roundRectPath(3f, 6f, 11f, 9f, 1.5f),
            "M14 9.5h3.6L21 13v1.5h-7",
            "M3 15.8h2.6M9.4 15.8h5.2M18.4 15.8H21",
            circlePath(7.5f, 17.6f, 1.8f),
            circlePath(16.5f, 17.6f, 1.8f)
        
    )
    val Bottle: ImageVector = strokeIcon(
        "Bottle",
        
            "M9.8 3h4.4",
            "M10.5 3v4.2c0 .9-.4 1.5-1.1 2.1C7.9 10.2 7 11.2 7 13v6a2 2 0 0 0 2 2h6a2 2 0 0 0 2-2v-6c0-1.8-.9-2.8-2.4-3.7-.7-.6-1.1-1.2-1.1-2.1V3",
            "M7 13.5h10"
        
    )
    val Car: ImageVector = strokeIcon(
        "Car",
        
            "M6.5 11 8.3 6.8a1.8 1.8 0 0 1 1.7-1.1h4a1.8 1.8 0 0 1 1.7 1.1L17.5 11",
            "M4 11h16v4.5a1.5 1.5 0 0 1-1.5 1.5H5.5A1.5 1.5 0 0 1 4 15.5V11Z",
            circlePath(7.3f, 17.2f, 1.9f),
            circlePath(16.7f, 17.2f, 1.9f),
            "M9.2 17.2h5.6"
        
    )
    val Bolt: ImageVector = strokeIcon(
        "Bolt",
        "M13 3 5.2 13.2h4.6L9.3 21l7.9-10.4h-4.7L13 3Z"
    )
    val BoltOff: ImageVector = strokeIcon(
        "BoltOff",
        "M13 3 5.2 13.2h4.6L9.3 21l7.9-10.4h-4.7L13 3Z", "M4 4l16 16"
    )
    val Save: ImageVector = strokeIcon(
        "Save",
        
            "M5.5 3.5h10L20 8v11a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 4 19V5a1.5 1.5 0 0 1 1.5-1.5Z",
            "M8 3.5V9h8V3.5",
            "M8 20v-5.5h8V20"
        
    )
    val Link: ImageVector = strokeIcon(
        "Link",
        
            "M10.2 13.8a4.2 4.2 0 0 0 6 0l2.8-2.8a4.24 4.24 0 1 0-6-6L11.5 6.5",
            "M13.8 10.2a4.2 4.2 0 0 0-6 0L5 13a4.24 4.24 0 1 0 6 6l1.5-1.5"
        
    )
    val Swap: ImageVector = strokeIcon(
        "Swap",
        
            "M4 7.5h12.5M13.8 4 17.3 7.5l-3.5 3.5",
            "M20 16.5H7.5M10.2 13l-3.5 3.5 3.5 3.5"
        
    )
    val Grid: ImageVector = strokeIcon(
        "Grid",
        
            roundRectPath(4f, 4f, 7f, 7f, 2f),
            roundRectPath(13f, 4f, 7f, 7f, 2f),
            roundRectPath(4f, 13f, 7f, 7f, 2f),
            roundRectPath(13f, 13f, 7f, 7f, 2f)
        
    )
    val PlusCircle: ImageVector = strokeIcon(
        "PlusCircle",
        circlePath(12f, 12f, 8.5f), "M12 8.5v7M8.5 12h7"
    )
    val Megaphone: ImageVector = strokeIcon(
        "Megaphone",
        
            "M3.5 10.8v3.4L7 15l8.5 4.8a1 1 0 0 0 1.5-.9V6.1a1 1 0 0 0-1.5-.9L7 10l-3.5.8Z",
            "M7 15v4.2a1.8 1.8 0 0 0 1.8 1.8H10l-.8-5",
            "M20 9.5a4 4 0 0 1 0 5"
        
    )
    val Battery: ImageVector = strokeIcon(
        "Battery",
        
            roundRectPath(2.5f, 8f, 16f, 8f, 2.5f),
            "M21.5 11v2",
            "M5.5 11v2M9 11v2M12.5 11v2"
        
    )
    val ArrowUp: ImageVector = strokeIcon(
        "ArrowUp",
        "M12 19.5v-15M5.8 10.8 12 4.6l6.2 6.2"
    )
    /** پیکان برگشت برای چیدمان راست‌به‌چپ (معادل AutoMirrored.ArrowBack متریال): رو به راست. */
    val ArrowBack: ImageVector = strokeIcon(
        "ArrowBack",
        "M4.5 12h15M13.5 5.8 19.5 12l-6 6.2"
    )
    val Receipt: ImageVector = strokeIcon(
        "Receipt",
        
            "M6.5 3.5h11v17l-2.8-1.8-2.7 1.8-2.7-1.8-2.8 1.8v-17Z",
            "M9 8h6M9 11.5h6M9 15h4"
        
    )
}
