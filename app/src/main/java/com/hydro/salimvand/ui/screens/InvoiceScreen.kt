package com.hydro.salimvand.ui.screens
import com.hydro.salimvand.ui.icons.DropIcons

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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import com.hydro.salimvand.ui.components.BrandSummaryCard
import com.hydro.salimvand.ui.components.QuickActionTile
import com.hydro.salimvand.ui.components.ReferenceHero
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
import com.hydro.salimvand.ui.components.ScreenHeading
import com.hydro.salimvand.ui.components.SectionHeader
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
    val colors = LocalAppColors.current
    val invoiceListState = rememberLazyListState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        ReferenceHero(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(
                    start = Dimens.ScreenPadding,
                    end = Dimens.ScreenPadding,
                    top = 14.dp,
                    bottom = 17.dp
                )
            ) {
                BrandSummaryCard(
                    label = if (page == InvoicePage.CREATE) "مبلغ فاکتور جاری" else "فاکتورهای صادرشده",
                    value = if (page == InvoicePage.CREATE) {
                        state.cartTotal.moneyRial()
                    } else {
                        state.serverInvoices.size.num()
                    },
                    unit = if (page == InvoicePage.CREATE) "تومان" else "فاکتور",
                    meta = if (page == InvoicePage.CREATE) {
                        if (state.cart.isEmpty()) {
                            "برای شروع، مشتری و کالا را انتخاب کنید"
                        } else {
                            "${state.cartCount.num()} قلم • ${state.invoiceDiscountPercent.num()}٪ تخفیف"
                        }
                    } else {
                        "فاکتورها از کش محلی و سرور با هم نمایش داده می‌شوند"
                    },
                    stats = if (page == InvoicePage.CREATE) {
                        listOf(
                            state.cartCount.num() to "قلم کالا",
                            state.cartDiscountRial.moneyRial() to "تخفیف",
                            state.currentInvoiceRemaining.moneyRial() to "مانده"
                        )
                    } else {
                        listOf(
                            state.serverInvoices.count { it.isPaid }.num() to "تسویه‌شده",
                            state.serverInvoices.count { !it.isPaid }.num() to "پرداخت‌نشده",
                            state.invoiceDrafts.size.num() to "پیش‌نویس"
                        )
                    },
                    entranceKey = "invoice:summary"
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    QuickActionTile(
                        icon = DropIcons.Plus,
                        label = "فاکتور جدید",
                        onClick = { state.startNewInvoice(); page = InvoicePage.CREATE },
                        modifier = Modifier.weight(1f),
                        entranceIndex = 0,
                        entranceKey = "invoice:quick-action:new"
                    )
                    QuickActionTile(
                        icon = DropIcons.User,
                        label = "مشتری",
                        onClick = { state.openSheet(AppSheetState.CustomerPicker) },
                        modifier = Modifier.weight(1f),
                        entranceIndex = 1,
                        entranceKey = "invoice:quick-action:customer"
                    )
                    QuickActionTile(
                        icon = DropIcons.Scan,
                        label = "اسکن بارکد",
                        onClick = { state.startBarcodeScan(AppState.BarcodeScanMode.CART) },
                        modifier = Modifier.weight(1f),
                        entranceIndex = 2,
                        entranceKey = "invoice:quick-action:scan"
                    )
                    QuickActionTile(
                        icon = DropIcons.History,
                        label = if (page == InvoicePage.CREATE) "همهٔ فاکتورها" else "صدور فاکتور",
                        onClick = { page = if (page == InvoicePage.CREATE) InvoicePage.LIST else InvoicePage.CREATE },
                        modifier = Modifier.weight(1f),
                        entranceIndex = 3,
                        entranceKey = "invoice:quick-action:toggle-list"
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                AppSegmented(
                    items = InvoicePage.values().map { it to it.label },
                    selected = page,
                    onSelect = { page = it },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        when (page) {
            // نوار چسبان پایین (جمع کل + دکمهٔ اصلی) بیرون از لیست است تا هنگام
            // اسکرول همیشه در دید بماند؛ درست بالای نویگیشن بار می‌نشیند.
            // پدینگ پایین دقیقاً به اندازهٔ لایهٔ شناور منو است تا نوار چسبان
            // (جمع + ثبت) بالای قوس و دکمهٔ مرکزی منو بنشیند، نه زیر آن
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
                    onViewAllInvoices = { page = InvoicePage.LIST }
                )
                InvoiceStickyBar(state = state)
            }
            InvoicePage.LIST -> InvoiceListContent(state, invoiceListState)
        }
    }
}

