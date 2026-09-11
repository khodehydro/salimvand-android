package com.hydro.salimvand.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * پالت برند سلیم‌وند.
 * مقادیر دقیقاً از توکن‌های پنل وب (mobile-admin/styles.css) برداشته شده‌اند تا
 * ظاهر اندروید و وب یکسان باشد.
 */
object Brand {
    val C950 = Color(0xFF04121F)
    val C900 = Color(0xFF071C30)
    val C850 = Color(0xFF0A2440)
    val C800 = Color(0xFF0D2B4B)
    val C700 = Color(0xFF124270)
    val C600 = Color(0xFF175894)
    val C500 = Color(0xFF1F6FBE)
    val C400 = Color(0xFF3F8EDE)
    val C300 = Color(0xFF7FB5EA)
    val C200 = Color(0xFFBCD7F5)
    val C100 = Color(0xFFE0ECFA)
    val C50 = Color(0xFFF1F6FD)
}

/**
 * معادل متغیرهای CSS در پوستهٔ روشن و تاریک.
 */
@Immutable
data class AppColors(
    val brand950: Color,
    val brand900: Color,
    val brand850: Color,
    val brand800: Color,
    val brand700: Color,
    val brand600: Color,
    val brand500: Color,
    val brand400: Color,
    val brand300: Color,
    val brand200: Color,
    val brand100: Color,
    val brand50: Color,
    val background: Color,
    val surface: Color,
    val surface2: Color,
    val surface3: Color,
    val border: Color,
    val border2: Color,
    val text: Color,
    val text2: Color,
    val text3: Color,
    val primary: Color,
    val primaryHover: Color,
    val primaryFg: Color,
    val link: Color,
    val ok: Color,
    val okSoft: Color,
    val warn: Color,
    val warnSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val infoSoft: Color,
    val isDark: Boolean
) {
    // مشتق‌شده از رفتار پوستهٔ تاریک در CSS
    val chipActiveBg: Color get() = if (isDark) surface3 else brand50
    val chipActiveFg: Color get() = if (isDark) brand300 else brand700
    val chipActiveBorder: Color get() = if (isDark) brand500 else brand300
    val tileBg: Color get() = if (isDark) surface3 else brand50
    val tileFg: Color get() = if (isDark) brand300 else brand600
    val navActiveBg: Color get() = if (isDark) surface3 else brand50
    val navActiveFg: Color get() = if (isDark) brand300 else brand700
    val softBg: Color get() = if (isDark) surface3 else brand50
    val softFg: Color get() = if (isDark) brand300 else brand700
}

val LightAppColors = AppColors(
    brand950 = Brand.C950,
    brand900 = Brand.C900,
    brand850 = Brand.C850,
    brand800 = Brand.C800,
    brand700 = Brand.C700,
    brand600 = Brand.C600,
    brand500 = Brand.C500,
    brand400 = Brand.C400,
    brand300 = Brand.C300,
    brand200 = Brand.C200,
    brand100 = Brand.C100,
    brand50 = Brand.C50,
    background = Color(0xFFF3F6FA),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFF7FAFD),
    surface3 = Color(0xFFEEF3F9),
    border = Color(0xFFDCE4EE),
    border2 = Color(0xFFC8D4E3),
    text = Color(0xFF0B1C2F),
    text2 = Color(0xFF4A5F79),
    text3 = Color(0xFF8095AD),
    primary = Brand.C800,
    primaryHover = Brand.C850,
    primaryFg = Color.White,
    link = Brand.C600,
    ok = Color(0xFF0F8F52),
    okSoft = Color(0xFFE3F5EA),
    warn = Color(0xFFB9770B),
    warnSoft = Color(0xFFFDF0D9),
    danger = Color(0xFFC8383C),
    dangerSoft = Color(0xFFFBE7E8),
    infoSoft = Color(0xFFE6F1FC),
    isDark = false
)

val DarkAppColors = AppColors(
    brand950 = Brand.C950,
    brand900 = Brand.C900,
    brand850 = Brand.C850,
    brand800 = Brand.C800,
    brand700 = Brand.C700,
    brand600 = Brand.C600,
    brand500 = Brand.C500,
    brand400 = Brand.C400,
    brand300 = Brand.C300,
    brand200 = Brand.C200,
    brand100 = Brand.C100,
    brand50 = Brand.C50,
    background = Color(0xFF050B14),
    surface = Color(0xFF0D1826),
    surface2 = Color(0xFF111F31),
    surface3 = Color(0xFF16283C),
    border = Color(0xFF1D3049),
    border2 = Color(0xFF294061),
    text = Color(0xFFEAF1F9),
    text2 = Color(0xFF9DB1C8),
    text3 = Color(0xFF6C8299),
    primary = Brand.C500,
    primaryHover = Brand.C400,
    primaryFg = Color(0xFF04101C),
    link = Color(0xFF69A8E6),
    ok = Color(0xFF3ECF8E),
    okSoft = Color(0xFF0D2F24),
    warn = Color(0xFFF0B454),
    warnSoft = Color(0xFF332509),
    danger = Color(0xFFFF7A7F),
    dangerSoft = Color(0xFF3A1618),
    infoSoft = Color(0xFF102C48),
    isDark = true
)
