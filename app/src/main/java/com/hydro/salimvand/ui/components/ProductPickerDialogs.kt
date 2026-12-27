package com.hydro.salimvand.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.data.LocationOrder
import com.hydro.salimvand.data.Shelf
import com.hydro.salimvand.data.ShelfTargets
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.util.normalizeDigits

/**
 * دیالوگ انتخاب گزینهٔ مرجع با جست‌وجو و ردیف‌های دوستونه؛ جایگزین منوی
 *DropdownMenu برای برند و تأمین‌کننده است.
 */
@Composable
fun ProductOptionPickerDialog(
    title: String,
    options: List<ProductFilterOption>,
    selectedValue: String?,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val colors = LocalAppColors.current
    var query by remember { mutableStateOf("") }
    val needle = query.trim().normalizeDigits()
    val filtered = options.distinctBy { it.value }.filter { option ->
        needle.isBlank() ||
            option.label.normalizeDigits().contains(needle, ignoreCase = true) ||
            option.value.normalizeDigits().contains(needle, ignoreCase = true)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = colors.text)
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                AppTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "جست‌وجوی نام یا کد…",
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = colors.surface2
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (filtered.isEmpty()) {
                    Text(
                        text = "موردی با این جست‌وجو پیدا نشد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.text3,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(filtered.chunked(2)) { _, row ->
                            PickerOptionRow(
                                options = row,
                                selectedValue = selectedValue,
                                onSelect = onSelect
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("بستن") }
        }
    )
}

enum class ShelfPickerMode { SHELF, BASKET }

/**
 * انتخاب قفسه یا سبد. قفسه‌ها زیر انبار والد گروه می‌شوند و سبدها فقط از
 * همان قفسه، با ترتیب طبیعی کد، نمایش داده می‌شوند.
 */
@Composable
fun ShelfPickerDialog(
    title: String,
    shelves: List<Shelf>,
    selectedId: String?,
    mode: ShelfPickerMode,
    shelf: Shelf? = null,
    allowNone: Boolean = false,
    onDismiss: () -> Unit,
    onSelect: (Shelf?) -> Unit
) {
    val colors = LocalAppColors.current
    var query by remember { mutableStateOf("") }
    val needle = query.trim().normalizeDigits()
    val matches = { location: Shelf ->
        needle.isBlank() ||
            location.code.normalizeDigits().contains(needle, ignoreCase = true) ||
            location.name.normalizeDigits().contains(needle, ignoreCase = true)
    }

    val groups: List<Pair<String, List<Shelf>>> = when (mode) {
        ShelfPickerMode.SHELF -> {
            val ordered = LocationOrder.sortFlat(shelves).filter {
                it.isTransferTarget && matches(it)
            }
            ordered.groupBy { it.parentId }.map { (parentId, rows) ->
                val warehouse = shelves.firstOrNull { it.id == parentId }
                val label = warehouse?.let { ShelfTargets.shortLabel(it) }?.takeIf { it.isNotBlank() }
                    ?: if (parentId.isBlank()) "بدون انبار" else "انبار ${parentId.takeLast(4)}"
                label to rows
            }
        }
        ShelfPickerMode.BASKET -> {
            val rows = ShelfTargets.basketsOf(shelves, shelf?.id).filter(matches)
            val shelfLabel = shelf?.let { ShelfTargets.label(it) }.orEmpty().ifBlank { "قفسه" }
            listOf(shelfLabel to rows)
        }
    }
    val resultCount = groups.sumOf { it.second.size }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = colors.text)
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                AppTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "جست‌وجوی کد یا نام مکان…",
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = colors.surface2
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (mode == ShelfPickerMode.BASKET && allowNone) {
                    AppFilterChip(
                        text = "بدون سبد (روی قفسه)",
                        selected = selectedId.isNullOrBlank(),
                        onClick = { onSelect(null) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                if (resultCount == 0) {
                    Text(
                        text = "مکانی با این جست‌وجو پیدا نشد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.text3,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        groups.forEachIndexed { groupIndex, (group, rows) ->
                            item(key = "group-$groupIndex") {
                                Text(
                                    text = group,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.text3,
                                    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                                )
                            }
                            itemsIndexed(rows.chunked(2), key = { _, row ->
                                row.joinToString("|") { location ->
                                    location.id.ifBlank { location.key }
                                }
                            }) { _, row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    row.forEach { location ->
                                        Box(modifier = Modifier.weight(1f)) {
                                            AppFilterChip(
                                                text = ShelfTargets.label(location),
                                                selected = selectedId == location.id,
                                                onClick = { onSelect(location) },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                    repeat(2 - row.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("بستن") }
        }
    )
}

@Composable
private fun PickerOptionRow(
    options: List<ProductFilterOption>,
    selectedValue: String?,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEach { option ->
            Box(modifier = Modifier.weight(1f)) {
                AppFilterChip(
                    text = option.label,
                    selected = selectedValue == option.value,
                    onClick = { onSelect(option.value) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        repeat(2 - options.size) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}
