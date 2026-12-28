package com.hydro.salimvand.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion
import com.hydro.salimvand.ui.theme.Zeynx

enum class AppButtonVariant { Primary, Outline, Soft, Ghost }

/** دکمهٔ استاندارد — معادل .primary-btn / .outline-btn / .soft-btn / .text-btn */
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: AppButtonVariant = AppButtonVariant.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    minHeight: Dp = Dimens.ControlMinHeight
) {
    val colors = LocalAppColors.current
    val baseBackground = when (variant) {
        AppButtonVariant.Primary -> colors.primary
        AppButtonVariant.Outline -> colors.surface
        AppButtonVariant.Soft -> colors.softBg
        AppButtonVariant.Ghost -> Color.Transparent
    }
    val baseForeground = when (variant) {
        AppButtonVariant.Primary -> colors.primaryFg
        AppButtonVariant.Outline -> colors.softFg
        AppButtonVariant.Soft -> colors.softFg
        AppButtonVariant.Ghost -> colors.link
    }
    val background by animateColorAsState(
        targetValue = if (enabled) baseBackground else baseBackground.copy(alpha = 0.45f),
        animationSpec = Motion.Color,
        label = "buttonBackground"
    )
    val foreground by animateColorAsState(
        targetValue = if (enabled) baseForeground else baseForeground.copy(alpha = 0.65f),
        animationSpec = Motion.Color,
        label = "buttonForeground"
    )

    Surface(
        modifier = modifier.bouncyClick(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(Dimens.RadiusControl),
        color = background,
        contentColor = foreground,
        border = if (variant == AppButtonVariant.Outline) BorderStroke(Dimens.Hairline, colors.border2) else null
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = if (variant == AppButtonVariant.Ghost) 38.dp else minHeight)
                .padding(horizontal = if (variant == AppButtonVariant.Ghost) 8.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(7.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

/** دکمهٔ آیکون مربعی — معادل .product-action و .quantity button */
@Composable
fun SquareIconButton(
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    size: Dp = Dimens.SquareButtonSize,
    iconSize: Dp = 18.dp,
    tint: Color = LocalAppColors.current.softFg,
    background: Color = LocalAppColors.current.softBg,
    enabled: Boolean = true,
    usePressAnimation: Boolean = true
) {
    val clickModifier = if (usePressAnimation) {
        Modifier.bouncyClick(enabled = enabled, scale = 0.9f, onClick = onClick)
    } else {
        Modifier.clickable(enabled = enabled, onClick = onClick)
    }
    Surface(
        modifier = modifier
            .size(size)
            .then(clickModifier),
        shape = RoundedCornerShape(Dimens.RadiusChip),
        color = if (enabled) background else background.copy(alpha = 0.5f),
        contentColor = tint
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/** دکمهٔ آیکونِ هدر — پورت مستقیم .dark-btn تصویر مرجع: مربع ۳۳×۳۳ با
 * شعاع ۱۱ و پس‌زمینهٔ #1b1f0c، آیکون لایمِ ۱۷. [badgeCount] بزرگ‌تر از صفر
 * نقطهٔ قرمزِ ۵px مرجع (top:8px/right:9px) با پالس ۱٫۶ ثانیه‌ای است. */
@Composable
fun HeaderIconButton(
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    badgeCount: Int = 0,
    badgeColor: Color = Color(0xFFFF5449)
) {
    Box(
        modifier = modifier
            .size(Dimens.IconButtonSize)
            .clip(RoundedCornerShape(Dimens.RadiusChip))
            .background(Zeynx.Black)
            .bouncyClick(scale = 0.9f, onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            // زنگِ دارای اعلان می‌لرزد — عین .wiggle مرجع (۴s با تأخیر ۱٫۵s)
            val iconModifier = if (badgeCount > 0) Modifier.size(17.dp).wiggle() else Modifier.size(17.dp)
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Zeynx.LimeCard,
                modifier = iconModifier
            )
        }
        if (badgeCount > 0) {
            // حلقهٔ پالس نقطهٔ اعلان — معادل @keyframes pulse ‏(۱٫۶s) در مرجع
            val pulseTransition = rememberInfiniteTransition(label = "badgePulse")
            val pulse by pulseTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1600),
                    repeatMode = RepeatMode.Restart
                ),
                label = "badgePulseValue"
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 9.dp)
                    .size(5.dp)
                    .scale(1f + pulse * 2.2f)
                    .alpha((1f - pulse) * 0.7f)
                    .clip(RoundedCornerShape(99.dp))
                    .border(Dimens.Hairline, badgeColor, RoundedCornerShape(99.dp))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 9.dp)
                    .size(5.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(badgeColor)
            )
        }
    }
}

/** سگمنت‌کنترل — معادل .segmented */
@Composable
fun <T> AppSegmented(
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 34.dp
) {
    val colors = LocalAppColors.current
    // انتخاب سگمنت = تغییر مقدار گسسته → تیک ظریف هپتیک
    val haptics = rememberAppHaptics()
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(Dimens.RadiusControl),
        color = colors.surface3,
        contentColor = colors.text
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (value, label) ->
                val isSelected = value == selected
                val background by animateColorAsState(
                    targetValue = if (isSelected) colors.surface else Color.Transparent,
                    animationSpec = Motion.Color,
                    label = "segmentBackground"
                )
                val foreground by animateColorAsState(
                    targetValue = if (isSelected) colors.text else colors.text2,
                    animationSpec = Motion.Color,
                    label = "segmentForeground"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(Dimens.RadiusChip))
                        .background(background)
                        .heightIn(min = minHeight)
                        .bouncyClick(scale = 0.9f, onClick = {
                            haptics.tick()
                            onSelect(value)
                        }),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = foreground,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/** پیل فیلتر شیت/فهرست — معادل .pills مرجع: شعاع ۲۰، پدینگ ‎4/13‎، متن ۱۱؛ فعال = رنگ شاخص سرمه‌ای. */
@Composable
fun AppFilterChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val colors = LocalAppColors.current
    val background by animateColorAsState(
        targetValue = if (selected) colors.chipActiveBg else colors.surface,
        animationSpec = Motion.Color,
        label = "chipBackground"
    )
    val border by animateColorAsState(
        targetValue = if (selected) colors.chipActiveBorder else colors.border2,
        animationSpec = Motion.Color,
        label = "chipBorder"
    )
    val foreground by animateColorAsState(
        targetValue = if (selected) colors.chipActiveFg else colors.text2,
        animationSpec = Motion.Color,
        label = "chipForeground"
    )
    val haptics = rememberAppHaptics()
    Surface(
        modifier = modifier.bouncyClick(scale = 0.9f, onClick = {
            haptics.tick()
            onClick()
        }),
        shape = RoundedCornerShape(Dimens.RadiusPill),
        color = background,
        contentColor = foreground,
        border = BorderStroke(Dimens.Hairline, border)
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 30.dp)
                .padding(horizontal = 13.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(14.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
        }
    }
}
