package com.hydro.salimvand.ui.icons

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Loop
import androidx.compose.material.icons.outlined.BatteryFull
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.LocalDrink
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.hydro.salimvand.data.CategoryIcon

/** نگاشت دسته‌بندی‌ها به آیکون (همان زبان بصری پنل وب) */
@Composable
fun categoryIcon(icon: CategoryIcon): ImageVector = when (icon) {
    CategoryIcon.ALL -> Icons.Outlined.Apps
    CategoryIcon.BRAKE -> Icons.Outlined.Circle
    CategoryIcon.FILTER -> Icons.Outlined.FilterList
    CategoryIcon.OIL -> Icons.Outlined.LocalDrink
    CategoryIcon.BATTERY -> Icons.Outlined.BatteryFull
    CategoryIcon.BELT -> Icons.Outlined.Loop
    CategoryIcon.SUSPENSION -> Icons.Outlined.Settings
    CategoryIcon.ELECTRICAL -> Icons.Outlined.FlashOn
    CategoryIcon.BODY -> Icons.Outlined.DirectionsCar
}
