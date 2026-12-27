package com.hydro.salimvand.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.data.Category
import com.hydro.salimvand.data.CategoryCreateRules
import com.hydro.salimvand.ui.icons.DropIcons
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors

/** دیالوگ ایجاد آنلاین دسته؛ والد از دسته‌های کش‌شدهٔ همین حساب انتخاب می‌شود. */
@Composable
fun CategoryCreateDialog(
    categories: List<Category>,
    creating: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onCreate: (name: String, code: String, parentId: String?) -> Unit
) {
    val colors = LocalAppColors.current
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var parentId by remember { mutableStateOf<String?>(null) }
    var parentMenuExpanded by remember { mutableStateOf(false) }
    val selectedParent = categories.firstOrNull { it.id == parentId }

    AlertDialog(
        onDismissRequest = { if (!creating) onDismiss() },
        title = {
            Text(
                text = "دستهٔ جدید",
                style = MaterialTheme.typography.titleMedium,
                color = colors.text
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                AppTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "نام دسته‌بندی *",
                    placeholder = "مثال: داخلی خودرو",
                    enabled = !creating
                )
                Spacer(modifier = Modifier.height(10.dp))
                AppTextField(
                    value = code,
                    onValueChange = { code = CategoryCreateRules.filterCodeInput(it) },
                    label = "کد دسته‌بندی *",
                    placeholder = "INT",
                    keyboardType = KeyboardType.Text,
                    enabled = !creating
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "دستهٔ والد (اختیاری)",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.text2
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !creating) { parentMenuExpanded = true },
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(Dimens.RadiusControl),
                        color = colors.surface2,
                        contentColor = colors.text
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedParent?.name ?: "بدون والد (دستهٔ ریشه)",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = DropIcons.ChevronDown,
                                contentDescription = null,
                                tint = colors.text3,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = parentMenuExpanded,
                        onDismissRequest = { parentMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("بدون والد (دستهٔ ریشه)") },
                            onClick = {
                                parentId = null
                                parentMenuExpanded = false
                            }
                        )
                        categories.filter { it.id != "all" }.forEach { category ->
                            DropdownMenuItem(
                                text = { Text(category.name) },
                                onClick = {
                                    parentId = category.id
                                    parentMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                if (error != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.danger
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(name, code, parentId) },
                enabled = !creating
            ) {
                Text(if (creating) "در حال ایجاد…" else "ایجاد دسته")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !creating) {
                Text("انصراف")
            }
        }
    )
}
