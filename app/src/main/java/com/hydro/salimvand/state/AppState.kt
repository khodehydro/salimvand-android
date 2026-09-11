package com.hydro.salimvand.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.hydro.salimvand.data.CartLine
import com.hydro.salimvand.data.Category
import com.hydro.salimvand.data.ConflictDecision
import com.hydro.salimvand.data.Customer
import com.hydro.salimvand.data.SyncConflict
import com.hydro.salimvand.data.DemoData
import com.hydro.salimvand.data.OperationLog
import com.hydro.salimvand.data.PaymentMethod
import com.hydro.salimvand.data.Product
import com.hydro.salimvand.data.ProductDraft
import com.hydro.salimvand.data.Shelf
import com.hydro.salimvand.data.StockMode
import com.hydro.salimvand.data.StockReason
import com.hydro.salimvand.data.SyncStatus
import com.hydro.salimvand.util.money
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.random.Random

/** تب‌های اصلی اپلیکیشن — فقط سه بخش پرکاربرد */
enum class AppTab { PRODUCTS, INVOICE, CREATE }

/** شیت‌های بازشونده */
sealed class AppSheetState {
    data class Stock(val productId: String, val mode: StockMode = StockMode.RECEIVE) : AppSheetState()
    object ProductPicker : AppSheetState()
    object CustomerPicker : AppSheetState()
}

/**
 * نگه‌دارندهٔ وضعیت کل اپلیکیشن.
 *
 * نکتهٔ مهم: در این نسخه، ارسال عملیات به سرور «شبیه‌سازی» شده است تا رابط کاربری،
 * صف عملیات و وضعیت‌ها قابل تست باشند. در فاز بعد، متد [enqueue] به
 * WorkManager + POST /api/v1/sync/operations متصل می‌شود؛ قراردادها (operationId،
 * نوع عملیات، وضعیت‌ها) از همینجا تغییر نمی‌کنند.
 */
class AppState(private val scope: CoroutineScope) {

    // ---------- پوسته و ناوبری ----------
    var darkTheme by mutableStateOf(false)
        private set
    var tab by mutableStateOf(AppTab.PRODUCTS)
    var activeSheet by mutableStateOf<AppSheetState?>(null)
        private set
    var toast by mutableStateOf<String?>(null)
        private set

    // ---------- داده ----------
    var products by mutableStateOf(DemoData.products)
        private set

    val categories: List<Category> = DemoData.categories
    val shelves: List<Shelf> = DemoData.shelves
    val customers: List<Customer> = DemoData.customers

    /** صف عملیات محلی (SyncQueue) */
    val operations = mutableStateListOf<OperationLog>()

    // ---------- فاکتور ----------
    val cart = mutableStateListOf<CartLine>()
    var customer by mutableStateOf<Customer?>(null)
    var paymentMethod by mutableStateOf(PaymentMethod.CASH)
    var invoiceNotes by mutableStateOf("")
    var draftNumber by mutableStateOf<String?>(null)
        private set
    var officialNumber by mutableStateOf<String?>(null)
        private set
    var invoiceStatus by mutableStateOf(SyncStatus.NONE)
        private set
    var paymentStatus by mutableStateOf(SyncStatus.NONE)
        private set
    var lastInvoiceTotal by mutableStateOf(0L)
        private set

    /** تضادهای همگام‌سازی (بخش ۱۵ نقشهٔ راه) */
    val conflicts = mutableStateListOf<SyncConflict>()
    var isRefreshing by mutableStateOf(false)
        private set

    // ---------- شناسه‌ها ----------
    val deviceId: String = "android-${UUID.randomUUID()}"
    private var operationCounter = 0
    private var invoiceCounter = 0

    val pendingCount: Int
        get() = operations.count {
            it.status == SyncStatus.PENDING || it.status == SyncStatus.SENDING ||
                it.status == SyncStatus.CONFLICT || it.status == SyncStatus.FAILED
        }

    val cartCount: Int get() = cart.sumOf { it.quantity }
    val cartTotal: Long get() = cart.sumOf { it.unitPrice * it.quantity }

