package com.hydro.salimvand.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Brightness4
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.R
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion
import com.hydro.salimvand.ui.theme.Zeynx

/** هدر اپلیکیشن — ناحیهٔ لایم بالای تصویر مرجع: آواتار دایره‌ای و نام در ابتدا، دو دکمهٔ مشکی در انتها */
@Composable
fun AppHeader(
    title: String,
    subtitle: String,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    pendingCount: Int,
    onPendingClick: () -> Unit,
    onLogout: (() -> Unit)? = null,
    /** در پوستهٔ لایم ارتفاع هدر ثابت است؛ پارامتر برای سازگاری فراخوانده نگه داشته شده */
    elevated: Boolean = false,
    modifier: Modifier = Modifier
) {
    // ناحیهٔ لایم بالای صفحه دقیقاً مثل تصویر مرجع؛ تیره/روشن بودن پوسته فقط عمق بدنه را عوض می‌کند
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Zeynx.LimeHeroTop, Zeynx.LimeHeroBottom)
                )
            )
    ) {
        Row(
            modifier = Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .heightIn(min = Dimens.HeaderHeight)
                .padding(start = 20.dp, end = 16.dp, top = 10.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // آواتار دایره‌ای ابتدای هدر — لمس آن خروج از حساب است (دکمهٔ خروج جداگانه در تصویر نیست)
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Zeynx.Black)
                    .then(
                        if (onLogout != null) {
                            Modifier.bouncyClick(scale = 0.93f) { onLogout() }
                        } else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.salimvand_logo_mark),
                    contentDescription = "خروج از حساب",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(9.dp)
                )
            }
            Spacer(modifier = Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Zeynx.OnLime,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Zeynx.OnLimeMuted,
                    maxLines = 1
                )
            }
            // دکمهٔ تغییر پوسته — مربع مشکی با آیکون لایم (جای دکمهٔ جام تصویر مرجع)
            HeaderIconButton(
                icon = if (darkTheme) Icons.Outlined.WbSunny else Icons.Outlined.Brightness4,
                onClick = onToggleTheme,
                contentDescription = "تغییر پوسته"
            )
            Spacer(modifier = Modifier.width(9.dp))
            // دکمهٔ همگام‌سازی — مربع مشکی با آیکون لایم و نقطهٔ قرمز (جای دکمهٔ زنگ تصویر مرجع)
            HeaderIconButton(
                icon = Icons.Outlined.Sync,
                onClick = onPendingClick,
                contentDescription = "وضعیت همگام‌سازی" +
                    if (pendingCount > 0) " — $pendingCount مورد در انتظار" else "",
                badgeCount = pendingCount
            )
        }
    }
}

/** نشان رسمی سلیم‌وند، استخراج‌شده از لوگوی ارسالی برند و مشترک با icon/Splash. */
@Composable
fun AppLogo(modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 39.dp) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(13.dp))
            .background(Zeynx.Deep),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.salimvand_logo_mark),
            contentDescription = "نشان سلیم‌وند",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 8.dp)
        )
    }
}

/** خانهٔ داک پایینی — چهار خانهٔ عادی + دکمهٔ مرکزی اسکن (مثل تصویر مرجع) */
data class BottomNavItemData(
    val label: String,
    val outlinedIcon: ImageVector,
    val filledIcon: ImageVector,
    val selected: Boolean,
    /** دکمهٔ دایره‌ای مرکزیِ بیرون‌زده از داک (اسکن بارکد) */
    val center: Boolean = false,
    val onClick: () -> Unit
)

/**
 * داک پایینی — لایهٔ شناور روی محتوا (عین مرجع): هیچ محدوده‌ای برایش در چیدمان
 * کنار گذاشته نمی‌شود؛ محتوا پشتش تا پایین صفحه کشیده می‌شود و لایمِ داک تا
 * لبهٔ پایین صفحه، داخل ناوبری سیستم موبایل، ادامه دارد و با آن ادغام می‌شود.
 * چهار آیتم با آیکون بالای برچسب (انتخاب‌شده مشکی و پُر، بقیه سبزِ کدر) و
 * دکمهٔ دایره‌ای زیتونیِ اسکن در مرکز که از قوس وسط نوار بیرون زده است.
 * فراخوان باید آن را با align در پایینِ والدِ تمام‌صفحه قرار دهد.
 */
