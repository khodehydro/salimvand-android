package com.hydro.salimvand.ui.screens
import com.hydro.salimvand.ui.icons.DropIcons

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.data.CartLine
import com.hydro.salimvand.data.InvoiceDraftView
import com.hydro.salimvand.data.PaymentMethod
import com.hydro.salimvand.data.Product
import com.hydro.salimvand.data.ServerInvoice
import com.hydro.salimvand.data.SyncStatus
import com.hydro.salimvand.state.AppSheetState
import com.hydro.salimvand.state.ToastKind
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.state.AuthState
import com.hydro.salimvand.ui.components.AppButton
import com.hydro.salimvand.ui.components.AppButtonVariant
import com.hydro.salimvand.ui.components.AppCard
import com.hydro.salimvand.ui.components.AppDivider
import com.hydro.salimvand.ui.components.AppSearchField
import com.hydro.salimvand.ui.components.AppSegmented
import com.hydro.salimvand.ui.components.AppSwipeToDelete
import com.hydro.salimvand.ui.components.ViewAllPill
import com.hydro.salimvand.ui.components.AppTextField
import com.hydro.salimvand.ui.components.AmountDisplay
import com.hydro.salimvand.ui.components.NumericKeypad
import com.hydro.salimvand.ui.components.EmptyState
import com.hydro.salimvand.ui.components.IconTile
import com.hydro.salimvand.ui.components.InfoPill
import com.hydro.salimvand.ui.components.ProductImageThumbnail
import com.hydro.salimvand.ui.components.QuantityStepper
import com.hydro.salimvand.ui.components.SquareIconButton
import com.hydro.salimvand.ui.components.SyncBadge
import com.hydro.salimvand.ui.components.bouncyClick
import com.hydro.salimvand.ui.components.copyTextToClipboard
import com.hydro.salimvand.ui.components.webEnter
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion
import com.hydro.salimvand.util.dateFa
import com.hydro.salimvand.util.fa
import com.hydro.salimvand.util.moneyInputFa
import com.hydro.salimvand.util.moneyRial
import com.hydro.salimvand.util.normalizeDigits
import com.hydro.salimvand.util.num
import com.hydro.salimvand.util.rialToTomanText

/** زیرتب‌های صفحه فاکتور */
private enum class InvoicePage(val label: String) {
    CREATE("صدور فاکتور"),
    LIST("فاکتورها")
}

/** تب ۲: فاکتورها — با سگمنت بین «صدور» و «فهرست» جابجا می‌شویم */
@Composable
fun InvoiceScreen(state: AppState, listState: LazyListState) {
    var page by rememberSaveable { mutableStateOf(InvoicePage.CREATE) }
    // در فهرست فاکتورها، بک ابتدا به مرحلهٔ صدور برمی‌گردد؛ در مرحلهٔ صدور
    // handler ریشهٔ اپلیکیشن تاریخچهٔ تب قبلی را فعال می‌کند.
    BackHandler(enabled = page == InvoicePage.LIST && state.activeSheet == null) {
        page = InvoicePage.CREATE
    }
    val colors = LocalAppColors.current
    val invoiceListState = rememberLazyListState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        when (page) {
            // نوار جمع و ثبت مخصوص فاکتور بیرون از لیست می‌ماند تا مبلغ و اقدام
            // اصلی همیشه در دید باشد؛ بقیهٔ کنترل‌ها داخل اسکرول واحد هستند.
            InvoicePage.CREATE -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = Dimens.NavOverlayHeight)
                    .navigationBarsPadding()
            ) {
                InvoiceCreateContent(
                    state = state,
                    listState = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    page = page,
                    onPageChange = { page = it },
                    onViewAllInvoices = { page = InvoicePage.LIST }
                )
                InvoiceStickyBar(state = state)
            }
            InvoicePage.LIST -> InvoiceListContent(
                state = state,
                listState = invoiceListState,
                page = page,
                onPageChange = { page = it }
            )
        }
    }
}

/**
 * هدر فضای کاری فاکتور؛ به‌جای تیتر و کارت‌های پراکنده، یک مسیر روشن از
 * «صدور جدید» تا «فهرست» و خلاصهٔ وضعیت همان فاکتور نمایش می‌دهد.
 */
@Composable
private fun InvoiceScreenHeader(
    state: AppState,
    page: InvoicePage,
    onPageChange: (InvoicePage) -> Unit
) {
    val colors = LocalAppColors.current
    val creating = page == InvoicePage.CREATE
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "فروش / فاکتور",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = if (creating) "صدور فاکتور" else "فاکتورها",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.text
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (creating) {
                        if (state.cart.isEmpty()) "یک فاکتور تازه بسازید؛ مشتری و اقلام را مرحله‌به‌مرحله انتخاب کنید."
                        else "${state.cartCount.num()} قلم در سبد • ${state.cartTotal.moneyRial()} تومان"
                    } else {
                        "${state.serverInvoices.size.num()} فاکتور صادرشده • ${state.invoiceDrafts.size.num()} پیش‌نویس"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.text2
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            SquareIconButton(
                icon = DropIcons.Plus,
                onClick = {
                    state.startNewInvoice()
                    onPageChange(InvoicePage.CREATE)
                },
                contentDescription = "فاکتور جدید",
                size = 44.dp,
                iconSize = 21.dp,
                tint = colors.primaryFg,
                background = colors.primary
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        AppSegmented(
            items = InvoicePage.values().map { it to it.label },
            selected = page,
            onSelect = onPageChange,
            modifier = Modifier.fillMaxWidth(),
            minHeight = 40.dp
        )
        if (creating) {
            Spacer(modifier = Modifier.height(12.dp))
            InvoiceSummaryStrip(state = state)
        }
    }
}

/** سه عدد مهم فاکتور در یک نوار خلاصه، قبل از شروع فرم. */
@Composable
private fun InvoiceSummaryStrip(state: AppState) {
    val colors = LocalAppColors.current
    val status = when {
        state.officialNumber != null -> "ثبت‌شده"
        state.invoiceStatus == SyncStatus.PENDING || state.invoiceStatus == SyncStatus.SENDING -> "در انتظار ارسال"
        state.cart.isEmpty() -> "فاکتور تازه"
        else -> "پیش‌نویس"
    }
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        containerColor = colors.brand50,
        borderColor = colors.brand100,
        elevation = 0.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InvoiceMetric(
                label = "اقلام",
                value = state.cartCount.num(),
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(32.dp)
                    .background(colors.brand100)
            )
            InvoiceMetric(
                label = "مبلغ نهایی",
                value = "${state.cartTotal.moneyRial()} ت",
                modifier = Modifier.weight(1.35f),
                valueColor = colors.primary
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(32.dp)
                    .background(colors.brand100)
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (state.officialNumber != null) colors.ok else colors.brand700,
                    maxLines = 1
                )
                Text(
                    text = "وضعیت فاکتور",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun InvoiceMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = LocalAppColors.current.text
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LocalAppColors.current.text3,
            maxLines = 1
        )
    }
}

