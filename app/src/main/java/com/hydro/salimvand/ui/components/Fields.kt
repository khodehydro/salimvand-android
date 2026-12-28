package com.hydro.salimvand.ui.components
import com.hydro.salimvand.ui.icons.DropIcons

import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreInterceptKeyBeforeSoftKeyboard
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import com.hydro.salimvand.R
import com.hydro.salimvand.data.Product
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion
import com.hydro.salimvand.util.fa

/** فیلد متنی — معادل .search-field و فرم‌های پنل وب */
@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    leadingIcon: ImageVector? = null,
    isError: Boolean = false,
    errorText: String? = null,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    maxLines: Int = 1,
    trailing: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    shape: Shape = RoundedCornerShape(Dimens.RadiusControl),
    /** رنگ سطح فیلد؛ خالی = رنگ استاندارد (برای فیلد جست‌وجوی توپُر iOS-گونه) */
    containerColor: Color? = null,
    /** حاشیهٔ فیلد؛ فیلد جست‌وجوی کپسولی iOS-گونه بدون حاشیه است */
    showBorder: Boolean = true,
    /** با فشردن Enter/تمام؛ برای ورود دستی کد یا تأیید فرم استفاده می‌شود. */
    onDone: (() -> Unit)? = null
) {
    val colors = LocalAppColors.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val inputDismissController = LocalInputDismissController.current
    val inputFieldRegistration = remember { InputFieldRegistration() }
    DisposableEffect(inputDismissController) {
        inputDismissController?.registerTextInput(inputFieldRegistration)
        onDispose { inputDismissController?.unregisterTextInput(inputFieldRegistration) }
    }
    // State قابل‌دسترسی برای callback بک نگه داشته می‌شود؛ callback نباید با هر
    // recomposition به اول صف برگردد یا وضعیت فوکوس را از دست بدهد.
    val focusedState = remember { mutableStateOf(false) }
    val focused = focusedState.value
    val backCallback = rememberTextFieldBackCallback(focusedState)
    // یک قرارداد مرکزی برای تمام فرم‌های برنامه: با focus گرفتن هر فیلد، نزدیک‌ترین
    // والد scrollable آن فیلد را بالای کیبورد می‌آورد (صفحه یا AppSheet).
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val coroutineScope = rememberCoroutineScope()
    val borderColor by animateColorAsState(
        targetValue = when {
            isError -> colors.danger
            focused -> colors.primary
            else -> colors.border
        },
        animationSpec = Motion.Color,
        label = "fieldBorder"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .registerInputField(inputFieldRegistration)
            .bringIntoViewRequester(bringIntoViewRequester)
            .onPreInterceptKeyBeforeSoftKeyboard { event ->
                // با کیبورد باز، رویداد Back قبل از dispatcher به IME می‌رسد.
                // روی KeyUp اقدام می‌کنیم تا KeyDown و KeyUp یک back واحد باشند.
                if (event.key == Key.Back && focusedState.value) {
                    if (event.type == KeyEventType.KeyUp) {
                        backCallback.handleOnBackPressed()
                    }
                    true
                } else {
                    false
                }
            }
    ) {
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.text2,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        Surface(
            shape = shape,
            color = containerColor ?: if (enabled) colors.surface else colors.surface2,
            border = if (showBorder) BorderStroke(1.dp, borderColor) else null,
            contentColor = colors.text
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 42.dp)
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = if (focused) colors.primary else colors.text3,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    if (value.isEmpty() && placeholder != null) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.text3,
                            maxLines = 1
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged {
                                focusedState.value = it.isFocused
                                if (it.isFocused) {
                                    coroutineScope.launch {
                                        bringIntoViewRequester.bringIntoView()
                                    }
                                } else {
                                    // با clearFocus از لمس بیرون یا change focus،
                                    // کیبورد هم بلافاصله بسته می‌شود.
                                    keyboardController?.hide()
                                }
                            },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.text),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = keyboardType,
                            imeAction = if (onDone != null) ImeAction.Done else ImeAction.Default
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { onDone?.invoke() },
                            onGo = { onDone?.invoke() }
                        ),
                        enabled = enabled,
                        visualTransformation = visualTransformation,
                        singleLine = singleLine,
                        maxLines = if (singleLine) 1 else maxLines,
                        cursorBrush = SolidColor(colors.primary)
                    )
                }
                if (trailing != null) {
                    trailing()
                }
            }
        }
        if (isError && errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.labelSmall,
                color = colors.danger,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
        }
    }
}

/**
 * بک یک فیلد فوکوس‌شده، قبل از اینکه IME یا شیت آن را مصرف کند.
 *
 * callback روی dispatcher پنجرهٔ فعلی (Activity یا Dialog شیت) ثبت می‌شود.
 * اولین back فقط فوکوس و کیبورد را می‌بندد و توسط همین callback مصرف می‌شود؛
 * بنابراین navigation به عقب فقط برای back بعدی یا زمانی که ورودی فعال نیست انجام می‌شود.
 */
