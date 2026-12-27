package com.hydro.salimvand.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.data.FastDemo
import com.hydro.salimvand.sync.SyncScheduler

/** سوئیچ نمای سریع؛ بازسازی Activity باعث می‌شود initialization قبل از ساخت UI انتخاب شود. */
@Composable
fun FastDemoSwitch(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val context = LocalContext.current
    TextButton(
        onClick = {
            val nextEnabled = !enabled
            FastDemo.setEnabled(context, nextEnabled)
            if (nextEnabled) {
                SyncScheduler.cancelForAccountChange(context)
            } else {
                // periodic work هنگام ورود به demo cancel شده بود؛ فقط در
                // مسیر خروج آن را احیا می‌کنیم، نه در هر recreation عادی.
                SyncScheduler.enqueuePeriodic(context)
            }
            context.findActivity()?.recreate()
        },
        modifier = modifier,
        contentPadding = if (compact) PaddingValues(horizontal = 6.dp) else PaddingValues(horizontal = 12.dp)
    ) {
        Text(
            text = when {
                compact && enabled -> "خروج از نما"
                compact -> "نمای سریع"
                enabled -> "خروج از نمای سریع"
                else -> "ورود سریع با دادهٔ نمونه (آفلاین)"
            },
            style = MaterialTheme.typography.labelSmall
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
