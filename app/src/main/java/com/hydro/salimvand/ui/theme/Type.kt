package com.hydro.salimvand.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.hydro.salimvand.R

/**
 * فونت سراسری رابط فارسی: استعداد (Estedad-FD؛ ارقام فارسی هم‌عرض برای
 * اعداد مالی و موجودی) با چهار وزن محلی — مجوز OFL، متن مجوز در
 * assets/estedad_ofl.txt. همهٔ متن‌های Compose، فیلدهای ورودی، کامپوننت‌های
 * Material و تصویر فاکتور با یک خانواده نمایش داده می‌شوند؛ بدون وابستگی
 * به فونت نصب‌شده روی گوشی.
 */
private val Estedad = FontFamily(
    Font(R.font.estedad_regular, FontWeight.Normal),
    Font(R.font.estedad_medium, FontWeight.Medium),
    Font(R.font.estedad_semibold, FontWeight.SemiBold),
    Font(R.font.estedad_bold, FontWeight.Bold)
)

// افزایش کوچک (۴٪) برای styleهای کم‌استفاده‌ای که از Typography پیش‌فرض می‌آیند.
private fun TextStyle.withEstedad(): TextStyle = copy(
    fontFamily = Estedad,
    fontSize = fontSize * 1.04f,
    lineHeight = lineHeight * 1.04f
)
private val DefaultTypography = Typography()

/**
 * مقیاس تایپوگرافی متناظر با پنل وب. تمام ۱۵ style متریال صریحاً Estedad
 * دارند تا هیچ Text/BasicTextField وابسته به Typography با فونت پیش‌فرض سیستم
 * نمایش داده نشود.
 */
val AppTypography = Typography(
    // Styleهای کمتر استفاده‌شده نیز باید استعداد باشند.
    displayLarge = DefaultTypography.displayLarge.withEstedad(),
    displayMedium = DefaultTypography.displayMedium.withEstedad(),
    headlineLarge = DefaultTypography.headlineLarge.withEstedad(),
    headlineMedium = DefaultTypography.headlineMedium.withEstedad(),

    // اعداد بزرگِ خلاصه (summary-value)
    displaySmall = TextStyle(
        fontFamily = Estedad,
        fontSize = 26.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.6).sp
    ),
    // تیتر صفحه (screen-heading h1)
    headlineSmall = TextStyle(
        fontFamily = Estedad,
        fontSize = 23.sp,
        lineHeight = 33.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp
    ),
    // تیتر شیت (sheet-header h2)
    titleLarge = TextStyle(
        fontFamily = Estedad,
        fontSize = 17.sp,
        lineHeight = 27.sp,
        fontWeight = FontWeight.Bold
    ),
    // تیتر بخش و کارت (section-row h2 / card-header h3)
    titleMedium = TextStyle(
        fontFamily = Estedad,
        fontSize = 15.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.Bold
    ),
    // نام محصول و عناوین ردیف
    titleSmall = TextStyle(
        fontFamily = Estedad,
        fontSize = 14.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Bold
    ),
    bodyLarge = TextStyle(
        fontFamily = Estedad,
        fontSize = 13.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontFamily = Estedad,
        fontSize = 12.5.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontFamily = Estedad,
        fontSize = 11.5.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    // متن دکمه‌ها
    labelLarge = TextStyle(
        fontFamily = Estedad,
        fontSize = 12.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Bold
    ),
    // چیپ‌ها و برچسب‌ها
    labelMedium = TextStyle(
        fontFamily = Estedad,
        fontSize = 11.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Bold
    ),
    // متن‌های ریز و راهنما
    labelSmall = TextStyle(
        fontFamily = Estedad,
        fontSize = 10.5.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal
    )
)
