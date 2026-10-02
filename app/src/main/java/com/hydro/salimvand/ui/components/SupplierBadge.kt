package com.hydro.salimvand.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.hydro.salimvand.ui.theme.LocalAppColors

/** بج تأمین‌کننده با همان آیکون/رنگ chip تأمین‌کننده در پنل وب. */
@Composable
fun SupplierBadge(name: String, modifier: Modifier = Modifier) {
    val supplier = name.trim()
    if (supplier.isBlank()) return
    val colors = LocalAppColors.current
    InfoPill(
        text = "تأمین‌کننده: $supplier",
        modifier = modifier,
        icon = Icons.Outlined.LocalShipping,
        tint = if (colors.isDark) colors.brand300 else colors.brand700,
        background = colors.infoSoft
    )
}
