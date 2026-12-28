package com.hydro.salimvand.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.hydro.salimvand.ui.icons.DropIcons
import com.hydro.salimvand.ui.voice.VoiceSearchSession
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
import androidx.compose.runtime.LaunchedEffect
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
import com.hydro.salimvand.ui.components.InputDismissProvider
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
import com.hydro.salimvand.ui.sheets.SettingsSheetContent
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
    InputDismissProvider {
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
}

/** پوستهٔ اصلی برنامه: سه تب + شیت‌ها + پیام‌های لحظه‌ای */
@Composable
private fun MainShell(state: AppState) {
    // تاریخچهٔ تب‌ها فقط برای بک دستگاه است؛ انتخاب تب با داک همان مسیر را ادامه می‌دهد.
    // این handler زودتر از محتوای تب ثبت می‌شود تا callback فیلد فوکوس‌شده اولویت بگیرد.
    var tabHistory by remember { mutableStateOf(listOf(state.tab)) }
    LaunchedEffect(state.tab) {
        if (tabHistory.lastOrNull() != state.tab) {
            tabHistory = tabHistory + state.tab
        }
    }
    BackHandler(
        enabled = state.activeSheet == null && tabHistory.size > 1
    ) {
        val previousTab = tabHistory.getOrNull(tabHistory.lastIndex - 1)
        if (previousTab != null) {
            tabHistory = tabHistory.dropLast(1)
            state.tab = previousTab
        }
    }

    val colors = LocalAppColors.current
    // state اسکرول بیرون از AnimatedContent نگه داشته می‌شود تا با خروج موقت
    // یک تب از composition، کاربر به ابتدای صفحه پرتاب نشود.
    val productsListState = rememberLazyListState()
    val invoiceListState = rememberLazyListState()
    val createProductListState = rememberLazyListState()

    val context = LocalContext.current
    val voiceSession = remember { VoiceSearchSession(context) }
    val navVoiceHeld = remember { mutableStateOf(false) }
    var navOwnsSession by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        onDispose { voiceSession.release() }
    }

    /** فقط جلسه‌ای که خود ناوبری شروع کرده باشد با release ناوبری متوقف می‌شود. */
    fun startOwnedNavVoiceSession() {
        if (!navVoiceHeld.value || voiceSession.listening) return
        if (!voiceSession.available) {
            navOwnsSession = false
            navVoiceHeld.value = false
            voiceSession.showError("تشخیص گفتار روی این دستگاه در دسترس نیست.")
            return
        }
        navOwnsSession = true
        voiceSession.start()
    }

    val navMicPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!navVoiceHeld.value) return@rememberLauncherForActivityResult
        if (granted) {
            // اگر در فاصلهٔ مجوز، سرچ‌باکس جلسه را شروع کرده باشد ناوبری مالک نمی‌شود.
            startOwnedNavVoiceSession()
        } else {
            navOwnsSession = false
            navVoiceHeld.value = false
            voiceSession.showError("بدون دسترسی میکروفون، جست‌وجوی صوتی ممکن نیست.")
        }
    }

    fun startNavVoiceSearch() {
        if (navVoiceHeld.value) return
        navVoiceHeld.value = true
        navOwnsSession = false
        state.tab = AppTab.PRODUCTS
        // جلسهٔ سرچ‌باکس متعلق به ناوبری نیست و release ناوبری نباید آن را متوقف کند.
        if (voiceSession.listening) return
        if (!voiceSession.available) {
            voiceSession.showError("تشخیص گفتار روی این دستگاه در دسترس نیست.")
            navVoiceHeld.value = false
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) startOwnedNavVoiceSession()
        else navMicPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    fun stopNavVoiceSearch() {
        navVoiceHeld.value = false
        if (navOwnsSession) {
            navOwnsSession = false
            voiceSession.stop()
        }
    }

    // داک پنج‌خانهٔ تصویر مرجع (آینهٔ راست‌چین): محصولات، فاکتور، میکروفون مرکزی، محصول جدید، جست‌وجو.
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
            label = "جست‌وجوی صوتی — نگه دارید",
            outlinedIcon = DropIcons.Mic,
            filledIcon = DropIcons.Mic,
            selected = voiceSession.listening,
            center = true,
            onHoldStart = { startNavVoiceSearch() },
            onHoldEnd = { stopNavVoiceSearch() },
            onClick = {}
        ),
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // در APIهای edge-to-edge، adjustResize به‌تنهایی تضمین نمی‌کند که محتوای
        // Compose از IME فاصله بگیرد. این inset مرکزی همهٔ فرم‌های تب‌ها و ناوبری
        // پایین را در فضای قابل مشاهده نگه می‌دارد.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            // در تب محصولات، هدر بخش بالاییِ والدِ واحدِ پوسته است (داخل ProductsScreen)؛
            // در دو تب دیگر هدر مستقل روی بدنه نمایش داده می‌شود
            if (state.tab != AppTab.PRODUCTS) {
                AppHeader(
                    title = "سلیم‌وند",
                    subtitle = headerSubtitle,
                    pendingCount = state.pendingCount + state.openConflictCount,
                    onPendingClick = { state.openSheet(AppSheetState.Queue) },
                    onSettingsClick = { state.openSheet(AppSheetState.Settings) },
                    onLogout = { state.logout() },
                    elevated = headerElevated,
                    shellBackground = true,
                    fastDemo = state.fastDemo,
                    entranceKey = "shell:header:${state.tab.name}"
                )
            }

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
                        AppTab.PRODUCTS -> ProductsScreen(state, productsListState, voiceSession)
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
            voiceListening = voiceSession.listening,
            voicePartial = voiceSession.partial,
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
            // مرجوعی endpoint مالی و غیر-idempotent دارد؛ هنگام ثبت gesture/back/outside
            // را غیرفعال می‌کنیم تا کاربر تصور نکند عملیات لغو شده است.
            dismissEnabled = sheet !is AppSheetState.InvoiceReturn || !state.invoiceReturnSubmitting,
            // ارتفاع شیت جزئیات محصول به محتوای آن بستگی دارد، نه سقف ثابت.
            fitContent = sheet is AppSheetState.ProductDetail,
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
                AppSheetState.Settings -> SettingsSheetContent(state)
                null -> Unit
            }
        }

        // پیام‌های لحظه‌ای — بالای صفحه، عین .toast مرجع (top:81px)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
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