/** محتوای تب صدور فاکتور جدید */
@Composable
private fun InvoiceCreateContent(
    state: AppState,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    /** «همهٔ فاکتورها» روی سکشن پیش‌نویس‌ها → سوییچ به تب فهرست */
    onViewAllInvoices: () -> Unit = {}
) {
    val colors = LocalAppColors.current
    val invoiceLocked = state.invoiceLocked

    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(
            start = Dimens.ScreenPadding,
            end = Dimens.ScreenPadding,
            top = 0.dp,
            // نوار چسبان بیرون لیست است، پس فقط فاصلهٔ تنفس لازم است
            bottom = 14.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ۱. بنر وضعیت فاکتور در حال ارسال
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

        // ۲. هشدار در انتظار دریافت گزینه‌ها (قرارداد بک‌اند)
        if (state.authState == AuthState.LOGGED_IN && !state.invoiceOptionsLoaded) {
            item {
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Text(
                            text = if (state.invoiceOptionsLoading) {
                                "در حال دریافت گزینه‌های فاکتور از سرور…"
                            } else {
                                "گزینه‌های فاکتور دریافت نشد؛ برای فعال شدن فرم دوباره تلاش کنید."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.text2
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        AppButton(
                            text = "تلاش مجدد",
                            onClick = { state.fetchInvoiceOptions() },
                            enabled = !state.invoiceOptionsLoading,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // ۳. انتخاب مشتری — قبل از اقلام (طبق درخواست)
        item {
            CustomerSelectionCard(state = state)
        }

        // هشدار بدهی مشتری (اگر انتخاب شده و بدهی دارد) بلافاصله بعد از انتخاب مشتری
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

        // ۴. حالت بارکدخوان رومیزی (فیلد focus‌شده که HID reader مستقیم در آن می‌نویسد)
        if (state.authState == AuthState.LOGGED_IN) {
            item { QuickScanBar(state = state, locked = invoiceLocked) }
        }

        // ۵. افزودن کالا: انتخاب دستی، افزودن صوتی (میکروفون) و اسکن بارکد
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppButton(
                    text = "افزودن کالا به فاکتور",
                    onClick = { state.openSheet(AppSheetState.ProductPicker) },
                    icon = DropIcons.Plus,
                    enabled = !invoiceLocked,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppButton(
                        text = "افزودن صوتی",
                        onClick = { state.openSheet(AppSheetState.VoiceOrder) },
                        icon = DropIcons.Mic,
                        variant = AppButtonVariant.Soft,
                        enabled = !invoiceLocked,
                        modifier = Modifier.weight(1f)
                    )
                    AppButton(
                        text = "اسکن بارکد",
                        onClick = { state.startBarcodeScan(AppState.BarcodeScanMode.CART) },
                        icon = DropIcons.Scan,
                        variant = AppButtonVariant.Soft,
                        enabled = !invoiceLocked,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // مشخصات فروشگاه از سطح اصلی پاسخ options
        if (state.invoiceOptionsLoaded &&
            (state.storeAddress.isNotBlank() || state.storePhone.isNotBlank())
        ) {
            item {
                Text(
                    text = listOf(state.storeAddress, state.storePhone)
                        .filter { it.isNotBlank() }.joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
            }
        }

        // ۶. لیست اقلام سبد
        if (state.cart.isEmpty()) {
            item {
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    EmptyState(
                        entranceKey = "invoice:cart-empty",
                        icon = DropIcons.History,
                        message = "هنوز کالایی به فاکتور اضافه نشده است.",
                        hint = "با «افزودن کالا»، «افزودن صوتی» یا «اسکن بارکد» قلم اضافه کنید."
                    )
                }
            }
        } else {
            items(state.cart, key = { it.productId }) { line ->
                val saleItem = state.productById(line.productId)
                val thumbnailProduct = saleItem?.let { item ->
                    state.products.firstOrNull { it.itemId == item.itemId }
                } ?: saleItem
                CartLineRow(
                    line = line,
                    product = saleItem,
                    thumbnailProduct = thumbnailProduct,
                    locked = invoiceLocked,
                    onQuantityChange = { state.setCartQuantity(line.productId, it) },
                    onRemove = { state.removeFromCart(line.productId) }
                )
            }
        }

        // ۷. تخفیف کل فاکتور (درصد)
        item {
            DiscountCard(state = state, locked = invoiceLocked)
        }

        // ۸. توضیحات فاکتور
        item {
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "توضیحات فاکتور",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.text2
                )
                Spacer(modifier = Modifier.height(8.dp))
                AppTextField(
                    value = state.invoiceNotes,
                    onValueChange = { state.invoiceNotes = it },
                    placeholder = "توضیحات فاکتور (اختیاری)",
                    maxLines = 3
                )
            }
        }

        // ۹. جمع‌بندی مبالغ فاکتور (جمع اقلام، تخفیف، مبلغ نهایی)
        item {
            InvoiceTotalsCard(state = state)
        }

        // ۱۰. یادآوری وضعیت پیش‌نویس — دکمهٔ ثبت در نوار چسبان پایین است
        item {
            Text(
                text = "تا پیش از تأیید سرور، فاکتور فقط پیش‌نویس محلی است و شمارهٔ موقت دارد.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3
            )
        }

        // ۱۱. کارت پرداخت فقط بعد از ثبت قطعی
        if (state.officialNumber != null) {
            item { PaymentCard(state = state) }
        }

        // ۱۲. پیش‌نویس‌های محلی
        if (state.authState == AuthState.LOGGED_IN) {
            item { DraftsSection(state = state, onViewAll = onViewAllInvoices) }
        }

        // ۱۳. فهرست بدهکاران — ۵ بدهکار بزرگ برای دسترسی سریع و هشدار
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

/**
 * نوار چسبان پایین صفحهٔ فاکتور: جمع کل + دکمهٔ اصلی.
 *
 * بیرون از لیست و درست بالای نویگیشن بار می‌نشیند تا برای دیدن مبلغ و ثبت فاکتور
 * نیازی به اسکرول نباشد. بعد از ثبت فاکتور، جای دکمهٔ ثبت، ماندهٔ فاکتور (با لمس،
 * شیت جزئیات و پرداخت باز می‌شود) و «فاکتور جدید» نمایش داده می‌شود.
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
            .background(colors.surface)
    ) {
        AppDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = Dimens.ScreenPadding,
                    end = Dimens.ScreenPadding,
                    top = 9.dp,
                    bottom = 9.dp
                ),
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
                            invoiceId != null -> "مانده (برای پرداخت بزنید)"
                            else -> "مانده"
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
                    variant = AppButtonVariant.Outline
                )
            } else {
                Column(modifier = Modifier.weight(1f)) {
                    val hasDiscount = state.cartDiscountRial > 0L
                    Text(
                        text = when {
                            state.cart.isEmpty() -> "سبد خالی — کالا اضافه کنید"
                            hasDiscount -> "مبلغ نهایی پس از تخفیف (${state.cartCount.num()} قلم)"
                            else -> "جمع کل (${state.cartCount.num()} قلم)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.text3
                    )
                    StickyAmountText(
                        amount = state.cartTotal,
                        color = if (state.cart.isEmpty()) colors.text3 else colors.text
                    )
                    if (hasDiscount) {
                        Text(
                            text = "جمع اقلام ${state.cartSubtotal.moneyRial()} − تخفیف ${state.cartDiscountRial.moneyRial()} تومان",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.text3,
                            maxLines = 1
                        )
                    }
                }
                AppButton(
                    text = if (submitting) "در حال ارسال…" else "ثبت فاکتور",
                    onClick = { state.submitInvoice() },
                    icon = DropIcons.History,
                    enabled = state.cart.isNotEmpty() && !submitting && optionsReady,
                    minHeight = Dimens.ControlMinHeight
                )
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

/** کارت انتخاب و نمایش مشتری (به‌عنوان یک کامپوننت جدا برای چیدمان بهتر) */
@Composable
private fun CustomerSelectionCard(state: AppState) {
    val colors = LocalAppColors.current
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
                    .clip(CircleShape)
                    .background(colors.primary),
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
                val sub = when {
                    customer == null -> "با لمس این بخش انتخاب کنید"
                    customer.phone.isNotBlank() && customer.address.isNotBlank() ->
                        "${customer.phone.fa()} • ${customer.address}"
                    customer.phone.isNotBlank() -> customer.phone.fa()
                    customer.address.isNotBlank() -> customer.address
                    else -> "بدون شماره"
                }
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            AppButton(
                text = "انتخاب",
                onClick = { state.openSheet(AppSheetState.CustomerPicker) },
                variant = AppButtonVariant.Soft,
                icon = DropIcons.User
            )
        }
        if (state.customer != null && (state.customer?.balance ?: 0L) > 0L) {
            Spacer(modifier = Modifier.height(8.dp))
            InfoPill(
                text = "بدهکاری قبلی: ${(state.customer?.balance ?: 0L).moneyRial()} تومان",
                tint = colors.warn,
                background = colors.warnSoft
            )
        }
        // فیلد آدرس تحویل — snapshot فقط روی همین فاکتور است.
        Spacer(modifier = Modifier.height(10.dp))
        AppTextField(
            value = state.customerAddress,
            onValueChange = { state.customerAddress = it },
            placeholder = "آدرس تحویل (اختیاری)",
            maxLines = 3
        )
        if (state.customer != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "آدرس وارد شده فقط روی همین فاکتور ذخیره می‌شود و برای تغییر دائمی پروفایل مشتری از لیست مشتریان اقدام کنید.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3
            )
        }
    }
}

/** محتوای تب فهرست فاکتورهای صادرشده */
@Composable
private fun InvoiceListContent(state: AppState, listState: androidx.compose.foundation.lazy.LazyListState) {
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
            top = 0.dp,
            bottom = Dimens.BottomSafeSpace
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            SectionHeader(
                title = "فاکتورهای صادرشده",
                subtitle = when {
                    state.serverInvoices.isEmpty() -> "از سرور دریافت می‌شود"
                    normalizedQuery.isNotBlank() ->
                        "${matchingInvoices.size.num()} از ${state.serverInvoices.size.num()} فاکتور"
                    else -> "${state.serverInvoices.size.num()} فاکتور"
                },
                action = {
                    SquareIconButton(
                        icon = DropIcons.Refresh,
                        onClick = { state.refreshInvoices() },
                        contentDescription = "به‌روزرسانی فاکتورها",
                        size = 34.dp,
                        tint = colors.text2,
                        background = colors.surface3
                    )
                }
            )
        }

        item {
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

    AppCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = if (settled) colors.okSoft else colors.surface2,
        borderColor = if (settled) colors.ok.copy(alpha = 0.35f) else colors.border
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(
                icon = DropIcons.Card,
                size = 38.dp,
                iconSize = 18.dp,
                tint = if (settled) colors.ok else colors.brand300,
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
                    text = "شمارهٔ ${state.officialNumber.orEmpty().fa()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
            }
            if (state.paymentStatus != SyncStatus.NONE) {
                SyncBadge(status = state.paymentStatus)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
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
    // ژست کشیدن برای حذف — قرارداد iOS؛ دکمهٔ حذف داخل کارت هم سر جای خودش می‌ماند
    AppSwipeToDelete(onAction = onRemove, modifier = Modifier.fillMaxWidth(), enabled = !locked) {
        AppCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Dimens.RadiusControl)
        ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (thumbnailProduct != null) {
                ProductImageThumbnail(
                    product = thumbnailProduct,
                    size = 46.dp,
                    fallbackIcon = DropIcons.History
                )
            } else {
                IconTile(icon = DropIcons.History, size = 46.dp, iconSize = 20.dp)
            }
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
                    text = "قیمت واحد: ${line.unitPrice.moneyRial()} تومان",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (locked) {
                    Text(
                        text = "تعداد: ${line.quantity.num()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.text2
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
                    color = colors.text
                )
                Text(
                    text = "تومان",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
                if (!locked) {
                    Spacer(modifier = Modifier.height(6.dp))
                    SquareIconButton(
                        icon = DropIcons.Trash,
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
    }
}

@Composable
private fun DraftsSection(state: AppState, onViewAll: () -> Unit) {
    val drafts = state.invoiceDrafts
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = "پیش‌نویس‌ها",
            subtitle = if (drafts.isEmpty()) "پیش‌نویسی ثبت نشده" else "${drafts.size.num()} مورد",
            action = { ViewAllPill(text = "همهٔ فاکتورها", onClick = onViewAll) }
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (drafts.isEmpty()) {
            AppCard(modifier = Modifier.fillMaxWidth()) {
                EmptyState(
                    entranceKey = "invoice:drafts-empty",
                    icon = DropIcons.Edit,
                    message = "پیش‌نویسی وجود ندارد.",
                    hint = "فاکتورهای ثبت‌شدهٔ آفلاین اینجا می‌مانند تا به سرور برسند."
                )
            }
        } else {
            drafts.forEach { draft ->
                DraftRow(
                    draft = draft,
                    onResume = { state.resumeDraft(draft.id) },
                    onDelete = { state.deleteDraft(draft.id) }
                )
                Spacer(modifier = Modifier.height(8.dp))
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
    // کشیدن کامل ردیف = حذف پیش‌نویس (فقط وقتی قابل ویرایش است؛ همان شرط دکمهٔ حذف)
    AppSwipeToDelete(onAction = onDelete, modifier = Modifier.fillMaxWidth(), enabled = canEdit) {
        AppCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Dimens.RadiusControl)
        ) {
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
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
        shape = RoundedCornerShape(Dimens.RadiusControl)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(
                icon = DropIcons.History,
                size = 33.dp,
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
                    icon = DropIcons.Copy,
                    onClick = {
                        copyTextToClipboard(context, "لینک فاکتور ${invoice.number}", publicLink.url)
                        state.showToast("لینک فاکتور کپی شد.", ToastKind.Success)
                    },
                    contentDescription = "کپی لینک فاکتور",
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
 * نوار «بارکدخوان رومیزی»: یک تاگل کوچک + یک فیلد همیشه focus‌شده که
 * بارکدخوان بلوتوث/HID مستقیم در آن می‌نویسد. با هر Enter یک `submitBarcode`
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
                            .focusRequester(focusRequester)
                            .onFocusChanged { fs ->
                                // اگر focus را از دست داد (مثلاً روی دکمه زده شد)
                                // دوباره focus را برگردان تا اسکن بعدی هم برسد.
                                if (!fs.isFocused && state.quickScanMode && !locked) {
                                    focusRequester.requestFocus()
                                }
                            },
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

/** فهرست کوتاه ۵ بدهکار بزرگ انتهای صفحه فاکتور */
@Composable
private fun TopDebtorsCard(
    debtors: List<Pair<com.hydro.salimvand.data.Customer, Long>>,
    onPick: (com.hydro.salimvand.data.Customer) -> Unit
) {
    val colors = LocalAppColors.current
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "بدهکاران برتر",
            style = MaterialTheme.typography.titleSmall,
            color = colors.text
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "برای صدور فاکتور جدید و یادآوری بدهی روی نام بزنید.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.text3
        )
        Spacer(modifier = Modifier.height(10.dp))
        debtors.forEachIndexed { index, (customer, debt) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.RadiusBadge))
                    .bouncyClick(scale = 0.9f) { onPick(customer) }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${index + 1}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.text3,
                    modifier = Modifier.width(22.dp)
                )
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
                            text = customer.phone,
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
                Spacer(modifier = Modifier.height(2.dp))
                AppDivider(modifier = Modifier.padding(start = 26.dp))
                Spacer(modifier = Modifier.height(2.dp))
            }
        }
    }
}

/** کارت درصد تخفیف کل فاکتور — دقیقاً مشابه پنل وب */
@Composable
private fun DiscountCard(state: AppState, locked: Boolean) {
    val colors = LocalAppColors.current
    if (state.cart.isEmpty()) return // بدون قلم، تخفیف معنی ندارد
    var percentText by remember(state.invoiceDiscountPercent) {
        mutableStateOf(
            if (state.invoiceDiscountPercent > 0) state.invoiceDiscountPercent.toString() else ""
        )
    }
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "تخفیف کل فاکتور",
            style = MaterialTheme.typography.labelMedium,
            color = colors.text2
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                AppTextField(
                    value = percentText,
                    onValueChange = { raw ->
                        val digits = raw.normalizeDigits().filter(Char::isDigit)
                        val parsed = digits.toIntOrNull() ?: 0
                        val clamped = parsed.coerceIn(0, 100)
                        percentText = if (clamped == 0) "" else clamped.toString()
                        state.invoiceDiscountPercent = clamped
                    },
                    placeholder = "0",
                    label = "درصد تخفیف (۰ تا ۱۰۰)",
                    enabled = !locked,
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                )
            }
            Text(
                text = "٪",
                style = MaterialTheme.typography.titleMedium,
                color = colors.text2
            )
        }
        if (state.cartDiscountRial > 0L) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "مبلغ تخفیف: ${state.cartDiscountRial.moneyRial()} تومان",
                style = MaterialTheme.typography.bodySmall,
                color = colors.ok
            )
        }
    }
}

/** کارت خلاصهٔ مبالغ فاکتور پیش از ثبت: جمع اقلام، تخفیف و مبلغ نهایی */
@Composable
private fun InvoiceTotalsCard(state: AppState) {
    val colors = LocalAppColors.current
    if (state.cart.isEmpty()) return
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = colors.surface2
    ) {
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
            Spacer(modifier = Modifier.height(6.dp))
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
        Spacer(modifier = Modifier.height(4.dp))
        AppDivider()
        Spacer(modifier = Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "مبلغ نهایی",
                style = MaterialTheme.typography.titleMedium,
                color = colors.text,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${state.cartTotal.moneyRial()} تومان",
                style = MaterialTheme.typography.titleLarge,
                color = colors.brand300
            )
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
