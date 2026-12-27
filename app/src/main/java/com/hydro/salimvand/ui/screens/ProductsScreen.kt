package com.hydro.salimvand.ui.screens
import com.hydro.salimvand.ui.icons.DropIcons

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.hydro.salimvand.data.Brand
import com.hydro.salimvand.data.Category
import com.hydro.salimvand.data.InventorySummary
import com.hydro.salimvand.data.Product
import com.hydro.salimvand.data.Shelf
import com.hydro.salimvand.data.ProductSort
import com.hydro.salimvand.data.StockFilter
import com.hydro.salimvand.data.StockMode
import com.hydro.salimvand.data.remote.MobileProductSearchCriteria
import com.hydro.salimvand.data.remote.MobileProductSearchContract
import com.hydro.salimvand.data.search.FaSearch
import com.hydro.salimvand.data.voice.VoiceProductMatcher
import com.hydro.salimvand.data.voice.VoiceSearchQuery
import com.hydro.salimvand.state.AppSheetState
import com.hydro.salimvand.state.AppTab
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.state.AuthState
import com.hydro.salimvand.ui.components.AppHeader
import com.hydro.salimvand.ui.components.AppCard
import com.hydro.salimvand.ui.components.AppDivider
import com.hydro.salimvand.ui.components.AppSearchField
import com.hydro.salimvand.ui.components.ClearFiltersBar
import com.hydro.salimvand.ui.components.ProductFilterDialog
import com.hydro.salimvand.ui.components.ProductFilterOption
import com.hydro.salimvand.ui.components.ProductFilterSelection
import com.hydro.salimvand.ui.components.ShineOverlay
import com.hydro.salimvand.ui.components.EmptyState
import com.hydro.salimvand.ui.components.OneShotEntranceRegistry
import com.hydro.salimvand.ui.components.rememberHeroBlobProgress
import com.hydro.salimvand.ui.components.InfoPill
import com.hydro.salimvand.ui.components.HeroPill
import com.hydro.salimvand.ui.components.QuickActionTile
import com.hydro.salimvand.ui.components.SquareIconButton
import com.hydro.salimvand.ui.components.StockLevel
import com.hydro.salimvand.ui.components.SupplierBadge
import com.hydro.salimvand.ui.components.SyncBadge
import com.hydro.salimvand.ui.components.bouncyClick
import com.hydro.salimvand.ui.components.webEnter
import com.hydro.salimvand.ui.icons.categoryIcon
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.LocalFastDemo
import com.hydro.salimvand.ui.theme.Motion
import com.hydro.salimvand.ui.theme.Zeynx
import com.hydro.salimvand.ui.voice.VoiceSearchSession
import com.hydro.salimvand.util.fa
import com.hydro.salimvand.util.moneyRial
import com.hydro.salimvand.util.normalizeDigits
import com.hydro.salimvand.util.num
import kotlin.math.roundToLong

/** نتیجهٔ فیلتر صوتی: کالاها + اینکه آیا تطبیق دقیق نبوده و نزدیک‌ترین‌ها آمده‌اند */
private data class VoiceFilterProducts(
    val products: List<Product>,
    val relaxed: Boolean
)

