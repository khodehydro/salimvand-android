package com.hydro.salimvand.data

import java.util.Locale

/** هویت حسابی که مالک cache و صف محلی این نصب است. */
internal object AccountScope {
    fun normalizeUsername(value: String): String = value.trim().lowercase(Locale.ROOT)

    fun key(userId: String, username: String): String =
        userId.trim().takeIf { it.isNotBlank() }?.let { "id:$it" }
            ?: "username:${normalizeUsername(username)}"

    fun isOwnerUnknown(
        previousKey: String?,
        previousUsername: String,
        hasLocalData: Boolean
    ): Boolean = previousKey.isNullOrBlank() && previousUsername.isBlank() && hasLocalData

    fun isDifferent(
        previousKey: String?,
        previousUsername: String,
        nextUserId: String,
        nextUsername: String
    ): Boolean {
        val oldId = previousKey?.takeIf { it.startsWith("id:") }?.removePrefix("id:").orEmpty()
        val newId = nextUserId.trim()
        if (oldId.isNotBlank() && newId.isNotBlank()) return oldId != newId

        val oldName = previousUsername.trim().takeIf { it.isNotBlank() }
            ?: previousKey?.takeIf { it.startsWith("username:") }?.removePrefix("username:").orEmpty()
        val newName = normalizeUsername(nextUsername)
        if (oldName.isNotBlank() && newName.isNotBlank()) {
            return normalizeUsername(oldName) != newName
        }
        // اگر شناسهٔ قبلی موجود است ولی API هویت تازه را نداد، محافظه‌کارانه فرض
        // نمی‌کنیم که دو نشست متعلق به یک حساب‌اند.
        return oldId.isNotBlank() && newId.isBlank() && oldName.isBlank()
    }
}
