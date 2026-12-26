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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.ui.theme.Zeynx

/**
 * اجزای کارت لایمِ تصویر مرجع (داشبورد zeynx):
 * مربع‌های مشکیِ اکشن سریع با آیکون لایم، پیل سبز درصد، و پیل «مشاهده همه».
 */

/** یک اکشن سریع روی کارت لایم */
data class HeroAction(
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit
)

/**
 * کاشی اکشن سریع — مربع گردِ مشکی با آیکون لایم و برچسب تیره زیر آن
 * (مثل ردیف Send/Request/Payment/Withdraw در تصویر مرجع).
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
    val tileShape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(tileShape)
                .background(Zeynx.Black.copy(alpha = if (enabled) 1f else 0.45f))
                .bouncyClick(scale = 0.92f, enabled = enabled, onClick = {
                    haptics.impact()
                    onClick()
                }),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Zeynx.LimeCard.copy(alpha = if (enabled) 1f else 0.45f),
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Zeynx.OnLime.copy(alpha = if (enabled) 1f else 0.45f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * پیل سبزِ درصد روی کارت لایم — معادل پیل «↑ 24%» تصویر مرجع.
 * پس‌زمینه سبز تیرهٔ درصد و متن سفید.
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
            .clip(RoundedCornerShape(percent = 50))
            .background(Zeynx.GreenPill)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            maxLines = 1
        )
    }
}

/**
 * پیل «مشاهده همه ›» روی بدنهٔ تیره — معادل View all در تصویر مرجع:
 * کپسول با حاشیهٔ سفیدِ نیمه‌شفاف و متن سفید، بدون پس‌زمینهٔ پر.
 */
@Composable
fun ViewAllPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberAppHaptics()
    val pillShape = RoundedCornerShape(percent = 50)
    Row(
        modifier = modifier
            .clip(pillShape)
            .border(1.dp, Color.White.copy(alpha = 0.28f), pillShape)
            .bouncyClick(scale = 0.94f, onClick = {
                haptics.tick()
                onClick()
            })
            .padding(horizontal = 11.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            maxLines = 1
        )
        Spacer(modifier = Modifier.width(2.dp))
        Icon(
            imageVector = Icons.Outlined.KeyboardArrowLeft,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(14.dp)
        )
    }
}
