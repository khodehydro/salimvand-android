package com.hydro.salimvand.ui.icons

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.hydro.salimvand.data.CategoryIcon

/** نگاشت دسته‌بندی‌ها به آیکون (همان زبان بصری پنل وب) */
@Composable
fun categoryIcon(icon: CategoryIcon): ImageVector = when (icon) {
    CategoryIcon.ALL -> DropIcons.Grid
    CategoryIcon.BRAKE -> DropIcons.Disc
    CategoryIcon.FILTER -> DropIcons.Filter
    CategoryIcon.OIL -> DropIcons.Bottle
    CategoryIcon.BATTERY -> DropIcons.Battery
    CategoryIcon.BELT -> DropIcons.Sync
    CategoryIcon.SUSPENSION -> DropIcons.Settings
    CategoryIcon.ELECTRICAL -> DropIcons.Bolt
    CategoryIcon.BODY -> DropIcons.Car
}
