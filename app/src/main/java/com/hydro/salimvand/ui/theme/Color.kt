package com.hydro.salimvand.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * پالت ثابتِ کروم (هدر، داک، پوستهٔ کارت) — در هر دو تم روشن و تیره ثابت می‌ماند:
 * هدر و داک همیشه سرمه‌ایِ رنگ شاخص برنامه‌اند و لایمِ مرجع با سرمه‌ای جایگزین شده است.
 * فقط بدنهٔ محتوا با تم تغییر می‌کند (روشن: سفید، تیره: خاکستری روشن — پایین فایل).
 * ساختار و منحنی‌های مرجع (WalletApp.tsx) حفظ شده‌اند؛ فقط رنگ سطوح عوض شده است:
 *  - پوسته/هدر/داک: گرادیان سرمه‌ای تا ‎#071C30‎
 *  - کارت داخلی نزدیک به پوسته (جای کارت ‎#DFF26F‎ مرجع): ‎#EDF1F5‎ با متن سرمه‌ای
 *  - کاشی‌های تیره و دکمه‌های هدر: ‎#14324F‎ با آیکون روشن
 */
object Zeynx {
    /** رنگ شاخص برنامه — سرمه‌ای دقیق ‎#071C30‎ */
    val Accent = Color(0xFF071C30)
    /** سرمه‌ای روشن‌تر برای دکمه‌های هدر، آواتار و کاشی‌های تیره */
    val AccentLight = Color(0xFF14324F)
    /** بالای گرادیان پوسته/هدر */
    val AccentMid = Color(0xFF0E2E49)

    /** کارت داخلی روشن روی پوستهٔ سرمه‌ای (جای ‎#DFF26F‎ مرجع) */
    val PaleCard = Color(0xFFEDF1F5)
    /** نام قدیمی کارت روشن — همان سطح روشن (سازگاری فراخوان‌ها) */
    val LimeCard = Color(0xFFEDF1F5)
    /**
     * زمینهٔ کارت داخلی روی پوسته — آبیِ روشنِ نزدیک به گرادیان پوسته،
     * مثل نسبت کارت ‎#DFF26F‎ به پوستهٔ لایم در مرجع (نه سفیدِ جدا از پوسته).
     */
    val CardOnShell = Color(0xFF35648C)

    /** گرادیان عمیق آبی-فیروزه‌ای برای کارت موجودی؛ تضاد متن روشن حفظ شده است. */
    val CardGradientTop = Color(0xFF2C7A8C)
    val CardGradientMiddle = Color(0xFF1B5573)
    val CardGradientBottom = Color(0xFF102F4B)
    val CardGradientGlow = Color(0x59A8E6FF)

    /** توقف‌های گرادیان پوسته — معادل ‎linear-gradient(160deg,…)‎ مرجع با سرمه‌ای */
    val LimeHeroTop = Color(0xFF0E2E49)
    val HeroSecond = Color(0xFF0A2438)
    val HeroThird = Color(0xFF081E30)
    val LimeHeroBottom = Color(0xFF071C30)
    val LimeHeroDeep = Color(0xFF071C30)
    /** زبانهٔ شورون زیر پوسته — هم‌رنگ انتهای گرادیان پوسته */
    val TabLime = Color(0xFF071C30)
    /** حباب نورانی روی پوستهٔ سرمه‌ای: سفید با آلفای ملایم */
    val HeroBlob = Color(0x59FFFFFF)

    /** پس‌زمینهٔ تیرهٔ لوگو و کاشی عکس کالا — سرمه‌ای شاخص */
    val Deep = Color(0xFF071C30)
    val CardDark = Color(0xFF071C30)
    val TileDark = Color(0xFF071C30)
    /** کاشی/دکمهٔ تیره روی سطوح روشن و هدر — سرمه‌ای روشن‌تر از پوسته */
    val Black = Color(0xFF14324F)

    /** گرادیان شعاعی دکمهٔ مرکزی روی داک سرمه‌ای */
    val OliveTop = Color(0xFF2C5F8F)
    val OliveMid = Color(0xFF17456E)
    val OliveBottom = Color(0xFF071C30)
    val FabIcon = Color(0xFFFFFFFF)
    val FabRing = Color(0xFF5B8CC0)

    /** دایرهٔ چشم روی کارت روشن — خاکستری-آبی روشن با آیکون سرمه‌ای */
    val LimeDeep = Color(0xFFC7D5E3)
    /** پیل روی کارت روشن — سرمه‌ای شاخص با متن سفید */
    val GreenPill = Color(0xFF071C30)
    val PillText = Color(0xFFFFFFFF)

    /** آیکون/برچسب غیرفعال روی داک سرمه‌ای */
    val MutedOnLime = Color(0xFF8AA3BC)
    val NavMuted = Color(0xFF8AA3BC)
    /** آیکون/برچسب فعال روی داک سرمه‌ای */
    val NavActive = Color(0xFFFFFFFF)

    /** متن تیره روی سطح روشن (کارت داخلی) */
    val OnLime = Color(0xFF071C30)
    /** متن فرعی روی سطح روشن */
    val OnLimeMuted = Color(0xFF63788F)
    /** متن فرعی روی هدر سرمه‌ای */
    val HeaderMuted = Color(0xFFA9BCD4)

    // --- متن‌های روی کارت روشن در مرجع، با معادل سرمه‌ای/خاکستری ---
    val CardLabel = Color(0xFFD7E5F2)
    val CardAmount = Color(0xFFFFFFFF)
    val ActionLabel = Color(0xFFEAF2F8)
    /** باکس‌های گسترش‌یافتهٔ کارت — آبی تیره‌تر از کارت به‌جای ‎#C9E542‎ مرجع */
    val ExpandedBox = Color(0xFF274B68)

    /** حاشیه‌ها و خط‌چین‌ها (کاربردهای بدنه از رنگ تم می‌گیرند؛ این‌ها جایگزین ثابت‌اند) */
    val ViewAllBorder = Color(0xFFA9BCCD)
    val DashedBorder = Color(0xFFA9BCCD)
    val ContactSub = Color(0xFF66798F)
    val TxSub = Color(0xFF66798F)
    val TodayText = Color(0xFF66798F)
    val TxOut = Color(0xFFD64545)
    val TxIn = Color(0xFF1F5C8B)

    /** توست سرمه‌ای شاخص با متن روشن */
    val ToastBg = Color(0xFF071C30)
    val ToastText = Color(0xFFEAF2F8)
    /** پس‌زمینهٔ پیش‌فرض شیت (بدنه از سطح تم می‌گیرد؛ این مقدار پشتیبان است) */
    val SheetBg = Color(0xFFFFFFFF)
    val Grab = Color(0xFFA9BCCD)
}

/**
 * مقیاس سرمه‌ایِ برند — از روشن‌ترین (۵۰) تا تیره‌ترین (۹۵۰)، با رنگ شاخص
 * دقیق ‎#071C30‎ در نقطهٔ ‎۹۰۰‎. قرارداد قبلی حفظ شده است: ۵۰/۱۰۰ پس‌زمینهٔ
 * نرم، ۲۰۰/۳۰۰ متن و آیکون روی سطح روشن، ۷۰۰/۸۰۰ متن یا زمینهٔ تیره، ۹۰۰/۹۵۰ تیره‌ترین.
 */
object Brand {
    val C50 = Color(0xFFF0F4F8)
    val C100 = Color(0xFFD9E4EF)
    val C200 = Color(0xFFB4C8DD)
    val C300 = Color(0xFF7FA3C4)
    val C400 = Color(0xFF4A7396)
    val C500 = Color(0xFF2E587D)
    val C600 = Color(0xFF1D4262)
    val C700 = Color(0xFF12314D)
    val C800 = Color(0xFF0D273D)
    val C900 = Color(0xFF071C30)
    val C950 = Color(0xFF040E1A)
}

/**
 * توکن‌های تم. هدر و داک در هر دو تم ثابت و سرمه‌ای‌اند (Zeynx)؛ فقط بدنه
 * تغییر می‌کند: تم روشن = سفید، تم تیره = خاکستری روشن، با متن سرمه‌ای در هر دو.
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
    // چیپِ انتخاب‌شده با رنگ شاخص برنامه: زمینهٔ سرمه‌ای، متن سفید
    val chipActiveBg: Color get() = primary
    val chipActiveFg: Color get() = primaryFg
    val chipActiveBorder: Color get() = brand700
    // کاشی آیکون روی بدنهٔ روشن: سطح سوم تم با آیکون سرمه‌ای
    val tileBg: Color get() = surface3
    val tileFg: Color get() = primary
    val navActiveBg: Color get() = primary
    val navActiveFg: Color get() = primaryFg
    // سطح نرم روی بدنهٔ روشن + متن سرمه‌ایِ خوانا
    val softBg: Color get() = brand100
    val softFg: Color get() = brand700
}

/** تم روشن: بدنهٔ سفید، کارت‌ها خاکستری بسیار روشن، متن و رنگ شاخص سرمه‌ای ‎#071C30‎. */
val LightAppColors = AppColors(
    brand950 = Brand.C950,
    brand900 = Brand.C900,
    brand850 = Brand.C800,
    brand800 = Brand.C800,
    brand700 = Brand.C700,
    brand600 = Brand.C600,
    brand500 = Brand.C500,
    brand400 = Brand.C400,
    brand300 = Color(0xFF1F5C8B),
    brand200 = Brand.C200,
    brand100 = Brand.C100,
    brand50 = Brand.C50,
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFF4F6F8),
    surface2 = Color(0xFFE9EEF2),
    surface3 = Color(0xFFDDE5EC),
    border = Color(0xFFCFD9E2),
    border2 = Color(0xFFA9BCCD),
    text = Color(0xFF071C30),
    text2 = Color(0xFF33475E),
    text3 = Color(0xFF66798F),
    primary = Brand.C900,
    primaryHover = Brand.C700,
    primaryFg = Color(0xFFFFFFFF),
    link = Color(0xFF14507A),
    ok = Color(0xFF177245),
    okSoft = Color(0xFFE1F0E6),
    warn = Color(0xFFA96A12),
    warnSoft = Color(0xFFFAEED3),
    danger = Color(0xFFC23B3B),
    dangerSoft = Color(0xFFFBE9E9),
    infoSoft = Color(0xFFE3EDF7),
    isDark = false
)