/** تب ۱: محصولات و موجودی */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProductsScreen(
    state: AppState,
    listState: LazyListState,
    voiceSession: VoiceSearchSession
) {
    var query by rememberSaveable { mutableStateOf("") }
    var categoryId by rememberSaveable { mutableStateOf("all") }
    var stockFilter by rememberSaveable { mutableStateOf(StockFilter.ALL) }
    var shelfFilter by rememberSaveable { mutableStateOf("all") }
    var brandFilter by rememberSaveable { mutableStateOf("all") }
    var nameFilter by rememberSaveable { mutableStateOf("") }
    var minPriceToman by rememberSaveable { mutableStateOf("") }
    var maxPriceToman by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(ProductSort.NAME) }
    /** sort فقط بعد از Apply دیالوگ صریح می‌شود؛ سرچ ساده relevance سرور را نگه می‌دارد. */
    var sortExplicit by rememberSaveable { mutableStateOf(false) }
    var filterDialogVisible by rememberSaveable { mutableStateOf(false) }
    /** عبارت جست‌وجوی صوتی (پاک‌شده با پارسر فارسی)؛ null یعنی جست‌وجوی صوتی فعال نیست */
    var voiceQuery by rememberSaveable { mutableStateOf<String?>(null) }
    val voiceListening = voiceSession.listening
    val voicePartial = voiceSession.partial
    val voiceError = voiceSession.error

    val colors = LocalAppColors.current
    val context = LocalContext.current

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceSession.start()
        } else {
            voiceSession.showError("بدون دسترسی میکروفون، جست‌وجوی صوتی ممکن نیست.")
        }
    }

    fun toggleVoiceSearch() {
        if (voiceSession.listening) {
            voiceSession.stop()
            return
        }
        voiceSession.clearError()
        if (!voiceSession.available) {
            voiceSession.showError("تشخیص گفتار روی این دستگاه در دسترس نیست.")
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) voiceSession.start() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    // نتیجهٔ مشترک ناوبری/سرچ‌باکس؛ اگر تب محصولات در حال حاضر compose نباشد هم محفوظ می‌ماند.
    LaunchedEffect(voiceSession.result) {
        val text = voiceSession.result ?: return@LaunchedEffect
        voiceSession.clearResult()
        val phrase = VoiceSearchQuery.phrase(text)
        if (phrase.isBlank()) {
            voiceSession.showError("چیزی برای جست‌وجو تشخیص داده نشد؛ دوباره بگویید.")
            return@LaunchedEffect
        }
        query = phrase
        voiceQuery = phrase
    }

    /** پاک‌کردن همهٔ محدودیت‌ها؛ همین عمل از ردیف فیلتر و dialog در دسترس است. */
    fun clearProductFilters() {
        categoryId = "all"
        stockFilter = StockFilter.ALL
        shelfFilter = "all"
        brandFilter = "all"
        nameFilter = ""
        minPriceToman = ""
        maxPriceToman = ""
        sort = ProductSort.NAME
        sortExplicit = false
        voiceQuery = null
        query = ""
        filterDialogVisible = false
    }

    val hasActiveFilters = categoryId != "all" ||
        stockFilter != StockFilter.ALL ||
        shelfFilter != "all" ||
        brandFilter != "all" ||
        nameFilter.isNotBlank() ||
        minPriceToman.isNotBlank() ||
        maxPriceToman.isNotBlank() ||
        sortExplicit || sort != ProductSort.NAME ||
        query.isNotBlank() ||
        voiceQuery != null

    // آمار انبار یک بار پس از آماده شدن داده گرفته می‌شود
    LaunchedEffect(state.dataLoaded, state.isRefreshing, state.inventorySummarySettled, state.inventorySummary) {
        if (state.dataLoaded && state.inventorySummary == null &&
            !state.inventorySummarySettled && !state.isRefreshing &&
            state.authState == AuthState.LOGGED_IN
        ) {
            state.loadSummary()
        }
    }

    val q = query.normalizeDigits().trim().take(100)
    val shelvesSnapshot = state.shelves.toList()
    val brandsSnapshot = state.brands.toList()
    val categoriesSnapshot = state.categories.toList()
    val categoriesById = remember(categoriesSnapshot) { categoriesSnapshot.associateBy(Category::id) }
    // فقط دسته‌هایی در فیلتر نمایش داده می‌شوند که دست‌کم یک محصول برایشان ثبت شده است.
    // نتایج سرور نیز در نظر گرفته می‌شوند تا فهرست فیلتر از کش محلی ناقص نماند.
    val filterCategoryIds = remember(state.products, state.serverProducts) {
        (state.products + state.serverProducts)
            .map { it.categoryId }
            .filter { it.isNotBlank() }
            .toSet()
    }
    val filterCategories = remember(categoriesSnapshot, filterCategoryIds) {
        categoriesSnapshot
            .filter { it.id != "all" && it.id.isNotBlank() && it.id in filterCategoryIds }
            .map { ProductFilterOption(value = it.id, label = it.name) }
    }

    // انتخابِ سرور با id است؛ مقدار demo/قدیمی (کد یا نام) فقط fallback محلی دارد.
    val selectedShelf = shelvesSnapshot.firstOrNull { shelf ->
        shelfFilter != "all" &&
            (shelf.id == shelfFilter || shelf.key == shelfFilter ||
                shelf.code == shelfFilter || shelf.name == shelfFilter)
    }
    val selectedBrand: Brand? = brandsSnapshot.firstOrNull { brand ->
        brandFilter != "all" && (brand.id == brandFilter || brand.name == brandFilter)
    }
    val minPriceRial = MobileProductSearchContract.tomanToRial(minPriceToman)
    val maxPriceRial = MobileProductSearchContract.tomanToRial(maxPriceToman)
    val invalidPriceInput = (minPriceToman.isNotBlank() && minPriceRial == null) ||
        (maxPriceToman.isNotBlank() && maxPriceRial == null)
    val minPriceValue = minPriceRial?.toLongOrNull()
    val maxPriceValue = maxPriceRial?.toLongOrNull()
    val invalidPriceRange = minPriceValue != null && maxPriceValue != null &&
        minPriceValue > maxPriceValue
    val serverEligible = categoryId == "all" ||
        (state.categoriesFromServer && MobileProductSearchContract.isServerId(categoryId))
    val shelfEligible = shelfFilter == "all" ||
        MobileProductSearchContract.isServerId(selectedShelf?.id)
    val brandEligible = brandFilter == "all" ||
        MobileProductSearchContract.isServerId(selectedBrand?.id)
    val canSearchServer = serverEligible && shelfEligible && brandEligible &&
        !invalidPriceInput && !invalidPriceRange
    val searchCriteria = MobileProductSearchCriteria(
        query = q,
        categoryId = categoryId.takeIf { it != "all" && state.categoriesFromServer },
        brandId = selectedBrand?.id?.takeIf { it.isNotBlank() },
        locationId = selectedShelf?.id?.takeIf { it.isNotBlank() },
        stock = stockFilter,
        nameQuery = nameFilter,
        minPriceRial = minPriceRial,
        maxPriceRial = maxPriceRial,
        sort = if (sortExplicit) sort else null
    ).normalized()

    LaunchedEffect(query) {
        // دست‌کاری دستی عبارت (نه نتیجهٔ صوتی) حالت جست‌وجوی صوتی را تمام می‌کند
        if (voiceQuery != null && q != voiceQuery) voiceQuery = null
    }
    LaunchedEffect(searchCriteria, canSearchServer) {
        if (canSearchServer) state.searchMobileProducts(searchCriteria)
        else state.clearMobileSearch()
    }

    // پاسخ آنلاین فقط برای همین criteria و بعد از پاسخ واقعی معتبر است؛ q خالی
    // هم می‌تواند نتیجهٔ فیلترشده و صفحه‌بندی‌شدهٔ سرور باشد.
    val serverActive = canSearchServer &&
        state.mobileSearchReady &&
        state.mobileSearchCriteria == searchCriteria &&
        !state.mobileSearchFromCache
    val filterResult = remember(
        state.products,
        state.serverProducts,
        shelvesSnapshot,
        brandsSnapshot,
        canSearchServer,
        serverActive,
        q,
        categoryId,
        stockFilter,
        shelfFilter,
        brandFilter,
        nameFilter,
        minPriceToman,
        maxPriceToman,
        sort,
        voiceQuery
    ) {
        // نتایج سرور از قبل فیلتر و مرتب‌سازی سراسری شده‌اند؛ اعمال دوبارهٔ فیلتر
        // محلی روی صفحات بارگذاری‌شده، total و ترتیب را خراب می‌کند.
        if (serverActive) {
            return@remember VoiceFilterProducts(state.serverProducts, relaxed = false)
        }
        val spoken = voiceQuery
        val matchingLocations = if (shelfFilter == "all") {
            emptyList()
        } else {
            val root = selectedShelf
            if (root == null) {
                emptyList()
            } else {
                val locations = mutableListOf(root)
                if (root.id.isNotBlank() && !root.isBasket) {
                    val ids = mutableSetOf(root.id)
                    var changed = true
                    while (changed) {
                        changed = false
                        shelvesSnapshot.forEach { candidate ->
                            if (candidate !in locations && candidate.id.isNotBlank() &&
                                candidate.parentId in ids
                            ) {
                                locations += candidate
                                ids += candidate.id
                                changed = true
                            }
                        }
                    }
                }
                locations
            }
        }
        val matchingLocationIds = buildSet {
            if (selectedShelf == null) add(shelfFilter)
            matchingLocations.map { it.id }.filter { it.isNotBlank() }.forEach { add(it) }
        }
        val matchingShelfValues = buildSet {
            if (selectedShelf == null) add(shelfFilter)
            matchingLocations.forEach { location ->
                listOf(location.code, location.name, location.key)
                    .filter { it.isNotBlank() }.forEach { add(it) }
            }
        }
        val matchingBrandValues = buildSet {
            if (brandFilter != "all") {
                add(brandFilter)
                selectedBrand?.name?.takeIf { it.isNotBlank() }?.let { add(it) }
            }
        }
        // جست‌وجوی صوتی مثل جست‌وجوی دستی است: **همهٔ** واژه‌های گفته‌شده باید در
        // کالا باشند («شمع پژو» یعنی شمع‌های پژو، نه هر کالای پژو). فقط اگر با
        // اشتراک کامل چیزی پیدا نشد، نزدیک‌ترین‌ها نشان داده می‌شوند تا کاربر به
        // بن‌بست نخورد — با اطلاع‌رسانی در UI (voiceRelaxed).
        //
        // وقتی نتایج آنلاین برای همین عبارت فعال است، مچر محلی صوتی کنار گذاشته
        // می‌شود؛ موتور سرور (مترادف «شاگرد≡راست»، غلط یک‌حرفی، کلمهٔ چسبیده و
        // نرمال‌سازی ارقام) خودش قوی‌تر جواب می‌دهد. مچر محلی فقط در حالت
        // آفلاین/خطا به کار می‌آید.
        val voiceHaystack: (Product) -> VoiceProductMatcher.Haystack = { product ->
            VoiceProductMatcher.Haystack(
                name = product.name,
                brand = product.brand,
                code = product.code,
                partNumber = product.partNumber
            )
        }
        val voiceMatch = spoken?.takeIf { !serverActive }?.let { phrase ->
            val strict = VoiceProductMatcher.matchAll(
                query = phrase,
                products = state.products,
                haystackOf = voiceHaystack
            ).map { it.product }
            if (strict.isNotEmpty()) {
                VoiceFilterProducts(strict, relaxed = false)
            } else {
                val near = VoiceProductMatcher.matchNear(
                    query = phrase,
                    products = state.products,
                    haystackOf = voiceHaystack
                ).map { it.product }
                VoiceFilterProducts(near, relaxed = true)
            }
        }
        val voiceList = voiceMatch?.products
        val baseList = voiceList ?: run {
            // حالت آفلاین/خطا یا انتخاب صرفاً محلی: همان قرارداد توکنی سرور روی کش.
            state.products.filter { product ->
                q.isEmpty() || FaSearch.matchesAllTokens(
                    q, product.name, product.code, product.partNumber, product.barcode,
                    product.brand, product.shelf, product.basket
                )
            }
        }
        // ورودی dialog به تومان است؛ دامین محصول ریال است و تبدیل فقط در این
        // مقایسه انجام می‌شود. ورودی خالی یعنی آن حد اعمال نشده است.
        val localMinPriceRial = MobileProductSearchContract.tomanToRial(minPriceToman)
            ?.toLongOrNull()
        val localMaxPriceRial = MobileProductSearchContract.tomanToRial(maxPriceToman)
            ?.toLongOrNull()
        val nameTokens = FaSearch.tokens(nameFilter)
        val list = baseList.filter { product ->
            val matchesCategory = categoryId == "all" || product.categoryId == categoryId
            val matchesBrand = brandFilter == "all" || product.brand in matchingBrandValues
            val matchesStock = when (stockFilter) {
                StockFilter.ALL -> true
                StockFilter.LOW -> product.stock > 0 && product.stock <= product.minStock
                StockFilter.OUT -> product.stock <= 0
            }
            val matchesShelf = shelfFilter == "all" ||
                product.locationId in matchingLocationIds ||
                product.shelf in matchingShelfValues || product.basket in matchingShelfValues ||
                product.warehouse in matchingShelfValues
            val matchesName = nameFilter.isBlank() ||
                (nameTokens.isNotEmpty() && FaSearch.matchesAllTokens(nameTokens, product.name))
            val matchesPrice = (localMinPriceRial == null || product.sellPrice >= localMinPriceRial) &&
                (localMaxPriceRial == null || product.sellPrice <= localMaxPriceRial)
            matchesCategory && matchesBrand && matchesStock && matchesShelf &&
                matchesName && matchesPrice
        }
        // در حالت صوتی تا وقتی کاربر مرتب‌سازی دیگری انتخاب نکرده، ترتیب
        // میزان تطبیق با گفتهٔ کاربر باقی می‌ماند. نتایج آنلاین زودتر برگشته‌اند.
        val ordered = if (spoken != null && sort == ProductSort.NAME) {
            list
        } else when (sort) {
            ProductSort.NAME -> list.sortedBy { it.name }
            ProductSort.STOCK -> list.sortedByDescending { it.stock }
            ProductSort.STOCK_ASC -> list.sortedBy { it.stock }
            ProductSort.PRICE -> list.sortedByDescending { it.sellPrice }
            ProductSort.PRICE_ASC -> list.sortedBy { it.sellPrice }
        }
        // relaxed بیرون از این بلوک لازم است، پس همراه نتیجه برگردانده می‌شود
        VoiceFilterProducts(products = ordered, relaxed = voiceMatch?.relaxed == true)
    }

    val filtered = filterResult.products
    val productIndexById = remember(filtered) {
        filtered.mapIndexed { index, product -> product.id to index }.toMap()
    }
    // stagger باید نسبت به ردیف‌های visible باشد، نه index مطلق محصول؛
    // هنگام scroll سریع ردیف‌های با index بزرگ تا ۱.۵ ثانیه صبر نکنند.
    val firstVisibleProductIndex by remember(listState, productIndexById) {
        derivedStateOf {
            listState.layoutInfo.visibleItemsInfo
                .mapNotNull { item -> productIndexById[item.key] }
                .minOrNull() ?: 0
        }
    }
    // در مسیر سرور، total از خود سرور است؛ این پرچم فقط برای پیام حالت خالی است.
    val serverFiltersActive = categoryId != "all" ||
        stockFilter != StockFilter.ALL ||
        shelfFilter != "all" ||
        brandFilter != "all" ||
        nameFilter.isNotBlank() ||
        minPriceToman.isNotBlank() ||
        maxPriceToman.isNotBlank()

    /** نتیجهٔ صوتی با اشتراک کامل واژه‌ها نبود و نزدیک‌ترین‌ها نشان داده می‌شوند */
    val voiceRelaxed = filterResult.relaxed

    // پیش از این spinner حتی وقتی refresh خاموش بود نیز هر فریم composition کل
    // صفحهٔ محصولات را invalid می‌کرد. انیمیشن فقط هنگام refresh واقعی ساخته می‌شود.
    val refreshAngle = if (state.isRefreshing) RefreshSpinnerAngle() else 0f
    // شش skeleton نباید شش infinite transition مستقل بسازند. pulse فقط در
    // نخستین دیدن loading اجرا می‌شود؛ بازگشت به تب skeleton را ثابت نشان می‌دهد.
    val fastDemo = LocalFastDemo.current
    val skeletonWasSeen = remember("products:initial-loading", state.dataLoaded) {
        if (!state.dataLoaded) OneShotEntranceRegistry.claim("products:initial-loading") else false
    }
    val skeletonAlpha = if (!state.dataLoaded && skeletonWasSeen && !fastDemo) {
        SkeletonPulseAlpha()
    } else {
        0.5f
    }

    var moneyHidden by rememberSaveable { mutableStateOf(false) }
    // کارت لایم و نوار آمار نباید به رسیدن خلاصهٔ سرور گره بخورند: اگر درخواست
    // آمار نیامد/خطا شد، همان اعداد از کش محلی محصولات مشتق می‌شوند تا بالای
    // صفحه همیشه عین تصویر ساخته شود؛ خلاصهٔ سرور که رسید جایگزین می‌شود.
    val derivedSummary = remember(state.products) {
        InventorySummary(
            itemCount = state.products.size,
            totalQuantity = state.products.sumOf { it.stock.coerceAtLeast(0) },
            purchaseValue = state.products.sumOf { it.buyPrice * it.stock.coerceAtLeast(0).toLong() },
            saleValue = state.products.sumOf { it.sellPrice * it.stock.coerceAtLeast(0).toLong() },
            lowStockCount = state.products.count { it.stock > 0 && it.stock <= it.minStock },
            outOfStockCount = state.products.count { it.stock <= 0 }
        )
    }
    val effectiveSummary = state.inventorySummary ?: derivedSummary
    val fallbackReady = state.dataLoaded && state.inventorySummarySettled

    // بدون پس‌زمینهٔ مات: سطح واحدِ هدر+پوسته در AppRoot کشیده می‌شود و
    // پس‌زمینهٔ بدنه هم در ریشهٔ AppRoot است؛ رنگِ اینجا پوسته را می‌پوشاند
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(
                top = 0.dp,
                bottom = Dimens.BottomSafeSpace
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!state.dataLoaded) {
                items(6) {
                    Box(modifier = Modifier.padding(horizontal = Dimens.ScreenPadding)) {
                        ProductSkeleton(alpha = skeletonAlpha)
                    }
                }
            } else {
                // ============ والد واحدِ بالا: هدر + کارت داخلی + فلاشر در یک ویو (عین تصویر مرجع) ============
                effectiveSummary.let { summary ->
                    item(key = "hero") {
                        var heroExpanded by remember { mutableStateOf(false) }
                        // والد واحدِ بالای صفحه: یک Box با یک Canvas پس‌زمینه و سه بخش —
                        // بالا محتوای هدر، میانه کارت داخلی، پایین فلاشر. این سه بخش روی
                        // یک سطح واحدند و با هم اسکرول می‌شوند؛ دیگر هدر و کارت دو ویوی
                        // جدا نیستند که فقط کنار هم چسبیده باشند.
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(tween(durationMillis = Motion.ExpandMillis, easing = Motion.WebSpring))
                        ) {
                            val (blobProgress, blobProgressTwo) = rememberHeroBlobProgress(
                                fastDemo = fastDemo,
                                label = "heroBlobs"
                            )
                            Canvas(modifier = Modifier.matchParentSize()) {
                                val w = size.width
                                val tabHeight = 20.dp.toPx()
                                val sheetBottomY = size.height - tabHeight
                                val corner = 30.dp.toPx()
                                val cx = w / 2f

                                // پوستهٔ واحدِ والد (.hero مرجع): از بالای صفحه تا لبهٔ پایین،
                                // گوشه‌های پایینِ ۳۰ و گرادیان ۱۶۰درجهٔ مرجع
                                val shellPath = Path().apply {
                                    moveTo(0f, 0f)
                                    lineTo(w, 0f)
                                    lineTo(w, sheetBottomY - corner)
                                    // گوشه‌های پایین کمان دایره‌ای واقعی‌اند: border-radius
                                    // مرجع (0 0 30 30) یک دایرهٔ دقیق r=30 است، نه
                                    // تقریب Bézier درجه‌دو که در میانهٔ کمان ~۱٫۳dp خطا داشت
                                    arcTo(
                                        rect = Rect(w - corner * 2f, sheetBottomY - corner * 2f, w, sheetBottomY),
                                        startAngleDegrees = 0f,
                                        sweepAngleDegrees = 90f,
                                        forceMoveTo = false
                                    )
                                    lineTo(corner, sheetBottomY)
                                    arcTo(
                                        rect = Rect(0f, sheetBottomY - corner * 2f, corner * 2f, sheetBottomY),
                                        startAngleDegrees = 90f,
                                        sweepAngleDegrees = 90f,
                                        forceMoveTo = false
                                    )
                                    close()
                                }
                                drawPath(
                                    shellPath,
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Zeynx.LimeHeroTop,
                                            Zeynx.HeroSecond,
                                            Zeynx.HeroThird,
                                            Zeynx.LimeHeroBottom
                                        ),
                                        start = Offset(0f, 0f),
                                        end = Offset(w * 0.9f, sheetBottomY)
                                    )
                                )

                                // حباب‌های نورانی هیرو (.hero span) با انیمیشن float ‏۷s؛
                                // داخل همان پوسته بریده می‌شوند تا از گوشه‌ها بیرون نزنند
                                clipPath(shellPath) {
                                    val blobRadiusBase = 110.dp.toPx()
                                    val blobOneCenter = Offset(
                                        w - 50.dp.toPx() - 40.dp.toPx() * blobProgress,
                                        10.dp.toPx() + 50.dp.toPx() * blobProgress
                                    )
                                    val blobOneRadius = blobRadiusBase * (1f + 0.2f * blobProgress)
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            listOf(Zeynx.HeroBlob, Color.Transparent),
                                            center = blobOneCenter,
                                            radius = blobOneRadius
                                        ),
                                        radius = blobOneRadius,
                                        center = blobOneCenter
                                    )
                                    val blobTwoCenter = Offset(
                                        -40.dp.toPx() * blobProgressTwo,
                                        170.dp.toPx() + 50.dp.toPx() * blobProgressTwo
                                    )
                                    val blobTwoRadius = blobRadiusBase * (1f + 0.2f * blobProgressTwo)
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            listOf(Zeynx.HeroBlob, Color.Transparent),
                                            center = blobTwoCenter,
                                            radius = blobTwoRadius
                                        ),
                                        radius = blobTwoRadius,
                                        center = blobTwoCenter
                                    )
                                }

                                // زبانهٔ فلاشر — مسیر دقیق SVG مرجع روی لبهٔ پایین پوسته:
                                // M0 0C16 0 18 19 38 19S60 0 76 0Z
                                val tabTopY = sheetBottomY - 1.dp.toPx()
                                val tabBottomY = tabTopY + 19.dp.toPx()
                                val tabHalfPx = 38.dp.toPx()
                                val tabPath = Path().apply {
                                    moveTo(cx - tabHalfPx, tabTopY)
                                    cubicTo(
                                        x1 = cx - 22.dp.toPx(), y1 = tabTopY,
                                        x2 = cx - 20.dp.toPx(), y2 = tabBottomY,
                                        x3 = cx, y3 = tabBottomY
                                    )
                                    cubicTo(
                                        x1 = cx + 20.dp.toPx(), y1 = tabBottomY,
                                        x2 = cx + 22.dp.toPx(), y2 = tabTopY,
                                        x3 = cx + tabHalfPx, y3 = tabTopY
                                    )
                                    close()
                                }
                                drawPath(tabPath, Zeynx.TabLime)
                            }
                            Column(modifier = Modifier.fillMaxWidth()) {
                                // ۱) بالا — محتوای هدر
                                AppHeader(
                                    title = "سلیم‌وند",
                                    subtitle = "موجودی و کاتالوگ کالا",
                                    pendingCount = state.pendingCount + state.openConflictCount,
                                    onPendingClick = { state.openSheet(AppSheetState.Queue) },
                                    onSettingsClick = { state.openSheet(AppSheetState.Settings) },
                                    onLogout = { state.logout() },
                                    fastDemo = state.fastDemo,
                                    entranceKey = "products:header"
                                )
                                // ۲) میانه — کارت داخلی
                                Column(
                                    modifier = Modifier.padding(
                                        start = 17.dp,
                                        end = 17.dp,
                                        top = 10.dp,
                                        // ۱۷ نوار پوسته زیر کارت، تا لبهٔ پایین پوسته
                                        bottom = 17.dp
                                    )
                                ) {
                                    InventorySummaryCard(
                                        summary = summary,
                                        exactSaleValue = state.inventorySummary?.saleValue,
                                        fallbackReady = fallbackReady,
                                        moneyHidden = moneyHidden,
                                        expanded = heroExpanded,
                                        onToggleHidden = { moneyHidden = !moneyHidden },
                                        onBarcodeScan = { state.openSheet(AppSheetState.Barcode) },
                                        onVoiceSearch = { toggleVoiceSearch() },
                                        onNewProduct = { state.tab = AppTab.CREATE },
                                        onNewInvoice = { state.tab = AppTab.INVOICE },
                                        onRefresh = { state.refreshProducts() }
                                    )
                                }
                                // ۳) پایین — فلاشر: زبانهٔ پوسته و دکمهٔ باز/بسته‌کردن کارت
                                // (چرخش ۱۸۰ درجه و رشد هم‌زمان هیرو/کارت با فنر WebSpring)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(20.dp)
                                        .bouncyClick(scale = 0.96f) { heroExpanded = !heroExpanded },
                                    contentAlignment = Alignment.Center
                                ) {
                                    val chevronRotation by animateFloatAsState(
                                        targetValue = if (heroExpanded) 180f else 0f,
                                        animationSpec = tween(durationMillis = Motion.ExpandMillis, easing = Motion.WebSpring),
                                        label = "chevronRotation"
                                    )
                                    Icon(
                                        imageVector = DropIcons.ChevronDown,
                                        contentDescription = if (heroExpanded) "بستن جزئیات موجودی" else "نمایش جزئیات موجودی",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .graphicsLayer { rotationZ = chevronRotation }
                                    )
                                }
                            }
                        }
                    }

                }

                // عبارت شنیده‌شده — با ✕ هم جست‌وجو و هم حالت صوتی پاک می‌شود
                voiceQuery?.let { phrase ->
                    item(key = "voice-query") {
                        Column(modifier = Modifier.padding(horizontal = Dimens.ScreenPadding)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(Dimens.RadiusControl))
                                    .background(colors.softBg)
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = DropIcons.Mic,
                                    contentDescription = null,
                                    tint = colors.softFg,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(7.dp))
                                Text(
                                    text = "جست‌وجوی صوتی: «$phrase»",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.softFg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                SquareIconButton(
                                    icon = DropIcons.Close,
                                    onClick = {
                                        voiceQuery = null
                                        query = ""
                                        voiceSession.clearError()
                                    },
                                    contentDescription = "پاک کردن جست‌وجوی صوتی",
                                    size = 26.dp,
                                    iconSize = 15.dp,
                                    tint = colors.softFg,
                                    background = colors.surface
                                )
                            }
                            if (voiceRelaxed) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "کالایی با همهٔ این واژه‌ها پیدا نشد؛ نزدیک‌ترین‌ها نشان داده می‌شوند. شمرده‌تر بگویید یا با میکروفون دوباره امتحان کنید.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.text3
                                )
                            }
                        }
                    }
                }

                // ============ جست‌وجو روی بدنهٔ روشن ============
                // تا رسیدن به بالای لیست مثل بقیهٔ آیتم‌ها اسکرول می‌شود؛ سپس sticky
                // می‌ماند و ردیف محصولات زیر آن ادامه می‌یابد.
                stickyHeader(key = "search") {
                    Column(
                        modifier = Modifier
                            .statusBarAwareStickyOffset(listState = listState, headerKey = "search")
                            .fillMaxWidth()
                            .background(colors.background)
                            .padding(horizontal = Dimens.ScreenPadding)
                    ) {
                        // سرچ یکپارچه: تایپ دستی، جست‌وجوی صوتی و اسکن بارکد در یک پیل واحد
                        AppSearchField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = if (voiceListening) "در حال شنیدن…" else "جست‌وجو با نام، کد، بارکد یا شماره قطعه…",
                            leadingIcon = DropIcons.Search,
                            modifier = Modifier.fillMaxWidth(),
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    SquareIconButton(
                                        icon = DropIcons.Mic,
                                        onClick = { toggleVoiceSearch() },
                                        contentDescription = if (voiceListening) "پایان شنیدن" else "جست‌وجوی صوتی",
                                        size = 38.dp,
                                        iconSize = 19.dp,
                                        tint = if (voiceListening) Color.White else Zeynx.LimeCard,
                                        background = if (voiceListening) colors.danger else Zeynx.Black
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    SquareIconButton(
                                        icon = DropIcons.Scan,
                                        onClick = { state.openSheet(AppSheetState.Barcode) },
                                        contentDescription = "جست‌وجو با بارکد",
                                        size = 38.dp,
                                        iconSize = 19.dp,
                                        tint = Zeynx.LimeCard,
                                        background = Zeynx.Black
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    SquareIconButton(
                                        icon = DropIcons.Filter,
                                        onClick = { filterDialogVisible = true },
                                        contentDescription = "فیلتر و مرتب‌سازی",
                                        size = 38.dp,
                                        iconSize = 19.dp,
                                        tint = if (hasActiveFilters) Color.White else Zeynx.LimeCard,
                                        background = if (hasActiveFilters) colors.primary else Zeynx.Black
                                    )
                                }
                            }
                        )

                        if (hasActiveFilters) {
                            ClearFiltersBar(onClear = { clearProductFilters() })
                        }

                        // وضعیت زندهٔ میکروفون / خطای تشخیص گفتار
                        if (voiceListening || voicePartial.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = DropIcons.Mic,
                                    contentDescription = null,
                                    tint = colors.danger,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = voicePartial.ifBlank { "بگویید چه کالایی را می‌خواهید…" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.text2,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        voiceError?.let { message ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = message,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.danger
                            )
                        }
                    }
                }

                // جست‌وجوی آنلاین در جریان است (نتیجهٔ سرور هنوز برای این عبارت نیامده)
                if (state.mobileSearchLoading) {
                    item(key = "mobile-search-loading") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Dimens.ScreenPadding)
                                .padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = DropIcons.Search,
                                contentDescription = null,
                                tint = colors.text2,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "در حال جست‌وجو در سرور…",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.text2
                            )
                        }
                    }
                }

                // ============ سرآیند فهرست کالاها (معادل Transactions تصویر) ============
                item(key = "list-header") {
                    Column(modifier = Modifier.padding(horizontal = Dimens.ScreenPadding)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // عنوان روی زیرعنوان — عین ساختار Transactions/Today تصویر مرجع
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "کالاها",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 13.5.sp,
                                        lineHeight = 18.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = colors.text
                                )
                                Text(
                                    text = buildString {
                                        append(
                                            when {
                                                serverActive -> "${state.mobileSearchTotal.num()} کالا"
                                                else -> "${filtered.size.num()} کالا"
                                            }
                                        )
                                        if (q.isNotEmpty() || serverActive || state.mobileSearchFromCache) {
                                            append(" • ")
                                            append(if (serverActive) "نتایج سرور" else "از کش محلی")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.5.sp,
                                        lineHeight = 12.sp
                                    ),
                                    color = colors.text3
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            SquareIconButton(
                                icon = DropIcons.Refresh,
                                onClick = { state.refreshProducts() },
                                contentDescription = "به‌روزرسانی",
                                size = 30.dp,
                                tint = colors.text2,
                                background = colors.surface3,
                                modifier = Modifier.rotate(if (state.isRefreshing) refreshAngle else 0f)
                            )
                        }
                        // حالت آفلاین/خطای صفحهٔ اول: توضیح اینکه چرا نتایج از کش آمده
                        if (state.mobileSearchFromCache) {
                            state.mobileSearchError?.let { message ->
                                Text(
                                    text = "جست‌وجوی سرور ناموفق بود؛ نتایج کش محلی نشان داده می‌شود ($message)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.text3
                                )
                            }
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item(key = "empty") {
                        Box(modifier = Modifier.padding(horizontal = Dimens.ScreenPadding)) {
                            EmptyState(
                                entranceKey = "products:empty-results",
                                icon = DropIcons.Search,
                                message = when {
                                    serverActive && serverFiltersActive ->
                                        "کالایی با این فیلترها در سرور پیدا نشد."
                                    serverActive && q.isNotEmpty() ->
                                        "کالایی با این عبارت در سرور پیدا نشد."
                                    serverActive -> "کالایی در سرور پیدا نشد."
                                    q.isNotEmpty() -> "کالایی با این عبارت در کش محلی پیدا نشد."
                                    else -> "کالایی با این فیلترها پیدا نشد."
                                },
                                hint = when {
                                    voiceQuery != null ->
                                        "با میکروفون دوباره و شمرده‌تر بگویید، یا فیلترها را تغییر دهید."
                                    serverActive && serverFiltersActive ->
                                        "فیلترها را تغییر دهید."
                                    serverActive ->
                                        "عبارت کوتاه‌تر یا واژه‌های دیگری از نام/کد/بارکد کالا را امتحان کنید."
                                    else -> "فیلترها را تغییر دهید یا عبارت جست‌وجو را پاک کنید."
                                }
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = filtered,
                        key = { _, product -> product.id },
                        contentType = { _, _ -> "product-row" }
                    ) { index, product ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .webEnter(
                                    entranceKey = "products:product:${product.id}",
                                    delayMillis = (index - firstVisibleProductIndex)
                                        .coerceIn(0, 4) * 60,
                                    durationMillis = 350,
                                    fromX = 34.dp
                                )
                        ) {
                            ProductCard(
                                product = product,
                                category = categoriesById[product.categoryId],
                                onOpen = {
                                    state.openSheet(AppSheetState.ProductDetail(product.id))
                                },
                                onReceive = {
                                    state.openSheet(
                                        AppSheetState.Stock(product.id, StockMode.RECEIVE)
                                    )
                                },
                                onAdjust = {
                                    state.openSheet(
                                        AppSheetState.Stock(product.id, StockMode.ADJUST)
                                    )
                                }
                            )
                            if (index < filtered.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = Dimens.ScreenPadding)
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(colors.border.copy(alpha = 0.55f))
                                )
                            }
                        }
                    }
                }

                // گزارش فروش امروز (کش محلی؛ برای پایان شیفت) — تهِ فهرست می‌نشیند
                // تا جریان دسته‌بندی ← کالاها مثل مرجع مستقیم بماند
                if (state.authState == AuthState.LOGGED_IN) {
                    item(key = "daily-report") {
                        Box(modifier = Modifier.padding(horizontal = Dimens.ScreenPadding)) {
                            DailyReportCard(state = state)
                        }
                    }
                }

                // صفحه‌بندی نتایج آنلاین با همان criteria صفحهٔ اول ادامه می‌یابد.
                if (serverActive && state.mobileSearchPage < state.mobileSearchTotalPages) {
                    item(key = "mobile-search-load-more-${state.mobileSearchPage}") {
                        Box(modifier = Modifier.padding(horizontal = Dimens.ScreenPadding)) {
                            LaunchedEffect(Unit) { state.loadMoreMobileSearch() }
                            SearchLoadMoreRow(
                                loading = state.mobileSearchLoadingMore,
                                failed = state.mobileSearchError != null,
                                onRetry = { state.loadMoreMobileSearch() }
                            )
                        }
                    }
                }
            }
        }
    }

    if (filterDialogVisible) {
        val brandOptions = buildList {
            val labels = mutableSetOf<String>()
            brandsSnapshot.filter { it.id.isNotBlank() && it.name.isNotBlank() }.forEach { brand ->
                labels += brand.name
                add(ProductFilterOption(value = brand.id, label = brand.name))
            }
            (state.products.map { it.brand } + state.serverProducts.map { it.brand })
                .filter { it.isNotBlank() }
                .forEach { name ->
                    if (labels.add(name)) add(ProductFilterOption(value = name, label = name))
                }
        }.distinctBy { it.value to it.label }
        ProductFilterDialog(
            initial = ProductFilterSelection(
                stockFilter = stockFilter,
                shelfFilter = selectedShelf?.let { shelf -> shelf.id.ifBlank { shelf.key } } ?: shelfFilter,
                brandFilter = selectedBrand?.id?.takeIf { it.isNotBlank() } ?: brandFilter,
                categoryFilter = categoryId,
                nameFilter = nameFilter,
                minPriceToman = minPriceToman,
                maxPriceToman = maxPriceToman,
                sort = sort
            ),
            shelves = shelvesSnapshot,
            brands = brandOptions,
            categories = filterCategories,
            onDismiss = { filterDialogVisible = false },
            onApply = { selection ->
                stockFilter = selection.stockFilter
                shelfFilter = selection.shelfFilter
                brandFilter = selection.brandFilter
                categoryId = selection.categoryFilter
                nameFilter = selection.nameFilter.trim()
                minPriceToman = selection.minPriceToman
                maxPriceToman = selection.maxPriceToman
                sort = selection.sort
                sortExplicit = true
                filterDialogVisible = false
            }
        )
    }
}