    // ---------- اقدامات عمومی ----------
    fun toggleTheme() {
        darkTheme = !darkTheme
        showToast(if (darkTheme) "پوستهٔ تاریک فعال شد." else "پوستهٔ روشن فعال شد.")
    }

    fun showToast(message: String) {
        toast = message
    }

    fun dismissToast() {
        toast = null
    }

    fun openSheet(sheet: AppSheetState) {
        activeSheet = sheet
    }

    fun closeSheet() {
        activeSheet = null
    }

    fun productById(id: String): Product? = products.firstOrNull { it.id == id }
    fun categoryById(id: String): Category? = categories.firstOrNull { it.id == id }

    // ---------- موجودی ----------
    /**
     * ثبت تغییر موجودی. هر تغییر یک Command مستقل با operationId یکتاست و
     * در Retryها همان operationId حفظ می‌شود.
     */
    fun submitStockChange(
        productId: String,
        mode: StockMode,
        quantity: Int,
        reason: StockReason,
        note: String,
        destination: String?
    ): Boolean {
        val product = productById(productId) ?: return false
        val delta = when (mode) {
            StockMode.RECEIVE -> quantity
            StockMode.ADJUST -> -quantity
            StockMode.TRANSFER -> 0
        }
        if (mode != StockMode.TRANSFER && product.stock + delta < 0) {
            showToast("موجودی نمی‌تواند منفی شود.")
            return false
        }
        val newShelf = if (mode == StockMode.TRANSFER && !destination.isNullOrBlank()) {
            destination
        } else {
            product.shelf
        }

        // نمایش خوش‌بینانهٔ محلی؛ مقدار قطعی بعد از تأیید سرور اعمال می‌شود
        updateProduct(productId) {
            it.copy(stock = it.stock + delta, shelf = newShelf, syncStatus = SyncStatus.PENDING)
        }

        val title = when (mode) {
            StockMode.RECEIVE -> "دریافت ${quantity.farsi()} ${product.unit} ${product.name}"
            StockMode.ADJUST -> "اصلاح ${quantity.farsi()} ${product.unit} ${product.name}"
            StockMode.TRANSFER -> "انتقال ${product.name} به قفسهٔ ${newShelf.farsi()}"
        }

        enqueue(mode.operationType, title) {
            updateProduct(productId) { it.copy(syncStatus = SyncStatus.APPLIED) }
            showToast("$title ثبت شد.")
            clearStatusLater(productId)
        }
        showToast("عملیات در صف همگام‌سازی قرار گرفت.")
        return true
    }

    // ---------- ایجاد محصول ----------
    fun createProduct(draft: ProductDraft): Boolean {
        val id = "local-${System.currentTimeMillis()}"
        val codeNumber = 1000 + products.size + 1
        val product = Product(
            id = id,
            name = draft.name.trim(),
            code = "PRD-$codeNumber",
            partNumber = draft.partNumber.trim().ifBlank { "—" },
            barcode = draft.barcode.trim().ifBlank { generateBarcode() },
            categoryId = draft.categoryId,
            brand = draft.brand.trim().ifBlank { "بدون برند" },
            shelf = draft.shelf.ifBlank { shelves.first().code },
            buyPrice = draft.buyPrice.filter(Char::isDigit).toLongOrNull() ?: 0L,
            sellPrice = draft.sellPrice.filter(Char::isDigit).toLongOrNull() ?: 0L,
            stock = draft.stock.filter(Char::isDigit).toIntOrNull() ?: 0,
            minStock = draft.minStock.filter(Char::isDigit).toIntOrNull() ?: 0,
            status = draft.status,
            syncStatus = SyncStatus.PENDING,
            isLocalDraft = true
        )
        products = listOf(product) + products

        enqueue("product.create", "ایجاد محصول ${product.name}") {
            updateProduct(id) { it.copy(isLocalDraft = false, syncStatus = SyncStatus.APPLIED) }
            showToast("محصول «${product.name}» در سرور ثبت شد.")
            clearStatusLater(id)
        }
        showToast("محصول جدید در صف ارسال قرار گرفت.")
        return true
    }

