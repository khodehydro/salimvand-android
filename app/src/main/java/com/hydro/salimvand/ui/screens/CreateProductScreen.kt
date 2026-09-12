package com.hydro.salimvand.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.hydro.salimvand.data.CategoryIcon
import com.hydro.salimvand.data.PRODUCT_UNITS
import com.hydro.salimvand.data.Product
import com.hydro.salimvand.data.ProductDraft
import com.hydro.salimvand.data.ProductStatus
import com.hydro.salimvand.state.AppSheetState
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.ui.components.AppButton
import com.hydro.salimvand.ui.components.AppCard
import com.hydro.salimvand.ui.components.AppFilterChip
import com.hydro.salimvand.ui.components.AppSegmented
import com.hydro.salimvand.ui.components.AppTextField
import com.hydro.salimvand.ui.components.ScreenHeading
import com.hydro.salimvand.ui.components.SyncBadge
import com.hydro.salimvand.ui.components.bouncyClick
import com.hydro.salimvand.ui.icons.categoryIcon
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.util.fa
import com.hydro.salimvand.util.money
import com.hydro.salimvand.util.moneyRial
import com.hydro.salimvand.util.num

/** تب ۳: ایجاد محصول */
@Composable
fun CreateProductScreen(state: AppState) {
    val colors = LocalAppColors.current

    var name by rememberSaveable { mutableStateOf("") }
    var categoryId by rememberSaveable { mutableStateOf("") }
    var brand by rememberSaveable { mutableStateOf("") }
    var partNumber by rememberSaveable { mutableStateOf("") }
    var barcode by rememberSaveable { mutableStateOf("") }
    var buyPrice by rememberSaveable { mutableStateOf("") }
    var sellPrice by rememberSaveable { mutableStateOf("") }
    var stock by rememberSaveable { mutableStateOf("") }
    var minStock by rememberSaveable { mutableStateOf("3") }
    var shelf by rememberSaveable { mutableStateOf("") }
    var unit by rememberSaveable { mutableStateOf("عدد") }
    var description by rememberSaveable { mutableStateOf("") }
    // تصویر: فایل محلی در کش (پس از ثبت محصول در سرور آپلود می‌شود — قرارداد 5d71ef4 §۷)
    var imagePath by rememberSaveable { mutableStateOf("") }
    val context = androidx.compose.ui.platform.LocalContext.current
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        imagePath = if (uri == null) "" else copyPickedImageToCache(context, uri).orEmpty()
    }
    var status by rememberSaveable { mutableStateOf(ProductStatus.ACTIVE) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    // قفل «یک عملیات در هر کلیک»: تا پایان ثبت، کلیک دوباره عملیات جدید نمی‌سازد
    var creating by rememberSaveable { mutableStateOf(false) }

    // پیش‌انتخاب دسته و قفسه از روی دادهٔ واقعی (نه شناسهٔ نمایشی)
    LaunchedEffect(state.categories) {
        if (categoryId.isEmpty()) {
            state.categories.firstOrNull { it.id != "all" }?.let { categoryId = it.id }
        }
    }
    LaunchedEffect(state.shelves) {
        if (shelf.isEmpty()) {
            state.shelves.firstOrNull()?.code?.let { shelf = it }
        }
    }

    val nameError = submitted && name.trim().length < 3
    val sellPriceError = submitted && sellPrice.filter(Char::isDigit).toLongOrNull() == null
    val buyPriceError = submitted && buyPrice.filter(Char::isDigit).toLongOrNull() == null
    val stockError = submitted && stock.filter(Char::isDigit).toIntOrNull() == null

    val recentLocal = state.products.filter { it.isLocalDraft || it.syncStatus != com.hydro.salimvand.data.SyncStatus.NONE }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(
            start = Dimens.ScreenPadding,
            end = Dimens.ScreenPadding,
            top = 16.dp,
            bottom = Dimens.BottomSafeSpace
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeading(
                eyebrow = "کاتالوگ",
                title = "محصول جدید",
                subtitle = "ثبت سریع کالا در انبار و کاتالوگ"
            )
        }

        item {
            AppCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Text(
                    text = "اطلاعات پایه",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text
                )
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
                    value = brand,
                    onValueChange = { brand = it },
                    label = "برند",
                    placeholder = "مثال: الیگ"
                )
                if (state.brands.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.brands.take(8).map { it.name }.chunked(4).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                row.forEach { brandName ->
                                    Box(modifier = Modifier.weight(1f)) {
                                        AppFilterChip(
                                            text = brandName,
                                            selected = brand == brandName,
                                            onClick = { brand = brandName },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    AppTextField(
                        value = partNumber,
                        onValueChange = { partNumber = it },
                        label = "شماره قطعه",
                        placeholder = "LP-206F",
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    AppTextField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = "بارکد (اختیاری)",
                        placeholder = "خالی = خودکار",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                        trailing = {
                            androidx.compose.material3.IconButton(
                                onClick = { state.showToast("بارکدخوان در نسخهٔ بعدی فعال می‌شود.") }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CameraAlt,
                                    contentDescription = null,
                                    tint = colors.text3,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "دسته‌بندی",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.text2
                )
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.categories.filter { it.id != "all" }.chunked(4).forEach { row ->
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
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "وضعیت نمایش",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.text2
                )
                Spacer(modifier = Modifier.height(6.dp))
                AppSegmented(
                    items = listOf(
                        ProductStatus.ACTIVE to "فعال",
                        ProductStatus.HIDDEN to "مخفی"
                    ),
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
                Spacer(modifier = Modifier.height(10.dp))
                // تصویر جزو product.create نیست؛ بعد از ثبت در سرور آپلود می‌شود (§۷)
                AppButton(
                    text = if (imagePath.isBlank()) "انتخاب تصویر (اختیاری)" else "تغییر تصویر",
                    onClick = { imagePicker.launch("image/*") },
                    variant = com.hydro.salimvand.ui.components.AppButtonVariant.Soft,
                    icon = Icons.Outlined.CameraAlt,
                    modifier = Modifier.fillMaxWidth()
                )
                if (imagePath.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    AsyncImage(
                        model = imagePath,
                        contentDescription = "پیش‌نمایش تصویر",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)),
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
                        variant = com.hydro.salimvand.ui.components.AppButtonVariant.Ghost,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item {
            AppCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Text(
                    text = "قیمت‌گذاری",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    AppTextField(
                        value = buyPrice,
                        onValueChange = { buyPrice = it },
                        label = "قیمت خرید (تومان)",
                        placeholder = "۱۸۵۰۰۰",
                        keyboardType = KeyboardType.Number,
                        isError = buyPriceError,
                        errorText = "الزامی",
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    AppTextField(
                        value = sellPrice,
                        onValueChange = { sellPrice = it },
                        label = "قیمت فروش (تومان)",
                        placeholder = "۲۴۵۰۰۰",
                        keyboardType = KeyboardType.Number,
                        isError = sellPriceError,
                        errorText = "الزامی",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            AppCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Text(
                    text = "موجودی و انبار",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    AppTextField(
                        value = stock,
                        onValueChange = { stock = it },
                        label = "موجودی اولیه",
                        placeholder = "۰",
                        keyboardType = KeyboardType.Number,
                        isError = stockError,
                        errorText = "الزامی",
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    AppTextField(
                        value = minStock,
                        onValueChange = { minStock = it },
                        label = "حداقل موجودی",
                        placeholder = "۳",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "واحد شمارش",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.text2
                )
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PRODUCT_UNITS.chunked(4).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row.forEach { unitName ->
                                Box(modifier = Modifier.weight(1f)) {
                                    AppFilterChip(
                                        text = unitName,
                                        selected = unit == unitName,
                                        onClick = { unit = unitName },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Inbox,
                        contentDescription = null,
                        tint = colors.text3,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "قفسه / محل نگهداری",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.text2
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.shelves.map { it.code }.chunked(4).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row.forEach { code ->
                                Box(modifier = Modifier.weight(1f)) {
                                    AppFilterChip(
                                        text = code.fa(),
                                        selected = shelf == code,
                                        onClick = { shelf = code },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            AppButton(
                text = "ثبت محصول",
                onClick = {
                    // یک عملیات در هر کلیک: اگر ثبت قبلی هنوز تمام نشده، کلیک نادیده گرفته می‌شود
                    if (creating) return@AppButton
                    submitted = true
                    val valid = name.trim().length >= 3 &&
                        buyPrice.filter(Char::isDigit).toLongOrNull() != null &&
                        sellPrice.filter(Char::isDigit).toLongOrNull() != null &&
                        stock.filter(Char::isDigit).toIntOrNull() != null
                    if (!valid) {
                        state.showToast("فیلدهای الزامی را کامل کنید.")
                        return@AppButton
                    }
                    creating = true
                    val created = state.createProduct(
                        ProductDraft(
                            name = name,
                            categoryId = categoryId,
                            brand = brand,
                            partNumber = partNumber,
                            barcode = barcode,
                            buyPrice = buyPrice,
                            sellPrice = sellPrice,
                            stock = stock,
                            minStock = minStock,
                            shelf = shelf,
                            status = status,
                            description = description,
                            imagePath = imagePath,
                            unit = unit
                        )
                    )
                    if (created) {
                        name = ""
                        brand = ""
                        partNumber = ""
                        barcode = ""
                        buyPrice = ""
                        sellPrice = ""
                        stock = ""
                        minStock = "3"
                        description = ""
                        imagePath = ""
                        submitted = false
                    }
                    creating = false
                },
                icon = Icons.Outlined.Save,
                modifier = Modifier.fillMaxWidth(),
                minHeight = 50.dp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "محصول ابتدا به‌صورت پیش‌نویس محلی ذخیره و سپس با عملیات product.create همگام‌سازی می‌شود.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3
            )
        }

        if (recentLocal.isNotEmpty()) {
            item {
                Text(
                    text = "در صف ارسال",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(recentLocal, key = { it.id }) { product ->
                LocalProductRow(
                    product = product,
                    categoryName = state.categoryById(product.categoryId)?.name.orEmpty(),
                    onClick = {
                        if (product.isLocalDraft) {
                            state.openSheet(AppSheetState.EditProduct(product.id))
                        } else {
                            state.openSheet(AppSheetState.ProductDetail(product.id))
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun LocalProductRow(product: Product, categoryName: String, onClick: () -> Unit) {
    val colors = LocalAppColors.current
    AppCard(
        modifier = Modifier.fillMaxWidth().bouncyClick(onClick = onClick)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(colors.tileBg, androidx.compose.foundation.shape.RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIcon(CategoryIcon.ALL),
                    contentDescription = null,
                    tint = colors.tileFg,
                    modifier = Modifier.size(18.dp)
                )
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
                    text = "$categoryName • موجودی ${product.stock.num()} • ${product.sellPrice.moneyRial()} تومان",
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

/**
 * کپی تصویر انتخاب‌شده از گالری به کش برنامه.
 * خروجی: مسیر فایل محلی که بعد از ثبت محصول در سرور آپلود می‌شود.
 * برای GetContent نیازی به مجوز حافظه نیست.
 */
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
