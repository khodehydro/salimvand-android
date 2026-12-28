package com.hydro.salimvand.state

import com.hydro.salimvand.BuildConfig
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.hydro.salimvand.data.Brand
import com.hydro.salimvand.data.CartLine
import com.hydro.salimvand.data.CartRules
import com.hydro.salimvand.data.CategoryIcon
import com.hydro.salimvand.data.InvoiceDraftView
import com.hydro.salimvand.data.InvoicePublicLink
import com.hydro.salimvand.data.InventorySummary
import com.hydro.salimvand.data.LocationOrder
import com.hydro.salimvand.data.ReferenceCreateRules
import com.hydro.salimvand.data.PendingLocalWork
import com.hydro.salimvand.data.AccountSwitchBlockedException
import com.hydro.salimvand.data.ProductStatus
import com.hydro.salimvand.data.SecureStore
import com.hydro.salimvand.data.ShelfSyncReport
import com.hydro.salimvand.data.ShelfTargets
import com.hydro.salimvand.data.Supplier
import com.hydro.salimvand.data.ServerInvoice
import com.hydro.salimvand.data.ServiceLocator
import com.hydro.salimvand.data.StockTransaction
import com.hydro.salimvand.data.SyncRepository
import com.hydro.salimvand.data.local.ProductEntity
import com.hydro.salimvand.data.local.ServerInvoiceEntity
import com.hydro.salimvand.data.remote.ApiConfig
import com.hydro.salimvand.data.remote.ApiException
import com.hydro.salimvand.data.remote.serverMessage
import com.hydro.salimvand.data.remote.EntityMapper
import com.hydro.salimvand.data.remote.MobileProductSearchCriteria
import com.hydro.salimvand.data.remote.OperationPayloads
import com.hydro.salimvand.data.Category
import com.hydro.salimvand.data.CategoryCreateRules
import com.hydro.salimvand.data.ConflictDecision
import com.hydro.salimvand.data.Customer
import com.hydro.salimvand.data.SyncConflict
import com.hydro.salimvand.data.DemoData
import com.hydro.salimvand.data.OperationLog
import com.hydro.salimvand.data.PaymentMethod
import com.hydro.salimvand.data.Product
import com.hydro.salimvand.data.PriceHistoryEntry
import com.hydro.salimvand.data.ProductDraft
import com.hydro.salimvand.data.Shelf
import com.hydro.salimvand.data.StockMode
import com.hydro.salimvand.data.StockReason
import com.hydro.salimvand.data.SyncStatus
import com.hydro.salimvand.util.AppTextScale
import com.hydro.salimvand.util.money
import com.hydro.salimvand.util.moneyRial
import com.hydro.salimvand.util.normalizeDigits
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import com.hydro.salimvand.data.barcode.BarcodeCartRules
import com.hydro.salimvand.data.barcode.BarcodeCodes
import com.hydro.salimvand.data.local.DraftInvoiceEntity
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.UUID
import kotlin.random.Random

/** تب‌های اصلی اپلیکیشن — فقط سه بخش پرکاربرد */
enum class AppTab { PRODUCTS, INVOICE, CREATE }

/** وضعیت ورود کاربر */
enum class AuthState { LOGGED_OUT, LOGGING_IN, LOGGED_IN }

/** شیت‌های بازشونده */
sealed class AppSheetState {
    data class Stock(val productId: String, val mode: StockMode = StockMode.RECEIVE) : AppSheetState()
    object ProductPicker : AppSheetState()
    object CustomerPicker : AppSheetState()
    /** صف عملیات و تضادهای همگام‌سازی */
    object Queue : AppSheetState()
    /** جزئیات محصول (نمایش + ویرایش + تاریخچه) */
    data class ProductDetail(val productId: String) : AppSheetState()
    /** ویرایش محصول (ارسال product.update یا ادغام در product.create در صف) */
    data class EditProduct(val productId: String) : AppSheetState()
    /** تاریخچهٔ تغییرات یک قلم موجودی */
    data class Transactions(val productId: String) : AppSheetState()
    /** روند قیمت فروش یک قلم موجودی (برای مدیریت تورم) */
    data class PriceHistory(val productId: String) : AppSheetState()
    /** جست‌وجو با بارکد */
    object Barcode : AppSheetState()
    /** جزئیات فاکتور صادرشده + پرداخت مانده */
    data class InvoiceDetail(val invoiceId: String) : AppSheetState()
    /** انتخاب قلم و ثبت مرجوعی برای یک فاکتور صادرشده */
    data class InvoiceReturn(val invoiceId: String) : AppSheetState()

    /** افزودن صوتی اقلام فاکتور (میکروفون → جمینی/پارسر محلی → تطبیق با کاتالوگ) */
    object VoiceOrder : AppSheetState()
    /** اسکن بارکد کالا و افزودن به فاکتور (بارکدخوان فروشگاهی) */
    object BarcodeScan : AppSheetState()
    /** تنظیمات نمایش و اندازهٔ متن اپلیکیشن */
    object Settings : AppSheetState()
}

/**
 * نگه‌دارندهٔ وضعیت کل اپلیکیشن.
 *
 * ارسال عملیات‌ها با WorkManager و POST /api/v1/sync/operations انجام می‌شود و
 * در زمانی که برنامه جلوی صفحه است، هر ۱۵ ثانیه وضعیت با سرور مبادله می‌گردد
 * (رفتار رِیل‌تایم). قراردادها (operationId ثابت، نوع عملیات، وضعیت‌ها و تضادها)
 * مطابق نقشهٔ راه و کاتالوگ رسمی API است.
 */
/** فاصلهٔ نوسازیِ پیوسته (میلی‌ثانیه) — رفتار رِیل‌تایم هنگامی که برنامه جلوی صفحه است */
private const val REALTIME_POLL_MS = 15_000L

/** مکث تایپ‌به‌تایپ جست‌وجوی محصول طبق قرارداد endpoint (سقف نرخ ۳۰۰ درخواست/دقیقه) */
private const val MOBILE_SEARCH_DEBOUNCE_MS = 300L

