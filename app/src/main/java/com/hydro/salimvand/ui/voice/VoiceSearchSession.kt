package com.hydro.salimvand.ui.voice

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * وضعیت مشترک جست‌وجوی صوتی برای سرچ‌باکس و دکمهٔ میکروفون ناوبری.
 * کنترلگر Android در این کلاس نگه داشته می‌شود تا با عوض شدن تب از بین نرود.
 */
class VoiceSearchSession(context: Context) {
    var listening by mutableStateOf(false)
        private set
    var partial by mutableStateOf("")
        private set
    var error by mutableStateOf<String?>(null)
        private set
    /** متن خام نهایی؛ ProductsScreen آن را به عبارت جست‌وجو تبدیل می‌کند. */
    var result by mutableStateOf<String?>(null)
        private set

    private val controller = VoiceSearchController(
        context,
        object : VoiceSearchController.Listener {
            override fun onListeningChanged(value: Boolean) {
                listening = value
                if (!value) partial = ""
            }

            override fun onPartial(text: String) {
                // پس از رها کردن، partialِ دیررس نباید pill ناوبری را دوباره فعال کند.
                if (listening) partial = text
            }

            override fun onResult(text: String) {
                error = null
                partial = ""
                result = text
            }

            override fun onError(message: String) {
                partial = ""
                error = message
            }
        }
    )

    val available: Boolean get() = controller.available

    fun start() {
        if (listening) return
        error = null
        result = null
        partial = ""
        controller.start()
    }

    /** با رها کردن دکمه، recognition نهایی را تمام می‌کند تا متن تشخیص‌داده‌شده استفاده شود. */
    fun stop() {
        if (listening) controller.stop()
        partial = ""
    }

    fun cancel() {
        controller.cancel()
        partial = ""
    }

    fun release() {
        controller.release()
        listening = false
        partial = ""
    }

    fun clearResult() {
        result = null
    }

    fun clearError() {
        error = null
    }

    fun showError(message: String) {
        error = message
    }
}
