package com.hydro.salimvand.data

import android.content.Context
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.util.UUID

/**
 * نگه‌داریِ امنِ توکن‌ها و شناسهٔ دستگاه.
 *
 * طبق بخش ۳ و ۱۷ نقشهٔ راه:
 *  - توکن دسترسی، توکن Refresh، رمز عبور و کلید API هرگز در Room یا Backup ذخیره نمی‌شوند.
 *  - این کلاس از Android Keystore (از طریق EncryptedSharedPreferences) استفاده می‌کند.
 */
class SecureStore(context: Context) {

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs = EncryptedSharedPreferences.create(
        context,
        PREFS_NAME,
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    var accessToken: String?
        get() = prefs.getString(KEY_ACCESS, null)
        set(value) = prefs.edit { if (value == null) remove(KEY_ACCESS) else putString(KEY_ACCESS, value) }

    var refreshToken: String?
        get() = prefs.getString(KEY_REFRESH, null)
        set(value) = prefs.edit { if (value == null) remove(KEY_REFRESH) else putString(KEY_REFRESH, value) }

    /** شناسهٔ پایدار دستگاه — UUID تصادفی در اولین اجرا، بدون استفاده از IMEI یا شماره تلفن */
    val deviceId: String
        get() {
            val existing = prefs.getString(KEY_DEVICE_ID, null)
            if (!existing.isNullOrBlank()) return existing
            val created = "android-" + UUID.randomUUID().toString()
            prefs.edit { putString(KEY_DEVICE_ID, created) }
            return created
        }

    /**
     * نام کاربری و رمز عبور برای «ورود سریع».
     *
     * امنیت (بخش‌های ۳ و ۱۷ نقشهٔ راه): این مقادیر فقط در حافظهٔ رمزنگاری‌شدهٔ
     * Keystore نگه داشته می‌شوند — نه در Room و نه در Backup (فایل مربوطه از
     * قوانین بکاپ خارج شده است).
     */
    var savedUsername: String?
        get() = prefs.getString(KEY_USERNAME, null)
        set(value) = prefs.edit { if (value == null) remove(KEY_USERNAME) else putString(KEY_USERNAME, value) }

    var savedPassword: String?
        get() = prefs.getString(KEY_PASSWORD, null)
        set(value) = prefs.edit { if (value == null) remove(KEY_PASSWORD) else putString(KEY_PASSWORD, value) }

    /** آیا کاربر خواسته اطلاعات ورود برای دفعه‌های بعد ذخیره شود؟ */
    var rememberCredentials: Boolean
        get() = prefs.getBoolean(KEY_REMEMBER, true)
        set(value) = prefs.edit { putBoolean(KEY_REMEMBER, value) }

    fun clearCredentials() = prefs.edit {
        remove(KEY_USERNAME)
        remove(KEY_PASSWORD)
    }

    var deviceRegistered: Boolean
        get() = prefs.getBoolean(KEY_DEVICE_REGISTERED, false)
        set(value) = prefs.edit { putBoolean(KEY_DEVICE_REGISTERED, value) }

    var userName: String?
        get() = prefs.getString(KEY_USER_NAME, null)
        set(value) = prefs.edit { if (value == null) remove(KEY_USER_NAME) else putString(KEY_USER_NAME, value) }

    fun isLoggedIn(): Boolean = !accessToken.isNullOrBlank()

    fun clearSession() = prefs.edit {
        remove(KEY_ACCESS)
        remove(KEY_REFRESH)
        remove(KEY_USER_NAME)
        putBoolean(KEY_DEVICE_REGISTERED, false)
    }

    companion object {
        private const val PREFS_NAME = "salimvand_secure"
        private const val KEY_ACCESS = "access_token"
        private const val KEY_REFRESH = "refresh_token"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_DEVICE_REGISTERED = "device_registered"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_USERNAME = "saved_username"
        private const val KEY_PASSWORD = "saved_password"
        private const val KEY_REMEMBER = "remember_credentials"
    }
}
