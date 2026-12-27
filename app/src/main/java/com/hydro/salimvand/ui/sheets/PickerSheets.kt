package com.hydro.salimvand.ui.sheets
import com.hydro.salimvand.ui.icons.DropIcons

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hydro.salimvand.data.CategoryIcon
import com.hydro.salimvand.data.Customer
import com.hydro.salimvand.data.Product
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.state.AuthState
import com.hydro.salimvand.state.ToastKind
import com.hydro.salimvand.ui.components.AppButton
import com.hydro.salimvand.ui.components.AppButtonVariant
import com.hydro.salimvand.ui.components.AppCard
import com.hydro.salimvand.ui.components.AppSearchField
import com.hydro.salimvand.ui.components.AppTextField
import com.hydro.salimvand.ui.components.EmptyState
import com.hydro.salimvand.ui.components.IconTile
import com.hydro.salimvand.ui.components.InfoPill
import com.hydro.salimvand.ui.components.ProductImageThumbnail
import com.hydro.salimvand.ui.components.SheetHeader
import com.hydro.salimvand.ui.components.SquareIconButton
import com.hydro.salimvand.ui.components.webEnter
import androidx.compose.foundation.shape.RoundedCornerShape
import com.hydro.salimvand.ui.icons.categoryIcon
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion
import com.hydro.salimvand.util.fa
import com.hydro.salimvand.util.money
import com.hydro.salimvand.util.moneyRial
import com.hydro.salimvand.util.normalizeDigits
import com.hydro.salimvand.util.num

