package com.hydro.salimvand.ui.screens
import com.hydro.salimvand.ui.icons.DropIcons

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.hydro.salimvand.data.Brand
import com.hydro.salimvand.data.CategoryIcon
import com.hydro.salimvand.data.InventoryLineDraft
import com.hydro.salimvand.data.Product
import com.hydro.salimvand.data.ProductDraft
import com.hydro.salimvand.data.ProductStatus
import com.hydro.salimvand.data.Shelf
import com.hydro.salimvand.data.ShelfTargets
import com.hydro.salimvand.state.AppSheetState
import com.hydro.salimvand.state.AppTab
import com.hydro.salimvand.state.ToastKind
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.ui.components.AppButton
import com.hydro.salimvand.ui.components.AppButtonVariant
import com.hydro.salimvand.ui.components.AppCard
import com.hydro.salimvand.ui.components.AppFilterChip
import com.hydro.salimvand.ui.components.AppSegmented
import com.hydro.salimvand.ui.components.AppTextField
import com.hydro.salimvand.ui.components.CategoryCreateDialog
import com.hydro.salimvand.ui.components.BrandSummaryCard
import com.hydro.salimvand.ui.components.QuickActionTile
import com.hydro.salimvand.ui.components.ReferenceHero
import com.hydro.salimvand.ui.components.ScreenHeading
import com.hydro.salimvand.ui.components.SyncBadge
import com.hydro.salimvand.ui.components.bouncyClick
import com.hydro.salimvand.ui.icons.categoryIcon
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.util.moneyInputFa
import com.hydro.salimvand.util.moneyRial
import com.hydro.salimvand.util.normalizeDigits
import com.hydro.salimvand.util.num
import com.hydro.salimvand.util.numInputFa
import java.security.SecureRandom

