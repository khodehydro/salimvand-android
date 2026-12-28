package com.hydro.salimvand.ui.sheets
import com.hydro.salimvand.ui.icons.DropIcons

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.hydro.salimvand.data.ProductStatus
import com.hydro.salimvand.data.StockMode
import com.hydro.salimvand.data.SyncStatus
import com.hydro.salimvand.state.AppSheetState
import com.hydro.salimvand.state.ToastKind
import com.hydro.salimvand.state.AppState
import com.hydro.salimvand.ui.components.AppButton
import com.hydro.salimvand.ui.components.AppButtonVariant
import com.hydro.salimvand.ui.components.AppCard
import com.hydro.salimvand.ui.components.AppSegmented
import com.hydro.salimvand.ui.components.AppTextField
import com.hydro.salimvand.ui.components.EmptyState
import com.hydro.salimvand.ui.components.IconTile
import com.hydro.salimvand.ui.components.InfoPill
import com.hydro.salimvand.ui.components.SheetHeader
import com.hydro.salimvand.ui.components.StockLevel
import com.hydro.salimvand.ui.components.StockProgress
import com.hydro.salimvand.ui.components.SyncBadge
import com.hydro.salimvand.ui.components.webEnter
import com.hydro.salimvand.ui.icons.categoryIcon
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.ui.theme.Motion
import com.hydro.salimvand.util.dateTimeFa
import com.hydro.salimvand.util.fa
import com.hydro.salimvand.util.money
import com.hydro.salimvand.util.moneyInputFa
import com.hydro.salimvand.util.moneyRial
import com.hydro.salimvand.util.normalizeDigits
import com.hydro.salimvand.util.num

