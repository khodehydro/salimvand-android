package com.hydro.salimvand.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.data.remote.PayCheck
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.util.fa
import com.hydro.salimvand.util.moneyInputFa
import com.hydro.salimvand.util.moneyRial
import com.hydro.salimvand.util.normalizeDigits

/** نگهدارندهٔ وضعیت لیست چک‌ها — والد بدون نیاز به ایمپورت PayCheck استفاده می‌کند */
@Composable
fun rememberCheckList(vararg keys: Any?): MutableState<List<PayCheck>> =
    remember(*keys) { mutableStateOf(emptyList()) }

/**
 * ویرایشگر چک‌های پرداخت اعتباری (در هر دو مسیر پرداخت استفاده می‌شود).
 * قرارداد: checks آرایه‌ای از {checkNumber?,bank?,branch?,amount(ریال مثبت),dueDate(YYYY-MM-DD)}
 * و جمع مبالغ باید دقیقاً برابر مبلغ پرداخت باشد.
 * ورودی مبلغ «تومان» است و به ریال می‌رود؛ تاریخ سررسید Gregorian است.
 */
@Composable
fun CheckEditor(
    checks: List<PayCheck>,
    onChecksChange: (List<PayCheck>) -> Unit,
    totalRial: Long,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    // رایج‌ترین حالت (تک‌چک به مبلغ کامل) از قبل ساخته می‌شود تا کاربر فقط تاریخ بزند
    LaunchedEffect(Unit) {
        if (checks.isEmpty() && totalRial > 0L) {
            onChecksChange(listOf(PayCheck(amountRial = totalRial)))
        }
    }
    val sum = checks.sumOf { it.amountRial }
    val remaining = totalRial - sum

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        checks.forEachIndexed { index, check ->
            CheckCard(
                index = index,
                check = check,
                onUpdate = { updated ->
                    onChecksChange(checks.toMutableList().also { it[index] = updated })
                },
                onRemove = { onChecksChange(checks.toMutableList().also { it.removeAt(index) }) }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "جمع چک‌ها: ${sum.moneyRial()} تومان",
                style = MaterialTheme.typography.labelMedium,
                color = colors.text2,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (remaining == 0L && checks.isNotEmpty()) "تراز است"
                else "باقی‌مانده: ${remaining.moneyRial()} تومان",
                style = MaterialTheme.typography.labelMedium,
                color = if (remaining == 0L && checks.isNotEmpty()) colors.ok else colors.danger
            )
        }
        AppButton(
            text = "افزودن چک",
            onClick = {
                onChecksChange(checks + PayCheck(amountRial = remaining.coerceAtLeast(0L)))
            },
            icon = Icons.Outlined.Add,
            variant = AppButtonVariant.Soft,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun CheckCard(
    index: Int,
    check: PayCheck,
    onUpdate: (PayCheck) -> Unit,
    onRemove: () -> Unit
) {
    val colors = LocalAppColors.current
    var amountText by remember(check.amountRial) { mutableStateOf(tomanText(check.amountRial)) }
    var dueDateText by remember { mutableStateOf(check.dueDate) }

    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "چک ${(index + 1).fa()}",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text,
                    modifier = Modifier.weight(1f)
                )
                SquareIconButton(
                    icon = Icons.Outlined.DeleteOutline,
                    onClick = onRemove,
                    contentDescription = "حذف چک",
                    size = 34.dp
                )
            }
            AppTextField(
                value = amountText,
                onValueChange = { raw ->
                    amountText = raw.moneyInputFa()
                    val toman = amountText.normalizeDigits().filter(Char::isDigit)
                    onUpdate(check.copy(amountRial = (toman.toLongOrNull() ?: 0L) * 10L))
                },
                label = "مبلغ چک (تومان)",
                keyboardType = KeyboardType.Number
            )
            AppTextField(
                value = dueDateText,
                onValueChange = { raw ->
                    dueDateText = formatDueDateInput(raw)
                    onUpdate(check.copy(dueDate = dueDateText))
                },
                label = "سررسید (YYYY-MM-DD)",
                placeholder = "2026-10-01",
                keyboardType = KeyboardType.Number
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextField(
                    value = check.checkNumber,
                    onValueChange = { onUpdate(check.copy(checkNumber = it)) },
                    label = "شماره چک",
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(0.dp))
                AppTextField(
                    value = check.bank,
                    onValueChange = { onUpdate(check.copy(bank = it)) },
                    label = "بانک",
                    modifier = Modifier.weight(1f)
                )
            }
            AppTextField(
                value = check.branch,
                onValueChange = { onUpdate(check.copy(branch = it)) },
                label = "شعبه (اختیاری)"
            )
        }
    }
}

/** ریال به متن تومان ساده برای ورودی (خالی اگر صفر) */
private fun tomanText(rial: Long): String =
    if (rial <= 0L) "" else (rial / 10L).toString().moneyInputFa()

/** قالب‌بندی خودکار ورودی تاریخ: 8 رقم ← YYYY-MM-DD */
private fun formatDueDateInput(raw: String): String {
    val digits = raw.normalizeDigits().filter(Char::isDigit).take(8)
    return buildString {
        digits.forEachIndexed { i, c ->
            if (i == 4 || i == 6) append('-')
            append(c)
        }
    }
}