/** مراحل قابل‌فهم صدور؛ تکمیل هر مرحله از وضعیت واقعی سبد و مشتری می‌آید. */
@Composable
private fun InvoiceStepIndicator(state: AppState) {
    val colors = LocalAppColors.current
    val customerDone = state.customer != null
    val itemsDone = state.cart.isNotEmpty()
    val issued = state.officialNumber != null
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        InvoiceStep(
            number = 1,
            label = "مشتری",
            active = !customerDone,
            complete = customerDone,
            modifier = Modifier.weight(1f)
        )
        InvoiceStepConnector(complete = customerDone, modifier = Modifier.weight(0.35f))
        InvoiceStep(
            number = 2,
            label = "اقلام",
            active = customerDone && !itemsDone,
            complete = itemsDone,
            modifier = Modifier.weight(1f)
        )
        InvoiceStepConnector(complete = itemsDone, modifier = Modifier.weight(0.35f))
        InvoiceStep(
            number = 3,
            label = "بررسی و ثبت",
            active = itemsDone && !issued,
            complete = issued,
            modifier = Modifier.weight(1f)
        )
    }
    if (!customerDone || !itemsDone) {
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = when {
                !customerDone -> "با انتخاب مشتری شروع کنید."
                else -> "برای ادامه، حداقل یک کالا به فاکتور اضافه کنید."
            },
            style = MaterialTheme.typography.labelSmall,
            color = colors.text3
        )
    }
}

