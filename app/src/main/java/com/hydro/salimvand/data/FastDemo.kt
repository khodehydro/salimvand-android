package com.hydro.salimvand.data

import android.content.Context
import com.hydro.salimvand.BuildConfig

/**
 * انتخاب ماندگار نمای سریع آفلاین، بدون نیاز به حساب یا اتصال سرور.
 *
 * Build type `fastDemo` به‌صورت پیش‌فرض demo را فعال می‌کند. برای اینکه
 * preference یک build با build دیگر تداخل نکند، کلید جداگانه‌ای استفاده می‌شود؛
 * بنابراین سوییچ runtime در هر variant همچنان کار می‌کند.
 */
object FastDemo {
    private const val PreferencesName = "salimvand_fast_demo"
    private const val EnabledKey = "enabled"
    private const val BuildVariantEnabledKey = "enabled_fast_demo_build"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PreferencesName, Context.MODE_PRIVATE)
            .getBoolean(preferenceKey(), BuildConfig.FAST_DEMO)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PreferencesName, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(preferenceKey(), enabled)
            .apply()
    }

    private fun preferenceKey(): String =
        if (BuildConfig.FAST_DEMO) BuildVariantEnabledKey else EnabledKey
}
