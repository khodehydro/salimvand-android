package com.hydro.salimvand.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingBasket
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.hydro.salimvand.data.Category
import com.hydro.salimvand.data.InventorySummary
import com.hydro.salimvand.data.Product
import com.hydro.salimvand.data.ProductSort
import com.hydro.salimvand.data.StockFilter
import com.hydro.salimvand.data.StockMode
import com.hydro.salimvand.data.search.FaSearch
import com.hydro.salimvand.data.voice.VoiceProductMatcher
import com.hydro.salimvand.data.voice.VoiceSearchQuery
import com.hydro.salimvand.state.AppSheetState
import com.hydro.salimvand.state.AppTab
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.state.AuthState
import com.hydro.salimvand.ui.components.AppCard
import com.hydro.salimvand.ui.components.AppDivider
import com.hydro.salimvand.ui.components.AppFilterChip
import com.hydro.salimvand.ui.components.AppSearchField
import com.hydro.salimvand.ui.components.EmptyState
import com.hydro.salimvand.ui.components.InfoPill
import com.hydro.salimvand.ui.components.HeroPill
import com.hydro.salimvand.ui.components.QuickActionTile
import com.hydro.salimvand.ui.components.SquareIconButton
import com.hydro.salimvand.ui.components.StockLevel
import com.hydro.salimvand.ui.components.StockProgress
import com.hydro.salimvand.ui.components.SupplierBadge
import com.hydro.salimvand.ui.components.SyncBadge
import com.hydro.salimvand.ui.components.bouncyClick
import com.hydro.salimvand.ui.icons.categoryIcon
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion
import com.hydro.salimvand.ui.voice.VoiceSearchController
import com.hydro.salimvand.util.fa
import com.hydro.salimvand.util.moneyRial
import com.hydro.salimvand.util.normalizeDigits
import com.hydro.salimvand.util.num

/** نتیجهٔ فیلتر صوتی: کالاها + اینکه آیا تطبیق دقیق نبوده و نزدیک‌ترین‌ها آمده‌اند */
private data class VoiceFilterProducts(
    val products: List<Product>,
    val relaxed: Boolean
)

