package com.hydro.salimvand.ui.theme

import androidx.compose.ui.unit.dp

/**
 * فاصله‌ها و شعاع‌های متناظر با WalletApp.tsx ریپوی مرجع (Drop).
 * همهٔ اعداد از CSS مرجع گرفته شده‌اند (px طرح اصلی = dp اندروید):
 *  - .card ‏25px‎، .hero پایین ‏30px‎، .sheet بالا ‏30px‎، .screen ‏50px‎
 *  - .dark-btn/.chip ‏11px‎، .tx-icon ‏10px‎، button.view ‏12px‎
 *  - .cta/input/.row ‏14px‎، .pills ‏20px‎، .toast ‏16px‎
 *  - پیل درصد ‏8px‎، دکمهٔ چشم ‏6px‎، .finder ‏28px‎، .add خط‌چین ‏10px‎
 *  - کلید کی‌پد ‏12px‎، باکس گسترش‌یافته ‏14px‎
 */
object Dimens {
    /** کارت اصلی مرجع (.card) — ۲۵ برای گوشه‌های بالا */
    val RadiusCard = 25.dp
    /** گوشه‌های پایین کارت‌های خلاصه — انحنای نرم و واضح ۴۵ */
    val RadiusCardBottom = 45.dp
    /** دکمهٔ اصلی/ورودی/ردیف شیت (.cta/input/.row) — ۱۴ */
    val RadiusControl = 14.dp
    /** کاشی تیره و چیپ (.dark-btn/.chip) — ۱۱ */
    val RadiusChip = 11.dp
    /** پیل فیلتر (.pills) — ۲۰ */
    val RadiusPill = 20.dp
    /** کاشی آیکون تراکنش (.tx-icon) — ۱۰ */
    val RadiusThumb = 10.dp
    /** شیت پایین (.sheet) — ۳۰ */
    val RadiusSheet = 30.dp
    /** آیتم ناوبری — ۱۱ */
    val RadiusNavItem = 11.dp
    /** گوشه‌های بالای داک — انحنای افقی ۴۵ */
    val RadiusNavTop = 45.dp
    /** ارتفاع قوس بالای داک؛ ۳۰ برای نزدیک ماندن منو به نوار ناوبری سیستم */
    val RadiusNavTopVertical = 30.dp

    // --- شعاع‌های دقیق مرجع برای کاربردهای خاص ---
    /** گوشهٔ پایین پوسته (.hero) — ۳۰ */
    val RadiusHeroBottom = 30.dp
    /** کاشی آیکون تراکنش (.tx-icon) — ۱۰ */
    val RadiusTxIcon = 10.dp
    /** دکمهٔ «مشاهده همه» (button.view) — ۱۲ */
    val RadiusViewAll = 12.dp
    /** پیل درصد/بج (پیل «↑ 24%») — ۸ */
    val RadiusBadge = 8.dp
    /** دکمهٔ چشم روی کارت — ۶ */
    val RadiusEye = 6.dp
    /** قاب اسکن (.finder) — ۲۸ */
    val RadiusFinder = 28.dp
    /** توست (.toast) — ۱۶ */
    val RadiusToast = 16.dp
    /** باکس گسترش‌یافتهٔ کارت (Income/Expense) — ۱۴ */
    val RadiusExpandedBox = 14.dp
    /** دکمهٔ افزودن خط‌چین (.add) — ۱۰ */
    val RadiusAddDashed = 10.dp
    /** کلید کی‌پد (.keys button) — ۱۲ */
    val RadiusKey = 12.dp
    /** صفحهٔ مرجع (.screen) — ۵۰ (فقط برای مرجع؛ در اندروید صفحه تمام‌عرض است) */
    val RadiusScreen = 50.dp

    /** حاشیهٔ مویی برای کارت‌ها و فیلدها؛ به‌جای استروک ضخیم بصری. */
    val Hairline = 0.5.dp

    val ScreenPadding = 17.dp
    val CardPadding = 11.dp
    val GapSmall = 4.dp
    val GapCard = 8.dp
    val GapSection = 14.dp

    /** ارتفاع دکمهٔ اصلی (.cta) — ۴۲ */
    val ControlMinHeight = 42.dp
    val ChipMinHeight = 34.dp
    /** دکمهٔ تیرهٔ هدر (.dark-btn) — ۳۳ */
    val IconButtonSize = 33.dp
    val SquareButtonSize = 33.dp
    val HeaderHeight = 57.dp
    val NavHeight = 62.dp
    /** ارتفاع قوسِ وسط داک بالای نوار — در مرجع فقط ۱۴٫۵ از ۷۷ ارتفاع نوار (WalletApp) */
    val NavHillHeight = 14.5.dp
    /** ارتفاع کامل لایهٔ شناور منو؛ بدون فاصلهٔ اضافی از نوار ناوبری سیستم */
    val NavOverlayHeight = 92.dp
    /** فضای محتوا بالای داک + inset، با همان حاشیهٔ امن قبلی */
    val BottomSafeSpace = 136.dp
}