/** تب ۳: ایجاد محصول — کاتالوگ + چندین برند/قیمت/قفسه/موجودی */
@Composable
fun CreateProductScreen(state: AppState, listState: LazyListState) {
    val colors = LocalAppColors.current

    var name by rememberSaveable { mutableStateOf("") }
    var categoryId by rememberSaveable { mutableStateOf("") }
    var supplierId by rememberSaveable { mutableStateOf("") }
    var partNumber by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var imagePath by rememberSaveable { mutableStateOf("") }
    val context = androidx.compose.ui.platform.LocalContext.current
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        imagePath = if (uri == null) "" else copyPickedImageToCache(context, uri).orEmpty()
    }
    var status by rememberSaveable { mutableStateOf(ProductStatus.ACTIVE) }

    // لیست چند برند (چند قلم) — پیش‌فرض یک خط خالی
    val lineSaver = Saver<MutableList<InventoryLineDraft>, List<Map<String, String>>>(
        save = { state ->
            state.map { l ->
                mapOf(
                    "brandId" to l.brandId,
                    "brandName" to l.brandName,
                    "barcode" to l.barcode,
                    "buyPrice" to l.buyPrice,
                    "sellPrice" to l.sellPrice,
                    "stock" to l.stock,
                    "minStock" to l.minStock,
                    "shelfId" to l.shelfId,
                    "shelfLabel" to l.shelfLabel,
                    "basketId" to l.basketId,
                    "basketLabel" to l.basketLabel,
                    "supplierId" to l.supplierId
                )
            }
        },
        restore = { saved ->
            saved.map { m ->
                InventoryLineDraft(
                    brandId = m["brandId"].orEmpty(),
                    brandName = m["brandName"].orEmpty(),
                    barcode = m["barcode"].orEmpty(),
                    buyPrice = m["buyPrice"].orEmpty(),
                    sellPrice = m["sellPrice"].orEmpty(),
                    stock = m["stock"].orEmpty(),
                    minStock = m["minStock"].orEmpty().ifBlank { "۳" },
                    shelfId = m["shelfId"].orEmpty(),
                    shelfLabel = m["shelfLabel"].orEmpty(),
                    basketId = m["basketId"].orEmpty(),
                    basketLabel = m["basketLabel"].orEmpty(),
                    supplierId = m["supplierId"].orEmpty()
                )
            }.toMutableList()
        }
    )
    var lines by rememberSaveable(stateSaver = lineSaver) {
        mutableStateOf(mutableListOf(InventoryLineDraft(minStock = "۳")))
    }

    var submitted by rememberSaveable { mutableStateOf(false) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var showCategoryDialog by rememberSaveable { mutableStateOf(false) }
    // در فرم ایجاد محصول همهٔ دسته‌ها، حتی دسته‌های بدون محصول، قابل انتخاب‌اند.
    val categoryOptions = state.categories.filter { it.id != "all" }

    // پیش‌انتخاب قفسه برای همهٔ خطوطی که هنوز قفسه ندارند وقتی shelves لود شد.
    // فقط قفسه‌های واقعی (نه انبار و نه سبد) مقصدِ ثبت‌اند — سبد بعداً زیر همان
    // قفسه و به‌صورت جداگانه انتخاب می‌شود.
    LaunchedEffect(state.shelves) {
        val first = state.shelves.firstOrNull { it.isTransferTarget }
        if (first != null) {
            lines = lines.map { line ->
                if (line.shelfId.isBlank()) line.copy(shelfId = first.id, shelfLabel = shelfLabel(first)) else line
            }.toMutableList()
        }
    }
    LaunchedEffect(state.categories) {
        if (categoryId.isEmpty()) categoryOptions.firstOrNull()?.let { categoryId = it.id }
    }

    val nameError = submitted && name.trim().length < 3
    val categoryError = submitted && (categoryId.isBlank() || !state.categoriesFromServer)

    val recentLocal = state.products.filter { it.isLocalDraft || it.syncStatus != com.hydro.salimvand.data.SyncStatus.NONE }

    fun resetForm() {
        name = ""; supplierId = ""; partNumber = ""; description = ""; imagePath = ""
        lines = mutableListOf(InventoryLineDraft(minStock = "۳"))
        submitted = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        CreateProductHero(
            state = state,
            lineCount = lines.size,
            draftCount = recentLocal.size,
            productName = name
        )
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
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ========== اطلاعات پایه ==========
        item {
            AppCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Text(text = "اطلاعات پایه", style = MaterialTheme.typography.titleSmall, color = colors.text)
                Spacer(modifier = Modifier.height(10.dp))
                AppTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "نام محصول",
                    placeholder = "مثال: لنت ترمز جلو پژو ۲۰۶",
                    isError = nameError,
                    errorText = "نام محصول باید حداقل ۳ حرف باشد."
                )
                Spacer(modifier = Modifier.height(10.dp))
                AppTextField(
                    value = partNumber,
                    onValueChange = { partNumber = it },
                    label = "کد قطعه (Part Number)",
                    placeholder = "LP-206F"
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(text = "دسته‌بندی", style = MaterialTheme.typography.labelMedium, color = colors.text2)
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    categoryOptions.chunked(3).forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { category ->
                                Box(modifier = Modifier.weight(1f)) {
                                    AppFilterChip(
                                        text = category.name,
                                        selected = categoryId == category.id,
                                        onClick = { categoryId = category.id },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                AppFilterChip(
                    text = "＋ دسته جدید",
                    selected = false,
                    onClick = {
                        state.clearCategoryError()
                        showCategoryDialog = true
                    }
                )
                if (categoryError) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "برای ثبت، ابتدا دسته‌بندی‌های سرور را دریافت و یک دسته انتخاب کنید.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.danger
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Label(label = "تأمین‌کنندهٔ پیش‌فرض (اختیاری)")
                PickerField(
                    value = state.suppliers.firstOrNull { it.id == supplierId }?.name
                        ?: if (supplierId.isBlank()) "انتخاب تأمین‌کننده" else "تأمین‌کنندهٔ انتخاب‌شده",
                    placeholder = supplierId.isBlank(),
                    onClick = {}
                ) { dismiss ->
                    DropdownMenuItem(
                        text = { Text("بدون تأمین‌کننده") },
                        onClick = {
                            supplierId = ""
                            dismiss()
                        }
                    )
                    state.suppliers.forEach { supplier ->
                        DropdownMenuItem(
                            text = { Text(supplier.name) },
                            onClick = {
                                supplierId = supplier.id
                                dismiss()
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = "این انتخاب برای قلم‌ها پیش‌فرض است؛ تأمین‌کنندهٔ هر قلم را می‌توانید جداگانه تغییر دهید.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(text = "وضعیت نمایش", style = MaterialTheme.typography.labelMedium, color = colors.text2)
                Spacer(modifier = Modifier.height(6.dp))
                AppSegmented(
                    items = listOf(ProductStatus.ACTIVE to "فعال", ProductStatus.HIDDEN to "مخفی"),
                    selected = status,
                    onSelect = { status = it },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                AppTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = "توضیحات (اختیاری)",
                    placeholder = "توضیح کوتاه دربارهٔ محصول",
                    singleLine = false,
                    maxLines = 3
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(text = "تصویر محصول", style = MaterialTheme.typography.labelMedium, color = colors.text2)
                Spacer(modifier = Modifier.height(6.dp))
                AppButton(
                    text = if (imagePath.isBlank()) "انتخاب تصویر (اختیاری)" else "تغییر تصویر",
                    onClick = { imagePicker.launch("image/*") },
                    variant = AppButtonVariant.Soft,
                    icon = DropIcons.Scan,
                    modifier = Modifier.fillMaxWidth()
                )
                if (imagePath.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    AsyncImage(
                        model = imagePath,
                        contentDescription = "پیش‌نمایش تصویر",
                        modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(Dimens.RadiusKey)),
                        contentScale = ContentScale.Crop,
                        placeholder = androidx.compose.ui.res.painterResource(com.hydro.salimvand.R.drawable.product_placeholder),
                        error = androidx.compose.ui.res.painterResource(com.hydro.salimvand.R.drawable.product_placeholder)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    AppButton(
                        text = "حذف تصویر",
                        onClick = { imagePath = "" },
                        variant = AppButtonVariant.Ghost,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // ========== اقلام انبار (چند برند) ==========
        itemsIndexed(lines, key = { idx, _ -> idx }) { index, line ->
            val supplierOverride = state.suppliers.firstOrNull { it.id == line.supplierId }
            val defaultSupplier = state.suppliers.firstOrNull { it.id == supplierId }
            val supplierLabel = supplierOverride?.name
                ?: defaultSupplier?.let { "${it.name} (پیش‌فرض)" }
                ?: "بدون تأمین‌کننده"
            AppCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (lines.size == 1) "قلم انبار و قیمت" else "قلم ${index + 1}",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.text,
                        modifier = Modifier.weight(1f)
                    )
                    if (lines.size > 1) {
                        IconButton(onClick = {
                            if (lines.size > 1) lines = lines.toMutableList().apply { removeAt(index) }
                        }) {
                            Icon(
                                imageVector = DropIcons.Trash,
                                contentDescription = "حذف قلم",
                                tint = colors.danger
                            )
                        }
                    }
                }
                if (lines.size > 1) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "هر برند/ردیف یک قلم موجودی مجزا با قیمت و قفسه/سبد می‌سازد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.text3
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))

                // برند
                Label(label = "برند")
                PickerField(
                    value = line.brandId.let { bid ->
                        if (bid.isBlank()) "— بدون برند —"
                        else state.brands.firstOrNull { it.id == bid }?.name ?: line.brandName
                    },
                    placeholder = line.brandId.isBlank(),
                    onClick = {}
                ) { dismiss ->
                    DropdownMenuItem(
                        text = { Text("— بدون برند —") },
                        onClick = {
                            lines = lines.toMutableList().apply {
                                this[index] = this[index].copy(brandId = "", brandName = "")
                            }
                            dismiss()
                        }
                    )
                    state.brands.forEach { brand ->
                        DropdownMenuItem(
                            text = { Text(brand.name) },
                            onClick = {
                                lines = lines.toMutableList().apply {
                                    this[index] = this[index].copy(brandId = brand.id, brandName = brand.name)
                                }
                                dismiss()
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                Label(label = "تأمین‌کنندهٔ این قلم")
                PickerField(
                    value = supplierLabel,
                    placeholder = supplierOverride == null && defaultSupplier == null,
                    onClick = {}
                ) { dismiss ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                defaultSupplier?.let { "استفاده از پیش‌فرض: ${it.name}" }
                                    ?: "بدون تأمین‌کننده"
                            )
                        },
                        onClick = {
                            lines = lines.toMutableList().apply {
                                this[index] = this[index].copy(supplierId = "")
                            }
                            dismiss()
                        }
                    )
                    state.suppliers.forEach { supplier ->
                        DropdownMenuItem(
                            text = { Text(supplier.name) },
                            onClick = {
                                lines = lines.toMutableList().apply {
                                    this[index] = this[index].copy(supplierId = supplier.id)
                                }
                                dismiss()
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                // بارکد + دکمه تولید
                Label(label = "بارکد (اختیاری — خالی = تولید خودکار EAN-13)")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.weight(1f)) {
                        AppTextField(
                            value = line.barcode,
                            onValueChange = { v ->
                                // بارکد شناسه است نه مبلغ: با رقم لاتین نگه داشته می‌شود
                                // (سرور فقط \d لاتین می‌پذیرد) اما تایپ با صفحه‌کلید فارسی
                                // هم با normalizeDigits پشتیبانی می‌شود.
                                lines = lines.toMutableList().apply {
                                    this[index] = this[index].copy(barcode = v.normalizeDigits().filter(Char::isDigit).take(20))
                                }
                            },
                            placeholder = "مثال: 6261234567890",
                            keyboardType = KeyboardType.Number
                        )
                    }
                    IconButton(onClick = {
                        lines = lines.toMutableList().apply {
                            this[index] = this[index].copy(barcode = generateEan13())
                        }
                    }) {
                        Icon(imageVector = DropIcons.Scan, contentDescription = "تولید بارکد", tint = colors.primary)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                // قیمت فروش/خرید
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        AppTextField(
                            value = line.sellPrice,
                            onValueChange = { v ->
                                lines = lines.toMutableList().apply {
                                    this[index] = this[index].copy(sellPrice = v.moneyInputFa())
                                }
                            },
                            label = "قیمت فروش (تومان)",
                            placeholder = "۰",
                            keyboardType = KeyboardType.Number
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        AppTextField(
                            value = line.buyPrice,
                            onValueChange = { v ->
                                lines = lines.toMutableList().apply {
                                    this[index] = this[index].copy(buyPrice = v.moneyInputFa())
                                }
                            },
                            label = "قیمت خرید (تومان)",
                            placeholder = "۰",
                            keyboardType = KeyboardType.Number
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                // موجودی/حداقل موجودی
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        AppTextField(
                            value = line.stock,
                            onValueChange = { v ->
                                lines = lines.toMutableList().apply {
                                    this[index] = this[index].copy(stock = v.numInputFa())
                                }
                            },
                            label = "موجودی اولیه",
                            placeholder = "۰",
                            keyboardType = KeyboardType.Number
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        AppTextField(
                            value = line.minStock,
                            onValueChange = { v ->
                                lines = lines.toMutableList().apply {
                                    this[index] = this[index].copy(minStock = v.numInputFa().ifBlank { "۰" })
                                }
                            },
                            label = "حداقل موجودی",
                            placeholder = "۳",
                            keyboardType = KeyboardType.Number
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                // قفسه
                Label(label = "قفسه / مکان انبار")
                PickerField(
                    value = line.shelfId.let { sid ->
                        if (sid.isBlank()) "قفسه را انتخاب کنید"
                        else state.shelves.firstOrNull { it.id == sid }?.let(::shelfLabel) ?: line.shelfLabel
                    },
                    placeholder = line.shelfId.isBlank(),
                    onClick = {}
                ) { dismiss ->
                    // فقط قفسه‌های واقعی؛ انبار مقصد ثبت نیست و سبد زیر قفسه جدا انتخاب می‌شود
                    state.shelves.filter { it.isTransferTarget }.forEach { shelf ->
                        DropdownMenuItem(
                            text = { Text(shelfLabel(shelf)) },
                            onClick = {
                                lines = lines.toMutableList().apply {
                                    val current = this[index]
                                    // سبدی که متعلق به قفسهٔ جدید نیست کنار گذاشته می‌شود
                                    val basketKept = state.shelves.any {
                                        it.isBasket && it.parentId == shelf.id && it.id == current.basketId
                                    }
                                    this[index] = current.copy(
                                        shelfId = shelf.id,
                                        shelfLabel = shelfLabel(shelf),
                                        basketId = if (basketKept) current.basketId else "",
                                        basketLabel = if (basketKept) current.basketLabel else ""
                                    )
                                }
                                dismiss()
                            }
                        )
                    }
                }

                // سبد (اختیاری) — فقط سبدهای زیر همان قفسهٔ این قلم
                val lineBaskets = state.shelves.filter { it.isBasket && it.parentId == line.shelfId }
                Label(label = "سبد (اختیاری)")
                PickerField(
                    value = line.basketId.let { bid ->
                        if (bid.isBlank()) "بدون سبد (روی قفسه)"
                        else state.shelves.firstOrNull { it.id == bid }?.let(::shelfLabel) ?: line.basketLabel
                    },
                    placeholder = false,
                    onClick = {}
                ) { dismiss ->
                    DropdownMenuItem(
                        text = { Text("بدون سبد (روی قفسه)") },
                        onClick = {
                            lines = lines.toMutableList().apply {
                                this[index] = this[index].copy(basketId = "", basketLabel = "")
                            }
                            dismiss()
                        }
                    )
                    lineBaskets.forEach { basket ->
                        DropdownMenuItem(
                            text = { Text(shelfLabel(basket)) },
                            onClick = {
                                lines = lines.toMutableList().apply {
                                    this[index] = this[index].copy(
                                        basketId = basket.id,
                                        basketLabel = shelfLabel(basket)
                                    )
                                }
                                dismiss()
                            }
                        )
                    }
                }
            }
        }

        // دکمه افزودن قلم جدید
        item {
            AppButton(
                text = "افزودن برند/قلم دیگر",
                onClick = {
                    val defaultShelf = state.shelves.firstOrNull { it.isTransferTarget }
                        ?.let { it.id to shelfLabel(it) } ?: ("" to "")
                    lines = lines.toMutableList().apply {
                        add(
                            InventoryLineDraft(
                                minStock = "۳",
                                shelfId = defaultShelf.first,
                                shelfLabel = defaultShelf.second
                            )
                        )
                    }
                },
                variant = AppButtonVariant.Outline,
                icon = DropIcons.Plus,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // دکمه ثبت
        item {
            AppButton(
                text = "ثبت محصول در انبار و کاتالوگ",
                onClick = {
                    if (creating) return@AppButton
                    submitted = true
                    val valid = name.trim().length >= 3 && categoryId.isNotBlank() && state.categoriesFromServer
                    if (!valid) {
                        state.showToast("فیلدهای الزامی (نام و دسته‌بندی) را کامل کنید.", ToastKind.Error)
                        return@AppButton
                    }
                    // اعتبارسنجی ساده قبل از ارسال
                    val brandKeys = HashSet<String>()
                    for (l in lines) {
                        val key = l.brandId.ifBlank { "__no_brand__" }
                        if (key in brandKeys) {
                            state.showToast("برند تکراری در اقلام؛ هر برند فقط یک‌بار.", ToastKind.Error)
                            return@AppButton
                        }
                        brandKeys.add(key)
                    }
                    creating = true
                    val created = state.createProduct(
                        ProductDraft(
                            name = name,
                            categoryId = categoryId,
                            supplierId = supplierId,
                            partNumber = partNumber,
                            status = status,
                            description = description,
                            imagePath = imagePath,
                            items = lines.toList()
                        )
                    )
                    if (created) resetForm()
                    creating = false
                },
                icon = DropIcons.Save,
                modifier = Modifier.fillMaxWidth(),
                minHeight = Dimens.ControlMinHeight
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "محصول ابتدا به‌صورت پیش‌نویس محلی ذخیره و سپس با عملیات product.create همگام‌سازی می‌شود. تصویر پس از تأیید سرور آپلود خواهد شد و همهٔ اقلام اتمیک ثبت می‌شوند.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3
            )
        }

        // ========== لیست در صف ==========
        if (recentLocal.isNotEmpty()) {
            item {
                Text(
                    text = "در صف ارسال",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            itemsIndexed(recentLocal, key = { _, p -> p.id }) { _, product ->
                val categoryName = state.categoryById(product.categoryId)?.name.orEmpty()
                LocalProductRow(
                    product = product,
                    categoryName = categoryName,
                    onClick = {
                        if (product.isLocalDraft) state.openSheet(AppSheetState.EditProduct(product.id))
                        else state.openSheet(AppSheetState.ProductDetail(product.id))
                    }
                )
            }
        }
        }
        if (showCategoryDialog) {
            CategoryCreateDialog(
                categories = categoryOptions,
                creating = state.categoryCreating,
                error = state.categoryError,
                onDismiss = {
                    showCategoryDialog = false
                    state.clearCategoryError()
                },
                onCreate = { newName, newCode, parent ->
                    state.createCategory(
                        name = newName,
                        code = newCode,
                        parentId = parent
                    ) { created ->
                        categoryId = created.id
                        showCategoryDialog = false
                        state.clearCategoryError()
                    }
                }
            )
        }
    }
}

// ---------- ابزارهای UI ----------

/** کارت خلاصهٔ صفحهٔ ثبت محصول — همان ساختار کارت موجودی مرجع. */
@Composable
private fun CreateProductHero(
    state: AppState,
    lineCount: Int,
    draftCount: Int,
    productName: String
) {
    ReferenceHero(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(
                start = Dimens.ScreenPadding,
                end = Dimens.ScreenPadding,
                top = 14.dp,
                bottom = 17.dp
            )
        ) {
            BrandSummaryCard(
                label = "ثبت محصول در انبار و کاتالوگ",
                value = lineCount.num(),
                unit = "قلم",
                meta = if (productName.isBlank()) {
                    "برای چند برند، چند قلم موجودی اضافه کنید"
                } else productName,
                stats = listOf(
                    lineCount.num() to "قلم در فرم",
                    draftCount.num() to "در صف ارسال",
                    "اتومیک" to "ثبت همزمان"
                ),
                entranceKey = "create:summary"
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                QuickActionTile(
                    icon = DropIcons.Box,
                    label = "کاتالوگ",
                    onClick = { state.tab = AppTab.PRODUCTS },
                    modifier = Modifier.weight(1f),
                    entranceIndex = 0,
                    entranceKey = "create:quick-action:catalog"
                )
                QuickActionTile(
                    icon = DropIcons.Card,
                    label = "فاکتور",
                    onClick = { state.tab = AppTab.INVOICE },
                    modifier = Modifier.weight(1f),
                    entranceIndex = 1,
                    entranceKey = "create:quick-action:invoice"
                )
                QuickActionTile(
                    icon = DropIcons.Scan,
                    label = "اسکن بارکد",
                    onClick = { state.startBarcodeScan(AppState.BarcodeScanMode.LOOKUP) },
                    modifier = Modifier.weight(1f),
                    entranceIndex = 2,
                    entranceKey = "create:quick-action:scan"
                )
                QuickActionTile(
                    icon = DropIcons.Sync,
                    label = "صف همگام‌سازی",
                    onClick = { state.openSheet(AppSheetState.Queue) },
                    modifier = Modifier.weight(1f),
                    entranceIndex = 3,
                    entranceKey = "create:quick-action:queue"
                )
            }
        }
    }
}

@Composable
private fun Label(label: String) {
    Text(text = label, style = MaterialTheme.typography.labelMedium, color = LocalAppColors.current.text2)
    Spacer(modifier = Modifier.height(6.dp))
}

@Composable
private fun PickerField(
    value: String,
    placeholder: Boolean,
    onClick: () -> Unit,
    menu: @Composable (dismiss: () -> Unit) -> Unit
) {
    val colors = LocalAppColors.current
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier.fillMaxWidth().clickable { expanded = true; onClick() },
            shape = RoundedCornerShape(Dimens.RadiusControl),
            color = colors.surface2,
            contentColor = if (placeholder) colors.text3 else colors.text
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(imageVector = DropIcons.ChevronDown, contentDescription = null, tint = colors.text3, modifier = Modifier.size(18.dp))
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(colors.surface)
        ) { menu { expanded = false } }
    }
}

private fun shelfLabel(shelf: Shelf): String = ShelfTargets.label(shelf)

/** 12 رقم تصادفی (رقم سیزدهم توسط سرور محاسبه می‌شود). */
private fun generateEan13(): String {
    val rand = SecureRandom()
    return buildString { repeat(12) { append(rand.nextInt(0, 10)) } }
}

@Composable
private fun LocalProductRow(product: Product, categoryName: String, onClick: () -> Unit) {
    val colors = LocalAppColors.current
    AppCard(
        modifier = Modifier.fillMaxWidth().bouncyClick(onClick = onClick),
        shape = RoundedCornerShape(Dimens.RadiusControl)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(33.dp).background(colors.tileBg, RoundedCornerShape(Dimens.RadiusTxIcon)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = categoryIcon(CategoryIcon.ALL), contentDescription = null, tint = colors.tileFg, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$categoryName • ${product.brand} • موجودی ${product.stock.num()} • ${product.sellPrice.moneyRial()} تومان",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            SyncBadge(status = product.syncStatus)
        }
    }
}

private fun copyPickedImageToCache(context: android.content.Context, uri: android.net.Uri): String? {
    return try {
        val dir = java.io.File(context.cacheDir, "product_images").apply { mkdirs() }
        val target = java.io.File(dir, "picked_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        target.absolutePath
    } catch (_: Exception) {
        null
    }
}
