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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.hydro.salimvand.data.InvoicePublicLink
import com.hydro.salimvand.data.PaymentMethod
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.state.ToastKind
import com.hydro.salimvand.ui.components.AppButton
import com.hydro.salimvand.ui.components.AppCard
import com.hydro.salimvand.ui.components.AppSegmented
import com.hydro.salimvand.ui.components.AppTextField
import com.hydro.salimvand.ui.components.EmptyState
import com.hydro.salimvand.ui.components.InfoPill
import com.hydro.salimvand.ui.components.copyTextToClipboard
import com.hydro.salimvand.ui.components.webEnter
import com.hydro.salimvand.ui.components.SheetHeader
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion
import com.hydro.salimvand.util.dateTimeFa
import com.hydro.salimvand.util.fa
import com.hydro.salimvand.util.money
import com.hydro.salimvand.util.moneyRial
import com.hydro.salimvand.util.moneyInputFa
import com.hydro.salimvand.util.normalizeDigits
import com.hydro.salimvand.util.rialToTomanText
import com.hydro.salimvand.util.num
import com.hydro.salimvand.util.InvoiceShare
import com.hydro.salimvand.util.Jalali
import com.hydro.salimvand.util.ThermalPrinter
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

/** جزئیات فاکتور صادرشده + پرداخت مانده */
@Composable
fun InvoiceDetailContent(state: AppState, invoiceId: String) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val invoice = state.selectedInvoice?.takeIf { it.id == invoiceId }
        ?: state.serverInvoices.firstOrNull { it.id == invoiceId }

    // مانده به ریال است؛ ورودی کاربر تومان (تبدیل فقط در UI)
    var amount by remember(invoiceId, invoice?.remaining) {
        mutableStateOf((invoice?.remaining ?: 0L).rialToTomanText().toString().moneyInputFa())
    }
    var method by remember(invoiceId) { mutableStateOf(PaymentMethod.CASH) }
    val checksState = com.hydro.salimvand.ui.components.rememberCheckList(invoiceId)
    val paymentItems = remember {
        PaymentMethod.values().map { it to it.label }
    }

    // چاپ حرارتی — لیست پرینترهای paired شده + وضعیت چاپ
    var printDialogVisible by remember(invoiceId) { mutableStateOf(false) }
    var printStatus by remember(invoiceId) { mutableStateOf<String?>(null) }
    val printScope = rememberCoroutineScope()
    val pairedPrinters = remember(printDialogVisible) {
        if (printDialogVisible) ThermalPrinter.listPairedPrinters(context) else emptyList()
    }

    if (printDialogVisible) {
        AlertDialog(
            onDismissRequest = { printDialogVisible = false },
            title = { Text("چاپ روی پرینتر حرارتی") },
            text = {
                Column {
                    if (pairedPrinters.isEmpty()) {
                        Text("هیچ پرینتر حرارتی جفت‌شده‌ای پیدا نشد. ابتدا پرینتر را در تنظیمات بلوتوث گوشی pair کنید.")
                    } else {
                        Text("پرینتر مورد نظر را انتخاب کنید:")
                        Spacer(modifier = Modifier.height(8.dp))
                        pairedPrinters.forEach { printer ->
                            TextButton(
                                onClick = {
                                    val inv = invoice ?: return@TextButton
                                    printDialogVisible = false
                                    printStatus = "در حال ارسال به پرینتر…"
                                    printScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                        val result = ThermalPrinter.printInvoice(
                                            context = context,
                                            deviceAddress = printer.address,
                                            invoice = inv,
                                            storeName = state.storeAddress.substringBefore("،").ifBlank { "Salimvand" },
                                            storePhone = state.storePhone
                                        )
                                        withContext(kotlinx.coroutines.Dispatchers.Main) {
                                            printStatus = when (result) {
                                                ThermalPrinter.PrintResult.Success ->
                                                    "فاکتور چاپ شد."
                                                is ThermalPrinter.PrintResult.Error ->
                                                    "خطای چاپ: ${result.message}"
                                            }
                                        }
                                    }
                                }
                            ) { Text(printer.name) }
                        }
                    }
                    printStatus?.let {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(it, color = colors.text2, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { printDialogVisible = false }) { Text("بستن") }
            }
        )
    }

    Column {
        SheetHeader(
            title = "فاکتور ${invoice?.number?.fa() ?: ""}",
            subtitle = invoice?.let {
                "${it.customerName.ifBlank { "بدون مشتری" }} • ${it.createdAt.dateTimeFa()}"
            } ?: "در حال دریافت…",
            onClose = { state.closeSheet() },
            icon = DropIcons.History
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (invoice == null && state.invoiceDetailLoading) {
            Text(
                text = "در حال دریافت جزئیات فاکتور…",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.text3
            )
            return@Column
        }
        if (invoice == null) {
            EmptyState(
                entranceKey = "invoice-detail:${invoiceId}:empty",
                icon = DropIcons.History,
                message = "فاکتور پیدا نشد.",
                hint = "فهرست فاکتورها را به‌روزرسانی کنید."
            )
            return@Column
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InfoPill(
                text = when {
                    invoice.isPaid -> "تسویه شده"
                    invoice.paidAmount > 0L -> "پرداخت جزئی"
                    else -> "پرداخت نشده"
                },
                tint = when {
                    invoice.isPaid -> colors.ok
                    invoice.paidAmount > 0L -> colors.warn
                    else -> colors.danger
                },
                background = when {
                    invoice.isPaid -> colors.okSoft
                    invoice.paidAmount > 0L -> colors.warnSoft
                    else -> colors.dangerSoft
                }
            )
            InfoPill(text = "${invoice.displayCount.num()} قلم")
        }

        Spacer(modifier = Modifier.height(10.dp))

        AppCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Dimens.RadiusControl)
        ) {
            if (invoice.items.isEmpty()) {
                Text(
                    text = "اقلام این فاکتور در دسترس نیست.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.text3
                )
            } else {
                invoice.items.forEachIndexed { index, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .webEnter(
                                entranceKey = "invoice-detail:${invoiceId}:item:${item.id.ifBlank { item.inventoryItemId }.ifBlank { item.productId }.ifBlank { "unknown" }}",
                                delayMillis = index * 70,
                                durationMillis = Motion.SlideMillis,
                                fromX = Motion.SlideOffset.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.productName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.quantity.num()} × ${item.unitPrice.moneyRial()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.text3
                            )
                            if (item.returnedQuantity > 0) {
                                Text(
                                    text = "مرجوع‌شده ${item.returnedQuantity.num()} • قابل مرجوعی ${item.returnableQuantity.num()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.warn
                                )
                            }
                        }
                        Text(
                            text = (item.unitPrice * item.quantity).moneyRial(),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.text
                        )
                    }
                    if (index < invoice.items.lastIndex) {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        AppCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Dimens.RadiusControl)
        ) {
            // جمع اقلام (subtotal) – با safe fallback برای cacheهای قدیمی که subtotal ندارند
            InvoiceTotalRow(
                label = "جمع اقلام",
                value = "${invoice.subtotalSafe.moneyRial()} تومان"
            )
            if (invoice.discount > 0L) {
                Spacer(modifier = Modifier.height(6.dp))
                InvoiceTotalRow(
                    label = "تخفیف کل فاکتور",
                    value = "− ${invoice.discount.moneyRial()} تومان",
                    valueColor = colors.ok
                )
            }
            val hasReturns = invoice.hasReturns
            val showFinalLabel = hasReturns || invoice.discount > 0L
            if (showFinalLabel) {
                Spacer(modifier = Modifier.height(6.dp))
                InvoiceTotalRow(
                    label = if (hasReturns) "مبلغ نهایی (پیش از مرجوعی)" else "مبلغ نهایی",
                    value = "${invoice.total.moneyRial()} تومان"
                )
            }
            if (hasReturns) {
                Spacer(modifier = Modifier.height(6.dp))
                InvoiceTotalRow(
                    label = "کسر مرجوعی‌ها",
                    value = "− ${invoice.returnedTotal.moneyRial()} تومان",
                    valueColor = colors.warn
                )
                Spacer(modifier = Modifier.height(6.dp))
                InvoiceTotalRow(
                    label = "جمع پس از مرجوعی",
                    value = "${invoice.netTotal.moneyRial()} تومان"
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            InvoiceTotalRow(label = "پرداخت‌شده", value = "${invoice.paidAmount.moneyRial()} تومان")
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "مانده",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text2,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${invoice.remaining.moneyRial()} تومان",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (invoice.remaining > 0L) colors.danger else colors.ok
                )
            }
        }

        if (invoice.returns.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Dimens.RadiusControl),
                containerColor = colors.surface2
            ) {
                Text(
                    text = "سوابق مرجوعی",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text
                )
                Spacer(modifier = Modifier.height(8.dp))
                invoice.returns.forEachIndexed { index, record ->
                    val returnedItem = invoice.items.firstOrNull { it.id == record.invoiceItemId }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = returnedItem?.productName ?: "کالای فاکتور",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append("${record.quantity.num()} عدد • ${record.reason.ifBlank { "بدون توضیح" }}")
                                    if (record.createdAt > 0L) append(" • ${record.createdAt.dateTimeFa()}")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.text3,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = record.refundAmount.moneyRial(),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.warn
                            )
                            Text(
                                text = if (record.restock) "برگشت به انبار" else "ضایعات",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.text3
                            )
                        }
                    }
                    if (index < invoice.returns.lastIndex) Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }

        if (state.canReturnInvoices && !invoice.status.equals("voided", ignoreCase = true) &&
            invoice.items.any { it.returnableQuantity > 0 }
        ) {
            Spacer(modifier = Modifier.height(10.dp))
            AppButton(
                text = "ثبت مرجوعی کالا",
                onClick = { state.openInvoiceReturn(invoice.id) },
                icon = DropIcons.History,
                variant = com.hydro.salimvand.ui.components.AppButtonVariant.Soft,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        val invoiceForShare = invoice
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppButton(
                text = "ارسال عکس",
                onClick = {
                    if (invoiceForShare != null) {
                        val intent = InvoiceShare.shareInvoice(context, invoiceForShare)
                        context.startActivity(android.content.Intent.createChooser(intent, "ارسال فاکتور"))
                    }
                },
                icon = DropIcons.Send,
                variant = com.hydro.salimvand.ui.components.AppButtonVariant.Soft,
                modifier = Modifier.weight(1f)
            )
            AppButton(
                text = "چاپ",
                onClick = {
                    // اگر دسترسی بلوتوث نداریم، درخواست کنیم؛ وگرنه مستقیم لیست پرینترها را نشان بدهیم
                    val perms = ThermalPrinter.requirePermissions()
                    val granted = perms.all {
                        ContextCompat.checkSelfPermission(context, it) ==
                            PackageManager.PERMISSION_GRANTED
                    }
                    if (granted) {
                        printDialogVisible = true
                    } else {
                        state.showToast("برای چاپ، دسترسی بلوتوث را در تنظیمات فعال کنید.", ToastKind.Error)
                    }
                },
                icon = DropIcons.Print,
                variant = com.hydro.salimvand.ui.components.AppButtonVariant.Soft,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        InvoicePublicLinkCard(
            link = state.publicInvoiceLink(invoice.id),
            loading = state.isInvoicePublicLinkLoading(invoice.id),
            onCheck = { state.loadInvoicePublicLink(invoice.id) },
            onCreate = { state.issueInvoicePublicLink(invoice.id) },
            onRegenerate = { state.regenerateInvoicePublicLink(invoice.id) },
            onCopy = { url ->
                if (state.publicInvoiceLink(invoice.id)?.url == url) {
                    copyTextToClipboard(context, "لینک فاکتور ${invoice.number}", url)
                    state.showToast("لینک فاکتور کپی شد.", ToastKind.Success)
                } else {
                    state.showToast(
                        "لینک فاکتور منقضی یا نامعتبر است؛ ابتدا آن را بررسی کنید.",
                        ToastKind.Error
                    )
                }
            }
        )

        if (invoice.remaining > 0L) {
            Spacer(modifier = Modifier.height(10.dp))
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Dimens.RadiusControl),
                containerColor = colors.surface2
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "پرداخت مانده",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.text,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                AppTextField(
                    value = amount,
                    onValueChange = { amount = it.moneyInputFa() },
                    label = "مبلغ (تومان)",
                    keyboardType = KeyboardType.Number
                )
                Spacer(modifier = Modifier.height(8.dp))
                AppSegmented(
                    items = paymentItems,
                    selected = method,
                    onSelect = { method = it },
                    modifier = Modifier.fillMaxWidth()
                )
                // قرارداد: پرداخت اعتباری به checks نیاز دارد (آرایه‌ای از چک‌ها با جمع دقیق)
                if (method == PaymentMethod.CREDIT) {
                    Spacer(modifier = Modifier.height(8.dp))
                    com.hydro.salimvand.ui.components.CheckEditor(
                        checks = checksState.value,
                        onChecksChange = { checksState.value = it },
                        totalRial = (amount.normalizeDigits().filter(Char::isDigit).toLongOrNull() ?: 0L) * 10L
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                AppButton(
                    text = "ثبت پرداخت",
                    onClick = {
                        val value = amount.normalizeDigits()
                            .filter(Char::isDigit).toLongOrNull() ?: 0L
                        if (value <= 0L) {
                            state.showToast("مبلغ پرداخت معتبر نیست.", ToastKind.Error)
                            return@AppButton
                        }
                        state.payServerInvoice(invoice.id, value, method, checksState.value)
                        state.closeSheet()
                    },
                    icon = DropIcons.Card,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "پرداخت یک عملیات مستقل (invoice.pay) است و در صف ارسال قرار می‌گیرد.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
            }
        } else {
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = "این فاکتور به‌طور کامل تسویه شده است.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.ok
                )
            }
        }
    }
}

