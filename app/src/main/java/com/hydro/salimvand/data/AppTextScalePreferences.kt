package com.hydro.salimvand.data

import android.content.Context
import com.hydro.salimvand.util.AppTextScale

/** ذخیرهٔ محلیِ تنظیم نمایش متن؛ اطلاعات حساس نیست و به Keystore نیاز ندارد. */
class AppTextScalePreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    var textScale: Float
        get() = AppTextScale.coerce(
            preferences.getFloat(KEY_TEXT_SCALE, AppTextScale.DEFAULT)
        )
        set(value) {
            preferences.edit()
                .putFloat(KEY_TEXT_SCALE, AppTextScale.coerce(value))
                .apply()
        }

    companion object {
        private const val PREFERENCES_NAME = "salimvand_ui_preferences"
        private const val KEY_TEXT_SCALE = "text_scale"
    }
}
