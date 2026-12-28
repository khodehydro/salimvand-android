package com.hydro.salimvand.ui.sheets
import com.hydro.salimvand.ui.icons.DropIcons

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.ui.components.AppButton
import com.hydro.salimvand.ui.components.AppButtonVariant
import com.hydro.salimvand.ui.components.AppCard
import com.hydro.salimvand.ui.components.AppTextField
import com.hydro.salimvand.ui.components.QuantityStepper
import com.hydro.salimvand.ui.components.SheetHeader
import com.hydro.salimvand.ui.components.SquareIconButton
import com.hydro.salimvand.ui.scanner.ActivityLifecycleWatcher
import com.hydro.salimvand.ui.scanner.BarcodeCameraController
import com.hydro.salimvand.ui.scanner.ScanFeedbackEffects
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion
import com.hydro.salimvand.ui.theme.Zeynx
import com.hydro.salimvand.util.fa
import com.hydro.salimvand.util.moneyRial

/**
 * اسکن بارکد کالا با دوربین — مثل بارکدخوان فروشگاهی:
 * هر اسکن یک عدد به فاکتور اضافه می‌کند و اسکن تکراری تعداد همان ردیف را بیشتر
 * می‌کند. دوربین پیوسته نگاه می‌کند، بعد از هر خواندن بوق/لرزش می‌دهد و بلافاصله
 * ادامه می‌دهد؛ هیچ تأیید میانی لازم نیست. دوربین موبایل مسیر اصلی اسکن است و
 * ورود دستی کد فقط به‌عنوان گزینهٔ اختیاری در پایین قرار دارد.
 */