@Composable
private fun InvoiceStep(
    number: Int,
    label: String,
    active: Boolean,
    complete: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(
                    when {
                        complete -> colors.ok
                        active -> colors.primary
                        else -> colors.surface3
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (complete) {
                Icon(
                    imageVector = DropIcons.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            } else {
                Text(
                    text = number.fa(),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (active) Color.White else colors.text3
                )
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active || complete) colors.text2 else colors.text3,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun InvoiceStepConnector(complete: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(top = 14.dp, start = 4.dp, end = 4.dp)
            .height(2.dp)
            .background(if (complete) LocalAppColors.current.ok else LocalAppColors.current.surface3)
    )
}

/** کارت بخش استاندارد فرم؛ عنوان، راهنما و اقدام اختیاری در یک ردیف منظم. */
@Composable
private fun InvoiceSectionCard(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalAppColors.current
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        containerColor = colors.surface,
        borderColor = colors.border,
        elevation = 0.dp,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconTile(
                icon = icon,
                size = 38.dp,
                iconSize = 19.dp,
                tint = colors.primary,
                background = colors.softBg
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.text3
                    )
                }
            }
            if (action != null) {
                Spacer(modifier = Modifier.width(8.dp))
                action()
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        content()
    }
}

/** محتوای تب صدور فاکتور جدید */
@Composable
private fun InvoiceCreateContent(
    state: AppState,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    page: InvoicePage,
    onPageChange: (InvoicePage) -> Unit,
    /** «همهٔ فاکتورها» روی سکشن پیش‌نویس‌ها → سوییچ به تب فهرست */
    onViewAllInvoices: () -> Unit = {}
) {
    val invoiceLocked = state.invoiceLocked

    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(
            start = Dimens.ScreenPadding,
            end = Dimens.ScreenPadding,
            top = 16.dp,
            bottom = 20.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            InvoiceScreenHeader(
                state = state,
                page = page,
                onPageChange = onPageChange
            )
        }
        item { InvoiceStepIndicator(state = state) }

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

        if (state.authState == AuthState.LOGGED_IN && !state.invoiceOptionsLoaded) {
            item {
                InvoiceSectionCard(
                    title = "راه‌اندازی فاکتور",
                    subtitle = if (state.invoiceOptionsLoading) {
                        "در حال دریافت گزینه‌های فاکتور از سرور…"
                    } else {
                        "گزینه‌های فاکتور دریافت نشد؛ برای فعال شدن فرم دوباره تلاش کنید."
                    },
                    icon = DropIcons.Warning
                ) {
                    AppButton(
                        text = "تلاش مجدد",
                        onClick = { state.fetchInvoiceOptions() },
                        enabled = !state.invoiceOptionsLoading,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // مشتری اولین مرحله است؛ آدرس تحویل همان‌جا و در همان کارت قرار می‌گیرد.
        item { CustomerSelectionCard(state = state) }

        state.customer?.let { customer ->
            val debt = state.customerDebt(customer)
            val unpaidCount = state.customerUnpaidCount(customer)
            if (debt > 0L) {
                item {
                    CustomerDebtBanner(
                        customerName = customer.name.ifBlank { "این مشتری" },
                        debtRial = debt,
                        unpaidCount = unpaidCount
                    )
                }
            }
        }

        if (state.authState == AuthState.LOGGED_IN) {
            item { QuickScanBar(state = state, locked = invoiceLocked) }
        }

        item { InvoiceProductsSection(state = state, locked = invoiceLocked) }
        item { InvoiceReviewSection(state = state, locked = invoiceLocked) }

        // پرداخت فقط بعد از ثبت قطعی سرور نشان داده می‌شود.
        if (state.officialNumber != null) {
            item { PaymentCard(state = state) }
        }

        if (state.authState == AuthState.LOGGED_IN) {
            item { DraftsSection(state = state, onViewAll = onViewAllInvoices) }
        }

        if (state.authState == AuthState.LOGGED_IN) {
            item {
                val debtors = state.debtorsList().take(5)
                if (debtors.isNotEmpty()) {
                    TopDebtorsCard(debtors = debtors, onPick = { c -> state.selectCustomer(c) })
                }
            }
        }
    }
}

/** بخش اقلام: سه راه ورودی در یک کارت و سپس سبد منظم. */
@Composable
private fun InvoiceProductsSection(state: AppState, locked: Boolean) {
    val colors = LocalAppColors.current
    InvoiceSectionCard(
        title = "اقلام فاکتور",
        subtitle = if (state.cart.isEmpty()) "هنوز کالایی اضافه نشده" else "${state.cartCount.num()} قلم در سبد",
        icon = DropIcons.Basket,
        action = {
            InfoPill(
                text = "${state.cart.size.num()} ردیف",
                tint = colors.softFg,
                background = colors.softBg
            )
        }
    ) {
        AppButton(
            text = "افزودن کالا به فاکتور",
            onClick = { state.openSheet(AppSheetState.ProductPicker) },
            icon = DropIcons.Plus,
            enabled = !locked,
            modifier = Modifier.fillMaxWidth(),
            minHeight = 46.dp
        )
        Spacer(modifier = Modifier.height(9.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppButton(
                text = "افزودن صوتی",
                onClick = { state.openSheet(AppSheetState.VoiceOrder) },
                icon = DropIcons.Mic,
                variant = AppButtonVariant.Soft,
                enabled = !locked,
                modifier = Modifier.weight(1f)
            )
            AppButton(
                text = "اسکن بارکد",
                onClick = { state.startBarcodeScan(AppState.BarcodeScanMode.CART) },
                icon = DropIcons.Scan,
                variant = AppButtonVariant.Soft,
                enabled = !locked,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        if (state.cart.isEmpty()) {
            EmptyState(
                entranceKey = "invoice:cart-empty",
                icon = DropIcons.Basket,
                message = "سبد فاکتور خالی است.",
                hint = "با یکی از سه روش بالا، اولین کالا را اضافه کنید."
            )
        } else {
            state.cart.forEachIndexed { index, line ->
                val saleItem = state.productById(line.productId)
                val thumbnailProduct = saleItem?.let { item ->
                    state.products.firstOrNull { it.itemId == item.itemId }
                } ?: saleItem
                CartLineRow(
                    line = line,
                    product = saleItem,
                    thumbnailProduct = thumbnailProduct,
                    locked = locked,
                    onQuantityChange = { state.setCartQuantity(line.productId, it) },
                    onRemove = { state.removeFromCart(line.productId) }
                )
                if (index < state.cart.lastIndex) {
                    Spacer(modifier = Modifier.height(9.dp))
                    AppDivider(color = colors.border)
                    Spacer(modifier = Modifier.height(9.dp))
                }
            }
        }
        if (state.invoiceOptionsLoaded &&
            (state.storeAddress.isNotBlank() || state.storePhone.isNotBlank())
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = listOf(state.storeAddress, state.storePhone)
                    .filter { it.isNotBlank() }.joinToString(" • "),
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3
            )
        }
    }
}

/** تخفیف، توضیحات و جمع‌بندی در یک مرحلهٔ واحد قبل از ثبت. */
@Composable
private fun InvoiceReviewSection(state: AppState, locked: Boolean) {
    val colors = LocalAppColors.current
    InvoiceSectionCard(
        title = "بررسی و ثبت",
        subtitle = "تخفیف، توضیحات و مبلغ نهایی فاکتور",
        icon = DropIcons.History
    ) {
        DiscountCard(state = state, locked = locked)
        Spacer(modifier = Modifier.height(14.dp))
        AppTextField(
            value = state.invoiceNotes,
            onValueChange = { state.invoiceNotes = it },
            label = "توضیحات فاکتور (اختیاری)",
            placeholder = "مثلاً توضیحات تحویل یا شرایط فروش",
            maxLines = 3,
            singleLine = false
        )
        Spacer(modifier = Modifier.height(14.dp))
        if (state.cart.isNotEmpty()) {
            InvoiceTotalsCard(state = state)
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "تا پیش از تأیید سرور، فاکتور فقط پیش‌نویس محلی است و شمارهٔ موقت دارد.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3
            )
        } else {
            Text(
                text = "برای مشاهدهٔ جمع‌بندی و مبلغ نهایی، حداقل یک کالا اضافه کنید.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3
            )
        }
    }
}

/**
 * نوار چسبان پایین صفحهٔ فاکتور؛ یک کارت شناور با مبلغ و اقدام اصلی، نه یک
 * نوار پراکنده که با لیست و داک تداخل بصری داشته باشد.
 */
@Composable
private fun InvoiceStickyBar(state: AppState) {
    val colors = LocalAppColors.current
    val issued = state.officialNumber != null
    val submitting = state.invoiceStatus == SyncStatus.PENDING ||
        state.invoiceStatus == SyncStatus.SENDING
    val optionsReady = state.authState != AuthState.LOGGED_IN || state.invoiceOptionsLoaded

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        androidx.compose.material3.Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = colors.surface,
            contentColor = colors.text,
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
            shadowElevation = 5.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (issued) {
                    val remaining = state.currentInvoiceRemaining
                    val settled = remaining <= 0L
                    val invoiceId = state.lastInvoiceServerId
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(Dimens.RadiusControl))
                            .clickable(enabled = invoiceId != null) {
                                invoiceId?.let { state.openSheet(AppSheetState.InvoiceDetail(it)) }
                            }
                    ) {
                        Text(
                            text = when {
                                settled -> "مبلغ فاکتور"
                                invoiceId != null -> "ماندهٔ قابل پرداخت"
                                else -> "ماندهٔ فاکتور"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.text3
                        )
                        StickyAmountText(
                            amount = if (settled) state.currentInvoiceTotal else remaining,
                            color = if (settled) colors.ok else colors.text
                        )
                    }
                    AppButton(
                        text = "فاکتور جدید",
                        onClick = { state.startNewInvoice() },
                        icon = DropIcons.Plus,
                        variant = AppButtonVariant.Outline,
                        minHeight = 46.dp
                    )
                } else {
                    Column(modifier = Modifier.weight(1f)) {
                        val hasDiscount = state.cartDiscountRial > 0L
                        Text(
                            text = when {
                                state.cart.isEmpty() -> "هنوز کالایی انتخاب نشده"
                                hasDiscount -> "مبلغ نهایی پس از تخفیف"
                                else -> "مبلغ نهایی فاکتور"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.text3
                        )
                        StickyAmountText(
                            amount = state.cartTotal,
                            color = if (state.cart.isEmpty()) colors.text3 else colors.primary
                        )
                        Text(
                            text = if (hasDiscount) {
                                "${state.cartCount.num()} قلم • تخفیف ${state.cartDiscountRial.moneyRial()} تومان"
                            } else {
                                "${state.cartCount.num()} قلم در سبد"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.text3,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    AppButton(
                        text = if (submitting) "در حال ارسال…" else "ثبت فاکتور",
                        onClick = { state.submitInvoice() },
                        icon = DropIcons.Send,
                        enabled = state.cart.isNotEmpty() && !submitting && optionsReady,
                        minHeight = 46.dp
                    )
                }
            }
        }
    }
}

/** مبلغ نوار چسبان: عدد درشت + واحد کوچک، همیشه یک‌خطی */
@Composable
private fun StickyAmountText(amount: Long, color: Color) {
    val colors = LocalAppColors.current
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = amount.moneyRial(),
            style = MaterialTheme.typography.headlineSmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "تومان",
            style = MaterialTheme.typography.labelSmall,
            color = colors.text3,
            modifier = Modifier.padding(bottom = 5.dp)
        )
    }
}

/** کارت انتخاب مشتری و آدرس تحویل؛ تنها یک اقدام اصلی در هدر کارت. */
@Composable
private fun CustomerSelectionCard(state: AppState) {
    val colors = LocalAppColors.current
    val customer = state.customer
    InvoiceSectionCard(
        title = "مشتری فاکتور",
        subtitle = if (customer == null) "برای ثبت فاکتور یک مشتری انتخاب کنید" else "مشخصات و آدرس تحویل این فاکتور",
        icon = DropIcons.User,
        action = {
            AppButton(
                text = if (customer == null) "انتخاب" else "تغییر",
                onClick = { state.openSheet(AppSheetState.CustomerPicker) },
                variant = AppButtonVariant.Soft,
                icon = if (customer == null) DropIcons.UserPlus else DropIcons.Edit,
                minHeight = 36.dp
            )
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (customer == null) colors.surface3 else colors.primary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = customer?.name?.take(1) ?: "؟",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (customer == null) colors.text3 else Color.White
                )
            }
            Spacer(modifier = Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = customer?.name ?: "مشتری انتخاب نشده",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (customer == null) colors.text3 else colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                val sub = when {
                    customer == null -> "با لمس «انتخاب» از لیست مشتریان"
                    customer.phone.isNotBlank() && customer.address.isNotBlank() ->
                        "${customer.phone.fa()} • ${customer.address}"
                    customer.phone.isNotBlank() -> customer.phone.fa()
                    customer.address.isNotBlank() -> customer.address
                    else -> "بدون شماره و آدرس"
                }
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (customer != null && (customer.balance ?: 0L) > 0L) {
            Spacer(modifier = Modifier.height(10.dp))
            InfoPill(
                text = "بدهکاری قبلی: ${customer.balance.moneyRial()} تومان",
                tint = colors.warn,
                background = colors.warnSoft
            )
        }
        Spacer(modifier = Modifier.height(13.dp))
        AppTextField(
            value = state.customerAddress,
            onValueChange = { state.customerAddress = it },
            label = "آدرس تحویل (اختیاری)",
            placeholder = "آدرس یا نشانی تحویل کالا",
            maxLines = 3,
            singleLine = false
        )
        if (customer != null) {
            Spacer(modifier = Modifier.height(7.dp))
            Text(
                text = "این آدرس فقط روی همین فاکتور ذخیره می‌شود؛ برای تغییر پروفایل مشتری از لیست مشتریان اقدام کنید.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3
            )
        }
    }
}

/** محتوای تب فهرست فاکتورهای صادرشده */
@Composable
private fun InvoiceListContent(
    state: AppState,
    listState: androidx.compose.foundation.lazy.LazyListState,
    page: InvoicePage,
    onPageChange: (InvoicePage) -> Unit
) {
    val colors = LocalAppColors.current
    var invoiceSearchQuery by rememberSaveable { mutableStateOf("") }
    val normalizedQuery = invoiceSearchQuery.trim().normalizeDigits()
    val matchingInvoices = state.serverInvoices.filter { invoice ->
        invoice.matchesIssuedInvoiceSearch(normalizedQuery)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Dimens.ScreenPadding,
            end = Dimens.ScreenPadding,
            top = 16.dp,
            bottom = Dimens.BottomSafeSpace
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            InvoiceScreenHeader(
                state = state,
                page = page,
                onPageChange = onPageChange
            )
        }

        item {
            InvoiceSectionCard(
                title = "فاکتورهای صادرشده",
                subtitle = when {
                    state.serverInvoices.isEmpty() -> "از سرور دریافت می‌شود"
                    normalizedQuery.isNotBlank() ->
                        "${matchingInvoices.size.num()} از ${state.serverInvoices.size.num()} فاکتور"
                    else -> "${state.serverInvoices.size.num()} فاکتور"
                },
                icon = DropIcons.History,
                action = {
                    SquareIconButton(
                        icon = DropIcons.Refresh,
                        onClick = { state.refreshInvoices() },
                        contentDescription = "به‌روزرسانی فاکتورها",
                        size = 36.dp,
                        tint = colors.text2,
                        background = colors.surface3
                    )
                }
            ) {
                AppSearchField(
                    value = invoiceSearchQuery,
                    onValueChange = { invoiceSearchQuery = it },
                    placeholder = "شماره فاکتور، نام مشتری یا شماره مشتری",
                    leadingIcon = DropIcons.Search,
                    trailing = if (invoiceSearchQuery.isNotBlank()) {
                        {
                            SquareIconButton(
                                icon = DropIcons.Close,
                                onClick = { invoiceSearchQuery = "" },
                                contentDescription = "پاک کردن جست‌وجو",
                                size = 30.dp,
                                iconSize = 15.dp,
                                tint = colors.text3,
                                background = colors.surface3
                            )
                        }
                    } else null
                )
            }
        }

        if (state.invoicesLoading && state.serverInvoices.isEmpty()) {
            item {
                Text(
                    text = "در حال دریافت فاکتورها از سرور…",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.text3
                )
            }
        } else if (state.serverInvoices.isEmpty()) {
            item {
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    EmptyState(
                        entranceKey = "invoice:server-empty",
                        icon = DropIcons.History,
                        message = "فاکتوری از سرور دریافت نشده است.",
                        hint = "با دکمهٔ به‌روزرسانی، فهرست را از سرور بگیرید."
                    )
                }
            }
        } else if (matchingInvoices.isEmpty()) {
            item {
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    EmptyState(
                        entranceKey = "invoice:no-results",
                        icon = DropIcons.Search,
                        message = "فاکتوری با این مشخصات پیدا نشد.",
                        hint = "شماره فاکتور، نام مشتری یا شماره مشتری را بررسی کنید."
                    )
                }
            }
        } else {
            items(matchingInvoices, key = { it.id }) { invoice ->
                IssuedInvoiceRow(
                    state = state,
                    invoice = invoice,
                    onClick = { state.openInvoiceDetail(invoice.id) }
                )
            }
        }
    }
}

