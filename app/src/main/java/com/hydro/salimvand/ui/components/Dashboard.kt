package com.hydro.salimvand.ui.components

import com.hydro.salimvand.ui.icons.DropIcons
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.LocalFastDemo
import com.hydro.salimvand.ui.theme.Motion
import com.hydro.salimvand.ui.theme.Zeynx

/** یک اکشن سریع روی کارت موجودی/فاکتور. */
data class HeroAction(
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit
)

/**
 * کاشی اکشن سریع — معادل .action در WalletApp.tsx: مربع ۳۶ با شعاع ۱۱،
 * آیکون ۱۹ و برچسب ۱۰٫۵. ورود با anim-pop و فشار با scale(.88).
 */
@Composable
fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    entranceIndex: Int = 0,
    entranceKey: String
) {
    val haptics = rememberAppHaptics()
    Column(
        modifier = modifier.webEnter(
            entranceKey = entranceKey,
            delayMillis = Motion.PopDelayMillis + entranceIndex * Motion.PopStaggerMillis,
            durationMillis = Motion.PopMillis,
            fromScale = Motion.PopScale,
            easing = Motion.WebPop
        ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(Dimens.RadiusChip))
                .background(Zeynx.Black.copy(alpha = if (enabled) 1f else 0.45f))
                .bouncyClick(scale = 0.88f, enabled = enabled, onClick = {
                    haptics.impact()
                    onClick()
                }),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Zeynx.LimeCard.copy(alpha = if (enabled) 1f else 0.45f),
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Medium
            ),
            color = Zeynx.ActionLabel.copy(alpha = if (enabled) 1f else 0.45f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/** پیل کوچک درصد/وضعیت — شعاع ۸ و ارتفاع حدود ۱۴٫۵ در مرجع. */
@Composable
fun HeroPill(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(Dimens.RadiusBadge))
            .background(Zeynx.GreenPill)
            .padding(horizontal = 7.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Zeynx.PillText,
                modifier = Modifier.size(10.dp)
            )
            Spacer(modifier = Modifier.width(2.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium
            ),
            color = Zeynx.PillText,
            maxLines = 1
        )
    }
}

/** دکمهٔ مشاهدهٔ همه — شعاع ۱۲، حاشیهٔ ۱ و متن ۱۰. */
@Composable
fun ViewAllPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberAppHaptics()
    val colors = LocalAppColors.current
    val pillShape = RoundedCornerShape(Dimens.RadiusViewAll)
    Row(
        modifier = modifier
            .height(20.dp)
            .clip(pillShape)
            .border(1.dp, colors.border2, pillShape)
            .bouncyClick(scale = 0.9f, onClick = {
                haptics.tick()
                onClick()
            })
            .padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Medium
            ),
            color = colors.text,
            maxLines = 1
        )
        Spacer(modifier = Modifier.width(2.dp))
        Icon(
            imageVector = DropIcons.ChevronLeft,
            contentDescription = null,
            tint = colors.text,
            modifier = Modifier.size(10.dp)
        )
    }
}

/**
 * پوستهٔ گرادیانی مرجع با گوشهٔ پایین ۳۰ و دو حباب float ۷ ثانیه‌ای.
 * این کامپوننت برای فاکتور، ثبت محصول و ورود استفاده می‌شود تا همهٔ صفحه‌ها
 * همان زبان بصری صفحهٔ محصولات را داشته باشند.
 */
