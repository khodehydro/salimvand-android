package com.hydro.salimvand.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * پالت لایمِ تصویر مرجع (zeynx / Mobile App 2025):
 * ناحیهٔ بالای صفحه و کارت/IUC پایینی لایم روشن، بدنهٔ صفحه سبز بسیار تیره،
 * دکمه‌های اکشن مشکی با آیکون لایم و دکمهٔ مرکزی زیتونی.
 * رنگ‌ها مستقیم از تصویر مرجع نمونه‌برداری شده‌اند:
 *  - کارت روشن و داک پایین: #DEF26F
 *  - بدنهٔ تیره: #0A1600
 *  - کاشی آیکون روی بدنهٔ تیره: #192809
 *  - پیل سبز «۲۴٪»: #0B7A18
 */
object Zeynx {
    /** لایم روشن کارت موجودی و داک پایینی */
    val LimeCard = Color(0xFFDEF26F)
    /** بالاترین نقطهٔ گرادیان هدر */
    val LimeHeroTop = Color(0xFFCDEA4D)
    /** انتهای گرادیان هدر؛ بالای بدنهٔ لایم کارت موجودی دقیقاً همین رنگ است تا هدر و کارت یک سطحِ بی‌درز دیده شوند */
    val LimeHeroBottom = Color(0xFFA9CB31)
    /** عمیق‌ترین لایمِ نوار زیر کارت؛ ادامهٔ همان گرادیان هدر تا پایین کارت */
    val LimeHeroDeep = Color(0xFF9CC22B)
    /** بدنهٔ تیرهٔ صفحه */
    val Deep = Color(0xFF0A1600)
    /** کارت‌های تیره روی بدنه (مخاطبین منتخب تصویر) */
    val CardDark = Color(0xFF152A0B)
    /** کاشی آیکون تراکنش‌ها روی بدنهٔ تیره */
    val TileDark = Color(0xFF192809)
    /** مشکی دکمه‌های اکشن روی کارت و هدر */
    val Black = Color(0xFF111408)
    /** گرادیان دکمهٔ مرکزی زیتونی */
    val OliveTop = Color(0xFF9DC22E)
    val OliveBottom = Color(0xFF4E6B08)
    /** لایمِ عمیق‌ترِ دایرهٔ چشم کنار عدد کارت (از برش تصویر) */
    val LimeDeep = Color(0xFFC6E653)
    /** پیل سبز درصد روی کارت */
    val GreenPill = Color(0xFF0B7A18)
    /** آیکون/برچسب غیرفعال روی داک لایم */
    val MutedOnLime = Color(0xFF6B7A45)
    /** متن تیره روی لایم */
    val OnLime = Color(0xFF16280A)
    val OnLimeMuted = Color(0xFF3D5410)
}

/**
 * مقیاس سبز/لایم برند — از روشن‌ترین (۵۰) تا تیره‌ترین (۹۵۰).
 * قرارداد قبلی رنگ‌ها حفظ شده است: ۵۰/۱۰۰ پس‌زمینهٔ نرم/کانتینر روشن،
 * ۲۰۰/۳۰۰ متن و آیکون روشن روی زمینهٔ تیره، ۷۰۰/۸۰۰ متن یا زمینهٔ تیره،
 * ۹۰۰/۹۵۰ تیره‌ترین سطح‌ها.
 */
object Brand {
    val C50 = Color(0xFFF9FFE8)
    val C100 = Color(0xFFF2FFBE)
    val C200 = Color(0xFFDEF26F)
    val C300 = Color(0xFFC6E653)
    val C400 = Color(0xFFAAD63E)
    val C500 = Color(0xFF8FBC2E)
    val C600 = Color(0xFF77A324)
    val C700 = Color(0xFF5E841B)
    val C800 = Color(0xFF47640F)
    val C900 = Color(0xFF334A08)
    val C950 = Color(0xFF1E3004)
}

