package com.hydro.salimvand.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * بازخورد لمسی معنایی اپ — الگوی سه‌گانهٔ iOS:
 *
 *  - [tick]     معادل Selection: تغییر مقدار گسسته (تعویض تب، سگمنت، چیپ) — یک تیک ظریف.
 *  - [impact]   معادل Impact: جا خوردن عنصر / افزودن به سبد — ضربهٔ کوتاه.
 *  - [success]  معادل Notification.success: نتیجهٔ موفق عملیات.
 *  - [error]    معادل Notification.error: نتیجهٔ ناموفق — دو ضربهٔ پشت هم.
 *
 * Compose 1.7 (BOM فعلی) فقط دو نوع HapticFeedbackType دارد (LongPress و
 * TextHandleMove)؛ نگاشت تا زمان افزودن انواع بیشتر همین است. performHapticFeedback
 * مجوز VIBRATE لازم ندارد و در نبود سخت‌افزار/تنظیم خاموش بی‌صدا رد می‌شود.
 */
class AppHaptics private constructor(
    private val scope: CoroutineScope,
    private val feedback: HapticFeedback
) {

    private var errorJob: Job? = null

    /** تغییر مقدار گسسته — ظریف‌ترین بازخورد */
    fun tick() = perform(HapticFeedbackType.TextHandleMove)

    /** جا خوردن / تماس فیزیکی سبک */
    fun impact() = perform(HapticFeedbackType.LongPress)

    /** نتیجهٔ موفق عملیات */
    fun success() = perform(HapticFeedbackType.LongPress)

    /** نتیجهٔ ناموفق — الگوی دوتایی تا با موفقیت اشتباه نشود */
    fun error() {
        errorJob?.cancel()
        errorJob = scope.launch {
            perform(HapticFeedbackType.LongPress)
            delay(110)
            perform(HapticFeedbackType.LongPress)
        }
    }

    private fun perform(type: HapticFeedbackType) {
        try {
            feedback.performHapticFeedback(type)
        } catch (_: Exception) {
            // بازخورد لمسی هرگز نباید مسیر اصلی را بشکند
        }
    }
}

/** نمونهٔ بازخورد لمسی برای lifetime جاری composition */
@Composable
fun rememberAppHaptics(): AppHaptics {
    val feedback = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    return remember(feedback, scope) { AppHaptics(scope, feedback) }
}
