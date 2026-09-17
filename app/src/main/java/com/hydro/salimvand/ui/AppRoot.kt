package com.hydro.salimvand.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.using
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Receipt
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
import com.hydro.salimvand.ui.components.AppHeader
import com.hydro.salimvand.ui.components.AppSheet
import com.hydro.salimvand.ui.components.AppToast
import com.hydro.salimvand.ui.components.BottomNav
import com.hydro.salimvand.ui.screens.CreateProductScreen
import com.hydro.salimvand.ui.screens.InvoiceScreen
import com.hydro.salimvand.ui.screens.LoginScreen
import com.hydro.salimvand.ui.screens.ProductsScreen
import com.hydro.salimvand.ui.sheets.BarcodeContent
import com.hydro.salimvand.ui.sheets.CustomerPickerContent
import com.hydro.salimvand.ui.sheets.EditProductContent
import com.hydro.salimvand.ui.sheets.InvoiceDetailContent
import com.hydro.salimvand.ui.sheets.ProductDetailContent
import com.hydro.salimvand.ui.sheets.ProductPickerContent
import com.hydro.salimvand.ui.sheets.StockSheetContent
import com.hydro.salimvand.ui.sheets.SyncQueueContent
import com.hydro.salimvand.ui.sheets.TransactionsContent
import com.hydro.salimvand.ui.theme.LocalAppColors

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

    val navItems = remember {
        listOf(
            Triple(AppTab.PRODUCTS, "محصولات", Icons.Outlined.Inbox),
            Triple(AppTab.INVOICE, "فاکتور", Icons.Outlined.Receipt),
            Triple(AppTab.CREATE, "محصول جدید", Icons.Outlined.AddCircleOutline)
        )
    }

    val headerSubtitle = when (state.tab) {
        AppTab.PRODUCTS -> "موجودی و کاتالوگ کالا"
        AppTab.INVOICE -> "صدور فاکتور فروش"
        AppTab.CREATE -> "ثبت کالای جدید"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AppHeader(
                title = "سلیم‌وند",
                subtitle = headerSubtitle,
                darkTheme = state.darkTheme,
                onToggleTheme = { state.toggleTheme() },
                pendingCount = state.pendingCount + state.openConflictCount,
                onPendingClick = { state.openSheet(AppSheetState.Queue) },
                onLogout = { state.logout() }
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                // Crossfade با spring، دو LazyColumn سنگین را برای مدت طولانی هم‌زمان
                // نگه می‌داشت و پرش فریم می‌ساخت. transition کوتاهِ جهت‌دار، خروج قبلی
                // را زود تمام می‌کند و فقط با جابه‌جایی کمِ صفحهٔ جدید حس حرکت می‌دهد.
                AnimatedContent(
                    targetState = state.tab,
                    transitionSpec = {
                        val isForward = targetState.ordinal > initialState.ordinal
                        val direction = if (isForward) 1 else -1
                        (
                            slideInHorizontally(
                                animationSpec = tween(
                                    durationMillis = TAB_ENTER_DURATION_MS,
                                    easing = FastOutSlowInEasing
                                ),
                                initialOffsetX = { width -> direction * width / 12 }
                            ) + fadeIn(
                                animationSpec = tween(
                                    durationMillis = TAB_ENTER_FADE_DURATION_MS,
                                    delayMillis = TAB_ENTER_FADE_DELAY_MS,
                                    easing = FastOutSlowInEasing
                                )
                            )
                        ).togetherWith(
                            slideOutHorizontally(
                                animationSpec = tween(
                                    durationMillis = TAB_EXIT_DURATION_MS,
                                    easing = FastOutLinearInEasing
                                ),
                                targetOffsetX = { width -> -direction * width / 16 }
                            ) + fadeOut(
                                animationSpec = tween(
                                    durationMillis = TAB_EXIT_FADE_DURATION_MS,
                                    easing = FastOutLinearInEasing
                                )
                            )
                        ).using(SizeTransform(clip = false))
                    },
                    label = "tabContent"
                ) { tab ->
                    when (tab) {
                        AppTab.PRODUCTS -> ProductsScreen(state, productsListState)
                        AppTab.INVOICE -> InvoiceScreen(state, invoiceListState)
                        AppTab.CREATE -> CreateProductScreen(state, createProductListState)
                    }
                }
            }

            BottomNav(
                items = navItems,
                selected = state.tab,
                onSelect = { state.tab = it }
            )
        }

        // شیت‌ها
        val currentSheet = state.activeSheet
        var lastSheet by remember { mutableStateOf<AppSheetState?>(currentSheet) }
        if (currentSheet != null) {
            lastSheet = currentSheet
        }
        val sheet: AppSheetState? = lastSheet
        AppSheet(
            visible = currentSheet != null,
            onDismissRequest = { state.closeSheet() }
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
                is AppSheetState.InvoiceDetail -> InvoiceDetailContent(state, sheet.invoiceId)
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
                onDismiss = { state.dismissToast() }
            )
        }
    }
}

private const val TAB_ENTER_DURATION_MS = 220
private const val TAB_ENTER_FADE_DURATION_MS = 160
private const val TAB_ENTER_FADE_DELAY_MS = 35
private const val TAB_EXIT_DURATION_MS = 140
private const val TAB_EXIT_FADE_DURATION_MS = 90
