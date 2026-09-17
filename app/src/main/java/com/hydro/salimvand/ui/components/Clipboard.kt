package com.hydro.salimvand.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

/** کپی صریح متن در clipboard سیستم؛ برای لینک‌های عمومی فاکتور. */
fun copyTextToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}
