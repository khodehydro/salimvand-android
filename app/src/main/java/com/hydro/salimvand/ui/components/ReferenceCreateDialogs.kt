package com.hydro.salimvand.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.ui.theme.LocalAppColors

/** دیالوگ ایجاد آنلاین برند؛ مانند دسته، نتیجهٔ سرور پس از موفقیت انتخاب می‌شود. */
@Composable
fun BrandCreateDialog(
    creating: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onCreate: (name: String) -> Unit
) {
    val colors = LocalAppColors.current
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!creating) onDismiss() },
        title = { Text("برند جدید", style = MaterialTheme.typography.titleMedium, color = colors.text) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                AppTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "نام برند *",
                    placeholder = "مثال: Bosch",
                    enabled = !creating
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "این برند به‌صورت آنلاین در سرور ساخته می‌شود و در حالت آفلاین به صف نمی‌رود.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
                if (error != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = error, style = MaterialTheme.typography.labelSmall, color = colors.danger)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name) }, enabled = !creating) {
                Text(if (creating) "در حال ایجاد…" else "ایجاد برند")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !creating) { Text("انصراف") }
        }
    )
}

/** دیالوگ ایجاد آنلاین تأمین‌کننده با فیلدهای اختیاری مورد قبول SupplierDto. */
@Composable
fun SupplierCreateDialog(
    creating: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onCreate: (name: String, mobile: String, phone: String) -> Unit
) {
    val colors = LocalAppColors.current
    var name by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!creating) onDismiss() },
        title = {
            Text("تأمین‌کنندهٔ جدید", style = MaterialTheme.typography.titleMedium, color = colors.text)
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
                    label = "نام تأمین‌کننده *",
                    placeholder = "نام شرکت یا تأمین‌کننده",
                    enabled = !creating
                )
                Spacer(modifier = Modifier.height(10.dp))
                AppTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = "موبایل (اختیاری)",
                    placeholder = "09123456789",
                    keyboardType = KeyboardType.Phone,
                    enabled = !creating
                )
                Spacer(modifier = Modifier.height(10.dp))
                AppTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = "تلفن (اختیاری)",
                    placeholder = "۰۲۱-۱۲۳۴۵۶۷۸۹",
                    keyboardType = KeyboardType.Phone,
                    enabled = !creating
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "ایجاد تأمین‌کننده فقط آنلاین است؛ نقش seller مجاز به ایجاد نیست و در آفلاین به صف نمی‌رود.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
                if (error != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = error, style = MaterialTheme.typography.labelSmall, color = colors.danger)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(name, mobile, phone) },
                enabled = !creating
            ) {
                Text(if (creating) "در حال ایجاد…" else "ایجاد تأمین‌کننده")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !creating) { Text("انصراف") }
        }
    )
}
