package com.hydro.salimvand.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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
import com.hydro.salimvand.ui.theme.LocalFastDemo
import com.hydro.salimvand.ui.theme.Motion
import kotlinx.coroutines.delay

/**
 * فیدبک لمسی «خمیری» — عین .press مرجع: با لمس آیتم به ‎scale(.9)‎ می‌رسد
 * (‏.2s‎) و با فنر به حالت اول برمی‌گردد.
 */
fun Modifier.bouncyClick(
    enabled: Boolean = true,
    scale: Float = 0.9f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val animatedScale by animateFloatAsState(
        targetValue = if (pressed && enabled) scale else 1f,
        animationSpec = tween(
            durationMillis = Motion.PressMillis,
            easing = Motion.WebSheet
        ),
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

/**
 * ورودِ هم‌سبک مرجع وب (anim-down/up/pop/slide/nav در WalletApp.tsx).
 * `entranceKey` باید شناسهٔ پایدار screen + item باشد، نه index یا متن پویا.
 * هر کلید فقط در نخستین composition انیمیشن می‌گیرد و پس از navigation به
 * حالت نهایی می‌رود؛ حافظهٔ کلیدها برای عمر همین process نگه داشته می‌شود.
 */
@Composable
fun Modifier.webEnter(
    /** شناسهٔ پایدار عنصر؛ نباید از index فهرست یا متن پویا ساخته شود. */
    entranceKey: String,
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
    val fastDemo = LocalFastDemo.current
    return composed {
        // این مقدار فقط هنگام ساخت composition خوانده می‌شود. به همین دلیل
        // تغییر registry باعث restart انیمیشن جاری نمی‌شود؛ composition بعدی
        // پس از navigation مقدار نهایی را مستقیم می‌گیرد.
        val shouldAnimate = remember(entranceKey, fastDemo) {
            !fastDemo && OneShotEntranceRegistry.claim(entranceKey)
        }
        val animation = remember(entranceKey, fastDemo) {
            Animatable(if (shouldAnimate) 0f else 1f)
        }
        LaunchedEffect(entranceKey, fastDemo, shouldAnimate) {
            if (!fastDemo && shouldAnimate) {
                animation.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = durationMillis,
                        delayMillis = delayMillis,
                        easing = easing
                    )
                )
            }
        }
        val progress = animation.value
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

/**
 * دو مقدار متحرک حباب‌های هیرو را برمی‌گرداند. در fast demo هیچ
 * InfiniteTransition ساخته نمی‌شود و مقادیر ثابت استفاده می‌شوند.
 */
@Composable
internal fun rememberHeroBlobProgress(
    fastDemo: Boolean,
    label: String
): Pair<Float, Float> {
    if (fastDemo) return 0f to 1f

    val transition = rememberInfiniteTransition(label = label)
    val first by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween<Float>(
                durationMillis = Motion.FloatMillis,
                easing = Motion.WebEaseInOut
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "${label}First"
    )
    val second by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween<Float>(
                durationMillis = Motion.FloatMillis,
                easing = Motion.WebEaseInOut
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "${label}Second"
    )
    return first to second
}

/**
 * موج درخشش کارت — عین .card:after مرجع: چرخهٔ ‎6s‎ با تأخیر ‎1.4s‎،
 * نوار نور سفیدِ ‎50٪‎ که از چپ به راست عبور می‌کند (۳۰٪ اول چرخه دیده می‌شود).
 * لایهٔ تزئینی است و لمس را نمی‌گیرد.
 */
@Composable
fun ShineOverlay(shape: Shape, modifier: Modifier = Modifier.fillMaxSize()) {
    if (LocalFastDemo.current) return
    // Animatable به‌جای infiniteTransition، تأخیر اولیهٔ ۱٫۴s مرجع را هم
    // دقیق نگه می‌دارد؛ سپس نور در ۱٫۸s عبور می‌کند و ۴٫۲s می‌ایستد.
    val shineProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(Motion.ShineDelayMillis.toLong())
        while (true) {
            shineProgress.snapTo(0f)
            shineProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1800, easing = Motion.WebSheet)
            )
            shineProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = Motion.ShineMillis - 1800)
            )
        }
    }
    Canvas(
        modifier = modifier.clip(shape)
    ) {
        val bandStartX = -size.width * 0.65f + shineProgress.value * size.width * 2.3f
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.5f),
                    Color.Transparent
                ),
                start = Offset(bandStartX, 0f),
                end = Offset(bandStartX + size.width * 0.55f, size.height)
            ),
            size = size
        )
    }
}

/**
 * لرزش زنگ — عین .wiggle مرجع: چرخهٔ ‎4s‎ با تأخیر ‎1.5s‎، چرخش ‎±14°‎
 * حول مبدأ ‎50% 10%‎ (سه تکان کوتاه در ابتدای هر چرخه).
 */