/**
 * معادل متغیرهای پوسته. هر دو حالت (روشن/تاریکِ قبلی) اکنون نسخه‌های
 * تیره‌سبزِ همان تصویر مرجع‌اند: بدنه همیشه سبز بسیار تیره است، کارت‌ها
 * سبز تیره، متن سفید و رنگ اصلی لایم روشن — دقیقاً مثل تصویر.
 * دکمهٔ تغییر پوسته در هدر بین دو عمقِ تیره切换 می‌کند.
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
    // چیپِ انتخاب‌شده عین تصویر: زمینهٔ لایم روشن، متن سبز تیره
    val chipActiveBg: Color get() = Brand.C200
    val chipActiveFg: Color get() = Brand.C950
    val chipActiveBorder: Color get() = Brand.C600
    // کاشی آیکون: مشکیِ تصویر با آیکون لایم
    val tileBg: Color get() = Zeynx.TileDark
    val tileFg: Color get() = Brand.C200
    val navActiveBg: Color get() = Brand.C200
    val navActiveFg: Color get() = Color(0xFF101408)
    // سطح نرم روی بدنهٔ تیره + متن لایم روشن
    val softBg: Color get() = surface3
    val softFg: Color get() = Brand.C300
}

val LightAppColors = AppColors(
    brand950 = Brand.C950,
    brand900 = Brand.C900,
    brand850 = Brand.C800,
    brand800 = Brand.C800,
    brand700 = Brand.C700,
    brand600 = Brand.C600,
    brand500 = Brand.C500,
    brand400 = Brand.C400,
    brand300 = Brand.C300,
    brand200 = Brand.C200,
    brand100 = Brand.C100,
    brand50 = Brand.C50,
    background = Zeynx.Deep,
    surface = Color(0xFF152A0B),
    surface2 = Color(0xFF19300D),
    surface3 = Color(0xFF203D12),
    border = Color(0xFF2B4A17),
    border2 = Color(0xFF3E641F),
    text = Color(0xFFFFFFFF),
    text2 = Color(0xFFCBDDB2),
    text3 = Color(0xFF95AB7F),
    primary = Brand.C200,
    primaryHover = Color(0xFFCDE85A),
    primaryFg = Color(0xFF16280A),
    link = Brand.C300,
    ok = Color(0xFF5BD97A),
    okSoft = Color(0xFF0F2F18),
    warn = Color(0xFFFFC24D),
    warnSoft = Color(0xFF33250A),
    danger = Color(0xFFFF7D84),
    dangerSoft = Color(0xFF3A1512),
    infoSoft = Color(0xFF1B3310),
    isDark = false
)

val DarkAppColors = AppColors(
    brand950 = Brand.C950,
    brand900 = Brand.C900,
    brand850 = Brand.C800,
    brand800 = Brand.C800,
    brand700 = Brand.C700,
    brand600 = Brand.C600,
    brand500 = Brand.C500,
    brand400 = Brand.C400,
    brand300 = Brand.C300,
    brand200 = Brand.C200,
    brand100 = Brand.C100,
    brand50 = Brand.C50,
    background = Color(0xFF050D01),
    surface = Color(0xFF0D1E05),
    surface2 = Color(0xFF11260A),
    surface3 = Color(0xFF17300D),
    border = Color(0xFF223E12),
    border2 = Color(0xFF33561B),
    text = Color(0xFFFFFFFF),
    text2 = Color(0xFFB7CBA0),
    text3 = Color(0xFF82996E),
    primary = Color(0xFFCDE85A),
    primaryHover = Color(0xFFBEDE45),
    primaryFg = Color(0xFF0E1D04),
    link = Color(0xFFBFE052),
    ok = Color(0xFF4CC96E),
    okSoft = Color(0xFF0C2613),
    warn = Color(0xFFF5B544),
    warnSoft = Color(0xFF2A1E07),
    danger = Color(0xFFFF6F78),
    dangerSoft = Color(0xFF311310),
    infoSoft = Color(0xFF152B0C),
    isDark = true
)