/**
 * هدر sticky را پایین status bar نگه می‌دارد، بدون اینکه padding جریان عادی لیست تغییر کند.
 * offsetِ status bar و موقعیت آیتم جست‌وجو در فاز placement خوانده می‌شوند تا با
 * تغییر density/size کهنه نمانند و اسکرول فقط layout هدر را invalid کند.
 */
@Composable
private fun Modifier.statusBarAwareStickyOffset(
    listState: LazyListState,
    headerKey: Any
): Modifier {
    // getterِ statusBars composable است؛ شیء inset را اینجا می‌گیریم و فقط
    // مقدار pixel را در فاز placement می‌خوانیم.
    val statusBars = WindowInsets.statusBars
    val searchOffsetState = remember(listState, headerKey) {
        derivedStateOf {
            listState.layoutInfo.visibleItemsInfo
                .firstOrNull { item -> item.key == headerKey }
                ?.offset
        }
    }
    return this
        .offset {
            // هر دو read در placement انجام می‌شوند؛ density واقعی همین layout
            // استفاده می‌شود و اسکرول composition هدر را دوباره اجرا نمی‌کند.
            val statusBarTopPx = statusBars.getTop(this)
            val offset = searchOffsetState.value
            val stickyOffset = if (offset == null || offset > statusBarTopPx) {
                0
            } else {
                statusBarTopPx - offset
            }
            IntOffset(x = 0, y = stickyOffset)
        }
        .zIndex(1f)
}

