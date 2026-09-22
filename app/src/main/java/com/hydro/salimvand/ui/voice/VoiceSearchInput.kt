package com.hydro.salimvand.ui.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * ورودی صوتی تک‌عبارتی برای جست‌وجو (میکروفون سرچ‌باکس).
 *
 * برخلاف دیکتهٔ اقلام فاکتور (VoiceOrderSheet) که میکروفونش پیوسته باز می‌ماند و
 * چند قلم را پشت‌سرهم می‌گیرد، اینجا فقط یک عبارت شنیده می‌شود: کاربر می‌گوید
 * «لنت ترمز پراید» و نتیجه در سرچ‌باکس می‌نشیند. متن ناتمام هم لحظه‌به‌لحظه گزارش
 * می‌شود تا کاربر ببیند چه شنیده می‌شود.
 *
 * تمام فراخوانی‌ها باید از رشتهٔ اصلی انجام شود (مثل خود SpeechRecognizer).
 */
class VoiceSearchController(
    context: Context,
    private val listener: Listener
) {

    interface Listener {
        /** وضعیت میکروفون (روشن/خاموش) — برای رنگ دکمه */
        fun onListeningChanged(listening: Boolean)
        /** متن ناتمام؛ برای نمایش زنده */
        fun onPartial(text: String)
        /** عبارت نهایی شنیده‌شده */
        fun onResult(text: String)
        /** خطای قابل‌نمایش به کاربر */
        fun onError(message: String)
    }

    private val recognizer: SpeechRecognizer? = if (SpeechRecognizer.isRecognitionAvailable(context)) {
        SpeechRecognizer.createSpeechRecognizer(context)
    } else null

    /** دوربین/میکروفون در دسترس نیست — برای پیام راهنما */
    val available: Boolean get() = recognizer != null

    var isListening: Boolean = false
        private set

    /** شروع یک نوبت شنیدن؛ اگر مشغول باشد اول متوقف می‌شود */
    fun start() {
        val rec = recognizer ?: run {
            listener.onError("تشخیص گفتار روی این دستگاه در دسترس نیست.")
            return
        }
        if (isListening) rec.cancel()
        listener.onPartial("")
        rec.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                isListening = false
                listener.onListeningChanged(false)
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                if (text.isBlank()) {
                    listener.onError("چیزی شنیده نشد؛ دوباره بگویید.")
                } else {
                    listener.onResult(text)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                if (text.isNotBlank()) listener.onPartial(text)
            }

            override fun onError(error: Int) {
                isListening = false
                listener.onListeningChanged(false)
                val message = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "چیزی شنیده نشد؛ دوباره بگویید."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "دسترسی میکروفون داده نشده است."
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "تشخیص گفتار به اینترنت نیاز دارد."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "تشخیص گفتار مشغول است؛ لحظه‌ای بعد بگویید."
                    else -> "خطای تشخیص گفتار (کد $error)"
                }
                listener.onError(message)
            }

            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        isListening = true
        listener.onListeningChanged(true)
        rec.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                // جست‌وجو جملهٔ کوتاه است: مکث کوتاه‌تر از دیکتهٔ اقلام فاکتور
                putExtra(
                    RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                    1500L
                )
                putExtra(
                    RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                    1200L
                )
            }
        )
    }

    /** توقف و صرف‌نظر از نتیجهٔ فعلی (یا پایان یک نوبت شنیدن) */
    fun stop() {
        isListening = false
        listener.onListeningChanged(false)
        recognizer?.stopListening()
    }

    /** لغو کامل بدون نتیجه (مثلاً هنگام بستن صفحه) */
    fun cancel() {
        isListening = false
        listener.onListeningChanged(false)
        recognizer?.cancel()
        listener.onPartial("")
    }

    fun release() {
        isListening = false
        recognizer?.destroy()
    }
}