@Composable
fun BottomNav(
    items: List<BottomNavItemData>,
    modifier: Modifier = Modifier
) {
    val haptics = rememberAppHaptics()
    val barHeight = Dimens.NavHeight
    // فضای بالای نوار برای قوس وسط و بیرون‌زدگی دکمهٔ مرکزی (مطابق مرجع)
    val protrusion = Dimens.NavHillHeight
    // ارتفاع ناوبری سیستم: لایم داک تا پایین فیزیکی صفحه کشیده می‌شود و با
    // ناوبری سیستم ادغام می‌شود؛ فقط ردیف آیتم‌ها به اندازهٔ آن بالا می‌نشیند
    val navInset = with(LocalDensity.current) {
        WindowInsets.navigationBars.getBottom(this).toDp()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight + protrusion + navInset)
    ) {
        // نوار لایم یک شکل واحدِ کاستوم است: گوشه‌های گرد در هر چهار طرف و
        // لبهٔ بالایی با دو منحنی Bézier نرم در وسط به سمت دکمهٔ مرکزی بالا می‌رود
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val barTopY = protrusion.toPx()
            val barBottomY = size.height
            val barLeft = 12.dp.toPx()
            val barRight = w - barLeft
            val corner = 30.dp.toPx()
            val cx = w / 2f
            val hillHeight = 18.dp.toPx()
            val hillTopY = barTopY - hillHeight
            val plateauHalf = 56.dp.toPx()
            val shoulder = 34.dp.toPx()
            val hillStartX = cx - plateauHalf - shoulder
            val hillEndX = cx + plateauHalf + shoulder

            val path = Path().apply {
                moveTo(barLeft + corner, barTopY)
                // لبهٔ بالا تا شروع قوس وسط
                lineTo(hillStartX, barTopY)
                // قوس نرمِ صعودی تا سکوی وسط
                cubicTo(
                    x1 = hillStartX + shoulder * 0.9f, y1 = barTopY,
                    x2 = cx - plateauHalf, y2 = hillTopY,
                    x3 = cx - plateauHalf + shoulder * 0.3f, y3 = hillTopY
                )
                lineTo(cx + plateauHalf - shoulder * 0.3f, hillTopY)
                // قوس نرمِ نزولی
                cubicTo(
                    x1 = cx + plateauHalf, y1 = hillTopY,
                    x2 = hillEndX - shoulder * 0.9f, y2 = barTopY,
                    x3 = hillEndX, y3 = barTopY
                )
                lineTo(barRight - corner, barTopY)
                quadraticBezierTo(barRight, barTopY, barRight, barTopY + corner)
                lineTo(barRight, barBottomY - corner)
                quadraticBezierTo(barRight, barBottomY, barRight - corner, barBottomY)
                lineTo(barLeft + corner, barBottomY)
                quadraticBezierTo(barLeft, barBottomY, barLeft, barBottomY - corner)
                lineTo(barLeft, barTopY + corner)
                quadraticBezierTo(barLeft, barTopY, barLeft + corner, barTopY)
                close()
            }
            drawPath(path, Zeynx.LimeCard)
        }

        // ردیف آیتم‌ها روی بدنهٔ نوار
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = -navInset)
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .height(barHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                if (item.center) {
                    // جای خالی مرکز؛ خودِ دکمه بیرون از نوار رندر می‌شود
                    Spacer(modifier = Modifier.weight(1f))
                } else {
                    val foreground by animateColorAsState(
                        targetValue = if (item.selected) Zeynx.Black else Zeynx.MutedOnLime,
                        animationSpec = Motion.Color,
                        label = "navForeground"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (item.selected) 1.1f else 1f,
                        animationSpec = Motion.bouncy(),
                        label = "navIconScale"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(Dimens.RadiusNavItem))
                            .bouncyClick(scale = 0.94f, onClick = {
                                haptics.tick()
                                item.onClick()
                            })
                            .padding(vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (item.selected) item.filledIcon else item.outlinedIcon,
                            contentDescription = item.label,
                            tint = foreground,
                            modifier = Modifier
                                .size(23.dp)
                                .scale(iconScale)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = foreground,
                            fontWeight = if (item.selected) {
                                androidx.compose.ui.text.font.FontWeight.Bold
                            } else {
                                androidx.compose.ui.text.font.FontWeight.Normal
                            },
                            maxLines = 1,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // دکمهٔ مرکزی زیتونی اسکن — بالای قوس وسط نوار می‌نشیند و کمی از آن بیرون می‌زند
        val centerItem = items.firstOrNull { it.center }
        if (centerItem != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (protrusion - 18.dp) - 6.dp)
                    .size(62.dp)
                    .shadow(elevation = 6.dp, shape = CircleShape, clip = false)
                    .background(
                        Brush.verticalGradient(
                            listOf(Zeynx.OliveTop, Zeynx.OliveBottom)
                        ),
                        CircleShape
                    )
                    .border(3.dp, Zeynx.LimeCard, CircleShape)
                    .clip(CircleShape)
                    .bouncyClick(scale = 0.92f, onClick = {
                        haptics.tick()
                        centerItem.onClick()
                    }),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = centerItem.outlinedIcon,
                    contentDescription = centerItem.label,
                    tint = Zeynx.LimeCard,
                    modifier = Modifier.size(29.dp)
                )
            }
        }
    }
}

