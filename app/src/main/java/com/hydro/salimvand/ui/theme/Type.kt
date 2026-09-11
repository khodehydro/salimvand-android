package com.hydro.salimvand.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * مقیاس تایپوگرافی متناظر با پنل وب (اندازه‌های CSS با همان نسبت‌ها).
 */
val AppTypography = Typography(
    // اعداد بزرگِ خلاصه (summary-value)
    displaySmall = TextStyle(
        fontSize = 25.sp,
        lineHeight = 33.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.6).sp
    ),
    // تیتر صفحه (screen-heading h1)
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp
    ),
    // تیتر شیت (sheet-header h2)
    titleLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold
    ),
    // تیتر بخش و کارت (section-row h2 / card-header h3)
    titleMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold
    ),
    // نام محصول و عناوین ردیف
    titleSmall = TextStyle(
        fontSize = 13.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Bold
    ),
    bodyLarge = TextStyle(
        fontSize = 12.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 11.5.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 10.5.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal
    ),
    // متن دکمه‌ها
    labelLarge = TextStyle(
        fontSize = 11.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Bold
    ),
    // چیپ‌ها و برچسب‌ها
    labelMedium = TextStyle(
        fontSize = 10.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Bold
    ),
    // متن‌های ریز و راهنما
    labelSmall = TextStyle(
        fontSize = 9.5.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal
    )
)