fun Modifier.wiggle(): Modifier = composed {
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(Motion.WiggleDelayMillis.toLong())
        while (true) {
            // پنج تغییر ۱۲۸ms = ۶۴۰ms اولیهٔ چرخهٔ ۴s مرجع.
            rotation.animateTo(14f, tween(durationMillis = 128, easing = Motion.WebSheet))
            rotation.animateTo(-14f, tween(durationMillis = 128, easing = Motion.WebSheet))
            rotation.animateTo(14f, tween(durationMillis = 128, easing = Motion.WebSheet))
            rotation.animateTo(-14f, tween(durationMillis = 128, easing = Motion.WebSheet))
            rotation.animateTo(0f, tween(durationMillis = 128, easing = Motion.WebSheet))
            rotation.animateTo(0f, tween(durationMillis = Motion.WiggleMillis - 640))
        }
    }
    this.graphicsLayer {
        rotationZ = rotation.value
    }
}

/**
 * بالا و پایین شدن آیکون — عین bob مرجع: ‎translateY(3px)‎ با ‎.6s‎.
 * در مرجع روی hover است؛ در اندروید برای آیکون‌های اکشن به‌صورت پیوسته
 * و ملایم اجرا می‌شود تا حس زنده بودن بدهد.
 */
fun Modifier.bob(): Modifier = composed {
    val transition = rememberInfiniteTransition(label = "bob")
    val offset by transition.animateFloat(
        initialValue = 0f,
        targetValue = Motion.BobOffset,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = Motion.BobMillis, easing = Motion.WebEaseInOut),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bobOffset"
    )
    this.graphicsLayer {
        translationY = offset
    }
}

/**
 * چشمک کرسر مبلغ — عین blink مرجع: ‎1s‎ با steps (روشن/خاموش).
 * برای نمایش مبلغ در حال تایپ (کی‌پد/فیلد مبلغ) استفاده می‌شود.
 */
@Composable
fun BlinkAlpha(): Float {
    val alpha = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        while (true) {
            // steps(1) در CSS: بدون گرادیان، فقط خاموش/روشن در هر ۵۰۰ms.
            alpha.animateTo(0f, tween(durationMillis = 1))
            delay(Motion.BlinkMillis / 2L)
            alpha.animateTo(1f, tween(durationMillis = 1))
            delay(Motion.BlinkMillis / 2L)
        }
    }
    return alpha.value
}

/** کارت استاندارد — معادل .card در مرجع: شعاع ۲۵، با موج درخشش اختیاری. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(Dimens.RadiusCard),
    containerColor: Color = LocalAppColors.current.surface,
    borderColor: Color = LocalAppColors.current.border,
    elevation: Dp = 2.dp,
    contentPadding: PaddingValues = PaddingValues(Dimens.CardPadding),
    shine: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalAppColors.current
    Box(modifier = modifier) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            contentColor = colors.text,
            border = BorderStroke(Dimens.Hairline, borderColor),
            shadowElevation = elevation,
            tonalElevation = 0.dp
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
        if (shine) {
            ShineOverlay(shape = shape, modifier = Modifier.matchParentSize())
        }
    }
}

/** برچسب کوچک — معادل پیل درصد مرجع: شعاع ۸، ارتفاع حدود ۲۲. */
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
        shape = RoundedCornerShape(Dimens.RadiusBadge),
        color = background,
        contentColor = tint
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 22.dp)
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(11.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
        }
    }
}

/** تیتر صفحه — ورود با anim-down (از ‎-18px‎، ‏.7s). */
@Composable
fun ScreenHeading(
    eyebrow: String,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    entranceKey: String
) {
    val colors = LocalAppColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .webEnter(
                entranceKey = entranceKey,
                durationMillis = Motion.DownMillis,
                fromY = (-Motion.DownOffset).dp
            )
    ) {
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

/** جداکنندهٔ مویی و کم‌کنتراست */
@Composable
fun AppDivider(modifier: Modifier = Modifier, color: Color = LocalAppColors.current.border) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(Dimens.Hairline)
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

/** حالت خالی — ورود با anim-pop (مقیاس ‎.3‎، ‏.55s). */
@Composable
fun EmptyState(
    icon: ImageVector,
    message: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    entranceKey: String
) {
    val colors = LocalAppColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp, horizontal = 12.dp)
            .webEnter(
                entranceKey = entranceKey,
                durationMillis = Motion.PopMillis,
                fromScale = Motion.PopScale,
                easing = Motion.WebPop
            ),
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

/** کاشی آیکون‌دار — معادل .tx-icon مرجع: شعاع ۱۰. */
@Composable
fun IconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 33.dp,
    iconSize: Dp = 17.dp,
    tint: Color = LocalAppColors.current.tileFg,
    background: Color = LocalAppColors.current.tileBg,
    borderColor: Color = LocalAppColors.current.border
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(Dimens.RadiusTxIcon),
        color = background,
        contentColor = tint,
        border = BorderStroke(Dimens.Hairline, borderColor)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(iconSize))
        }
    }
}