/** ردیف پایین فهرست نتایج آنلاین: دریافت خودکار صفحهٔ بعد با تلاش دوبارهٔ دستی روی خطا */
@Composable
private fun SearchLoadMoreRow(
    loading: Boolean,
    failed: Boolean,
    onRetry: () -> Unit
) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            loading -> Text(
                text = "در حال دریافت نتایج بیشتر…",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text2
            )
            failed -> {
                Text(
                    text = "دریافت نتایج بیشتر ناموفق بود",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "تلاش دوباره",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.danger,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { onRetry() }
                )
            }
            else -> Text(
                text = "برای مشاهدهٔ نتایج بیشتر اسکرول کنید",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3
            )
        }
    }
}

/** چرخش فقط در زمان refresh فعال است؛ نباید صفحهٔ لیست را دائماً recompose کند. */
@Composable
private fun RefreshSpinnerAngle(): Float {
    val transition = rememberInfiniteTransition(label = "refreshSpin")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing)
        ),
        label = "refreshAngle"
    )
    return angle
}

/** یک pulse مشترک برای تمام skeletonهای visible. */
@Composable
private fun SkeletonPulseAlpha(): Float {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.32f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeletonAlpha"
    )
    return alpha
}

/**
 * جایگاهِ بارگذاری (Skeleton) — تا وقتی دادهٔ واقعی از سرور نرسیده،
 * به‌جای کارت‌های نمایشی، قالبِ خالی با انیمیشنِ ملایم نشان داده می‌شود.
 */
