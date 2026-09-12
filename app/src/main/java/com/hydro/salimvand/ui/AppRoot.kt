package com.hydro.salimvand.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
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
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.state.AppSheetState
import com.hydro.salimvand.state.AuthState
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.state.AppTab
import com.hydro.salimvand.ui.components.AppFab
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
}

/** پوستهٔ اصلی برنامه: سه تب + شیت‌ها + پیام‌های لحظه‌ای */
@Composable
private fun MainShell(state: AppState) {
    val colors = LocalAppColors.current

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
                Crossfade(
                    targetState = state.tab,
                    animationSpec = Motion.Fade,
                    label = "tabContent"
                ) { tab ->
                    when (tab) {
                        AppTab.PRODUCTS -> ProductsScreen(state)
                        AppTab.INVOICE -> InvoiceScreen(state)
                        AppTab.CREATE -> CreateProductScreen(state)
                    }
                }
            }

            BottomNav(
                items = navItems,
                selected = state.tab,
                onSelect = { state.tab = it }
            )
        }

        // دکمهٔ شناور
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 84.dp)
        ) {
            AppFab(
                visible = state.tab != AppTab.CREATE,
                icon = Icons.Outlined.Add,
                contentDescription = if (state.tab == AppTab.PRODUCTS) "محصول جدید" else "افزودن کالا",
                onClick = {
                    if (state.tab == AppTab.PRODUCTS) {
                        state.tab = AppTab.CREATE
                    } else {
                        state.openSheet(AppSheetState.ProductPicker)
                    }
                }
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