@Composable
private fun rememberTextFieldBackCallback(
    focusedState: MutableState<Boolean>
): OnBackPressedCallback {
    val dispatcherOwner = LocalOnBackPressedDispatcherOwner.current
    val dispatcher = dispatcherOwner?.onBackPressedDispatcher
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val currentKeyboardController = rememberUpdatedState(keyboardController)
    val currentFocusManager = rememberUpdatedState(focusManager)
    val handlingBack = remember { mutableStateOf(false) }

    val callback = remember(dispatcher) {
        object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                if (!focusedState.value || handlingBack.value) return
                handlingBack.value = true
                // بعد از مصرف back اول، callback غیرفعال می‌ماند تا back بعدی
                // به navigation برسد؛ با focus دوباره توسط SideEffect فعال می‌شود.
                isEnabled = false
                try {
                    // return از handleOnBackPressed یعنی event توسط فیلد مصرف
                    // شده است؛ نباید dispatcher را برای navigation فراخوانی کنیم.
                    focusedState.value = false
                    currentKeyboardController.value?.hide()
                    currentFocusManager.value.clearFocus()
                } finally {
                    handlingBack.value = false
                }
            }
        }
    }

    DisposableEffect(dispatcherOwner, callback, focusedState.value) {
        // Use the same owner as the dispatcher. This matters inside a
        // ModalBottomSheet, whose Dialog has its own dispatcher/lifecycle.
        // Re-register on focus change so this callback stays ahead of older
        // screen/sheet handlers when the user starts editing.
        dispatcherOwner?.let { owner ->
            owner.onBackPressedDispatcher.addCallback(owner, callback)
        }
        onDispose { callback.remove() }
    }
    SideEffect {
        callback.isEnabled = focusedState.value && !handlingBack.value
    }
    return callback
}

/**
 * فیلد جست‌وجوی iOS-گونه: کپسول کامل (قرارداد UISearchTextField) توپُر روی
 * رنگ ثانویهٔ گروه و بدون حاشیه — روی یک سطح هم‌رنگ، فیلد به‌جای خطِ دور
 * با «پُر بودن» از پس‌زمینه جدا می‌شود.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    leadingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    onDone: (() -> Unit)? = null
) {
    val colors = LocalAppColors.current
    AppTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailing = trailing,
        enabled = enabled,
        keyboardType = keyboardType,
        onDone = onDone,
        shape = RoundedCornerShape(Dimens.RadiusControl),
        containerColor = colors.surface,
        showBorder = false
    )
}

/** کم/زیاد کنندهٔ عدد — معادل .quantity */
@Composable
fun QuantityStepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    min: Int = 1,
    max: Int = 9999,
    buttonSize: androidx.compose.ui.unit.Dp = 32.dp
) {
    val colors = LocalAppColors.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SquareIconButton(
            icon = DropIcons.Minus,
            onClick = { if (value > min) onValueChange(value - 1) },
            enabled = value > min,
            size = buttonSize,
            contentDescription = "کاهش"
        )
        Text(
            text = value.fa(),
            style = MaterialTheme.typography.titleSmall,
            color = colors.text,
            textAlign = TextAlign.Center,
            modifier = androidx.compose.ui.Modifier.width(34.dp)
        )
        SquareIconButton(
            icon = DropIcons.Plus,
            onClick = { if (value < max) onValueChange(value + 1) },
            enabled = value < max,
            size = buttonSize,
            contentDescription = "افزایش"
        )
    }
}

/** نمایش عدد بزرگ با برچسب — معادل .stock-value */
@Composable
fun ValueWithLabel(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    valueColor: Color = LocalAppColors.current.text
) {
    val colors = LocalAppColors.current
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = valueColor)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = colors.text3)
    }
}

/**
 * thumbnail یکپارچهٔ کالا برای جریان‌های فروش.
 *
 * در صورت نبود تصویر (یا خطای Coil) placeholder ثابت نمایش داده می‌شود تا اندازهٔ
 * سطر و محل متن/قیمت هنگام بارگذاری جابه‌جا نشود. pendingImagePath هم برای محصولی
 * که هنوز تصویرش در صف آپلود است قابل نمایش است.
 */
@Composable
fun ProductImageThumbnail(
    product: Product,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    fallbackIcon: ImageVector = DropIcons.Image
) {
    val colors = LocalAppColors.current
    // فاز ۳: فهرست/گرید اول نسخهٔ ۴۰۰px (thumbUrl) را بار می‌کند؛ اگر thumb روی
    // سرور نبود (تصویر قدیمی بدون small.webp → 404) خودکار به imageUrl کامل
    // برمی‌گردیم. pendingImagePath فایل محلی draft است.
    val thumb = product.thumbUrl.ifBlank { product.pendingImagePath }
    var imageModel by remember(product.id, product.thumbUrl, product.imageUrl) {
        mutableStateOf(thumb)
    }
    val shape = RoundedCornerShape(Dimens.RadiusThumb)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .border(1.dp, colors.border, shape)
            .background(colors.surface2),
        contentAlignment = Alignment.Center
    ) {
        if (imageModel.isBlank()) {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = null,
                tint = colors.brand500,
                modifier = Modifier.size(size * 0.48f)
            )
        } else {
            AsyncImage(
                model = imageModel,
                contentDescription = "تصویر ${product.name}",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                placeholder = painterResource(R.drawable.product_placeholder),
                error = painterResource(R.drawable.product_placeholder),
                onError = {
                    // thumb روی سرور نبود (تصویر قدیمی بدون small.webp) → تصویر کامل
                    if (imageModel != product.imageUrl && product.imageUrl.isNotBlank()) {
                        imageModel = product.imageUrl
                    }
                }
            )
        }
    }
}

/** پس‌زمینهٔ گرادیانی برای thumb محصول */
@Composable
fun radialThumbBrush(base: Color, accent: Color): Brush =
    Brush.radialGradient(0f to accent, 0.65f to base)

/** فاصلهٔ عمودی کمکی */
@Composable
fun VerticalGap(height: androidx.compose.ui.unit.Dp) {
    Spacer(modifier = Modifier.size(height))
}