@Stable
class AppState(
    private val scope: CoroutineScope,
    val fastDemo: Boolean = false,
    initialTextScale: Float = AppTextScale.DEFAULT,
    private val onTextScaleSaved: (Float) -> Unit = {}
) {

    // ---------- ناوبری ----------
    var tab by mutableStateOf(AppTab.PRODUCTS)
    /** مقیاس متن اپ؛ سیستم‌عامل و تنظیم فونت گوشی روی آن اثر نمی‌گذارند. */
    var textScale by mutableStateOf(AppTextScale.coerce(initialTextScale))
        private set
    var activeSheet by mutableStateOf<AppSheetState?>(null)
        private set
    var toast by mutableStateOf<String?>(null)
        private set
    /** نوع معنایی توست جاری — آیکون و بازخورد لمسی متناسب (بخش HIG بازخورد نتیجه) */
    var toastKind by mutableStateOf(ToastKind.Info)
        private set

    /** وضعیت فراخوانی مستقیم انتشار محصول در کانال‌ها. */
    var publishingProductId by mutableStateOf<String?>(null)
        private set
    var productPublishFeedback by mutableStateOf<String?>(null)
        private set
    private var productPublishFeedbackId by mutableStateOf<String?>(null)

    fun productPublishFeedbackFor(productId: String): String? =
        productPublishFeedback.takeIf { productPublishFeedbackId == productId }

    // ---------- داده ----------
    var products by mutableStateOf(DemoData.products)
        private set

    val categories = mutableStateListOf<Category>().apply { addAll(DemoData.categories) }
    val shelves = mutableStateListOf<Shelf>().apply { addAll(DemoData.shelves) }
    val customers = mutableStateListOf<Customer>().apply { addAll(DemoData.customers) }
    val brands = mutableStateListOf<Brand>()
    val suppliers = mutableStateListOf<Supplier>()

    /**
     * آیا این فهرست‌ها از سرور آمده‌اند یا هنوز نمونه‌اند؟
     * شناسه‌های نمونه هرگز به سرور فرستاده نمی‌شوند (جلوگیری از 400/404).
     * در fast demo این flag‌ها برای فعال‌سازی فرم‌های محلی true هستند.
     */
    var categoriesFromServer by mutableStateOf(fastDemo)
        private set
    var categoryCreating by mutableStateOf(false)
        private set
    var categoryError by mutableStateOf<String?>(null)
        private set
    var brandCreating by mutableStateOf(false)
        private set
    var brandError by mutableStateOf<String?>(null)
        private set
    var supplierCreating by mutableStateOf(false)
        private set
    var supplierError by mutableStateOf<String?>(null)
        private set
    var shelvesFromServer by mutableStateOf(fastDemo)
        private set

    /** وضعیت دریافت فهرست قفسه‌ها از GET /locations */
    var shelvesRefreshing by mutableStateOf(false)
        private set
    var shelvesError by mutableStateOf<String?>(null)
        private set

    /** گزارش آخرین دریافت مکان‌ها از سرور (شمردن کل/حذف‌شده/بی‌برچسب) */
    var shelvesReport by mutableStateOf<ShelfSyncReport?>(null)
        private set
    var customersFromServer by mutableStateOf(fastDemo)
        private set

    /** صف عملیات محلی (SyncQueue) */
    val operations = mutableStateListOf<OperationLog>()

    // ---------- آمار انبار و فاکتورهای صادرشده ----------

    /** آمار کل انبار از GET /inventory/summary */
    var inventorySummary by mutableStateOf<InventorySummary?>(null)
        private set
    /** آیا دریافت خلاصهٔ سرور settle شده است؛ پیش از آن fallback محلی نمایش داده نمی‌شود. */
    var inventorySummarySettled by mutableStateOf(fastDemo)
        private set
    var invoicesLoading by mutableStateOf(false)
        private set

    /** فاکتورهای صادرشدهٔ سرور (کش‌شده؛ آفلاین هم دیده می‌شوند) */
    val serverInvoices = mutableStateListOf<ServerInvoice>()

    /** پیش‌نویس‌های محلی فاکتور */
    val invoiceDrafts = mutableStateListOf<InvoiceDraftView>()

    /** فاکتور انتخاب‌شده برای نمایش جزئیات */
    var selectedInvoice by mutableStateOf<ServerInvoice?>(null)
        private set
    var invoiceDetailLoading by mutableStateOf(false)
        private set
    /** مرجوعی endpoint مستقیم و مالی است؛ برای جلوگیری از ثبت دوبل قفل می‌شود. */
    var invoiceReturnSubmitting by mutableStateOf(false)
        private set

    // ---------- احراز هویت ----------
    private val storeOrNull: SecureStore?
        get() = if (!fastDemo && ServiceLocator.isReady()) ServiceLocator.store() else null

    /** برای نمایش action مرجوعی فقط به نقش‌های مجاز؛ نقش ناشناخته تا GET /me قفل نمی‌شود. */
    val canReturnInvoices: Boolean
        get() = ApiConfig.isInvoiceReturnRoleAllowed(storeOrNull?.userRole)

    val canCreateBrand: Boolean
        get() = ApiConfig.isBrandCreateRoleAllowed(storeOrNull?.userRole)

    val canCreateSupplier: Boolean
        get() = ApiConfig.isSupplierCreateRoleAllowed(storeOrNull?.userRole)

    /**
     * لینک‌های عمومی فقط در RAM نگه داشته می‌شوند. خواندن با GET امن است؛
     * فقط صدور/چرخش صریح با POST لینک قبلی را باطل می‌کند.
     */
    private val invoicePublicLinks = mutableStateMapOf<String, InvoicePublicLink>()
    private val invoicePublicLinkLoadingIds = mutableStateListOf<String>()

    // ---------- تاریخچه و بارکد ----------

    var transactionsLoading by mutableStateOf(false)
        private set
    var productTransactions by mutableStateOf<List<StockTransaction>>(emptyList())
        private set
    var transactionsTitle by mutableStateOf("")
        private set

    var priceHistoryLoading by mutableStateOf(false)
        private set
    var productPriceHistory by mutableStateOf<List<PriceHistoryEntry>>(emptyList())
        private set
    var priceHistoryTitle by mutableStateOf("")
        private set

    var barcodeLoading by mutableStateOf(false)
        private set
    var barcodeResult by mutableStateOf<Product?>(null)
        private set
    var barcodeError by mutableStateOf<String?>(null)
        private set

    /** نتایج جست‌وجوی سروری مشتری */
    var serverCustomersLoading by mutableStateOf(false)
    var serverCustomers by mutableStateOf<List<Customer>>(emptyList())
        private set

    // ---------- جست‌وجوی هوشمند محصول (GET /mobile/products/search) ----------

    /**
     * نتایج آنلاین جست‌وجوی محصول به ترتیب مرتبط‌سازی سرور (دقیق‌ترین تطابق
     * کد/شماره فنی/بارکد ≫ نام ≫ سازگاری خودرو ≫ …). این فهرست فقط وقتی معتبر
     * است که mobileSearchQuery همان عبارت جاری UI باشد؛ در غیر این صورت
     * (تعویض عبارت، خطا یا آفلاین) UI روی کش محلی فیلتر می‌کند.
     */
    var serverProducts by mutableStateOf<List<Product>>(emptyList())
        private set
    /** عبارتی که نتایج فعلی به آن تعلق دارند (نرمال‌شده با ارقام لاتین) */
    var mobileSearchQuery by mutableStateOf("")
        private set
    /** snapshot کامل فیلترهای نتیجهٔ فعلی؛ pagination با همین مقدار ادامه می‌یابد. */
    var mobileSearchCriteria by mutableStateOf(MobileProductSearchCriteria())
        private set
    /** true فقط بعد از پاسخ موفق/ناموفق برای criteria جاری؛ برای تشخیص نتیجهٔ خالی لازم است. */
    var mobileSearchReady by mutableStateOf(false)
        private set
    var mobileSearchLoading by mutableStateOf(false)
        private set
    /** دریافت صفحهٔ بعدی نتایج در پس‌زمینه (footer «نتایج بیشتر») */
    var mobileSearchLoadingMore by mutableStateOf(false)
        private set
    var mobileSearchError by mutableStateOf<String?>(null)
        private set
    /** تعداد کل نتایج سرور برای عبارت فعلی */
    var mobileSearchTotal by mutableStateOf(0)
        private set
    var mobileSearchTotalPages by mutableStateOf(1)
        private set
    /** آخرین صفحهٔ دریافت‌شده از سرور */
    var mobileSearchPage by mutableStateOf(1)
        private set
    /** درست یعنی پاسخ آنلاین نیامده و نمایش از کش محلی است (حالت آفلاین/خطا) */
    var mobileSearchFromCache by mutableStateOf(false)
        private set

    private var mobileSearchJob: Job? = null
    /** criteria درخواستی فعلی؛ برای دور ریختن پاسخ دیرهنگام استفاده می‌شود. */
    private var mobileSearchRequestedCriteria: MobileProductSearchCriteria? = null
    /** شناسهٔ درخواست برای دور ریختن پاسخ دیرهنگام یک عبارت/فیلتر قدیمی */
    private var mobileSearchRequestId = 0L

    // ---------- فاکتور ----------
    val cart = mutableStateListOf<CartLine>()
    var customer by mutableStateOf<Customer?>(null)
    /**
     * آدرس تحویل/مشتری snapshot شده روی همین فاکتور (روی پروفایل دائمی اعمال نمی‌شود).
     * public نوشتاری است تا UI بتواند مستقیماً مقدارش را تغییر دهد (بدون setter مجزا
     * که با JVM signature پراپرتی تداخل کند).
     */
    var customerAddress by mutableStateOf("")
    var paymentMethod by mutableStateOf(PaymentMethod.CASH)
    var invoiceNotes by mutableStateOf("")
    /**
     * درصد تخفیف کل فاکتور (۰ تا ۱۰۰). UI در این فیلد عدد می‌نویسد و مبلغ
     * تخفیف خودکار از subtotal محاسبه می‌شود. سرور خودش مبلغ را در محدودهٔ
     * [0, subtotal] کلیپ می‌کند، اما برای جلوگیری از غافل‌گیری کاربر ما هم
     * سقف ۱۰۰٪ و عدم منفی شدن را اینجا اعمال می‌کنیم.
     */
    var invoiceDiscountPercent by mutableStateOf(0)

    /**
     * حالت «بارکدخوان رومیزی»: وقتی روشن است، صفحه فاکتور یک فیلد تایپ همیشه
     * focus‌شده دارد و هر کدِ خوانده‌شده از بارکدخوان بلوتوث (HID) که با Enter
     * تمام می‌شود، مستقیم به سبد افزوده می‌شود؛ بدون باز کردن شیت اسکن.
     */
    var quickScanMode by mutableStateOf(false)

    var draftNumber by mutableStateOf<String?>(null)
        private set
    var officialNumber by mutableStateOf<String?>(null)
        private set
    var invoiceStatus by mutableStateOf(SyncStatus.NONE)
        private set
    var paymentStatus by mutableStateOf(SyncStatus.NONE)
        private set
    /**
     * شناسهٔ عملیات پرداختِ کارت جاری. خود SyncQueue منبع حقیقت است؛ نگه‌داشتن
     * شناسه اجازه می‌دهد هر تغییر pending → sending → applied همان لحظه به UI برسد.
     */
    private var paymentOperationId: String? = null
    /**
     * قرارداد بک‌اند: فرم صدور فقط بعد از دریافت موفق GET /invoices/options
     * فعال می‌شود. چون ورود خودش آنلاین است، گزینه‌ها همان‌جا کش می‌شوند و
     * بعداً آفلاین هم فرم قفل نمی‌ماند. در fast demo گزینه‌ها از DemoData آماده‌اند.
     */
    var invoiceOptionsLoaded by mutableStateOf(fastDemo)
        private set
    var invoiceOptionsLoading by mutableStateOf(false)
        private set
    /** اقلام قابل فروش از GET /invoices/options — منبع انتخاب کالا در فاکتور */
    var invoiceSaleItems by mutableStateOf<List<Product>>(
        if (fastDemo) DemoData.products.filter { it.stock > 0 } else emptyList()
    )
        private set
    /** مشخصات فروشگاه از سطح اصلی پاسخ options (بیرون از data) */
    var storeAddress by mutableStateOf("")
        private set
    var storePhone by mutableStateOf("")
        private set
    var storeLogoUrl by mutableStateOf("")
        private set
    var lastInvoiceTotal by mutableStateOf(0L)
        private set

    /** شناسهٔ فاکتور در سرور — فقط بعد از تأیید invoice.create مقدار می‌گیرد */
    var lastInvoiceServerId by mutableStateOf<String?>(null)
        private set

    /**
     * جمع و ماندهٔ فاکتور جاری از snapshot سرور گرفته می‌شود. هر invoice.pay یک
     * تراکنش مستقل است؛ بنابراین پرداخت‌های نقدی، کارت و انتقال می‌توانند پشت سر
     * هم ثبت شوند و هر مبلغِ ثبت‌نشده به‌عنوان بدهی فاکتور باقی می‌ماند.
     */
    val currentInvoiceTotal: Long
        get() = lastInvoiceServerId
            ?.let { id -> serverInvoices.firstOrNull { it.id == id }?.total }
            ?.takeIf { it > 0L }
            ?: lastInvoiceTotal
    val currentInvoicePaidAmount: Long
        get() = lastInvoiceServerId
            ?.let { id -> serverInvoices.firstOrNull { it.id == id }?.paidAmount }
            ?.coerceAtLeast(0L)
            ?: 0L
    val currentInvoiceRemaining: Long
        get() = (currentInvoiceTotal - currentInvoicePaidAmount).coerceAtLeast(0L)

    private var lastDraftId: String? = null
    private var pollingJob: Job? = null
    private var localDataObservationAccountKey: String? = null
    private val localDataObserverJobs = mutableListOf<Job>()

    /** برای ذخیرهٔ خطوط سبد در پیش‌نویس محلی */
    private val draftJson = Json { }

    /** تضادهای همگام‌سازی (بخش ۱۵ نقشهٔ راه) */
    val conflicts = mutableStateListOf<SyncConflict>()
    var isRefreshing by mutableStateOf(false)
        private set

    // ---------- احراز هویت ----------
    private val repositoryOrNull: SyncRepository?
        get() = if (!fastDemo && ServiceLocator.isReady()) ServiceLocator.repository() else null

    var authState by mutableStateOf(
        if (fastDemo || repositoryOrNull?.isLoggedIn() == true) AuthState.LOGGED_IN else AuthState.LOGGED_OUT
    )
        private set
    /** آیا دادهٔ واقعی (یا نتیجهٔ قطعی همگام‌سازی) آماده است؟ برای نمایش اسکلتون */
    var dataLoaded by mutableStateOf(fastDemo)
        private set

    var authError by mutableStateOf<String?>(null)
        private set

    /** گفت‌وگوی محافظت از پیش‌نویس/صف هنگام خروج. */
    var logoutWarning by mutableStateOf<PendingLocalWork?>(null)
        private set
    var logoutBusy by mutableStateOf(false)
        private set

    /** دادهٔ حل‌نشده مانع ورود حساب دیگری می‌شود تا همگام‌سازی یا حذف صریح. */
    var accountSwitchWarning by mutableStateOf<PendingLocalWork?>(null)
        private set
    var accountSwitchPreviousOwnerKnown by mutableStateOf(true)
        private set

    // ---------- ورود سریع ----------
    /** نام کاربریِ ذخیره‌شده (فقط برای پر کردن خودکار فرم؛ رمز هرگز ذخیره نمی‌شود) */
    val rememberedUsername: String get() = storeOrNull?.savedUsername.orEmpty()

    fun forgetCredentials() {
        storeOrNull?.clearCredentials()
    }

    init {
        if (!fastDemo && authState == AuthState.LOGGED_IN) {
            observeLocalData()
            refreshProducts(silent = true)
        }
    }

    // ---------- بدهی مشتری (از کش محلی فاکتورها) ----------

    /**
     * تطبیق فاکتور با مشتری: بر اساس customerId اولویت دارد، اما خیلی از
     * فاکتورهای حضوری customerId خالی دارند و فقط customerPhone/customerName
     * ثبت شده است. با شماره موبایل (که منحصر به فرد است) تطبیق می‌دهیم تا
     * فاکتورهایی که قبل از sync مشتریان یا به صورت «حضوری» ثبت شده‌اند هم
     * در جمع بدهی بیایند.
     */
    private fun invoicesOfCustomer(c: Customer?): List<ServerInvoice> {
        if (c == null) return emptyList()
        if (c.id.isNotBlank() && !c.id.startsWith("c-new-") && c.id != "walkin" && !c.isWalkIn) {
            val byId = serverInvoices.filter { it.customerId == c.id }
            if (byId.isNotEmpty()) return byId
        }
        val phone = c.phone.normalizeDigits().trim().trimStart('0')
        val name = c.name.trim()
        val phoneMatches = if (phone.length >= 4) {
            serverInvoices.filter { inv ->
                val invPhone = inv.customerPhone.normalizeDigits().trim().trimStart('0')
                invPhone.isNotBlank() &&
                    invPhone.length >= 4 &&
                    (invPhone == phone || invPhone.endsWith(phone) || phone.endsWith(invPhone))
            }
        } else emptyList()
        // اگر شماره مشتری خالی بود (مشتری ثبت‌شدهٔ قدیمی) به ناچار روی نام تطبیق می‌دهیم
        val fallbackName = if (phone.isBlank() && name.isNotBlank()) {
            serverInvoices.filter { it.customerName.trim() == name }
        } else emptyList()
        return (phoneMatches + fallbackName).distinctBy { it.id }
    }

    /** مانده بدهی مشتری (ریال) — صفر یعنی بستانکار یا بی‌حساب */
    fun customerDebt(c: Customer?): Long = invoicesOfCustomer(c).sumOf { it.remaining }

    /** تعداد فاکتورهای پرداخت‌نشده این مشتری (مانده > ۰) */
    fun customerUnpaidCount(c: Customer?): Int = invoicesOfCustomer(c).count { it.remaining > 0L }

    /** فهرست مشتریان بدهکار مرتب‌شده بر اساس مانده نزولی (برای داشبورد/تب مشتریان) */
    fun debtorsList(): List<Pair<Customer, Long>> {
        // همه مشتریانی که می‌شناسیم (هم سروری هم محلی‌های draft)
        val allCustomers = (customers + serverCustomers).distinctBy { it.id }
        return allCustomers
            .map { it to customerDebt(it) }
            .filter { (_, debt) -> debt > 0L }
            .sortedByDescending { it.second }
    }

    /**
     * گزارش فروش امروز (از ابتدای روز شمسی تا کنون) — کاملاً از کش محلی.
     * شروع روز با مرز ساعت ۰۰:۰۰ منطقهٔ زمانی دستگاه محاسبه می‌شود تا بدون نیاز
     * به تاریخ شمسی دقیق، روی تمام دستگاه‌ها نتیجهٔ یکسان بدهد.
     */
    data class DailyReport(
        val invoiceCount: Int,
        val grossSales: Long,    // جمع اقلام قبل از تخفیف
        val totalDiscount: Long,// تخفیف داده شده
        val netSales: Long,     // فروش پس از تخفیف (مبلغ نهایی فاکتورها)
        val returnsDeducted: Long, // کسر مرجوعی‌ها
        val paidTotal: Long,    // جمع دریافت‌شده
        val newDebt: Long       // خالص نسیه جدید فروش امروز
    )

    fun dailyReport(): DailyReport {
        // مرز شروع امروز به میلی‌ثانیه (نیمه‌شب منطقهٔ دستگاه)
        val cal = java.util.Calendar.getInstance()
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        val startOfDay = cal.timeInMillis
        val todayInvoices = serverInvoices.filter { it.createdAt >= startOfDay }
        val invoiceCount = todayInvoices.size
        val grossSales = todayInvoices.sumOf { it.subtotalSafe }
        val totalDiscount = todayInvoices.sumOf { it.discount.coerceAtLeast(0L) }
        val netSales = todayInvoices.sumOf { it.total }
        val returnsDeducted = todayInvoices.sumOf { it.returnedTotal.coerceAtLeast(0L) }
        // دریافت امروز: مبلغ پرداخت‌شده فاکتورهای امروز (تقریب اولیه — نسخه دقیق‌تر
        // بعداً با برچسب method روی پرداخت‌ها تکمیل می‌شود)
        val paidTotal = todayInvoices.sumOf { it.paidAmount.coerceAtLeast(0L) }
        val newDebt = todayInvoices.sumOf { it.remaining.coerceAtLeast(0L) }
        return DailyReport(
            invoiceCount = invoiceCount,
            grossSales = grossSales,
            totalDiscount = totalDiscount,
            netSales = netSales,
            returnsDeducted = returnsDeducted,
            paidTotal = paidTotal,
            newDebt = newDebt
        )
    }

    // ---------- شناسه‌ها ----------
    private val fallbackDeviceId: String = "android-${UUID.randomUUID()}"

    /** شناسهٔ پایدار دستگاه (همان که در SecureStore است) */
    val deviceId: String get() = storeOrNull?.deviceId ?: fallbackDeviceId
    private var operationCounter = 0
    private var invoiceCounter = 0

    /** پیش‌نویس‌هایی که کاربر با «فاکتور جدید» از بنر کنار گذاشته است */
    private val dismissedDraftIds = mutableSetOf<String>()

    /** شناسهٔ پیش‌نویسی که سبد برای آن خالی شده (جلوگیری از خالی شدن دوبارهٔ سبد جدید) */
    private var clearedForDraftId: String? = null

    val pendingCount: Int
        get() = operations.count {
            it.status == SyncStatus.PENDING || it.status == SyncStatus.SENDING ||
                it.status == SyncStatus.CONFLICT || it.status == SyncStatus.FAILED
        }

    /** تعداد تضادهای باز — باید در رابط دیده شوند و هرگز خودکار حل نشوند */
    val openConflictCount: Int get() = conflicts.count { it.isOpen }

    val cartCount: Int get() = cart.sumOf { it.quantity }

    /**
     * جمع اقلام (قبل از تخفیف) — با توجه به اینکه unitPriceها ریال‌اند، خروجی ریال.
     * برای UI تومان نمایش داده می‌شود (util.moneyRial).
     */
    val cartSubtotal: Long
        get() = CartRules.mergeDuplicates(cart.toList()) { resolveItemId(it) }
            .sumOf { it.unitPrice * it.quantity }

    /** مبلغ تخفیف (ریال) — بر اساس درصد ورودی و جمع اقلام. هرگز از subtotal بیشتر نمی‌شود. */
    val cartDiscountRial: Long
        get() {
            val subtotal = cartSubtotal
            if (subtotal <= 0L) return 0L
            val pct = invoiceDiscountPercent.coerceIn(0, 100)
            if (pct <= 0) return 0L
            return (subtotal * pct / 100).coerceIn(0L, subtotal)
        }

    /** مبلغ نهایی پس از تخفیف (ریال) — مبنای پرداخت و مبلغ sticky-bar. */
    val cartTotal: Long get() = (cartSubtotal - cartDiscountRial).coerceAtLeast(0L)

    // ---------- اقدامات عمومی ----------
    fun showToast(message: String, kind: ToastKind = ToastKind.Info) {
        toast = message
        toastKind = kind
    }

    fun dismissToast() {
        toast = null
    }

    /** تغییر اسلایدر بلافاصله روی رابط اثر می‌گذارد؛ ذخیره فقط هنگام بستن شیت انجام می‌شود. */
    fun updateTextScale(value: Float) {
        textScale = AppTextScale.coerce(value)
    }

    private fun saveTextScaleIfSettingsIsOpen() {
        if (activeSheet is AppSheetState.Settings) {
            onTextScaleSaved(textScale)
        }
    }

    fun openSheet(sheet: AppSheetState) {
        // اگر شیت دیگری به‌جای تنظیمات باز شود، آن هم به معنی بستن شیت تنظیمات است.
        if (activeSheet is AppSheetState.Settings && sheet !is AppSheetState.Settings) {
            saveTextScaleIfSettingsIsOpen()
        }
        activeSheet = sheet
    }

    fun closeSheet() {
        saveTextScaleIfSettingsIsOpen()
        activeSheet = null
    }

    fun productById(id: String): Product? = products.firstOrNull { it.id == id }
        ?: invoiceSaleItems.firstOrNull { it.id == id }
    fun categoryById(id: String): Category? = categories.firstOrNull { it.id == id }

    fun clearCategoryError() {
        categoryError = null
    }

    /**
     * ایجاد آنلاین دسته. نتیجهٔ سرور بلافاصله در state و کش Room می‌نشیند؛
     * هیچ Command یا آیتمی به صف آفلاین اضافه نمی‌شود.
     */
    fun createCategory(
        name: String,
        code: String,
        parentId: String? = null,
        onSuccess: (Category) -> Unit = {}
    ) {
        val validationError = CategoryCreateRules.validate(name, code)
        if (validationError != null) {
            categoryError = validationError
            return
        }
        val repository = repositoryOrNull
        if (repository == null) {
            categoryError = CategoryCreateRules.OFFLINE_MESSAGE
            return
        }
        if (categoryCreating) return
        categoryCreating = true
        categoryError = null
        val expectedAccountKey = repository.accountKeySnapshot
        scope.launch {
            try {
                val entity = repository.createCategory(
                    name = name,
                    code = code,
                    parentId = parentId,
                    expectedAccountKey = expectedAccountKey
                )
                if (repository.accountKeySnapshot != expectedAccountKey) return@launch
                val category = Category(
                    id = entity.id,
                    name = entity.name,
                    icon = runCatching { CategoryIcon.valueOf(entity.icon) }
                        .getOrDefault(CategoryIcon.ALL)
                )
                val existingIndex = categories.indexOfFirst { it.id == category.id }
                if (existingIndex >= 0) categories[existingIndex] = category
                else categories.add(category)
                categoriesFromServer = true
                onSuccess(category)
                showToast("دسته «${category.name}» ایجاد شد.", ToastKind.Success)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (repository.accountKeySnapshot == expectedAccountKey) {
                    categoryError = when (e) {
                        is ApiException -> {
                            // ApiService قبل از رسیدن خطا، یک refresh و retry برای 401 انجام داده است.
                            if (e.statusCode == 401) handleUnauthorized()
                            if (e.statusCode == 400 || e.statusCode == 409) {
                                // متن فارسی سرور برای خطای اعتبارسنجی/تکراری بدون تغییر نمایش داده شود.
                                e.serverMessage().ifBlank { errorMessage(e) }
                            } else {
                                errorMessage(e)
                            }
                        }
                        is java.io.IOException -> CategoryCreateRules.OFFLINE_MESSAGE
                        else -> e.message?.takeIf { it.isNotBlank() }
                            ?: "ایجاد دسته ناموفق بود؛ دوباره تلاش کنید."
                    }
                }
            } finally {
                // این flag حالتِ UI است و نباید با تغییر حساب در حالت in-flight بماند.
                categoryCreating = false
            }
        }
    }

    fun clearBrandError() {
        brandError = null
    }

    fun clearSupplierError() {
        supplierError = null
    }

    /**
     * ایجاد آنلاین برند، مشابه دسته. نتیجهٔ سرور در state و Room می‌نشیند و
     * هیچ Command یا آیتمی به صف آفلاین اضافه نمی‌شود.
     */
    fun createBrand(name: String, onSuccess: (Brand) -> Unit = {}) {
        val validationError = ReferenceCreateRules.validateBrand(name)
        if (validationError != null) {
            brandError = validationError
            return
        }
        if (!canCreateBrand) {
            brandError = "نقش کاربری شما اجازهٔ ایجاد برند ندارد."
            return
        }
        val repository = repositoryOrNull
        if (repository == null) {
            brandError = ReferenceCreateRules.OFFLINE_MESSAGE
            return
        }
        if (brandCreating) return
        brandCreating = true
        brandError = null
        val expectedAccountKey = repository.accountKeySnapshot
        scope.launch {
            try {
                val entity = repository.createBrand(
                    name = name,
                    expectedAccountKey = expectedAccountKey
                )
                if (repository.accountKeySnapshot != expectedAccountKey) return@launch
                val created = Brand(id = entity.id, name = entity.name)
                val index = brands.indexOfFirst { it.id == created.id }
                if (index >= 0) brands[index] = created else brands.add(created)
                onSuccess(created)
                showToast("برند «${created.name}» ایجاد شد.", ToastKind.Success)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (repository.accountKeySnapshot == expectedAccountKey) {
                    brandError = referenceError(e, "ایجاد برند ناموفق بود؛ دوباره تلاش کنید.")
                }
            } finally {
                brandCreating = false
            }
        }
    }

    /**
     * ایجاد آنلاین تأمین‌کننده. seller مجاز نیست و در حالت آفلاین نیز هیچ
     * عملیات همگام‌سازی ساخته نمی‌شود.
     */
    fun createSupplier(
        name: String,
        mobile: String? = null,
        phone: String? = null,
        onSuccess: (Supplier) -> Unit = {}
    ) {
        val normalizedMobile = ReferenceCreateRules.normalizeMobile(mobile)
        val validationError = ReferenceCreateRules.validateSupplier(name, normalizedMobile, phone)
        if (validationError != null) {
            supplierError = validationError
            return
        }
        if (!canCreateSupplier) {
            supplierError = ReferenceCreateRules.SUPPLIER_ROLE_MESSAGE
            return
        }
        val repository = repositoryOrNull
        if (repository == null) {
            supplierError = ReferenceCreateRules.OFFLINE_MESSAGE
            return
        }
        if (supplierCreating) return
        supplierCreating = true
        supplierError = null
        val expectedAccountKey = repository.accountKeySnapshot
        scope.launch {
            try {
                val entity = repository.createSupplier(
                    name = name,
                    mobile = normalizedMobile.ifBlank { null },
                    phone = phone?.trim()?.ifBlank { null },
                    expectedAccountKey = expectedAccountKey
                )
                if (repository.accountKeySnapshot != expectedAccountKey) return@launch
                val created = Supplier(id = entity.id, name = entity.name)
                val index = suppliers.indexOfFirst { it.id == created.id }
                if (index >= 0) suppliers[index] = created else suppliers.add(created)
                onSuccess(created)
                showToast("تأمین‌کنندهٔ «${created.name}» ایجاد شد.", ToastKind.Success)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (repository.accountKeySnapshot == expectedAccountKey) {
                    supplierError = referenceError(e, "ایجاد تأمین‌کننده ناموفق بود؛ دوباره تلاش کنید.")
                }
            } finally {
                supplierCreating = false
            }
        }
    }

    // ---------- موجودی ----------
    /**
     * ثبت تغییر موجودی. هر تغییر یک Command مستقل با operationId یکتاست و
     * در Retryها همان operationId حفظ می‌شود.
     */
    /**
     * ثبت تغییر موجودی. adjust دلتاست (قرارداد 5d71ef4 §۶): افزایش یا کاهش.
     * @param adjustIncrease جهت اصلاح در حالت ADJUST (true یعنی افزایش موجودی)
     */
    fun submitStockChange(
        productId: String,
        mode: StockMode,
        quantity: Int,
        reason: StockReason,
        note: String,
        destination: String?,
        adjustIncrease: Boolean = false,
        /** شناسهٔ سبدِ مقصد (فقط انتقال) — خالی یعنی انتقال به قفسه بدون سبد */
        destinationBasketId: String? = null
    ): Boolean {
        val product = productById(productId) ?: return false
        val delta = when (mode) {
            StockMode.RECEIVE -> quantity
            StockMode.ADJUST -> if (adjustIncrease) quantity else -quantity
            StockMode.TRANSFER -> 0
        }
        if (mode != StockMode.TRANSFER && product.stock + delta < 0) {
            showToast("موجودی نمی‌تواند منفی شود.", ToastKind.Error)
            return false
        }
        val newShelf = if (mode == StockMode.TRANSFER && !destination.isNullOrBlank()) {
            destination
        } else {
            product.shelf
        }

        // مقصد انتقال = قفسه + سبدِ همان قفسه (درخت سه‌سطحی: انبار › قفسه › سبد).
        // سبد فقط وقتی عوض می‌شود که کاربر واقعاً انتخابش کرده باشد؛ در بقیه
        // عملیات‌ها سبد فعلی دست‌نخورده می‌ماند.
        val transferTarget =
            if (mode == StockMode.TRANSFER) ShelfTargets.resolve(shelves, destination) else null
        val transferBasketTarget = if (mode == StockMode.TRANSFER) {
            ShelfTargets.resolveBasket(shelves, destinationBasketId, transferTarget)
        } else null
        val newBasket = if (mode == StockMode.TRANSFER) {
            transferBasketTarget?.let { ShelfTargets.shortLabel(it) }.orEmpty()
        } else product.basket
        val newBasketId = if (mode == StockMode.TRANSFER) {
            transferBasketTarget?.id.orEmpty()
        } else product.basketId

        // نمایش خوش‌بینانهٔ محلی؛ مقدار قطعی بعد از تأیید سرور اعمال می‌شود
        updateProduct(productId) {
            it.copy(
                stock = it.stock + delta,
                shelf = newShelf,
                basket = newBasket,
                basketId = newBasketId,
                syncStatus = SyncStatus.PENDING
            )
        }

        val title = when (mode) {
            StockMode.RECEIVE -> "دریافت ${quantity.farsi()} ${product.unit} ${product.name}"
            StockMode.ADJUST -> if (adjustIncrease) {
                "اصلاح افزایشی ${quantity.farsi()} ${product.unit} ${product.name}"
            } else {
                "اصلاح کاهشی ${quantity.farsi()} ${product.unit} ${product.name}"
            }
            StockMode.TRANSFER -> buildString {
                append("انتقال ${product.name} به قفسهٔ ${newShelf.farsi()}")
                if (newBasket.isNotBlank()) append(" · سبد ${newBasket.farsi()}")
            }
        }

        val repository = repositoryOrNull
        val expectedAccountKey = repository?.accountKeySnapshot
        if (repository == null) {
            // حالت نمونه (بدون اتصال به سرور)
            enqueue(mode.operationType, title) {
                updateProduct(productId) { it.copy(syncStatus = SyncStatus.APPLIED) }
                showToast("$title ثبت شد.", ToastKind.Success)
                clearStatusLater(productId)
            }
            showToast("عملیات در صف همگام‌سازی قرار گرفت.")
            return true
        }

        /** بازگرداندن آدرس قبلی (قفسه + سبد) وقتی عملیات رد یا ناتمام می‌شود */
        fun restorePlacement(status: SyncStatus) = updateProduct(productId) {
            it.copy(
                stock = it.stock - delta,
                shelf = product.shelf,
                basket = product.basket,
                basketId = product.basketId,
                syncStatus = status
            )
        }

        if (product.itemId.isBlank()) {
            // سرور منبع حقیقت است؛ بدون شناسهٔ آیتم موجودی نمی‌توان عملیات معتبر فرستاد
            restorePlacement(SyncStatus.NONE)
            showToast("این کالا هنوز شناسهٔ موجودی سرور را ندارد؛ پس از همگام‌سازی دوباره تلاش کنید.", ToastKind.Error)
            return false
        }

        // قرارداد سرور: inventory.transfer فقط «شناسهٔ UUID مکان» را می‌پذیرد
        // (locationId غیرمعتبر → 400 «موقعیت انبار نامعتبر است»). پس مقصد باید
        // قفسه‌ای از فهرست سرور با شناسهٔ غیرخالی باشد، نه کد یا قفسهٔ نمونه.
        if (mode == StockMode.TRANSFER) {
            if (transferTarget == null) {
                restorePlacement(SyncStatus.NONE)
                showToast(
                    if (!shelvesFromServer) "فهرست مکان‌های سرور دریافت نشده؛ با «به‌روزرسانی فهرست» دوباره تلاش کنید."
                    else "مکان مقصد در فهرست سرور نیست؛ یک مکان معتبر انتخاب کنید.",
                    ToastKind.Error
                )
                return false
            }
            // سبد باید واقعاً سبد و متعلق به قفسهٔ مقصد باشد (سرور هم همین را
            // با 400 «سبد انتخاب‌شده متعلق به این قفسه نیست» رد می‌کند).
            if (!destinationBasketId.isNullOrBlank() && transferBasketTarget == null) {
                restorePlacement(SyncStatus.NONE)
                showToast("سبد انتخاب‌شده متعلق به این قفسه نیست یا در فهرست سرور نیست؛ دوباره انتخاب کنید.", ToastKind.Error)
                return false
            }
            val sameShelf = ShelfTargets.matches(transferTarget, product.shelf)
            val sameBasket = ShelfTargets.sameBasket(product.basketId, product.basket, transferBasketTarget)
            if (sameShelf && sameBasket) {
                restorePlacement(SyncStatus.NONE)
                showToast("کالا همین حالا در این مکان است.")
                return false
            }
        }

        val detail = if (note.isBlank()) reason.label else "${reason.label} — $note"
        // برای انتقال، همان شناسهٔ قفسهٔ سرور که اعتبارسنجی شد فرستاده می‌شود
        val locationId = transferTarget?.id
            ?: shelves.firstOrNull { it.code == newShelf || it.name == newShelf }?.id?.takeIf { it.isNotBlank() }
            ?: newShelf
        val payload = when (mode) {
            StockMode.RECEIVE -> OperationPayloads.inventoryReceive(product.itemId, quantity, detail)
            StockMode.ADJUST -> OperationPayloads.inventoryAdjust(product.itemId, delta, detail)
            StockMode.TRANSFER -> OperationPayloads.inventoryTransfer(
                product.itemId,
                locationId,
                transferBasketTarget?.id
            )
        }

        scope.launch {
            try {
                // operationId در خود مخزن ساخته می‌شود و در همهٔ تلاش‌ها ثابت می‌ماند
                repository.enqueue(
                    type = mode.operationType,
                    payload = payload,
                    title = title,
                    relatedId = productId,
                    expectedAccountKey = expectedAccountKey
                )
                if (repository.accountKeySnapshot != expectedAccountKey) return@launch
                showToast("عملیات در صف همگام‌سازی قرار گرفت.")
                // ارسال بی‌درنگ به سرور و دریافت مقدار قطعی (رِیل‌تایم)
                runCatching { repository.pushNow(expectedAccountKey) }
            } catch (e: Exception) {
                if (repository.accountKeySnapshot == expectedAccountKey) {
                    restorePlacement(SyncStatus.FAILED)
                    showToast("ثبت عملیات ناموفق بود: ${errorMessage(e)}", ToastKind.Error)
                }
            }
        }
        return true
    }

    // ---------- ایجاد محصول ----------
    fun createProduct(draft: ProductDraft): Boolean {
        val id = "local-${System.currentTimeMillis()}"
        val codeNumber = 1000 + products.size + 1

        // اعتبارسنجی سمت UI: حداقل یک قلم، برندهای تکراری نداشته باشد
        val lines = draft.items.ifEmpty { listOf(com.hydro.salimvand.data.InventoryLineDraft()) }
        val seenBrands = HashSet<String>()
        for ((i, line) in lines.withIndex()) {
            val key = line.brandId.ifBlank { "__no_brand__" }
            if (key in seenBrands) {
                showToast("برند در قلم ${i + 1} تکراری است؛ هر برند فقط یک قلم می‌تواند داشته باشد.", ToastKind.Error)
                return false
            }
            seenBrands.add(key)
        }

        // برای نمایش در لیست «در صف ارسال» از اولین قلم به‌عنوان نماینده استفاده می‌کنیم
        val first = lines.first()
        val firstBrand = brands.firstOrNull { it.id == first.brandId }?.name
            ?: first.brandName.ifBlank { "بدون برند" }
        val firstShelf = first.shelfLabel.ifBlank {
            shelves.firstOrNull { it.isTransferTarget }?.code.orEmpty()
        }
        val firstBasketLabel = first.basketLabel
        val firstBasketId = first.basketId
        val firstSellPrice = EntityMapper.tomanToRial(first.sellPrice.normDigits().filter(Char::isDigit).toLongOrNull() ?: 0L)
        val firstBuyPrice = EntityMapper.tomanToRial(first.buyPrice.normDigits().filter(Char::isDigit).toLongOrNull() ?: 0L)
        val firstStock = first.stock.normDigits().filter(Char::isDigit).toIntOrNull() ?: 0
        val firstMinStock = first.minStock.normDigits().filter(Char::isDigit).toIntOrNull() ?: 0
        val firstShelfId = first.shelfId
        val selectedSupplierIds = lines
            .map { it.supplierId.ifBlank { draft.supplierId } }
            .filter { it.isNotBlank() }
            .distinct()
        // پیش‌نویس چندقلمی هم نام همهٔ تأمین‌کنندگان را نشان می‌دهد؛ شناسهٔ
        // محصولی فقط وقتی یکتا است که همهٔ اقلام به یک تأمین‌کننده وصل باشند.
        val firstSupplierId = selectedSupplierIds.singleOrNull().orEmpty()
        val firstSupplierName = selectedSupplierIds
            .mapNotNull { supplierId -> suppliers.firstOrNull { it.id == supplierId }?.name }
            .distinct()
            .joinToString(" · ")

        val product = Product(
            id = id,
            name = draft.name.trim(),
            code = "PRD-$codeNumber",
            partNumber = draft.partNumber.trim().ifBlank { "—" },
            barcode = first.barcode.trim(), // پس از sync با snapshot authoritative جایگزین می‌شود
            categoryId = draft.categoryId,
            brand = if (lines.size > 1) "$firstBrand +${lines.size - 1}" else firstBrand,
            supplierId = firstSupplierId,
            supplierName = firstSupplierName,
            shelf = firstShelf,
            basket = firstBasketLabel,
            basketId = firstBasketId,
            buyPrice = firstBuyPrice,
            sellPrice = firstSellPrice,
            stock = firstStock,
            minStock = firstMinStock,
            unit = draft.unit.ifBlank { "عدد" },
            status = draft.status,
            syncStatus = SyncStatus.PENDING,
            isLocalDraft = true,
            pendingImagePath = draft.imagePath.trim(),
            description = draft.description.trim()
        )
        val repository = repositoryOrNull
        val expectedAccountKey = repository?.accountKeySnapshot
        if (repository != null && (!categoriesFromServer || draft.categoryId.isBlank())) {
            showToast("برای ثبت محصول، ابتدا دسته‌بندی‌های سرور را دریافت و یک دسته انتخاب کنید.", ToastKind.Error)
            return false
        }
        products = listOf(product) + products

        // تبدیل خط‌های فرم به InventoryDraft های سرور
        val itemsPayload = lines.map { line ->
            val brandIdResolved = line.brandId.ifBlank { null }
            val supplierIdResolved = line.supplierId.ifBlank { draft.supplierId }
                .takeIf { it.isNotBlank() }
            val locationIdResolved = line.shelfId.ifBlank { null }
            val buyRial = EntityMapper.tomanToRial(line.buyPrice.normDigits().filter(Char::isDigit).toLongOrNull() ?: 0L)
            val sellRial = EntityMapper.tomanToRial(line.sellPrice.normDigits().filter(Char::isDigit).toLongOrNull() ?: 0L)
            val stockQty = line.stock.normDigits().filter(Char::isDigit).toIntOrNull() ?: 0
            val minS = line.minStock.normDigits().filter(Char::isDigit).toIntOrNull() ?: 0
            OperationPayloads.InventoryDraft(
                brandId = brandIdResolved,
                supplierId = supplierIdResolved,
                barcode = line.barcode.trim().ifBlank { null },
                purchasePrice = buyRial.takeIf { it > 0 },
                salePrice = sellRial.takeIf { it > 0 },
                minStock = minS.takeIf { it > 0 },
                locationId = locationIdResolved,
                // سبدِ زیر همان قفسهٔ این قلم (قرارداد inventory-baskets)
                basketId = line.basketId.trim().ifBlank { null },
                initialQuantity = stockQty
            )
        }

        if (repository == null) {
            enqueue("product.create", "ایجاد محصول ${product.name}") {
                updateProduct(id) { it.copy(isLocalDraft = false, syncStatus = SyncStatus.APPLIED) }
                showToast("محصول «${product.name}» در سرور ثبت شد.", ToastKind.Success)
                clearStatusLater(id)
            }
            showToast("محصول جدید در صف ارسال قرار گرفت.")
            return true
        }

        scope.launch {
            try {
                repository.enqueueProductCreate(
                    payload = OperationPayloads.productCreate(
                        name = product.name,
                        categoryId = product.categoryId.takeIf { categoriesFromServer && it.isNotBlank() },
                        partNumber = product.partNumber.takeIf { it.isNotBlank() && it != "—" },
                        description = product.description.takeIf { it.isNotBlank() },
                        status = product.status.name.lowercase(),
                        supplierId = draft.supplierId.takeIf { it.isNotBlank() },
                        items = itemsPayload
                    ),
                    title = "ایجاد محصول ${product.name}",
                    localProduct = ProductEntity(
                        id = id,
                        name = product.name,
                        code = product.code,
                        partNumber = product.partNumber,
                        barcode = product.barcode,
                        categoryId = product.categoryId,
                        brand = product.brand,
                        supplierId = product.supplierId,
                        supplierName = product.supplierName,
                        shelf = product.shelf,
                        basket = product.basket,
                        basketId = product.basketId,
                        buyPrice = product.buyPrice,
                        sellPrice = product.sellPrice,
                        stock = product.stock,
                        minStock = product.minStock,
                        unit = product.unit,
                        status = product.status.name.lowercase(),
                        locationId = firstShelfId,
                        pendingImagePath = product.pendingImagePath,
                        description = product.description,
                        updatedAt = System.currentTimeMillis(),
                        isLocalDraft = true
                    ),
                    expectedAccountKey = expectedAccountKey
                )
                if (repository.accountKeySnapshot != expectedAccountKey) return@launch
                showToast("محصول جدید با ${lines.size} قلم (برند) در صف ارسال قرار گرفت.")
                repository.pushNow(expectedAccountKey)
            } catch (e: Exception) {
                if (repository.accountKeySnapshot == expectedAccountKey) {
                    updateProduct(id) { it.copy(syncStatus = SyncStatus.FAILED) }
                    showToast("ثبت محصول ناموفق بود: ${errorMessage(e)}", ToastKind.Error)
                }
            }
        }
        return true
    }

    /**
     * ویرایش کاتالوگ و قیمت فروش. هر دامنه با Command رسمی خودش در صف آفلاین
     * می‌رود: product.update برای کاتالوگ و inventory.update_metadata برای قیمت.
     * این جداسازی باعث می‌شود سرور تغییر قیمت را دقیقاً یک بار stamp و audit کند.
     */
    fun updateProductOnServer(
        productId: String,
        fields: Map<String, String>,
        salePriceRial: Long? = null
    ): Boolean {
        val product = productById(productId) ?: return false
        val catalogFields = OperationPayloads.supportedCatalogProductFields(fields)
        val hasPriceChange = salePriceRial != null && salePriceRial != product.sellPrice

        if (salePriceRial != null && salePriceRial < 0L) {
            showToast("قیمت فروش نمی‌تواند منفی باشد.", ToastKind.Error)
            return false
        }
        if (hasPriceChange && product.itemId.isBlank()) {
            showToast("این کالا هنوز شناسهٔ موجودی سرور ندارد؛ پس از همگام‌سازی قیمت را تغییر دهید.", ToastKind.Error)
            return false
        }
        if (hasPriceChange) {
            inventoryRoleError(storeOrNull?.userRole)?.let {
                showToast(it, ToastKind.Error)
                return false
            }
        }
        if (catalogFields.isEmpty() && !hasPriceChange) {
            showToast("تغییری برای ثبت وجود ندارد.")
            return false
        }

        val repository = repositoryOrNull
        val expectedAccountKey = repository?.accountKeySnapshot
        if (repository == null) {
            // حالت نمونه صرفاً بازخورد UI دارد؛ بدون سرور تاریخ معتبر تولید نمی‌شود.
            if (hasPriceChange) updateProduct(productId) { it.copy(sellPrice = salePriceRial!!) }
            showToast("برای ثبت قیمت و تاریخچه، اتصال به سرور لازم است.", ToastKind.Error)
            return false
        }

        scope.launch {
            try {
                var catalogMergedIntoDraft = false
                var queuedCatalog = false
                if (catalogFields.isNotEmpty()) {
                    catalogMergedIntoDraft = repository.mergePendingProductCreate(
                        productId,
                        catalogFields,
                        expectedAccountKey
                    )
                    if (!catalogMergedIntoDraft) {
                        repository.enqueue(
                            type = ApiConfig.OP_PRODUCT_UPDATE,
                            payload = OperationPayloads.productUpdate(productId, catalogFields),
                            title = "ویرایش محصول ${product.name}".trim(),
                            relatedId = productId,
                            expectedAccountKey = expectedAccountKey
                        )
                    }
                    queuedCatalog = true
                }
                if (hasPriceChange) {
                    repository.enqueue(
                        type = ApiConfig.OP_INVENTORY_UPDATE_METADATA,
                        payload = OperationPayloads.inventoryUpdateMetadata(product.itemId, salePriceRial!!),
                        title = "ویرایش قیمت فروش ${product.name}".trim(),
                        relatedId = productId,
                        expectedAccountKey = expectedAccountKey
                    )
                }

                if (repository.accountKeySnapshot != expectedAccountKey) return@launch
                val feedback = when {
                    hasPriceChange && queuedCatalog ->
                        "ویرایش محصول و قیمت فروش در صف همگام‌سازی قرار گرفت."
                    hasPriceChange ->
                        "قیمت فروش در صف همگام‌سازی قرار گرفت؛ تاریخ مؤثر پس از تأیید سرور ثبت می‌شود."
                    catalogMergedIntoDraft -> "ویرایش روی پیش‌نویسِ در صف ادغام شد."
                    else -> "ویرایش در صف ارسال قرار گرفت."
                }
                showToast(feedback)
                // ارسال سریع اختیاری است؛ خود صف و operationId برای قطع اینترنت و retry پایدارند.
                repository.pushNow(expectedAccountKey)
            } catch (e: Exception) {
                if (repository.accountKeySnapshot == expectedAccountKey) {
                    showToast("ثبت ویرایش ناموفق بود: ${errorMessage(e)}", ToastKind.Error)
                }
            }
        }
        return true
    }

    /** انتشار مستقیم محصول در کانال‌های پیکربندی‌شده، مطابق endpoint پنل وب. */
    fun publishProductToChannels(productId: String) {
        if (publishingProductId != null) return
        val product = productById(productId)
        if (product == null) {
            showToast("محصول برای انتشار پیدا نشد.", ToastKind.Error)
            return
        }
        if (product.isLocalDraft || product.id.startsWith("local-")) {
            showToast("ابتدا منتظر همگام‌سازی محصول بمانید؛ سپس آن را منتشر کنید.")
            return
        }
        val repository = repositoryOrNull
        if (repository == null || !repository.isLoggedIn()) {
            showToast("برای انتشار محصول، ورود و اتصال به سرور لازم است.", ToastKind.Error)
            return
        }
        val expectedAccountKey = repository.accountKeySnapshot

        publishingProductId = productId
        productPublishFeedbackId = productId
        productPublishFeedback = null
        scope.launch {
            try {
                repository.withAccountTransition(expectedAccountKey) {
                    val message = this.publishProduct(productId).summary(product.name)
                    productPublishFeedback = message
                    showToast(message, ToastKind.Success)
                }
            } catch (e: Exception) {
                if (repository.accountKeySnapshot == expectedAccountKey) {
                    val message = "انتشار ناموفق بود: ${errorMessage(e)}"
                    productPublishFeedback = message
                    showToast(message, ToastKind.Error)
                }
            } finally {
                if (repository.accountKeySnapshot == expectedAccountKey && publishingProductId == productId) {
                    publishingProductId = null
                }
            }
        }
    }

    // ---------- فاکتور ----------

    /**
     * پیدا کردن «شناسهٔ قلم موجودی» (itemId) برای یک شناسهٔ محلی کالا — خواه از
     * کاتالوگ محصولات آمده باشد (`products`) خواه از اقلام قابل فروش فاکتور
     * (`invoiceSaleItems`).
     *
     * اگر هر دو لیست یک قلم را با شناسه‌های محلی متفاوت داشته باشند (مثلاً یکی
     * `sale-<itemId>` از گزینه‌های فاکتور، دیگری `<uuid>` از بوت‌استرپ) اما به
     * همان قلم موجودیِ سرور اشاره کنند، itemId قطعی را از هرکدام که دارد
     * برمی‌گرداند. این کار باعث می‌شود ادغامِ سبد بر پایهٔ هویت واقعی قلم
     * انجام شود و اسکن/صوت/انتخاب دستی برای یک قلم معین ردیف تکراری نسازند.
     */
    private fun resolveItemId(productId: String): String {
        // اول شناسه‌هایی که مستقیماً از روی productId قابل استخراج‌اند
        if (productId.startsWith(CartRules.SALE_PREFIX)) {
            val fromPrefix = productId.removePrefix(CartRules.SALE_PREFIX)
            if (fromPrefix.isNotBlank()) return fromPrefix
        }
        val fromProducts = products.firstOrNull { it.id == productId }?.itemId.orEmpty()
        if (fromProducts.isNotBlank()) return fromProducts
        val fromSale = invoiceSaleItems.firstOrNull { it.id == productId }?.itemId.orEmpty()
        if (fromSale.isNotBlank()) return fromSale
        // Cross-check: اگر در لیست دیگر همین بارکد / همین itemId وجود دارد،
        // آن را برمی‌گردانیم تا اختلاف شناسهٔ محلی (sale-X در مقابل uuid)
        // باعث ایجاد ردیف تکراری نشود.
        val catalogProduct = products.firstOrNull { it.id == productId }
        if (catalogProduct != null) {
            if (catalogProduct.itemId.isNotBlank()) return catalogProduct.itemId
            // تطبیق بین دو لیست فقط از طریق بارکد — تطبیق روی نام می‌تواند
            // دو کالای هم‌نام اما با برند/موجودی متفاوت را به‌اشتباه یکی کند.
            if (catalogProduct.barcode.isNotBlank()) {
                invoiceSaleItems.firstOrNull { it.barcode == catalogProduct.barcode }
                    ?.let { return it.itemId }
            }
        }
        val saleProduct = invoiceSaleItems.firstOrNull { it.id == productId }
        if (saleProduct != null) {
            if (saleProduct.itemId.isNotBlank()) return saleProduct.itemId
            if (saleProduct.barcode.isNotBlank()) {
                products.firstOrNull { it.barcode == saleProduct.barcode && it.itemId.isNotBlank() }
                    ?.let { return it.itemId }
            }
        }
        return ""
    }

    /**
     * مانند [resolveItemId]، با این تفاوت که اگر خودِ آبجکت محصول ورودی itemId
     * نداشته باشد (مثلاً snapshot کاتالوگ قبل از sync inventory) از روی بارکد/نام
     * در لیست مکمل (invoiceSaleItems یا products) itemId را پیدا می‌کند.
     */
    private fun resolveIncomingItemId(product: Product): String {
        if (product.itemId.isNotBlank()) return product.itemId
        if (product.id.startsWith(CartRules.SALE_PREFIX)) {
            val fromPrefix = product.id.removePrefix(CartRules.SALE_PREFIX)
            if (fromPrefix.isNotBlank()) return fromPrefix
        }
        invoiceSaleItems.firstOrNull { it.id == product.id }?.itemId?.takeIf { it.isNotBlank() }?.let { return it }
        products.firstOrNull { it.id == product.id }?.itemId?.takeIf { it.isNotBlank() }?.let { return it }
        // تطبیق روی بارکد
        if (product.barcode.isNotBlank()) {
            invoiceSaleItems.firstOrNull { it.barcode == product.barcode }?.itemId
                ?.takeIf { it.isNotBlank() }?.let { return it }
            products.firstOrNull { it.barcode == product.barcode }?.itemId
                ?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return ""
    }

    fun addToCart(product: Product, quantity: Int = 1) {
        // قرارداد: کالای ناموجود به سبد اضافه نمی‌شود
        if (product.stock <= 0) {
            showToast("«${product.name}» ناموجود است.", ToastKind.Error)
            return
        }
        val incomingItemId = resolveIncomingItemId(product)
        val index = CartRules.mergeIndex(
            cart.map { it.productId to resolveItemId(it.productId) },
            product.id,
            incomingItemId
        )
        if (index >= 0) {
            // همان قلم موجودی با شناسهٔ محلی دیگری در سبد بود (مثلاً یک‌بار اسکن از
            // گزینه‌های فاکتور، یک‌بار صوت از کاتالوگ) → تعداد همان ردیف زیاد می‌شود.
            val line = cart[index]
            val lineProduct = productById(line.productId)
                ?: invoiceSaleItems.firstOrNull { it.id == line.productId }
            val lineStock = lineProduct?.stock ?: product.stock
            val lineItemId = resolveItemId(line.productId)
            val max = minOf(product.stock, lineStock).coerceAtLeast(1)
            cart[index] = line.copy(
                productId = CartRules.preferredProductId(
                    currentId = line.productId,
                    currentItemId = lineItemId,
                    incomingId = product.id,
                    incomingItemId = incomingItemId
                ),
                quantity = (line.quantity + quantity).coerceAtMost(max)
            )
        } else {
            val max = product.stock.coerceAtLeast(1)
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

    // ---------- افزودن صوتی اقلام فاکتور (جمینی + تطبیق محلی) ----------

    /**
     * یک قلم پیش‌نویس که از گفتار بیرون آمده است. فروشنده چند قلم را پشت‌سرهم
     * می‌گوید و همین‌جا جمع می‌شود؛ در پایان یک ریویو کلی انجام می‌شود.
     */
    data class VoiceDraftLine(
        val id: Long,
        /** عبارت شنیده‌شده برای این قلم («دیسک صفحه ۲۰۶») */
        val spoken: String,
        val quantity: Int,
        /** کاندیدهای کاتالوگ به‌ترتیب امتیاز؛ خالی یعنی در کاتالوگ پیدا نشد */
        val candidates: List<Product>,
        /** اندیس کاندید انتخاب‌شده؛ -1 یعنی انتخاب خودکار مطمئن نبود و باید کاربر بگوید */
        val selectedIndex: Int
    ) {
        val selectedProduct: Product? get() = candidates.getOrNull(selectedIndex)

        /** کاندید دارد ولی قطعی نیست → در ریویو باید انتخاب شود */
        val needsPick: Boolean get() = selectedProduct == null && candidates.isNotEmpty()

        /** در کاتالوگ پیدا نشد → وارد فاکتور نمی‌شود */
        val notFound: Boolean get() = candidates.isEmpty()
    }

    var voiceLines = mutableStateListOf<VoiceDraftLine>()
        private set
    var voiceParsing by mutableStateOf(false)
        private set
    var voiceError by mutableStateOf<String?>(null)
        private set
    /** آخرین متن تشخیص‌داده‌شده — برای نمایش به کاربر جهت راستی‌آزمایی */
    var voiceTranscript by mutableStateOf("")
        private set

    private var voiceLineCounter = 0L
    private var voiceInFlight = 0
    private var voiceGeneration = 0L
    private val voiceParseMutex = kotlinx.coroutines.sync.Mutex()

    /**
     * اگر جمینی یک بار جواب نداد (فیلترینگ/سهمیه/قطعی)، چند دقیقه سراغش نمی‌رویم تا
     * دیکته معطل نشود و پردازش محلی فوری جواب بدهد.
     */
    private var geminiCooldownUntil = 0L
    private val geminiCooldownMs = 120_000L

    /** تعداد اقلامی که در ریویو نهایی قابل افزودن‌اند */
    val voiceReadyCount: Int
        get() = voiceLines.count { it.selectedProduct != null }

    /** تعداد اقلامی که هنوز انتخاب نشده‌اند */
    val voiceNeedsPickCount: Int
        get() = voiceLines.count { it.needsPick }

    var geminiKeySet by mutableStateOf(storeOrNull?.geminiApiKey?.isNotBlank() == true)
        private set
    var geminiTranscriptConsentGranted by mutableStateOf(
        storeOrNull?.geminiTranscriptConsentGranted == true
    )
        private set

    /**
     * ثبت/لغو رضایت ارسال متن گفتار به Gemini.
     * نام تابع عمداً «setGeminiTranscriptConsent» است نه «…Granted»؛ هم‌نامی با
     * setter JVM پراپرتی هم‌نام، خطای Platform declaration clash می‌دهد.
     */
    fun setGeminiTranscriptConsent(allowed: Boolean) {
        storeOrNull?.geminiTranscriptConsentGranted = allowed
        geminiTranscriptConsentGranted = allowed
        if (!allowed) showToast("ارسال متن گفتار به Gemini غیرفعال شد.")
    }

    fun saveGeminiKey(key: String) {
        storeOrNull?.geminiApiKey = key
        geminiKeySet = key.isNotBlank()
        geminiCooldownUntil = 0L
        showToast(if (key.isNotBlank()) "کلید Gemini ذخیره شد." else "کلید Gemini حذف شد.")
    }

    fun clearVoiceOrder() {
        voiceGeneration++
        voiceLines.clear()
        voiceTranscript = ""
        voiceError = null
        voiceParsing = false
        voiceInFlight = 0
    }

    /**
     * یک تکه گفتار → قلم(ها) → تطبیق با کاتالوگ محلی → افزودن به پیش‌نویس.
     *
     * چون میکروفون پیوسته گوش می‌دهد و هر جمله یک تکه است، این متد به‌جای
     * بازنویسی کل لیست، فقط اقلام تازه را اضافه می‌کند تا فروشنده بتواند یکی‌یکی
     * بگوید و همان لحظه در لیست ببیند. پردازش هر تکه با Mutex سریالی می‌شود تا
     * ترتیب گفتار در لیست حفظ شود.
     */
    fun appendVoiceTranscript(chunk: String) {
        val text = chunk.trim()
        if (text.isBlank()) return
        val generation = voiceGeneration
        voiceTranscript = if (voiceTranscript.isBlank()) text else "$voiceTranscript، $text"
        voiceError = null
        voiceInFlight++
        voiceParsing = true
        scope.launch {
            try {
                voiceParseMutex.withLock {
                    if (generation != voiceGeneration) return@withLock
                    val hasKey = !storeOrNull?.geminiApiKey.isNullOrBlank()
                    val consentGranted = storeOrNull?.geminiTranscriptConsentGranted == true
                    val cooling = System.currentTimeMillis() < geminiCooldownUntil
                    val items = if (!hasKey || !consentGranted || cooling) {
                        // بدون کلید/رضایت یا در دورهٔ کول‌داون: فقط پردازش محلی
                        com.hydro.salimvand.data.voice.VoiceRuleParser.parse(text)
                    } else {
                        try {
                            com.hydro.salimvand.data.voice.GeminiVoiceParser(
                                apiKeyProvider = { storeOrNull?.geminiApiKey }
                            ).parse(text)
                        } catch (e: com.hydro.salimvand.data.voice.GeminiVoiceParser.MissingKeyException) {
                            com.hydro.salimvand.data.voice.VoiceRuleParser.parse(text)
                        } catch (e: Exception) {
                            // فیلترینگ/سهمیه/خطای شبکه: پارسر محلی جواب می‌دهد، فقط اطلاع بده
                            geminiCooldownUntil = System.currentTimeMillis() + geminiCooldownMs
                            if (generation == voiceGeneration) {
                                voiceError = "جمینی در دسترس نبود؛ از پردازش محلی استفاده شد."
                            }
                            com.hydro.salimvand.data.voice.VoiceRuleParser.parse(text)
                        }
                    }
                    if (generation != voiceGeneration) return@withLock
                    if (items.isEmpty()) {
                        voiceError = "«$text» به قلم قابل‌فهم تبدیل نشد؛ شمرده‌تر بگویید."
                    } else {
                        items.forEach { appendVoiceItem(it) }
                    }
                }
            } finally {
                if (generation == voiceGeneration) {
                    voiceInFlight = (voiceInFlight - 1).coerceAtLeast(0)
                    voiceParsing = voiceInFlight > 0
                }
            }
        }
    }

    /** یک قلم گفته‌شده را با کاتالوگ تطبیق می‌دهد و ردیف پیش‌نویس می‌سازد */
    private fun appendVoiceItem(item: com.hydro.salimvand.data.voice.VoiceOrderItem) {
        // برای مطابقت با دیگر راه‌های افزودن (اسکن/انتخاب دستی) باید هم کاتالوگ محلی
        // و هم اقلام قابل فروش فاکتور جست‌وجو شوند — در غیر این صورت کالایی که
        // فقط در invoiceSaleItems است (یا در کاتالوگ با شناسهٔ دیگر است) با صوت
        // پیدا نمی‌شود و هویت یک قلم بین دو منبع گم می‌شود.
        val catalogSellable = products.filter { it.status == ProductStatus.ACTIVE }
        val saleSellable = invoiceSaleItems.filter { it.stock > 0 }
        val allSellable = (catalogSellable + saleSellable).distinctBy { it.id }
        val candidates = com.hydro.salimvand.data.voice.VoiceProductMatcher.match(
            query = item.query,
            products = allSellable,
            haystackOf = {
                com.hydro.salimvand.data.voice.VoiceProductMatcher.Haystack(
                    name = it.name,
                    brand = it.brand,
                    code = it.code,
                    partNumber = it.partNumber
                )
            }
        )
        // انتخاب خودکار فقط وقتی مطمئنیم: بهترین کاندید با فاصلهٔ کافی، یا تک‌کاندید
        // با امتیاز قابل‌قبول. وگرنه در ریویو نهایی کاربر انتخاب می‌کند.
        val auto = com.hydro.salimvand.data.voice.VoiceProductMatcher.bestOrNull(candidates)
            ?: candidates.singleOrNull()?.takeIf { it.score >= 0.5 }
        val selectedIndex = auto
            ?.let { best -> candidates.indexOfFirst { it.product.id == best.product.id } }
            ?: -1
        voiceLineCounter += 1
        voiceLines.add(
            VoiceDraftLine(
                id = voiceLineCounter,
                spoken = item.query,
                quantity = item.quantity,
                candidates = candidates.map { it.product },
                selectedIndex = selectedIndex
            )
        )
    }

    fun removeVoiceLine(id: Long) {
        voiceLines.removeAll { it.id == id }
    }

    fun setVoiceLineQuantity(id: Long, quantity: Int) {
        val index = voiceLines.indexOfFirst { it.id == id }
        if (index < 0) return
        val row = voiceLines[index]
        val max = row.selectedProduct?.stock?.coerceAtLeast(1) ?: 999
        voiceLines[index] = row.copy(quantity = quantity.coerceIn(1, max))
    }

    fun setVoiceLineSelection(id: Long, candidateIndex: Int) {
        val index = voiceLines.indexOfFirst { it.id == id }
        if (index < 0) return
        voiceLines[index] = voiceLines[index].copy(selectedIndex = candidateIndex)
    }

    /** افزودن گروهی: ردیف‌های انتخاب‌شده با یک ضربه وارد سبد فاکتور می‌شوند */
    fun confirmVoiceOrder() {
        var added = 0
        var skipped = 0
        voiceLines.forEach { row ->
            val product = row.selectedProduct
            if (product == null) skipped++ else { addToCart(product, row.quantity); added++ }
        }
        clearVoiceOrder()
        closeSheet()
        showToast(
            if (skipped == 0) "$added قلم به فاکتور اضافه شد."
            else "$added قلم اضافه شد؛ $skipped قلم پیدا/انتخاب نشد.",
            if (skipped == 0) ToastKind.Success else ToastKind.Info
        )
    }


    // ---------- اسکن بارکد (رفتار بارکدخوان فروشگاهی) ----------

    /** هدف اسکن: افزودن به فاکتور جاری یا فقط جست‌وجوی کالا */
    enum class BarcodeScanMode { CART, LOOKUP }

    /** نتیجهٔ یک اسکن برای نمایش روی شیت */
    enum class ScanStatus { ADDED, INCREMENTED, STOCK_LIMIT, OUT_OF_STOCK, NOT_FOUND, ERROR }

    data class BarcodeScanFeedback(
        val id: Long,
        val code: String,
        val status: ScanStatus,
        val productName: String?,
        /** تعداد کالا در فاکتور پس از این اسکن */
        val quantity: Int,
        val sellPrice: Long
    )

    var barcodeScanMode by mutableStateOf(BarcodeScanMode.CART)
        private set
    var barcodeScanFeedback by mutableStateOf<BarcodeScanFeedback?>(null)
        private set
    var barcodeScanBusy by mutableStateOf(false)
        private set
    /** آخرین کد اسکن‌شده — فیلد شیت جست‌وجو با آن پر می‌شود */
    var barcodeLastQuery by mutableStateOf("")
        private set

    /** کدهایی که در همین جلسهٔ اسکن در کاتالوگ پیدا نشدند (فقط خواندن، مثل cart) */
    val barcodeScanMisses = mutableStateListOf<String>()

    /** کالاهایی که در همین جلسهٔ اسکن وارد فاکتور شده‌اند (ردیف‌های خود فاکتور) */
    private val barcodeSessionIds = mutableStateListOf<String>()
    val barcodeScanLines: List<CartLine>
        get() {
            // شناسه‌های جلسه ممکن است با شناسهٔ نهایی ردیف پس از ادغام فرق داشته
            // باشند (مثلاً ابتدا به‌صورت sale-X اضافه شده ولی بعد با صوت/دستی به
            // شناسهٔ کاتالوگ merge شده). پس روی itemId هم تطبیق می‌دهیم.
            val sessionItemIds = barcodeSessionIds.mapNotNull { sid ->
                resolveItemId(sid).ifBlank { null }
            }.toSet()
            return cart.filter { line ->
                if (barcodeSessionIds.any { it == line.productId }) return@filter true
                val lineItemId = resolveItemId(line.productId)
                lineItemId.isNotBlank() && lineItemId in sessionItemIds
            }
        }
    val barcodeScanQuantityTotal: Int
        get() = barcodeScanLines.sumOf { it.quantity }

    private var barcodeFeedbackCounter = 0L
    private val barcodeLookupMutex = kotlinx.coroutines.sync.Mutex()

    /** فاکتور در حال ارسال است → اقلام قفل‌اند و اسکن نباید چیزی اضافه کند */
    val invoiceLocked: Boolean
        get() = invoiceStatus == SyncStatus.PENDING || invoiceStatus == SyncStatus.SENDING

    fun startBarcodeScan(mode: BarcodeScanMode) {
        barcodeScanMode = mode
        barcodeScanFeedback = null
        barcodeScanMisses.clear()
        barcodeSessionIds.clear()
        if (mode == BarcodeScanMode.LOOKUP) {
            barcodeResult = null
            barcodeError = null
        }
        openSheet(AppSheetState.BarcodeScan)
    }

    fun clearBarcodeFeedback() {
        barcodeScanFeedback = null
    }

    /**
     * ورودی هر اسکن — از دوربین یا از بارکدخوان دستی/بلوتوثی (HID).
     *
     * اگر کالا در فاکتور باشد تعداد همان ردیف یکی بیشتر می‌شود و ردیف تکراری ساخته
     * نمی‌شود؛ سقف تعداد، موجودی انبار است. هیچ اسکنی بدون کالای متناظر ثبت نمی‌شود.
     */
    fun submitBarcode(rawCode: String) {
        val code = rawCode.trim()
        if (code.isEmpty()) return
        barcodeLastQuery = code

        if (barcodeScanMode == BarcodeScanMode.LOOKUP) {
            // حالت جست‌وجو: نتیجه در شیت جست‌وجو با بارکد نشان داده می‌شود
            lookupBarcode(code)
            openSheet(AppSheetState.Barcode)
            return
        }
        if (invoiceLocked) {
            publishBarcodeFeedback(code, ScanStatus.ERROR, null, 0, 0L)
            showToast("فاکتور در حال ارسال است؛ بعد از پایان دوباره اسکن کنید.")
            return
        }
        val repository = repositoryOrNull
        val expectedAccountKey = repository?.accountKeySnapshot
        scope.launch {
            // سریالی تا اسکن‌های پشت‌سرهم به ترتیب گفتار/اسکن ثبت شوند
            barcodeLookupMutex.withLock {
                if (repository != null && repository.accountKeySnapshot != expectedAccountKey) return@withLock
                barcodeScanBusy = true
                fun applyProduct(product: Product?) {
                    if (product == null) {
                        if (barcodeScanMisses.none { it == code }) {
                            if (barcodeScanMisses.size >= 8) barcodeScanMisses.removeAt(0)
                            barcodeScanMisses.add(code)
                        }
                        publishBarcodeFeedback(code, ScanStatus.NOT_FOUND, null, 0, 0L)
                        return
                    }
                    if (barcodeSessionIds.none { it == product.id }) barcodeSessionIds.add(product.id)
                    // تعداد فعلی «همان قلم موجودی» در سبد — نه فقط با شناسهٔ محلی یکسان
                    val existing = CartRules.mergeIndex(
                        cart.map { it.productId to resolveItemId(it.productId) },
                        product.id,
                        resolveIncomingItemId(product)
                    ).takeIf { it >= 0 }?.let { cart[it].quantity }
                    when (val outcome = BarcodeCartRules.apply(existing, product.stock)) {
                        is BarcodeCartRules.Outcome.Added -> {
                            addToCart(product, 1)
                            publishBarcodeFeedback(
                                code, ScanStatus.ADDED, product, outcome.quantity, product.sellPrice
                            )
                        }
                        is BarcodeCartRules.Outcome.Incremented -> {
                            addToCart(product, 1)
                            publishBarcodeFeedback(
                                code, ScanStatus.INCREMENTED, product, outcome.quantity, product.sellPrice
                            )
                        }
                        is BarcodeCartRules.Outcome.StockLimit -> {
                            publishBarcodeFeedback(
                                code, ScanStatus.STOCK_LIMIT, product, outcome.quantity, product.sellPrice
                            )
                        }
                        BarcodeCartRules.Outcome.OutOfStock -> {
                            publishBarcodeFeedback(
                                code, ScanStatus.OUT_OF_STOCK, product, existing ?: 0, product.sellPrice
                            )
                        }
                    }
                }
                try {
                    if (repository != null) {
                        repository.withAccountTransition(expectedAccountKey) {
                            applyProduct(resolveScannedProduct(code) { variant ->
                                repository.lookupBarcode(variant)
                            })
                        }
                    } else {
                        applyProduct(resolveScannedProduct(code) { null })
                    }
                } catch (e: Exception) {
                    if (repository == null || repository.accountKeySnapshot == expectedAccountKey) {
                        publishBarcodeFeedback(code, ScanStatus.ERROR, null, 0, 0L)
                    }
                } finally {
                    if (repository == null || repository.accountKeySnapshot == expectedAccountKey) {
                        barcodeScanBusy = false
                    }
                }
            }
        }
    }

    /** کم/زیاد کردن تعداد یک ردیف اسکن‌شده؛ رسیدن به صفر یعنی حذف ردیف */
    fun changeScannedLineQuantity(productId: String, delta: Int) {
        val line = cart.firstOrNull { it.productId == productId } ?: return
        setCartQuantity(productId, line.quantity + delta)
    }

    /**
     * کد اسکن‌شده → کالای کاتالوگ.
     * ترتیب: اقلام قابل فروش فاکتور (موجودی به‌روز از سرور) → کل کاتالوگ محلی
     * (آفلاین) → جست‌وجوی سرور با نامزدهای مختلف کد (فاصله/خط‌تیره، صفر پیشوند).
     */
    private suspend fun resolveScannedProduct(
        code: String,
        lookupBarcode: suspend (String) -> ProductEntity?
    ): Product? {
        BarcodeCodes.matchLocal(code, invoiceSaleItems)?.let { return it }
        BarcodeCodes.matchLocal(code, products)?.let { return it }
        for (variant in BarcodeCodes.variants(code)) {
            val entity = try {
                lookupBarcode(variant)
            } catch (_: Exception) {
                null
            }
            if (entity != null) return EntityMapper.productView(entity)
        }
        return null
    }

    private fun publishBarcodeFeedback(
        code: String,
        status: ScanStatus,
        product: Product?,
        quantity: Int,
        sellPrice: Long
    ) {
        barcodeFeedbackCounter += 1
        barcodeScanFeedback = BarcodeScanFeedback(
            id = barcodeFeedbackCounter,
            code = BarcodeCodes.display(code),
            status = status,
            productName = product?.name,
            quantity = quantity,
            sellPrice = sellPrice
        )
    }

    fun selectCustomer(customer: Customer) {
        this.customer = customer
        // برای مشتری موجود، آدرس پیش‌فرض از پروفایل پر می‌شود؛ کاربر می‌تواند در فرم
        // فاکتور آن را ویرایش کند (ویرایش فقط snapshot همین فاکتور است و پروفایل
        // دائمی را تغییر نمی‌دهد — قرارداد بک‌اند).
        this.customerAddress = customer.address
        closeSheet()
        showToast("مشتری «${customer.name}» انتخاب شد.")
    }

    /**
     * ثبت فاکتور: ابتدا پیش‌نویس محلی با شمارهٔ موقت، و فقط بعد از تأیید سرور
     * شمارهٔ رسمی صادر می‌شود.
     */
    /** دریافت گزینه‌های فرم فاکتور (آنلاین + کش) — قرارداد: فرم فقط بعد از موفقیت فعال است */
    fun fetchInvoiceOptions() {
        val repository = repositoryOrNull ?: return
        val expectedAccountKey = repository.accountKeySnapshot
        if (invoiceOptionsLoading || invoiceOptionsLoaded) return
        invoiceOptionsLoading = true
        scope.launch {
            if (repository.accountKeySnapshot != expectedAccountKey) return@launch
            try {
                repository.withAccountTransition(expectedAccountKey) {
                    val options = loadInvoiceOptions() ?: return@withAccountTransition
                    invoiceSaleItems = options.items
                        .map { EntityMapper.invoiceSaleItem(it) }
                        .filter { it.itemId.isNotBlank() }
                    storeAddress = options.storeAddress
                    storePhone = options.storePhone
                    storeLogoUrl = options.storeLogoUrl
                    invoiceOptionsLoaded = invoiceSaleItems.isNotEmpty()
                }
            } catch (e: Exception) {
                if (repository.accountKeySnapshot == expectedAccountKey) {
                    showToast("دریافت گزینه‌های فاکتور ناموفق: ${errorMessage(e)}", ToastKind.Error)
                }
            } finally {
                if (repository.accountKeySnapshot == expectedAccountKey) invoiceOptionsLoading = false
            }
        }
    }

    fun submitInvoice() {
        if (cart.isEmpty()) {
            showToast("سبد خرید خالی است.", ToastKind.Error)
            return
        }
        if (invoiceStatus == SyncStatus.PENDING || invoiceStatus == SyncStatus.SENDING) {
            showToast("فاکتور در حال ارسال است؛ کمی صبر کنید.")
            return
        }
        invoiceCounter += 1
        val temp = "LOCAL-${deviceId.takeLast(8)}-${invoiceCounter.toString().padStart(4, '0')}"
        draftNumber = temp
        // پیش‌نویس: شماره رسمی نیست تا سرور applied کند (قرارداد: شروع با DRAFT)
        invoiceStatus = SyncStatus.DRAFT
        officialNumber = null
        paymentStatus = SyncStatus.NONE
        lastInvoiceServerId = null
        // ورودی سبد ممکن است از نسخهٔ قدیمی اپ ردیف تکراری داشته باشد؛ سرور تکرار
        // «شناسهٔ قلم موجودی» را رد می‌کند، پس پیش از ارسال ادغام می‌شود.
        val lines = CartRules.mergeDuplicates(cart.toList()) { resolveItemId(it) }
        val subtotal = lines.sumOf { it.unitPrice * it.quantity }
        // محاسبهٔ مبلغ تخفیف — با همان قاعدهٔ getter عمومی (امن در برابر تکرار ردیف)
        val safePercent = invoiceDiscountPercent.coerceIn(0, 100)
        val discountRial: Long = if (subtotal <= 0L || safePercent <= 0) 0L
            else (subtotal * safePercent / 100).coerceIn(0L, subtotal)
        val total = (subtotal - discountRial).coerceAtLeast(0L)
        lastInvoiceTotal = total

        val repository = repositoryOrNull
        val expectedAccountKey = repository?.accountKeySnapshot
        if (repository == null) {
            // حالت نمونه (بدون اتصال به سرور)
            enqueue("invoice.create", "صدور فاکتور ${lines.size} قلمی") {
                invoiceStatus = SyncStatus.APPLIED
                officialNumber = "SLM-${(1400 + invoiceCounter)}-${(1000 + invoiceCounter)}"
                cart.clear()
                customer = null
                customerAddress = ""
                invoiceNotes = ""
                invoiceDiscountPercent = 0
                showToast("فاکتور با شمارهٔ $officialNumber صادر شد.", ToastKind.Success)
                scope.launch {
                    delay(3400)
                    invoiceStatus = SyncStatus.NONE
                    draftNumber = null
                    officialNumber = null
                }
            }
            showToast("پیش‌نویس فاکتور ثبت شد؛ شمارهٔ رسمی بعد از تأیید سرور نمایش داده می‌شود.", ToastKind.Success)
            return
        }

        // گیت نقش: فقط seller/manager/super_admin اجازهٔ صدور فاکتور دارند (اعلام ایجنت سرور)
        invoiceRoleError(storeOrNull?.userRole)?.let {
            invoiceStatus = SyncStatus.NONE
            draftNumber = null
            showToast(it, ToastKind.Error)
            return
        }

        // گیت قرارداد: فرم فقط بعد از دریافت موفق گزینه‌های فاکتور فعال است
        if (!invoiceOptionsLoaded) {
            fetchInvoiceOptions()
            invoiceStatus = SyncStatus.NONE
            draftNumber = null
            showToast("در حال دریافت گزینه‌های فاکتور از سرور؛ چند لحظه بعد دوباره تلاش کنید.", ToastKind.Error)
            return
        }

        // حالت واقعی: هر قلم باید شناسهٔ آیتم موجودیِ سرور را داشته باشد
        val items = lines.mapNotNull { line ->
            val itemId = resolveItemId(line.productId)
                .ifBlank { productById(line.productId)?.itemId.orEmpty() }
            if (itemId.isBlank()) null else Triple(itemId, line.quantity, line.unitPrice)
        }
        if (items.size != lines.size) {
            invoiceStatus = SyncStatus.NONE
            draftNumber = null
            showToast("یکی از کالاها شناسهٔ موجودیِ سرور را ندارد؛ پس از همگام‌سازی دوباره تلاش کنید.", ToastKind.Error)
            return
        }

        // قرارداد: قبل از ارسال، موجودی محلی دوباره بررسی می‌شود (تصمیم نهایی با سرور است)
        val shortLine = lines.firstOrNull { line ->
            val product = productById(line.productId)
                ?: invoiceSaleItems.firstOrNull { it.id == line.productId }
            product == null || product.stock < line.quantity
        }
        if (shortLine != null) {
            invoiceStatus = SyncStatus.NONE
            draftNumber = null
            val name = productById(shortLine.productId)?.name ?: "کالا"
            showToast("موجودی «$name» کافی نیست؛ سبد را به‌روز کنید.", ToastKind.Error)
            return
        }

        // مشتری سروری فقط وقتی شناسه می‌فرستد که واقعاً از سرور آمده باشد؛
        // در غیر این صورت (حضوری/جدید/نمونه) فقط نام و شماره ارسال می‌شود
        val selected = customer
        val isServerCustomer = customersFromServer && selected != null &&
            selected.id.isNotBlank() &&
            !selected.id.startsWith("c-new-") && selected.id != "walkin" &&
            !selected.isWalkIn

        scope.launch {
            try {
                // پیش‌نویس محلی با DRAFT شروع می‌شود؛ شمارهٔ LOCAL رسمی نیست
                // تا سرور تأیید کند (قرارداد فاکتور ایجنت سرور)
                val draftId = UUID.randomUUID().toString()
                // ایجنت سرور: فعلاً customerId در invoice.create استفاده نمی‌شود؛
                // برای همهٔ مشتری‌ها (سروری/جدید) نام و موبایل inline ارسال می‌شود
                val typedName = selected?.name?.takeIf { it.isNotBlank() && selected?.isWalkIn != true }
                val typedPhone = selected?.phone?.takeIf { it.isNotBlank() }
                val snapshotAddress = customerAddress.trim().ifBlank { null }
                // notes پروفایل مشتری (مجزا از notes فاکتور) — از customer.notes گرفته می‌شود
                // که در CustomerPicker درج شده است. notes فاکتور روی invoice باقی می‌ماند.
                val customerNotes = selected?.notes?.trim()?.ifBlank { null }
                // مشتری جدید: اول customer.create در صف می‌رود (FIFO)؛ فاکتور
                // همچنان نام/موبایل/آدرس را inline دارد پس منتظر applied نمی‌مانیم.
                // اگر همین موبایل قبلاً در سرور ثبت شده، دوباره ثبت نمی‌کنیم.
                // آدرس/notes در payload customer.create می‌آیند تا در پروفایل ذخیره شوند.
                if (!isServerCustomer && !typedName.isNullOrBlank()) {
                    val existingId = typedPhone?.let {
                        repository.findCustomerIdByPhone(it, expectedAccountKey)
                    }
                    if (typedPhone.isNullOrBlank() || existingId.isNullOrBlank()) {
                        repository.enqueue(
                            type = ApiConfig.OP_CUSTOMER_CREATE,
                            payload = OperationPayloads.customerCreate(
                                name = typedName,
                                mobile = typedPhone,
                                address = snapshotAddress,
                                notes = customerNotes
                            ),
                            title = "ثبت مشتری $typedName",
                            relatedId = draftId,
                            expectedAccountKey = expectedAccountKey
                        )
                    }
                }
                val draft = DraftInvoiceEntity(
                    id = draftId,
                    localNumber = temp,
                    customerId = selected?.id.orEmpty(),
                    customerName = selected?.name.orEmpty(),
                    customerAddress = customerAddress,
                    itemsJson = draftJson.encodeToString(lines),
                    subtotal = subtotal,
                    discount = discountRial,
                    total = total,
                    notes = invoiceNotes,
                    paymentMethod = paymentMethod.apiValue,
                    status = ApiConfig.STATUS_DRAFT
                )
                repository.saveDraft(draft, expectedAccountKey)
                // DRAFT ← PENDING و درج Command با یک تراکنش انجام می‌شوند تا
                // پاسخ سریع سرور قبل از ثبت operationId روی Draft گم نشود.
                repository.enqueueInvoiceCreate(
                    payload = OperationPayloads.invoiceCreate(
                        items = items,
                        // فعلاً null: ایجنت سرور اعلام کرد customerId در invoice.create استفاده نمی‌شود
                        customerId = null,
                        notes = invoiceNotes.ifBlank { null },
                        customerName = typedName,
                        customerMobile = typedPhone,
                        customerAddress = snapshotAddress,
                        discountRial = discountRial
                    ),
                    title = "صدور فاکتور ${lines.size} قلمی",
                    draft = draft,
                    expectedAccountKey = expectedAccountKey
                )
                if (repository.accountKeySnapshot != expectedAccountKey) return@launch
                lastDraftId = draftId
                showToast("پیش‌نویس فاکتور ثبت شد؛ شمارهٔ رسمی بعد از تأیید سرور نمایش داده می‌شود.", ToastKind.Success)
                // ارسال بی‌درنگ
                repository.pushNow(expectedAccountKey)
            } catch (e: Exception) {
                if (repository.accountKeySnapshot == expectedAccountKey) {
                    invoiceStatus = SyncStatus.FAILED
                    showToast("ثبت فاکتور ناموفق بود: ${errorMessage(e)}", ToastKind.Error)
                }
            }
        }
    }

    /**
     * ثبت یک بخش از پرداخت فاکتورِ جاری. برای پرداخت ترکیبی، این متد برای هر
     * روش جداگانه صدا زده می‌شود؛ باقی‌مانده به‌صورت بدهی همان فاکتور می‌ماند.
     * @param amountToman مبلغ این پرداخت به تومان
     */
    fun submitPayment(
        amountToman: Long,
        method: PaymentMethod,
        checks: List<com.hydro.salimvand.data.remote.PayCheck> = emptyList()
    ) {
        if (paymentStatus == SyncStatus.PENDING || paymentStatus == SyncStatus.SENDING) {
            showToast("پرداخت در حال ارسال است؛ کمی صبر کنید.")
            return
        }
        if (amountToman <= 0L) {
            showToast("مبلغ پرداخت معتبر نیست.", ToastKind.Error)
            return
        }
        val amountRial = EntityMapper.tomanToRial(amountToman)
        val remaining = currentInvoiceRemaining
        if (remaining <= 0L) {
            showToast("این فاکتور پیش‌تر به‌طور کامل تسویه شده است.")
            return
        }
        if (amountRial > remaining) {
            showToast("مبلغ پرداخت نمی‌تواند از ماندهٔ فاکتور بیشتر باشد.", ToastKind.Error)
            return
        }
        // قرارداد: credit به checks معتبر نیاز دارد (حداقل یک چک، تاریخ همه، جمع دقیق)
        if (method == PaymentMethod.CREDIT) {
            val checkError = OperationPayloads.validateChecks(checks, amountRial)
            if (checkError != null) {
                showToast(checkError, ToastKind.Error)
                return
            }
        }

        val repository = repositoryOrNull
        val expectedAccountKey = repository?.accountKeySnapshot
        if (repository == null) {
            // حالت نمونه (بدون اتصال به سرور)
            val demoNumber = officialNumber
            if (demoNumber == null || invoiceStatus != SyncStatus.APPLIED) {
                showToast("ابتدا باید فاکتور در سرور ثبت شود.")
                return
            }
            paymentStatus = SyncStatus.PENDING
            enqueue("invoice.pay", "پرداخت فاکتور $demoNumber") {
                paymentStatus = SyncStatus.APPLIED
                showToast("پرداخت ${amountRial.moneyRial()} تومان با روش «${method.label}» ثبت شد.", ToastKind.Success)
            }
            return
        }

        // گیت نقش: پرداخت فاکتور هم مثل صدور، مخصوص seller/manager/super_admin است
        invoiceRoleError(storeOrNull?.userRole)?.let { showToast(it); return }

        // حالت واقعی: پرداخت فقط بعد از Applied شدن invoice.create ارسال می‌شود
        val invoiceId = lastInvoiceServerId
        if (invoiceId.isNullOrBlank() || invoiceStatus != SyncStatus.APPLIED) {
            showToast("پرداخت فقط بعد از ثبت قطعی فاکتور در سرور ممکن است.")
            return
        }
        // وضعیت پرداخت باید از همان operationId خوانده شود، نه صرفاً از کلیک کاربر.
        // در غیر این صورت UI بعد از ACK موفق سرور روی «در حال ارسال» می‌ماند.
        paymentOperationId = null
        paymentStatus = SyncStatus.PENDING
        scope.launch {
            try {
                val queuedOperationId = repository.enqueue(
                    type = ApiConfig.OP_INVOICE_PAY,
                    payload = OperationPayloads.invoicePay(
                        invoiceId, amountRial, method.apiValue,
                        checks = checks.ifEmpty { null }
                    ),
                    title = "پرداخت ${amountRial.moneyRial()} تومان برای ${officialNumber ?: draftNumber.orEmpty()}",
                    // relatedId باید شناسهٔ واقعی فاکتور باشد تا failure/retry و
                    // جزئیات همان فاکتور را باز کنند، نه شناسهٔ محلی پیش‌نویس.
                    relatedId = invoiceId,
                    expectedAccountKey = expectedAccountKey
                )
                if (repository.accountKeySnapshot != expectedAccountKey) return@launch
                paymentOperationId = queuedOperationId
                showToast("این پرداخت ثبت شد؛ ماندهٔ فاکتور پس از تأیید سرور به‌روز می‌شود.", ToastKind.Success)
                repository.pushNow(expectedAccountKey)
            } catch (e: Exception) {
                if (repository.accountKeySnapshot == expectedAccountKey) {
                    paymentStatus = SyncStatus.FAILED
                    showToast("ثبت پرداخت ناموفق بود: ${errorMessage(e)}", ToastKind.Error)
                }
            }
        }
    }

    /**
     * پرداخت ماندهٔ یک فاکتور صادرشده (از فهرست فاکتورها).
     * مثل submitPayment یک عملیات مستقل invoice.pay است.
     */
    /** amount ورودی کاربر به تومان است و اینجا به ریال می‌رود */
    fun payServerInvoice(
        invoiceId: String,
        amount: Long,
        method: PaymentMethod,
        checks: List<com.hydro.salimvand.data.remote.PayCheck> = emptyList()
    ) {
        val repository = repositoryOrNull ?: return
        val expectedAccountKey = repository.accountKeySnapshot
        invoiceRoleError(storeOrNull?.userRole)?.let { showToast(it); return }
        if (amount <= 0L) {
            showToast("مبلغ پرداخت معتبر نیست.", ToastKind.Error)
            return
        }
        val invoice = serverInvoices.firstOrNull { it.id == invoiceId }
        val amountRial = EntityMapper.tomanToRial(amount)
        if (invoice != null && amountRial > invoice.remaining) {
            showToast("مبلغ پرداخت نمی‌تواند از ماندهٔ فاکتور بیشتر باشد.", ToastKind.Error)
            return
        }
        // قرارداد: credit به checks معتبر نیاز دارد (حداقل یک چک، تاریخ همه، جمع دقیق)
        if (method == PaymentMethod.CREDIT) {
            val checkError = OperationPayloads.validateChecks(checks, amountRial)
            if (checkError != null) {
                showToast(checkError, ToastKind.Error)
                return
            }
        }
        scope.launch {
            try {
                repository.enqueue(
                    type = ApiConfig.OP_INVOICE_PAY,
                    payload = OperationPayloads.invoicePay(
                        invoiceId, amountRial, method.apiValue,
                        checks = checks.ifEmpty { null }
                    ),
                    title = "پرداخت فاکتور ${invoice?.number ?: invoiceId}",
                    relatedId = invoiceId,
                    expectedAccountKey = expectedAccountKey
                )
                if (repository.accountKeySnapshot != expectedAccountKey) return@launch
                showToast("پرداخت ثبت شد و در صف ارسال قرار گرفت.", ToastKind.Success)
                repository.pushNow(expectedAccountKey)
            } catch (e: Exception) {
                if (repository.accountKeySnapshot == expectedAccountKey) {
                    showToast("ثبت پرداخت ناموفق بود: ${errorMessage(e)}", ToastKind.Error)
                }
            }
        }
    }

    // ---------- مدیریت پیش‌نویس‌های فاکتور ----------

    /** شروع فاکتور جدید: بنر فاکتور قبلی کنار می‌رود و سبد خالی می‌شود */
    fun startNewInvoice() {
        lastDraftId?.let { dismissedDraftIds.add(it) }
        clearedForDraftId = null
        invoiceDrafts.firstOrNull()?.let { dismissedDraftIds.add(it.id) }
        cart.clear()
        customer = null
        customerAddress = ""
        invoiceNotes = ""
        invoiceDiscountPercent = 0
        draftNumber = null
        officialNumber = null
        invoiceStatus = SyncStatus.NONE
        paymentStatus = SyncStatus.NONE
        paymentOperationId = null
        lastInvoiceServerId = null
        lastInvoiceTotal = 0L
        lastDraftId = null
    }

    /** برگرداندن یک پیش‌نویس به سبد برای اصلاح و ثبت دوباره */
    fun resumeDraft(id: String) {
        val view = invoiceDrafts.firstOrNull { it.id == id } ?: return
        if (view.status == SyncStatus.PENDING || view.status == SyncStatus.SENDING) {
            showToast("این پیش‌نویس در صف ارسال است؛ پس از تعیین تکلیف اصلاح کنید.", ToastKind.Error)
            return
        }
        if (view.status == SyncStatus.APPLIED) {
            showToast("این فاکتور قبلاً صادر شده و قابل ثبت دوباره نیست.", ToastKind.Error)
            return
        }
        if (view.status == SyncStatus.CONFLICT) {
            showToast("ابتدا تضاد را از صف همگام‌سازی حل کنید.")
            return
        }
        val repository = repositoryOrNull ?: return
        val expectedAccountKey = repository.accountKeySnapshot
        scope.launch {
            val entity = repository.draft(id, expectedAccountKey) ?: return@launch
            if (repository.accountKeySnapshot != expectedAccountKey) return@launch
            val lines = runCatching { draftJson.decodeFromString<List<CartLine>>(entity.itemsJson) }
                .getOrDefault(emptyList())
            if (lines.isEmpty()) {
                showToast("این پیش‌نویس قلمی ندارد.")
                return@launch
            }
            cart.clear()
            cart.addAll(lines)
            val existing = customers.firstOrNull { it.id == entity.customerId }
            customer = if (existing != null) {
                // برای مشتری سروری، آدرس فرم از draft می‌آید (ممکن است کاربر برای همین
                // فاکتور تغییر داده باشد) ولی پروفایل مشتری دست‌نخورده می‌ماند.
                existing
            } else {
                entity.customerName.takeIf { it.isNotBlank() }?.let {
                    Customer(
                        id = entity.customerId.ifBlank { "c-new-${entity.id}" },
                        name = it,
                        address = entity.customerAddress
                    )
                }
            }
            customerAddress = entity.customerAddress
            invoiceNotes = entity.notes
            // بازسازی درصد تخفیف از روی مبلغ ذخیره‌شده در پیش‌نویس تا اگر کاربر
            // فاکتور را بعد از قطعی اینترنت ادامه داد، تخفیف هم حفظ شود.
            val draftSubtotal = if (entity.subtotal > 0L) entity.subtotal else entity.total + entity.discount
            invoiceDiscountPercent = if (draftSubtotal > 0L && entity.discount > 0L) {
                ((entity.discount * 100L) / draftSubtotal).toInt().coerceIn(0, 100)
            } else 0
            paymentMethod = PaymentMethod.values().firstOrNull { it.apiValue == entity.paymentMethod }
                ?: PaymentMethod.CASH
            tab = AppTab.INVOICE
            showToast("پیش‌نویس به سبد برگشت؛ بازبینی و دوباره ثبت کنید.")
        }
    }

    fun deleteDraft(id: String) {
        val view = invoiceDrafts.firstOrNull { it.id == id }
        if (view != null && (view.status == SyncStatus.PENDING || view.status == SyncStatus.SENDING)) {
            showToast("پیش‌نویسی که در صف ارسال است حذف نمی‌شود.", ToastKind.Error)
            return
        }
        val repository = repositoryOrNull ?: return
        val expectedAccountKey = repository.accountKeySnapshot
        scope.launch {
            repository.deleteDraft(id, expectedAccountKey)
            if (repository.accountKeySnapshot == expectedAccountKey) showToast("پیش‌نویس حذف شد.")
        }
    }

    // ---------- فاکتورهای صادرشده، تاریخچه، بارکد ----------

    fun refreshInvoices() {
        val repository = repositoryOrNull ?: return
        val expectedAccountKey = repository.accountKeySnapshot
        if (invoicesLoading) return
        scope.launch {
            if (repository.accountKeySnapshot != expectedAccountKey) return@launch
            invoicesLoading = true
            try {
                repository.withAccountTransition(expectedAccountKey) { syncInvoices() }
            } catch (e: Exception) {
                if (repository.accountKeySnapshot == expectedAccountKey) {
                    showToast("دریافت فاکتورها ناموفق: ${errorMessage(e)}", ToastKind.Error)
                }
            } finally {
                if (repository.accountKeySnapshot == expectedAccountKey) invoicesLoading = false
            }
        }
    }

    fun openInvoiceDetail(id: String) {
        val repository = repositoryOrNull
        val expectedAccountKey = repository?.accountKeySnapshot
        selectedInvoice = serverInvoices.firstOrNull { it.id == id }
        openSheet(AppSheetState.InvoiceDetail(id))
        scope.launch {
            if (repository != null && repository.accountKeySnapshot != expectedAccountKey) return@launch
            invoiceDetailLoading = true
            try {
                repository?.withAccountTransition(expectedAccountKey) {
                    invoiceReturnContext(id)?.toServerInvoice()?.let { selectedInvoice = it }
                }
            } catch (e: Exception) {
                if (repository != null && repository.accountKeySnapshot == expectedAccountKey) {
                    showToast("دریافت جزئیات فاکتور ناموفق: ${errorMessage(e)}", ToastKind.Error)
                }
            } finally {
                if (repository == null || repository.accountKeySnapshot == expectedAccountKey) {
                    invoiceDetailLoading = false
                }
            }
        }
    }

    /**
     * شروع سناریوی مرجوعی از فاکتور انتخاب‌شده. context محدود مرجوعی (شناسهٔ
     * هر ردیف و مرجوعی‌های قبلی) از سرور خوانده می‌شود تا سقف مجاز همیشه تازه باشد.
     */
    fun openInvoiceReturn(id: String) {
        if (invoiceReturnSubmitting) {
            showToast("مرجوعی قبلی هنوز در حال ثبت است؛ چند لحظه صبر کنید.")
            return
        }
        invoiceReturnRoleError(storeOrNull?.userRole)?.let {
            showToast(it, ToastKind.Error)
            return
        }
        val repository = repositoryOrNull
        val expectedAccountKey = repository?.accountKeySnapshot
        selectedInvoice = serverInvoices.firstOrNull { it.id == id }
        openSheet(AppSheetState.InvoiceReturn(id))
        scope.launch {
            if (repository != null && repository.accountKeySnapshot != expectedAccountKey) return@launch
            invoiceDetailLoading = true
            try {
                repository?.withAccountTransition(expectedAccountKey) {
                    serverInvoice(id)?.toServerInvoice()?.let { selectedInvoice = it }
                }
            } catch (e: Exception) {
                if (repository != null && repository.accountKeySnapshot == expectedAccountKey) {
                    showToast("دریافت فاکتور ناموفق: ${errorMessage(e)}", ToastKind.Error)
                }
            } finally {
                if (repository == null || repository.accountKeySnapshot == expectedAccountKey) {
                    invoiceDetailLoading = false
                }
            }
        }
    }

    /**
     * ثبت آنلاین مرجوعی. Backend فعلاً برای return Sync command منتشر نکرده است؛
     * پس برای جلوگیری از duplicate، عملیات در صف آفلاین قرار نمی‌گیرد و در صورت
     * خطا کاربر باید پیش از تلاش دوباره وضعیت فاکتور را تازه کند.
     */
    fun submitInvoiceReturn(
        invoiceId: String,
        invoiceItemId: String,
        quantity: Int,
        reason: String,
        restock: Boolean
    ): Boolean {
        val invoice = selectedInvoice?.takeIf { it.id == invoiceId }
            ?: serverInvoices.firstOrNull { it.id == invoiceId }
        if (invoice == null) {
            showToast("فاکتور انتخاب‌شده پیدا نشد؛ فهرست را به‌روزرسانی کنید.", ToastKind.Error)
            return false
        }
        if (invoice.status.equals("voided", ignoreCase = true)) {
            showToast("فاکتور باطل‌شده قابل مرجوعی نیست.", ToastKind.Error)
            return false
        }
        val line = invoice.items.firstOrNull { it.id == invoiceItemId }
        if (line == null || line.returnableQuantity <= 0) {
            showToast("این قلم دیگر تعداد قابل مرجوعی ندارد؛ فاکتور را به‌روزرسانی کنید.", ToastKind.Error)
            return false
        }
        if (quantity !in 1..line.returnableQuantity) {
            showToast("تعداد مرجوعی باید بین ۱ تا ${line.returnableQuantity.farsi()} باشد.")
            return false
        }
        if (reason.trim().isBlank()) {
            showToast("دلیل مرجوعی را انتخاب یا وارد کنید.", ToastKind.Error)
            return false
        }
        invoiceReturnRoleError(storeOrNull?.userRole)?.let {
            showToast(it, ToastKind.Error)
            return false
        }
        val repository = repositoryOrNull
        if (repository == null) {
            showToast("ثبت مرجوعی فقط با اتصال به سرور انجام می‌شود.")
            return false
        }
        if (invoiceReturnSubmitting) return false

        val expectedAccountKey = repository.accountKeySnapshot
        invoiceReturnSubmitting = true
        scope.launch {
            try {
                repository.withAccountTransition(expectedAccountKey) {
                    val refreshed = returnInvoiceItem(
                        invoiceId = invoiceId,
                        invoiceItemId = invoiceItemId,
                        quantity = quantity,
                        reason = reason.trim(),
                        restock = restock
                    )
                    // POST موفق، ثبت مالی قطعی است؛ شکست summary نباید retry خطرناک بسازد.
                    val summary = runCatching { fetchInventorySummary() }.getOrNull()
                    refreshed?.toServerInvoice()?.let { selectedInvoice = it }
                    summary?.let { inventorySummary = it }
                    showToast(
                        "${quantity.farsi()} عدد «${line.productName}» مرجوع شد" +
                            if (restock) " و به موجودی انبار برگشت." else "؛ قطعه به انبار برنگشت.",
                        ToastKind.Success
                    )
                    // پس از پاسخ قطعی سرور، کاربر به جزئیات فاکتور تازه‌شده برمی‌گردد.
                    if (activeSheet is AppSheetState.InvoiceReturn) {
                        activeSheet = AppSheetState.InvoiceDetail(invoiceId)
                    }
                }
            } catch (e: Exception) {
                // timeout/network error می‌تواند بعد از رسیدن درخواست رخ دهد. هیچ POST
                // دیگری نمی‌زنیم؛ فقط وضعیت سرور را می‌خوانیم تا اپراتور پیش از تصمیم
                // برای تلاش دستی دوباره، سقف و تاریخچهٔ واقعی مرجوعی را ببیند.
                runCatching {
                    repository.withAccountTransition(expectedAccountKey) {
                        invoiceReturnContext(invoiceId)?.toServerInvoice()?.let { selectedInvoice = it }
                    }
                }
                if (repository.accountKeySnapshot == expectedAccountKey) {
                    showToast(
                        "ثبت مرجوعی ناموفق یا نامطمئن بود؛ وضعیت فاکتور را بررسی کنید و " +
                            "بدون مشاهدهٔ نتیجه، ثبت را تکرار نکنید: ${errorMessage(e)}",
                        ToastKind.Error
                    )
                }
            } finally {
                if (repository.accountKeySnapshot == expectedAccountKey) invoiceReturnSubmitting = false
            }
        }
        return true
    }

    private enum class InvoiceLinkRequest { READ, ISSUE, ROTATE }

    /** لینک ساخته/خوانده‌شده برای این نشست؛ کپی و اشتراک هرگز POST نمی‌زنند. */
    fun publicInvoiceLink(invoiceId: String): InvoicePublicLink? =
        invoicePublicLinks[invoiceId]?.takeIf { it.isUsable() }

    fun isInvoicePublicLinkLoading(invoiceId: String): Boolean =
        invoiceId in invoicePublicLinkLoadingIds

    /**
     * لینک فعال قبلی را با GET از سرور می‌خواند. کش فقط برای نمایش/کپی استفاده
     * می‌شود؛ بنابراین «بررسی لینک» واقعاً سرور را تازه می‌کند. اگر لینک فعال
     * وجود نداشته باشد onUnavailable فراخوانده می‌شود و هیچ POST انجام نمی‌شود.
     */
    fun loadInvoicePublicLink(
        invoiceId: String,
        onUnavailable: () -> Unit = {},
        onReady: (InvoicePublicLink) -> Unit = {}
    ) = requestInvoicePublicLink(
        invoiceId,
        InvoiceLinkRequest.READ,
        onUnavailable,
        onReady
    )

    /** صدور اولیهٔ لینک؛ caller فقط پس از تأیید صریح کاربر این متد را صدا می‌زند. */
    fun issueInvoicePublicLink(
        invoiceId: String,
        onReady: (InvoicePublicLink) -> Unit = {}
    ) = requestInvoicePublicLink(
        invoiceId,
        InvoiceLinkRequest.ISSUE,
        onUnavailable = {},
        onReady = onReady
    )

    /** چرخش صریح؛ POST مجدد لینک قبلی را revoke می‌کند. */
    fun regenerateInvoicePublicLink(
        invoiceId: String,
        onReady: (InvoicePublicLink) -> Unit = {}
    ) = requestInvoicePublicLink(
        invoiceId,
        InvoiceLinkRequest.ROTATE,
        onUnavailable = {},
        onReady = onReady
    )

    private fun requestInvoicePublicLink(
        invoiceId: String,
        operation: InvoiceLinkRequest,
        onUnavailable: () -> Unit,
        onReady: (InvoicePublicLink) -> Unit
    ) {
        val id = invoiceId.trim()
        if (id.isBlank()) return
        if (operation == InvoiceLinkRequest.READ) {
            invoicePublicLinks[id]?.let { cached ->
                if (!cached.isUsable()) {
                    // لینک منقضی یا پاسخ قبلی نامعتبر نباید دوباره کپی شود.
                    invoicePublicLinks.remove(id)
                }
            }
        }
        val repository = repositoryOrNull
        if (repository == null) {
            val action = if (operation == InvoiceLinkRequest.READ) "خواندن" else "ساخت"
            showToast("برای $action لینک عمومی، اتصال به سرور لازم است.", ToastKind.Error)
            return
        }
        val expectedAccountKey = repository.accountKeySnapshot
        if (id in invoicePublicLinkLoadingIds) return

        invoicePublicLinkLoadingIds.add(id)
        scope.launch {
            try {
                repository.withAccountTransition(expectedAccountKey) {
                    val link = when (operation) {
                        InvoiceLinkRequest.READ -> getInvoicePublicLink(id)
                        InvoiceLinkRequest.ISSUE, InvoiceLinkRequest.ROTATE ->
                            createInvoicePublicLink(id)
                    }?.takeIf { it.isUsable() }
                    if (link == null) {
                        if (operation == InvoiceLinkRequest.READ) {
                            // پاسخ available=false یعنی نسخهٔ کش‌شده هم دیگر قابل استفاده نیست.
                            invoicePublicLinks.remove(id)
                            showToast(
                                "لینک فعال ذخیره‌شده‌ای پیدا نشد؛ برای صدور لینک جدید از جزئیات فاکتور استفاده کنید.",
                                ToastKind.Info
                            )
                            onUnavailable()
                        } else {
                            invoicePublicLinks.remove(id)
                            throw ApiException(200, "پاسخ سرور شامل لینک عمومی معتبر نبود")
                        }
                    } else {
                        invoicePublicLinks[id] = link
                        showToast(
                            when (operation) {
                                InvoiceLinkRequest.READ -> "لینک عمومی فاکتور خوانده شد."
                                InvoiceLinkRequest.ISSUE -> "لینک عمومی فاکتور صادر شد."
                                InvoiceLinkRequest.ROTATE -> "لینک جدید آماده شد؛ لینک قبلی باطل شد."
                            },
                            ToastKind.Success
                        )
                        onReady(link)
                    }
                }
            } catch (e: Exception) {
                if (repository.accountKeySnapshot == expectedAccountKey) {
                    val action = when (operation) {
                        InvoiceLinkRequest.READ -> "دریافت لینک"
                        InvoiceLinkRequest.ISSUE -> "صدور لینک"
                        InvoiceLinkRequest.ROTATE -> "ساخت لینک جدید"
                    }
                    showToast("$action فاکتور ناموفق بود: ${errorMessage(e)}", ToastKind.Error)
                }
            } finally {
                if (repository.accountKeySnapshot == expectedAccountKey) {
                    invoicePublicLinkLoadingIds.remove(id)
                }
            }
        }
    }

    fun loadSummary() {
        if (isRefreshing) return
        val repository = repositoryOrNull
        if (repository == null) {
            inventorySummarySettled = true
            return
        }
        val expectedAccountKey = repository.accountKeySnapshot
        inventorySummarySettled = false
        scope.launch {
            try {
                repository.withAccountTransition(expectedAccountKey) {
                    fetchInventorySummary()?.let { inventorySummary = it }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (repository.accountKeySnapshot == expectedAccountKey) {
                    showToast("دریافت آمار انبار ناموفق: ${errorMessage(e)}", ToastKind.Error)
                }
            }
            if (repository.accountKeySnapshot == expectedAccountKey) {
                // fetchInventorySummary خطا را به null برمی‌گرداند؛ در هر دو حالت
                // درخواست settle شده و fallback محلی مجاز است.
                inventorySummarySettled = true
            }
        }
    }

    fun loadTransactions(productId: String) {
        val product = productById(productId) ?: return
        val repository = repositoryOrNull
        val expectedAccountKey = repository?.accountKeySnapshot
        transactionsTitle = product.name
        productTransactions = emptyList()
        if (product.itemId.isBlank()) {
            showToast("این کالا شناسهٔ موجودی سرور را ندارد.", ToastKind.Error)
            return
        }
        scope.launch {
            if (repository != null && repository.accountKeySnapshot != expectedAccountKey) return@launch
            transactionsLoading = true
            try {
                if (repository != null) {
                    repository.withAccountTransition(expectedAccountKey) {
                        val result = fetchTransactions(product.itemId)
                        productTransactions = result
                        if (result.isEmpty()) showToast("تاریخچه‌ای برای این کالا ثبت نشده است.")
                    }
                } else {
                    showToast("برای دریافت تاریخچه، اتصال به سرور لازم است.", ToastKind.Error)
                }
            } catch (e: Exception) {
                if (repository == null || repository.accountKeySnapshot == expectedAccountKey) {
                    showToast("دریافت تاریخچه ناموفق: ${errorMessage(e)}", ToastKind.Error)
                }
            } finally {
                if (repository == null || repository.accountKeySnapshot == expectedAccountKey) {
                    transactionsLoading = false
                }
            }
        }
    }

    /** دریافت روند قیمت فروش با تاریخ شمسی تولیدشده در سرور. */
    fun loadPriceHistory(productId: String) {
        val product = productById(productId) ?: return
        val repository = repositoryOrNull
        val expectedAccountKey = repository?.accountKeySnapshot
        priceHistoryTitle = product.name
        productPriceHistory = emptyList()
        if (product.itemId.isBlank()) {
            showToast("این کالا هنوز شناسهٔ موجودی سرور ندارد.")
            return
        }
        scope.launch {
            if (repository != null && repository.accountKeySnapshot != expectedAccountKey) return@launch
            priceHistoryLoading = true
            try {
                if (repository != null) {
                    repository.withAccountTransition(expectedAccountKey) {
                        productPriceHistory = fetchPriceHistory(product.itemId)
                    }
                } else {
                    showToast("برای دریافت تاریخچهٔ قیمت، اتصال به سرور لازم است.", ToastKind.Error)
                }
            } catch (e: Exception) {
                if (repository == null || repository.accountKeySnapshot == expectedAccountKey) {
                    showToast("دریافت تاریخچهٔ قیمت ناموفق: ${errorMessage(e)}", ToastKind.Error)
                }
            } finally {
                if (repository == null || repository.accountKeySnapshot == expectedAccountKey) {
                    priceHistoryLoading = false
                }
            }
        }
    }

    fun lookupBarcode(code: String) {
        val query = code.trim()
        if (query.isEmpty()) return
        // اول اقلام قابل فروش فاکتور (موجودی لحظه‌ای)، بعد کاتالوگ محلی، بعد سرور
        // (ترتیب مشابه resolveScannedProduct برای یکپارچگی رفتار اسکن/جست‌وجو)
        BarcodeCodes.matchLocal(query, invoiceSaleItems)?.let {
            barcodeResult = it
            barcodeError = null
            return
        }
        BarcodeCodes.matchLocal(query, products)?.let {
            barcodeResult = it
            barcodeError = null
            return
        }
        val repository = repositoryOrNull
        val expectedAccountKey = repository?.accountKeySnapshot
        scope.launch {
            if (repository != null && repository.accountKeySnapshot != expectedAccountKey) return@launch
            barcodeLoading = true
            barcodeError = null
            try {
                if (repository != null) {
                    repository.withAccountTransition(expectedAccountKey) {
                        var found: Product? = null
                        for (variant in BarcodeCodes.variants(query)) {
                            val entity = try {
                                repository.lookupBarcode(variant)
                            } catch (_: Exception) {
                                null
                            }
                            if (entity != null) {
                                found = EntityMapper.productView(entity)
                                break
                            }
                        }
                        if (found == null) {
                            barcodeResult = null
                            barcodeError = "کالایی با این بارکد پیدا نشد."
                        } else {
                            barcodeResult = found
                        }
                    }
                } else {
                    barcodeResult = null
                    barcodeError = "کالایی با این بارکد پیدا نشد."
                }
            } catch (e: Exception) {
                if (repository == null || repository.accountKeySnapshot == expectedAccountKey) {
                    barcodeResult = null
                    barcodeError = errorMessage(e)
                }
            } finally {
                if (repository == null || repository.accountKeySnapshot == expectedAccountKey) {
                    barcodeLoading = false
                }
            }
        }
    }

    fun clearBarcode() {
        barcodeResult = null
        barcodeError = null
    }

    /**
     * جست‌وجوی هوشمند محصول (قرارداد docs/android-product-search-guide).
     * overload رشته‌ای برای سازگاری باقی مانده؛ UI دیالوگ از overload criteria
     * استفاده می‌کند تا همهٔ فیلترها در هر صفحه یکسان بمانند.
     */
    fun searchMobileProducts(query: String) {
        searchMobileProducts(MobileProductSearchCriteria(query = query))
    }

    /** صفحهٔ اول را با snapshot کامل فیلترها می‌گیرد؛ q خالی هم لیستِ فیلترشدهٔ سرور است. */
    fun searchMobileProducts(criteria: MobileProductSearchCriteria) {
        val normalized = criteria.normalized()
        val repository = repositoryOrNull
        if (repository == null || authState != AuthState.LOGGED_IN) {
            // خارج از نشست: هیچ درخواستی نمی‌رود؛ UI روی فیلتر محلی می‌ماند
            mobileSearchJob?.cancel()
            resetMobileSearchState()
            return
        }
        if (mobileSearchRequestedCriteria == normalized && mobileSearchJob?.isActive == true) return
        mobileSearchJob?.cancel()
        val requestId = ++mobileSearchRequestId
        mobileSearchRequestedCriteria = normalized
        mobileSearchReady = false
        mobileSearchFromCache = false
        mobileSearchError = null
        // debounce ۳۰۰ms طبق قرارداد endpoint (سقف نرخ ۳۰۰ درخواست در دقیقه)
        mobileSearchJob = scope.launch {
            delay(MOBILE_SEARCH_DEBOUNCE_MS)
            runMobileSearch(normalized, page = 1, requestId = requestId)
        }
    }

    /** پاک‌کردن نتایج آنلاین؛ UI سپس می‌تواند با فیلتر محلی/کش ادامه دهد. */
    fun clearMobileSearch() {
        mobileSearchJob?.cancel()
        resetMobileSearchState()
    }

    /** دریافت صفحهٔ بعدی نتایج با همان snapshot فیلتر؛ ردیف‌های فعلی حفظ می‌شوند. */
    fun loadMoreMobileSearch() {
        val repository = repositoryOrNull ?: return
        if (authState != AuthState.LOGGED_IN) return
        if (mobileSearchLoading || mobileSearchLoadingMore) return
        if (!mobileSearchReady || mobileSearchFromCache) return
        if (mobileSearchPage >= mobileSearchTotalPages) return
        val criteria = mobileSearchCriteria
        val nextPage = mobileSearchPage + 1
        val requestId = mobileSearchRequestId
        val expectedAccountKey = repository.accountKeySnapshot
        scope.launch {
            if (repository.accountKeySnapshot != expectedAccountKey) return@launch
            mobileSearchLoadingMore = true
            try {
                repository.withAccountTransition(expectedAccountKey) {
                    val result = this.mobileProductSearch(criteria, nextPage)
                    // اگر criteria/حساب/درخواست meanwhile عوض شده، صفحهٔ قدیمی دور ریخته می‌شود
                    if (repository.accountKeySnapshot != expectedAccountKey) return@withAccountTransition
                    if (requestId != mobileSearchRequestId ||
                        mobileSearchRequestedCriteria != criteria || mobileSearchCriteria != criteria
                    ) return@withAccountTransition
                    mobileSearchError = null
                    serverProducts = serverProducts + result.products.map { EntityMapper.productView(it) }
                    mobileSearchTotal = result.total
                    mobileSearchPage = result.page
                    mobileSearchTotalPages = result.totalPages.coerceAtLeast(1)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (repository.accountKeySnapshot == expectedAccountKey &&
                    requestId == mobileSearchRequestId
                ) {
                    // صفحهٔ بعدی ناموفق: ردیف‌های فعلی حفظ می‌شوند و پیام خطا کنارشان می‌آید
                    mobileSearchError = errorMessage(e)
                }
            } finally {
                if (repository.accountKeySnapshot == expectedAccountKey &&
                    requestId == mobileSearchRequestId
                ) {
                    mobileSearchLoadingMore = false
                }
            }
        }
    }

    private suspend fun runMobileSearch(
        criteria: MobileProductSearchCriteria,
        page: Int,
        requestId: Long
    ) {
        val repository = repositoryOrNull ?: return
        val expectedAccountKey = repository.accountKeySnapshot
        if (page == 1) mobileSearchLoading = true else mobileSearchLoadingMore = true
        try {
            repository.withAccountTransition(expectedAccountKey) {
                val result = this.mobileProductSearch(criteria, page)
                // پاسخ عبارت/فیلتر/حساب قدیمی دور ریخته می‌شود
                if (repository.accountKeySnapshot != expectedAccountKey) return@withAccountTransition
                if (requestId != mobileSearchRequestId ||
                    mobileSearchRequestedCriteria != criteria
                ) return@withAccountTransition
                if (page > 1 && mobileSearchCriteria != criteria) return@withAccountTransition
                mobileSearchError = null
                mobileSearchFromCache = false
                mobileSearchCriteria = criteria
                mobileSearchQuery = criteria.query
                mobileSearchReady = true
                val rows = result.products.map { EntityMapper.productView(it) }
                if (page == 1) {
                    serverProducts = rows
                } else {
                    serverProducts = serverProducts + rows
                }
                mobileSearchTotal = result.total
                mobileSearchPage = result.page
                mobileSearchTotalPages = result.totalPages.coerceAtLeast(1)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (repository.accountKeySnapshot == expectedAccountKey &&
                requestId == mobileSearchRequestId && mobileSearchRequestedCriteria == criteria
            ) {
                if (page == 1) {
                    // آفلاین/خطا: از کش محلی استفاده می‌شود (فیلتر محلی در UI می‌ماند)
                    mobileSearchError = errorMessage(e)
                    mobileSearchFromCache = true
                    mobileSearchCriteria = criteria
                    mobileSearchQuery = criteria.query
                    mobileSearchReady = true
                    serverProducts = emptyList()
                    mobileSearchTotal = 0
                    mobileSearchTotalPages = 1
                    mobileSearchPage = 1
                } else {
                    mobileSearchError = errorMessage(e)
                }
            }
        } finally {
            if (repository.accountKeySnapshot == expectedAccountKey &&
                requestId == mobileSearchRequestId
            ) {
                if (page == 1) mobileSearchLoading = false else mobileSearchLoadingMore = false
            }
        }
    }

    /** پاک‌کردن کامل حالت جست‌وجوی موبایل — بعد از خروج/تعویض حساب هم فراخوانی می‌شود */
    private fun resetMobileSearchState() {
        mobileSearchJob?.cancel()
        mobileSearchJob = null
        mobileSearchRequestedCriteria = null
        mobileSearchRequestId++
        mobileSearchQuery = ""
        mobileSearchCriteria = MobileProductSearchCriteria()
        mobileSearchReady = false
        serverProducts = emptyList()
        mobileSearchLoading = false
        mobileSearchLoadingMore = false
        mobileSearchError = null
        mobileSearchTotal = 0
        mobileSearchTotalPages = 1
        mobileSearchPage = 1
        mobileSearchFromCache = false
    }

    fun searchServerCustomers(query: String) {
        val repository = repositoryOrNull ?: return
        val expectedAccountKey = repository.accountKeySnapshot
        scope.launch {
            if (repository.accountKeySnapshot != expectedAccountKey) return@launch
            serverCustomersLoading = true
            try {
                repository.withAccountTransition(expectedAccountKey) {
                    serverCustomers = this.searchServerCustomers(query).map {
                        Customer(
                            id = it.id,
                            name = it.name,
                            phone = it.phone,
                            address = it.address,
                            notes = it.notes,
                            balance = it.balance
                        )
                    }
                }
            } catch (e: Exception) {
                if (repository.accountKeySnapshot == expectedAccountKey) {
                    showToast("جست‌وجوی مشتری ناموفق: ${errorMessage(e)}", ToastKind.Error)
                }
            } finally {
                if (repository.accountKeySnapshot == expectedAccountKey) serverCustomersLoading = false
            }
        }
    }

    /** بارگذاری آخرین مشتریان سرور (search خالی = ۱۰۰ مشتری آخر برای picker) */
    fun loadInitialServerCustomers() {
        val repository = repositoryOrNull ?: return
        if (authState != AuthState.LOGGED_IN) return
        val expectedAccountKey = repository.accountKeySnapshot
        scope.launch {
            if (repository.accountKeySnapshot != expectedAccountKey) return@launch
            serverCustomersLoading = true
            try {
                repository.withAccountTransition(expectedAccountKey) {
                    serverCustomers = this.searchServerCustomers("").map {
                        Customer(
                            id = it.id,
                            name = it.name,
                            phone = it.phone,
                            address = it.address,
                            notes = it.notes,
                            balance = it.balance
                        )
                    }
                }
            } catch (e: Exception) {
                if (repository.accountKeySnapshot == expectedAccountKey) {
                    showToast("دریافت مشتریان ناموفق: ${errorMessage(e)}", ToastKind.Error)
                }
            } finally {
                if (repository.accountKeySnapshot == expectedAccountKey) serverCustomersLoading = false
            }
        }
    }

    // ---------- مدیریت دستی صف ----------

    fun retryOperation(operationId: String) {
        val repository = repositoryOrNull ?: return
        val expectedAccountKey = repository.accountKeySnapshot
        scope.launch {
            if (repository.retryOperation(operationId, expectedAccountKey)) {
                showToast("عملیات دوباره به صف برگشت.")
                runCatching { repository.pushNow(expectedAccountKey) }
            }
        }
    }

    fun retryAllFailed() {
        val repository = repositoryOrNull ?: return
        val expectedAccountKey = repository.accountKeySnapshot
        scope.launch {
            val count = repository.retryAllFailed(expectedAccountKey)
            if (repository.accountKeySnapshot != expectedAccountKey) return@launch
            if (count > 0) {
                showToast("$count عملیات دوباره به صف برگشت.")
                runCatching { repository.pushNow(expectedAccountKey) }
            } else {
                showToast("عملیات ناموفقی برای تلاش مجدد نیست.", ToastKind.Error)
            }
        }
    }

    fun dismissOperation(operationId: String) {
        val repository = repositoryOrNull ?: return
        val expectedAccountKey = repository.accountKeySnapshot
        scope.launch {
            repository.dismissOperation(operationId, expectedAccountKey)
            if (repository.accountKeySnapshot == expectedAccountKey) showToast("عملیات از صف حذف شد.")
        }
    }

    /**
     * تطبیق وضعیت عملیات‌های باز با سرور (جایگزین recover سروری که طبق قرارداد
     * 5d71ef4 ممنوع است): همان operationIdها استعلام می‌شوند، چیزی دوباره ساخته نمی‌شود.
     */
    fun reconcileQueue() {
        val repository = repositoryOrNull ?: return
        val expectedAccountKey = repository.accountKeySnapshot
        scope.launch {
            if (repository.accountKeySnapshot != expectedAccountKey) return@launch
            showToast("در حال بررسی وضعیت عملیات در سرور…")
            val ok = runCatching {
                repository.withAccountTransition(expectedAccountKey) {
                    reconcilePending()
                    refreshConflicts()
                    uploadPendingImages()
                }
            }.isSuccess
            if (repository.accountKeySnapshot == expectedAccountKey) {
                showToast(if (ok) "وضعیت عملیات به‌روز شد." else "بررسی ناموفق بود؛ اتصال را بررسی کنید.")
            }
        }
    }

    // ---------- تضادها ----------
    /** ثبت یک تضاد نمونه فقط در build آزمایشی؛ انتشار محصول هرگز آن را اضافه نمی‌کند. */
    fun simulateConflict() {
        if (!BuildConfig.DEBUG) return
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
        showToast("یک تضاد نمونه ثبت شد.", ToastKind.Success)
    }

    /**
     * حل تضاد: تا زمانی که سرور تصمیم را نپذیرد، تضاد به‌صورت محلی resolved نمی‌شود
     * و با Last-Write-Wins ساده حل نمی‌گردد.
     */
    fun resolveConflict(id: String, decision: ConflictDecision) {
        val index = conflicts.indexOfFirst { it.id == id }
        if (index < 0) return
        if (conflicts[index].status != "open") return

        val repository = repositoryOrNull
        if (repository == null) {
            // حالت نمونه (بدون اتصال به سرور)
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
            return
        }

        val expectedAccountKey = repository.accountKeySnapshot
        scope.launch {
            try {
                // تا زمانی که سرور تصمیم را نپذیرد، تضاد محلاً حل‌شده تلقی نمی‌شود
                val resolved = repository.withAccountTransition(expectedAccountKey) {
                    val current = conflicts.indexOfFirst { it.id == id }
                    if (current < 0 || conflicts[current].status != "open") {
                        return@withAccountTransition false
                    }
                    conflicts[current] = conflicts[current].copy(status = "resolving")
                    this.resolveConflict(id, decision.apiValue)
                    refreshConflicts()
                    pushPending()
                    true
                }
                if (resolved && repository.accountKeySnapshot == expectedAccountKey) {
                    showToast("تصمیم «${decision.label}» ثبت شد؛ نتیجه از سرور دریافت می‌شود.", ToastKind.Success)
                }
            } catch (e: Exception) {
                if (repository.accountKeySnapshot == expectedAccountKey) {
                    val retry = conflicts.indexOfFirst { it.id == id }
                    if (retry >= 0) conflicts[retry] = conflicts[retry].copy(status = "open")
                    showToast("ثبت تصمیم ناموفق بود: ${errorMessage(e)}", ToastKind.Error)
                }
            }
        }
    }

    // ---------- ورود و خروج ----------
    fun login(username: String, password: String) {
        if (authState == AuthState.LOGGING_IN) return
        val repository = repositoryOrNull
        if (repository == null) {
            showToast("لایهٔ داده آماده نیست.")
            return
        }
        authError = null
        inventorySummarySettled = false
        authState = AuthState.LOGGING_IN
        scope.launch {
            try {
                val switchedAccount = repository.login(username, password)
                if (switchedAccount) resetAccountScopedUi()
                authError = null
                accountSwitchWarning = null
                accountSwitchPreviousOwnerKnown = true
                // فقط نام کاربری برای ورود بعدی نگه داشته می‌شود؛ رمز ذخیره نمی‌شود.
                storeOrNull?.savedUsername = username
                authState = AuthState.LOGGED_IN
                observeLocalData()
                runCatching { repository.requeueWaitingAuth() }
                val displayName = storeOrNull?.userName?.takeIf { it.isNotBlank() }
                showToast(
                    if (displayName != null) "خوش آمدید $displayName؛ در حال دریافت اطلاعات از سرور…"
                    else "ورود موفق؛ در حال دریافت اطلاعات از سرور…",
                    ToastKind.Success
                )
                refreshProducts(silent = true)
            } catch (e: AccountSwitchBlockedException) {
                authState = AuthState.LOGGED_OUT
                accountSwitchWarning = e.pendingWork
                accountSwitchPreviousOwnerKnown = e.previousOwnerKnown
                authError = e.message
            } catch (e: Exception) {
                authState = AuthState.LOGGED_OUT
                authError = loginErrorMessage(e)
            }
        }
    }

    /** درخواست خروج؛ اگر دادهٔ حل‌نشده وجود داشته باشد، ابتدا هشدار می‌دهد. */
    fun logout() {
        if (logoutBusy) return
        val repository = repositoryOrNull
        val expectedAccountKey = repository?.accountKeySnapshot
        scope.launch {
            if (repository != null && repository.accountKeySnapshot != expectedAccountKey) return@launch
            val pending = repository?.pendingLocalWork() ?: PendingLocalWork()
            if (repository != null && repository.accountKeySnapshot != expectedAccountKey) return@launch
            if (pending.hasWork) {
                logoutWarning = pending
                return@launch
            }
            logoutBusy = true
            try {
                performLogout(discardPendingWork = false, expectedAccountKey = expectedAccountKey)
            } finally {
                logoutBusy = false
            }
        }
    }

    fun syncThenLogout() {
        if (logoutBusy) return
        val repository = repositoryOrNull
        val expectedAccountKey = repository?.accountKeySnapshot
        scope.launch {
            if (repository != null && repository.accountKeySnapshot != expectedAccountKey) return@launch
            logoutBusy = true
            try {
                runCatching { repository?.syncOnce(expectedAccountKey) }
                if (repository != null && repository.accountKeySnapshot != expectedAccountKey) return@launch
                val pending = repository?.pendingLocalWork() ?: PendingLocalWork()
                if (repository != null && repository.accountKeySnapshot != expectedAccountKey) return@launch
                if (pending.hasWork) {
                    logoutWarning = pending
                    showToast("هنوز کار محلیِ حل‌نشده وجود دارد؛ خروج چیزی را پاک نکرده است.")
                } else {
                    performLogout(discardPendingWork = false, expectedAccountKey = expectedAccountKey)
                }
            } finally {
                logoutBusy = false
            }
        }
    }

    fun discardAndLogout() {
        if (logoutBusy) return
        val repository = repositoryOrNull
        val expectedAccountKey = repository?.accountKeySnapshot
        scope.launch {
            if (repository != null && repository.accountKeySnapshot != expectedAccountKey) return@launch
            logoutBusy = true
            try {
                performLogout(discardPendingWork = true, expectedAccountKey = expectedAccountKey)
            } finally {
                logoutBusy = false
            }
        }
    }

    fun cancelLogout() {
        logoutWarning = null
    }

    private suspend fun performLogout(
        discardPendingWork: Boolean,
        expectedAccountKey: String?
    ) {
        val repository = repositoryOrNull
        if (repository == null) {
            showToast("لایهٔ داده آماده نیست؛ خروج محلی انجام نشد.")
            return
        }
        // بررسی صف، خروج سمت سرور و پاک‌سازی محلی زیر همان قفل انجام می‌شوند.
        val stillPending = try {
            repository.logout(discardPendingWork, expectedAccountKey) {
                runCatching { ServiceLocator.api().logout() }
                Unit
            }
        } catch (e: Exception) {
            if (repository.accountKeySnapshot == expectedAccountKey) {
                showToast("خروج انجام نشد: ${errorMessage(e)}")
            }
            return
        }
        if (stillPending != null) {
            logoutWarning = stillPending
            showToast("صف تغییر کرده است؛ دادهٔ حل‌نشده پاک نشد.")
            return
        }
        stopRealtimePolling()
        logoutWarning = null
        accountSwitchWarning = null
        accountSwitchPreviousOwnerKnown = true
        authState = AuthState.LOGGED_OUT
        authError = null
        resetAccountScopedUi()
        showToast("خروج انجام شد.", ToastKind.Success)
    }

    /** حذف دادهٔ حساب قبلی فقط پس از تأیید صریح گفت‌وگوی تعویض حساب. */
    fun discardPreviousAccountDataForSwitch() {
        if (logoutBusy) return
        val repository = repositoryOrNull
        if (repository == null) {
            authError = "لایهٔ داده آماده نیست؛ دادهٔ حساب قبلی حذف نشد."
            return
        }
        scope.launch {
            logoutBusy = true
            try {
                repository.discardLocalAccountDataForSwitch()
                resetAccountScopedUi()
                accountSwitchWarning = null
                accountSwitchPreviousOwnerKnown = true
                authError = null
                showToast("دادهٔ محلی حساب قبلی حذف شد؛ دوباره وارد شوید.")
            } catch (e: Exception) {
                authError = errorMessage(e)
            } finally {
                logoutBusy = false
            }
        }
    }

    fun cancelAccountSwitch() {
        accountSwitchWarning = null
        accountSwitchPreviousOwnerKnown = true
        authError = null
    }

    private fun resetAccountScopedUi() {
        cancelLocalDataObservers()
        publishingProductId = null
        productPublishFeedback = null
        productPublishFeedbackId = null
        operations.clear()
        conflicts.clear()
        cart.clear()
        categories.clear()
        categories.addAll(DemoData.categories)
        shelves.clear()
        shelves.addAll(LocationOrder.sortFlat(DemoData.shelves))
        customers.clear()
        customers.addAll(DemoData.customers)
        brands.clear()
        suppliers.clear()
        serverInvoices.clear()
        invoiceDrafts.clear()
        serverCustomers = emptyList()
        invoicePublicLinks.clear()
        invoicePublicLinkLoadingIds.clear()
        inventorySummary = null
        inventorySummarySettled = fastDemo
        selectedInvoice = null
        invoiceReturnSubmitting = false
        invoiceDetailLoading = false
        invoicesLoading = false
        invoiceSaleItems = if (fastDemo) DemoData.products.filter { it.stock > 0 } else emptyList()
        invoiceOptionsLoaded = fastDemo
        invoiceOptionsLoading = false
        storeAddress = ""
        storePhone = ""
        storeLogoUrl = ""
        productTransactions = emptyList()
        transactionsTitle = ""
        transactionsLoading = false
        productPriceHistory = emptyList()
        priceHistoryTitle = ""
        priceHistoryLoading = false
        barcodeResult = null
        barcodeError = null
        barcodeLoading = false
        barcodeScanFeedback = null
        barcodeScanBusy = false
        serverCustomersLoading = false
        resetMobileSearchState()
        isRefreshing = false
        clearVoiceOrder()
        categoriesFromServer = fastDemo
        shelvesFromServer = fastDemo
        customersFromServer = fastDemo
        shelvesRefreshing = false
        shelvesError = null
        shelvesReport = null
        dismissedDraftIds.clear()
        closeSheet()
        tab = AppTab.PRODUCTS
        dataLoaded = fastDemo
        products = DemoData.products
        startNewInvoice()
    }

    /** مشاهدهٔ جداول محلی (Room) و انعکاس آن‌ها در رابط کاربری */
    // ------------------------------------------------------------------ رِیل‌تایم

    /**
     * نوسازیِ پیوسته: هر ۱۵ ثانیه، در صورتی که برنامه جلوی صفحه باشد،
     * تغییرات سرور (Pull) گرفته و عملیات‌های در صف ارسال می‌شود؛
     * موجودی قطعی، فاکتورها و تضادها هم به‌روز می‌گردند.
     * این یعنی تغییرِ پنل مدیریت روی گوشی دیده می‌شود و برعکس.
     */
    private fun cancelLocalDataObservers() {
        localDataObserverJobs.forEach { it.cancel() }
        localDataObserverJobs.clear()
        localDataObservationAccountKey = null
    }

    private fun launchLocalDataObserver(
        repository: SyncRepository,
        expectedAccountKey: String,
        block: suspend () -> Unit
    ) {
        val job = scope.launch {
            if (repository.accountKeySnapshot != expectedAccountKey) return@launch
            block()
        }
        localDataObserverJobs += job
    }

    private fun startRealtimePolling() {
        if (fastDemo) return
        if (pollingJob?.isActive == true) return
        pollingJob = scope.launch {
            while (isActive) {
                delay(REALTIME_POLL_MS)
                if (authState != AuthState.LOGGED_IN) continue
                if (!AppForeground.visible) continue
                val repository = repositoryOrNull ?: continue
                // خطاها در خود مخزن ثبت می‌شوند؛ صف دست‌نخورده می‌ماند.
                runCatching { repository.syncRealtime() }
                // اگر refresh شکست خورد، مخزن فقط access-token را پاک می‌کند تا
                // عملیات‌ها waiting_auth بمانند؛ اینجا UI را به Login برمی‌گردانیم.
                if (!repository.isLoggedIn()) handleUnauthorized()
            }
        }
    }

    private fun stopRealtimePolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    private fun observeLocalData() {
        if (fastDemo) return
        val repository = repositoryOrNull ?: return
        val expectedAccountKey = repository.accountKeySnapshot?.takeIf { it.isNotBlank() } ?: return
        if (localDataObservationAccountKey == expectedAccountKey &&
            localDataObserverJobs.isNotEmpty() && localDataObserverJobs.all { it.isActive }
        ) return
        cancelLocalDataObservers()
        localDataObservationAccountKey = expectedAccountKey
        startRealtimePolling()
        // قرارداد: گزینه‌های فاکتور همان ابتدای ورود/شروع کش می‌شود تا فرم فعال شود
        fetchInvoiceOptions()
        launchLocalDataObserver(repository, expectedAccountKey) {
            repository.observeProducts().collect { list ->
                if (repository.accountKeySnapshot != expectedAccountKey) return@collect
                val bootstrapped = repository.hasBootstrapped()
                if (repository.accountKeySnapshot != expectedAccountKey) return@collect
                if (list.isNotEmpty() || bootstrapped) {
                    products = list.map { EntityMapper.productView(it) }
                    dataLoaded = true
                }
            }
        }
        launchLocalDataObserver(repository, expectedAccountKey) {
            repository.observeCategories().collect { list ->
                if (repository.accountKeySnapshot != expectedAccountKey) return@collect
                if (list.isNotEmpty()) {
                    categories.clear()
                    categories.add(
                        Category(id = "all", name = "همه", icon = CategoryIcon.ALL)
                    )
                    categories.addAll(
                        list.map {
                            Category(
                                id = it.id,
                                name = it.name,
                                icon = runCatching { CategoryIcon.valueOf(it.icon) }.getOrDefault(CategoryIcon.ALL)
                            )
                        }
                    )
                    categoriesFromServer = true
                }
            }
        }
        launchLocalDataObserver(repository, expectedAccountKey) {
            repository.observeBrands().collect { list ->
                if (repository.accountKeySnapshot != expectedAccountKey) return@collect
                brands.clear()
                brands.addAll(list.map { Brand(id = it.id, name = it.name) })
            }
        }
        launchLocalDataObserver(repository, expectedAccountKey) {
            repository.observeSuppliers().collect { list ->
                if (repository.accountKeySnapshot != expectedAccountKey) return@collect
                suppliers.clear()
                suppliers.addAll(list.map { Supplier(id = it.id, name = it.name) })
            }
        }
        launchLocalDataObserver(repository, expectedAccountKey) {
            repository.observeShelves().collect { list ->
                if (repository.accountKeySnapshot != expectedAccountKey) return@collect
                if (list.isNotEmpty()) {
                    shelves.clear()
                    shelves.addAll(
                        LocationOrder.sortFlat(
                            list.map {
                                Shelf(
                                    code = it.code,
                                    name = it.name,
                                    id = it.id,
                                    parentId = it.parentId,
                                    type = it.type
                                )
                            }
                        )
                    )
                    // فقط مکان‌های نوع «قفسه» با شناسهٔ سرور مقصد انتقال‌اند
                    shelvesFromServer = ShelfTargets.hasSelectableShelves(shelves)
                }
            }
        }
        launchLocalDataObserver(repository, expectedAccountKey) {
            repository.observeDrafts().collect { list ->
                if (repository.accountKeySnapshot != expectedAccountKey) return@collect
                invoiceDrafts.clear()
                invoiceDrafts.addAll(
                    list.map { draft ->
                        val lines = runCatching {
                            draftJson.decodeFromString<List<CartLine>>(draft.itemsJson)
                        }.getOrDefault(emptyList())
                        InvoiceDraftView(
                            id = draft.id,
                            localNumber = draft.localNumber,
                            customerName = draft.customerName.ifBlank { "بدون مشتری" },
                            itemCount = lines.size,
                            total = draft.total,
                            status = statusFrom(draft.status),
                            officialNumber = draft.officialNumber,
                            createdAt = draft.createdAt
                        )
                    }
                )
                // آخرین پیش‌نویسِ کنارگذاشته‌نشده، وضعیتِ بنر فاکتور را تعیین می‌کند
                val latest = list.firstOrNull { !dismissedDraftIds.contains(it.id) } ?: return@collect
                // فاکتورِ ثبت‌شدهٔ نشست‌های قبل بنر را اشغال نمی‌کند
                if (latest.status == ApiConfig.STATUS_APPLIED && latest.id != lastDraftId) return@collect
                draftNumber = latest.localNumber
                officialNumber = latest.officialNumber
                lastInvoiceServerId = latest.serverInvoiceId
                lastInvoiceTotal = latest.total
                invoiceStatus = statusFrom(latest.status)
                // اگر همین پیش‌نویسی که فرستادیم در سرور ثبت شد، سبد فقط یک بار خالی می‌شود
                if (latest.status == ApiConfig.STATUS_APPLIED && lastDraftId == latest.id &&
                    clearedForDraftId != latest.id && cart.isNotEmpty()
                ) {
                    clearedForDraftId = latest.id
                    cart.clear()
                    customer = null
                    customerAddress = ""
                    invoiceNotes = ""
                    invoiceDiscountPercent = 0
                    showToast("فاکتور با شمارهٔ ${latest.officialNumber ?: latest.localNumber} صادر شد.", ToastKind.Success)
                }
            }
        }
        launchLocalDataObserver(repository, expectedAccountKey) {
            repository.observeServerInvoices().collect { list ->
                if (repository.accountKeySnapshot != expectedAccountKey) return@collect
                serverInvoices.clear()
                serverInvoices.addAll(list.map { it.toServerInvoice() })
                selectedInvoice?.let { selected ->
                    serverInvoices.firstOrNull { it.id == selected.id }?.let { selectedInvoice = it }
                }
            }
        }
        launchLocalDataObserver(repository, expectedAccountKey) {
            repository.observeCustomers().collect { list ->
                if (repository.accountKeySnapshot != expectedAccountKey) return@collect
                if (list.isNotEmpty()) {
                    customers.clear()
                    customers.addAll(
                        list.map {
                            Customer(
                                id = it.id,
                                name = it.name,
                                phone = it.phone,
                                address = it.address,
                                notes = it.notes,
                                balance = it.balance
                            )
                        }
                    )
                    customersFromServer = true
                }
            }
        }
        launchLocalDataObserver(repository, expectedAccountKey) {
            repository.observeQueue().collect { list ->
                if (repository.accountKeySnapshot != expectedAccountKey) return@collect
                operations.clear()
                operations.addAll(
                    list.map { entity ->
                        OperationLog(
                            operationId = entity.operationId,
                            type = entity.type,
                            title = entity.title.ifBlank { SyncRepository.titleForType(entity.type) },
                            status = statusFrom(entity.status),
                            createdAt = entity.createdAt,
                            lastError = entity.lastError.orEmpty()
                        )
                    }
                )
                applyOperationStatuses(list)
                notifyNewFailures(list)
            }
        }
        launchLocalDataObserver(repository, expectedAccountKey) {
            repository.observeOpenConflicts().collect { list ->
                if (repository.accountKeySnapshot != expectedAccountKey) return@collect
                conflicts.clear()
                conflicts.addAll(
                    list.map { entity ->
                        SyncConflict(
                            id = entity.id,
                            operationId = entity.operationId,
                            type = entity.type.orEmpty(),
                            code = entity.code.orEmpty(),
                            title = entity.title,
                            serverStateJson = entity.serverStateJson,
                            status = entity.status,
                            resolution = entity.resolutionJson,
                            createdAt = entity.createdAt
                        )
                    }
                )
            }
        }
    }

    /**
     * وضعیت عملیات‌های جاری را روی کارت محصول منعکس می‌کند.
     * مقدار قطعی موجودی فقط از سرور می‌آید؛ این فقط نمایش وضعیت است.
     */
    /** خرابی‌هایی که پیامشان قبلاً به کاربر اعلام شده — هر خطا فقط یک‌بار تست می‌شود */
    private val announcedFailures = mutableSetOf<String>()
    private var queueFirstEmission = true

    /**
     * قرارداد پرداخت (بک‌اند 0ab735f): خطای 400 اصلاح‌پذیر (مثل تاریخ چک) retry
     * خودکار نمی‌شود؛ پیام دقیق سرور تست می‌شود و اگر شیت دیگری باز نباشد، فرم
     * پرداخت همان فاکتور دوباره باز می‌شود تا کاربر اصلاح کند و با operationId
     * جدید ارسال کند (ارسال مجدد فرم همیشه عملیات جدید می‌سازد و retry دستی هم
     * هیچ‌وقت payload را عوض نمی‌کند).
     */
    private fun notifyNewFailures(list: List<com.hydro.salimvand.data.local.SyncQueueEntity>) {
        val failed = list.filter { it.status == ApiConfig.STATUS_FAILED }
        if (queueFirstEmission) {
            // اولین انتشار (شروع اپ): خرابی‌های قدیمی دوباره اعلام نمی‌شوند
            announcedFailures.addAll(failed.map { it.operationId })
            queueFirstEmission = false
            return
        }
        val fresh = failed.filter { it.operationId !in announcedFailures }
        announcedFailures.retainAll(failed.map { it.operationId }.toSet())
        if (fresh.isEmpty()) return
        fresh.forEach { announcedFailures.add(it.operationId) }
        fresh.take(2).forEach { op ->
            val message = op.lastError?.ifBlank { null } ?: "عملیات ناموفق بود."
            showToast("${op.title.ifBlank { "عملیات" }} ناموفق بود: $message", ToastKind.Error)
            // بازگشایی فرم پرداخت فاکتورِ مرتبط (فقط اگر شیت دیگری باز نباشد و خطا تازه باشد)
            if (op.type == ApiConfig.OP_INVOICE_PAY && op.relatedId.isNotBlank() &&
                activeSheet == null &&
                System.currentTimeMillis() - op.updatedAt < 120_000L
            ) {
                openInvoiceDetail(op.relatedId)
            }
        }
    }

    /**
     * کارت پرداخت از SyncQueue تغذیه می‌شود. ACK موفق، رکورد queue را applied
     * می‌کند؛ بدون این اتصال paymentStatus همان PENDING اولیه می‌ماند و دکمه
     * اشتباهاً «در حال ارسال…» نمایش می‌دهد.
     *
     * fallback با شناسهٔ قطعی فاکتور برای بازسازی AppState پس از چرخش/راه‌اندازی
     * دوباره است. شناسهٔ محلیِ پیش‌نویس هم برای خواندن operationهای نسخه‌های قبلی
     * پذیرفته می‌شود تا وضعیت پرداختِ در حال اجرا از دست نرود.
     */
    private fun applyPaymentOperationStatus(list: List<com.hydro.salimvand.data.local.SyncQueueEntity>) {
        val operation = paymentOperationId?.let { id ->
            list.firstOrNull { it.operationId == id }
        } ?: run {
            val relatedIds = setOfNotNull(lastInvoiceServerId, lastDraftId)
            list.asSequence()
                .filter {
                    it.type == ApiConfig.OP_INVOICE_PAY && it.relatedId in relatedIds
                }
                .maxByOrNull { it.createdAt }
        } ?: return

        paymentOperationId = operation.operationId
        paymentStatus = statusFrom(operation.status)
    }

    private fun applyOperationStatuses(list: List<com.hydro.salimvand.data.local.SyncQueueEntity>) {
        applyPaymentOperationStatus(list)
        val active = list.filter {
            it.relatedId.isNotBlank() && it.status != ApiConfig.STATUS_APPLIED
        }
        if (active.isEmpty()) {
            products = products.map {
                if (it.syncStatus != SyncStatus.NONE) it.copy(syncStatus = SyncStatus.NONE) else it
            }
            return
        }
        val statusByProduct = active.groupBy { it.relatedId }.mapValues { (_, items) ->
            val statuses = items.map { statusFrom(it.status) }
            when {
                statuses.any { it == SyncStatus.CONFLICT } -> SyncStatus.CONFLICT
                statuses.any { it == SyncStatus.FAILED } -> SyncStatus.FAILED
                statuses.any { it == SyncStatus.SENDING } -> SyncStatus.SENDING
                statuses.any { it == SyncStatus.WAITING_AUTH } -> SyncStatus.WAITING_AUTH
                else -> SyncStatus.PENDING
            }
        }
        products = products.map { product ->
            val status = statusByProduct[product.id]
            if (status != null) {
                product.copy(syncStatus = status)
            } else if (product.syncStatus != SyncStatus.NONE) {
                product.copy(syncStatus = SyncStatus.NONE)
            } else {
                product
            }
        }
    }

    private fun statusFrom(value: String): SyncStatus = when (value) {
        ApiConfig.STATUS_DRAFT -> SyncStatus.DRAFT
        ApiConfig.STATUS_PENDING -> SyncStatus.PENDING
        ApiConfig.STATUS_SENDING -> SyncStatus.SENDING
        ApiConfig.STATUS_APPLIED -> SyncStatus.APPLIED
        ApiConfig.STATUS_CONFLICT -> SyncStatus.CONFLICT
        ApiConfig.STATUS_FAILED -> SyncStatus.FAILED
        ApiConfig.STATUS_WAITING_AUTH -> SyncStatus.WAITING_AUTH
        else -> SyncStatus.NONE
    }

    /** وقتی سرور اعلام می‌کند توکن دیگر معتبر نیست، کاربر باید دوباره وارد شود */
    private fun handleUnauthorized() {
        if (authState == AuthState.LOGGED_IN) {
            stopRealtimePolling()
            dataLoaded = false
            authState = AuthState.LOGGED_OUT
            showToast("نشست منقضی شده؛ برای ادامه دوباره وارد شوید.", ToastKind.Error)
        }
    }

    /** گیت نقش صدور/پرداخت فاکتور — null یعنی مجاز، وگرنه متن خطا برای نمایش */
    private fun invoiceRoleError(role: String?): String? {
        if (ApiConfig.isInvoiceRoleAllowed(role)) return null
        return "نقش کاربری شما اجازهٔ صدور فاکتور ندارد (نقش: $role)."
    }

    /** محدودیت client-side برای بازخورد سریع؛ سرور همچنان مرجع نهایی مجوز است. */
    private fun inventoryRoleError(role: String?): String? {
        if (ApiConfig.isInventoryRoleAllowed(role)) return null
        return "نقش کاربری شما اجازهٔ تغییر قیمت و مشخصات موجودی را ندارد (نقش: $role)."
    }

    private fun invoiceReturnRoleError(role: String?): String? {
        if (ApiConfig.isInvoiceReturnRoleAllowed(role)) return null
        return "نقش کاربری شما اجازهٔ ثبت مرجوعی کالا را ندارد (نقش: $role)."
    }

    private fun loginErrorMessage(e: Exception): String = when (e) {
        is ApiException -> when (e.statusCode) {
            401, 403 -> "نام کاربری یا رمز عبور اشتباه است."
            in 500..599 -> "سرور در دسترس نیست؛ کمی بعد دوباره تلاش کنید."
            // پیام خوانای سرور از {"statusCode","message","error"}؛ اگر نبود، پیام پیش‌فرض
            else -> e.serverMessage().ifBlank { e.message.takeIf { it.isNotBlank() } ?: "ورود ناموفق بود." }
        }
        else -> "ارتباط با سرور برقرار نشد؛ اتصال اینترنت را بررسی کنید."
    }

    private fun referenceError(e: Exception, fallback: String): String = when (e) {
        is java.io.IOException -> ReferenceCreateRules.OFFLINE_MESSAGE
        is ApiException -> when (e.statusCode) {
            401 -> {
                handleUnauthorized()
                "نشست منقضی شده؛ دوباره وارد شوید."
            }
            400, 403, 409 -> e.serverMessage().ifBlank { errorMessage(e) }
            else -> errorMessage(e)
        }
        else -> e.message?.takeIf { it.isNotBlank() } ?: fallback
    }

    private fun errorMessage(e: Exception): String = when (e) {
        is ApiException -> when (e.statusCode) {
            401 -> "نشست منقضی شده؛ دوباره وارد شوید."
            403 -> "دسترسی به این حساب مجاز نیست."
            in 500..599 -> "سرور در دسترس نیست؛ کمی بعد دوباره تلاش کنید."
            // پیام خوانای سرور از {"statusCode","message","error"}؛ اگر نبود، پیام پیش‌فرض
            else -> e.serverMessage().ifBlank { e.message.takeIf { it.isNotBlank() } ?: "خطا در برقراری ارتباط با سرور." }
        }
        else -> "ارتباط با سرور برقرار نشد؛ اتصال اینترنت را بررسی کنید."
    }

    /**
     * به‌روزرسانی فهرست قفسه‌ها از سرور (GET /locations).
     *
     * قفسه‌ها قبلاً فقط از bootstrap می‌آمدند که یک‌بار در عمر نصب اجرا می‌شود؛
     * بنابراین اگر چیدمان قفسه‌ها بعداً در سرور ساخته شود، دستگاه فهرست را
     * نمی‌دید. این متد فهرست را بی‌درنگ می‌گیرد و در کش محلی می‌نشاند.
     */
    fun refreshShelves(silent: Boolean = false) {
        val repository = repositoryOrNull
        if (repository == null) {
            if (!silent) showToast("برای دریافت فهرست قفسه‌ها اتصال به سرور لازم است.", ToastKind.Error)
            return
        }
        if (shelvesRefreshing) return
        val expectedAccountKey = repository.accountKeySnapshot
        scope.launch {
            if (repository.accountKeySnapshot != expectedAccountKey) return@launch
            shelvesRefreshing = true
            shelvesError = null
            try {
                repository.withAccountTransition(expectedAccountKey) {
                    val result = this.refreshShelves()
                    shelvesReport = result
                    // جریان observeShelves فهرست را در UI می‌نشاند و shelvesFromServer را
                    // هم به‌روز می‌کند؛ اینجا فقط پیام کاربر را می‌دهیم.
                    if (result.total == 0) {
                        shelvesError = "سرور فهرست مکان‌ای برنگرداند؛ در پنل مدیریت مکان‌ها را بررسی کنید."
                        if (!silent) showToast(shelvesError!!)
                    } else if (result.active == 0) {
                        shelvesError = "همهٔ مکان‌های سرور حذف‌شده‌اند؛ در پنل مدیریت بررسی کنید."
                        if (!silent) showToast(shelvesError!!)
                    } else if (!silent) {
                        showToast("فهرست مکان‌ها به‌روزرسانی شد: ${result.summary}")
                    }
                }
            } catch (e: ApiException) {
                if (repository.accountKeySnapshot == expectedAccountKey) {
                    shelvesError = when (e.statusCode) {
                        403 -> "نقش حساب شما اجازهٔ دیدن فهرست قفسه‌ها را ندارد."
                        else -> errorMessage(e)
                    }
                    if (!silent) showToast(shelvesError!!)
                }
            } catch (e: Exception) {
                if (repository.accountKeySnapshot == expectedAccountKey) {
                    shelvesError = errorMessage(e)
                    if (!silent) showToast(shelvesError!!)
                }
            } finally {
                if (repository.accountKeySnapshot == expectedAccountKey) shelvesRefreshing = false
            }
        }
    }

    // ---------- به‌روزرسانی ----------
    /**
     * اجرای Pull تغییرات از سرور (بخش‌های ۶ و ۷ نقشهٔ راه).
     * کِرسور تنها پس از اعمال موفق تغییرات جلو می‌رود.
     */
    fun refreshProducts(silent: Boolean = false) {
        if (fastDemo) {
            inventorySummarySettled = true
            dataLoaded = true
            if (!silent) showToast("نمای سریع: دادهٔ نمونهٔ آفلاین آماده است.")
            return
        }
        if (isRefreshing) return
        val repository = repositoryOrNull
        if (repository == null) {
            scope.launch {
                isRefreshing = true
                delay(650)
                isRefreshing = false
                inventorySummarySettled = true
                dataLoaded = true
                if (!silent) showToast("فهرست به‌روز شد (دادهٔ نمونه).")
            }
            return
        }
        val expectedAccountKey = repository.accountKeySnapshot
        inventorySummarySettled = false
        scope.launch {
            if (repository.accountKeySnapshot != expectedAccountKey) return@launch
            isRefreshing = true
            try {
                repository.syncForUi(expectedAccountKey) { summary ->
                    summary?.let { inventorySummary = it }
                    inventorySummarySettled = true
                    dataLoaded = true
                    if (!silent) showToast("موجودی و قیمت‌ها از سرور به‌روزرسانی شد.")
                }
                if (authState == AuthState.LOGGED_IN && repository.isLoggedIn()) observeLocalData()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (repository.accountKeySnapshot == expectedAccountKey) {
                    inventorySummarySettled = true
                    when {
                        e is AccountSwitchBlockedException -> {
                            stopRealtimePolling()
                            authState = AuthState.LOGGED_OUT
                            accountSwitchWarning = e.pendingWork
                            accountSwitchPreviousOwnerKnown = e.previousOwnerKnown
                            authError = e.message
                        }
                        e is ApiException && e.statusCode == 401 -> handleUnauthorized()
                        !silent -> showToast("به‌روزرسانی ناموفق: ${errorMessage(e)}", ToastKind.Error)
                    }
                }
            } finally {
                if (repository.accountKeySnapshot == expectedAccountKey) isRefreshing = false
            }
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
        if (fastDemo) {
            // در نمای سریع هیچ delay شبیه‌سازی‌شده‌ای وجود ندارد؛ نتیجهٔ
            // محلی بلافاصله اعمال می‌شود و عملیات در صف قابل مشاهده می‌ماند.
            updateOperation(operationId, SyncStatus.APPLIED)
            onApplied()
            return
        }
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

/** نرمال‌سازی ارقام فارسی/عربی ورودی کاربر به انگلیسی برای پارس عددی */
private fun String.normDigits(): String = this.normalizeDigits()

private fun ServerInvoiceEntity.toServerInvoice(): ServerInvoice {
    val items = runCatching {
        val element = Json.parseToJsonElement(itemsJson)
        (element as? JsonArray)?.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            com.hydro.salimvand.data.InvoiceItemView(
                id = (obj["id"] as? JsonPrimitive)?.content.orEmpty(),
                productName = (obj["productName"] as? JsonPrimitive)?.content ?: "کالا",
                quantity = (obj["quantity"] as? JsonPrimitive)?.content?.toIntOrNull() ?: 0,
                unitPrice = (obj["unitPrice"] as? JsonPrimitive)?.content?.toLongOrNull() ?: 0L,
                productId = (obj["productId"] as? JsonPrimitive)?.content.orEmpty(),
                inventoryItemId = (obj["inventoryItemId"] as? JsonPrimitive)?.content.orEmpty(),
                returnedQuantity = (obj["returnedQuantity"] as? JsonPrimitive)?.content?.toIntOrNull() ?: 0
            )
        }.orEmpty()
    }.getOrDefault(emptyList())
    val returns = runCatching {
        val element = Json.parseToJsonElement(returnsJson)
        (element as? JsonArray)?.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            com.hydro.salimvand.data.InvoiceReturnRecord(
                id = (obj["id"] as? JsonPrimitive)?.content.orEmpty(),
                invoiceItemId = (obj["invoiceItemId"] as? JsonPrimitive)?.content.orEmpty(),
                quantity = (obj["quantity"] as? JsonPrimitive)?.content?.toIntOrNull() ?: 0,
                refundAmount = (obj["refundAmount"] as? JsonPrimitive)?.content?.toLongOrNull() ?: 0L,
                reason = (obj["reason"] as? JsonPrimitive)?.content.orEmpty(),
                restock = (obj["restock"] as? JsonPrimitive)?.content?.toBooleanStrictOrNull() ?: true,
                createdAt = EntityMapper.parseTime((obj["createdAt"] as? JsonPrimitive)?.content) ?: 0L
            )
        }.orEmpty()
    }.getOrDefault(emptyList())
    return ServerInvoice(
        id = id,
        number = number.ifBlank { id },
        customerId = customerId,
        customerName = customerName,
        customerPhone = customerPhone,
        items = items,
        itemCount = itemCount,
        subtotal = subtotal,
        discount = discount,
        total = total,
        returnedTotal = returnedTotal,
        paidAmount = paidAmount,
        status = status,
        createdAt = createdAt,
        returns = returns
    )
}
