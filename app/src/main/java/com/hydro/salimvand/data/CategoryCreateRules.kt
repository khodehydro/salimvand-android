package com.hydro.salimvand.data

/** اعتبارسنجی محلیِ ایجاد دسته؛ پیام‌ها با متن پاسخ سرور یکسان هستند. */
object CategoryCreateRules {
    const val MIN_CODE_LENGTH = 2
    const val MAX_CODE_LENGTH = 10
    const val MAX_NAME_LENGTH = 100
    const val REQUIRED_MESSAGE = "نام و کد دسته‌بندی الزامی است"
    const val INVALID_NAME_MESSAGE = "نام دسته‌بندی باید حداکثر ۱۰۰ نویسه باشد"
    const val INVALID_CODE_MESSAGE = "کد دسته باید ۲ تا ۱۰ نویسهٔ لاتین باشد"
    const val OFFLINE_MESSAGE = "برای ایجاد دسته به اینترنت نیاز است"

    private val codePattern =
        Regex("^[A-Za-z0-9_-]{$MIN_CODE_LENGTH,$MAX_CODE_LENGTH}$")

    /** null یعنی ورودی برای ارسال آماده است. */
    fun validate(name: String, code: String): String? = when {
        name.isBlank() || code.isBlank() -> REQUIRED_MESSAGE
        name.trim().length > MAX_NAME_LENGTH -> INVALID_NAME_MESSAGE
        !codePattern.matches(code.trim()) -> INVALID_CODE_MESSAGE
        else -> null
    }

    /** سرور کد را uppercase می‌کند؛ کلاینت هم برای ثبات کش همین فرم را می‌فرستد. */
    fun normalizeCode(code: String): String = code.trim().uppercase()

    /**
     * ورودی زندهٔ فیلد کد: فقط نویسه‌های مجاز لاتین می‌مانند، سپس uppercase و
     * حداکثر ۱۰ نویسه نگه داشته می‌شود. حذف نویسه‌ها قبل از برش انجام می‌شود.
     */
    fun filterCodeInput(raw: String): String = raw
        .filter { character ->
            character in 'A'..'Z' || character in 'a'..'z' ||
                character in '0'..'9' || character == '_' || character == '-'
        }
        .take(MAX_CODE_LENGTH)
        .uppercase()
}
