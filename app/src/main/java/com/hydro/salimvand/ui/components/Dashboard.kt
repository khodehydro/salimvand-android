package com.hydro.salimvand.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion
import com.hydro.salimvand.ui.theme.Zeynx

/**
 * اجزای کارت لایمِ تصویر مرجع — پورت مستقیم از WalletApp.tsx ریپوی Drop:
 * کاشی اکشن .action>span (۳۶×۳۶، شعاع ۱۱، #1b1f0c، آیکون ۱۹ #dff26f،
 * برچسب ۱۰٫۵/۵۰۰ زیر آن)، پیل درصد (ارتفاع ۱۴٫۵، شعاع ۸، #087408/#e9ffd0)
 * و دکمهٔ View all (‏۶۲٫۵×۱۹٫۵، شعاع ۱۲، حاشیهٔ #66733f، متن ۱۰).
 */

/** یک اکشن سریع روی کارت لایم */
data class HeroAction(
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit
)

/**
 * کاشی اکشن سریع — معادل .action در مرجع: مربع ۳۶ مشکیِ #1b1f0c با آیکون
 * لایمِ ۱۹ و برچسب تیرهٔ ۱۰٫۵ زیر آن. ورود با anim-pop (مقیاس ۰٫۳، تأخیر
 * ‎.35s + ‎۸۰ms×index‎) و لمس با scale(.88) مثل :active مرجع.
 */
@Composable
fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    entranceIndex: Int = 0
) {
    val haptics = rememberAppHaptics()
    val tileShape = RoundedCornerShape(11.dp)
    Column(
        modifier = modifier.webEnter(
            delayMillis = 350 + entranceIndex * 80,
            durationMillis = 550,
            fromScale = 0.3f,
            easing = Motion.WebPop
        ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(tileShape)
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

/**
 * پیل سبزِ درصد روی کارت لایم — معادل پیل «↑ 24%» مرجع:
 * ارتفاع حدود ۱۴٫۵، شعاع ۸، پس‌زمینهٔ #087408 و متن #e9ffd0 با فونت ۹٫۵.
 */
@Composable
fun HeroPill(
    text: String,
    modifier: Modifier = Modifier,
    /** آیکون اختیاری ابتدای پیل (مثل فلش صعودی درصد) */
    icon: ImageVector? = null
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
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

/**
 * پیل «مشاهده همه ›» روی بدنهٔ تیره — معادل button.view در مرجع:
 * ابعاد حدود ۶۲٫۵×۱۹٫۵، شعاع ۱۲، حاشیهٔ ۱px به رنگ #66733f، متن سفیدِ ۱۰
 * و شورون ۹ با stroke ‏۲٫۶ (در RTL شورون چپ).
 */
@Composable
fun ViewAllPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberAppHaptics()
    val colors = LocalAppColors.current
    val pillShape = RoundedCornerShape(12.dp)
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
            imageVector = Icons.Outlined.KeyboardArrowLeft,
            contentDescription = null,
            tint = colors.text,
            modifier = Modifier.size(10.dp)
        )
    }
}
