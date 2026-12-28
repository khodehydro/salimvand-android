package com.hydro.salimvand.data

/** اعتبارسنجی ورودی ایجاد آنلاین برند و تأمین‌کننده، مطابق DTOهای سرور. */
object ReferenceCreateRules {
    const val NAME_REQUIRED_MESSAGE = "نام برند و تأمین‌کننده الزامی است."
    const val SUPPLIER_NAME_TOO_LONG_MESSAGE = "نام تأمین‌کننده نباید بیش از ۱۵۰ نویسه باشد."
    const val INVALID_MOBILE_MESSAGE = "موبایل باید با 09 و ۹ رقم لاتین شروع شود."
    const val INVALID_PHONE_MESSAGE = "تلفن نباید بیش از ۳۰ نویسه باشد."
    const val OFFLINE_MESSAGE = "ایجاد برند و تأمین‌کننده فقط آنلاین و با اتصال به سرور انجام می‌شود."
    const val SUPPLIER_ROLE_MESSAGE = "این نقش اجازهٔ ایجاد تأمین‌کننده ندارد؛ نقش seller مجاز نیست."

    fun validateBrand(name: String): String? =
        if (name.isBlank()) NAME_REQUIRED_MESSAGE else null

    fun validateSupplier(name: String, mobile: String?, phone: String?): String? = when {
        name.isBlank() -> NAME_REQUIRED_MESSAGE
        name.trim().length > 150 -> SUPPLIER_NAME_TOO_LONG_MESSAGE
        !mobile.isNullOrBlank() && !isValidMobile(mobile) -> INVALID_MOBILE_MESSAGE
        !phone.isNullOrBlank() && phone.trim().length > 30 -> INVALID_PHONE_MESSAGE
        else -> null
    }

    /** ارقام فارسی/عربی را به لاتین تبدیل می‌کند؛ سرور فقط \d لاتین را می‌پذیرد. */
    fun normalizeMobile(value: String?): String {
        if (value == null) return ""
        return buildString(value.length) {
            value.forEach { char ->
                val digit = when (char) {
                    in '۰'..'۹' -> char.code - '۰'.code
                    in '٠'..'٩' -> char.code - '٠'.code
                    else -> null
                }
                append(if (digit == null) char else ('0'.code + digit).toChar())
            }
        }.trim()
    }

    fun isValidMobile(value: String): Boolean {
        val normalized = normalizeMobile(value)
        return normalized.length == 11 && normalized.startsWith("09") &&
            normalized.drop(2).all { it in '0'..'9' }
    }
}
