package com.hydro.salimvand.ui.components

import android.os.Build
import android.view.View
import android.view.Window
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import com.hydro.salimvand.ui.icons.DropIcons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.hydro.salimvand.data.SyncStatus
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion
import com.hydro.salimvand.ui.theme.Zeynx
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** نشان وضعیت یک عملیات — معادل SyncStatusBadge در نقشهٔ راه */
@Composable
fun SyncBadge(status: SyncStatus, modifier: Modifier = Modifier) {
    if (status == SyncStatus.NONE) return

    val colors = LocalAppColors.current
    val background: Color
    val foreground: Color
    val icon: ImageVector
    val label: String

    when (status) {
        SyncStatus.PENDING -> {
            background = colors.infoSoft
            foreground = colors.brand300
            icon = DropIcons.Clock
            label = "در انتظار ارسال"
        }
        SyncStatus.SENDING -> {
            background = colors.infoSoft
            foreground = colors.brand300
            icon = DropIcons.Sync
            label = "در حال ارسال"
        }
        SyncStatus.APPLIED -> {
            background = colors.okSoft
            foreground = colors.ok
            icon = DropIcons.CheckCircle
            label = "ثبت شد"
        }
        SyncStatus.CONFLICT -> {
            background = colors.warnSoft
            foreground = colors.warn
            icon = DropIcons.Warning
            label = "تضاد"
        }
        SyncStatus.FAILED -> {
            background = colors.dangerSoft
            foreground = colors.danger
            icon = DropIcons.Error
            label = "خطا"
        }
        SyncStatus.WAITING_AUTH -> {
            background = colors.warnSoft
            foreground = colors.warn
            icon = DropIcons.Lock
            label = "نیاز به ورود"
        }
        SyncStatus.DRAFT -> {
            background = colors.infoSoft
            foreground = colors.brand300
            icon = DropIcons.Edit
            label = "پیش‌نویس"
        }
        SyncStatus.NONE -> return
    }

    // بج‌های pending/applied/conflict نباید یک انیمیشن بی‌نهایت و recomposition
    // ۶۰fps داشته باشند؛ چرخش فقط برای عملیات واقعاً در حال ارسال لازم است.
    val rotation = if (status == SyncStatus.SENDING) SendingSyncRotation() else 0f

    Surface(
        shape = RoundedCornerShape(Dimens.RadiusBadge),
        color = background,
        contentColor = foreground,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 22.dp)
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier
                    .size(11.dp)
                    .then(if (status == SyncStatus.SENDING) Modifier.rotate(rotation) else Modifier)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
        }
    }
}

/** انیمیشن چرخش فقط وقتی در composition قرار می‌گیرد که ارسال واقعاً فعال باشد. */
@Composable
private fun SendingSyncRotation(): Float {
    val transition = rememberInfiniteTransition(label = "syncRotation")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1400, easing = LinearEasing)),
        label = "rotation"
    )
    return rotation
}

