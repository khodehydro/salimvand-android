package com.hydro.salimvand.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.data.CartLine
import com.hydro.salimvand.data.PaymentMethod
import com.hydro.salimvand.data.Product
import com.hydro.salimvand.data.SyncStatus
import com.hydro.salimvand.state.AppSheetState
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.ui.components.AppButton
import com.hydro.salimvand.ui.components.AppCard
import com.hydro.salimvand.ui.components.AppSegmented
import com.hydro.salimvand.ui.components.AppTextField
import com.hydro.salimvand.ui.components.EmptyState
import com.hydro.salimvand.ui.components.IconTile
import com.hydro.salimvand.ui.components.InfoPill
import com.hydro.salimvand.ui.components.QuantityStepper
import com.hydro.salimvand.ui.components.ScreenHeading
import com.hydro.salimvand.ui.components.SquareIconButton
import com.hydro.salimvand.ui.components.SyncBadge
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion
import com.hydro.salimvand.util.fa
import com.hydro.salimvand.util.money
import com.hydro.salimvand.util.num

/** تب ۲: صدور فاکتور */
@Composable
fun InvoiceScreen(state: AppState) {
    val colors = LocalAppColors.current
    val paymentItems = remember {
        PaymentMethod.values().map { it to it.label }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(
            start = Dimens.ScreenPadding,
            end = Dimens.ScreenPadding,
            top = 16.dp,
            bottom = Dimens.BottomSafeSpace
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ScreenHeading(
                eyebrow = "فروش",
                title = "صدور فاکتور",
                subtitle = "ثبت سریع فروش از موجودی انبار"
            )
        }

        item {
            AnimatedVisibility(
                visible = state.draftNumber != null,
                enter = expandVertically(Motion.gooey()) + fadeIn(Motion.Fade),
                exit = shrinkVertically(Motion.gooey()) + fadeOut(Motion.Fade)
            ) {
                DraftBanner(
                    draftNumber = state.draftNumber,
                    officialNumber = state.officialNumber,
                    status = state.invoiceStatus
                )
            }
        }

        item {
            AppButton(
                text = "افزودن کالا به فاکتور",
                onClick = { state.openSheet(AppSheetState.ProductPicker) },
                icon = Icons.Outlined.Add,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (state.cart.isEmpty()) {
            item {
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    EmptyState(
                        icon = Icons.Outlined.ReceiptLong,
                        message = "هنوز کالایی به فاکتور اضافه نشده است.",
                        hint = "روی «افزودن کالا» بزنید و از لیست محصولات انتخاب کنید."
                    )
                }
            }
        } else {
            items(state.cart, key = { it.productId }) { line ->
                CartLineRow(
                    line = line,
                    product = state.productById(line.productId),
                    onQuantityChange = { state.setCartQuantity(line.productId, it) },
                    onRemove = { state.removeFromCart(line.productId) }
                )
            }

            item {
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        TotalRow(label = "تعداد اقلام", value = state.cartCount.num())
                        Spacer(modifier = Modifier.height(6.dp))
                        TotalRow(label = "جمع کل", value = "${state.cartTotal.money()} تومان")
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(colors.border)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "مبلغ نهایی",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.text2,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${state.cartTotal.money()} تومان",
                                style = MaterialTheme.typography.displaySmall,
                                color = colors.text
                            )
                        }
                    }
                }
            }
        }

        item {
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "مشتری",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.text2
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val customer = state.customer
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.brand800),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = customer?.name?.take(1) ?: "؟",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(9.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = customer?.name ?: "انتخاب نشده",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = customer?.phone?.ifEmpty { "بدون شماره" } ?: "با لمس این بخش انتخاب کنید",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.text3
                        )
                    }
                    AppButton(
                        text = "انتخاب",
                        onClick = { state.openSheet(AppSheetState.CustomerPicker) },
                        variant = com.hydro.salimvand.ui.components.AppButtonVariant.Soft,
                        icon = Icons.Outlined.Person
                    )
                }
                if (state.customer != null && (state.customer?.balance ?: 0L) > 0L) {
                    Spacer(modifier = Modifier.height(8.dp))
                    InfoPill(
                        text = "بدهکاری قبلی: ${(state.customer?.balance ?: 0L).money()} تومان",
                        tint = colors.warn,
                        background = colors.warnSoft
                    )
                }
            }
        }

        item {
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "روش پرداخت",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.text2
                )
                Spacer(modifier = Modifier.height(8.dp))
                AppSegmented(
                    items = paymentItems,
                    selected = state.paymentMethod,
                    onSelect = { state.paymentMethod = it },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                AppTextField(
                    value = state.invoiceNotes,
                    onValueChange = { state.invoiceNotes = it },
                    placeholder = "توضیحات فاکتور (اختیاری)",
                    maxLines = 3
                )
            }
        }

        item {
            val submitting = state.invoiceStatus == SyncStatus.PENDING ||
                state.invoiceStatus == SyncStatus.SENDING
            AppButton(
                text = if (submitting) "در حال ارسال…" else "ثبت فاکتور",
                onClick = { state.submitInvoice() },
                icon = Icons.Outlined.ReceiptLong,
                enabled = state.cart.isNotEmpty() && !submitting,
                modifier = Modifier.fillMaxWidth(),
                minHeight = 50.dp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "تا پیش از تأیید سرور، فاکتور فقط پیش‌نویس محلی است و شمارهٔ موقت دارد.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3
            )
        }

        // پرداخت فقط بعد از ثبت قطعی فاکتور در سرور مجاز است
        if (state.officialNumber != null) {
            item {
                PaymentCard(state = state)
            }
        }
    }
}

