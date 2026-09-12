package com.hydro.salimvand.state

/**
 * آیا برنامه در جلوی صفحه است؟
 *
 * برای جلوگیری از نوسازیِ بیهوده هنگامی که برنامه در پس‌زمینه است
 * (نوسازی پیوسته فقط زمانی انجام می‌شود که کاربر برنامه را باز دارد).
 */
object AppForeground {
    @Volatile
    var visible: Boolean = false
}