/** انتخاب کالا برای فاکتور */
@Composable
fun ProductPickerContent(state: AppState) {
    val colors = LocalAppColors.current
    var query by remember { mutableStateOf("") }
    // پاسخ options تصویر ندارد. index را فقط هنگام تغییر کش موجودی بازسازی می‌کنیم؛
    // جست‌وجوی زندهٔ محصول نباید برای هر سطر یک جست‌وجوی دوباره در کل موجودی انجام دهد.
    val inventoryProducts = state.products.toList()
    val cachedProductsByItemId = remember(inventoryProducts) {
        inventoryProducts.filter { it.itemId.isNotBlank() }.associateBy { it.itemId }
    }

    // منبع انتخاب در فاکتور: اقلام قابل فروش از options (در حالت نمونه: محصولات نمایشی)
    val source = if (state.invoiceOptionsLoaded) state.invoiceSaleItems else state.products
    val results = remember(source, query) {
        val q = query.normalizeDigits().trim()
        if (q.isEmpty()) {
            // قرارداد: کالای ناموجود در لیست عادی پنهان است (در جست‌وجو: غیرفعال + برچسب ناموجود)
            source.filter { it.stock > 0 }
        } else {
            source.filter {
                it.name.contains(q, ignoreCase = true) ||
                    it.code.contains(q, ignoreCase = true) ||
                    it.partNumber.contains(q, ignoreCase = true) ||
                    it.barcode.contains(q, ignoreCase = true) ||
                    it.brand.contains(q, ignoreCase = true)
            }
        }
    }

    Column {
        SheetHeader(
            title = "افزودن کالا",
            subtitle = if (state.invoiceOptionsLoaded) "از اقلام قابل فروش انتخاب کنید"
            else "از موجودی انبار انتخاب کنید",
            onClose = { state.closeSheet() },
            icon = DropIcons.Box
        )

        Spacer(modifier = Modifier.height(12.dp))

        AppSearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = "جست‌وجوی محصول…",
            leadingIcon = DropIcons.Search
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (results.isEmpty()) {
            EmptyState(
                entranceKey = "product-picker:empty",
                icon = DropIcons.Search,
                message = "محصولی پیدا نشد.",
                hint = "نام، کد یا بارکد را بررسی کنید."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                results.forEachIndexed { index, product ->
                    // پاسخ /invoices/options تصویر را برنمی‌گرداند. تصویر همان
                    // آیتم موجودیِ cache‌شده با itemId مشترک است؛ از آن برای thumb
                    // استفاده می‌کنیم، درحالی‌که قیمت/stock همچنان از options می‌آید.
                    val cachedProduct = cachedProductsByItemId[product.itemId]
                    PickerProductRow(
                        product = product,
                        entranceDelayMillis = (index * 70).coerceAtMost(420),
                        thumbnailProduct = cachedProduct ?: product,
                        categoryName = state.categoryById(product.categoryId)?.name.orEmpty(),
                        icon = state.categoryById(product.categoryId)?.icon ?: CategoryIcon.ALL,
                        onAdd = {
                            if (product.stock <= 0) {
                                state.showToast("موجودی «${product.name}» صفر است.", ToastKind.Error)
                            } else {
                                state.addToCart(product)
                                state.showToast("«${product.name}» به فاکتور اضافه شد.", ToastKind.Success)
                                state.closeSheet()
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PickerProductRow(
    product: Product,
    thumbnailProduct: Product,
    categoryName: String,
    icon: CategoryIcon,
    entranceDelayMillis: Int = 0,
    onAdd: () -> Unit
) {
    val colors = LocalAppColors.current
    val outOfStock = product.stock <= 0
    // ردیف شیت با استایل .row مرجع: شعاع ۱۴، زمینهٔ surface2، پدینگ ۱۴/۱۰ و ورود anim-slide
    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .webEnter(
                entranceKey = "product-picker:product:${product.id}",
                delayMillis = entranceDelayMillis,
                durationMillis = Motion.SlideMillis,
                fromX = Motion.SlideOffset.dp
            ),
        shape = RoundedCornerShape(Dimens.RadiusControl),
        containerColor = colors.surface2,
        borderColor = Color.Transparent,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProductImageThumbnail(
                product = thumbnailProduct,
                size = 46.dp,
                fallbackIcon = categoryIcon(icon)
            )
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
                    text = "$categoryName • ${product.sellPrice.moneyRial()} تومان",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                InfoPill(
                    text = if (outOfStock) "ناموجود" else "موجودی ${product.stock.num()} ${product.unit}",
                    tint = if (outOfStock) colors.danger else colors.text2,
                    background = if (outOfStock) colors.dangerSoft else colors.surface3
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            SquareIconButton(
                icon = DropIcons.Plus,
                onClick = onAdd,
                enabled = !outOfStock,
                contentDescription = "افزودن",
                size = 36.dp
            )
        }
    }
}

/** انتخاب یا ثبت سریع مشتری */
@Composable
fun CustomerPickerContent(state: AppState) {
    val colors = LocalAppColors.current
    var newName by remember { mutableStateOf("") }
    var newPhone by remember { mutableStateOf("") }
    var newAddress by remember { mutableStateOf("") }
    var newNotes by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }

    // هنگام باز شدن picker، آخرین ۱۰۰ مشتری سرور (با جست‌وجوی خالی) دریافت می‌شود
    // تا کاربر بدون نیاز به تایپ، مشتری قبلی را ببیند.
    LaunchedEffect(state.authState) {
        if (state.authState == AuthState.LOGGED_IN && state.serverCustomers.isEmpty()) {
            state.loadInitialServerCustomers()
        }
    }

    Column {
        SheetHeader(
            title = "انتخاب مشتری",
            subtitle = "مشتری موجود را انتخاب کنید یا جدید ثبت کنید",
            onClose = { state.closeSheet() },
            icon = DropIcons.User
        )

        Spacer(modifier = Modifier.height(12.dp))

        // جست‌وجوی آنلاین در مشتریان سرور (GET /invoices/customers?search=)
        if (state.authState == AuthState.LOGGED_IN) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    AppSearchField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "جست‌وجو در مشتریان سرور…",
                        leadingIcon = DropIcons.Search
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                AppButton(
                    text = if (state.serverCustomersLoading) "…" else "جست‌وجو",
                    onClick = { state.searchServerCustomers(searchQuery.trim()) },
                    enabled = searchQuery.trim().length >= 2 && !state.serverCustomersLoading,
                    variant = AppButtonVariant.Soft
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            state.serverCustomers.forEach { customer ->
                CustomerRow(
                    customer = customer,
                    debtRial = state.customerDebt(customer),
                    onSelect = { state.selectCustomer(customer) }
                )
            }
            if (searchQuery.trim().isEmpty() && state.serverCustomers.isEmpty() &&
                !state.serverCustomersLoading && state.customers.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "مشتریان ذخیره‌شده در گوشی:",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.text2
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            if (searchQuery.trim().isNotEmpty() && state.serverCustomers.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "مشتریان ذخیره‌شده در گوشی:",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.text2
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        state.customers.forEach { customer ->
            CustomerRow(
                customer = customer,
                debtRial = state.customerDebt(customer),
                onSelect = { state.selectCustomer(customer) }
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "ثبت مشتری جدید",
            style = MaterialTheme.typography.titleSmall,
            color = colors.text
        )
        Spacer(modifier = Modifier.height(8.dp))
        AppTextField(
            value = newName,
            onValueChange = { newName = it },
            label = "نام مشتری",
            placeholder = "مثال: حسن رضایی"
        )
        Spacer(modifier = Modifier.height(8.dp))
        AppTextField(
            value = newPhone,
            onValueChange = { newPhone = it },
            label = "شماره تماس",
            placeholder = "۰۹۱۲…",
            keyboardType = KeyboardType.Phone
        )
        Spacer(modifier = Modifier.height(8.dp))
        AppTextField(
            value = newAddress,
            onValueChange = { newAddress = it },
            label = "آدرس (اختیاری)",
            placeholder = "آدرس مشتری",
            maxLines = 2
        )
        Spacer(modifier = Modifier.height(8.dp))
        AppTextField(
            value = newNotes,
            onValueChange = { newNotes = it },
            label = "توضیحات (اختیاری)",
            placeholder = "توضیحات مشتری",
            maxLines = 2
        )
        Spacer(modifier = Modifier.height(12.dp))
        AppButton(
            text = "ثبت و انتخاب",
            onClick = {
                if (newName.trim().length < 3) {
                    state.showToast("نام مشتری را کامل کنید.", ToastKind.Error)
                    return@AppButton
                }
                state.selectCustomer(
                    Customer(
                        id = "c-new-${System.currentTimeMillis()}",
                        name = newName.trim(),
                        phone = newPhone.trim(),
                        address = newAddress.trim(),
                        notes = newNotes.trim()
                    )
                )
            },
            icon = DropIcons.UserPlus,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** سطر انتخاب مشتری (هم برای کش محلی، هم نتایج سرور) */
@Composable
private fun CustomerRow(customer: Customer, debtRial: Long = 0L, onSelect: () -> Unit) {
    val colors = LocalAppColors.current
    // مقدار بدهی از محاسبهٔ محلی (دقیق و تازه) اولویت دارد؛ در غیر این صورت از
    // فیلد balance سرور (که در endpoint مشتریان می‌آید) استفاده می‌شود.
    val displayDebt = when {
        debtRial > 0L -> debtRial
        customer.balance > 0L -> customer.balance
        else -> 0L
    }
    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .webEnter(
                entranceKey = "customer-picker:customer:${customer.id}",
                durationMillis = Motion.SlideMillis,
                fromX = Motion.SlideOffset.dp
            )
            .padding(bottom = 8.dp),
        shape = RoundedCornerShape(Dimens.RadiusControl),
        containerColor = colors.surface2,
        borderColor = Color.Transparent,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(colors.brand800),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = customer.name.take(1),
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = customer.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sub = when {
                    customer.phone.isNotBlank() && customer.address.isNotBlank() ->
                        "${customer.phone.fa()} • ${customer.address}"
                    customer.phone.isNotBlank() -> customer.phone.fa()
                    customer.address.isNotBlank() -> customer.address
                    else -> "بدون شماره"
                }
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (displayDebt > 0L) {
                InfoPill(
                    text = "بدهکار ${displayDebt.moneyRial()}",
                    tint = if (debtRial > 0L) colors.danger else colors.warn,
                    background = if (debtRial > 0L) colors.dangerSoft else colors.warnSoft
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            AppButton(
                text = "انتخاب",
                onClick = onSelect,
                variant = AppButtonVariant.Soft
            )
        }
    }
}