// ------------------------------------------------------------------ کامپوننت‌های مشترک

@Composable
private fun PaymentCard(state: AppState) {
    val colors = LocalAppColors.current
    val invoiceKey = state.lastInvoiceServerId ?: state.officialNumber.orEmpty()
    val total = state.currentInvoiceTotal
    val paidAmount = state.currentInvoicePaidAmount
    val remaining = state.currentInvoiceRemaining
    val settled = remaining <= 0L
    val paymentItems = remember { PaymentMethod.values().map { it to it.label } }
    var amountText by remember(invoiceKey, remaining) {
        mutableStateOf(remaining.rialToTomanText().toString().moneyInputFa())
    }
    val amountToman = amountText.normalizeDigits().filter(Char::isDigit).toLongOrNull() ?: 0L
    val amountRial = amountToman * 10L
    val checksState = com.hydro.salimvand.ui.components.rememberCheckList(invoiceKey, remaining)
    val sending = state.paymentStatus == SyncStatus.PENDING ||
        state.paymentStatus == SyncStatus.SENDING

    InvoiceSectionCard(
        title = "پرداخت فاکتور",
        subtitle = "شمارهٔ ${state.officialNumber.orEmpty().fa()}",
        icon = DropIcons.Card,
        action = {
            if (state.paymentStatus != SyncStatus.NONE) {
                SyncBadge(status = state.paymentStatus)
            }
        }
    ) {
        AmountDisplay(
            amount = if (settled) "۰" else amountText,
            showCursor = !settled
        )
        Spacer(modifier = Modifier.height(12.dp))
        PaymentSummaryRow(label = "مبلغ نهایی فاکتور", value = "${total.moneyRial()} تومان")
        Spacer(modifier = Modifier.height(6.dp))
        PaymentSummaryRow(label = "پرداخت‌شده", value = "${paidAmount.moneyRial()} تومان")
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "ماندهٔ فاکتور",
                style = MaterialTheme.typography.titleSmall,
                color = colors.text2,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${remaining.moneyRial()} تومان",
                style = MaterialTheme.typography.titleMedium,
                color = if (settled) colors.ok else colors.danger
            )
        }

        if (settled) {
            Spacer(modifier = Modifier.height(12.dp))
            InfoPill(
                text = "فاکتور به‌طور کامل تسویه شد",
                icon = DropIcons.CheckCircle,
                tint = colors.ok,
                background = colors.surface
            )
        } else {
            Spacer(modifier = Modifier.height(12.dp))
            AppTextField(
                value = amountText,
                onValueChange = { amountText = it.moneyInputFa() },
                label = "مبلغ این پرداخت (تومان)",
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
            )
            Spacer(modifier = Modifier.height(8.dp))
            AppSegmented(
                items = paymentItems,
                selected = state.paymentMethod,
                onSelect = { state.paymentMethod = it },
                modifier = Modifier.fillMaxWidth()
            )
            if (state.paymentMethod == PaymentMethod.CREDIT) {
                Spacer(modifier = Modifier.height(10.dp))
                com.hydro.salimvand.ui.components.CheckEditor(
                    checks = checksState.value,
                    onChecksChange = { checksState.value = it },
                    totalRial = amountRial
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            NumericKeypad(
                onKey = { key ->
                    if (sending) return@NumericKeypad
                    val next = when (key) {
                        "⌫" -> amountText.dropLast(1)
                        "C" -> ""
                        else -> amountText + key
                    }
                    amountText = next.normalizeDigits()
                        .filter(Char::isDigit)
                        .take(9)
                        .moneyInputFa()
                }
            )
            Spacer(modifier = Modifier.height(12.dp))
            AppButton(
                text = if (sending) "در حال ارسال…" else "ثبت این پرداخت",
                onClick = { state.submitPayment(amountToman, state.paymentMethod, checksState.value) },
                icon = DropIcons.Card,
                enabled = !sending && amountToman > 0L,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(7.dp))
            Text(
                text = "برای پرداخت ترکیبی، هر بخش را با روش خودش ثبت کنید. اگر مبلغی کمتر از مانده ثبت شود، باقی‌مانده بدهی فاکتور می‌ماند.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3
            )
        }
    }
}

