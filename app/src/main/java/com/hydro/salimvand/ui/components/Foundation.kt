package com.hydro.salimvand.ui.components

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion

/**
 * فیدبک لمسی «خمیری»: با لمس، آیتم کمی کوچک می‌شود و با فنر به حالت اول برمی‌گردد.
 */
fun Modifier.bouncyClick(
    enabled: Boolean = true,
    scale: Float = 0.96f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val animatedScale by animateFloatAsState(
        targetValue = if (pressed && enabled) scale else 1f,
        animationSpec = Motion.Press,
        label = "bouncyPress"
    )
    this
        .scale(animatedScale)
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

/** ورودِ هم‌سبک مرجع وب (anim-down/up/pop/slide/nav در WalletApp.tsx):
 * از opacity صفر و جابه‌جایی/مقیاس آغازین با ایزینگ و تأخیر مشخص وارد می‌شود. */
@Composable
fun Modifier.webEnter(
    delayMillis: Int = 0,
    durationMillis: Int = 700,
    fromX: Dp = 0.dp,
    fromY: Dp = 0.dp,
    fromScale: Float = 1f,
    easing: Easing = Motion.WebSheet
): Modifier {
    val density = LocalDensity.current
    val fromXPx = with(density) { fromX.toPx() }
    val fromYPx = with(density) { fromY.toPx() }
    return composed {
        var started by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { started = true }
        val progress by animateFloatAsState(
            targetValue = if (started) 1f else 0f,
            animationSpec = tween(
                durationMillis = durationMillis,
                delayMillis = delayMillis,
                easing = easing
            ),
            label = "webEnter"
        )
        val remaining = 1f - progress
        val animatedScale = fromScale + (1f - fromScale) * progress
        this.graphicsLayer {
            alpha = progress
            translationX = fromXPx * remaining
            translationY = fromYPx * remaining
            scaleX = animatedScale
            scaleY = animatedScale
        }
    }
}

/** کارت استاندارد — معادل .card در پنل وب */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(Dimens.RadiusCard),
    containerColor: Color = LocalAppColors.current.surface,
    borderColor: Color = LocalAppColors.current.border,
    elevation: Dp = 2.dp,
    contentPadding: PaddingValues = PaddingValues(Dimens.CardPadding),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalAppColors.current
    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor,
        contentColor = colors.text,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = elevation,
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

/** برچسب گرد کوچک — معادل .badge */
@Composable
fun InfoPill(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tint: Color = LocalAppColors.current.softFg,
    background: Color = LocalAppColors.current.softBg
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(99.dp),
        color = background,
        contentColor = tint
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 26.dp)
                .padding(horizontal = 10.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(12.dp))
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

/** تیتر صفحه — معادل .screen-heading */
@Composable
fun ScreenHeading(
    eyebrow: String,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        Text(text = eyebrow, style = MaterialTheme.typography.labelSmall, color = colors.text3)
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = colors.text
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.text2
            )
        }
    }
}

/** تیتر بخش — معادل .section-row */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null
) {
    val colors = LocalAppColors.current
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = colors.text)
            if (subtitle != null) {
                Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = colors.text3)
            }
        }
        if (action != null) {
            Spacer(modifier = Modifier.width(Dimens.GapCard))
            action()
        }
    }
}

/** جداکنندهٔ یک پیکسلی */
@Composable
fun AppDivider(modifier: Modifier = Modifier, color: Color = LocalAppColors.current.border) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(color)
    )
}

/** نوار پیشرفت موجودی — معادل .stock-progress */
@Composable
fun StockProgress(
    fraction: Float,
    level: StockLevel,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    val color = when (level) {
        StockLevel.OK -> colors.ok
        StockLevel.WARN -> colors.warn
        StockLevel.DANGER -> colors.danger
    }
    val animatedFraction by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = Motion.Float,
        label = "stockProgress"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(colors.surface3)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animatedFraction)
                .fillMaxSize()
                .clip(RoundedCornerShape(99.dp))
                .background(color)
        )
    }
}

enum class StockLevel { OK, WARN, DANGER }

/** حالت خالی — معادل .empty-state */
@Composable
fun EmptyState(
    icon: ImageVector,
    message: String,
    modifier: Modifier = Modifier,
    hint: String? = null
) {
    val colors = LocalAppColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.text3.copy(alpha = 0.55f),
            modifier = Modifier.size(30.dp)
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.text3,
            textAlign = TextAlign.Center
        )
        if (hint != null) {
            Text(
                text = hint,
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** کاشی آیکون‌دار — معادل .item-icon و .tile-icon */
@Composable
fun IconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 39.dp,
    iconSize: Dp = 18.dp,
    tint: Color = LocalAppColors.current.tileFg,
    background: Color = LocalAppColors.current.tileBg,
    borderColor: Color = LocalAppColors.current.border
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(if (size >= 40.dp) 13.dp else 10.dp),
        color = background,
        contentColor = tint,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(iconSize))
        }
    }
}
