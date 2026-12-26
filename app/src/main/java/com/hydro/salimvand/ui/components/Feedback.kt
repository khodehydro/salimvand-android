package com.hydro.salimvand.ui.components

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.data.SyncStatus
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion
import com.hydro.salimvand.ui.theme.Zeynx
import kotlinx.coroutines.delay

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
            icon = Icons.Outlined.Schedule
            label = "در انتظار ارسال"
        }
        SyncStatus.SENDING -> {
            background = colors.infoSoft
            foreground = colors.brand300
            icon = Icons.Outlined.Sync
            label = "در حال ارسال"
        }
        SyncStatus.APPLIED -> {
            background = colors.okSoft
            foreground = colors.ok
            icon = Icons.Outlined.CheckCircle
            label = "ثبت شد"
        }
        SyncStatus.CONFLICT -> {
            background = colors.warnSoft
            foreground = colors.warn
            icon = Icons.Outlined.Warning
            label = "تضاد"
        }
        SyncStatus.FAILED -> {
            background = colors.dangerSoft
            foreground = colors.danger
            icon = Icons.Outlined.ErrorOutline
            label = "خطا"
        }
        SyncStatus.WAITING_AUTH -> {
            background = colors.warnSoft
            foreground = colors.warn
            icon = Icons.Outlined.Lock
            label = "نیاز به ورود"
        }
        SyncStatus.DRAFT -> {
            background = colors.infoSoft
            foreground = colors.brand300
            icon = Icons.Outlined.Edit
            label = "پیش‌نویس"
        }
        SyncStatus.NONE -> return
    }

    // بج‌های pending/applied/conflict نباید یک انیمیشن بی‌نهایت و recomposition
    // ۶۰fps داشته باشند؛ چرخش فقط برای عملیات واقعاً در حال ارسال لازم است.
    val rotation = if (status == SyncStatus.SENDING) SendingSyncRotation() else 0f

    Surface(
        shape = RoundedCornerShape(99.dp),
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
                    .size(12.dp)
                    .then(if (status == SyncStatus.SENDING) Modifier.rotate(rotation) else Modifier)
            )
            Text(text = label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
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
 * شیت پایین — پورت مستقیم .overlay/.sheet مرجع (WalletApp): پردهٔ مشکی ‎۶۶٪‎،
 * ورود ‎.۴s‎ با ‎cubic-bezier(.2,1,.3,1)‎ از ‎translateY(100%)‎، شعاع بالا ۳۰،
 * دستگیرهٔ ‎40×4‎. رنگ بدنهٔ شیت از تم گرفته می‌شود (روشن: سفید، تیره: خاکستری روشن).
 * با حرکت ورود مرجع از پایین بالا می‌آید و با دکمهٔ بازگشت هم بسته می‌شود.
 */
@Composable
fun AppSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    BackHandler(enabled = visible) { onDismissRequest() }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(durationMillis = 250)),
            exit = fadeOut(tween(durationMillis = 250))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xA6000000))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onDismissRequest() }
            )
        }

        AnimatedVisibility(
            visible = visible,
            // AppSheet یک overlay سفارشی است، پس Material به‌صورت خودکار insetهای
            // سیستم را برایش اعمال نمی‌کند. با هر دو inset، کف شیت همیشه بالای
            // navigation bar و هنگام تایپ بالای IME می‌ایستد. Compose insetها را
            // مصرف می‌کند، بنابراین در زمان نمایش کیبورد padding دوبل نمی‌شود.
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding(),
            enter = slideInVertically(tween(durationMillis = 400, easing = Motion.WebSheet)) { it } +
                fadeIn(tween(durationMillis = 250)),
            exit = slideOutVertically(tween(durationMillis = 320, easing = Motion.WebSheet)) { it } +
                fadeOut(tween(durationMillis = 250))
        ) {
            val colors = LocalAppColors.current
            Surface(
                shape = RoundedCornerShape(
                    topStart = Dimens.RadiusSheet,
                    topEnd = Dimens.RadiusSheet
                ),
                color = colors.background,
                contentColor = colors.text,
                shadowElevation = 24.dp,
                tonalElevation = 0.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 600.dp)
                        .padding(top = 10.dp, bottom = 22.dp, start = 20.dp, end = 20.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 40.dp, height = 4.dp)
                            .align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(99.dp))
                            .background(colors.border2)
                    )
                    Spacer(modifier = Modifier.size(12.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        content = content
                    )
                }
            }
        }
    }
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
        IconButton(onClick = onClose) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "بستن",
                tint = colors.text2,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** پیام لحظه‌ای — معادل .toast */
/**
 * توست لحظه‌ای — کپسول تیرهٔ iOS-گونه با آیکون معنایی بر اساس [kind].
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
    val colors = LocalAppColors.current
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
            .padding(bottom = 128.dp),
        enter = slideInVertically(Motion.Sheet) { 40 } + fadeIn(Motion.Fade),
        exit = slideOutVertically(Motion.Sheet) { 40 } + fadeOut(Motion.Fade)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Zeynx.ToastBg,
            contentColor = Color.White,
            shadowElevation = 18.dp,
            tonalElevation = 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 13.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = when (kind) {
                        com.hydro.salimvand.state.ToastKind.Success -> Icons.Outlined.CheckCircle
                        com.hydro.salimvand.state.ToastKind.Error -> Icons.Outlined.ErrorOutline
                        com.hydro.salimvand.state.ToastKind.Info -> Icons.Outlined.Info
                    },
                    contentDescription = null,
                    tint = when (kind) {
                        com.hydro.salimvand.state.ToastKind.Success -> Color(0xFF5BD97A)
                        com.hydro.salimvand.state.ToastKind.Error -> Color(0xFFFFA9A9)
                        com.hydro.salimvand.state.ToastKind.Info -> Color(0xFFEAF2F8)
                    },
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = message.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = Zeynx.ToastText,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "بستن",
                    tint = Color.White.copy(alpha = 0.75f),
                    modifier = Modifier
                        .size(16.dp)
                        .bouncyClick(scale = 0.9f, onClick = onDismiss)
                )
            }
        }
    }

    LaunchedEffect(message) {
        if (message != null) {
            delay(3300)
            onDismiss()
        }
    }
}

/** ورود/خروج نرم برای محتوای صفحه‌ها */
@Composable
fun PageEnter(content: @Composable () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val offset by animateFloatAsState(
        targetValue = if (visible) 0f else 14f,
        animationSpec = Motion.Float,
        label = "pageEnter"
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = offset.dp)
    ) {
        content()
    }
}
