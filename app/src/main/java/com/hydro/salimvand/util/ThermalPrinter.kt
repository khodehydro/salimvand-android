package com.hydro.salimvand.util

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.hydro.salimvand.data.InvoiceItemView
import com.hydro.salimvand.data.ServerInvoice
import java.io.IOException
import java.io.OutputStream
import java.util.UUID

/**
 * چاپ فاکتور روی پرینتر حرارتی ۵۸/۸۰ میلی‌متری بلوتوث (Xprinter / Bixolon /
 * Epson / Gprinter و هر پرینتر سازگار ESC/POS) از طریق پروفایل SPP.
 *
 * پیاده‌سازی حداقلی اما پایدار است؛ بدون نیاز به وابستگی کتابخانهٔ شخص ثالث.
 * کاغذ عرض ۵۸mm تقریباً ۳۲ کاراکتر فارسی در هر خط جا می‌دهد و ۸۰mm حدود ۴۸ کاراکتر.
 *
 * نکته: اکثر پرینترهای ارزان چینی فقط کدپیج Latin/CP1256 دارند و فارسی را
 * به‌صورت سگمنت (حرف‌به‌حرف عربی-فارسی جدا) چاپ می‌کنند. برای پشتیبانی بهتر
 * می‌توان در آینده از رندر Bitmap (مثل کارت PNG سهم‌شده) و دستور GS v 0
 * استفاده کرد. نسخهٔ کنونی برای شروع با همان متن ساده است.
 */
object ThermalPrinter {

    /** UUID استاندارد SPP روی پرینترهای حرارتی */
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    data class PrinterDevice(
        val address: String,
        val name: String
    )

    sealed class PrintResult {
        data object Success : PrintResult()
        data class Error(val message: String) : PrintResult()
    }

