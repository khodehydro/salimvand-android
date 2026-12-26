package com.hydro.salimvand.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.R
import com.hydro.salimvand.ui.theme.Brand
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion

/** هدر اپلیکیشن — معادل .app-header در پنل وب */
@Composable
fun AppHeader(
    title: String,
    subtitle: String,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    pendingCount: Int,
    onPendingClick: () -> Unit,
    onLogout: (() -> Unit)? = null,
    /** اثر لبهٔ اسکرول iOS: با دورشدن محتوا از بالای صفحه، هدر متریال (سایهٔ نرم) می‌گیرد */
    elevated: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    val headerElevation by animateDpAsState(
        targetValue = if (elevated) 12.dp else 0.dp,
        animationSpec = Motion.snappy(),
        label = "headerEdgeElevation"
    )
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.surface,
        shadowElevation = headerElevation
    ) {
        Column {
            Row(
            modifier = Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .heightIn(min = Dimens.HeaderHeight)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppLogo()
            Spacer(modifier = Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3,
                    maxLines = 1
                )
            }
            HeaderIconButton(
                icon = if (darkTheme) Icons.Outlined.WbSunny else Icons.Outlined.Brightness4,
                onClick = onToggleTheme,
                contentDescription = "تغییر پوسته"
            )
            HeaderIconButton(
                icon = Icons.Outlined.Sync,
                onClick = onPendingClick,
                contentDescription = "وضعیت همگام‌سازی",
                badgeCount = pendingCount
            )
            if (onLogout != null) {
                HeaderIconButton(
                    icon = Icons.Outlined.Logout,
                    onClick = onLogout,
                    contentDescription = "خروج از حساب"
                )
            }
        }
            AppDivider()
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
            .background(Color(0xFF071C30)),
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

/** آیتم نوار ناوبری پایین — آیکون outlined برای حالت عادی و filled برای انتخاب‌شده (قرارداد iOS) */
data class NavItem<T>(
    val tab: T,
    val label: String,
    val outlinedIcon: ImageVector,
    val filledIcon: ImageVector,
    /** آیتم مرکزی به‌شکل دکمهٔ دایره‌ای بیرون‌زده از داک رندر می‌شود (اقدام اصلی اپ) */
    val center: Boolean = false
)

/**
 * نوار ناوبری پایین — داک شناور iOS-گونه با دکمهٔ مرکزی:
 * کپسول گرد شناور با سایه؛ آیتمِ center به‌شکل دایرهٔ برندِ بیرون‌زده از بالای
 * داک رندر می‌شود (مثل دکمهٔ اسکن تصویر مرجع). به‌جای آن‌که background هر تب
 * جداگانه fade شود، تنها یک indicator مشترک بین تب‌ها حرکت می‌کند؛ برای تبِ
 * مرکزی indicator پنهان می‌شود چون خودِ دکمهٔ دایره‌ای نشان انتخاب است.
 */
@Composable
fun <T : Enum<T>> BottomNav(
    items: List<NavItem<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    // تعویض تب = تغییر مقدار گسسته → تیک ظریف هپتیک (معادل UISelectionFeedbackGenerator)
    val haptics = rememberAppHaptics()
    val selectedIndex = items.indexOfFirst { it.tab == selected }.coerceAtLeast(0)
    val dockShape = RoundedCornerShape(Dimens.RadiusNavItem + 7.dp)
    // داک با Surface ساخته نمی‌شود چون Surface به شکل خود clip می‌کند و دکمهٔ
    // مرکزیِ بیرون‌زده بریده می‌شد؛ Box با سایهٔ بدون clip اجازهٔ سرریز می‌دهد.
    val selectedIsCenter = items.getOrNull(selectedIndex)?.center == true

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(elevation = 14.dp, shape = dockShape, clip = false)
                .background(colors.surface, dockShape)
                .border(BorderStroke(1.dp, colors.border2), dockShape)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Dimens.NavHeight)
                    .padding(horizontal = 8.dp, vertical = 7.dp)
            ) {
                val gap = 2.dp
                val itemWidth = if (items.isEmpty()) 0.dp else {
                    (maxWidth - gap * (items.size - 1)) / items.size
                }
                val indicatorOffset by animateDpAsState(
                    targetValue = itemWidth * selectedIndex,
                    animationSpec = Motion.snappy(),
                    label = "navIndicatorOffset"
                )

                if (items.isNotEmpty() && !selectedIsCenter) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .offset(x = indicatorOffset)
                            .width(itemWidth)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(Dimens.RadiusNavItem))
                            .background(colors.navActiveBg)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    items.forEach { navItem ->
                        val isSelected = navItem.tab == selected
                        val foreground by animateColorAsState(
                            targetValue = if (isSelected) colors.navActiveFg else colors.text3,
                            animationSpec = Motion.Color,
                            label = "navForeground"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.08f else 1f,
                            animationSpec = Motion.bouncy(),
                            label = "navIconScale"
                        )
                        if (navItem.center) {
                            // دکمهٔ دایره‌ای مرکزی — بیرون‌زده از بالای داک
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) {
                                val centerScale by animateFloatAsState(
                                    targetValue = if (isSelected) 1.05f else 1f,
                                    animationSpec = Motion.bouncy(),
                                    label = "navCenterScale"
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .offset(y = (-16).dp)
                                        .size(54.dp)
                                        .scale(centerScale)
                                        .shadow(elevation = 12.dp, shape = CircleShape, clip = false)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(colors.brand700, colors.brand850)
                                            ),
                                            CircleShape
                                        )
                                        .border(3.dp, colors.surface, CircleShape)
                                        .clip(CircleShape)
                                        .bouncyClick(scale = 0.92f, onClick = {
                                            haptics.tick()
                                            onSelect(navItem.tab)
                                        }),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) navItem.filledIcon else navItem.outlinedIcon,
                                        contentDescription = navItem.label,
                                        tint = Color.White,
                                        modifier = Modifier.size(25.dp)
                                    )
                                }
                                Text(
                                    text = navItem.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = foreground,
                                    maxLines = 1,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 2.dp)
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(Dimens.RadiusNavItem))
                                    .bouncyClick(scale = 0.95f, onClick = {
                                        haptics.tick()
                                        onSelect(navItem.tab)
                                    })
                                    .padding(vertical = 3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (isSelected) navItem.filledIcon else navItem.outlinedIcon,
                                    contentDescription = navItem.label,
                                    tint = foreground,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .scale(iconScale)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = navItem.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = foreground,
                                    maxLines = 1,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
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
