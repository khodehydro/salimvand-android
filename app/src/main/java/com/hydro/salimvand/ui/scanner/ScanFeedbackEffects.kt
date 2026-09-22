package com.hydro.salimvand.ui.scanner

import android.app.Activity
import android.app.Application
import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator

/**
 * بازخورد اسکن مثل بارکدخوان فروشگاهی: بوق کوتاه + لرزش.
 *
 * صدا با ToneGenerator ساخته می‌شود (بدون فایل صوتی و بدون وابستگی جدید) و لرزش
 * با VibrationEffect. هر دو در نبود سخت‌افزار بی‌صدا رد می‌شوند؛ اسکن هیچ‌وقت به
 * خاطر بازخورد خراب نمی‌شود.
 */
class ScanFeedbackEffects(context: Context) {

    private val vibrator: Vibrator? =
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator

    private val tone: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 80)
    } catch (_: Exception) {
        null
    }

    /** لحظهٔ خواندن کد: لرزش کوتاه (فوری و بی‌صدا تا نتیجه معلوم شود) */
    fun onCaptured() {
        vibrate(45)
    }

    /** کالا به فاکتور اضافه شد: بوق کوتاه */
    fun onAccepted() {
        play(ToneGenerator.TONE_PROP_BEEP, 110)
    }

    /** کالا پیدا نشد / سقف موجودی: دو بوق و لرزش دوتایی */
    fun onRejected() {
        play(ToneGenerator.TONE_PROP_NACK, 240)
        vibrate(60, pattern = true)
    }

    fun release() {
        try {
            tone?.release()
        } catch (_: Exception) {
            // نادیده
        }
    }

    private fun play(toneType: Int, durationMs: Int) {
        try {
            tone?.startTone(toneType, durationMs)
        } catch (_: Exception) {
            // بدون صدا ادامه بده
        }
    }

    private fun vibrate(durationMs: Long, pattern: Boolean = false) {
        val device = vibrator ?: return
        if (!device.hasVibrator()) return
        try {
            val effect = if (pattern) {
                VibrationEffect.createWaveform(longArrayOf(0, durationMs, 90, durationMs), -1)
            } else {
                VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
            }
            device.vibrate(effect)
        } catch (_: Exception) {
            // نادیده
        }
    }
}

/**
 * توقف دوربین وقتی برنامه به پس‌زمینه می‌رود و شروع دوباره در بازگشت.
 *
 * از ActivityLifecycleCallbacks خود اندروید استفاده می‌کند تا نیازی به
 * lifecycle-runtime-compose نباشد.
 */
class ActivityLifecycleWatcher(
    context: Context,
    private val onResume: () -> Unit,
    private val onPause: () -> Unit
) {

    private val application: Application? = context.applicationContext as? Application

    private val callbacks = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityResumed(activity: Activity) = onResume()
        override fun onActivityPaused(activity: Activity) = onPause()

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityStarted(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    fun register() {
        application?.registerActivityLifecycleCallbacks(callbacks)
    }

    fun release() {
        application?.unregisterActivityLifecycleCallbacks(callbacks)
    }
}
