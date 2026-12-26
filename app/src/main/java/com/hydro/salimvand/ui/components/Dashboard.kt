package com.hydro.salimvand.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.ui.theme.LocalAppColors

/**
 * اجزای «Hero» سبک تصاویر مرجع (داشبورد iOS):
 * کارت آماری بزرگ سرمه‌ای با اکشن‌های مربعی و پیل‌های نیم‌شفاف.
 *
 * این اجزا روی پس‌زمینهٔ سرمه‌ای برند (brand800/900) طراحی شده‌اند؛ رنگ سفید
 * نیم‌شفاف در هر دو پوسته روی سرمه‌ای خواناست.
 */

/** یک اکشن سریع روی کارت Hero */
data class HeroAction(
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit
)

/**
 * کاشی اکشن سریع — مربع گرد سفیدِ نیم‌شفاف با آیکون و برچسب (مثل ردیف
 * Send/Request/Payment/Withdraw در تصویر مرجع). روی کارت سرمه‌ای می‌نشیند.
 */
@Composable
fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val haptics = rememberAppHaptics()
    val tileShape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(tileShape)
                .background(Color.White.copy(alpha = if (enabled) 0.14f else 0.07f))
                .border(1.dp, Color.White.copy(alpha = if (enabled) 0.24f else 0.12f), tileShape)
                .bouncyClick(scale = 0.92f, enabled = enabled, onClick = {
                    haptics.impact()
                    onClick()
                }),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White.copy(alpha = if (enabled) 1f else 0.38f),
                modifier = Modifier.size(23.dp)
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = if (enabled) 0.85f else 0.38f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * پیل نیم‌شفاف روی کارت Hero — معادل پیل «+24% Last week» تصویر مرجع.
 * برای شمارنده‌ها و نشان‌های وضعیت روی پس‌زمینهٔ سرمه‌ای.
 */
@Composable
fun HeroPill(
    text: String,
    modifier: Modifier = Modifier,
    /** رنگ متن/پس‌زمینهٔ پیل؛ پیش‌فرض سفید (خنثی). برای هشدار warn/danger بدهید */
    tint: Color = Color.White
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(tint.copy(alpha = 0.16f))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1
        )
    }
}

/**
 * پیل «همه ▸» — معادل View all در تصاویر مرجع؛ برای سرآیند سکشن‌ها که
 * مقصد کامل‌تری دارند (سکشن‌هدر با پارامتر action از آن استفاده می‌کند).
 */
@Composable
fun ViewAllPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    val haptics = rememberAppHaptics()
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(colors.chipActiveBg)
            .border(1.dp, colors.chipActiveBorder, RoundedCornerShape(percent = 50))
            .bouncyClick(scale = 0.94f, onClick = {
                haptics.tick()
                onClick()
            })
            .padding(horizontal = 11.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = colors.chipActiveFg,
            maxLines = 1
        )
    }
}