@Composable
private fun ProductSkeleton(alpha: Float) {
    val colors = LocalAppColors.current
    val tone = colors.surface3.copy(alpha = alpha)

    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tone)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.62f)
                        .height(13.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(tone)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.4f)
                        .height(9.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(tone)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .width(62.dp)
                            .height(20.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(tone)
                    )
                    Box(
                        modifier = Modifier
                            .width(48.dp)
                            .height(20.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(tone)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.5f)
                        .height(11.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(tone)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(width = 64.dp, height = 58.dp)
                    .clip(RoundedCornerShape(Dimens.RadiusControl))
                    .background(tone)
            )
        }
    }
}

/**
 * ردیف کالا روی بدنهٔ روشن — هم‌ابعاد ردیف تراکنش مرجع (.tx):
 * کاشی ۳۳→۳۶ با شعاع ۱۰، فاصلهٔ ۱۳ تا متن، نام و کد در دو خط (‏۱۰٫۸/‏۹٫۸)،
 * مبلغ و موجودی راست‌چین در انتها. دکمه‌های ‎+/−‎ موجودی و بج‌های کالا
 * اقتباس انباری‌اند و در یک ردیف فشرده زیر خط دوم می‌نشینند تا ارتفاع
 * ردیف نزدیک pitch تراکنش مرجع (‏۳۳+۱۹‎) بماند.
 */