@Composable
private fun PaymentSummaryRow(label: String, value: String) {
    val colors = LocalAppColors.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.text2,
            modifier = Modifier.weight(1f)
        )
        Text(text = value, style = MaterialTheme.typography.titleSmall, color = colors.text)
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
                icon = DropIcons.History,
                size = 36.dp,
                iconSize = 18.dp,
                tint = colors.brand300,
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
                    text = if (officialNumber != null) "در سرور ثبت شد"
                    else "شمارهٔ رسمی بعد از تأیید سرور صادر می‌شود",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
            }
            SyncBadge(status = status)
        }
    }
}

/** یک ردیف سبد بدون کارت تو در تو؛ جداسازی با divider بخش اقلام انجام می‌شود. */
@Composable
private fun CartLineRow(
    line: CartLine,
    product: Product?,
    thumbnailProduct: Product?,
    locked: Boolean,
    onQuantityChange: (Int) -> Unit,
    onRemove: () -> Unit
) {
    val colors = LocalAppColors.current
    AppSwipeToDelete(onAction = onRemove, modifier = Modifier.fillMaxWidth(), enabled = !locked) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (thumbnailProduct != null) {
                ProductImageThumbnail(
                    product = thumbnailProduct,
                    size = 52.dp,
                    fallbackIcon = DropIcons.History
                )
            } else {
                IconTile(icon = DropIcons.History, size = 52.dp, iconSize = 22.dp)
            }
            Spacer(modifier = Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product?.name ?: "کالای حذف‌شده",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "قیمت واحد: ${line.unitPrice.moneyRial()} تومان",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (locked) {
                    InfoPill(
                        text = "تعداد: ${line.quantity.num()}",
                        tint = colors.text2,
                        background = colors.surface3
                    )
                } else {
                    QuantityStepper(
                        value = line.quantity,
                        onValueChange = onQuantityChange,
                        min = 1,
                        max = product?.stock?.coerceAtLeast(1) ?: 99,
                        buttonSize = 30.dp
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = (line.unitPrice * line.quantity).moneyRial(),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "تومان",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
                if (!locked) {
                    Spacer(modifier = Modifier.height(7.dp))
                    SquareIconButton(
                        icon = DropIcons.Trash,
                        onClick = onRemove,
                        contentDescription = "حذف ${product?.name ?: "کالا"}",
                        size = 32.dp,
                        iconSize = 16.dp,
                        tint = colors.danger,
                        background = colors.dangerSoft
                    )
                }
            }
        }
    }
}

