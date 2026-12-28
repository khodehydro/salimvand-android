package com.hydro.salimvand.ui.sheets
import com.hydro.salimvand.ui.icons.DropIcons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.hydro.salimvand.data.InvoiceItemView
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.ui.components.AppButton
import com.hydro.salimvand.ui.components.AppButtonVariant
import com.hydro.salimvand.ui.components.AppCard
import com.hydro.salimvand.ui.components.AppSegmented
import com.hydro.salimvand.ui.components.AppTextField
import com.hydro.salimvand.ui.components.EmptyState
import com.hydro.salimvand.ui.components.InfoPill
import com.hydro.salimvand.ui.components.SheetHeader
import com.hydro.salimvand.ui.components.bouncyClick
import com.hydro.salimvand.ui.components.webEnter
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion
import com.hydro.salimvand.util.fa
import com.hydro.salimvand.util.moneyRial
import com.hydro.salimvand.util.normalizeDigits
import com.hydro.salimvand.util.num

private const val OTHER_REASON = "سایر — توضیح می‌دهم"
private val RETURN_REASONS = listOf(
    "ناسازگاری با خودرو",
    "خرابی یا معیوب بودن کالا",
    "ارسال یا سفارش اشتباه",
    "انصراف مشتری",
    OTHER_REASON
)

/**
 * سناریوی مرجوعی پنل: فاکتور از فهرست صادرشده انتخاب شده، سپس اپراتور یک ردیف،
 * تعداد، دلیل و سرنوشت کالا را تعیین می‌کند. ثبت فقط پس از تأیید قطعی سرور انجام
 * می‌شود، چون endpoint فعلی برای مرجوعی Sync/idempotency آفلاین ندارد.
 */
