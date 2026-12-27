package com.hydro.salimvand.ui.sheets

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.ui.components.SheetHeader
import com.hydro.salimvand.ui.icons.DropIcons
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.util.AppTextScale
import com.hydro.salimvand.util.fa
import kotlin.math.roundToInt

/** تنظیمات نمایش اپ؛ تغییر اسلایدر مستقیما روی state اعمال می‌شود. */
@Composable
fun SettingsSheetContent(state: AppState) {
    val colors = LocalAppColors.current
    val percentage = (state.textScale * 100f).roundToInt().toString().fa()

    Column {
        SheetHeader(
            title = "تنظیمات",
            subtitle = "تنظیمات نمایش اپلیکیشن",
            onClose = { state.closeSheet() },
            icon = DropIcons.Settings
        )

        Spacer(modifier = Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "اندازهٔ متن",
                style = MaterialTheme.typography.titleSmall,
                color = colors.text,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = percentage,
                style = MaterialTheme.typography.labelLarge,
                color = colors.primary
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Slider(
            value = state.textScale,
            onValueChange = { state.updateTextScale(it) },
            valueRange = AppTextScale.RANGE,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "تغییر اندازه بلافاصله اعمال می‌شود و با بستن این پنل ذخیره می‌شود.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.text3
        )
    }
}
