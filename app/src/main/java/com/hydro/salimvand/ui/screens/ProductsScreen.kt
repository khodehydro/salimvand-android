package com.hydro.salimvand.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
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
import com.hydro.salimvand.ui.theme.Zeynx
import com.hydro.salimvand.ui.components.ViewAllPill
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

    var moneyHidden by rememberSaveable { mutableStateOf(false) }
    val categoryCounts = remember(state.products) {
        state.products.groupingBy { it.categoryId }.eachCount()
    }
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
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
                // ============ کارت لایم موجودی + برآمدگی زیر آن (عین تصویر مرجع) ============
                effectiveSummary.let { summary ->
                    item(key = "hero") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // پوستهٔ لایمِ اصلی یک شکل واحدِ کاستوم است (Canvas + Path):
                            // از زیر هدر شروع می‌شود، کارت روشن داخلش می‌نشیند و
                            // فلاشرِ وسطِ پایینش جزو همین پوسته است و با منحنی‌های
                            // Bézier نرم از پایینِ پوسته وارد بخش تیره می‌شود.
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Canvas(modifier = Modifier.matchParentSize()) {
                                    val w = size.width
                                    val tabDepthPx = 15.dp.toPx()
                                    val sheetBottomY = size.height - tabDepthPx
                                    val cx = w / 2f
                                    val tabHalf = 23.dp.toPx()
                                    val shoulder = 26.dp.toPx()
                                    val path = Path().apply {
                                        moveTo(0f, 0f)
                                        lineTo(w, 0f)
                                        lineTo(w, sheetBottomY)
                                        lineTo(cx + tabHalf + shoulder, sheetBottomY)
                                        // شانهٔ راست فلاشر: منحنی نرم از لبهٔ پایین پوسته
                                        cubicTo(
                                            x1 = cx + tabHalf + shoulder * 0.9f, y1 = sheetBottomY,
                                            x2 = cx + tabHalf, y2 = sheetBottomY + tabDepthPx * 0.55f,
                                            x3 = cx + tabHalf, y3 = sheetBottomY + tabDepthPx * 0.55f
                                        )
                                        // کف گرد فلاشر
                                        cubicTo(
                                            x1 = cx + tabHalf, y1 = sheetBottomY + tabDepthPx,
                                            x2 = cx - tabHalf, y2 = sheetBottomY + tabDepthPx,
                                            x3 = cx - tabHalf, y3 = sheetBottomY + tabDepthPx * 0.55f
                                        )
                                        // شانهٔ چپ فلاشر
                                        cubicTo(
                                            x1 = cx - tabHalf, y1 = sheetBottomY + tabDepthPx * 0.55f,
                                            x2 = cx - tabHalf - shoulder * 0.9f, y2 = sheetBottomY,
                                            x3 = cx - tabHalf - shoulder, y3 = sheetBottomY
                                        )
                                        lineTo(0f, sheetBottomY)
                                        close()
                                    }
                                    drawPath(
                                        path,
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                Zeynx.LimeHeroBottom,
                                                Zeynx.LimeHeroDeep
                                            ),
                                            startY = 0f,
                                            endY = sheetBottomY
                                        )
                                    )
                                }
                                Column(
                                    modifier = Modifier.padding(
                                        start = 18.dp,
                                        end = 18.dp,
                                        top = 8.dp,
                                        // ۱۴ نوار لایم زیر کارت + ۱۵ فضای فلاشرِ پوسته
                                        bottom = 29.dp
                                    )
                                ) {
                                    InventorySummaryCard(
                                        summary = summary,
                                        moneyHidden = moneyHidden,
                                        onToggleHidden = { moneyHidden = !moneyHidden },
                                        onBarcodeScan = { state.openSheet(AppSheetState.Barcode) },
                                        onVoiceSearch = { toggleVoiceSearch() },
                                        onNewProduct = { state.tab = AppTab.CREATE },
                                        onNewInvoice = { state.tab = AppTab.INVOICE },
                                        onRefresh = { state.refreshProducts() }
                                    )
                                }
                                // شورون وسط فلاشرِ پوستهٔ اصلی
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = Zeynx.OnLimeMuted,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 2.dp)
                                        .size(13.dp)
                                )
                            }
                        }
                    }

                    // نوار آمار تیره زیر کارت — اقلام/موجودی/کمبود/ناموجود و ارزش خرید و فروش
                    item(key = "summary-strip") {
                        Box(modifier = Modifier.padding(horizontal = Dimens.ScreenPadding)) {
                            SummaryStatsStrip(summary = summary, moneyHidden = moneyHidden)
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
                }

                // ============ جست‌وجو روی بدنهٔ تیره ============
                item(key = "search") {
                    Column(modifier = Modifier.padding(horizontal = Dimens.ScreenPadding)) {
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
                                        tint = if (voiceListening) Color.White else Zeynx.LimeCard,
                                        background = if (voiceListening) colors.danger else Zeynx.Black
                                    )
                                }
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                            SquareIconButton(
                                icon = Icons.Outlined.CameraAlt,
                                onClick = { state.openSheet(AppSheetState.Barcode) },
                                contentDescription = "جست‌وجو با بارکد",
                                size = 47.dp,
                                iconSize = 20.dp,
                                tint = Zeynx.LimeCard,
                                background = Zeynx.Black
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

                // ============ دسته‌بندی‌ها (معادل Favourite Contacts تصویر) ============
                item(key = "categories-header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.ScreenPadding)
                            .padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "دسته‌بندی‌ها",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.text
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        ViewAllPill(text = "همهٔ دسته‌ها", onClick = { categoryId = "all" })
                    }
                }

                item(key = "categories") {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = Dimens.ScreenPadding, vertical = 2.dp)
                    ) {
                        // کارت خط‌چین «همه» — معادل دکمهٔ + تصویر مرجع
                        item(key = "category-all") {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .dashedRoundedBorder(Color.White.copy(alpha = 0.45f))
                                    .bouncyClick(scale = 0.94f, onClick = { categoryId = "all" }),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = "همهٔ دسته‌ها",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        items(categoriesSnapshot, key = { it.id }) { category ->
                            CategoryContactCard(
                                category = category,
                                count = categoryCounts[category.id] ?: 0,
                                selected = categoryId == category.id,
                                onClick = { categoryId = category.id }
                            )
                        }
                    }
                }

                // گزارش فروش امروز (کش محلی؛ برای پایان شیفت)
                if (state.authState == AuthState.LOGGED_IN) {
                    item(key = "daily-report") {
                        Box(modifier = Modifier.padding(horizontal = Dimens.ScreenPadding)) {
                            DailyReportCard(state = state)
                        }
                    }
                }

                // فیلترهای موجودی/قفسه/برند/مرتب‌سازی همراه فهرست حرکت می‌کنند
                item(key = "stock-filters") {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        contentPadding = PaddingValues(horizontal = Dimens.ScreenPadding, vertical = 4.dp)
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
                    item(key = "shelf-grid") {
                        Box(modifier = Modifier.padding(horizontal = Dimens.ScreenPadding)) {
                            ShelfFilterGrid(
                                shelves = state.shelves.filter { it.isTransferTarget }.map { it.code },
                                selected = shelfFilter,
                                onSelect = { shelfFilter = it },
                                onClear = { shelfFilter = "all" }
                            )
                        }
                    }
                }

                if (brandFilterVisible && state.brands.isNotEmpty()) {
                    item(key = "brand-grid") {
                        Box(modifier = Modifier.padding(horizontal = Dimens.ScreenPadding)) {
                            ShelfFilterGrid(
                                shelves = state.brands.map { it.name },
                                selected = brandFilter,
                                onSelect = { brandFilter = it },
                                onClear = { brandFilter = "all" }
                            )
                        }
                    }
                }

                // جست‌وجوی آنلاین در جریان است (نتیجهٔ سرور هنوز برای این عبارت نیامده)
                if (q.isNotEmpty() && state.mobileSearchLoading) {
                    item(key = "mobile-search-loading") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Dimens.ScreenPadding)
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
                                    style = MaterialTheme.typography.titleMedium,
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
                                        if (q.isNotEmpty()) {
                                            append(" • ")
                                            append(if (serverActive) "نتایج سرور" else "از کش محلی")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.text3
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            ViewAllPill(
                                text = "حذف فیلترها",
                                onClick = {
                                    categoryId = "all"
                                    stockFilter = StockFilter.ALL
                                    shelfFilter = "all"
                                    shelfFilterVisible = false
                                    brandFilter = "all"
                                    brandFilterVisible = false
                                    sort = ProductSort.NAME
                                    voiceQuery = null
                                    query = ""
                                }
                            )
                            Spacer(modifier = Modifier.width(7.dp))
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
                    item(key = "empty") {
                        Box(modifier = Modifier.padding(horizontal = Dimens.ScreenPadding)) {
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
                    }
                } else {
                    itemsIndexed(
                        items = filtered,
                        key = { _, product -> product.id },
                        contentType = { _, _ -> "product-row" }
                    ) { index, product ->
                        Column(modifier = Modifier.fillMaxWidth()) {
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

                // صفحه‌بندی نتایج آنلاین: رسیدن به انتهای فهرست، صفحهٔ بعد را می‌گیرد.
                if (serverActive && filtered.isNotEmpty() &&
                    state.mobileSearchPage < state.mobileSearchTotalPages
                ) {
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

/**
 * حاشیهٔ خط‌چین (برای کارت «+» ابتدای دسته‌ها — معادل تصویر مرجع).
 */
private fun Modifier.dashedRoundedBorder(
    color: Color,
    corner: androidx.compose.ui.unit.Dp = 16.dp
): Modifier = drawBehind {
    drawRoundRect(
        color = color,
        style = Stroke(
            width = 1.2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
        ),
        cornerRadius = CornerRadius(corner.toPx())
    )
}

/**
 * کارت دسته در ردیف دسته‌بندی‌ها — معادل کارت مخاطب در تصویر مرجع:
 * آواتار دایره‌ای با آیکون دسته، نام سفید و تعداد کالا زیر آن روی کارت تیره.
 */
@Composable
private fun CategoryContactCard(
    category: Category,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalAppColors.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(colors.surface)
            .border(
                if (selected) 1.5.dp else 1.dp,
                if (selected) Zeynx.LimeCard else colors.border,
                shape
            )
            .bouncyClick(scale = 0.94f, onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(colors.surface3),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = categoryIcon(category.icon),
                contentDescription = null,
                tint = Zeynx.LimeCard,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(
                text = category.name,
                style = MaterialTheme.typography.labelLarge,
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${count.num()} کالا",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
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

/**
 * ردیف کالا روی بدنهٔ تیره — هم‌سبک ردیف‌های تراکنش در تصویر مرجع:
 * کاشی آیکون تیره، نام سفید، کد و مشخصات کدر زیر آن، قیمت سفید و موجودی در انتها.
 * ردیف‌ها کارت جدا ندارند؛ فقط بینشان خط جداکنندهٔ کم‌رنگ است.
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
    val fraction = if (product.minStock <= 0) {
        1f
    } else {
        (product.stock.toFloat() / (product.minStock * 3f)).coerceIn(0f, 1f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = Dimens.ScreenPadding,
                vertical = 10.dp
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
                        InfoPill(text = "جدید", tint = colors.brand300, background = colors.infoSoft)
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
                        val basketText = if (product.basket.startsWith("سبد")) {
                            product.basket
                        } else {
                            "سبد ${product.basket}"
                        }
                        InfoPill(
                            text = basketText.fa(),
                            icon = Icons.Outlined.ShoppingBasket,
                            tint = colors.brand300,
                            background = colors.infoSoft,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }
                if (product.priceUpdatedAtJalali.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    InfoPill(
                        text = "قیمت از ${product.priceUpdatedAtJalali}",
                        tint = colors.brand300,
                        background = colors.infoSoft
                    )
                }
                Spacer(modifier = Modifier.height(7.dp))
                StockProgress(fraction = fraction, level = level)
            }
            Spacer(modifier = Modifier.width(8.dp))
            // ستون مبلغ و موجودی در انتهای ردیف — عین جای مبلغ و ساعت در ردیف تراکنش تصویر
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = buildAnnotatedString {
                        append(product.sellPrice.moneyRial())
                        withStyle(
                            SpanStyle(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Normal,
                                color = colors.text3
                            )
                        ) {
                            append(" تومان")
                        }
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text,
                    maxLines = 1,
                    softWrap = false
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = product.stock.num(),
                        style = MaterialTheme.typography.labelLarge,
                        color = stockColor
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = product.unit,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.text3
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SquareIconButton(
                        icon = Icons.Outlined.Add,
                        onClick = onReceive,
                        contentDescription = "افزایش موجودی",
                        size = 32.dp,
                        tint = Zeynx.LimeCard,
                        background = colors.surface3,
                        usePressAnimation = false
                    )
                    SquareIconButton(
                        icon = Icons.Outlined.Remove,
                        onClick = onAdjust,
                        contentDescription = "کاهش موجودی",
                        size = 32.dp,
                        tint = Zeynx.LimeCard,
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
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Zeynx.TileDark)
            .border(1.dp, colors.border, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (imageModel.isBlank() || imageFailed) {
            Icon(
                imageVector = categoryIcon(category?.icon ?: com.hydro.salimvand.data.CategoryIcon.ALL),
                contentDescription = null,
                tint = Zeynx.LimeCard,
                modifier = Modifier.size(22.dp)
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
 * کارت موجودی لایم — عین کارت Total Balance در تصویر مرجع:
 * برچسب بالا، عدد بزرگ با دکمهٔ چشم، پیل سبز درصد و چهار اکشن مشکی پایین آن.
 * عدد بزرگ «ارزش فروش موجودی» است؛ دکمهٔ چشم همهٔ مبالغ کارت و نوار آمار را پنهان می‌کند.
 */
@Composable
private fun InventorySummaryCard(
    summary: InventorySummary,
    moneyHidden: Boolean,
    onToggleHidden: () -> Unit,
    onBarcodeScan: () -> Unit,
    onVoiceSearch: () -> Unit,
    onNewProduct: () -> Unit,
    onNewInvoice: () -> Unit,
    onRefresh: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = Zeynx.LimeCard,
        contentColor = Zeynx.OnLime,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ارزش کل موجودی",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = Zeynx.OnLimeMuted
                )
                Spacer(modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .bouncyClick(scale = 0.92f, onClick = onRefresh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreHoriz,
                        contentDescription = "به‌روزرسانی موجودی",
                        tint = Zeynx.OnLime,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = buildAnnotatedString {
                        append(if (moneyHidden) "••••••••" else summary.saleValue.moneyRial())
                        if (!moneyHidden) {
                            withStyle(
                                SpanStyle(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Zeynx.OnLimeMuted
                                )
                            ) {
                                append(" تومان")
                            }
                        }
                    },
                    style = MaterialTheme.typography.displaySmall,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = Zeynx.OnLime,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(8.dp))
                // دکمهٔ چشم کنار عدد — عین تصویر مرجع: دایرهٔ لایمِ عمیق‌تر از کارت
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Zeynx.LimeDeep)
                        .bouncyClick(scale = 0.92f, onClick = onToggleHidden),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (moneyHidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (moneyHidden) "نمایش مبالغ" else "پنهان کردن مبالغ",
                        tint = Zeynx.OnLime,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                HeroPill(
                    text = "${summary.itemCount.num()} قلم کالا",
                    icon = Icons.Outlined.ArrowUpward
                )
                Spacer(modifier = Modifier.width(8.dp))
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
                    style = MaterialTheme.typography.labelSmall,
                    color = Zeynx.OnLimeMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            // چهار اکشن مشکی — عین ردیف Send/Request/Payment/Withdraw تصویر مرجع
            Row(modifier = Modifier.fillMaxWidth()) {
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
                QuickActionTile(
                    icon = Icons.Outlined.Receipt,
                    label = "فاکتور جدید",
                    onClick = onNewInvoice,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** نوار آمار تیره زیر کارت لایم — همان داده‌هایی که قبلاً داخل کارت Hero بودند. */
@Composable
private fun SummaryStatsStrip(summary: InventorySummary, moneyHidden: Boolean) {
    val colors = LocalAppColors.current
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            SummaryStat(
                label = "اقلام",
                value = summary.itemCount.num(),
                valueColor = colors.text,
                modifier = Modifier.weight(1f)
            )
            SummaryStat(
                label = "موجودی کل",
                value = summary.totalQuantity.num(),
                valueColor = colors.text,
                modifier = Modifier.weight(1f)
            )
            SummaryStat(
                label = "کمبود",
                value = summary.lowStockCount.num(),
                valueColor = if (summary.lowStockCount > 0) colors.warn else colors.text,
                modifier = Modifier.weight(1f)
            )
            SummaryStat(
                label = "ناموجود",
                value = summary.outOfStockCount.num(),
                valueColor = if (summary.outOfStockCount > 0) colors.danger else colors.text,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        AppDivider()
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SummaryAmount(
                label = "ارزش خرید",
                value = if (moneyHidden) "•••••• تومان" else "${summary.purchaseValue.moneyRial()} تومان",
                valueColor = colors.text,
                modifier = Modifier.weight(1f)
            )
            SummaryAmount(
                label = "ارزش فروش",
                value = if (moneyHidden) "•••••• تومان" else "${summary.saleValue.moneyRial()} تومان",
                valueColor = Zeynx.LimeCard,
                modifier = Modifier.weight(1f)
            )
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

/** مقدار مالی روی کارت تیرهٔ آمار. */
@Composable
private fun SummaryAmount(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    val amountShape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(amountShape)
            .background(colors.surface2)
            .border(1.dp, colors.border, amountShape)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.text3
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

@Composable
private fun SummaryStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = LocalAppColors.current.text
) {
    val colors = LocalAppColors.current
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = valueColor)
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.text3
        )
    }
}