/**
 * شیت پایین Material 3 با رفتار استاندارد مرجع: پردهٔ مشکی، کشیدن به پایین برای
 * بسته‌شدن، بازگشت و لمس بیرون. سطح شیت تا لبهٔ صفحه و درون نوار ناوبری ادامه دارد؛
 * inset پایین فقط داخل سطح اعمال می‌شود تا متن زیر نوار سیستم نماند. در حالت fitContent
 * ارتفاع شیت به محتوای آن وابسته است و فقط در صورت سرریز از صفحه اسکرول فعال می‌شود.
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun AppSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    dismissEnabled: Boolean = true,
    fitContent: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    if (!visible) return

    val colors = LocalAppColors.current
    // confirmValueChange جلوی hidden شدن شیت را هنگام ارسال مرجوعی می‌گیرد،
    // حتی اگر callback بیرون از شیت هم فراخوانی شود.
    val dismissEnabledState = rememberUpdatedState(dismissEnabled)
    val dismissRequest = rememberUpdatedState(onDismissRequest)
    val confirmValueChange = remember {
        { value: SheetValue ->
            value != SheetValue.Hidden || dismissEnabledState.value
        }
    }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = confirmValueChange
    )
    // شیت Dialog پنجرهٔ جدا دارد؛ controller اختصاصی آن مانع تداخل با
    // فیلدهای صفحهٔ پشت شیت می‌شود.
    val sheetInputDismissController = remember { InputDismissController() }
    val sheetScrollState = rememberScrollState()
    val sheetShape = RoundedCornerShape(
        topStart = Dimens.RadiusSheet,
        topEnd = Dimens.RadiusSheet
    )

    ModalBottomSheet(
        // Keep the latest callback for scrim/swipe dismissal; AppRoot also
        // guards the non-idempotent InvoiceReturn submission. Back is handled
        // in this dialog's own dispatcher below.
        onDismissRequest = { dismissRequest.value() },
        // Do not put heightIn here: Material uses the incoming constraints for
        // its Hidden/Expanded anchors, and a 600dp outer cap would make those
        // anchors screen-height dependent instead of bottom-aligned.
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (fitContent) {
                    // Keep the status-bar strip visible; the sheet can still grow
                    // to the content height without covering the system bar.
                    Modifier.windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Top)
                    )
                } else {
                    Modifier
                }
            ),
        sheetState = sheetState,
        sheetMaxWidth = Dp.Unspecified,
        shape = sheetShape,
        containerColor = colors.background,
        contentColor = colors.text,
        tonalElevation = 0.dp,
        scrimColor = Color(0xA6000000),
        dragHandle = { SheetDragHandle(color = colors.border2) },
        // The handle is outside the content slot. In regular mode the bottom
        // safe-drawing inset is applied inside the 600dp content cap. In
        // fitContent mode the same inset is applied without imposing that cap.
        contentWindowInsets = { WindowInsets(0) },
        // Material has a separate predictive-back callback on Android 13+.
        // Disable that callback and handle back in this dialog's dispatcher so
        // a focused text field can consume the first press and then continue
        // to the sheet/stage handler. Swipe and scrim still use SheetState's
        // confirmValueChange guard below.
        properties = ModalBottomSheetProperties(
            shouldDismissOnBackPress = false
        )
    ) {
        val sheetScope = rememberCoroutineScope()
        val sheetDispatcherOwner = LocalOnBackPressedDispatcherOwner.current
        val sheetBackCallback = remember(sheetDispatcherOwner, sheetState) {
            object : OnBackPressedCallback(false) {
                override fun handleOnBackPressed() {
                    if (!dismissEnabledState.value ||
                        sheetState.targetValue == SheetValue.Hidden
                    ) return
                    sheetScope.launch { sheetState.hide() }.invokeOnCompletion {
                        if (!sheetState.isVisible) {
                            dismissRequest.value()
                        }
                    }
                }
            }
        }
        SideEffect {
            // SheetState.targetValue is not a composition-state contract. Keep
            // the callback enabled for the sheet's lifetime and guard Hidden
            // inside handleOnBackPressed instead of missing the initial show.
            sheetBackCallback.isEnabled = dismissEnabledState.value
        }
        DisposableEffect(sheetDispatcherOwner, sheetBackCallback) {
            // ModalBottomSheet gives its content the Activity lifecycle but the
            // Dialog dispatcher. Register with the dispatcher's own owner so
            // the callback is active in the correct window.
            sheetDispatcherOwner?.let { owner ->
                owner.onBackPressedDispatcher.addCallback(owner, sheetBackCallback)
            }
            onDispose { sheetBackCallback.remove() }
        }
        KeepSheetWindowEdgeToEdge(colors.background)
        CompositionLocalProvider(
            LocalInputDismissController provides sheetInputDismissController
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .dismissKeyboardOnOutsideTap(sheetInputDismissController)
                    .then(
                        if (fitContent) {
                            // No fixed height cap: the sheet wraps its content. The
                            // scroll modifier only gets a range when content exceeds
                            // the available screen constraints.
                            Modifier
                        } else {
                            Modifier.heightIn(max = 600.dp - 26.dp)
                        }
                    )
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
                    )
                    .padding(bottom = 22.dp, start = 20.dp, end = 20.dp)
            ) {
                // maxValue starts as Int.MAX_VALUE; wait for the first measurement
                // so fitContent does not intercept drags when there is no overflow.
                val scrollEnabled = !fitContent ||
                    (sheetScrollState.maxValue > 0 && sheetScrollState.maxValue != Int.MAX_VALUE)
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(
                            state = sheetScrollState,
                            enabled = scrollEnabled
                        ),
                    content = content
                )
            }
        }
    }
}

/** دستگیرهٔ مرجع ۴۰×۴ با همان فضای بالا و پایین. */
@Composable
private fun SheetDragHandle(color: Color) {
    Box(
        modifier = Modifier
            .padding(top = 10.dp, bottom = 12.dp)
            .size(width = 40.dp, height = 4.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(color)
    )
}

/**
 * پنجرهٔ dialog شیت را edge-to-edge نگه می‌دارد و contrast scrim اندروید ۱۵+
 * را خاموش می‌کند تا نوار ناوبری شفاف، رنگ سطح شیت را نشان دهد.
 */
@Composable
private fun KeepSheetWindowEdgeToEdge(color: Color) {
    val view = LocalView.current
    SideEffect {
        val window = findDialogWindow(view) ?: return@SideEffect
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            // The status bar is behind the dark scrim; navigation icons sit on
            // the sheet surface and must contrast with its current theme color.
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = color.luminance() > 0.5f
        }
    }
}