@Composable
fun InvoiceReturnContent(state: AppState, invoiceId: String) {
    val colors = LocalAppColors.current
    val invoice = state.selectedInvoice?.takeIf { it.id == invoiceId }
        ?: state.serverInvoices.firstOrNull { it.id == invoiceId }
    val returnableItems = invoice?.items.orEmpty().filter { it.id.isNotBlank() && it.returnableQuantity > 0 }

    var selectedLineId by remember(invoiceId) { mutableStateOf("") }
    var selectedReason by remember(invoiceId) { mutableStateOf(RETURN_REASONS.first()) }
    var customReason by remember(invoiceId) { mutableStateOf("") }
    var restock by remember(invoiceId) { mutableStateOf(true) }
    var submitted by remember(invoiceId) { mutableStateOf(false) }
    var confirmationVisible by remember(invoiceId) { mutableStateOf(false) }

    LaunchedEffect(invoice?.id, returnableItems.map { it.id }) {
        if (selectedLineId !in returnableItems.map { it.id }) {
            selectedLineId = returnableItems.firstOrNull()?.id.orEmpty()
        }
    }

    val selectedItem = returnableItems.firstOrNull { it.id == selectedLineId }
    var quantityText by remember(invoiceId, selectedLineId) { mutableStateOf("1") }
    val quantity = quantityText.normalizeDigits().filter(Char::isDigit).toIntOrNull()
    val reason = if (selectedReason == OTHER_REASON) customReason.trim() else selectedReason
    val validQuantity = quantity != null && selectedItem != null &&
        quantity in 1..selectedItem.returnableQuantity
    val validReason = reason.isNotBlank()
    val quantityError = submitted && !validQuantity
    val reasonError = submitted && !validReason
    val refund = selectedItem?.let { item -> (quantity ?: 0).coerceAtLeast(0).toLong() * item.unitPrice } ?: 0L

    if (confirmationVisible && selectedItem != null && quantity != null) {
        AlertDialog(
            onDismissRequest = { confirmationVisible = false },
            title = { Text("ثبت مرجوعی کالا؟") },
            text = {
                Text(
                    "${quantity.num()} عدد «${selectedItem.productName}» از فاکتور " +
                        "${invoice?.number?.fa().orEmpty()} کسر می‌شود. " +
                        if (restock) "کالا به موجودی انبار بازمی‌گردد." else "کالا ضایعات ثبت می‌شود و به انبار بازنمی‌گردد."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !state.invoiceReturnSubmitting,
                    onClick = {
                        submitted = true
                        if (state.submitInvoiceReturn(invoiceId, selectedItem.id, quantity, reason, restock)) {
                            confirmationVisible = false
                        }
                    }
                ) { Text("تأیید و ثبت") }
            },
            dismissButton = {
                TextButton(onClick = { confirmationVisible = false }) { Text("انصراف") }
            }
        )
    }

    Column {
        SheetHeader(
            title = "مرجوعی کالا",
            subtitle = invoice?.let {
                "فاکتور ${it.number.fa()}" +
                    it.customerName.takeIf(String::isNotBlank)?.let { name -> " • $name" }.orEmpty()
            } ?: "در حال دریافت فاکتور…",
            onClose = {
                if (!state.invoiceReturnSubmitting) state.closeSheet()
                else state.showToast("مرجوعی در حال ثبت است؛ چند لحظه صبر کنید.")
            },
            icon = DropIcons.History
        )
        Spacer(modifier = Modifier.height(12.dp))

        when {
            invoice == null && state.invoiceDetailLoading -> {
                Text(
                    text = "در حال دریافت ردیف‌های فاکتور…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.text3
                )
            }
            invoice == null -> EmptyState(
                entranceKey = "invoice-return:${invoiceId}:not-found",
                icon = DropIcons.History,
                message = "فاکتور انتخاب‌شده پیدا نشد.",
                hint = "از فهرست فاکتورهای صادرشده دوباره انتخاب کنید."
            )
            state.invoiceDetailLoading -> AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = colors.surface2
            ) {
                Text(
                    text = "در حال تازه‌سازی سقف مرجوعی و سوابق فاکتور…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.text2
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "برای جلوگیری از ثبت بیش از تعداد خرید، تا دریافت نسخهٔ سرور امکان ثبت فعال نمی‌شود.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
            }
            invoice.status.equals("voided", ignoreCase = true) -> EmptyState(
                entranceKey = "invoice-return:${invoiceId}:voided",
                icon = DropIcons.History,
                message = "این فاکتور باطل شده است.",
                hint = "فاکتور باطل‌شده قابل مرجوعی نیست."
            )
            returnableItems.isEmpty() -> EmptyState(
                entranceKey = "invoice-return:${invoiceId}:no-returnable",
                icon = DropIcons.History,
                message = "قلم قابل مرجوعی باقی نمانده است.",
                hint = "همهٔ اقلام این فاکتور قبلاً به‌طور کامل مرجوع شده‌اند."
            )
            else -> {
                InfoPill(
                    text = "ثبت آنلاین و قطعی",
                    tint = colors.warn,
                    background = colors.warnSoft
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "ابتدا کالای فروخته‌شده را انتخاب کنید.",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.text2
                )
                Spacer(modifier = Modifier.height(6.dp))

                returnableItems.forEach { item ->
                    ReturnableInvoiceItemCard(
                        invoiceId = invoiceId,
                        item = item,
                        selected = item.id == selectedLineId,
                        onClick = { selectedLineId = item.id }
                    )
                    Spacer(modifier = Modifier.height(7.dp))
                }

                selectedItem?.let { item ->
                    AppCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .webEnter(
                                entranceKey = "invoice-return:${invoiceId}:details:${item.id}",
                                durationMillis = Motion.SlideMillis,
                                fromX = Motion.SlideOffset.dp
                            ),
                        shape = RoundedCornerShape(Dimens.RadiusControl),
                        containerColor = colors.surface2
                    ) {
                        Text(
                            text = "جزئیات مرجوعی",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.text
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        AppTextField(
                            value = quantityText,
                            onValueChange = { quantityText = it.normalizeDigits().filter(Char::isDigit).take(5) },
                            label = "تعداد مرجوعی (حداکثر ${item.returnableQuantity.num()})",
                            keyboardType = KeyboardType.Number,
                            isError = quantityError,
                            errorText = "تعداد باید بین ۱ تا ${item.returnableQuantity.num()} باشد."
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "دلیل مرجوعی",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.text2
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        RETURN_REASONS.chunked(2).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                row.forEach { option ->
                                    AppButton(
                                        text = option,
                                        onClick = { selectedReason = option },
                                        variant = if (selectedReason == option) {
                                            AppButtonVariant.Soft
                                        } else {
                                            AppButtonVariant.Outline
                                        },
                                        modifier = Modifier.weight(1f),
                                        minHeight = Dimens.ControlMinHeight
                                    )
                                }
                                if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        if (selectedReason == OTHER_REASON) {
                            AppTextField(
                                value = customReason,
                                onValueChange = { customReason = it.take(255) },
                                label = "توضیح دلیل مرجوعی",
                                placeholder = "مثلاً: توافق با مشتری",
                                singleLine = false,
                                maxLines = 3,
                                isError = reasonError,
                                errorText = "توضیح دلیل مرجوعی الزامی است."
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        Text(
                            text = "سرنوشت کالا",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.text2
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        AppSegmented(
                            items = listOf(true to "بازگشت به انبار", false to "ضایعات / عدم بازگشت"),
                            selected = restock,
                            onSelect = { restock = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (restock) {
                                "قطعه سالم است؛ موجودی انبار به اندازهٔ مرجوعی افزایش می‌یابد."
                            } else {
                                "قطعه خراب/ضایعات است؛ فقط مبلغ فاکتور کم می‌شود و موجودی افزایش نمی‌یابد."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.text3
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "مبلغ کسر از فاکتور",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.text2,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${refund.moneyRial()} تومان",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.text
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                AppButton(
                    text = if (state.invoiceReturnSubmitting) "در حال ثبت مرجوعی…" else "ثبت مرجوعی",
                    onClick = {
                        submitted = true
                        if (validQuantity && validReason && selectedItem != null) {
                            confirmationVisible = true
                        }
                    },
                    icon = DropIcons.History,
                    enabled = !state.invoiceReturnSubmitting && selectedItem != null,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = "پس از ثبت موفق، مبلغ خالص فاکتور و در صورت انتخاب، موجودی انبار فوراً به‌روزرسانی می‌شود.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
            }
        }
    }
}

@Composable
private fun ReturnableInvoiceItemCard(
    invoiceId: String,
    item: InvoiceItemView,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalAppColors.current
    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .webEnter(
                entranceKey = "invoice-return:${invoiceId}:item:${item.id.ifBlank { item.inventoryItemId }.ifBlank { item.productId }.ifBlank { "unknown" }}",
                durationMillis = Motion.SlideMillis,
                fromX = Motion.SlideOffset.dp
            )
            .bouncyClick(onClick = onClick),
        shape = RoundedCornerShape(Dimens.RadiusControl),
        containerColor = if (selected) colors.softBg else colors.surface,
        borderColor = if (selected) colors.brand400 else colors.border,
        elevation = if (selected) 2.dp else 0.dp
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.productName,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "فروش: ${item.quantity.num()} • مرجوع‌شده: ${item.returnedQuantity.num()} • قابل مرجوعی: ${item.returnableQuantity.num()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = item.unitPrice.moneyRial(),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text
                )
                Text(
                    text = "تومان / واحد",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
            }
        }
        if (selected) {
            Spacer(modifier = Modifier.height(7.dp))
            InfoPill(text = "کالای انتخاب‌شده", tint = colors.brand300, background = colors.surface)
        }
    }
}