    // ---------- فاکتور ----------
    fun addToCart(product: Product, quantity: Int = 1) {
        val max = product.stock.coerceAtLeast(1)
        val index = cart.indexOfFirst { it.productId == product.id }
        if (index >= 0) {
            val line = cart[index]
            cart[index] = line.copy(quantity = (line.quantity + quantity).coerceAtMost(max))
        } else {
            cart.add(CartLine(product.id, quantity.coerceAtMost(max), product.sellPrice))
        }
    }

    fun setCartQuantity(productId: String, quantity: Int) {
        val index = cart.indexOfFirst { it.productId == productId }
        if (index < 0) return
        if (quantity <= 0) {
            cart.removeAt(index)
            return
        }
        val max = productById(productId)?.stock?.coerceAtLeast(1) ?: Int.MAX_VALUE
        cart[index] = cart[index].copy(quantity = quantity.coerceAtMost(max))
    }

    fun removeFromCart(productId: String) {
        cart.removeAll { it.productId == productId }
    }

    fun selectCustomer(customer: Customer) {
        this.customer = customer
        closeSheet()
        showToast("مشتری «${customer.name}» انتخاب شد.")
    }

    /**
     * ثبت فاکتور: ابتدا پیش‌نویس محلی با شمارهٔ موقت، و فقط بعد از تأیید سرور
     * شمارهٔ رسمی صادر می‌شود.
     */
    fun submitInvoice() {
        if (cart.isEmpty()) {
            showToast("سبد خرید خالی است.")
            return
        }
        if (invoiceStatus == SyncStatus.PENDING || invoiceStatus == SyncStatus.SENDING) {
            showToast("فاکتور در حال ارسال است؛ کمی صبر کنید.")
            return
        }
        invoiceCounter += 1
        val temp = "local-${deviceId.takeLast(8)}-${invoiceCounter.toString().padStart(4, '0')}"
        draftNumber = temp
        invoiceStatus = SyncStatus.PENDING
        officialNumber = null
        paymentStatus = SyncStatus.NONE
        lastInvoiceTotal = cart.sumOf { it.unitPrice * it.quantity }
        val lines = cart.toList()

        enqueue("invoice.create", "صدور فاکتور ${lines.size} قلمی") {
            invoiceStatus = SyncStatus.APPLIED
            officialNumber = "SLM-${(1400 + invoiceCounter)}-${(1000 + invoiceCounter)}"
            cart.clear()
            customer = null
            invoiceNotes = ""
            showToast("فاکتور با شمارهٔ $officialNumber صادر شد.")
            scope.launch {
                delay(3400)
                invoiceStatus = SyncStatus.NONE
                draftNumber = null
                officialNumber = null
            }
        }
        showToast("پیش‌نویس فاکتور ثبت شد؛ شمارهٔ رسمی بعد از تأیید سرور نمایش داده می‌شود.")
    }

    /**
     * پرداخت فاکتور: فقط بعد از این‌که invoice.create در سرور با موفقیت ثبت شد
     * ارسال می‌شود (بخش ۱۱ نقشهٔ راه).
     */
    fun submitPayment() {
        val number = officialNumber
        if (number == null || invoiceStatus != SyncStatus.APPLIED) {
            showToast("ابتدا باید فاکتور در سرور ثبت شود.")
            return
        }
        if (paymentStatus == SyncStatus.PENDING || paymentStatus == SyncStatus.SENDING) {
            showToast("پرداخت در حال ارسال است؛ کمی صبر کنید.")
            return
        }
        val amount = lastInvoiceTotal
        paymentStatus = SyncStatus.PENDING
        enqueue("invoice.pay", "پرداخت فاکتور $number") {
            paymentStatus = SyncStatus.APPLIED
            showToast("پرداخت ${amount.money()} تومان با روش «${paymentMethod.label}» ثبت شد.")
            scope.launch {
                delay(3400)
                paymentStatus = SyncStatus.NONE
            }
        }
    }

