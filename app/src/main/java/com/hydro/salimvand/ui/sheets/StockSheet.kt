package com.hydro.salimvand.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.data.StockMode
import com.hydro.salimvand.data.StockReason
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.ui.components.AppButton
import com.hydro.salimvand.ui.components.AppButtonVariant
import com.hydro.salimvand.ui.components.AppCard
import com.hydro.salimvand.ui.components.AppFilterChip
import com.hydro.salimvand.ui.components.AppSegmented
import com.hydro.salimvand.ui.components.AppTextField
import com.hydro.salimvand.ui.components.InfoPill
import com.hydro.salimvand.ui.components.QuantityStepper
import com.hydro.salimvand.ui.components.SheetHeader
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.util.fa
import com.hydro.salimvand.util.num

/** شیت افزایش / کاهش / انتقال موجودی */
@Composable
fun StockSheetContent(
    state: AppState,
    productId: String,
    initialMode: StockMode
) {
    val product = state.productById(productId) ?: return
    val colors = LocalAppColors.current

    var mode by remember(productId) { mutableStateOf(initialMode) }
    var quantity by remember(productId) { mutableStateOf(1) }
    // جهت اصلاح (دلتا می‌تواند مثبت یا منفی باشد — قرارداد 5d71ef4 §۶)
    var adjustIncrease by remember(productId) { mutableStateOf(false) }
    var reason by remember(productId) { mutableStateOf(StockReason.SUPPLIER) }
    var note by remember(productId) { mutableStateOf("") }
    // product.shelf ممکن است code، id یا نام قفسه باشد؛ chipها با code نمایش داده
    // می‌شوند، پس ابتدا مقدار فعلی را به همان codeِ قابل انتخاب تبدیل می‌کنیم.
    val currentShelfCode = state.shelves.firstOrNull { shelf ->
        shelf.code == product.shelf || shelf.id == product.shelf || shelf.name == product.shelf
    }?.code ?: product.shelf
    // اگر قفسهٔ فعلی هنوز در فهرست sync‌شده نیست هم آن را نشان می‌دهیم تا انتخاب
    // اولیه برای کاربر روشن باشد؛ ثبت انتقال همچنان به اعتبارسنجی سرور وابسته است.
    val shelfCodes = buildList {
        if (currentShelfCode.isNotBlank()) add(currentShelfCode)
        addAll(state.shelves.map { it.code }.filter { it.isNotBlank() && it != currentShelfCode })
    }
    // انتقال با انتخاب قفسهٔ فعلی شروع می‌شود، نه اولین مقصد دیگر. به این ترتیب
    // کاربر وضعیت واقعی کالا را می‌بیند و باید آگاهانه مقصد جدید انتخاب کند.
    var destination by remember(productId, currentShelfCode) { mutableStateOf(currentShelfCode) }
    // جلوگیری از ثبت تکراری با لمس سریع و دوباره (همان operationId حفظ می‌شود)
    var submitting by remember(productId) { mutableStateOf(false) }

    val delta = when (mode) {
        StockMode.RECEIVE -> quantity
        StockMode.ADJUST -> if (adjustIncrease) quantity else -quantity
        StockMode.TRANSFER -> 0
    }
    val newStock = (product.stock + delta).coerceAtLeast(0)

    Column {
        SheetHeader(
            title = "تغییر موجودی",
            subtitle = product.name,
            onClose = { state.closeSheet() },
            icon = Icons.Outlined.SwapHoriz
        )

        Spacer(modifier = Modifier.height(14.dp))

        AppSegmented(
            items = StockMode.values().map { it to it.label },
            selected = mode,
            onSelect = { mode = it },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "نوع عملیات",
                style = MaterialTheme.typography.labelMedium,
                color = colors.text2
            )
            Spacer(modifier = Modifier.width(8.dp))
            InfoPill(text = mode.operationType, tint = colors.text2, background = colors.surface3)
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (mode == StockMode.TRANSFER) {
            Text(
                text = "قفسهٔ مقصد",
                style = MaterialTheme.typography.labelMedium,
                color = colors.text2
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                shelfCodes.chunked(4).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        row.forEach { code ->
                            Box(modifier = Modifier.weight(1f)) {
                                AppFilterChip(
                                    text = code.fa(),
                                    selected = destination == code,
                                    onClick = { destination = code },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "قفسهٔ فعلی انتخاب شده است؛ برای انتقال، مقصد دیگری انتخاب کنید.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "تعداد",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.text2,
                    modifier = Modifier.weight(1f)
                )
                QuantityStepper(
                    value = quantity,
                    onValueChange = { quantity = it },
                    min = 1,
                    max = 999
                )
            }

            // جهت اصلاح فقط در حالت ADJUST (دلتای مثبت یا منفی)
            if (mode == StockMode.ADJUST) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        AppFilterChip(
                            text = "افزایش موجودی",
                            selected = adjustIncrease,
                            onClick = { adjustIncrease = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        AppFilterChip(
                            text = "کاهش موجودی",
                            selected = !adjustIncrease,
                            onClick = { adjustIncrease = false },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "علت تغییر (الزامی)",
                style = MaterialTheme.typography.labelMedium,
                color = colors.text2
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StockReason.values().toList().chunked(2).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        row.forEach { item ->
                            Box(modifier = Modifier.weight(1f)) {
                                AppFilterChip(
                                    text = item.label,
                                    selected = reason == item,
                                    onClick = { reason = item },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        AppTextField(
            value = note,
            onValueChange = { note = it },
            label = "توضیحات",
            placeholder = "اختیاری",
            maxLines = 3
        )

        Spacer(modifier = Modifier.height(14.dp))

        AppCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = colors.surface2,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                    Text(
                        text = "موجودی فعلی",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.text3
                    )
                    Text(
                        text = "${product.stock.num()} ${product.unit}",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text2
                    )
                }
                Text(
                    text = "→",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text3
                )
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(
                        text = "بعد از ثبت",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.text3
                    )
                    Text(
                        text = "${newStock.num()} ${product.unit}",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (delta >= 0) colors.ok else colors.warn
                    )
                }
            }
            if (mode == StockMode.TRANSFER) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "قفسه: ${product.shelf.fa()} → ${destination.fa()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppButton(
                text = "انصراف",
                onClick = { state.closeSheet() },
                variant = AppButtonVariant.Outline,
                modifier = Modifier.weight(1f)
            )
            AppButton(
                text = if (submitting) {
                    "در حال ثبت…"
                } else {
                    when (mode) {
                        StockMode.RECEIVE -> "ثبت دریافت"
                        StockMode.ADJUST -> "ثبت اصلاح"
                        StockMode.TRANSFER -> "ثبت انتقال"
                    }
                },
                onClick = {
                    if (submitting) return@AppButton
                    if (mode == StockMode.TRANSFER && destination == currentShelfCode) {
                        state.showToast("برای انتقال، یک قفسهٔ مقصد متفاوت انتخاب کنید.")
                        return@AppButton
                    }
                    submitting = true
                    val ok = state.submitStockChange(
                        productId = productId,
                        mode = mode,
                        quantity = quantity,
                        reason = reason,
                        note = note,
                        destination = destination,
                        adjustIncrease = adjustIncrease
                    )
                    if (ok) {
                        state.closeSheet()
                    } else {
                        submitting = false
                    }
                },
                enabled = !submitting && (mode != StockMode.TRANSFER || destination != currentShelfCode),
                modifier = Modifier.weight(1f)
            )
        }
    }
}