@Composable
private fun DraftsSection(state: AppState, onViewAll: () -> Unit) {
    val colors = LocalAppColors.current
    val drafts = state.invoiceDrafts
    InvoiceSectionCard(
        title = "پیش‌نویس‌ها",
        subtitle = if (drafts.isEmpty()) "پیش‌نویسی ثبت نشده" else "${drafts.size.num()} فاکتور در انتظار ادامه",
        icon = DropIcons.Edit,
        action = { ViewAllPill(text = "همهٔ فاکتورها", onClick = onViewAll) }
    ) {
        if (drafts.isEmpty()) {
            EmptyState(
                entranceKey = "invoice:drafts-empty",
                icon = DropIcons.Edit,
                message = "پیش‌نویسی وجود ندارد.",
                hint = "فاکتورهای ثبت‌شدهٔ آفلاین اینجا می‌مانند تا به سرور برسند."
            )
        } else {
            drafts.forEachIndexed { index, draft ->
                DraftRow(
                    draft = draft,
                    onResume = { state.resumeDraft(draft.id) },
                    onDelete = { state.deleteDraft(draft.id) }
                )
                if (index < drafts.lastIndex) {
                    Spacer(modifier = Modifier.height(9.dp))
                    AppDivider(color = colors.border)
                    Spacer(modifier = Modifier.height(9.dp))
                }
            }
        }
    }
}

@Composable
private fun DraftRow(
    draft: InvoiceDraftView,
    onResume: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalAppColors.current
    val canEdit = draft.status != SyncStatus.PENDING && draft.status != SyncStatus.SENDING
    AppSwipeToDelete(onAction = onDelete, modifier = Modifier.fillMaxWidth(), enabled = canEdit) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = draft.officialNumber?.let { "فاکتور ${it.fa()}" }
                            ?: "پیش‌نویس ${draft.localNumber.fa()}",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${draft.customerName} • ${draft.itemCount.num()} قلم • ${draft.total.moneyRial()} تومان",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.text3,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                SyncBadge(status = draft.status)
            }
            if (canEdit) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppButton(
                        text = "ادامه و اصلاح",
                        onClick = onResume,
                        variant = AppButtonVariant.Soft,
                        modifier = Modifier.weight(1f)
                    )
                    SquareIconButton(
                        icon = DropIcons.Trash,
                        onClick = onDelete,
                        contentDescription = "حذف پیش‌نویس",
                        size = 40.dp,
                        tint = colors.danger,
                        background = colors.dangerSoft
                    )
                }
            }
        }
    }
}