@Composable
private fun ProductCard(
    product: Product,
    category: Category?,
    onOpen: () -> Unit,
    onReceive: () -> Unit,
    onAdjust: () -> Unit
) {
    val colors = LocalAppColors.current
    val level = when {
        product.stock <= 0 -> StockLevel.DANGER
        product.stock <= product.minStock -> StockLevel.WARN
        else -> StockLevel.OK
    }
    val stockColor = when (level) {
        StockLevel.OK -> colors.text
        StockLevel.WARN -> colors.warn
        StockLevel.DANGER -> colors.danger
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .bouncyClick(scale = 0.9f, onClick = onOpen)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = Dimens.ScreenPadding,
                vertical = 9.dp
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProductThumb(product = product, category = category)
            Spacer(modifier = Modifier.width(13.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (product.isLocalDraft) {
                        Spacer(modifier = Modifier.width(4.dp))
                        InfoPill(text = "جدید", tint = colors.brand300, background = colors.infoSoft)
                    }
                    if (product.syncStatus != com.hydro.salimvand.data.SyncStatus.NONE) {
                        Spacer(modifier = Modifier.width(4.dp))
                        SyncBadge(status = product.syncStatus)
                    }
                }
                Text(
                    text = "کد ${product.code.fa()} • ${product.brand} • ${product.partNumber}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    ),
                    color = colors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                // همهٔ بج‌های کالا در یک ردیف افقی (اسکرول‌پذیر) تا ردیف مثل
                // تراکنش‌های مرجع فشرده بماند، نه ستونی بلند از چند ردیف بج
                Spacer(modifier = Modifier.height(4.dp))
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (product.supplierName.isNotBlank()) {
                        item { SupplierBadge(name = product.supplierName) }
                    }
                    val shelfAddress = listOf(product.warehouse, product.shelf)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                    if (shelfAddress.isNotBlank()) {
                        item {
                            InfoPill(
                                text = shelfAddress.fa(),
                                icon = DropIcons.Box,
                                tint = colors.text2,
                                background = colors.surface3
                            )
                        }
                    }
                    if (product.basket.isNotBlank()) {
                        val basketText = if (product.basket.startsWith("سبد")) {
                            product.basket
                        } else {
                            "سبد ${product.basket}"
                        }
                        item {
                            InfoPill(
                                text = basketText.fa(),
                                icon = DropIcons.Basket,
                                tint = colors.brand300,
                                background = colors.infoSoft
                            )
                        }
                    }
                    if (product.priceUpdatedAtJalali.isNotBlank()) {
                        item {
                            InfoPill(
                                text = "قیمت از ${product.priceUpdatedAtJalali}",
                                tint = colors.brand300,
                                background = colors.infoSoft
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            // ستون مبلغ و موجودی در انتهای ردیف — عین جای مبلغ و ساعت در ردیف تراکنش تصویر
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = buildAnnotatedString {
                        append(product.sellPrice.moneyRial())
                        withStyle(
                            SpanStyle(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Normal,
                                color = colors.text3
                            )
                        ) {
                            append(" تومان")
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = colors.text,
                    maxLines = 1,
                    softWrap = false
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = product.stock.num(),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = stockColor
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = product.unit,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp
                        ),
                        color = colors.text3
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SquareIconButton(
                        icon = DropIcons.Plus,
                        onClick = onReceive,
                        contentDescription = "افزایش موجودی",
                        size = 28.dp,
                        iconSize = 16.dp,
                        tint = colors.primary,
                        background = colors.surface3,
                        usePressAnimation = false
                    )
                    SquareIconButton(
                        icon = DropIcons.Minus,
                        onClick = onAdjust,
                        contentDescription = "کاهش موجودی",
                        size = 28.dp,
                        iconSize = 16.dp,
                        tint = colors.primary,
                        background = colors.surface3,
                        usePressAnimation = false
                    )
                }
            }
        }
    }
}

@Composable
private fun ProductThumb(product: Product, category: Category?) {
    val colors = LocalAppColors.current
    val thumb = product.thumbUrl.ifBlank { product.pendingImagePath }
    var imageModel by remember(product.id, product.thumbUrl, product.imageUrl) {
        mutableStateOf(thumb)
    }
    var imageFailed by remember(product.id, product.thumbUrl, product.imageUrl) {
        mutableStateOf(false)
    }
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(Dimens.RadiusTxIcon))
            .background(Zeynx.TileDark),
        contentAlignment = Alignment.Center
    ) {
        if (imageModel.isBlank() || imageFailed) {
            Icon(
                imageVector = categoryIcon(category?.icon ?: com.hydro.salimvand.data.CategoryIcon.ALL),
                contentDescription = null,
                tint = Zeynx.LimeCard,
                modifier = Modifier.size(20.dp)
            )
        } else {
            AsyncImage(
                model = imageModel,
                contentDescription = product.name,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
                placeholder = androidx.compose.ui.res.painterResource(
                    com.hydro.salimvand.R.drawable.product_placeholder
                ),
                error = androidx.compose.ui.res.painterResource(
                    com.hydro.salimvand.R.drawable.product_placeholder
                ),
                onError = {
                    if (imageModel != product.imageUrl && product.imageUrl.isNotBlank()) {
                        imageModel = product.imageUrl
                    } else {
                        imageFailed = true
                    }
                }
            )
        }
    }
}

/**
 * کارت موجودی لایم — پورت مستقیم کارت Total Balance در WalletApp.tsx:
 * برچسب ۱۱ در پدینگ ‎24×17‎، عدد ۳۲٫۳/۶۰۰ با اعشار کوچک‌تر و انیمیشنِ
 * ‎QuartOut‎ به سمت خلاصهٔ سرور (بدون تأخیر)، دکمهٔ چشمِ مربع‌گردِ ‎20×20‎
 * شعاع ۶ با پس‌زمینهٔ ‎#c4e23c‎ (نه دایره!)، پیل درصدِ ‎41×14.5‎، چهار اکشن
 * با anim-pop، موج درخشش ::after هر ۶ ثانیه، و باکس‌های درآمد/هزینه هنگام
 * گسترش با شورون. اعداد انبار (خرید/فروش) جای Income/Expense نشسته‌اند.
 * عدد بزرگ «ارزش فروش موجودی» است؛ چشم همهٔ مبالغ را پنهان می‌کند.
 */
@Composable
private fun InventorySummaryCard(
    summary: InventorySummary,
    exactSaleValue: Long?,
    fallbackReady: Boolean,
    moneyHidden: Boolean,
    expanded: Boolean,
    onToggleHidden: () -> Unit,
    onBarcodeScan: () -> Unit,
    onVoiceSearch: () -> Unit,
    onNewProduct: () -> Unit,
    onNewInvoice: () -> Unit,
    onRefresh: () -> Unit
) {
    val colors = LocalAppColors.current
    val cardShape = RoundedCornerShape(
        topStart = Dimens.RadiusCard,
        topEnd = Dimens.RadiusCard,
        bottomStart = Dimens.RadiusCardBottom,
        bottomEnd = Dimens.RadiusCardBottom
    )

    // عدد بزرگ فقط وقتی از سرور exact می‌شود انیمیت می‌شود. animatable با
    // countKey و مقدار صفر ساخته می‌شود؛ fallback محلی جداگانه و مستقیم است.
    val countKey = "products:inventory-summary:value"
    val fastDemo = LocalFastDemo.current
    val countAnimatable = remember(countKey) {
        // Animatable استاندارد بردار داخلی را Float نگه می‌دارد؛ نوع عمومی و
        // هدف انیمیشن را Double نگه می‌داریم و پایان را با snapTo دقیق می‌کنیم.
        Animatable<Double, AnimationVector1D>(
            initialValue = 0.0,
            typeConverter = TwoWayConverter<Double, AnimationVector1D>(
                convertToVector = { AnimationVector1D(it.toFloat()) },
                convertFromVector = { it.value.toDouble() }
            )
        )
    }
    val countAnimationStarted = remember(countKey) {
        mutableStateOf(false)
    }
    // مقدار نهایی exact جدا از بردار Float انیمیشن نگهداری می‌شود تا مبلغ بزرگ
    // بعد از snap به‌دلیل roundingِ Float پایین‌تر یا بالاتر از مقدار سرور نرود.
    val settledExact = remember(countKey) {
        mutableStateOf<Long?>(null)
    }
    // پس از اولین نمایش فالبک، مقدار آن در refreshهای موقت هم نگه داشته می‌شود;
    // null یعنی هنوز هیچ فالبکی نمایش داده نشده است.
    val lastFallbackSaleValue = remember(countKey) {
        mutableStateOf<Long?>(null)
    }
    val displayedFallbackSaleValue = if (fallbackReady) {
        summary.saleValue
    } else {
        lastFallbackSaleValue.value ?: 0L
    }
    // شروع هر تween با تغییر exact از مقدار فعلی animatable ثبت می‌شود؛ state
    // قبلی settledExact ممکن است هنوز مقدار هدف قبلی را نگه داشته باشد.
    val animationStartValue = remember(countKey, exactSaleValue) {
        mutableStateOf(countAnimatable.value)
    }

    // fallback پیش از settle شدن exact مستقیم نمایش داده می‌شود. animatable هم
    // روی همان مقدار snap می‌شود تا اولین exact بعدی از صفر یا مقدار قدیمی شروع نشود.
    // countAnimationStarted عمداً در این مسیر تغییر نمی‌کند.
    LaunchedEffect(
        exactSaleValue,
        fallbackReady,
        summary.saleValue,
        displayedFallbackSaleValue,
        fastDemo
    ) {
        if (fastDemo || exactSaleValue != null) return@LaunchedEffect
        settledExact.value = null
        if (fallbackReady) {
            lastFallbackSaleValue.value = summary.saleValue
        }
        // بدون animate: fallbackِ همین نمایش، مبنای مقدار animatable است.
        // در refresh موقت، lastFallbackSaleValue از بازگشت به صفر جلوگیری می‌کند.
        countAnimatable.snapTo(displayedFallbackSaleValue.toDouble())
    }

    LaunchedEffect(exactSaleValue, countKey, fastDemo) {
        val exactValue = exactSaleValue
        if (exactValue == null) {
            settledExact.value = null
            return@LaunchedEffect
        }
        // با تغییر هدف، مقدار exact قبلی دیگر معتبر نیست و مقدار انیمیشن نمایش داده می‌شود.
        // شروع واقعی را بلافاصله قبل از animateTo از animatable می‌گیریم؛ fallback
        // شاید در همین cycle با snapTo روی مقدار فعلی نشسته باشد.
        animationStartValue.value = countAnimatable.value
        settledExact.value = null
        val targetValue = exactValue.toDouble()
        if (fastDemo) {
            countAnimatable.snapTo(targetValue)
        } else if (!countAnimationStarted.value) {
            countAnimationStarted.value = true
            if (OneShotEntranceRegistry.claim(countKey)) {
                // اولین سرور: از مقدار فعلی (fallback یا صفر) به هدف صعودی می‌شود.
                countAnimatable.animateTo(
                    targetValue = targetValue,
                    animationSpec = tween(durationMillis = 1600, easing = Motion.QuartOut)
                )
            } else {
                // composition دیگری قبلاً claim کرده؛ انیمیشن را تکرار نمی‌کنیم.
                countAnimatable.snapTo(targetValue)
            }
        } else if (countAnimatable.value == targetValue) {
            countAnimatable.snapTo(targetValue)
        } else {
            // به‌روزرسانی‌های بعدی از مقدار فعلی به هدف جدید؛ هرگز صفر نیست.
            countAnimatable.animateTo(
                targetValue = targetValue,
                animationSpec = tween(durationMillis = 400, easing = Motion.QuartOut)
            )
        }
        // پس از پایان animateTo/snapTo، exact اصلی Long را به‌عنوان نتیجه قطعی ثبت می‌کنیم.
        countAnimatable.snapTo(targetValue)
        settledExact.value = exactValue
    }
    val displayedSaleValue = if (fastDemo) {
        exactSaleValue ?: summary.saleValue
    } else if (exactSaleValue == null) {
        displayedFallbackSaleValue
    } else {
        val exactValue = exactSaleValue
        if (settledExact.value == exactValue) {
            // مقدار نهایی دقیقاً همان Long سرور است، نه مقدار بردار Float.
            exactValue
        } else {
            val targetValue = exactValue.toDouble()
            val startValue = animationStartValue.value
            val animatedValue = countAnimatable.value
            // QuartOut صعودی/نزولی است؛ این clamp از عبور Float از هدف جلوگیری می‌کند.
            val clampedValue = if (targetValue >= startValue) {
                animatedValue.coerceIn(startValue, targetValue)
            } else {
                animatedValue.coerceIn(targetValue, startValue)
            }
            val roundedValue = clampedValue.roundToLong()
            // حتی roundingِ Long-to-Double در مبالغ بسیار بزرگ هم نمی‌تواند از هدف عبور کند.
            if (targetValue >= startValue) {
                roundedValue.coerceAtMost(exactValue)
            } else {
                roundedValue.coerceAtLeast(exactValue)
            }
        }
    }
    val displayedSale = displayedSaleValue.moneyRial()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .webEnter(
                entranceKey = "products:inventory-summary",
                delayMillis = Motion.CardDelayMillis,
                durationMillis = Motion.CardMillis,
                fromY = Motion.CardOffset.dp,
                fromScale = Motion.CardScale,
                easing = Motion.WebSpring
            )
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = cardShape,
            color = Color.Transparent,
            contentColor = Zeynx.CardAmount,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Zeynx.CardGradientTop,
                                Zeynx.CardGradientMiddle,
                                Zeynx.CardGradientBottom
                            ),
                            start = Offset.Zero,
                            end = Offset(size.width, size.height)
                        ),
                        size = size
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Zeynx.CardGradientGlow, Color.Transparent),
                            center = Offset(size.width * 0.88f, 0f),
                            radius = size.width * 0.8f
                        ),
                        radius = size.width * 0.8f,
                        center = Offset(size.width * 0.88f, 0f)
                    )
                }
                Column(
                    modifier = Modifier.padding(
                        start = 24.dp,
                        end = 24.dp,
                        top = 17.dp,
                        bottom = if (expanded) 14.dp else 23.dp
                    )
                ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ارزش کل موجودی",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Normal
                        ),
                        color = Zeynx.CardLabel
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    // سه‌نقطهٔ بالای کارت — دکمهٔ به‌روزرسانی موجودی (۲۴×۲۰ در مرجع)
                    Box(
                        modifier = Modifier
                            .size(width = 24.dp, height = 20.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .bouncyClick(scale = 0.9f, onClick = onRefresh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = DropIcons.More,
                            contentDescription = "به‌روزرسانی موجودی",
                            tint = Zeynx.CardLabel,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                // تغییر عدد هنگام چشم: محو و کمی مقیاس — .flip مرجع (‏.۴s، opacity+blur)
                val flipAnimatable = remember { Animatable(1f) }
                var flipInitialized by remember { mutableStateOf(false) }
                LaunchedEffect(moneyHidden) {
                    if (!flipInitialized) {
                        flipInitialized = true
                        return@LaunchedEffect
                    }
                    flipAnimatable.snapTo(0f)
                    flipAnimatable.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 400, easing = Motion.WebSheet)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                            text = buildAnnotatedString {
                                append(if (moneyHidden) "••••••" else displayedSale)
                                if (!moneyHidden) {
                                    withStyle(
                                        SpanStyle(
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Zeynx.HeaderMuted
                                        )
                                    ) {
                                        append(" تومان")
                                    }
                                }
                            },
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 32.sp,
                                lineHeight = 40.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.3).sp
                            ),
                            color = Zeynx.CardAmount,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .graphicsLayer {
                                    alpha = flipAnimatable.value
                                    val flipScale = 0.97f + 0.03f * flipAnimatable.value
                                    scaleX = flipScale
                                    scaleY = flipScale
                                }
                        )
                    Spacer(modifier = Modifier.width(10.dp))
                    // دکمهٔ چشم — مربع‌گردِ ۲۰×۲۰ شعاع ۶ با پس‌زمینهٔ #c4e23c عین مرجع
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(Dimens.RadiusEye))
                            .background(Zeynx.LimeDeep)
                            .bouncyClick(scale = 0.9f, onClick = onToggleHidden),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (moneyHidden) DropIcons.EyeOff else DropIcons.Eye,
                            contentDescription = if (moneyHidden) "نمایش مبالغ" else "پنهان کردن مبالغ",
                            tint = Zeynx.Accent,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HeroPill(
                        text = "${summary.itemCount.num()} قلم کالا",
                        icon = DropIcons.ArrowUp
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = buildString {
                            append("${summary.totalQuantity.num()} قطعه موجود در انبار")
                            if (summary.lowStockCount > 0) {
                                append(" • ${summary.lowStockCount.num()} کمبود")
                            }
                            if (summary.outOfStockCount > 0) {
                                append(" • ${summary.outOfStockCount.num()} ناموجود")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            lineHeight = 13.sp
                        ),
                        color = Zeynx.CardLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
                // چهار اکشن مشکی — عین ردیف Send/Request/Payment/Withdraw تصویر مرجع
                Row(modifier = Modifier.fillMaxWidth()) {
                    QuickActionTile(
                        icon = DropIcons.Scan,
                        label = "اسکن بارکد",
                        onClick = onBarcodeScan,
                        modifier = Modifier.weight(1f),
                        entranceIndex = 0,
                        entranceKey = "products:quick-action:scan"
                    )
                    QuickActionTile(
                        icon = DropIcons.Mic,
                        label = "جست‌وجوی صوتی",
                        onClick = onVoiceSearch,
                        modifier = Modifier.weight(1f),
                        entranceIndex = 1,
                        entranceKey = "products:quick-action:voice"
                    )
                    QuickActionTile(
                        icon = DropIcons.Plus,
                        label = "محصول جدید",
                        onClick = onNewProduct,
                        modifier = Modifier.weight(1f),
                        entranceIndex = 2,
                        entranceKey = "products:quick-action:new-product"
                    )
                    QuickActionTile(
                        icon = DropIcons.Card,
                        label = "فاکتور جدید",
                        onClick = onNewInvoice,
                        modifier = Modifier.weight(1f),
                        entranceIndex = 3,
                        entranceKey = "products:quick-action:new-invoice"
                    )
                }
                // باکس‌های گسترش‌یافتهٔ کارت — معادل Income/Expense در مرجع (ارتفاع ۵۰، شعاع ۱۴)
                AnimatedVisibility(
                    visible = expanded,
                    enter = expandVertically(tween(durationMillis = Motion.ExpandMillis, easing = Motion.WebSpring)) +
                        fadeIn(tween(durationMillis = 400)),
                    exit = shrinkVertically(tween(durationMillis = 400, easing = Motion.WebSpring)) +
                        fadeOut(tween(durationMillis = 300))
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(15.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ExpandedAmountBox(
                                label = "ارزش خرید · انبار",
                                value = if (moneyHidden) "••••" else "${summary.purchaseValue.moneyRial()} تومان",
                                modifier = Modifier.weight(1f)
                            )
                            ExpandedAmountBox(
                                label = "ارزش فروش · انبار",
                                value = if (moneyHidden) "••••" else "${summary.saleValue.moneyRial()} تومان",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        // آمار تعداد انبار — داخل کارت و فقط هنگام باز بودن دیده می‌شود
                        // (قبلاً نوار بیرونی بالای سرچ‌باکس بود و ارزش‌ها آنجا تکرار می‌شدند)
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            ExpandedStat(
                                label = "تعداد اقلام",
                                value = summary.itemCount.num(),
                                valueColor = Zeynx.CardAmount,
                                modifier = Modifier.weight(1f)
                            )
                            ExpandedStat(
                                label = "موجودی کل",
                                value = summary.totalQuantity.num(),
                                valueColor = Zeynx.CardAmount,
                                modifier = Modifier.weight(1f)
                            )
                            ExpandedStat(
                                label = "کمبود",
                                value = summary.lowStockCount.num(),
                                valueColor = if (summary.lowStockCount > 0) Color(0xFFE8B34B) else Zeynx.CardAmount,
                                modifier = Modifier.weight(1f)
                            )
                            ExpandedStat(
                                label = "ناموجود",
                                value = summary.outOfStockCount.num(),
                                valueColor = if (summary.outOfStockCount > 0) Color(0xFFFF9C8F) else Zeynx.CardAmount,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                }
            }
        }
        // لایهٔ درخشش روی کارت (بدون گرفتن لمس؛ دکمه‌ها زیر آن می‌مانند)
        ShineOverlay(shape = cardShape, modifier = Modifier.matchParentSize())
    }
}

/** باکس مالیِ درون کارت هنگام گسترش — معادل باکس‌های Income/Expense مرجع (‎#c9e542‎، شعاع ۱۴). */
@Composable
private fun ExpandedAmountBox(label: String, value: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(Dimens.RadiusExpandedBox))
            .background(Zeynx.ExpandedBox)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    lineHeight = 12.sp
                ),
                color = Zeynx.CardLabel,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = Zeynx.CardLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * آمار تک‌عددِ درون کارت هنگام گسترش (تعداد اقلام/موجودی کل/کمبود/ناموجود) —
 * زیر باکس‌های ارزش خرید و فروش می‌نشیند تا با باز کردن کارت دیده شود.
 */
