package com.hydro.salimvand.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.hydro.salimvand.data.InventoryLineDraft
import com.hydro.salimvand.data.LocationOrder
import com.hydro.salimvand.data.ProductDraft
import com.hydro.salimvand.data.ProductStatus
import com.hydro.salimvand.data.Shelf
import com.hydro.salimvand.data.ShelfTargets
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.state.ToastKind
import com.hydro.salimvand.ui.components.AppButton
import com.hydro.salimvand.ui.components.AppButtonVariant
import com.hydro.salimvand.ui.components.AppFilterChip
import com.hydro.salimvand.ui.components.AppSegmented
import com.hydro.salimvand.ui.components.AppTextField
import com.hydro.salimvand.ui.components.BrandCreateDialog
import com.hydro.salimvand.ui.components.CategoryCreateDialog
import com.hydro.salimvand.ui.components.ProductFilterOption
import com.hydro.salimvand.ui.components.ProductOptionPickerDialog
import com.hydro.salimvand.ui.components.ShelfPickerDialog
import com.hydro.salimvand.ui.components.ShelfPickerMode
import com.hydro.salimvand.ui.components.ScreenHeading
import com.hydro.salimvand.ui.components.SupplierCreateDialog
import com.hydro.salimvand.ui.icons.DropIcons
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.util.moneyInputFa
import com.hydro.salimvand.util.normalizeDigits
import com.hydro.salimvand.util.numInputFa
import java.security.SecureRandom