    // ---------- تضادها ----------
    /** ثبت یک تضاد نمونه برای تست رابط کاربری */
    fun simulateConflict() {
        val id = "conf-${System.currentTimeMillis()}"
        conflicts.add(
            0,
            SyncConflict(
                id = id,
                operationId = nextOperationId("inventory.adjust"),
                type = "inventory.adjust",
                code = "STOCK_MISMATCH",
                title = "موجودی این کالا در دستگاه دیگر تغییر کرده است",
                serverStateJson = "{\"stock\": 12, \"updatedAt\": \"${System.currentTimeMillis()}\"}"
            )
        )
        showToast("یک تضاد نمونه ثبت شد.")
    }

    /**
     * حل تضاد: تا زمانی که سرور تصمیم را نپذیرد، تضاد به‌صورت محلی resolved نمی‌شود
     * و با Last-Write-Wins ساده حل نمی‌گردد.
     */
    fun resolveConflict(id: String, decision: ConflictDecision) {
        val index = conflicts.indexOfFirst { it.id == id }
        if (index < 0) return
        if (conflicts[index].status != "open") return
        scope.launch {
            conflicts[index] = conflicts[index].copy(status = "resolving")
            delay(850)
            conflicts[index] = conflicts[index].copy(
                status = "resolved",
                resolution = decision.apiValue
            )
            showToast("تصمیم «${decision.label}» برای سرور ارسال شد.")
            delay(2600)
            conflicts.removeAll { it.id == id }
        }
    }

    // ---------- به‌روزرسانی ----------
    /** اجرای Pull تغییرات (در این نسخه شبیه‌سازی شده) */
    fun refreshProducts() {
        if (isRefreshing) return
        scope.launch {
            isRefreshing = true
            delay(950)
            isRefreshing = false
            showToast("موجودی و قیمت‌ها با سرور به‌روزرسانی شد.")
        }
    }

    // ---------- صف عملیات (شبیه‌سازی ارسال) ----------
    private fun nextOperationId(type: String): String {
        operationCounter += 1
        val suffix = type.replace('.', '-')
        return "${deviceId.takeLast(12)}-$suffix-${operationCounter.toString().padStart(6, '0')}"
    }

    private fun enqueue(type: String, title: String, onApplied: () -> Unit) {
        val operationId = nextOperationId(type)
        operations.add(0, OperationLog(operationId, type, title, SyncStatus.PENDING))
        scope.launch {
            // TODO(فاز بعد): این بخش با WorkManager و POST /api/v1/sync/operations جایگزین می‌شود.
            // operationId در تمام تلاش‌ها ثابت می‌ماند تا ارسال مجدد duplicate نسازد.
            delay(350)
            updateOperation(operationId, SyncStatus.SENDING)
            delay(950)
            onApplied()
            updateOperation(operationId, SyncStatus.APPLIED)
            delay(3000)
            operations.removeAll { it.operationId == operationId }
        }
    }

    private fun updateOperation(operationId: String, status: SyncStatus) {
        val index = operations.indexOfFirst { it.operationId == operationId }
        if (index >= 0) {
            operations[index] = operations[index].copy(status = status)
        }
    }

    private fun updateProduct(id: String, transform: (Product) -> Product) {
        products = products.map { if (it.id == id) transform(it) else it }
    }

    private fun clearStatusLater(id: String) {
        scope.launch {
            delay(2600)
            updateProduct(id) { product ->
                if (product.syncStatus == SyncStatus.APPLIED) {
                    product.copy(syncStatus = SyncStatus.NONE)
                } else {
                    product
                }
            }
        }
    }

    private fun generateBarcode(): String =
        (1..12).map { Random.nextInt(0, 10) }.joinToString("")
}

private fun Int.farsi(): String {
    val digits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    return toString().map { if (it in '0'..'9') digits[it - '0'] else it }.joinToString("")
}

private fun String.farsi(): String {
    val digits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    return map { if (it in '0'..'9') digits[it - '0'] else it }.joinToString("")
}