@Composable
private fun IssuedInvoiceRow(state: AppState, invoice: ServerInvoice, onClick: () -> Unit) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val publicLink = state.publicInvoiceLink(invoice.id)
    val linkLoading = state.isInvoicePublicLinkLoading(invoice.id)
    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .webEnter(
                entranceKey = "invoice:issued:${invoice.id}",
                durationMillis = Motion.SlideMillis,
                fromX = Motion.SlideOffset.dp
            )
            .bouncyClick(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        containerColor = colors.surface,
        borderColor = colors.border,
        elevation = 0.dp
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(
                icon = DropIcons.History,
                size = 38.dp,
                iconSize = 17.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "فاکتور ${invoice.number.fa()}",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${invoice.customerName.ifBlank { "بدون مشتری" }} • ${invoice.createdAt.dateFa()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = invoice.netTotal.moneyRial(),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text
                )
                InfoPill(
                    text = when {
                        invoice.isPaid -> "تسویه شده"
                        invoice.paidAmount > 0L -> "مانده ${invoice.remaining.moneyRial()}"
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
                if (invoice.hasReturns) {
                    Spacer(modifier = Modifier.height(3.dp))
                    InfoPill(
                        text = "مرجوعی ${invoice.returnedTotal.moneyRial()}",
                        tint = colors.warn,
                        background = colors.warnSoft
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        if (publicLink == null) {
            AppButton(
                text = if (linkLoading) "در حال دریافت لینک مشتری…" else "دریافت و کپی لینک مشتری",
                onClick = {
                    state.loadInvoicePublicLink(
                        invoiceId = invoice.id,
                        onUnavailable = { state.openInvoiceDetail(invoice.id) },
                        onReady = { link ->
                            copyTextToClipboard(context, "لینک فاکتور ${invoice.number}", link.url)
                            state.showToast("لینک فاکتور کپی شد.", ToastKind.Success)
                        }
                    )
                },
                icon = DropIcons.Link,
                enabled = !linkLoading,
                variant = AppButtonVariant.Soft,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = DropIcons.Link,
                    contentDescription = null,
                    tint = colors.link,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = publicLink.url,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.link,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                SquareIconButton(
                    icon = DropIcons.Refresh,
                    onClick = { state.loadInvoicePublicLink(invoice.id) },
                    contentDescription = "بررسی لینک فاکتور",
                    enabled = !linkLoading,
                    size = 34.dp,
                    iconSize = 16.dp,
                    tint = colors.text2,
                    background = colors.surface3
                )
                Spacer(modifier = Modifier.width(6.dp))
                SquareIconButton(
                    icon = DropIcons.Copy,
                    onClick = {
                        if (state.publicInvoiceLink(invoice.id)?.url == publicLink.url) {
                            copyTextToClipboard(context, "لینک فاکتور ${invoice.number}", publicLink.url)
                            state.showToast("لینک فاکتور کپی شد.", ToastKind.Success)
                        } else {
                            state.showToast(
                                "لینک فاکتور منقضی یا نامعتبر است؛ ابتدا آن را بررسی کنید.",
                                ToastKind.Error
                            )
                        }
                    },
                    contentDescription = "کپی لینک فاکتور",
                    enabled = !linkLoading,
                    size = 34.dp,
                    iconSize = 16.dp,
                    tint = colors.link,
                    background = colors.softBg
                )
            }
        }
        if (state.canReturnInvoices) {
            Spacer(modifier = Modifier.height(5.dp))
            AppButton(
                text = "ثبت مرجوعی کالا",
                onClick = { state.openInvoiceReturn(invoice.id) },
                icon = DropIcons.History,
                variant = AppButtonVariant.Soft,
                enabled = !invoice.status.equals("voided", ignoreCase = true) &&
                    invoice.items.any { it.returnableQuantity > 0 },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * نوار «بارکدخوان رومیزی»: یک تاگل کوچک + یک فیلد که هنگام فعال‌سازی فوکوس
 * می‌گیرد و بارکدخوان بلوتوث/HID مستقیم در آن می‌نویسد. با هر Enter یک `submitBarcode`
 * صدا زده می‌شود و فیلد پاک می‌گردد، درست مثل صندوق فروشگاهی.
 */
@Composable
private fun QuickScanBar(state: AppState, locked: Boolean) {
    val colors = LocalAppColors.current
    val focusRequester = remember { FocusRequester() }
    var code by remember { mutableStateOf("") }

    // وقتی حالت روشن می‌شود خودکار focus بگیرد؛ در حالت قفل (ارسال فاکتور)
    // فیلد بسته شود تا به اسکن تصادفی واکنش نشان ندهد.
    androidx.compose.runtime.LaunchedEffect(state.quickScanMode, locked) {
        if (state.quickScanMode && !locked) {
            kotlinx.coroutines.delay(150)
            focusRequester.requestFocus()
        }
    }

    AppCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = if (state.quickScanMode) colors.softBg else colors.surface,
        borderColor = if (state.quickScanMode) colors.brand400 else colors.border,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = 12.dp, vertical = 10.dp
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // تاگل فعال/غیرفعال
            androidx.compose.material3.Surface(
                onClick = { state.quickScanMode = !state.quickScanMode },
                shape = RoundedCornerShape(Dimens.RadiusPill),
                color = if (state.quickScanMode) colors.brand300 else colors.surface2,
                contentColor = if (state.quickScanMode) colors.brand950 else colors.text3,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (state.quickScanMode) colors.brand300 else colors.border
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = DropIcons.Scan,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (state.quickScanMode) "بارکدخوان: روشن" else "بارکدخوان رومیزی",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            if (state.quickScanMode) {
                // فیلد تایپ — فشرده و بدون label، با onDone برای Enter بارکدخوان
                Box(modifier = Modifier.weight(1f)) {
                    AppSearchField(
                        value = code,
                        onValueChange = { code = it },
                        placeholder = if (locked) "در حال ارسال فاکتور…" else "اسکن کنید…",
                        leadingIcon = DropIcons.Search,
                        enabled = !locked,
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                        onDone = {
                            val raw = code.trim()
                            if (raw.isNotBlank()) {
                                code = ""
                                state.submitBarcode(raw)
                            }
                        }
                    )
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "برای اسکن پیاپی با بارکدخوان روشن کنید",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
            }
        }
        if (state.quickScanMode) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "هر اسکن مستقیم به سبد افزوده می‌شود و تعداد همان قلم یکی زیاد می‌گردد.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3
            )
        }
    }
}

/** هشدار بدهی مشتری — درست زیر کارت انتخاب مشتری نشان داده می‌شود */
@Composable
private fun CustomerDebtBanner(
    customerName: String,
    debtRial: Long,
    unpaidCount: Int
) {
    val colors = LocalAppColors.current
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = colors.dangerSoft,
        borderColor = colors.danger
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = DropIcons.Warning,
                contentDescription = null,
                tint = colors.danger,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = buildString {
                        append(customerName)
                        append(" مانده حساب دارد")
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.danger
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(unpaidCount.num())
                        append(" فاکتور پرداخت‌نشده • مجموع بدهی ")
                        append(debtRial.moneyRial())
                        append(" تومان")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.text
                )
            }
        }
    }
}

/** پنج بدهکار بزرگ در یک کارت فشرده برای دسترسی سریع به مشتری. */
@Composable
private fun TopDebtorsCard(
    debtors: List<Pair<com.hydro.salimvand.data.Customer, Long>>,
    onPick: (com.hydro.salimvand.data.Customer) -> Unit
) {
    val colors = LocalAppColors.current
    InvoiceSectionCard(
        title = "بدهکاران برتر",
        subtitle = "برای یادآوری بدهی، مشتری را انتخاب کنید",
        icon = DropIcons.Warning
    ) {
        debtors.forEachIndexed { index, (customer, debt) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.RadiusControl))
                    .bouncyClick(scale = 0.97f) { onPick(customer) }
                    .padding(vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(25.dp)
                        .clip(CircleShape)
                        .background(colors.dangerSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = (index + 1).fa(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.danger
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = customer.name.ifBlank { "بدون نام" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (customer.phone.isNotBlank()) {
                        Text(
                            text = customer.phone.fa(),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.text3
                        )
                    }
                }
                Text(
                    text = "${debt.moneyRial()} ت",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.danger
                )
            }
            if (index < debtors.lastIndex) {
                AppDivider(color = colors.border)
            }
        }
    }
}

@Composable
private fun DiscountCard(state: AppState, locked: Boolean) {
    val colors = LocalAppColors.current
    if (state.cart.isEmpty()) return
    var percentText by remember(state.invoiceDiscountPercent) {
        mutableStateOf(
            if (state.invoiceDiscountPercent > 0) state.invoiceDiscountPercent.toString() else ""
        )
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "تخفیف کل فاکتور",
                style = MaterialTheme.typography.labelMedium,
                color = colors.text2,
                modifier = Modifier.weight(1f)
            )
            if (state.cartDiscountRial > 0L) {
                InfoPill(
                    text = "-${state.cartDiscountRial.moneyRial()} تومان",
                    tint = colors.ok,
                    background = colors.okSoft
                )
            }
        }
        Spacer(modifier = Modifier.height(9.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppTextField(
                value = percentText,
                onValueChange = { raw ->
                    val digits = raw.normalizeDigits().filter(Char::isDigit)
                    val parsed = digits.toIntOrNull() ?: 0
                    val clamped = parsed.coerceIn(0, 100)
                    percentText = if (clamped == 0) "" else clamped.toString()
                    state.invoiceDiscountPercent = clamped
                },
                placeholder = "بدون تخفیف",
                label = "درصد تخفیف (۰ تا ۱۰۰)",
                enabled = !locked,
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "٪",
                style = MaterialTheme.typography.titleMedium,
                color = colors.text2,
                modifier = Modifier.padding(bottom = 10.dp)
            )
        }
    }
}

/** خلاصهٔ مبالغ داخل کارت بررسی؛ عدد نهایی با یک پنل روشن جدا می‌شود. */
@Composable
private fun InvoiceTotalsCard(state: AppState) {
    val colors = LocalAppColors.current
    if (state.cart.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "جمع اقلام (${state.cartCount.num()} قلم)",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.text2,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${state.cartSubtotal.moneyRial()} تومان",
                style = MaterialTheme.typography.titleSmall,
                color = colors.text
            )
        }
        if (state.cartDiscountRial > 0L) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "تخفیف (${state.invoiceDiscountPercent.num()}٪)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.ok,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "− ${state.cartDiscountRial.moneyRial()} تومان",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ok
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.brand50)
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "مبلغ نهایی قابل ثبت",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.brand700
                    )
                    Text(
                        text = "پس از اعمال تخفیف",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.text3
                    )
                }
                Text(
                    text = "${state.cartTotal.moneyRial()} تومان",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** جست‌وجوی محلیِ فاکتور: شماره، نام مشتری یا موبایل مشتری با ارقام فارسی/لاتین. */
private fun ServerInvoice.matchesIssuedInvoiceSearch(normalizedQuery: String): Boolean {
    if (normalizedQuery.isBlank()) return true
    return number.normalizeDigits().contains(normalizedQuery, ignoreCase = true) ||
        customerName.normalizeDigits().contains(normalizedQuery, ignoreCase = true) ||
        customerPhone.normalizeDigits().contains(normalizedQuery, ignoreCase = true)
}