/** تم تیره: بدنهٔ خاکستری روشن، کارت‌های سفید، متن سرمه‌ای (هدر و داک همچنان ثابت سرمه‌ای). */
val DarkAppColors = AppColors(
    brand950 = Brand.C950,
    brand900 = Brand.C900,
    brand850 = Brand.C800,
    brand800 = Brand.C800,
    brand700 = Brand.C700,
    brand600 = Brand.C600,
    brand500 = Brand.C500,
    brand400 = Brand.C400,
    brand300 = Color(0xFF1F5C8B),
    brand200 = Brand.C200,
    brand100 = Brand.C100,
    brand50 = Brand.C50,
    background = Color(0xFFDDE3EA),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFEBEEF3),
    surface3 = Color(0xFFD3DCE7),
    border = Color(0xFFB4C2D4),
    border2 = Color(0xFF8499B0),
    text = Color(0xFF071C30),
    text2 = Color(0xFF33475E),
    text3 = Color(0xFF66798F),
    primary = Brand.C900,
    primaryHover = Brand.C700,
    primaryFg = Color(0xFFFFFFFF),
    link = Color(0xFF14507A),
    ok = Color(0xFF177245),
    okSoft = Color(0xFFE1F0E6),
    warn = Color(0xFFA96A12),
    warnSoft = Color(0xFFFAEED3),
    danger = Color(0xFFC23B3B),
    dangerSoft = Color(0xFFFBE9E9),
    infoSoft = Color(0xFFE3EDF7),
    isDark = true
)