/** تب ۱: محصولات و موجودی */
@Composable
fun ProductsScreen(state: AppState, listState: LazyListState) {
    var query by rememberSaveable { mutableStateOf("") }
    var categoryId by rememberSaveable { mutableStateOf("all") }
    var stockFilter by rememberSaveable { mutableStateOf(StockFilter.ALL) }
    var shelfFilter by rememberSaveable { mutableStateOf("all") }
    var shelfFilterVisible by rememberSaveable { mutableStateOf(false) }
    var brandFilter by rememberSaveable { mutableStateOf("all") }
    var brandFilterVisible by rememberSaveable { mutableStateOf(false) }
    var sort by rememberSaveable { mutableStateOf(ProductSort.NAME) }
    /** عبارت جست‌وجوی صوتی (پاک‌شده با پارسر فارسی)؛ null یعنی جست‌وجوی صوتی فعال نیست */
    var voiceQuery by rememberSaveable { mutableStateOf<String?>(null) }
    var voiceListening by remember { mutableStateOf(false) }
    var voicePartial by remember { mutableStateOf("") }
    var voiceError by remember { mutableStateOf<String?>(null) }

    val colors = LocalAppColors.current
    val context = LocalContext.current

    // میکروفون سرچ‌باکس: یک عبارت می‌شنود و همان را در فیلد جست‌وجو می‌گذارد
    val voiceController = remember {
        VoiceSearchController(
            context,
            object : VoiceSearchController.Listener {
                override fun onListeningChanged(listening: Boolean) {
                    voiceListening = listening
                    if (!listening) voicePartial = ""
                }

                override fun onPartial(text: String) {
                    voicePartial = text
                }

                override fun onResult(text: String) {
                    voiceError = null
                    voicePartial = ""
                    val phrase = VoiceSearchQuery.phrase(text)
                    if (phrase.isBlank()) {
                        voiceError = "چیزی برای جست‌وجو تشخیص داده نشد؛ دوباره بگویید."
                        return
                    }
                    query = phrase
                    voiceQuery = phrase
                }

                override fun onError(message: String) {
                    voicePartial = ""
                    voiceError = message
                }
            }
        )
    }
    DisposableEffect(Unit) {
        onDispose { voiceController.release() }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceController.start()
        } else {
            voiceError = "بدون دسترسی میکروفون، جست‌وجوی صوتی ممکن نیست."
        }
    }

    fun toggleVoiceSearch() {
        if (voiceListening) {
            voiceController.stop()
            return
        }
        voiceError = null
        if (!voiceController.available) {
            voiceError = "تشخیص گفتار روی این دستگاه در دسترس نیست."
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) voiceController.start() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    // آمار انبار یک بار پس از آماده شدن داده گرفته می‌شود
    LaunchedEffect(state.dataLoaded) {
        if (state.dataLoaded && state.inventorySummary == null &&
            state.authState == AuthState.LOGGED_IN
        ) {
            state.loadSummary()
        }
    }

    // جست‌وجوی هوشمند سرور (قرارداد docs/android-product-search-guide): مکث
    // تایپ ۳۰۰ms داخل خود state مدیریت می‌شود؛ آفلاین/خطا → فیلتر محلی روی کش.
    LaunchedEffect(query) {
        val q = query.normalizeDigits().trim()
        // دست‌کاری دستی عبارت (نه نتیجهٔ صوتی) حالت جست‌وجوی صوتی را تمام می‌کند
        if (voiceQuery != null && q != voiceQuery) voiceQuery = null
        state.searchMobileProducts(q)
    }

    // بخش فیلتر روی Main thread اجرا می‌شود. نسخهٔ قبلی در حلقهٔ تک‌تک محصول‌ها
    // کل فهرست قفسه‌ها را filter می‌کرد؛ برای کاتالوگ بزرگ، لود و اسکرول را سنگین
    // می‌کرد. lookup قفسه یک‌بار ساخته می‌شود و سپس membership آن O(1) است.
    val q = query.normalizeDigits().trim()
    // نتایج آنلاین فقط وقتی نمایش داده می‌شوند که به همین عبارت تعلق داشته باشند؛
    // در غیر این صورت (مکث debounce، خطا یا آفلاین) کش محلی فیلتر می‌شود.
    val serverActive = q.isNotEmpty() &&
        state.mobileSearchQuery == q &&
        !state.mobileSearchFromCache

    val shelvesSnapshot = state.shelves.toList()
    val categoriesSnapshot = state.categories.toList()
    val categoriesById = remember(categoriesSnapshot) { categoriesSnapshot.associateBy(Category::id) }
    val filterResult = remember(
        state.products,
        state.serverProducts,
        shelvesSnapshot,
        serverActive,
        q,
        categoryId,
        stockFilter,
        shelfFilter,
        brandFilter,
        sort,
        voiceQuery
    ) {
        val spoken = voiceQuery
        val matchingShelfValues = if (shelfFilter == "all") {
            emptySet()
        } else {
            shelvesSnapshot.asSequence()
                .filter { it.code == shelfFilter || it.name == shelfFilter }
                .flatMap { sequenceOf(it.code, it.name) }
                .filter { it.isNotBlank() }
                .toSet()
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
        val list = voiceList ?: if (serverActive) {
            // نتایج آنلاین موتور جست‌وجوی سرور — در بخش ۳ راهنما ترتیب همان رتبه‌بندی است
            state.serverProducts
        } else {
            // حالت آفلاین/خطا: همان قرارداد توکنی سرور روی کش محلی اجرا می‌شود
            // (هر توکن باید جایی در نام/کد/شماره فنی/بارکد/برند باشد).
            state.products.filter { product ->
                val matchesQuery = q.isEmpty() || FaSearch.matchesAllTokens(
                    q, product.name, product.code, product.partNumber, product.barcode,
                    product.brand, product.shelf, product.basket
                )
                val matchesCategory = categoryId == "all" || product.categoryId == categoryId
                val matchesBrand = brandFilter == "all" || product.brand == brandFilter
                val matchesStock = when (stockFilter) {
                    StockFilter.ALL -> true
                    StockFilter.LOW -> product.stock > 0 && product.stock <= product.minStock
                    StockFilter.OUT -> product.stock <= 0
                }
                val matchesShelf = shelfFilter == "all" ||
                    product.shelf == shelfFilter || product.shelf in matchingShelfValues
                matchesQuery && matchesCategory && matchesBrand && matchesStock && matchesShelf
            }
        }
        // وقتی نتایج آنلاین است، ترتیب همان رتبه‌بندی مرتبط‌سازی سرور می‌ماند؛
        // در حالت صوتی ترتیب بر اساس میزان تطبیق با گفتهٔ کاربر است.
        val ordered = if (spoken != null && !serverActive) {
            list
        } else when (sort) {
            ProductSort.NAME -> if (serverActive) list else list.sortedBy { it.name }
            ProductSort.STOCK -> list.sortedByDescending { it.stock }
            ProductSort.PRICE -> list.sortedByDescending { it.sellPrice }
        }
        // relaxed بیرون از این بلوک لازم است، پس همراه نتیجه برگردانده می‌شود
        VoiceFilterProducts(products = ordered, relaxed = voiceMatch?.relaxed == true)
    }

    val filtered = filterResult.products

    /** نتیجهٔ صوتی با اشتراک کامل واژه‌ها نبود و نزدیک‌ترین‌ها نشان داده می‌شوند */
    val voiceRelaxed = filterResult.relaxed

    // پیش از این spinner حتی وقتی refresh خاموش بود نیز هر فریم composition کل
    // صفحهٔ محصولات را invalid می‌کرد. انیمیشن فقط هنگام refresh واقعی ساخته می‌شود.
    val refreshAngle = if (state.isRefreshing) RefreshSpinnerAngle() else 0f
    // شش skeleton نباید شش infinite transition مستقل بسازند.
    val skeletonAlpha = if (!state.dataLoaded) SkeletonPulseAlpha() else 0.5f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // ============ نوار ثابت: فقط جست‌وجو ============
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = colors.surface,
            shadowElevation = 3.dp,
            tonalElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = Dimens.ScreenPadding,
                        end = Dimens.ScreenPadding,
                        top = 10.dp,
                        bottom = 10.dp
                    )
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppSearchField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = if (voiceListening) "در حال شنیدن…" else "جست‌وجو با نام، کد، بارکد یا شماره قطعه…",
                        leadingIcon = Icons.Outlined.Search,
                        modifier = Modifier.weight(1f),
                        trailing = {
                            SquareIconButton(
                                icon = Icons.Outlined.Mic,
                                onClick = { toggleVoiceSearch() },
                                contentDescription = if (voiceListening) "پایان شنیدن" else "جست‌وجوی صوتی",
                                size = 38.dp,
                                iconSize = 19.dp,
                                tint = if (voiceListening) Color.White else colors.softFg,
                                background = if (voiceListening) colors.danger else colors.surface3
                            )
                        }
                    )
                    // جست‌وجوی بارکدی هم در دسترس می‌ماند (دوربین از داخل فیلد برداشته شد)
                    Spacer(modifier = Modifier.width(7.dp))
                    SquareIconButton(
                        icon = Icons.Outlined.CameraAlt,
                        onClick = { state.openSheet(AppSheetState.Barcode) },
                        contentDescription = "جست‌وجو با بارکد",
                        size = 47.dp,
                        iconSize = 20.dp,
                        tint = colors.softFg,
                        background = colors.surface3
                    )
                }

                // وضعیت زندهٔ میکروفون / خطای تشخیص گفتار
                if (voiceListening || voicePartial.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Mic,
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

        // ============ فهرست: تا رسیدن دادهٔ واقعی، اسکلتون نمایش داده می‌شود ============
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                start = Dimens.ScreenPadding,
                end = Dimens.ScreenPadding,
                top = 12.dp,
                bottom = Dimens.BottomSafeSpace
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // عبارت شنیده‌شده — با ✕ هم جست‌وجو و هم حالت صوتی پاک می‌شود
            voiceQuery?.let { phrase ->
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Dimens.RadiusControl))
                            .background(colors.softBg)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Mic,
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
                            icon = Icons.Outlined.Close,
                            onClick = {
                                voiceQuery = null
                                query = ""
                                voiceError = null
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

            if (!state.dataLoaded) {
                items(6) { ProductSkeleton(alpha = skeletonAlpha) }
            } else {
                // آمار کل انبار از سرور — کارت Hero سرمه‌ای با اکشن‌های سریع
                state.inventorySummary?.let { summary ->
                    item {
                        InventorySummaryCard(
                            summary = summary,
                            onBarcodeScan = { state.openSheet(AppSheetState.Barcode) },
                            onVoiceSearch = { toggleVoiceSearch() },
                            onNewProduct = { state.tab = AppTab.CREATE }
                        )
                    }
                }

                // گزارش فروش امروز (کش محلی؛ برای پایان شیفت)
                if (state.authState == AuthState.LOGGED_IN) {
                    item { DailyReportCard(state = state) }
                }

                // دسته‌بندی و فیلترها همراه فهرست حرکت می‌کنند
                item {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(categoriesSnapshot, key = { it.id }) { category ->
                            CategoryPill(
                                category = category,
                                selected = categoryId == category.id,
                                onClick = { categoryId = category.id }
                            )
                        }
                    }
                }

                item {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        item {
                            AppFilterChip(
                                text = "همه",
                                selected = stockFilter == StockFilter.ALL,
                                onClick = { stockFilter = StockFilter.ALL }
                            )
                        }
                        item {
                            AppFilterChip(
                                text = "کمبود موجودی",
                                icon = Icons.Outlined.TrendingDown,
                                selected = stockFilter == StockFilter.LOW,
                                onClick = { stockFilter = StockFilter.LOW }
                            )
                        }
                        item {
                            AppFilterChip(
                                text = "ناموجود",
                                icon = Icons.Outlined.ErrorOutline,
                                selected = stockFilter == StockFilter.OUT,
                                onClick = { stockFilter = StockFilter.OUT }
                            )
                        }
                        item {
                            AppFilterChip(
                                text = if (shelfFilter == "all") "قفسه" else "قفسهٔ ${shelfFilter.fa()}",
                                icon = Icons.Outlined.Inbox,
                                selected = shelfFilter != "all",
                                onClick = {
                                    shelfFilterVisible = !shelfFilterVisible
                                    if (!shelfFilterVisible) shelfFilter = "all"
                                }
                            )
                        }
                        if (state.brands.isNotEmpty()) {
                            item {
                                AppFilterChip(
                                    text = if (brandFilter == "all") "برند" else brandFilter,
                                    selected = brandFilter != "all",
                                    onClick = {
                                        brandFilterVisible = !brandFilterVisible
                                        if (!brandFilterVisible) brandFilter = "all"
                                    }
                                )
                            }
                        }
                        item {
                            AppFilterChip(
                                text = "مرتب: ${sort.label}",
                                selected = false,
                                onClick = {
                                    sort = when (sort) {
                                        ProductSort.NAME -> ProductSort.STOCK
                                        ProductSort.STOCK -> ProductSort.PRICE
                                        ProductSort.PRICE -> ProductSort.NAME
                                    }
                                }
                            )
                        }
                    }
                }

                if (shelfFilterVisible) {
                    item {
                        // فقط قفسه‌ها مقصدِ آدرس کالا هستند؛ انبار و سبد فیلترِ مرده می‌سازند
                        ShelfFilterGrid(
                            shelves = state.shelves.filter { it.isTransferTarget }.map { it.code },
                            selected = shelfFilter,
                            onSelect = { shelfFilter = it },
                            onClear = { shelfFilter = "all" }
                        )
                    }
                }

                if (brandFilterVisible && state.brands.isNotEmpty()) {
                    item {
                        ShelfFilterGrid(
                            shelves = state.brands.map { it.name },
                            selected = brandFilter,
                            onSelect = { brandFilter = it },
                            onClear = { brandFilter = "all" }
                        )
                    }
                }

                // جست‌وجوی آنلاین در جریان است (نتیجهٔ سرور هنوز برای این عبارت نیامده)
                if (q.isNotEmpty() && state.mobileSearchLoading) {
                    item(key = "mobile-search-loading") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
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

                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    serverActive -> "${state.mobileSearchTotal.num()} کالا"
                                    else -> "${filtered.size.num()} کالا"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.text
                            )
                            if (q.isNotEmpty()) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = when {
                                        serverActive -> "نتایج سرور"
                                        else -> "از کش محلی"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.text3
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            SquareIconButton(
                                icon = Icons.Outlined.Refresh,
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
                    item {
                        EmptyState(
                            icon = Icons.Outlined.Search,
                            message = when {
                                serverActive -> "کالایی با این عبارت در سرور پیدا نشد."
                                q.isNotEmpty() -> "کالایی با این عبارت در کش محلی پیدا نشد."
                                else -> "کالایی با این فیلترها پیدا نشد."
                            },
                            hint = when {
                                voiceQuery != null ->
                                    "با میکروفون دوباره و شمرده‌تر بگویید، یا فیلترها را تغییر دهید."
                                serverActive ->
                                    "عبارت کوتاه‌تر یا واژه‌های دیگری از نام/کد/بارکد کالا را امتحان کنید."
                                else -> "فیلترها را تغییر دهید یا عبارت جست‌وجو را پاک کنید."
                            }
                        )
                    }
                } else {
                    items(
                        items = filtered,
                        key = { it.id },
                        contentType = { "product-row" }
                    ) { product ->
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
                    }
                }

                // صفحه‌بندی نتایج آنلاین: رسیدن به انتهای فهرست، صفحهٔ بعد را می‌گیرد.
                // کلید بر پایهٔ شمارهٔ صفحه است تا پس از هر صفحهٔ جدید دوباره تریگر شود.
                if (serverActive && filtered.isNotEmpty() &&
                    state.mobileSearchPage < state.mobileSearchTotalPages
                ) {
                    item(key = "mobile-search-load-more-${state.mobileSearchPage}") {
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
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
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
                    .size(width = 36.dp, height = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tone)
            )
        }
    }
}

