package com.hydro.salimvand.data

import android.content.Context
import com.hydro.salimvand.BuildConfig

/**
 * انتخاب ماندگار نمای سریع آفلاین برای buildهای معمولی.
 *
 * Build type `fastDemo` یک variant غیر-debuggable با دادهٔ واقعی است؛ بنابراین
 * initialization repository/API و sync در آن فعال است و حالت offline در آن استفاده
 * نمی‌شود. سوییچ runtime offline فقط در buildهای debug/release در دسترس است.
 */
object FastDemo {
    private const val PreferencesName = "salimvand_fast_demo"
    private const val EnabledKey = "enabled"

    /** آیا این APK variant غیر-debuggable با دادهٔ واقعی است؟ */
    val isRealDataBuild: Boolean = BuildConfig.FAST_DEMO

    fun isEnabled(context: Context): Boolean {
        if (isRealDataBuild) return false
        return context.getSharedPreferences(PreferencesName, Context.MODE_PRIVATE)
            .getBoolean(EnabledKey, false)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        if (isRealDataBuild) return
        context.getSharedPreferences(PreferencesName, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(EnabledKey, enabled)
            .apply()
    }
}
