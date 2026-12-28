package com.hydro.salimvand.ui.sheets

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.ui.components.SheetHeader
import com.hydro.salimvand.ui.icons.DropIcons
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.util.AppTextScale
import com.hydro.salimvand.util.fa
import kotlin.math.roundToInt

/**
 * تنظیمات نمایش اپ؛ draft اسلایدر محلی شیت می‌ماند تا density سراسری در حین drag
 * composition را از نو نسازد و پیش‌نمایش متن هم‌زمان به‌روز شود.
 */
@Composable
fun SettingsSheetContent(state: AppState) {
    val colors = LocalAppColors.current
    // مقدار drag محلی شیت است. تغییر LocalDensity سراسری در همین gesture
    // composition شیت و pointer input اسلایدر را از نو نمی‌سازد.
    var draftScale by remember(state.textScale) { mutableStateOf(state.textScale) }
    val percentage = (draftScale * 100f).roundToInt().toString().fa()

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
            value = draftScale,
            onValueChange = { draftScale = it },
            onValueChangeFinished = { state.updateTextScale(draftScale) },
            valueRange = AppTextScale.RANGE,
            modifier = Modifier.fillMaxWidth()
        )

        // پیش‌نمایش فقط subtree متن را با density محلی تغییر می‌دهد؛ ارتفاع ثابت
        // آن هم جای اسلایدر را حین drag جابه‌جا نمی‌کند.
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = density.density,
                    fontScale = draftScale
                )
            ) {
                Text(
                    text = "پیش‌نمایش اندازهٔ متن",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.text2,
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "پیش‌نمایش حین کشیدن دیده می‌شود؛ با رها کردن اعمال و با بستن پنل ذخیره می‌شود.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.text3
        )
    }
}
