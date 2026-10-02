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

    /** کلید Gemini برای افزودن صوتی اقلام فاکتور — فقط در Keystore، هرگز در Room/Backup */
    var geminiApiKey: String?
        get() = prefs.getString(KEY_GEMINI, null)
        set(value) = prefs.edit { if (value.isNullOrBlank()) remove(KEY_GEMINI) else putString(KEY_GEMINI, value.trim()) }

    /** Opt-in که پیش از ارسال متن گفتار به Gemini ثبت می‌شود؛ پیش‌فرض همیشه انکار است. */
    var geminiTranscriptConsentGranted: Boolean
        get() = prefs.getBoolean(KEY_GEMINI_TRANSCRIPT_CONSENT, false)
        set(value) = prefs.edit { putBoolean(KEY_GEMINI_TRANSCRIPT_CONSENT, value) }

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
     * فقط نام کاربری برای راحتی ورود بعدی نگه داشته می‌شود.
     * قرارداد بک‌اند 5d71ef4: «رمز عبور خام هرگز ذخیره نشود» — حتی در Keystore.
     */
    var savedUsername: String?
        get() = prefs.getString(KEY_USERNAME, null)
        set(value) = prefs.edit { if (value == null) remove(KEY_USERNAME) else putString(KEY_USERNAME, value) }

    fun clearCredentials() = prefs.edit {
        remove(KEY_USERNAME)
        // پاک‌سازی مهاجرت: اگر نسخه‌های قدیمی رمز ذخیره کرده بودند
        remove(KEY_PASSWORD)
        remove(KEY_REMEMBER)
    }

    var deviceRegistered: Boolean
        get() = prefs.getBoolean(KEY_DEVICE_REGISTERED, false)
        set(value) = prefs.edit { putBoolean(KEY_DEVICE_REGISTERED, value) }

    var userName: String?
        get() = prefs.getString(KEY_USER_NAME, null)
        set(value) = prefs.edit { if (value == null) remove(KEY_USER_NAME) else putString(KEY_USER_NAME, value) }

    /** نقش کاربر از GET /auth/me (مثلاً seller/manager) — برای پیام مناسب در خطای 403 */
    var userRole: String?
        get() = prefs.getString(KEY_USER_ROLE, null)
        set(value) = prefs.edit { if (value == null) remove(KEY_USER_ROLE) else putString(KEY_USER_ROLE, value) }

    /** کلید هویتِ مالک cache (شناسهٔ سرور، یا نام کاربری نرمال‌شده برای سرور قدیمی). */
    var accountKey: String?
        get() = prefs.getString(KEY_ACCOUNT_KEY, null)
        set(value) = prefs.edit { if (value.isNullOrBlank()) remove(KEY_ACCOUNT_KEY) else putString(KEY_ACCOUNT_KEY, value.trim()) }

    fun isLoggedIn(): Boolean = !accessToken.isNullOrBlank()

    /** توکن‌ها پاک می‌شوند ولی هویت مالک cache برای تشخیص تعویض حساب حفظ می‌شود. */
    fun clearSession() = prefs.edit {
        remove(KEY_ACCESS)
        remove(KEY_REFRESH)
        remove(KEY_USER_NAME)
        remove(KEY_USER_ROLE)
        putBoolean(KEY_DEVICE_REGISTERED, false)
    }

    /** فقط پس از پاک‌سازی صریح cache همان حساب صدا زده می‌شود. */
    fun clearAccountIdentity() = prefs.edit { remove(KEY_ACCOUNT_KEY) }

    companion object {
        private const val PREFS_NAME = "salimvand_secure"
        private const val KEY_ACCESS = "access_token"
        private const val KEY_REFRESH = "refresh_token"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_DEVICE_REGISTERED = "device_registered"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_USER_ROLE = "user_role"
        private const val KEY_ACCOUNT_KEY = "account_key"
        private const val KEY_USERNAME = "saved_username"
        private const val KEY_PASSWORD = "saved_password"
        private const val KEY_REMEMBER = "remember_credentials"
        private const val KEY_GEMINI = "gemini_api_key"
        private const val KEY_GEMINI_TRANSCRIPT_CONSENT = "gemini_transcript_consent"
    }
}
