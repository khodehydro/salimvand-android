package com.hydro.salimvand.ui
import com.hydro.salimvand.ui.icons.DropIcons
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.ui.theme.Zeynx

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.hydro.salimvand.state.AppSheetState
import com.hydro.salimvand.state.AuthState
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.state.AppTab
import com.hydro.salimvand.ui.components.BottomNavItemData
import com.hydro.salimvand.ui.components.AppHeader
import com.hydro.salimvand.ui.components.AppSheet
import com.hydro.salimvand.ui.components.AppToast
import com.hydro.salimvand.ui.components.BottomNav
import com.hydro.salimvand.ui.screens.CreateProductScreen
import com.hydro.salimvand.ui.screens.InvoiceScreen
import com.hydro.salimvand.ui.screens.LoginScreen
import com.hydro.salimvand.ui.screens.ProductsScreen
import com.hydro.salimvand.ui.sheets.CustomerPickerContent
import com.hydro.salimvand.ui.sheets.EditProductContent
import com.hydro.salimvand.ui.sheets.InvoiceDetailContent
import com.hydro.salimvand.ui.sheets.InvoiceReturnContent
import com.hydro.salimvand.ui.sheets.ProductDetailContent
import com.hydro.salimvand.ui.sheets.PriceHistoryContent
import com.hydro.salimvand.ui.sheets.ProductPickerContent
import com.hydro.salimvand.ui.sheets.StockSheetContent
import com.hydro.salimvand.ui.sheets.SyncQueueContent
import com.hydro.salimvand.ui.sheets.TransactionsContent
import com.hydro.salimvand.ui.sheets.BarcodeContent
import com.hydro.salimvand.ui.sheets.BarcodeScanContent
import com.hydro.salimvand.ui.sheets.VoiceOrderContent
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion

/**
 * ریشهٔ رابط کاربری: سه تب اصلی + شیت‌ها + پیام‌های لحظه‌ای.
 * ناوبری پایین جایگزین سایدبار پنل وب است (مطابق نقشهٔ راه).
 */