@Composable
fun ReferenceHero(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = Dimens.RadiusHeroBottom, bottomEnd = Dimens.RadiusHeroBottom))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Zeynx.LimeHeroTop,
                        Zeynx.HeroSecond,
                        Zeynx.HeroThird,
                        Zeynx.LimeHeroBottom
                    )
                )
            )
    ) {
        HeroBlobs()
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

/** حباب‌های تزئینی .hero span؛ لمس را نمی‌گیرند. */
@Composable
private fun BoxScope.HeroBlobs() {
    val transition = rememberInfiniteTransition(label = "referenceHeroBlobs")
    val first by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = if (LocalFastDemo.current) {
            tween<Float>(durationMillis = 0)
        } else {
            infiniteReferenceFloat()
        },
        label = "heroBlobFirst"
    )
    val second by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = if (LocalFastDemo.current) {
            tween<Float>(durationMillis = 0)
        } else {
            infiniteReferenceFloat()
        },
        label = "heroBlobSecond"
    )
    Box(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .offsetReference(x = (-40f * first).dp, y = (50f * first).dp)
            .size(220.dp)
            .graphicsLayer {
                scaleX = 1f + first * 0.2f
                scaleY = 1f + first * 0.2f
            }
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(Zeynx.HeroBlob, Color.Transparent)
                )
            )
    )
    Box(
        modifier = Modifier
            .align(Alignment.BottomStart)
            .offsetReference(x = (40f * second).dp, y = (-50f * second).dp)
            .size(220.dp)
            .graphicsLayer {
                scaleX = 1f + second * 0.2f
                scaleY = 1f + second * 0.2f
            }
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(Zeynx.HeroBlob, Color.Transparent)
                )
            )
    )
}

/** کمک‌های کوچک برای جلوگیری از تکرار مشخصات انیمیشن حباب‌ها. */
private fun infiniteReferenceFloat(): androidx.compose.animation.core.InfiniteRepeatableSpec<Float> =
    infiniteRepeatable(
        animation = tween<Float>(
            durationMillis = Motion.FloatMillis,
            easing = Motion.WebEaseInOut
        ),
        repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
    )

private fun Modifier.offsetReference(x: Dp, y: Dp): Modifier =
    this.offset(x = x, y = y)

/**
 * ردیف تراکنش — معادل .tx مرجع: کاشی ۳۳×۳۳ با شعاع ۱۰، فاصلهٔ ۱۳ تا متن،
 * دو خط ۱۰٫۸/۹٫۸ و فاصلهٔ ۱۹ تا ردیف بعدی.
 */
@Composable
fun TxRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    amount: String,
    amountColor: Color,
    time: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    entranceIndex: Int = 0,
    entranceDelayMillis: Int = 700,
    entranceKey: String
) {
    val colors = LocalAppColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .webEnter(
                entranceKey = entranceKey,
                delayMillis = entranceDelayMillis + entranceIndex * 150,
                durationMillis = Motion.SlideMillis,
                fromX = Motion.SlideOffset.dp
            )
            .bouncyClick(scale = 0.9f, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(33.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(33.dp)
                    .clip(RoundedCornerShape(Dimens.RadiusTxIcon))
                    .background(colors.tileBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.tileFg,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(modifier = Modifier.width(13.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 10.8.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.8.sp,
                        lineHeight = 15.sp
                    ),
                    color = colors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = amount,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 10.8.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = amountColor,
                    maxLines = 1
                )
                Text(
                    text = time,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.8.sp,
                        lineHeight = 15.sp
                    ),
                    color = colors.text3,
                    maxLines = 1
                )
            }
        }
        Spacer(modifier = Modifier.height(19.dp))
    }
}

