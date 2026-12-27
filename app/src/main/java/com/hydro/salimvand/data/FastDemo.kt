package com.hydro.salimvand.data

import android.content.Context

/** انتخاب ماندگار نمای سریع آفلاین، بدون نیاز به حساب یا اتصال سرور. */
object FastDemo {
    private const val PreferencesName = "salimvand_fast_demo"
    private const val EnabledKey = "enabled"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PreferencesName, Context.MODE_PRIVATE)
            .getBoolean(EnabledKey, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PreferencesName, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(EnabledKey, enabled)
            .apply()
    }
}