@Composable
private fun CategoryPill(
    category: Category,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalAppColors.current
    val border by animateColorAsState(
        targetValue = if (selected) colors.brand300 else colors.border,
        animationSpec = Motion.Color,
        label = "categoryBorder"
    )
    val foreground by animateColorAsState(
        targetValue = if (selected) colors.chipActiveFg else colors.text2,
        animationSpec = Motion.Color,
        label = "categoryForeground"
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.05f else 1f,
        animationSpec = Motion.bouncy(),
        label = "categoryScale"
    )
    Surface(
        modifier = Modifier
            .widthIn(min = 74.dp)
            .scale(scale)
            .bouncyClick(scale = 0.94f, onClick = onClick),
        shape = RoundedCornerShape(13.dp),
        color = colors.surface,
        contentColor = foreground,
        border = BorderStroke(1.dp, border)
    ) {
        // دسته‌ها عمداً فقط متنی هستند تا نوار زیر جست‌وجو خلوت و سریع خوانده شود.
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = category.name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ShelfFilterGrid(
    shelves: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    onClear: () -> Unit
) {
    val colors = LocalAppColors.current
    AppCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "انتخاب قفسه",
                style = MaterialTheme.typography.labelMedium,
                color = colors.text2,
                modifier = Modifier.weight(1f)
            )
            AppFilterChip(text = "همهٔ قفسه‌ها", selected = selected == "all", onClick = onClear)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            shelves.chunked(4).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    row.forEach { shelf ->
                        Box(modifier = Modifier.weight(1f)) {
                            AppFilterChip(
                                text = shelf.fa(),
                                selected = selected == shelf,
                                onClick = { onSelect(if (selected == shelf) "all" else shelf) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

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
    val fraction = if (product.minStock <= 0) {
        1f
    } else {
        (product.stock.toFloat() / (product.minStock * 3f)).coerceIn(0f, 1f)
    }

    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            // کارت‌های فهرست زیاد و دائماً در حال حرکت‌اند؛ انیمیشن scale برای هر
            // کارت allocation و invalidation اضافه می‌ساخت. ripple استاندارد فقط
            // هنگام لمس فعال است و در زمان اسکرول هزینه‌ای ندارد.
            .clickable(onClick = onOpen),
        elevation = 0.dp
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProductThumb(product = product, category = category)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (product.isLocalDraft) {
                        Spacer(modifier = Modifier.width(4.dp))
                        InfoPill(text = "جدید", tint = colors.brand700, background = colors.infoSoft)
                    }
                    if (product.syncStatus != com.hydro.salimvand.data.SyncStatus.NONE) {
                        Spacer(modifier = Modifier.width(4.dp))
                        SyncBadge(status = product.syncStatus)
                    }
                }
                Text(
                    text = "کد ${product.code.fa()} • ${product.brand} • ${product.partNumber}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (product.supplierName.isNotBlank()) {
                    Spacer(modifier = Modifier.height(5.dp))
                    SupplierBadge(name = product.supplierName)
                }
                Spacer(modifier = Modifier.height(5.dp))
                // قفسه و سبد در دو بجِ جدا تا آدرس‌ها با هم قاطی نشوند:
                // قفسه (با انبار) خاکستری با آیکن قفسه، سبد رنگی با آیکن سبد.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val shelfAddress = listOf(product.warehouse, product.shelf)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                    if (shelfAddress.isNotBlank()) {
                        InfoPill(
                            text = shelfAddress.fa(),
                            icon = Icons.Outlined.Inbox,
                            tint = colors.text2,
                            background = colors.surface3,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    if (product.basket.isNotBlank()) {
                        // پیشوند «سبد» فقط وقتی نام خودش «سبد» ندارد (جلوگیری از «سبد سبد ۲»)
                        val basketText = if (product.basket.startsWith("سبد")) {
                            product.basket
                        } else {
                            "سبد ${product.basket}"
                        }
                        InfoPill(
                            text = basketText.fa(),
                            icon = Icons.Outlined.ShoppingBasket,
                            tint = colors.brand700,
                            background = colors.infoSoft,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = product.sellPrice.moneyRial(),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.text
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "تومان",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.text3
                    )
                }
                if (product.priceUpdatedAtJalali.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    InfoPill(
                        text = "قیمت از ${product.priceUpdatedAtJalali}",
                        tint = colors.brand700,
                        background = colors.infoSoft
                    )
                }
                Spacer(modifier = Modifier.height(7.dp))
                StockProgress(fraction = fraction, level = level)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = product.stock.num(),
                    style = MaterialTheme.typography.titleMedium,
                    color = stockColor
                )
                Text(
                    text = product.unit,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SquareIconButton(
                        icon = Icons.Outlined.Add,
                        onClick = onReceive,
                        contentDescription = "افزایش موجودی",
                        size = 32.dp,
                        usePressAnimation = false
                    )
                    SquareIconButton(
                        icon = Icons.Outlined.Remove,
                        onClick = onAdjust,
                        contentDescription = "کاهش موجودی",
                        size = 32.dp,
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
    // بسیاری از محصولات تصویر ندارند. برای آن‌ها ساخت painter و request مربوط به
    // Coil بی‌فایده بود؛ آیکون دسته هم placeholder سبک‌تر و خواناتری است.
    // فاز ۳ (سرور da76fb2): فهرست‌ها اول thumbUrl سبک (۴۰۰px) را بار می‌کنند.
    // تصاویر آپلودشده قبل از 9668c28 سرور small.webp ندارند (404)؛ در آن صورت
    // خودکار به imageUrl کامل برمی‌گردیم تا هیچ تصویری در فهرست گم نشود.
    val thumb = product.thumbUrl.ifBlank { product.pendingImagePath }
    var imageModel by remember(product.id, product.thumbUrl, product.imageUrl) {
        mutableStateOf(thumb)
    }
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
            .background(colors.surface2),
        contentAlignment = Alignment.Center
    ) {
        if (imageModel.isBlank()) {
            Icon(
                imageVector = categoryIcon(category?.icon ?: com.hydro.salimvand.data.CategoryIcon.ALL),
                contentDescription = null,
                tint = colors.brand500,
                modifier = Modifier.size(24.dp)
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
                    // thumb روی سرور نبود (تصویر قدیمی بدون small.webp) → تصویر کامل
                    if (imageModel != product.imageUrl && product.imageUrl.isNotBlank()) {
                        imageModel = product.imageUrl
                    }
                }
            )
        }
    }
}

/** کارت آمار کل انبار — از GET /inventory/summary */
@Composable
private fun InventorySummaryCard(
    summary: InventorySummary,
    onBarcodeScan: () -> Unit,
    onVoiceSearch: () -> Unit,
    onNewProduct: () -> Unit
) {
    val colors = LocalAppColors.current
    // کارت Hero سرمه‌ای برند — سبک تصاویر مرجع؛ در هر دو پوسته ثابت است تا
    // هویت رنگی اپ (سرمه‌ای سلیم‌وند) روی صفحهٔ اصلی دیده شود.
    val heroGradient = listOf(colors.brand800, colors.brand900, colors.brand950)
    val shape = RoundedCornerShape(26.dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = colors.brand900,
        contentColor = Color.White,
        shadowElevation = 8.dp,
        tonalElevation = 0.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(heroGradient))
        ) {
            // این انیمیشن فقط زمانی compose می‌شود که کارت آمار در viewport باشد؛
            // بنابراین به لیست محصول‌ها یا اسکرول آن invalidation نمی‌دهد.
            SummaryWaveBackground(modifier = Modifier.matchParentSize())
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "نمای کلی انبار",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "موجودی و ارزش کالاها",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.62f)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                // عدد بزرگ Hero — «موجودی کل» با واحد، مثل عدد حساب تصویر مرجع
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = summary.totalQuantity.num(),
                        style = MaterialTheme.typography.titleLarge,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = "قطعه موجودی",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.padding(bottom = 5.dp)
                    )
                }
                Spacer(modifier = Modifier.height(9.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HeroPill(text = "${summary.itemCount.num()} قلم کالا", tint = colors.brand200)
                    if (summary.lowStockCount > 0) {
                        HeroPill(text = "${summary.lowStockCount.num()} کمبود", tint = colors.warn)
                    }
                    if (summary.outOfStockCount > 0) {
                        HeroPill(text = "${summary.outOfStockCount.num()} ناموجود", tint = colors.danger)
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                // اکشن‌های سریع داخل کارت — مثل ردیف Send/Request/Payment تصویر مرجع
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionTile(
                        icon = Icons.Outlined.QrCodeScanner,
                        label = "اسکن بارکد",
                        onClick = onBarcodeScan,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        icon = Icons.Outlined.Mic,
                        label = "جست‌وجوی صوتی",
                        onClick = onVoiceSearch,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        icon = Icons.Outlined.Add,
                        label = "محصول جدید",
                        onClick = onNewProduct,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.14f))
                )
                Spacer(modifier = Modifier.height(11.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryStat(
                        label = "اقلام",
                        value = summary.itemCount.num(),
                        valueColor = Color.White,
                        onHero = true,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryStat(
                        label = "موجودی کل",
                        value = summary.totalQuantity.num(),
                        valueColor = Color.White.copy(alpha = 0.85f),
                        onHero = true,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryStat(
                        label = "کمبود",
                        value = summary.lowStockCount.num(),
                        valueColor = if (summary.lowStockCount > 0) colors.warn else Color.White.copy(alpha = 0.85f),
                        onHero = true,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryStat(
                        label = "ناموجود",
                        value = summary.outOfStockCount.num(),
                        valueColor = if (summary.outOfStockCount > 0) colors.danger else Color.White.copy(alpha = 0.85f),
                        onHero = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryAmount(
                        label = "ارزش خرید",
                        value = "${summary.purchaseValue.moneyRial()} تومان",
                        valueColor = Color.White,
                        onHero = true,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryAmount(
                        label = "ارزش فروش",
                        value = "${summary.saleValue.moneyRial()} تومان",
                        valueColor = colors.brand200,
                        onHero = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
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
                    text = "محاسبه از کش محلی — برای پایان شیفت",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
            }
            InfoPill(text = "${report.invoiceCount} فاکتور")
        }
        if (report.invoiceCount == 0) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "امروز هنوز فاکتوری ثبت نشده است.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.text3
            )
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
        ReportRow(label = "دریافتی امروز", value = report.paidTotal, color = colors.brand600)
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

/** مقدارهای مالی کارت خلاصه، با پس‌زمینهٔ نیمه‌شفاف برای خوانایی روی موج. */
@Composable
private fun SummaryAmount(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
    /** true = روی کارت Hero سرمه‌ای رندر می‌شود (سطح/حاشیه/متن سفید نیم‌شفاف) */
    onHero: Boolean = false
) {
    val colors = LocalAppColors.current
    val amountShape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(amountShape)
            .background(
                when {
                    onHero -> Color.White.copy(alpha = 0.10f)
                    colors.isDark -> colors.brand950.copy(alpha = 0.72f)
                    else -> colors.surface.copy(alpha = 0.74f)
                }
            )
            .border(
                1.dp,
                when {
                    onHero -> Color.White.copy(alpha = 0.20f)
                    colors.isDark -> colors.brand500.copy(alpha = 0.34f)
                    else -> colors.brand100
                },
                amountShape
            )
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = when {
                onHero -> Color.White.copy(alpha = 0.62f)
                colors.isDark -> colors.text2
                else -> colors.text3
            }
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** سه موج آرام با طیف آبی؛ فقط خود Canvas در هر فریم redraw می‌شود. */
@Composable
private fun SummaryWaveBackground(modifier: Modifier = Modifier) {
    val colors = LocalAppColors.current
    val transition = rememberInfiniteTransition(label = "inventorySummaryWave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6_400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inventoryWavePhase"
    )
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        drawSummaryWave(
            baseline = height * 0.56f,
            amplitude = height * 0.075f,
            wavelength = width * 0.88f,
            phase = phase,
            // کارت Hero در هر دو پوسته سرمه‌ای است؛ آلفاها مستقل از تم ثابت‌اند
            color = colors.brand300.copy(alpha = 0.24f)
        )
        drawSummaryWave(
            baseline = height * 0.69f,
            amplitude = height * 0.065f,
            wavelength = width * 0.70f,
            phase = phase + 0.35f,
            color = colors.brand500.copy(alpha = 0.20f)
        )
        drawSummaryWave(
            baseline = height * 0.82f,
            amplitude = height * 0.05f,
            wavelength = width * 0.54f,
            phase = phase + 0.7f,
            color = colors.brand700.copy(alpha = 0.24f)
        )
    }
}

private fun DrawScope.drawSummaryWave(
    baseline: Float,
    amplitude: Float,
    wavelength: Float,
    phase: Float,
    color: Color
) {
    val wrappedPhase = phase % 1f
    val startX = -wavelength + (wrappedPhase * wavelength)
    val path = Path().apply {
        moveTo(startX, baseline)
        var x = startX
        while (x < size.width + wavelength) {
            quadraticBezierTo(
                x + wavelength * 0.25f,
                baseline - amplitude,
                x + wavelength * 0.5f,
                baseline
            )
            quadraticBezierTo(
                x + wavelength * 0.75f,
                baseline + amplitude,
                x + wavelength,
                baseline
            )
            x += wavelength
        }
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }
    drawPath(path = path, color = color)
}

@Composable
private fun SummaryStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = LocalAppColors.current.text,
    /** true = روی کارت Hero سرمه‌ای؛ متن برچسب سفید نیم‌شفاف */
    onHero: Boolean = false
) {
    val colors = LocalAppColors.current
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = valueColor)
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = when {
                onHero -> Color.White.copy(alpha = 0.62f)
                colors.isDark -> colors.text2
                else -> colors.text3
            }
        )
    }
}