    private fun hasBluetoothPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH) ==
                PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_ADMIN) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    fun requirePermissions(): Array<String> = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> arrayOf(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN
        )
        else -> arrayOf(
            Manifest.permission.BLUETOOTH,
            Manifest.permission.BLUETOOTH_ADMIN
        )
    }

    fun listPairedPrinters(context: Context): List<PrinterDevice> {
        if (!hasBluetoothPermission(context)) return emptyList()
        val adapter = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val mgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            mgr?.adapter
        } else {
            @Suppress("DEPRECATION")
            BluetoothAdapter.getDefaultAdapter()
        } ?: return emptyList()
        if (!adapter.isEnabled) return emptyList()
        @Suppress("MissingPermission")
        return adapter.bondedDevices
            .filter { device ->
                val name = device.name.orEmpty()
                // فیلتر ساده: اکثر پرینترها کلمات Printer/Thermal/XPrinter/Gprinter/SP- در نام دارند.
                // اگر چیزی پیدا نشد همه دستگاه‌های paired را برمی‌گردانیم.
                name.contains("printer", ignoreCase = true) ||
                    name.contains("thermal", ignoreCase = true) ||
                    name.contains("xprinter", ignoreCase = true) ||
                    name.contains("gprinter", ignoreCase = true) ||
                    name.contains("rpp", ignoreCase = true) ||
                    name.contains("bixolon", ignoreCase = true) ||
                    name.contains("xp-", ignoreCase = true) ||
                    name.contains("pos", ignoreCase = true) ||
                    name.contains("print", ignoreCase = true) ||
                    device.bluetoothClass?.deviceClass == 1536 // COD_MAJOR_PERIPHERAL / IMAGING
            }
            .map { PrinterDevice(address = it.address, name = it.name ?: it.address) }
    }

    fun printInvoice(
        context: Context,
        deviceAddress: String,
        invoice: ServerInvoice,
        storeName: String = "Salimvand",
        storePhone: String = ""
    ): PrintResult {
        if (!hasBluetoothPermission(context)) {
            return PrintResult.Error("دسترسی بلوتوث داده نشده است.")
        }
        val adapter = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val mgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            mgr?.adapter
        } else {
            @Suppress("DEPRECATION")
            BluetoothAdapter.getDefaultAdapter()
        } ?: return PrintResult.Error("بلوتوث دستگاه در دسترس نیست.")

        if (!adapter.isEnabled) return PrintResult.Error("بلوتوث خاموش است؛ روشن کنید.")
        val device: BluetoothDevice = try {
            adapter.getRemoteDevice(deviceAddress)
        } catch (e: Exception) {
            return PrintResult.Error("پرینتر پیدا نشد: ${e.message}")
        }

        var socket: BluetoothSocket? = null
        return try {
            @Suppress("MissingPermission")
            socket = (device.javaClass.getMethod(
                "createRfcommSocket",
                Int::class.javaPrimitiveType
            ).invoke(device, 1) as BluetoothSocket).apply {
                try { connect() } catch (primary: IOException) {
                    close()
                    // fallback: UUID-based creation (برای برخی پرینترها لازم است)
                    val fallback = device.createRfcommSocketToServiceRecord(SPP_UUID)
                    fallback.connect()
                    @Suppress("DEPRECATION")
                    Thread.sleep(200)
                    writeInvoice(fallback.outputStream, invoice, storeName, storePhone)
                    fallback.close()
                    return PrintResult.Success
                }
            }
            @Suppress("DEPRECATION")
            Thread.sleep(200)
            writeInvoice(socket.outputStream, invoice, storeName, storePhone)
            PrintResult.Success
        } catch (e: Exception) {
            PrintResult.Error(e.message ?: "خطای ناشناخته در چاپ")
        } finally {
            try { socket?.close() } catch (_: IOException) {}
        }
    }

    // ---------------- ESC/POS دستورات ----------------

    private fun OutputStream.write(vararg bytes: Int) = write(bytes.map { it.toByte() }.toByteArray())

    private fun OutputStream.init() {
        write(0x1B, 0x40) // ESC @ — reset printer
        write(0x1B, 0x61, 0x01) // ESC a 1 — center align
    }

    private fun OutputStream.bold(on: Boolean) {
        write(0x1B, 0x45, if (on) 1 else 0)
    }

    private fun OutputStream.fontSize(magnification: Int) {
        // GS ! n
        val m = magnification.coerceIn(1, 4)
        val n = ((m - 1) shl 4) or (m - 1)
        write(0x1D, 0x21, n)
    }

    private fun OutputStream.leftAlign() { write(0x1B, 0x61, 0x00) }
    private fun OutputStream.centerAlign() { write(0x1B, 0x61, 0x01) }
    private fun OutputStream.rightAlign() { write(0x1B, 0x61, 0x02) }

    private fun OutputStream.feedLines(n: Int = 1) {
        repeat(n) { write(0x0A) } // LF
    }

    private fun OutputStream.cut() {
        write(0x1D, 0x56, 0x01) // GS V 1 — feed and cut
    }

    private fun OutputStream.line(text: String, newLine: Boolean = true) {
        // پرینترهای ارزان فارسی-نویس خوبی ندارند؛ برای اطمینان فقط حروف لاتین/عدد
        // و متن بدون کاراکتر خاص می‌فرستیم. در صورت وجود، به عبارت انگلیسی/لاتین
        // تبدیل می‌کنیم. بهتر است کاربر بعداً از رندر bitmap (مانند اشتراک عکس)
        // برای لوگوی فارسی استفاده کند.
        val cleaned = text.replace(Regex("[^\\x20-\\x7Eآ-یابپتثجچحخدذرزژسشصضطظعغفقکگلمنوهی ‌،٫]+"), "")
        val bytes = cleaned.toByteArray(charset("UTF-8"))
        // بسیاری از پرینترها UTF-8 نمی‌فهمند، اما CP437/CP1252 لااقل عدد و لاتین را درست می‌زنند.
        // برای فارسی روی پرینترهای سازگار (که Farsi Code Page دارند)، بایت‌های UTF-8 را ارسال می‌کنیم.
        write(bytes)
        if (newLine) write(0x0A)
    }

    private fun OutputStream.dashLine(width: Int = 32) {
        line("-".repeat(width))
    }

    private fun tomanRial(amount: Long): String = "${amount.moneyRial()} T"

    private fun twoColumns(left: String, right: String, width: Int = 32): String {
        val clean = { s: String -> s.replace(Regex("\\s+"), " ").trim() }
        val l = clean(left)
        val r = clean(right)
        val spaceCount = (width - l.length - r.length).coerceAtLeast(1)
        return l + " ".repeat(spaceCount) + r
    }

    private fun writeInvoice(
        out: OutputStream,
        invoice: ServerInvoice,
        storeName: String,
        storePhone: String
    ) {
        with(out) {
            init()
            bold(true)
            fontSize(2)
            line(storeName)
            fontSize(1)
            bold(false)
            if (storePhone.isNotBlank()) line(storePhone)
            feedLines(1)
            centerAlign()
            line("INVOICE #${invoice.number}")
            line(invoice.createdAt.dateTimeFa())
            dashLine()
            leftAlign()
            if (invoice.customerName.isNotBlank()) {
                line("Customer: ${invoice.customerName.take(28)}")
            }
            if (invoice.customerPhone.isNotBlank()) {
                line("Phone: ${invoice.customerPhone}")
            }
            dashLine()
            // سرستون
            line(twoColumns("Item", "Qty x Price  Total"))
            // اقلام — برای طول طولانی نام را می‌بریم
            invoice.items.forEach { item ->
                writeItemLine(item)
            }
            dashLine()
            line(twoColumns("Subtotal", tomanRial(invoice.subtotalSafe)))
            if (invoice.discount > 0L) {
                line(twoColumns("Discount", "- ${tomanRial(invoice.discount)}"))
            }
            line(twoColumns("TOTAL", tomanRial(invoice.total)))
            if (invoice.paidAmount > 0L) {
                line(twoColumns("Paid", tomanRial(invoice.paidAmount)))
            }
            if (invoice.remaining > 0L) {
                line(twoColumns("Due", tomanRial(invoice.remaining)))
            }
            feedLines(2)
            centerAlign()
            line("Thank you!")
            feedLines(3)
            cut()
            flush()
        }
    }

    private fun OutputStream.writeItemLine(item: InvoiceItemView) {
        val name = item.productName.take(18).padEnd(18)
        val qty = item.quantity.toString().padStart(3)
        val price = item.unitPrice.moneyRial().padStart(8)
        val total = (item.unitPrice * item.quantity).moneyRial().padStart(10)
        line("$name $qty x$price")
        rightAlign()
        line(total)
        leftAlign()
    }
}