@Composable
private fun ExpandedStat(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 15.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = valueColor,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                lineHeight = 12.sp
            ),
            color = Zeynx.HeaderMuted,
            maxLines = 1
        )
    }
}

/** کارت گزارش پایان روز (شیفت جاری) — کاملاً از کش محلی */
@Composable
private fun DailyReportCard(state: AppState) {
    val colors = LocalAppColors.current
    // محاسبه در هر ترکیب مجدد انجام می‌شود (لیست‌ها معمولاً کوچک و < ۱۰۰۰ رکورد هستند)
    val report = state.dailyReport()
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "گزارش فروش امروز",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text
                )
                Text(
                    text = if (report.invoiceCount == 0) {
                        "امروز هنوز فاکتوری ثبت نشده است."
                    } else {
                        "محاسبه از کش محلی — برای پایان شیفت"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
            }
            InfoPill(text = "${report.invoiceCount} فاکتور")
        }
        if (report.invoiceCount == 0) {
            return@AppCard
        }
        Spacer(modifier = Modifier.height(10.dp))
        ReportRow(label = "فروش ناخالص (جمع اقلام)", value = report.grossSales, color = colors.text2)
        if (report.totalDiscount > 0L) {
            Spacer(modifier = Modifier.height(4.dp))
            ReportRow(label = "تخفیف داده شده", value = -report.totalDiscount, color = colors.ok)
        }
        Spacer(modifier = Modifier.height(4.dp))
        ReportRow(
            label = "فروش خالص",
            value = report.netSales,
            color = colors.text,
            bold = true
        )
        if (report.returnsDeducted > 0L) {
            Spacer(modifier = Modifier.height(4.dp))
            ReportRow(label = "کسر مرجوعی‌ها", value = -report.returnsDeducted, color = colors.warn)
        }
        Spacer(modifier = Modifier.height(6.dp))
        AppDivider()
        Spacer(modifier = Modifier.height(6.dp))
        ReportRow(label = "دریافتی امروز", value = report.paidTotal, color = colors.brand300)
        Spacer(modifier = Modifier.height(4.dp))
        ReportRow(label = "نسیه جدید", value = report.newDebt, color = colors.danger)
    }
}

@Composable
private fun ReportRow(label: String, value: Long, color: Color, bold: Boolean = false) {
    val sign = if (value < 0) "− " else ""
    val abs = kotlin.math.abs(value)
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
            color = color,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "$sign${abs.moneyRial()} تومان",
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = color
        )
    }
}



