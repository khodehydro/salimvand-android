package com.hydro.salimvand.ui.icons

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AllInclusive
import androidx.compose.material.icons.outlined.BatteryFull
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.DiscFull
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.hydro.salimvand.data.CategoryIcon

/** نگاشت دسته‌بندی‌ها به آیکون (همان زبان بصری پنل وب) */
@Composable
fun categoryIcon(icon: CategoryIcon): ImageVector = when (icon) {
    CategoryIcon.ALL -> Icons.Outlined.GridView
    CategoryIcon.BRAKE -> Icons.Outlined.DiscFull
    CategoryIcon.FILTER -> Icons.Outlined.FilterAlt
    CategoryIcon.OIL -> Icons.Outlined.WaterDrop
    CategoryIcon.BATTERY -> Icons.Outlined.BatteryFull
    CategoryIcon.BELT -> Icons.Outlined.AllInclusive
    CategoryIcon.SUSPENSION -> Icons.Outlined.Settings
    CategoryIcon.ELECTRICAL -> Icons.Outlined.Bolt
    CategoryIcon.BODY -> Icons.Outlined.DirectionsCar
}
