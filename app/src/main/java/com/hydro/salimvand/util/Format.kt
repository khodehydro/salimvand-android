package com.hydro.salimvand.util

private const val SEPARATOR = '٬'
private val PERSIAN_DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

/** تبدیل ارقام انگلیسی به فارسی */
fun String.fa(): String = buildString(length) {
    for (char in this@fa) {
        append(if (char in '0'..'9') PERSIAN_DIGITS[char - '0'] else char)
    }
}

/** عدد با جداکنندهٔ هزارگان و ارقام فارسی */
fun Long.money(): String {
    val negative = this < 0
    val digits = kotlin.math.abs(this).toString()
    val grouped = buildString {
        digits.forEachIndexed { index, char ->
            if (index > 0 && (digits.length - index) % 3 == 0) append(SEPARATOR)
            append(char)
        }
    }
    return (if (negative) "−" else "") + grouped.fa()
}

fun Int.num(): String = toLong().money()
fun Long.num(): String = money()
fun Int.fa(): String = toLong().money()

/**
 * قرارداد پول (بک‌اند 5d71ef4): همهٔ مبالغ در دامین «ریال» نگه داشته می‌شوند
 * و «فقط در UI» به تومان تبدیل می‌گردند. money() ورودی تومان می‌گیرد؛
 * moneyRial() ورودی ریال می‌گیرد و خودش تبدیل می‌کند.
 */
fun Long.rialToTomanText(): Long = this / 10L

/** نمایش مبلغ ریالی به تومان با جداکنندهٔ هزارگان */
fun Long.moneyRial(): String = rialToTomanText().money()

/**
 * قالب ورودی مبلغ: فقط رقم را می‌پذیرد، از راست سه‌رقم سه‌رقم جدا می‌کند و
 * نتیجه را با ارقام فارسی برمی‌گرداند. مقدار در لایهٔ state همچنان با
 * [normalizeDigits] به رقم لاتینِ قابل‌ارسال به API تبدیل می‌شود.
 */
fun String.moneyInputFa(): String {
    val rawDigits = normalizeDigits().filter(Char::isDigit)
    if (rawDigits.isEmpty()) return ""
    val digits = rawDigits.trimStart('0').ifEmpty { "0" }
    val grouped = buildString(digits.length + digits.length / 3) {
        digits.forEachIndexed { index, char ->
            if (index > 0 && (digits.length - index) % 3 == 0) append(SEPARATOR)
            append(char)
        }
    }
    return grouped.fa()
}

/**
 * ورودی عددیِ تعداد (موجودی، حداقل موجودی و…): فقط رقم را می‌پذیرد و با
 * ارقام فارسی برمی‌گرداند — بدون جداکنندهٔ هزارگان چون تعداد است نه مبلغ.
 */
fun String.numInputFa(): String = normalizeDigits().filter(Char::isDigit).fa()

/** نمایش مبلغ با واحد پول */
fun Long.price(): String = "${money()} تومان"

/** ساعت به صورت فارسی (مثل ۱۴:۰۵) */
fun Long.timeFa(): String {
    val formatter = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US)
    return formatter.format(java.util.Date(this)).fa()
}

/** تاریخ به صورت فارسی (مثل ۱۴۰۳/۰۶/۲۱) */
fun Long.dateFa(): String {
    val formatter = java.text.SimpleDateFormat("yyyy/MM/dd", java.util.Locale.US)
    return formatter.format(java.util.Date(this)).fa()
}

/** تاریخ و ساعت به صورت فارسی */
fun Long.dateTimeFa(): String {
    val formatter = java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale.US)
    return formatter.format(java.util.Date(this)).fa()
}

/** تبدیل ارقام فارسی/عربی به انگلیسی برای جست‌وجو */
fun String.normalizeDigits(): String = buildString(length) {
    for (char in this@normalizeDigits) {
        append(
            when (char) {
                in '۰'..'۹' -> (char - '۰' + '0'.code).toChar()
                in '٠'..'٩' -> (char - '٠' + '0'.code).toChar()
                else -> char
            }
        )
    }
}