/** دکمهٔ شناور — معادل .fab */
@Composable
fun AppFab(
    visible: Boolean,
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = scaleIn(Motion.bouncy()) + fadeIn(Motion.Fade),
        exit = scaleOut(Motion.gooey()) + fadeOut(Motion.Fade)
    ) {
        Surface(
            modifier = Modifier
                .size(56.dp)
                .bouncyClick(scale = 0.92f, onClick = onClick),
            shape = RoundedCornerShape(18.dp),
            color = colors.primary,
            contentColor = colors.primaryFg,
            shadowElevation = 12.dp,
            tonalElevation = 0.dp
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    modifier = Modifier.size(25.dp)
                )
            }
        }
    }
}

/** کارت خلاصهٔ برندی — معادل .summary-card */
@Composable
fun BrandSummaryCard(
    label: String,
    value: String,
    unit: String,
    meta: String,
    modifier: Modifier = Modifier,
    stats: List<Pair<String, String>> = emptyList()
) {
    val colors = LocalAppColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    listOf(colors.brand900, colors.brand800)
                )
            )
    ) {
        // حلقه‌های تزئینی گوشه (مانند ::after در CSS)
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = (-48).dp, y = (-72).dp)
                .size(190.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(Color.White.copy(alpha = 0.035f))
        )
        Column(modifier = Modifier.padding(start = 17.dp, end = 17.dp, top = 18.dp, bottom = 15.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.68f)
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.63f)
                )
            }
            Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.67f)
            )
            if (stats.isNotEmpty()) {
                Spacer(modifier = Modifier.height(13.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.12f))
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    stats.forEachIndexed { index, (statValue, statLabel) ->
                        if (index > 0) {
                            Spacer(modifier = Modifier.width(12.dp))
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(30.dp)
                                    .background(Color.White.copy(alpha = 0.13f))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = statValue,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White
                            )
                            Text(
                                text = statLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.57f)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** تزئینات برند برای پس‌زمینه */
val BrandGradientColors: List<Color>
    @Composable
    get() = listOf(LocalAppColors.current.brand900, LocalAppColors.current.brand800)