@Composable
private fun InvoicePublicLinkCard(
    link: InvoicePublicLink?,
    loading: Boolean,
    onCheck: () -> Unit,
    onCreate: () -> Unit,
    onRegenerate: () -> Unit,
    onCopy: (String) -> Unit
) {
    val colors = LocalAppColors.current
    val expiryDate = link?.expiresAt?.let { Jalali.fromIso(it) }.orEmpty()
    var regenerateConfirmationVisible by remember(link?.url) { mutableStateOf(false) }
    var createConfirmationVisible by remember(link?.url) { mutableStateOf(false) }
    if (regenerateConfirmationVisible) {
        AlertDialog(
            onDismissRequest = { regenerateConfirmationVisible = false },
            title = { Text("لینک جدید ساخته شود؟") },
            text = {
                Text("لینک فعلی فوراً باطل می‌شود و مشتری دیگر نمی‌تواند از آن استفاده کند.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        regenerateConfirmationVisible = false
                        onRegenerate()
                    }
                ) { Text("بله، لینک جدید") }
            },
            dismissButton = {
                TextButton(onClick = { regenerateConfirmationVisible = false }) { Text("انصراف") }
            }
        )
    }
    if (createConfirmationVisible) {
        AlertDialog(
            onDismissRequest = { createConfirmationVisible = false },
            title = { Text("لینک عمومی ساخته شود؟") },
            text = {
                Text("این درخواست لینک تازه صادر می‌کند؛ در صورت وجود لینک فعال فعلی، آن لینک باطل می‌شود.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        createConfirmationVisible = false
                        onCreate()
                    }
                ) { Text("بله، ساخت لینک") }
            },
            dismissButton = {
                TextButton(onClick = { createConfirmationVisible = false }) { Text("انصراف") }
            }
        )
    }
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = colors.softBg,
        borderColor = colors.border2
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "لینک عمومی مشتری",
                style = MaterialTheme.typography.titleSmall,
                color = colors.text,
                modifier = Modifier.weight(1f)
            )
            InfoPill(
                text = when {
                    link == null -> "بدون لینک فعال"
                    expiryDate.isNotBlank() -> "اعتبار تا $expiryDate"
                    else -> "لینک فعال"
                },
                tint = if (link == null) colors.text3 else colors.link,
                background = colors.surface
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        if (link == null) {
            Text(
                text = "لینک فعال را بررسی کنید؛ برای ساخت لینک جدید تأیید شما لازم است.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.text2
            )
            Spacer(modifier = Modifier.height(10.dp))
            AppButton(
                text = if (loading) "در حال بررسی…" else "بررسی لینک موجود",
                onClick = onCheck,
                icon = DropIcons.Search,
                enabled = !loading,
                variant = com.hydro.salimvand.ui.components.AppButtonVariant.Soft,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            AppButton(
                text = if (loading) "در حال ساخت لینک…" else "ساخت لینک برای مشتری",
                onClick = { createConfirmationVisible = true },
                icon = DropIcons.Link,
                enabled = !loading,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Text(
                text = link.url,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.link,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppButton(
                    text = "کپی لینک",
                    onClick = { onCopy(link.url) },
                    icon = DropIcons.Copy,
                    enabled = !loading && link.isUsable(),
                    modifier = Modifier.weight(1f)
                )
                AppButton(
                    text = if (loading) "در حال بررسی…" else "بررسی لینک",
                    onClick = onCheck,
                    icon = DropIcons.Search,
                    enabled = !loading,
                    variant = com.hydro.salimvand.ui.components.AppButtonVariant.Soft,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            AppButton(
                text = if (loading) "در حال ساخت…" else "لینک جدید",
                onClick = { regenerateConfirmationVisible = true },
                icon = DropIcons.Refresh,
                enabled = !loading,
                variant = com.hydro.salimvand.ui.components.AppButtonVariant.Outline,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "بررسی، لینک ذخیره‌شده را بدون باطل‌کردن می‌خواند؛ لینک جدید لینک فعلی را باطل می‌کند.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3
            )
        }
    }
}

@Composable
private fun InvoiceTotalRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = LocalAppColors.current.text
) {
    val colors = LocalAppColors.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.text2,
            modifier = Modifier.weight(1f)
        )
        Text(text = value, style = MaterialTheme.typography.titleSmall, color = valueColor)
    }
}
