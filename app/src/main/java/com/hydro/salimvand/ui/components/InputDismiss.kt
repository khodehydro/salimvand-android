package com.hydro.salimvand.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

/**
 * محدودهٔ فیلدهای متنیِ یک پنجره را نگه می‌دارد تا لمس بیرون از هر فیلد،
 * فوکوس و کیبورد را ببندد بدون اینکه لمس دکمه‌ها یا فیلد دیگر مصرف شود.
 *
 * هر شیت/پنجره controller جدا دارد؛ بنابراین فیلدهای صفحهٔ پشت شیت با
 * مختصات مشابه، مانع بستن ورودی داخل شیت نمی‌شوند.
 */
class InputDismissController internal constructor() {
    private val _textInputFields = mutableListOf<InputFieldRegistration>()

    internal fun registerTextInput(field: InputFieldRegistration) {
        if (field !in _textInputFields) _textInputFields.add(field)
    }

    internal fun unregisterTextInput(field: InputFieldRegistration) {
        _textInputFields.remove(field)
    }

    internal fun isInsideTextInput(position: Offset): Boolean =
        _textInputFields.any { field -> field._bounds?.contains(position) == true }
}

internal class InputFieldRegistration {
    var _bounds: Rect? = null
}

val LocalInputDismissController = compositionLocalOf<InputDismissController?> { null }

/**
 * provider سراسری برای صفحه‌ها؛ شیت‌ها نیز provider جداگانهٔ خود را دارند.
 */
@Composable
fun InputDismissProvider(content: @Composable () -> Unit) {
    val controller = remember { InputDismissController() }
    CompositionLocalProvider(LocalInputDismissController provides controller) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .dismissKeyboardOnOutsideTap(controller)
        ) {
            content()
        }
    }
}

/**
 * AlertDialog با provider اختصاصی برای فیلدهای داخل slotها. Material Dialog
 * composition جدا دارد، پس provider بیرون از آن برای فیلدها کافی نیست.
 */
@Composable
fun InputDismissAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null
) {
    val controller = remember { InputDismissController() }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = inputDismissSlot(controller, confirmButton),
        dismissButton = if (dismissButton != null) {
            inputDismissSlot(controller, dismissButton)
        } else {
            null
        },
        title = if (title != null) {
            inputDismissSlot(controller, title)
        } else {
            null
        },
        text = if (text != null) {
            inputDismissSlot(controller, text)
        } else {
            null
        }
    )
}

private fun inputDismissSlot(
    controller: InputDismissController,
    content: @Composable () -> Unit
): @Composable () -> Unit = {
    InputDismissDialogSlot(controller, content)
}

@Composable
private fun InputDismissDialogSlot(
    controller: InputDismissController,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalInputDismissController provides controller) {
        Box(modifier = Modifier.dismissKeyboardOnOutsideTap(controller)) {
            content()
        }
    }
}

private class InputLayoutHolder {
    var coordinates: LayoutCoordinates? = null
}

/**
 * لمس بیرون از فیلدهای متنی را تشخیص می‌دهد، ولی event را مصرف نمی‌کند.
 * Initial pass قبل از مصرف event توسط دکمه/فیلد فرزند اجرا می‌شود؛ به همین
 * دلیل دکمه‌ها همچنان کار می‌کنند و اسکرول یا drag به عنوان tap حساب نمی‌شود.
 */
@Composable
fun Modifier.dismissKeyboardOnOutsideTap(controller: InputDismissController?): Modifier {
    if (controller == null) return this

    val layout = remember { InputLayoutHolder() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val currentFocusManager = rememberUpdatedState(focusManager)
    val currentKeyboardController = rememberUpdatedState(keyboardController)

    return this
        .onGloballyPositioned { coordinates ->
            layout.coordinates = coordinates
        }
        .pointerInput(controller) {
            val touchSlop = viewConfiguration.touchSlop
            var downPosition: Offset? = null
            var moved = false

            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull() ?: continue
                    val coordinates = layout.coordinates
                    if (coordinates == null) {
                        downPosition = null
                        moved = false
                        continue
                    }
                    val position = coordinates.localToRoot(change.position)

                    // در Compose UI 1.7 enum Cancel وجود ندارد. اگر pointer
                    // بدون release عادی لغو شود، pending tap را پاک می‌کنیم.
                    if (!change.pressed && event.type != PointerEventType.Release) {
                        downPosition = null
                        moved = false
                        continue
                    }

                    when (event.type) {
                        PointerEventType.Press -> {
                            downPosition = position
                            moved = false
                        }

                        PointerEventType.Move -> {
                            val start = downPosition
                            if (start != null) {
                                val delta = position - start
                                if (kotlin.math.abs(delta.x) > touchSlop ||
                                    kotlin.math.abs(delta.y) > touchSlop
                                ) {
                                    moved = true
                                }
                            }
                        }

                        PointerEventType.Release -> {
                            val start = downPosition
                            val delta = start?.let { position - it }
                            val isTap = start != null && !moved && delta != null &&
                                kotlin.math.abs(delta.x) <= touchSlop &&
                                kotlin.math.abs(delta.y) <= touchSlop
                            if (isTap && !controller.isInsideTextInput(position)) {
                                currentFocusManager.value.clearFocus()
                                currentKeyboardController.value?.hide()
                            }
                            downPosition = null
                            moved = false
                        }

                        else -> Unit
                    }
                }
            }
        }
}

/** modifier داخلی برای ثبت محدودهٔ visual field در controller پنجره. */
internal fun Modifier.registerInputField(
    registration: InputFieldRegistration
): Modifier = then(
    Modifier
        .onGloballyPositioned { coordinates ->
            registration._bounds = coordinates.boundsInRoot()
        }
)
