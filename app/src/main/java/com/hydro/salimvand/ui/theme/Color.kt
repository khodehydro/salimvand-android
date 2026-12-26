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
    val LimeCard = Color(0xFFDFF26F)
    /** بالاترین نقطهٔ گرادیان هدر */
    val LimeHeroTop = Color(0xFFA9C51F)
    /** انتهای گرادیان هدر؛ بالای بدنهٔ لایم کارت موجودی دقیقاً همین رنگ است تا هدر و کارت یک سطحِ بی‌درز دیده شوند */
    val LimeHeroBottom = Color(0xFFD5EE55)
    /** عمیق‌ترین لایمِ نوار زیر کارت؛ ادامهٔ همان گرادیان هدر تا پایین کارت */
    val LimeHeroDeep = Color(0xFFC3DE2C)
    /** بدنهٔ تیرهٔ صفحه */
    val Deep = Color(0xFF0D1602)
    /** کارت‌های تیره روی بدنه (مخاطبین منتخب تصویر) */
    val CardDark = Color(0xFF152104)
    /** کاشی آیکون تراکنش‌ها روی بدنهٔ تیره */
    val TileDark = Color(0xFF152104)
    /** مشکی دکمه‌های اکشن روی کارت و هدر */
    val Black = Color(0xFF1B1F0C)
    /** گرادیان دکمهٔ مرکزی زیتونی */
    val OliveTop = Color(0xFF8B9D27)
    val OliveBottom = Color(0xFF1C2402)
    /** لایمِ عمیق‌ترِ دایرهٔ چشم کنار عدد کارت (از برش تصویر) */
    val LimeDeep = Color(0xFFC4E23C)
    /** پیل سبز درصد روی کارت */
    val GreenPill = Color(0xFF087408)
    /** آیکون/برچسب غیرفعال روی داک لایم */
    val MutedOnLime = Color(0xFF6C7A2C)
    /** متن تیره روی لایم */
    val OnLime = Color(0xFF10150A)
    val OnLimeMuted = Color(0xFF3D5410)
    // --- مقادیر دقیقِ WalletApp.tsx ریپوی Drop (منبع واحد مرجع وب) ---
    /** توقف دوم گرادیان هیرو: linear-gradient(160deg,#a9c51f,#bdda22 45%,#c6e030 75%,#d5ee55) */
    val HeroSecond = Color(0xFFBDDA22)
    val HeroThird = Color(0xFFC6E030)
    /** حباب نورانی هیرو: radial-gradient(#efff8a80,transparent 70%) */
    val HeroBlob = Color(0x80EFFF8A)
    /** زبانهٔ شورون زیر هیرو: fill:#c3de2c */
    val TabLime = Color(0xFFC3DE2C)
    /** متن‌های روی کارت لایم در مرجع */
    val CardLabel = Color(0xFF12170A)
    val CardAmount = Color(0xFF0D1203)
    val ActionLabel = Color(0xFF11160A)
    /** متن پیل درصد: #e9ffd0 روی #087408 */
    val PillText = Color(0xFFE9FFD0)
    /** میانهٔ گرادیان شعاعی دکمهٔ مرکزی: #8b9d27,#475209 50%,#1c2402 */
    val OliveMid = Color(0xFF475209)
    val NavActive = Color(0xFF0C1002)
    val FabIcon = Color(0xFFE6F98A)
    val FabRing = Color(0xFF8CA30E)
    /** باکس‌های درآمد/هزینه هنگام باز شدن کارت: #c9e542 */
    val ExpandedBox = Color(0xFFC9E542)
    /** حاشیهٔ View all: #66733f — حاشیهٔ خط‌چین «+»: #8a9c4c */
    val ViewAllBorder = Color(0xFF66733F)
    val DashedBorder = Color(0xFF8A9C4C)
    /** زیرمتن مخاطب #a9b291 — تراکنش‌ها #a3ab8e و #8f987c — مبالغ #f8736b/#dff7a0 */
    val ContactSub = Color(0xFFA9B291)
    val TxSub = Color(0xFFA3AB8E)
    val TodayText = Color(0xFF8F987C)
    val TxOut = Color(0xFFF8736B)
    val TxIn = Color(0xFFDFF7A0)
    /** توست و شیت و دستگیرهٔ شیت در مرجع */
    val ToastBg = Color(0xFF11160A)
    val ToastText = Color(0xFFE9FB8C)
    val SheetBg = Color(0xFF141F05)
    val Grab = Color(0xFF4D5A2A)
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
    surface = Color(0xFF152104),
    surface2 = Color(0xFF19300D),
    surface3 = Color(0xFF213006),
    border = Color(0xFF2B4A17),
    border2 = Color(0xFF3E641F),
    text = Color(0xFFFFFFFF),
    text2 = Color(0xFFCBDDB2),
    text3 = Color(0xFF95AB7F),
    primary = Brand.C200,
    primaryHover = Color(0xFFCDE85A),
    primaryFg = Color(0xFF11160A),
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