@Composable
fun AppRoot(state: AppState) {
    when (state.authState) {
        AuthState.LOGGED_IN -> MainShell(state)
        AuthState.LOGGED_OUT, AuthState.LOGGING_IN -> LoginScreen(state)
    }

    state.logoutWarning?.let { pending ->
        AlertDialog(
            onDismissRequest = { if (!state.logoutBusy) state.cancelLogout() },
            title = { Text("کارهای محلی هنوز حل نشده‌اند") },
            text = {
                Column {
                    Text(
                        "${pending.operations} عملیات صف، ${pending.invoiceDrafts} پیش‌نویس فاکتور، " +
                            "${pending.productDrafts} پیش‌نویس محصول، ${pending.pendingImages} تصویرِ ارسال‌نشده و " +
                            "${pending.conflicts} تضاد باز وجود دارد. " +
                            "ابتدا همگام‌سازی کنید؛ حذف و خروج این موارد را برای همیشه از دستگاه پاک می‌کند."
                    )
                    TextButton(onClick = { state.discardAndLogout() }, enabled = !state.logoutBusy) {
                        Text("با حذف دائمی، خروج انجام شود")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { state.syncThenLogout() }, enabled = !state.logoutBusy) {
                    Text(if (state.logoutBusy) "در حال بررسی…" else "همگام‌سازی و خروج")
                }
            },
            dismissButton = {
                TextButton(onClick = { state.cancelLogout() }, enabled = !state.logoutBusy) {
                    Text("انصراف")
                }
            }
        )
    }

    state.accountSwitchWarning?.let { pending ->
        AlertDialog(
            onDismissRequest = { if (!state.logoutBusy) state.cancelAccountSwitch() },
            title = { Text("تعویض حساب متوقف شد") },
            text = {
                if (state.accountSwitchPreviousOwnerKnown) {
                    Text(
                        "صف هنوز ${pending.operations} عملیات، ${pending.invoiceDrafts} پیش‌نویس فاکتور، " +
                            "${pending.productDrafts} پیش‌نویس محصول، ${pending.pendingImages} تصویرِ ارسال‌نشده و " +
                            "${pending.conflicts} تضاد باز از حساب قبلی دارد. " +
                            "برای جلوگیری از ارسال آن‌ها با حساب اشتباه، با حساب قبلی وارد شوید و همگام کنید؛ " +
                            "یا فقط اگر از حذف دائمی مطمئن هستید داده‌های قبلی را پاک کنید."
                    )
                } else {
                    Text(
                        "این دستگاه ${pending.operations} عملیات، ${pending.invoiceDrafts} پیش‌نویس فاکتور، " +
                            "${pending.productDrafts} پیش‌نویس محصول، ${pending.pendingImages} تصویرِ ارسال‌نشده و " +
                            "${pending.conflicts} تضاد باز دارد، " +
                            "اما هویت مالک قبلی پس از نصب/بازیابی قابل تشخیص نیست. برای جلوگیری از ارسال ناخواسته، " +
                            "نمی‌توان همگام‌سازی را به حساب فعلی نسبت داد؛ تنها راه ادامه، حذف صریح داده‌های محلی است."
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { state.discardPreviousAccountDataForSwitch() },
                    enabled = !state.logoutBusy
                ) { Text("حذف دادهٔ حساب قبلی") }
            },
            dismissButton = {
                TextButton(onClick = { state.cancelAccountSwitch() }, enabled = !state.logoutBusy) {
                    Text("بازگشت به ورود")
                }
            }
        )
    }
}

/** پوستهٔ اصلی برنامه: سه تب + شیت‌ها + پیام‌های لحظه‌ای */
@Composable
private fun MainShell(state: AppState) {
    val colors = LocalAppColors.current
    // state اسکرول بیرون از AnimatedContent نگه داشته می‌شود تا با خروج موقت
    // یک تب از composition، کاربر به ابتدای صفحه پرتاب نشود.
    val productsListState = rememberLazyListState()
    val invoiceListState = rememberLazyListState()
    val createProductListState = rememberLazyListState()

    // داک پنج‌خانهٔ تصویر مرجع (آینهٔ راست‌چین): محصولات، فاکتور، اسکن مرکزی، محصول جدید، جست‌وجو.
    // «جست‌وجو» به تب محصولات برمی‌گردد و فهرست را به بالای صفحه (کارت موجودی و فیلد جست‌وجو) می‌برد.
    val navScope = rememberCoroutineScope()
    val navItems = listOf(
        BottomNavItemData(
            label = "محصولات",
            outlinedIcon = DropIcons.Home,
            filledIcon = DropIcons.HomeFilled,
            selected = state.tab == AppTab.PRODUCTS
        ) { state.tab = AppTab.PRODUCTS },
        BottomNavItemData(
            label = "فاکتور",
            outlinedIcon = DropIcons.Card,
            filledIcon = DropIcons.Card,
            selected = state.tab == AppTab.INVOICE
        ) { state.tab = AppTab.INVOICE },
        BottomNavItemData(
            label = "اسکن بارکد",
            outlinedIcon = DropIcons.Scan,
            filledIcon = DropIcons.Scan,
            selected = false,
            center = true
        ) { state.startBarcodeScan(AppState.BarcodeScanMode.LOOKUP) },
        BottomNavItemData(
            label = "محصول جدید",
            outlinedIcon = DropIcons.Plus,
            filledIcon = DropIcons.Plus,
            selected = state.tab == AppTab.CREATE
        ) { state.tab = AppTab.CREATE },
        BottomNavItemData(
            label = "جست‌وجو",
            outlinedIcon = DropIcons.Search,
            filledIcon = DropIcons.Search,
            selected = false
        ) {
            val wasProducts = state.tab == AppTab.PRODUCTS
            state.tab = AppTab.PRODUCTS
            if (wasProducts) {
                navScope.launch {
                    runCatching { productsListState.animateScrollToItem(0) }
                }
            }
        }
    )

    val headerSubtitle = when (state.tab) {
        AppTab.PRODUCTS -> "موجودی و کاتالوگ کالا"
        AppTab.INVOICE -> "صدور فاکتور فروش"
        AppTab.CREATE -> "ثبت کالای جدید"
    }

    // اثر لبهٔ اسکرول iOS: وقتی فهرست تب جاری از بالای صفحه دور شده، هدر سایه می‌گیرد
    val headerElevated = when (state.tab) {
        AppTab.PRODUCTS -> productsListState.firstVisibleItemIndex > 0 ||
            productsListState.firstVisibleItemScrollOffset > 2
        AppTab.INVOICE -> invoiceListState.firstVisibleItemIndex > 0 ||
            invoiceListState.firstVisibleItemScrollOffset > 2
        AppTab.CREATE -> createProductListState.firstVisibleItemIndex > 0 ||
            createProductListState.firstVisibleItemScrollOffset > 2
    }

    // ---- ادغام واقعی هدر و پوستهٔ کارت در یک سطح واحد ----
    // یک Canvas در ریشه، از بالای صفحه (حاشیهٔ وضعیت) تا پایین پوستهٔ هیرو کشیده
    // می‌شود؛ هدر شفاف است و ProductsScreen فقط حباب‌ها را روی همین سطح می‌کشد.
    // ارتفاع هیرو با onSizeChanged گزارش و با اسکرول، سطح هم‌زمان با لبهٔ پایین
    // هیرو جمع می‌شود — دیگر دو گرادیانِ جدا با درزِ وسط نداریم.
    var headerHeightPx by remember { mutableStateOf(0) }
    var heroHeightPx by remember { mutableStateOf(0) }
    val heroScrollPx = when {
        state.tab != AppTab.PRODUCTS -> heroHeightPx
        productsListState.firstVisibleItemIndex == 0 ->
            productsListState.firstVisibleItemScrollOffset
        else -> heroHeightPx
    }
    val visibleHeroPx = (heroHeightPx - heroScrollPx).coerceAtLeast(0)
    val bandHeightPx = headerHeightPx + visibleHeroPx
    val hasHeroBand = state.tab == AppTab.PRODUCTS && visibleHeroPx > 0 && heroHeightPx > 0

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (bandHeightPx > 0) {
                val w = size.width
                val tabPx = 20.dp.toPx()
                val cornerPx = 30.dp.toPx()
                val bandHeightF = bandHeightPx.toFloat()
                val sheetBottomPx = if (hasHeroBand) bandHeightF - tabPx else bandHeightF
                val bandPath = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(w, 0f)
                    lineTo(w, sheetBottomPx - cornerPx)
                    quadraticBezierTo(w, sheetBottomPx, w - cornerPx, sheetBottomPx)
                    lineTo(cornerPx, sheetBottomPx)
                    quadraticBezierTo(0f, sheetBottomPx, 0f, sheetBottomPx - cornerPx)
                    close()
                }
                drawPath(
                    bandPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Zeynx.LimeHeroTop,
                            Zeynx.HeroSecond,
                            Zeynx.HeroThird,
                            Zeynx.LimeHeroBottom
                        ),
                        startY = 0f,
                        endY = sheetBottomPx.toFloat()
                    )
                )
                if (hasHeroBand) {
                    // زبانهٔ شورون — همان مسیر Bézier هیرو، روی لبهٔ پایین همین سطح واحد
                    val cx = w / 2f
                    val tabTopY = sheetBottomPx - 1.dp.toPx()
                    val tabBottomY = tabTopY + 19.dp.toPx()
                    val tabHalfPx = 38.dp.toPx()
                    val tabPath = Path().apply {
                        moveTo(cx - tabHalfPx, tabTopY)
                        cubicTo(
                            x1 = cx - 22.dp.toPx(), y1 = tabTopY,
                            x2 = cx - 20.dp.toPx(), y2 = tabBottomY,
                            x3 = cx, y3 = tabBottomY
                        )
                        cubicTo(
                            x1 = cx + 20.dp.toPx(), y1 = tabBottomY,
                            x2 = cx + 22.dp.toPx(), y2 = tabTopY,
                            x3 = cx + tabHalfPx, y3 = tabTopY
                        )
                        close()
                    }
                    drawPath(tabPath, Zeynx.TabLime)
                }
            }
        }
        // در APIهای edge-to-edge، adjustResize به‌تنهایی تضمین نمی‌کند که محتوای
        // Compose از IME فاصله بگیرد. این inset مرکزی همهٔ فرم‌های تب‌ها و ناوبری
        // پایین را در فضای قابل مشاهده نگه می‌دارد.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            AppHeader(
                title = "سلیم‌وند",
                subtitle = headerSubtitle,
                darkTheme = state.darkTheme,
                onToggleTheme = { state.toggleTheme() },
                pendingCount = state.pendingCount + state.openConflictCount,
                onPendingClick = { state.openSheet(AppSheetState.Queue) },
                onLogout = { state.logout() },
                elevated = headerElevated,
                modifier = Modifier.onSizeChanged { headerHeightPx = it.height }
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                // محتوای تب‌ها همان crossfade قبلی را دارد؛ مسئلهٔ بصری ناوبری پایین
                // با indicator مشترک در BottomNav حل می‌شود، نه با تغییر transition صفحه.
                Crossfade(
                    targetState = state.tab,
                    animationSpec = Motion.Fade,
                    label = "tabContent"
                ) { tab ->
                    when (tab) {
                        AppTab.PRODUCTS -> ProductsScreen(state, productsListState, onHeroHeight = { heroHeightPx = it })
                        AppTab.INVOICE -> InvoiceScreen(state, invoiceListState)
                        AppTab.CREATE -> CreateProductScreen(state, createProductListState)
                    }
                }
            }
        }

        // منوی شناور: روی محتوا می‌نشیند (در چیدمان جا نمی‌گیرد) و تا پایین
        // صفحه و داخل ناوبری سیستم ادامه دارد؛ محتوای تب‌ها پشتش تا پایین کشیده می‌شود
        BottomNav(
            items = navItems,
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        // شیت‌ها
        val currentSheet = state.activeSheet
        var lastSheet by remember { mutableStateOf<AppSheetState?>(currentSheet) }
        if (currentSheet != null) {
            lastSheet = currentSheet
        }
        val sheet: AppSheetState? = lastSheet
        AppSheet(
            visible = currentSheet != null,
            // مرجوعی endpoint مالی و غیر-idempotent دارد؛ هنگام ثبت نه با لمس بیرون
            // و نه با back شیت را نبند تا کاربر تصور نکند عملیات لغو شده است.
            onDismissRequest = {
                if (sheet is AppSheetState.InvoiceReturn && state.invoiceReturnSubmitting) {
                    state.showToast("مرجوعی در حال ثبت است؛ چند لحظه صبر کنید.")
                } else {
                    state.closeSheet()
                }
            }
        ) {
            when (sheet) {
                is AppSheetState.Stock -> StockSheetContent(
                    state = state,
                    productId = sheet.productId,
                    initialMode = sheet.mode
                )
                AppSheetState.ProductPicker -> ProductPickerContent(state)
                AppSheetState.CustomerPicker -> CustomerPickerContent(state)
                AppSheetState.Queue -> SyncQueueContent(state)
                AppSheetState.Barcode -> BarcodeContent(state)
                is AppSheetState.ProductDetail -> ProductDetailContent(state, sheet.productId)
                is AppSheetState.EditProduct -> EditProductContent(state, sheet.productId)
                is AppSheetState.Transactions -> TransactionsContent(state, sheet.productId)
                is AppSheetState.PriceHistory -> PriceHistoryContent(state, sheet.productId)
                is AppSheetState.InvoiceDetail -> InvoiceDetailContent(state, sheet.invoiceId)
                is AppSheetState.InvoiceReturn -> InvoiceReturnContent(state, sheet.invoiceId)
                AppSheetState.VoiceOrder -> VoiceOrderContent(state)
                AppSheetState.BarcodeScan -> BarcodeScanContent(state)
                null -> Unit
            }
        }

        // پیام‌های لحظه‌ای
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            AppToast(
                message = state.toast,
                onDismiss = { state.dismissToast() },
                kind = state.toastKind
            )
        }
    }
}