@Composable
private fun PaymentCard(state: AppState) {
    val colors = LocalAppColors.current
    val paid = state.paymentStatus == SyncStatus.APPLIED

    AppCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = if (paid) colors.okSoft else colors.surface2,
        borderColor = if (paid) colors.ok.copy(alpha = 0.35f) else colors.border
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(
                icon = Icons.Outlined.CreditCard,
                size = 38.dp,
                iconSize = 18.dp,
                tint = if (paid) colors.ok else colors.brand600,
                background = colors.surface
            )
            Spacer(modifier = Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "پرداخت فاکتور",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text
                )
                Text(
                    text = "شمارهٔ ${state.officialNumber.orEmpty().fa()} • روش: ${state.paymentMethod.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
            }
            if (state.paymentStatus != SyncStatus.NONE) {
                SyncBadge(status = state.paymentStatus)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "مبلغ قابل پرداخت",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.text2,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${state.lastInvoiceTotal.money()} تومان",
                style = MaterialTheme.typography.titleMedium,
                color = colors.text
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (paid) {
            InfoPill(
                text = "پرداخت با موفقیت ثبت شد",
                icon = Icons.Outlined.CheckCircle,
                tint = colors.ok,
                background = colors.surface
            )
        } else {
            val sending = state.paymentStatus == SyncStatus.PENDING ||
                state.paymentStatus == SyncStatus.SENDING
            AppButton(
                text = if (sending) "در حال ارسال…" else "ثبت پرداخت",
                onClick = { state.submitPayment() },
                icon = Icons.Outlined.CreditCard,
                enabled = !sending,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "پرداخت یک عملیات مستقل (invoice.pay) است و فقط بعد از موفقیت invoice.create ارسال می‌شود.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.text3
        )
    }
}

@Composable
private fun DraftBanner(draftNumber: String?, officialNumber: String?, status: SyncStatus) {
    val colors = LocalAppColors.current
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = colors.surface2,
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(
                icon = Icons.Outlined.ReceiptLong,
                size = 36.dp,
                iconSize = 18.dp,
                tint = colors.brand600,
                background = colors.infoSoft
            )
            Spacer(modifier = Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = officialNumber?.let { "شمارهٔ فاکتور: ${it.fa()}" }
                        ?: "پیش‌نویس: ${draftNumber.orEmpty().fa()}",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text
                )
                Text(
                    text = if (officialNumber != null) "در سرور ثبت شد" else "شمارهٔ رسمی بعد از تأیید سرور صادر می‌شود",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
            }
            SyncBadge(status = status)
        }
    }
}

@Composable
private fun CartLineRow(
    line: CartLine,
    product: Product?,
    onQuantityChange: (Int) -> Unit,
    onRemove: () -> Unit
) {
    val colors = LocalAppColors.current
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(
                icon = Icons.Outlined.ReceiptLong,
                size = 40.dp,
                iconSize = 18.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product?.name ?: "کالای حذف‌شده",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "قیمت واحد: ${line.unitPrice.money()} تومان",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
                Spacer(modifier = Modifier.height(6.dp))
                QuantityStepper(
                    value = line.quantity,
                    onValueChange = onQuantityChange,
                    min = 1,
                    max = product?.stock?.coerceAtLeast(1) ?: 99,
                    buttonSize = 30.dp
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = (line.unitPrice * line.quantity).money(),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text
                )
                Text(
                    text = "تومان",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
                Spacer(modifier = Modifier.height(6.dp))
                SquareIconButton(
                    icon = Icons.Outlined.DeleteOutline,
                    onClick = onRemove,
                    contentDescription = "حذف",
                    size = 30.dp,
                    tint = colors.danger,
                    background = colors.dangerSoft
                )
            }
        }
    }
}

@Composable
private fun TotalRow(label: String, value: String) {
    val colors = LocalAppColors.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.text2,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = colors.text
        )
    }
}