/** چیپ مخاطب/دسته — عرض ۸۵٫۵، ارتفاع ۴۵ و شعاع ۱۱ عین .chip مرجع. */
@Composable
fun ContactChip(
    name: String,
    sub: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    entranceIndex: Int = 0,
    width: Dp = 85.5.dp,
    entranceKey: String
) {
    val colors = LocalAppColors.current
    val shape = RoundedCornerShape(Dimens.RadiusChip)
    Row(
        modifier = modifier
            .width(width)
            .height(45.dp)
            .clip(shape)
            .background(if (selected) colors.primary else colors.surface2)
            .border(
                if (selected) 1.5.dp else 1.dp,
                if (selected) colors.primary else colors.border,
                shape
            )
            .bouncyClick(scale = 0.9f, onClick = onClick)
            .padding(start = 7.dp, end = 9.dp)
            .webEnter(
                entranceKey = entranceKey,
                delayMillis = 550 + entranceIndex * 120,
                durationMillis = Motion.SlideMillis,
                fromX = Motion.SlideOffset.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(if (selected) colors.primaryFg else Zeynx.LimeCard),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) colors.primary else Zeynx.Accent,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.5.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = if (selected) colors.primaryFg else colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    lineHeight = 12.sp
                ),
                color = if (selected) colors.primaryFg.copy(alpha = 0.75f) else colors.text3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** دکمهٔ افزودن خط‌چین — ۴۳×۴۵، شعاع ۱۰ و چرخش ۹۰ درجهٔ آیکون هنگام فشار. */
@Composable
fun DashedAddButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "افزودن"
) {
    val colors = LocalAppColors.current
    val shape = RoundedCornerShape(Dimens.RadiusAddDashed)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val rotation by animateFloatAsState(
        targetValue = if (pressed) 90f else 0f,
        animationSpec = tween(durationMillis = Motion.AddRotateMillis, easing = Motion.WebSheet),
        label = "addRotate"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = tween(durationMillis = Motion.PressMillis, easing = Motion.WebSheet),
        label = "addPress"
    )
    Box(
        modifier = modifier
            .size(width = 43.dp, height = 45.dp)
            .clip(shape)
            .background(colors.surface)
            .drawBehind {
                drawRoundRect(
                    color = colors.border2,
                    cornerRadius = CornerRadius(Dimens.RadiusAddDashed.toPx(), Dimens.RadiusAddDashed.toPx()),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(3.dp.toPx(), 2.6.dp.toPx())
                        )
                    )
                )
            }
            .graphicsLayer {
                rotationZ = rotation
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = DropIcons.Plus,
            contentDescription = contentDescription,
            tint = colors.text,
            modifier = Modifier.size(17.dp)
        )
    }
}

/** مبلغ بزرگ با کرسر چشمک‌زن — معادل .amount مرجع. */
@Composable
fun AmountDisplay(
    amount: String,
    modifier: Modifier = Modifier,
    showCursor: Boolean = true,
    color: Color? = null
) {
    val colors = LocalAppColors.current
    val blinkAlpha = if (showCursor) BlinkAlpha() else 1f
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = amount.ifBlank { "۰" },
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = 38.sp,
                lineHeight = 44.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = color ?: colors.text,
            maxLines = 1
        )
        if (showCursor) {
            Spacer(modifier = Modifier.width(3.dp))
            Box(
                modifier = Modifier
                    .size(width = 2.dp, height = 30.dp)
                    .background((color ?: colors.primary).copy(alpha = blinkAlpha))
            )
        }
    }
}

/** کی‌پد عددی — گرید ۳ ستونه، کلید ۳۸ با شعاع ۱۲ و فشار scale(.92). */
@Composable
fun NumericKeypad(
    onKey: (String) -> Unit,
    modifier: Modifier = Modifier,
    keys: List<String> = listOf("۱", "۲", "۳", "۴", "۵", "۶", "۷", "۸", "۹", "C", "۰", "⌫")
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        keys.chunked(3).forEach { rowKeys ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowKeys.forEach { key ->
                    KeypadKey(key = key, onKey = onKey, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun KeypadKey(
    key: String,
    onKey: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val background by animateColorAsState(
        targetValue = if (pressed) colors.primary.copy(alpha = 0.28f) else colors.surface2,
        animationSpec = tween(durationMillis = Motion.KeyMillis),
        label = "keypadBackground"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = tween(durationMillis = Motion.PressMillis, easing = Motion.WebSheet),
        label = "keypadPress"
    )
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(Dimens.RadiusKey))
            .background(background)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { onKey(key) }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = key,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 17.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Medium
            ),
            color = colors.text,
            textAlign = TextAlign.Center
        )
    }
}
