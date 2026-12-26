package com.hydro.salimvand.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors

/**
 * ردیفِ کشیدنیِ iOS-گونه (swipe to delete — قرارداد iOS Mail/Messages):
 * محتوا با کشیدن به سمت «انتها» جابه‌جا می‌شود و اکشن پشت آن آشکار می‌گردد؛
 * کشیدنِ کامل اکشن را اجرا می‌کند و رهاکردن نیمه‌کاره فنری برمی‌گردد.
 *
 * در RTL کامپوز خودکار آینه می‌کند — یعنی کشیدن از لبهٔ چپ، همان ژست طبیعی
 * iOS فارسی است. جهت آشکارشدن اکشن هم از طریق End در چیدمان RTL درست می‌ماند.
 *
 * نکتهٔ مهم دامنه: confirmValueChange یک‌بار هنگام remember شدن ثبت می‌شود؛
 * اگر callback فراخوان متغیر باشد (مثل ردیف‌های forEach بدون key)، باید از
 * [rememberUpdatedState] عبور کند تا رفرشِ لیست، callback کهنه را صدا نزند.
 *
 * @param enabled وقتی false است (مثلاً حین ارسال فاکتور) ژست غیرفعال می‌ماند
 *                و فقط دکمهٔ معمولیِ داخل ردیف کار می‌کند.
 */
@Composable
fun AppSwipeToDelete(
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector = Icons.Outlined.DeleteOutline,
    actionLabel: String = "حذف",
    content: @Composable () -> Unit
) {
    val colors = LocalAppColors.current
    val haptics = rememberAppHaptics()
    val currentOnAction by rememberUpdatedState(onAction)
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                // حذف = اکشن مؤثر؛ همان هپتیک دکمهٔ حذف
                haptics.impact()
                currentOnAction()
                true
            } else {
                false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = enabled,
        gesturesEnabled = enabled,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(Dimens.RadiusCard))
                    .background(colors.dangerSoft)
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = icon,
                        contentDescription = actionLabel,
                        tint = colors.danger
                    )
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.danger
                    )
                }
            }
        }
    ) {
        content()
    }
}