/** LocalView در نسخه‌های Compose می‌تواند ریشه یا فرزند DialogLayout باشد. */
private fun findDialogWindow(view: View): Window? {
    var current: View? = view
    while (current != null) {
        val currentView = current
        (currentView as? DialogWindowProvider)?.let { return it.window }
        current = currentView.parent as? View
    }
    return null
}

/** هدر شیت — معادل .sheet-header */
@Composable
fun SheetHeader(
    title: String,
    subtitle: String? = null,
    onClose: () -> Unit,
    icon: ImageVector? = null
) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            IconTile(icon = icon, size = 33.dp, iconSize = 17.dp)
            Spacer(modifier = Modifier.width(9.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 15.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = colors.text
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        lineHeight = 13.sp
                    ),
                    color = colors.text3,
                    maxLines = 2
                )
            }
        }
        // دکمهٔ بستن شیت — عین ✕ مرجع: بدون پس‌زمینه، با press scale(.9)
        Box(
            modifier = Modifier
                .size(33.dp)
                .clip(RoundedCornerShape(Dimens.RadiusChip))
                .bouncyClick(scale = 0.9f, onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = DropIcons.Close,
                contentDescription = "بستن",
                tint = colors.text2,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** پیام لحظه‌ای — پورت مستقیم .toast مرجع: بالای صفحه (‏top:81px‎)،
 * عرض ۲۴۰، پدینگ ‎11/8‎، شعاع ۱۶، پس‌زمینهٔ تیره با متن روشنِ وسط‌چین،
 * انیمیشن ‎2.2s‎ (ورود ۱۲٪، ماندن، خروج). رنگ با سرمه‌ای برند جایگزین شده است.
 * Success/Error بازخورد لمسی متناسب هم می‌گیرند (قرارداد HIG: بازخورد نتیجه)،
 * Info خنثی و بی‌لرزش می‌ماند تا بازخورد بی‌معنا کاربر را بی‌حس نکند.
 */
@Composable
fun AppToast(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    kind: com.hydro.salimvand.state.ToastKind = com.hydro.salimvand.state.ToastKind.Info
) {
    val haptics = rememberAppHaptics()
    LaunchedEffect(message, kind) {
        if (message == null) return@LaunchedEffect
        when (kind) {
            com.hydro.salimvand.state.ToastKind.Success -> haptics.success()
            com.hydro.salimvand.state.ToastKind.Error -> haptics.error()
            com.hydro.salimvand.state.ToastKind.Info -> Unit
        }
    }
    AnimatedVisibility(
        visible = message != null,
        modifier = modifier
            .padding(horizontal = 16.dp)
            .padding(top = 81.dp),
        enter = slideInVertically(tween(durationMillis = Motion.ToastMillis, easing = Motion.WebSheet)) { -40 } +
            fadeIn(tween(durationMillis = Motion.FadeInMillis)),
        exit = slideOutVertically(tween(durationMillis = 300, easing = Motion.WebSheet)) { -40 } +
            fadeOut(tween(durationMillis = Motion.FadeInMillis))
    ) {
        Surface(
            shape = RoundedCornerShape(Dimens.RadiusToast),
            color = Zeynx.ToastBg,
            contentColor = Zeynx.ToastText,
            shadowElevation = 18.dp,
            tonalElevation = 0.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = message.orEmpty(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = Zeynx.ToastText,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 3
                )
            }
        }
    }

    LaunchedEffect(message) {
        if (message != null) {
            delay(Motion.ToastMillis.toLong())
            onDismiss()
        }
    }
}

/** ورود نرم برای محتوای صفحه‌ها — عین anim-up مرجع: از ‎+22px‎، ‏.7s با WebSheet. */
@Composable
fun PageEnter(
    entranceKey: String,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .webEnter(
                entranceKey = entranceKey,
                durationMillis = Motion.UpMillis,
                fromY = Motion.UpOffset.dp,
                easing = Motion.WebSheet
            )
    ) {
        content()
    }
}
