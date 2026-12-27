package com.hydro.salimvand.ui.sheets
import com.hydro.salimvand.ui.icons.DropIcons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.data.ShelfSyncReport
import com.hydro.salimvand.data.ShelfTargets
import com.hydro.salimvand.data.StockMode
import com.hydro.salimvand.data.StockReason
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.state.ToastKind
import com.hydro.salimvand.ui.components.AppButton
import com.hydro.salimvand.ui.components.AppButtonVariant
import com.hydro.salimvand.ui.components.AppCard
import com.hydro.salimvand.ui.components.AppFilterChip
import com.hydro.salimvand.ui.components.AppSearchField
import com.hydro.salimvand.ui.components.AppSegmented
import com.hydro.salimvand.ui.components.AppTextField
import com.hydro.salimvand.ui.components.InfoPill
import com.hydro.salimvand.ui.components.QuantityStepper
import com.hydro.salimvand.ui.components.SheetHeader
import com.hydro.salimvand.ui.components.SquareIconButton
import com.hydro.salimvand.ui.components.webEnter
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion
import com.hydro.salimvand.util.fa
import com.hydro.salimvand.util.normalizeDigits
import com.hydro.salimvand.util.num

/** شیت افزایش / کاهش / انتقال موجودی */
@Composable
fun StockSheetContent(
    state: AppState,
    productId: String,
    initialMode: StockMode
) {
    val product = state.productById(productId) ?: return
    val colors = LocalAppColors.current

    var mode by remember(productId) { mutableStateOf(initialMode) }
    var quantity by remember(productId) { mutableStateOf(1) }
    // جهت اصلاح (دلتا می‌تواند مثبت یا منفی باشد — قرارداد 5d71ef4 §۶)
    var adjustIncrease by remember(productId) { mutableStateOf(false) }
    var reason by remember(productId) { mutableStateOf(StockReason.SUPPLIER) }
    var note by remember(productId) { mutableStateOf("") }
    // انتقال با قفسهٔ فعلی شروع می‌شود، نه اولین مقصد دیگر؛ کاربر وضعیت واقعی کالا را
    // می‌بیند و باید آگاهانه مقصد جدید انتخاب کند. مقدار می‌تواند code/نام/id باشد.
    // (سبد خودش مقصد نیست؛ فقط زیرِ قفسه انتخاب می‌شود.)
    val currentShelfCode = state.shelves.firstOrNull { shelf ->
        !shelf.isBasket &&
            (shelf.code == product.shelf || shelf.id == product.shelf || shelf.name == product.shelf)
    }?.code ?: product.shelf
    var destination by remember(productId, currentShelfCode) { mutableStateOf(currentShelfCode) }
    // شناسهٔ سبد فعلیِ کالا؛ در کش‌های قدیمی فقط برچسب هست و از روی فهرست مکان‌ها پیدا می‌شود
    val currentBasketId = product.basketId.ifBlank {
        if (product.basket.isBlank()) {
            ""
        } else {
            state.shelves.firstOrNull { shelf ->
                shelf.isBasket &&
                    (shelf.name == product.basket || shelf.code == product.basket ||
                        ShelfTargets.shortLabel(shelf) == product.basket)
            }?.id.orEmpty()
        }
    }
    var destinationBasketId by remember(productId) { mutableStateOf(currentBasketId) }
    // جلوگیری از ثبت تکراری با لمس سریع و دوباره (همان operationId حفظ می‌شود)
    var submitting by remember(productId) { mutableStateOf(false) }

    val destinationShelf = ShelfTargets.resolve(state.shelves, destination)
    val destinationBaskets = ShelfTargets.basketsOf(state.shelves, destinationShelf?.id)
    // با عوض شدن قفسهٔ مقصد، سبدِ متعلق به قفسهٔ قبل کنار گذاشته می‌شود
    LaunchedEffect(destination) {
        if (destinationBasketId.isNotBlank() && destinationBaskets.none { it.id == destinationBasketId }) {
            destinationBasketId = ""
        }
    }

    val delta = when (mode) {
        StockMode.RECEIVE -> quantity
        StockMode.ADJUST -> if (adjustIncrease) quantity else -quantity
        StockMode.TRANSFER -> 0
    }
    val newStock = (product.stock + delta).coerceAtLeast(0)

    Column {
        SheetHeader(
            title = "تغییر موجودی",
            subtitle = product.name,
            onClose = { state.closeSheet() },
            icon = DropIcons.Swap
        )

        Spacer(modifier = Modifier.height(14.dp))

        AppSegmented(
            items = StockMode.values().map { it to it.label },
            selected = mode,
            onSelect = { mode = it },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "نوع عملیات",
                style = MaterialTheme.typography.labelMedium,
                color = colors.text2
            )
            Spacer(modifier = Modifier.width(8.dp))
            InfoPill(text = mode.operationType, tint = colors.text2, background = colors.surface3)
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (mode == StockMode.TRANSFER) {
            ShelfDestinationPicker(
                state = state,
                productId = productId,
                currentShelf = currentShelfCode,
                destination = destination,
                onSelect = { destination = it }
            )
            BasketDestinationPicker(
                baskets = destinationBaskets,
                selectedBasketId = destinationBasketId,
                onSelect = { destinationBasketId = it }
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "تعداد",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.text2,
                    modifier = Modifier.weight(1f)
                )
                QuantityStepper(
                    value = quantity,
                    onValueChange = { quantity = it },
                    min = 1,
                    max = 999
                )
            }

            // جهت اصلاح فقط در حالت ADJUST (دلتای مثبت یا منفی)
            if (mode == StockMode.ADJUST) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        AppFilterChip(
                            text = "افزایش موجودی",
                            selected = adjustIncrease,
                            onClick = { adjustIncrease = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        AppFilterChip(
                            text = "کاهش موجودی",
                            selected = !adjustIncrease,
                            onClick = { adjustIncrease = false },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "علت تغییر (الزامی)",
                style = MaterialTheme.typography.labelMedium,
                color = colors.text2
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StockReason.values().toList().chunked(2).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        row.forEach { item ->
                            Box(modifier = Modifier.weight(1f)) {
                                AppFilterChip(
                                    text = item.label,
                                    selected = reason == item,
                                    onClick = { reason = item },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        AppTextField(
            value = note,
            onValueChange = { note = it },
            label = "توضیحات",
            placeholder = "اختیاری",
            maxLines = 3
        )

        Spacer(modifier = Modifier.height(14.dp))

        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .webEnter(
                    entranceKey = "stock:${productId}:summary",
                    durationMillis = Motion.SlideMillis,
                    fromX = Motion.SlideOffset.dp
                ),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(Dimens.RadiusControl),
            containerColor = colors.surface2,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                    Text(
                        text = "موجودی فعلی",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.text3
                    )
                    Text(
                        text = "${product.stock.num()} ${product.unit}",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text2
                    )
                }
                Text(
                    text = "→",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text3
                )
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(
                        text = "بعد از ثبت",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.text3
                    )
                    Text(
                        text = "${newStock.num()} ${product.unit}",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (delta >= 0) colors.ok else colors.warn
                    )
                }
            }
            if (mode == StockMode.TRANSFER) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "قفسه: ${product.shelf.fa()} → ${destination.fa()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
                // فقط وقتی سبدی در کار است نشان داده می‌شود تا فهرست‌های بدون سبد شلوغ نشوند
                if (destinationBaskets.isNotEmpty() || product.basket.isNotBlank() || destinationBasketId.isNotBlank()) {
                    val currentBasketLabel = product.basket.ifBlank { "بدون سبد" }
                    val targetBasketLabel = state.shelves
                        .firstOrNull { it.id == destinationBasketId }
                        ?.let { ShelfTargets.shortLabel(it) }
                        ?: "بدون سبد"
                    Text(
                        text = "سبد: ${currentBasketLabel.fa()} → ${targetBasketLabel.fa()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.text3
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppButton(
                text = "انصراف",
                onClick = { state.closeSheet() },
                variant = AppButtonVariant.Outline,
                modifier = Modifier.weight(1f)
            )
            AppButton(
                text = if (submitting) {
                    "در حال ثبت…"
                } else {
                    when (mode) {
                        StockMode.RECEIVE -> "ثبت دریافت"
                        StockMode.ADJUST -> "ثبت اصلاح"
                        StockMode.TRANSFER -> "ثبت انتقال"
                    }
                },
                onClick = {
                    if (submitting) return@AppButton
                    if (mode == StockMode.TRANSFER &&
                        destination == currentShelfCode &&
                        destinationBasketId == currentBasketId
                    ) {
                        state.showToast("برای انتقال، یک قفسه یا سبدِ مقصد متفاوت انتخاب کنید.", ToastKind.Error)
                        return@AppButton
                    }
                    submitting = true
                    val ok = state.submitStockChange(
                        productId = productId,
                        mode = mode,
                        quantity = quantity,
                        reason = reason,
                        note = note,
                        destination = destination,
                        adjustIncrease = adjustIncrease,
                        destinationBasketId = destinationBasketId
                    )
                    if (ok) {
                        state.closeSheet()
                    } else {
                        submitting = false
                    }
                },
                enabled = !submitting && (
                    mode != StockMode.TRANSFER ||
                        destination != currentShelfCode ||
                        destinationBasketId != currentBasketId
                    ),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * انتخاب سبدِ مقصد زیرِ قفسهٔ انتخابی (درخت سه‌سطحی: انبار › قفسه › سبد).
 *
 * سرور فقط سبدِ متعلق به قفسهٔ مقصد را می‌پذیرد («سبد انتخاب‌شده متعلق به این
 * قفسه نیست»)، پس فهرست همیشه از روی قفسهٔ مقصد ساخته می‌شود. «بدون سبد» یعنی
 * کالا روی خودِ قفسه است. اگر قفسه‌ای سبد نداشته باشد یا سرور قدیمی باشد،
 * این بخش نمایش داده نمی‌شود.
 */
@Composable
private fun BasketDestinationPicker(
    baskets: List<com.hydro.salimvand.data.Shelf>,
    selectedBasketId: String,
    onSelect: (String) -> Unit
) {
    if (baskets.isEmpty()) return
    val colors = LocalAppColors.current

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "سبد مقصد (اختیاری)",
            style = MaterialTheme.typography.labelMedium,
            color = colors.text2,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "${baskets.size.num()} سبد برای این قفسه",
            style = MaterialTheme.typography.labelSmall,
            color = colors.text3
        )
    }
    Spacer(modifier = Modifier.height(8.dp))
    AppFilterChip(
        text = "بدون سبد (روی قفسه)",
        selected = selectedBasketId.isBlank(),
        onClick = { onSelect("") },
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(6.dp))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 160.dp)
            .verticalScroll(rememberScrollState())
    ) {
        baskets.chunked(4).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                row.forEach { basket ->
                    Box(modifier = Modifier.weight(1f)) {
                        AppFilterChip(
                            text = ShelfTargets.shortLabel(basket),
                            selected = selectedBasketId == basket.id,
                            onClick = { onSelect(basket.id) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                repeat(4 - row.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
    Spacer(modifier = Modifier.height(6.dp))
}

/**
 * انتخاب قفسهٔ مقصد برای انتقال.
 *
 * انبار واقعی فروشگاه صدها قفسه دارد (مثلاً ۲۰ قفسه × ۷ ردیف)، پس فهرست سادهٔ
 * chip جواب نمی‌دهد: اینجا جست‌وجو + گروه‌بندی زیر انبار + دکمهٔ به‌روزرسانی هست.
 * فهرست از GET /locations می‌آید و اگر خالی باشد دلیلش با دکمهٔ تلاش دوباره
 * گفته می‌شود (نقش seller اجازهٔ دیدن این فهرست را ندارد).
 * سبدها در همین فهرست هستند اما مقصدِ مستقل نیستند؛ انتخاب سبد با
 * [BasketDestinationPicker] زیرِ قفسهٔ مقصد انجام می‌شود.
 */
@Composable
private fun ShelfDestinationPicker(
    state: AppState,
    productId: String,
    currentShelf: String,
    destination: String,
    onSelect: (String) -> Unit
) {
    val colors = LocalAppColors.current
    var query by remember { mutableStateOf("") }

    // اگر فهرست مکان‌ها در کش نیست، همان لحظه از سرور بگیر (بدون نیاز به اقدام
    // کاربر)؛ برای نقش‌هایی که دسترسی ندارند پیام ۴۰۳ نشان داده می‌شود.
    LaunchedEffect(Unit) {
        if (!state.shelvesFromServer && !state.shelvesRefreshing) {
            state.refreshShelves(silent = true)
        }
    }

    // انبار خودش مقصد انتقال نیست؛ بقیهٔ انواع مکان (قفسه/راهرو/طبقه/جعبه) مقصدند.
    // هیچ سقف/فیلتر دیگری اعمال نمی‌شود تا فهرست با فرم ایجاد محصول یکی باشد.
    val locations = com.hydro.salimvand.data.LocationOrder.sortFlat(state.shelves)
        .filter { it.isTransferTarget }
    val warehouseNames = state.shelves
        .filter { it.isWarehouse }
        .associate { it.id to it.name.ifBlank { it.code } }

    val needle = query.trim()
    val matches = if (needle.isBlank()) {
        locations
    } else {
        // ارقام فارسی/لاتین یکسان دیده شوند: کاربر «۳» می‌نویسد، کد سرور «3.3» است
        val q = needle.normalizeDigits()
        locations.filter { shelf ->
            shelf.code.normalizeDigits().contains(q, ignoreCase = true) ||
                shelf.name.normalizeDigits().contains(q, ignoreCase = true)
        }
    }
    // قفسه‌ها اول؛ بعد راهرو/طبقه/جعبه و سایر انواع
    val orderedTypes = matches.map { it.type.lowercase() }.distinct()
        .sortedBy { if (it == "shelf" || it.isBlank()) 0 else 1 }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "مقصد انتقال",
            style = MaterialTheme.typography.labelMedium,
            color = colors.text2,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = if (state.shelvesFromServer) "${matches.size.num()} مکان"
            else "فهرست سرور دریافت نشده",
            style = MaterialTheme.typography.labelSmall,
            color = if (state.shelvesFromServer) colors.text3 else colors.danger
        )
    }
    Spacer(modifier = Modifier.height(8.dp))

    if (!state.shelvesFromServer || locations.isEmpty()) {
        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .webEnter(
                    entranceKey = "stock:${productId}:shelf-destination",
                    durationMillis = Motion.SlideMillis,
                    fromX = Motion.SlideOffset.dp
                ),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(Dimens.RadiusControl)
        ) {
            Text(
                text = state.shelvesError
                    ?: "فهرست مکان‌های سرور دریافت نشده است. قفسه‌ها باید در سرور ساخته شوند تا انتقال ممکن شود.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.text2
            )
            state.shelvesReport?.let { report ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = report.summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            AppButton(
                text = if (state.shelvesRefreshing) "در حال دریافت…" else "به‌روزرسانی فهرست",
                onClick = { state.refreshShelves() },
                icon = DropIcons.Refresh,
                enabled = !state.shelvesRefreshing,
                variant = AppButtonVariant.Soft,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
    } else {
        AppSearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = "جست‌وجوی مکان (مثلاً ۳ یا ۱۲.۵)…",
            leadingIcon = DropIcons.Search,
            trailing = {
                SquareIconButton(
                    icon = DropIcons.Refresh,
                    onClick = { state.refreshShelves() },
                    contentDescription = "به‌روزرسانی فهرست مکان‌ها",
                    size = 34.dp,
                    iconSize = 17.dp,
                    tint = colors.softFg,
                    background = colors.surface3,
                    enabled = !state.shelvesRefreshing
                )
            }
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (matches.isEmpty()) {
            Text(
                text = "مکانی با این جست‌وجو پیدا نشد.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.text3
            )
        } else {
            // همهٔ مکان‌ها رسم می‌شوند (فروشگاه صدها قفسه دارد)؛ به‌جای حذف، ناحیه
            // ارتفاع محدود و اسکرول‌دار می‌شود تا فهرست ناقص دیده نشود.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
            ) {
            orderedTypes.forEach { type ->
                val rows = matches.filter { it.type.lowercase() == type }
                Text(
                    text = ShelfSyncReport.typeLabelOf(type),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3,
                    modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)
                )
                // در انبارهای چندگانه، زیر هر نوع، مکان‌ها زیر نام انبارِ والد گروه می‌شوند
                rows.groupBy { warehouseNames[it.parentId].orEmpty() }.forEach { (warehouse, group) ->
                    if (warehouse.isNotBlank()) {
                        Text(
                            text = warehouse,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.text3,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                    group.chunked(4).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row.forEach { shelf ->
                                Box(modifier = Modifier.weight(1f)) {
                                    AppFilterChip(
                                        text = ShelfTargets.shortLabel(shelf),
                                        // تا وقتی قفسهٔ فعلی مشخص نیست چیزی «انتخاب‌شده» نشان داده نمی‌شود
                                        selected = destination.isNotBlank() && ShelfTargets.matches(shelf, destination),
                                        onClick = { onSelect(locationValue(shelf)) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            // پرکردن جای خالی ردیف آخر تا چیدمان ۴تایی به‌هم نریزد
                            repeat(4 - row.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }
            }
            state.shelvesReport?.let { report ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = report.summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        // شفافیت شمارش: انبارها مقصد انتقال نیستند، پس فهرست کمی کوچک‌تر از
        // فهرست فرم ایجاد محصول است.
        val warehouseCount = state.shelves.count { it.isWarehouse }
        if (warehouseCount > 0) {
            Text(
                text = "${warehouseCount.num()} انبار در این فهرست نیست؛ انتقال به انبار انجام نمی‌شود.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3
            )
        }
    }

    Text(
        text = "مکان فعلی: ${currentShelf.fa().ifBlank { "—" }} — برای انتقال، مقصد دیگری انتخاب کنید.",
        style = MaterialTheme.typography.labelSmall,
        color = colors.text3
    )
}

/**
 * مقداری که برای انتقال فرستاده می‌شود: کد مکان، و اگر نبود شناسهٔ آن.
 * سرور در نهایت شناسهٔ مکان را لازم دارد و در AppState به UUID تبدیل می‌شود.
 */
private fun locationValue(shelf: com.hydro.salimvand.data.Shelf): String =
    shelf.key.ifBlank { shelf.id }