@Composable
fun BarcodeScanContent(state: AppState) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val lookupMode = state.barcodeScanMode == AppState.BarcodeScanMode.LOOKUP

    var cameraEnabled by remember { mutableStateOf(true) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var torchAvailable by remember { mutableStateOf(false) }
    var permissionGranted by remember { mutableStateOf(context.hasCameraPermission()) }
    var manualCode by remember { mutableStateOf("") }

    val effects = remember { ScanFeedbackEffects(context) }
    val controller = remember {
        BarcodeCameraController(
            context,
            object : BarcodeCameraController.Listener {
                override fun onBarcodeDecoded(code: String, format: String) {
                    // بازخورد فوری «کد خوانده شد»؛ نتیجهٔ افزودن جداگانه اعلام می‌شود
                    effects.onCaptured()
                    state.submitBarcode(code)
                }

                override fun onCameraFailed(message: String) {
                    cameraError = message
                }
            }
        )
    }

    // نتیجهٔ هر اسکن: بوق موفقیت یا بوق خطا
    LaunchedEffect(state.barcodeScanFeedback?.id) {
        val feedback = state.barcodeScanFeedback ?: return@LaunchedEffect
        when (feedback.status) {
            AppState.ScanStatus.ADDED,
            AppState.ScanStatus.INCREMENTED -> effects.onAccepted()

            else -> effects.onRejected()
        }
    }

    val enabledState = rememberUpdatedState(cameraEnabled)
    val permissionState = rememberUpdatedState(permissionGranted)
    val watcher = remember {
        ActivityLifecycleWatcher(
            context = context,
            onResume = {
                if (enabledState.value && permissionState.value) controller.start()
            },
            onPause = { controller.stop() }
        )
    }

    DisposableEffect(Unit) {
        watcher.register()
        onDispose {
            watcher.release()
            controller.shutdown()
            effects.release()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        if (granted) {
            cameraError = null
            cameraEnabled = true
        } else {
            cameraError = "بدون دسترسی دوربین، اسکن بارکد ممکن نیست."
        }
    }

    // شروع/توقف دوربین با تغییر اجازه یا روشن/خاموش کردن کاربر
    LaunchedEffect(cameraEnabled, permissionGranted) {
        if (cameraEnabled && permissionGranted) {
            controller.start()
            // خواندن امکانات دوربین پس از آماده شدن (کار دوربین در رشتهٔ جدا انجام می‌شود)
            for (attempt in 0 until 12) {
                if (attempt > 0) kotlinx.coroutines.delay(150)
                if (controller.torchAvailable) {
                    torchAvailable = true
                    break
                }
            }
        } else {
            controller.stop()
        }
    }

    Column {
        SheetHeader(
            title = if (lookupMode) "جست‌وجو با دوربین بارکد" else "اسکن بارکد",
            subtitle = if (lookupMode) {
                "بارکد را مقابل دوربین گوشی بگیرید تا کالا جست‌وجو شود"
            } else {
                "بارکد را مقابل دوربین گوشی بگیرید؛ اسکن تکراری تعداد همان قلم را بیشتر می‌کند"
            },
            onClose = {
                state.clearBarcodeFeedback()
                state.closeSheet()
            },
            icon = DropIcons.Scan
        )
        Spacer(modifier = Modifier.height(10.dp))

        // خلاصهٔ جلسهٔ اسکن
        AppCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(Dimens.CardPadding)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (lookupMode) {
                            "جست‌وجوی بارکد با دوربین گوشی"
                        } else if (state.barcodeScanLines.isEmpty()) {
                            "هنوز چیزی اسکن نشده"
                        } else {
                            "${state.barcodeScanLines.size.toString().fa()} قلم در فاکتور"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.text
                    )
                    Text(
                        text = if (lookupMode) {
                            "بعد از خواندن کد، نتیجه در شیت جست‌وجو نمایش داده می‌شود"
                        } else if (state.barcodeScanLines.isEmpty()) {
                            "بارکد کالا را مقابل دوربین بگیرید"
                        } else {
                            "جمع تعداد: ${state.barcodeScanQuantityTotal.toString().fa()} عدد" +
                                " • جمع مبلغ: ${state.barcodeScanLines.sumOf { it.unitPrice * it.quantity }.moneyRial()} تومان"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.text3
                    )
                }
                if (!lookupMode && state.barcodeScanBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Icon(
                    imageVector = DropIcons.Scan,
                    contentDescription = null,
                    tint = colors.brand300,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        // پیش‌نمایش دوربین
        if (permissionGranted && cameraEnabled) {
            // خط اسکن متحرک — .finder i در مرجع: رفت‌وبرگشت ۱٫۶s با ease-in-out
            val scanTransition = rememberInfiniteTransition(label = "scanLine")
            val scanProgress by scanTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = Motion.ScanMillis, easing = Motion.WebEaseInOut),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "scanLineProgress"
            )
            BoxWithConstraints(
                modifier = Modifier
                    .size(210.dp)
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(Dimens.RadiusFinder))
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                override fun onSurfaceTextureAvailable(
                                    surface: SurfaceTexture,
                                    width: Int,
                                    height: Int
                                ) {
                                    controller.attachSurface(surface)
                                }

                                override fun onSurfaceTextureSizeChanged(
                                    surface: SurfaceTexture,
                                    width: Int,
                                    height: Int
                                ) = Unit

                                override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                                    // قبل از آزاد شدن بافت، دوربین را از آن جدا می‌کنیم
                                    controller.detachSurface()
                                    return true
                                }

                                override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                            }
                        }
                    }
                )
                // قاب دیدگیر (finder) و خط اسکن متحرک — معادل .finder مرجع:
                // قاب با حاشیهٔ ۲px لایم و شعاع ۲۸، خط بین ۱۸px تا نزدیک انتها بالا و پایین می‌رود
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxSize()
                        .border(2.dp, Zeynx.LimeCard, RoundedCornerShape(Dimens.RadiusFinder))
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = 18.dp + 170.dp * scanProgress)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .height(2.dp)
                        .background(Zeynx.LimeCard)
                )
                Text(
                    text = "بارکد را داخل خط وسط نگه دارید",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(Dimens.RadiusBadge))
                        .background(Color(0x99000000))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (torchAvailable) {
                    AppButton(
                        text = if (torchOn) "خاموش کردن چراغ" else "روشن کردن چراغ",
                        onClick = { torchOn = controller.toggleTorch() },
                        icon = if (torchOn) DropIcons.BoltOff else DropIcons.Bolt,
                        variant = AppButtonVariant.Outline,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                AppButton(
                    text = "خاموش کردن دوربین",
                    onClick = { cameraEnabled = false },
                    icon = DropIcons.Close,
                    variant = AppButtonVariant.Outline,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = when {
                        !permissionGranted -> "برای اسکن با دوربین، اجازهٔ دسترسی لازم است."
                        else -> "دوربین خاموش است."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.text2
                )
                Spacer(modifier = Modifier.height(8.dp))
                AppButton(
                    text = if (!permissionGranted) "اجازهٔ دوربین" else "روشن کردن دوربین",
                    onClick = {
                        if (!permissionGranted) {
                            permissionLauncher.launch(Manifest.permission.CAMERA)
                        } else {
                            cameraError = null
                            cameraEnabled = true
                        }
                    },
                    icon = DropIcons.Scan,
                    variant = AppButtonVariant.Soft,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        cameraError?.let {
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = it, style = MaterialTheme.typography.bodySmall, color = colors.danger)
        }

        // بازخورد آخرین اسکن
        state.barcodeScanFeedback?.let { feedback ->
            Spacer(modifier = Modifier.height(10.dp))
            val accepted = feedback.status == AppState.ScanStatus.ADDED ||
                feedback.status == AppState.ScanStatus.INCREMENTED
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = if (accepted) colors.okSoft else colors.dangerSoft,
                borderColor = if (accepted) colors.ok else colors.danger
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (accepted) DropIcons.CheckCircle
                        else DropIcons.Error,
                        contentDescription = null,
                        tint = if (accepted) colors.ok else colors.danger,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(9.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = feedback.productName ?: "کالایی با کد «${feedback.code}» پیدا نشد",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when (feedback.status) {
                                AppState.ScanStatus.ADDED ->
                                    "به فاکتور اضافه شد • تعداد: ${feedback.quantity.toString().fa()}"
                                AppState.ScanStatus.INCREMENTED ->
                                    "تعداد در فاکتور: ${feedback.quantity.toString().fa()}"
                                AppState.ScanStatus.STOCK_LIMIT ->
                                    "موجودی انبار ${feedback.quantity.toString().fa()} عدد است؛ بیشتر نمی‌شود"
                                AppState.ScanStatus.OUT_OF_STOCK ->
                                    "این کالا موجودی ندارد و به فاکتور اضافه نشد"
                                AppState.ScanStatus.NOT_FOUND ->
                                    "این کد در کاتالوگ نیست؛ با «افزودن کالا» یا ساخت کالای جدید اضافه کنید"
                                AppState.ScanStatus.ERROR ->
                                    "فاکتور در حال ارسال است؛ لحظه‌ای بعد دوباره اسکن کنید"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.text2
                        )
                    }
                }
            }
        }

        // کدهای پیدانشدهٔ همین جلسه
        if (state.barcodeScanMisses.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "پیدا نشد: " + state.barcodeScanMisses.joinToString("، "),
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3
            )
        }

        // اقلام اسکن‌شدهٔ همین جلسه — برای اصلاح تعداد یا حذف
        if (!lookupMode && state.barcodeScanLines.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "اسکن‌شده‌ها",
                style = MaterialTheme.typography.titleSmall,
                color = colors.text
            )
            Spacer(modifier = Modifier.height(6.dp))
            state.barcodeScanLines.forEach { line ->
                val product = state.productById(line.productId)
                AppCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(Dimens.CardPadding)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = product?.name ?: line.productId,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${(line.unitPrice * line.quantity).moneyRial()} تومان" +
                                    (product?.barcode?.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.text3
                            )
                        }
                        QuantityStepper(
                            value = line.quantity,
                            onValueChange = { next ->
                                state.changeScannedLineQuantity(line.productId, next - line.quantity)
                            },
                            min = 0,
                            max = product?.stock?.coerceAtLeast(1) ?: 999,
                            buttonSize = 30.dp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // ورود دستی کد، فقط به‌عنوان گزینهٔ اختیاری؛ دوربین موبایل لازم و کافی است.
        AppCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "ورود دستی کد (اختیاری)",
                style = MaterialTheme.typography.titleSmall,
                color = colors.text
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "برای اسکن با گوشی، دوربین بالا کافی است؛ این کادر فقط برای وارد کردن کد به‌صورت دستی است.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.text3
            )
            Spacer(modifier = Modifier.height(8.dp))
            AppTextField(
                value = manualCode,
                onValueChange = { manualCode = it },
                placeholder = "کد بارکد…",
                leadingIcon = DropIcons.Scan,
                keyboardType = KeyboardType.Text,
                onDone = {
                    val code = manualCode.trim()
                    if (code.isNotEmpty()) {
                        manualCode = ""
                        effects.onCaptured()
                        state.submitBarcode(code)
                    }
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            AppButton(
                text = "افزودن این کد",
                onClick = {
                    val code = manualCode.trim()
                    if (code.isNotEmpty()) {
                        manualCode = ""
                        effects.onCaptured()
                        state.submitBarcode(code)
                    }
                },
                icon = DropIcons.Search,
                enabled = manualCode.trim().isNotEmpty(),
                variant = AppButtonVariant.Soft,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        AppButton(
            text = "انصراف",
            onClick = {
                state.clearBarcodeFeedback()
                state.closeSheet()
            },
            icon = DropIcons.Close,
            modifier = Modifier
                .width(160.dp)
                .align(Alignment.CenterHorizontally)
        )
    }
}

private fun Context.hasCameraPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