/** ایجاد محصول با هدر ساده؛ همهٔ کنترل‌ها داخل یک LazyColumn اسکرول می‌شوند. */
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

    val lineSaver = Saver<MutableList<InventoryLineDraft>, List<Map<String, String>>>(
        save = { value ->
            value.map { line ->
                mapOf(
                    "brandId" to line.brandId,
                    "brandName" to line.brandName,
                    "barcode" to line.barcode,
                    "buyPrice" to line.buyPrice,
                    "sellPrice" to line.sellPrice,
                    "stock" to line.stock,
                    "minStock" to line.minStock,
                    "shelfId" to line.shelfId,
                    "shelfLabel" to line.shelfLabel,
                    "basketId" to line.basketId,
                    "basketLabel" to line.basketLabel,
                    "supplierId" to line.supplierId
                )
            }
        },
        restore = { saved ->
            saved.map { values ->
                InventoryLineDraft(
                    brandId = values["brandId"].orEmpty(),
                    brandName = values["brandName"].orEmpty(),
                    barcode = values["barcode"].orEmpty(),
                    buyPrice = values["buyPrice"].orEmpty(),
                    sellPrice = values["sellPrice"].orEmpty(),
                    stock = values["stock"].orEmpty(),
                    minStock = values["minStock"].orEmpty().ifBlank { "۳" },
                    shelfId = values["shelfId"].orEmpty(),
                    shelfLabel = values["shelfLabel"].orEmpty(),
                    basketId = values["basketId"].orEmpty(),
                    basketLabel = values["basketLabel"].orEmpty(),
                    supplierId = values["supplierId"].orEmpty()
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
    var brandDialogIndex by remember { mutableStateOf<Int?>(null) }
    var lineSupplierDialogIndex by remember { mutableStateOf<Int?>(null) }
    var defaultSupplierDialogVisible by remember { mutableStateOf(false) }

    val categoryOptions = state.categories.filter { it.id != "all" }
    fun updateLine(index: Int, transform: (InventoryLineDraft) -> InventoryLineDraft) {
        if (index !in lines.indices) return
        lines = lines.toMutableList().apply { this[index] = transform(this[index]) }
    }

    LaunchedEffect(state.shelves) {
        val first = LocationOrder.sortFlat(state.shelves).firstOrNull { it.isTransferTarget }
        if (first != null) {
            lines = lines.map { line ->
                if (line.shelfId.isBlank()) {
                    line.copy(shelfId = first.id, shelfLabel = ShelfTargets.label(first))
                } else line
            }.toMutableList()
        }
    }
    LaunchedEffect(state.categories) {
        if (categoryId.isEmpty()) categoryOptions.firstOrNull()?.let { categoryId = it.id }
    }

    val nameError = submitted && name.trim().length < 3
    val categoryError = submitted && (categoryId.isBlank() || !state.categoriesFromServer)

    fun resetForm() {
        name = ""
        supplierId = ""
        partNumber = ""
        description = ""
        imagePath = ""
        lines = mutableListOf(InventoryLineDraft(minStock = "۳"))
        submitted = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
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
            item {
                ScreenHeading(
                    eyebrow = "کاتالوگ و انبار",
                    title = "ایجاد محصول",
                    subtitle = if (name.isBlank()) "اطلاعات قلم و وضعیت ارسال" else name,
                    entranceKey = "create:heading"
                )
            }

            // اطلاعات پایه بدون کارت بزرگ؛ فقط کنترل‌های موردنیاز باقی مانده‌اند.
            item {
                Label("اطلاعات پایه")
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
                Label("دسته‌بندی")
                categoryOptions.chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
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
                    Spacer(modifier = Modifier.height(6.dp))
                }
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
                Label("تأمین‌کنندهٔ پیش‌فرض (اختیاری)")
                PickerField(
                    value = state.suppliers.firstOrNull { it.id == supplierId }?.name
                        ?: if (supplierId.isBlank()) "انتخاب تأمین‌کننده" else "تأمین‌کنندهٔ انتخاب‌شده",
                    placeholder = supplierId.isBlank()
                ) { dismiss ->
                    val options = buildList {
                        add(ProductFilterOption("", "بدون تأمین‌کننده"))
                        state.suppliers.forEach { supplier ->
                            add(ProductFilterOption(supplier.id, supplier.name))
                        }
                    }
                    ProductOptionPickerDialog(
                        title = "انتخاب تأمین‌کننده",
                        options = options,
                        selectedValue = supplierId,
                        onDismiss = dismiss,
                        onSelect = {
                            supplierId = it
                            dismiss()
                        }
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (state.canCreateSupplier) {
                    AppFilterChip(
                        text = "＋ تأمین‌کنندهٔ جدید",
                        selected = false,
                        onClick = {
                            state.clearSupplierError()
                            defaultSupplierDialogVisible = true
                        }
                    )
                } else {
                    Text(
                        text = "نقش شما اجازهٔ ایجاد تأمین‌کننده ندارد.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.text3
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Label("وضعیت نمایش")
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
                Label("تصویر محصول")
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(Dimens.RadiusKey)),
                        contentScale = ContentScale.Crop,
                        placeholder = androidx.compose.ui.res.painterResource(
                            com.hydro.salimvand.R.drawable.product_placeholder
                        ),
                        error = androidx.compose.ui.res.painterResource(
                            com.hydro.salimvand.R.drawable.product_placeholder
                        )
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

            // هر خط، کنترل‌های ساده دارد؛ کارت مستقل و بخش‌های تزئینی حذف شده‌اند.
            itemsIndexed(lines, key = { index, _ -> index }) { index, line ->
                val defaultSupplier = state.suppliers.firstOrNull { it.id == supplierId }
                val supplierOverride = state.suppliers.firstOrNull { it.id == line.supplierId }
                val supplierLabel = supplierOverride?.name
                    ?: defaultSupplier?.let { "${it.name} (پیش‌فرض)" }
                    ?: "بدون تأمین‌کننده"
                val currentShelf = state.shelves.firstOrNull { it.id == line.shelfId }
                val lineBaskets = ShelfTargets.basketsOf(state.shelves, line.shelfId)

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (lines.size == 1) "قلم انبار و قیمت" else "قلم ${index + 1}",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.text,
                            modifier = Modifier.weight(1f)
                        )
                        if (lines.size > 1) {
                            IconButton(onClick = {
                                lines = lines.toMutableList().apply { removeAt(index) }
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

                    Label("برند")
                    PickerField(
                        value = line.brandId.let { id ->
                            if (id.isBlank()) "— بدون برند —"
                            else state.brands.firstOrNull { it.id == id }?.name ?: line.brandName
                        },
                        placeholder = line.brandId.isBlank()
                    ) { dismiss ->
                        val options = buildList {
                            add(ProductFilterOption("", "— بدون برند —"))
                            state.brands.forEach { brand ->
                                add(ProductFilterOption(brand.id, brand.name))
                            }
                        }
                        ProductOptionPickerDialog(
                            title = "انتخاب برند",
                            options = options,
                            selectedValue = line.brandId,
                            onDismiss = dismiss,
                            onSelect = { selected ->
                                val brand = state.brands.firstOrNull { it.id == selected }
                                updateLine(index) {
                                    it.copy(brandId = selected, brandName = brand?.name.orEmpty())
                                }
                                dismiss()
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (state.canCreateBrand) {
                        AppFilterChip(
                            text = "＋ برند جدید",
                            selected = false,
                            onClick = {
                                state.clearBrandError()
                                brandDialogIndex = index
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Label("تأمین‌کنندهٔ این قلم")
                    PickerField(
                        value = supplierLabel,
                        placeholder = supplierOverride == null && defaultSupplier == null
                    ) { dismiss ->
                        val options = buildList {
                            add(
                                ProductFilterOption(
                                    "",
                                    defaultSupplier?.let { "پیش‌فرض: ${it.name}" }
                                        ?: "بدون تأمین‌کننده"
                                )
                            )
                            state.suppliers.forEach { supplier ->
                                add(ProductFilterOption(supplier.id, supplier.name))
                            }
                        }
                        ProductOptionPickerDialog(
                            title = "انتخاب تأمین‌کنندهٔ قلم",
                            options = options,
                            selectedValue = line.supplierId,
                            onDismiss = dismiss,
                            onSelect = {
                                updateLine(index) { current -> current.copy(supplierId = it) }
                                dismiss()
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (state.canCreateSupplier) {
                        AppFilterChip(
                            text = "＋ تأمین‌کنندهٔ جدید برای این قلم",
                            selected = false,
                            onClick = {
                                state.clearSupplierError()
                                lineSupplierDialogIndex = index
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Label("بارکد (اختیاری — خالی = تولید خودکار EAN-13)")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            AppTextField(
                                value = line.barcode,
                                onValueChange = { value ->
                                    updateLine(index) {
                                        it.copy(
                                            barcode = value.normalizeDigits().filter(Char::isDigit).take(20)
                                        )
                                    }
                                },
                                placeholder = "مثال: 6261234567890",
                                keyboardType = KeyboardType.Number
                            )
                        }
                        IconButton(onClick = {
                            updateLine(index) { it.copy(barcode = generateEan13()) }
                        }) {
                            Icon(
                                imageVector = DropIcons.Scan,
                                contentDescription = "تولید بارکد",
                                tint = colors.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            AppTextField(
                                value = line.sellPrice,
                                onValueChange = { value ->
                                    updateLine(index) { it.copy(sellPrice = value.moneyInputFa()) }
                                },
                                label = "قیمت فروش (تومان)",
                                placeholder = "۰",
                                keyboardType = KeyboardType.Number
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            AppTextField(
                                value = line.buyPrice,
                                onValueChange = { value ->
                                    updateLine(index) { it.copy(buyPrice = value.moneyInputFa()) }
                                },
                                label = "قیمت خرید (تومان)",
                                placeholder = "۰",
                                keyboardType = KeyboardType.Number
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            AppTextField(
                                value = line.stock,
                                onValueChange = { value ->
                                    updateLine(index) { it.copy(stock = value.numInputFa()) }
                                },
                                label = "موجودی اولیه",
                                placeholder = "۰",
                                keyboardType = KeyboardType.Number
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            AppTextField(
                                value = line.minStock,
                                onValueChange = { value ->
                                    updateLine(index) {
                                        it.copy(minStock = value.numInputFa().ifBlank { "۰" })
                                    }
                                },
                                label = "حداقل موجودی",
                                placeholder = "۳",
                                keyboardType = KeyboardType.Number
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Label("قفسه / مکان انبار")
                    PickerField(
                        value = line.shelfId.let { id ->
                            if (id.isBlank()) "قفسه را انتخاب کنید"
                            else state.shelves.firstOrNull { it.id == id }?.let(::shelfLabel)
                                ?: line.shelfLabel
                        },
                        placeholder = line.shelfId.isBlank()
                    ) { dismiss ->
                        ShelfPickerDialog(
                            title = "انتخاب قفسه",
                            shelves = LocationOrder.sortFlat(state.shelves),
                            selectedId = line.shelfId,
                            mode = ShelfPickerMode.SHELF,
                            onDismiss = dismiss,
                            onSelect = { selected ->
                                if (selected != null) {
                                    updateLine(index) { current ->
                                        val basketKept = state.shelves.any {
                                            it.isBasket && it.parentId == selected.id && it.id == current.basketId
                                        }
                                        current.copy(
                                            shelfId = selected.id,
                                            shelfLabel = shelfLabel(selected),
                                            basketId = if (basketKept) current.basketId else "",
                                            basketLabel = if (basketKept) current.basketLabel else ""
                                        )
                                    }
                                }
                                dismiss()
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Label("سبد (اختیاری)")
                    if (currentShelf == null) {
                        Text(
                            text = "ابتدا قفسه را انتخاب کنید.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.text3
                        )
                    } else {
                        PickerField(
                            value = line.basketId.let { id ->
                                if (id.isBlank()) "بدون سبد (روی قفسه)"
                                else state.shelves.firstOrNull { it.id == id }?.let(::shelfLabel)
                                    ?: line.basketLabel
                            },
                            placeholder = false
                        ) { dismiss ->
                            ShelfPickerDialog(
                                title = "انتخاب سبد زیر ${shelfLabel(currentShelf)}",
                                shelves = state.shelves,
                                selectedId = line.basketId,
                                mode = ShelfPickerMode.BASKET,
                                shelf = currentShelf,
                                allowNone = true,
                                onDismiss = dismiss,
                                onSelect = { selected ->
                                    updateLine(index) { current ->
                                        if (selected == null) {
                                            current.copy(basketId = "", basketLabel = "")
                                        } else {
                                            current.copy(
                                                basketId = selected.id,
                                                basketLabel = shelfLabel(selected)
                                            )
                                        }
                                    }
                                    dismiss()
                                }
                            )
                        }
                    }
                    if (lineBaskets.isEmpty() && currentShelf != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "زیر این قفسه سبدی ثبت نشده است.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.text3
                        )
                    }
                }
            }

            item {
                AppButton(
                    text = "افزودن برند/قلم دیگر",
                    onClick = {
                        val defaultShelf = LocationOrder.sortFlat(state.shelves)
                            .firstOrNull { it.isTransferTarget }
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

            item {
                AppButton(
                    text = "ثبت محصول در انبار و کاتالوگ",
                    onClick = {
                        if (creating) return@AppButton
                        submitted = true
                        val valid = name.trim().length >= 3 && categoryId.isNotBlank() &&
                            state.categoriesFromServer
                        if (!valid) {
                            state.showToast("فیلدهای الزامی (نام و دسته‌بندی) را کامل کنید.", ToastKind.Error)
                            return@AppButton
                        }
                        val brandKeys = HashSet<String>()
                        for (line in lines) {
                            val key = line.brandId.ifBlank { "__no_brand__" }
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
                    text = "محصول ابتدا به‌صورت پیش‌نویس محلی ذخیره و سپس با عملیات product.create همگام‌سازی می‌شود. تصویر پس از تأیید سرور آپلود خواهد شد.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3
                )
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

        brandDialogIndex?.let { index ->
            BrandCreateDialog(
                creating = state.brandCreating,
                error = state.brandError,
                onDismiss = {
                    brandDialogIndex = null
                    state.clearBrandError()
                },
                onCreate = { newName ->
                    state.createBrand(newName) { created ->
                        updateLine(index) {
                            it.copy(brandId = created.id, brandName = created.name)
                        }
                        brandDialogIndex = null
                        state.clearBrandError()
                    }
                }
            )
        }

        if (defaultSupplierDialogVisible) {
            SupplierCreateDialog(
                creating = state.supplierCreating,
                error = state.supplierError,
                onDismiss = {
                    defaultSupplierDialogVisible = false
                    state.clearSupplierError()
                },
                onCreate = { newName, mobile, phone ->
                    state.createSupplier(newName, mobile, phone) { created ->
                        supplierId = created.id
                        defaultSupplierDialogVisible = false
                        state.clearSupplierError()
                    }
                }
            )
        }

        lineSupplierDialogIndex?.let { index ->
            SupplierCreateDialog(
                creating = state.supplierCreating,
                error = state.supplierError,
                onDismiss = {
                    lineSupplierDialogIndex = null
                    state.clearSupplierError()
                },
                onCreate = { newName, mobile, phone ->
                    state.createSupplier(newName, mobile, phone) { created ->
                        updateLine(index) { it.copy(supplierId = created.id) }
                        lineSupplierDialogIndex = null
                        state.clearSupplierError()
                    }
                }
            )
        }
    }
}

@Composable
private fun Label(label: String) {
    Text(text = label, style = MaterialTheme.typography.labelMedium, color = LocalAppColors.current.text2)
    Spacer(modifier = Modifier.height(6.dp))
}

/** فیلد انتخاب با دیالوگ؛ هیچ DropdownMenu در این صفحه ساخته نمی‌شود. */
@Composable
private fun PickerField(
    value: String,
    placeholder: Boolean,
    dialog: @Composable (dismiss: () -> Unit) -> Unit
) {
    val colors = LocalAppColors.current
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier.fillMaxWidth().clickable { expanded = true },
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
                Icon(
                    imageVector = DropIcons.ChevronDown,
                    contentDescription = null,
                    tint = colors.text3,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        if (expanded) dialog { expanded = false }
    }
}

private fun shelfLabel(shelf: Shelf): String = ShelfTargets.label(shelf)

/** 12 رقم تصادفی؛ رقم سیزدهم توسط سرور محاسبه می‌شود. */
private fun generateEan13(): String {
    val random = SecureRandom()
    return buildString { repeat(12) { append(random.nextInt(0, 10)) } }
}

private fun copyPickedImageToCache(context: android.content.Context, uri: android.net.Uri): String? {
    return try {
        val directory = java.io.File(context.cacheDir, "product_images").apply { mkdirs() }
        val target = java.io.File(directory, "picked_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        target.absolutePath
    } catch (_: Exception) {
        null
    }
}