/** جزئیات محصول: نمایش کامل + ویرایش + تاریخچه + عملیات موجودی */
@Composable
fun ProductDetailContent(state: AppState, productId: String) {
    val product = state.productById(productId) ?: return
    val colors = LocalAppColors.current
    val category = state.categoryById(product.categoryId)
    val level = when {
        product.stock <= 0 -> StockLevel.DANGER
        product.stock <= product.minStock -> StockLevel.WARN
        else -> StockLevel.OK
    }
    val fraction = if (product.minStock <= 0) {
        1f
    } else {
        (product.stock.toFloat() / (product.minStock * 3f)).coerceIn(0f, 1f)
    }

    Column {
        SheetHeader(
            title = product.name,
            subtitle = "کد ${product.code.fa()} • ${product.brand}",
            onClose = { state.closeSheet() },
            icon = DropIcons.Box
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InfoPill(
                text = category?.name.orEmpty().ifEmpty { "بدون دسته" },
                icon = categoryIcon(category?.icon ?: com.hydro.salimvand.data.CategoryIcon.ALL)
            )
            InfoPill(
                text = if (product.status == ProductStatus.ACTIVE) "فعال" else "مخفی",
                tint = if (product.status == ProductStatus.ACTIVE) colors.ok else colors.text3,
                background = if (product.status == ProductStatus.ACTIVE) colors.okSoft else colors.surface3
            )
            if (product.isLocalDraft) {
                InfoPill(text = "پیش‌نویس محلی", tint = colors.brand300, background = colors.infoSoft)
            }
            if (product.syncStatus != SyncStatus.NONE) {
                SyncBadge(status = product.syncStatus)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // تصویر کوچک کنار کارت مشخصات؛ لمس تصویر → پیش‌نمایش بزرگ در پاپ‌آپ
        var showImagePreview by remember { mutableStateOf(false) }
        val detailImage = product.imageUrl.ifBlank { product.pendingImagePath }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppCard(modifier = Modifier.weight(1f)) {
                DetailRow(label = "شماره قطعه", value = product.partNumber.ifEmpty { "—" }, productId = productId, fieldKey = "part-number")
                DetailRow(label = "بارکد", value = product.barcode.ifEmpty { "—" }, productId = productId, fieldKey = "barcode")
                DetailRow(label = "قفسه", value = product.shelf.fa().ifEmpty { "—" }, productId = productId, fieldKey = "shelf")
                if (product.basket.isNotBlank()) {
                    DetailRow(label = "سبد", value = product.basket.fa(), productId = productId, fieldKey = "basket")
                }
                if (product.warehouse.isNotBlank()) {
                    DetailRow(label = "انبار", value = product.warehouse.fa(), productId = productId, fieldKey = "warehouse")
                }
                DetailRow(label = "واحد", value = product.unit, productId = productId, fieldKey = "unit")
                DetailRow(label = "برند", value = product.brand.ifEmpty { "—" }, productId = productId, fieldKey = "brand")
                DetailRow(
                    label = if (product.supplierName.contains(" · ")) "تأمین‌کنندگان" else "تأمین‌کننده",
                    value = product.supplierName.ifBlank { "ثبت نشده" },
                    last = true,
                    productId = productId,
                    fieldKey = "supplier"
                )
            }
            if (detailImage.isNotBlank()) {
                AsyncImage(
                    // پیش‌نمایش کوچک: thumb سبک کافی است؛ نسخهٔ کامل در پاپ‌آپ
                    model = product.thumbUrl.ifBlank { detailImage },
                    contentDescription = product.name,
                    modifier = Modifier
                        .size(96.dp)
                        .clip(RoundedCornerShape(Dimens.RadiusControl))
                        .background(colors.surface2)
                        .clickable { showImagePreview = true },
                    contentScale = ContentScale.Crop,
                    placeholder = androidx.compose.ui.res.painterResource(
                        com.hydro.salimvand.R.drawable.product_placeholder
                    ),
                    error = androidx.compose.ui.res.painterResource(
                        com.hydro.salimvand.R.drawable.product_placeholder
                    )
                )
            }
        }

        // پاپ‌آپ تصویر بزرگ: تمام‌عرض، ۱:۱، بدون برش؛ لمس هرجا = بستن
        if (showImagePreview) {
            Dialog(onDismissRequest = { showImagePreview = false }) {
                AsyncImage(
                    model = detailImage,
                    contentDescription = product.name,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(Dimens.RadiusCard))
                        .background(colors.surface2)
                        .clickable { showImagePreview = false },
                    contentScale = ContentScale.Fit,
                    placeholder = androidx.compose.ui.res.painterResource(
                        com.hydro.salimvand.R.drawable.product_placeholder
                    ),
                    error = androidx.compose.ui.res.painterResource(
                        com.hydro.salimvand.R.drawable.product_placeholder
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        AppCard(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "قیمت خرید", style = MaterialTheme.typography.labelSmall, color = colors.text3)
                    Text(
                        text = "${product.buyPrice.moneyRial()} تومان",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.text2
                    )
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(text = "قیمت فروش", style = MaterialTheme.typography.labelSmall, color = colors.text3)
                    Text(
                        text = "${product.sellPrice.moneyRial()} تومان",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text
                    )
                }
            }
            if (product.priceUpdatedAtJalali.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                InfoPill(
                    text = "قیمت فعلی از ${product.priceUpdatedAtJalali}",
                    tint = colors.brand300,
                    background = colors.infoSoft
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            AppButton(
                text = "تاریخچهٔ قیمت فروش",
                onClick = { state.openSheet(AppSheetState.PriceHistory(productId)) },
                icon = DropIcons.History,
                variant = AppButtonVariant.Outline,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            StockProgress(fraction = fraction, level = level)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "موجودی ${product.stock.num()} ${product.unit} • حداقل ${product.minStock.num()}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3
            )
        }

        if (product.description.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Text(text = "توضیحات", style = MaterialTheme.typography.labelMedium, color = colors.text2)
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = product.description, style = MaterialTheme.typography.bodyMedium, color = colors.text)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val isPublishing = state.publishingProductId == productId
        AppButton(
            text = if (isPublishing) "در حال انتشار در کانال‌ها…" else "انتشار محصول در کانال‌ها",
            onClick = { state.publishProductToChannels(productId) },
            icon = DropIcons.Megaphone,
            variant = AppButtonVariant.Soft,
            enabled = !isPublishing && !product.isLocalDraft && !product.id.startsWith("local-"),
            modifier = Modifier.fillMaxWidth()
        )
        if (product.isLocalDraft) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "پس از همگام‌سازی محصول امکان انتشار فراهم می‌شود.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3
            )
        } else {
            state.productPublishFeedbackFor(productId)?.let { feedback ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = feedback,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (feedback.contains("ناموفق") || feedback.contains("خطا")) colors.danger else colors.text2
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppButton(
                text = "ویرایش",
                onClick = { state.openSheet(AppSheetState.EditProduct(productId)) },
                icon = DropIcons.Edit,
                variant = AppButtonVariant.Soft,
                modifier = Modifier.weight(1f)
            )
            AppButton(
                text = "تاریخچهٔ موجودی",
                onClick = { state.openSheet(AppSheetState.Transactions(productId)) },
                icon = DropIcons.History,
                variant = AppButtonVariant.Outline,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppButton(
                text = "دریافت",
                onClick = { state.openSheet(AppSheetState.Stock(productId, StockMode.RECEIVE)) },
                icon = DropIcons.Plus,
                modifier = Modifier.weight(1f)
            )
            AppButton(
                text = "اصلاح",
                onClick = { state.openSheet(AppSheetState.Stock(productId, StockMode.ADJUST)) },
                icon = DropIcons.Minus,
                variant = AppButtonVariant.Soft,
                modifier = Modifier.weight(1f)
            )
            AppButton(
                text = "انتقال",
                onClick = { state.openSheet(AppSheetState.Stock(productId, StockMode.TRANSFER)) },
                icon = DropIcons.Swap,
                variant = AppButtonVariant.Outline,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    last: Boolean = false,
    productId: String,
    fieldKey: String
) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .webEnter(
                entranceKey = "product-detail:${productId}:row:${fieldKey}",
                durationMillis = Motion.SlideMillis,
                fromX = Motion.SlideOffset.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.text3,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
    if (!last) {
        Spacer(modifier = Modifier.height(8.dp))
    }
}

/** ویرایش محصول — کاتالوگ و قیمت فروش با Commandهای رسمی جداگانه ثبت می‌شوند. */
@Composable
fun EditProductContent(state: AppState, productId: String) {
    val product = state.productById(productId) ?: return
    val colors = LocalAppColors.current

    var name by remember(productId) { mutableStateOf(product.name) }
    var partNumber by remember(productId) { mutableStateOf(product.partNumber) }
    var description by remember(productId) { mutableStateOf(product.description) }
    var status by remember(productId) { mutableStateOf(product.status) }
    // ورودی مبلغ برای اپراتور تومان است؛ state دامین و API همچنان ریال دقیق نگه می‌دارند.
    var sellPriceText by remember(productId) {
        mutableStateOf((product.sellPrice / 10L).toString().moneyInputFa())
    }
    var submitted by remember(productId) { mutableStateOf(false) }

    val nameError = submitted && name.trim().length < 3
    val sellPriceRial = sellPriceText.normalizeDigits().filter(Char::isDigit)
        .toLongOrNull()
        ?.let { it * 10L }
    val sellPriceError = submitted && sellPriceRial == null

    Column {
        SheetHeader(
            title = "ویرایش محصول",
            subtitle = product.name,
            onClose = { state.closeSheet() },
            icon = DropIcons.Edit
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (product.isLocalDraft) {
            InfoPill(
                text = "این محصول هنوز در صف ایجاد است؛ ویرایش روی همان عملیات ادغام می‌شود.",
                tint = colors.brand300,
                background = colors.infoSoft
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        AppTextField(
            value = name,
            onValueChange = { name = it },
            label = "نام محصول",
            isError = nameError,
            errorText = "نام محصول باید حداقل ۳ حرف باشد."
        )
        Spacer(modifier = Modifier.height(8.dp))
        AppTextField(
            value = partNumber,
            onValueChange = { partNumber = it },
            label = "شماره قطعه"
        )
        Spacer(modifier = Modifier.height(8.dp))
        AppCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(10.dp)) {
            Text(
                text = "قیمت فروش",
                style = MaterialTheme.typography.labelMedium,
                color = colors.text2
            )
            Spacer(modifier = Modifier.height(6.dp))
            AppTextField(
                value = sellPriceText,
                onValueChange = { sellPriceText = it.moneyInputFa() },
                label = "قیمت فروش (تومان)",
                placeholder = "مثال: ۲۵۰٬۰۰۰",
                keyboardType = KeyboardType.Number,
                isError = sellPriceError,
                errorText = "قیمت فروش را با رقم وارد کنید."
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = "با تغییر واقعی قیمت، سرور زمان مؤثر را خودکار ثبت می‌کند و در تاریخچه قابل مشاهده است.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.text3
            )
            if (product.priceUpdatedAtJalali.isNotBlank()) {
                Spacer(modifier = Modifier.height(5.dp))
                InfoPill(
                    text = "قیمت فعلی از ${product.priceUpdatedAtJalali}",
                    tint = colors.brand300,
                    background = colors.infoSoft
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        AppTextField(
            value = description,
            onValueChange = { description = it },
            label = "توضیحات",
            singleLine = false,
            maxLines = 3
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(text = "وضعیت نمایش", style = MaterialTheme.typography.labelMedium, color = colors.text2)
        Spacer(modifier = Modifier.height(6.dp))
        AppSegmented(
            items = listOf(ProductStatus.ACTIVE to "فعال", ProductStatus.HIDDEN to "مخفی"),
            selected = status,
            onSelect = { status = it },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "موجودی فقط با عملیات دریافت/اصلاح و قفسه/سبد فقط با انتقال تغییر می‌کند.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.text3
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppButton(
                text = "انصراف",
                onClick = { state.closeSheet() },
                variant = AppButtonVariant.Outline,
                modifier = Modifier.weight(1f)
            )
            AppButton(
                text = "ثبت ویرایش",
                onClick = {
                    submitted = true
                    if (name.trim().length < 3 || sellPriceRial == null) return@AppButton
                    val fields = mutableMapOf<String, String>()
                    if (name.trim() != product.name) fields["name"] = name.trim()
                    if (partNumber.trim() != product.partNumber) fields["partNumber"] = partNumber.trim()
                    val newStatus = if (status == ProductStatus.ACTIVE) "active" else "hidden"
                    val oldStatus = if (product.status == ProductStatus.ACTIVE) "active" else "hidden"
                    if (newStatus != oldStatus) fields["status"] = newStatus
                    if (description.trim() != product.description) fields["description"] = description.trim()
                    val priceChanged = sellPriceRial != product.sellPrice
                    if (fields.isEmpty() && !priceChanged) {
                        state.showToast("تغییری برای ثبت وجود ندارد.")
                        return@AppButton
                    }
                    if (state.updateProductOnServer(productId, fields, sellPriceRial)) {
                        state.closeSheet()
                    }
                },
                icon = DropIcons.Edit,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** تاریخچهٔ تغییرهای قیمت فروش؛ برای کنترل افزایش قیمت‌ها در طول زمان. */
@Composable
fun PriceHistoryContent(state: AppState, productId: String) {
    val colors = LocalAppColors.current
    LaunchedEffect(productId) { state.loadPriceHistory(productId) }

    Column {
        SheetHeader(
            title = "تاریخچهٔ قیمت فروش",
            subtitle = state.priceHistoryTitle.ifBlank { "روند قیمت این کالا" },
            onClose = { state.closeSheet() },
            icon = DropIcons.History
        )
        Spacer(modifier = Modifier.height(12.dp))

        when {
            state.priceHistoryLoading -> {
                repeat(3) {
                    AppCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.65f)
                                .height(14.dp)
                                .clip(RoundedCornerShape(Dimens.RadiusBadge))
                                .background(colors.surface3)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.42f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(Dimens.RadiusBadge))
                                .background(colors.surface3)
                        )
                    }
                }
            }
            state.productPriceHistory.isEmpty() -> {
                EmptyState(
                    entranceKey = "product-detail:${productId}:price-history-empty",
                    icon = DropIcons.History,
                    message = "تغییر قیمتی ثبت نشده است.",
                    hint = "هر تغییر واقعی قیمت فروش، پس از تأیید سرور در این بخش ثبت می‌شود."
                )
            }
            else -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.productPriceHistory.forEach { entry ->
                        AppCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(Dimens.RadiusControl),
                            containerColor = colors.surface2,
                            borderColor = Color.Transparent,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "قیمت فروش جدید",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.text3
                                    )
                                    Text(
                                        text = "${entry.newSalePrice.moneyRial()} تومان",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.text
                                    )
                                }
                                InfoPill(
                                    text = priceHistorySourceLabel(entry.source),
                                    tint = colors.brand300,
                                    background = colors.infoSoft
                                )
                            }
                            if (entry.oldSalePrice != null) {
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = "قیمت پیشین: ${entry.oldSalePrice.moneyRial()} تومان",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.text2
                                )
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = entry.changedAtJalali,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.text3,
                                    modifier = Modifier.weight(1f)
                                )
                                if (entry.userName.isNotBlank()) {
                                    Text(
                                        text = entry.userName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.text3,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun priceHistorySourceLabel(source: String): String = when (source.trim().lowercase()) {
    "android" -> "اپلیکیشن"
    "panel" -> "پنل"
    "import" -> "ورود اطلاعات"
    else -> "ثبت‌شده"
}

/** تاریخچهٔ تغییرات یک قلم موجودی (از سرور) */
@Composable
fun TransactionsContent(state: AppState, productId: String) {
    val colors = LocalAppColors.current
    LaunchedEffect(productId) { state.loadTransactions(productId) }

    Column {
        SheetHeader(
            title = "تاریخچهٔ موجودی",
            subtitle = state.transactionsTitle.ifBlank { "تغییرات ثبت‌شده در سرور" },
            onClose = { state.closeSheet() },
            icon = DropIcons.History
        )

        Spacer(modifier = Modifier.height(12.dp))

        when {
            state.transactionsLoading -> {
                repeat(3) {
                    AppCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.6f)
                                .height(13.dp)
                                .clip(RoundedCornerShape(Dimens.RadiusBadge))
                                .background(colors.surface3)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.4f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(Dimens.RadiusBadge))
                                .background(colors.surface3)
                        )
                    }
                }
            }
            state.productTransactions.isEmpty() -> {
                EmptyState(
                    entranceKey = "product-detail:${productId}:transactions-empty",
                    icon = DropIcons.History,
                    message = "تاریخچه‌ای ثبت نشده است.",
                    hint = "تغییرات موجودی این کالا پس از ثبت در سرور اینجا دیده می‌شود."
                )
            }
            else -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.productTransactions.forEach { tx ->
                        AppCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .webEnter(
                                    entranceKey = "product-detail:${productId}:transaction:${tx.id.ifBlank { tx.createdAt.toString() }}",
                                    durationMillis = Motion.SlideMillis,
                                    fromX = Motion.SlideOffset.dp
                                ),
                            shape = RoundedCornerShape(Dimens.RadiusControl),
                            containerColor = colors.surface2,
                            borderColor = Color.Transparent,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                InfoPill(text = tx.typeFa)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = tx.createdAt.dateTimeFa(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.text3,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = (if (tx.quantity >= 0) "+" else "") + tx.quantity.num(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (tx.quantity >= 0) colors.ok else colors.danger
                                )
                            }
                            if (tx.reason.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = tx.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.text2,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (tx.balance != null) {
                                    Text(
                                        text = "مانده: ${tx.balance.num()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.text3,
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                                if (tx.actor.isNotBlank()) {
                                    Text(
                                        text = tx.actor,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.text3
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** جست‌وجو با بارکد: اول کش محلی، بعد سرور */
@Composable
fun BarcodeContent(state: AppState) {
    val colors = LocalAppColors.current
    var code by remember { mutableStateOf(state.barcodeLastQuery) }
    // نتیجهٔ lookupBarcode قبل از باز شدن این شیت تنظیم شده است؛ پاک کردن آن
    // در LaunchedEffect نتیجهٔ اسکن محلی را بلافاصله از بین می‌برد.

    Column {
        SheetHeader(
            title = "جست‌وجو با بارکد",
            subtitle = "بارکد کالا را وارد کنید یا با دوربین اسکن کنید",
            onClose = { state.closeSheet() },
            icon = DropIcons.Scan
        )

        Spacer(modifier = Modifier.height(12.dp))

        AppTextField(
            value = code,
            onValueChange = { code = it },
            placeholder = "مثال: 6260001000014",
            leadingIcon = DropIcons.Scan,
            keyboardType = KeyboardType.Number,
            onDone = { state.lookupBarcode(code) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        AppButton(
            text = "اسکن با دوربین گوشی",
            onClick = { state.startBarcodeScan(AppState.BarcodeScanMode.LOOKUP) },
            icon = DropIcons.Scan,
            variant = AppButtonVariant.Soft,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        AppButton(
            text = if (state.barcodeLoading) "در حال جست‌وجو…" else "جست‌وجو",
            onClick = { state.lookupBarcode(code) },
            icon = DropIcons.Search,
            enabled = code.trim().isNotEmpty() && !state.barcodeLoading,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        state.barcodeError?.let { error ->
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.danger
            )
        }

        state.barcodeResult?.let { product ->
            AppCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .webEnter(
                        entranceKey = "barcode:product:${product.id}",
                        durationMillis = Motion.SlideMillis,
                        fromX = Motion.SlideOffset.dp
                    ),
                shape = RoundedCornerShape(Dimens.RadiusControl)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(
                        icon = categoryIcon(
                            state.categoryById(product.categoryId)?.icon
                                ?: com.hydro.salimvand.data.CategoryIcon.ALL
                        ),
                        size = 33.dp,
                        iconSize = 17.dp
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
                            text = "${product.sellPrice.moneyRial()} تومان • موجودی ${product.stock.num()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.text3
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppButton(
                        text = "مشاهده",
                        onClick = { state.openSheet(AppSheetState.ProductDetail(product.id)) },
                        variant = AppButtonVariant.Soft,
                        modifier = Modifier.weight(1f)
                    )
                    AppButton(
                        text = "افزودن به فاکتور",
                        onClick = {
                            state.addToCart(product)
                            state.showToast("«${product.name}» به فاکتور اضافه شد.", ToastKind.Success)
                            state.closeSheet()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
