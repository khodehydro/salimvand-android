package com.hydro.salimvand.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hydro.salimvand.data.LocationOrder
import com.hydro.salimvand.data.ProductSort
import com.hydro.salimvand.data.Shelf
import com.hydro.salimvand.data.StockFilter
import com.hydro.salimvand.ui.icons.DropIcons
import com.hydro.salimvand.ui.theme.Dimens
import com.hydro.salimvand.ui.theme.LocalAppColors
import com.hydro.salimvand.util.fa
import com.hydro.salimvand.util.normalizeDigits

/** گزینهٔ برند با مقدار ارسالی جدا از برچسب نمایشی؛ مقدار سرور معمولاً id است. */
data class ProductFilterOption(val value: String, val label: String)

/** مقدارهای اعمال‌شدهٔ فیلتر محصولات؛ ورودی قیمت به تومان است. */
data class ProductFilterSelection(
    val stockFilter: StockFilter = StockFilter.ALL,
    val shelfFilter: String = "all",
    val brandFilter: String = "all",
    val categoryFilter: String = "all",
    val nameFilter: String = "",
    val minPriceToman: String = "",
    val maxPriceToman: String = "",
    val sort: ProductSort = ProductSort.NAME
)

/**
 * دکمهٔ حذف فیلترها؛ caller فقط وقتی آن را نمایش می‌دهد که فیلتر فعال باشد.
 * زیر سرچ‌باکس و هم‌راستا با آیکون فیلتر قرار می‌گیرد.
 */
@Composable
fun ClearFiltersBar(
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier
                .height(32.dp)
                .clickable(onClick = onClear),
            shape = RoundedCornerShape(8.dp),
            color = Color.Transparent,
            contentColor = colors.primary
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "حذف فیلترها",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * یک dialog برای تمام فیلترهای محصولات. draft تا فشردن «اعمال» فقط در همین
 * کامپوزیشن است؛ بنابراین انصراف دادن هیچ تغییر واقعی در فهرست ایجاد نمی‌کند.
 */
@Composable
fun ProductFilterDialog(
    initial: ProductFilterSelection,
    shelves: List<Shelf>,
    brands: List<ProductFilterOption>,
    categories: List<ProductFilterOption>,
    onDismiss: () -> Unit,
    onApply: (ProductFilterSelection) -> Unit
) {
    val colors = LocalAppColors.current
    var draft by remember { mutableStateOf(initial) }
    val minPrice = priceDigits(draft.minPriceToman).toLongOrNull()
    val maxPrice = priceDigits(draft.maxPriceToman).toLongOrNull()
    val invalidPriceRange = minPrice != null && maxPrice != null && minPrice > maxPrice

    val shelfChoices = buildList {
        add(FilterChoice("all", "همهٔ قفسه‌ها"))
        LocationOrder.sortFlat(shelves).filter { it.isTransferTarget }.forEach { shelf ->
            // مقدار انتخابی برای سرور شناسهٔ مکان است؛ demo بدون id با key می‌ماند.
            val value = shelf.id.ifBlank { shelf.key }
            if (value.isNotBlank()) {
                add(
                    FilterChoice(
                        value = value,
                        label = shelf.name.ifBlank { shelf.code }.fa()
                    )
                )
            }
        }
    }.distinctBy { it.value }
    val brandChoices = buildList {
        add(FilterChoice("all", "همهٔ برندها"))
        brands.filter { it.value.isNotBlank() && it.label.isNotBlank() }
            .distinctBy { it.value }.forEach { brand ->
                add(FilterChoice(brand.value, brand.label))
            }
    }
    val categoryChoices = buildList {
        add(FilterChoice("all", "همهٔ دسته‌ها"))
        categories.filter {
            it.value.isNotBlank() && it.value != "all" && it.label.isNotBlank()
        }.distinctBy { it.value }.forEach { category ->
            add(FilterChoice(category.value, category.label))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "فیلتر و مرتب‌سازی کالاها",
                style = MaterialTheme.typography.titleMedium,
                color = colors.text
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                FilterSectionLabel("موجودی")
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    item {
                        AppFilterChip(
                            text = "همه",
                            selected = draft.stockFilter == StockFilter.ALL,
                            onClick = { draft = draft.copy(stockFilter = StockFilter.ALL) }
                        )
                    }
                    item {
                        AppFilterChip(
                            text = "کمبود موجودی",
                            icon = DropIcons.TrendingDown,
                            selected = draft.stockFilter == StockFilter.LOW,
                            onClick = { draft = draft.copy(stockFilter = StockFilter.LOW) }
                        )
                    }
                    item {
                        AppFilterChip(
                            text = "ناموجود",
                            icon = DropIcons.Error,
                            selected = draft.stockFilter == StockFilter.OUT,
                            onClick = { draft = draft.copy(stockFilter = StockFilter.OUT) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                FilterSectionLabel("دسته‌بندی")
                if (categoryChoices.size > 1) {
                    FilterChoicesRow(
                        choices = categoryChoices,
                        selected = draft.categoryFilter,
                        onSelect = { draft = draft.copy(categoryFilter = it) }
                    )
                } else {
                    Text(
                        text = "دسته‌ای با محصول ثبت نشده است.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.text3
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                FilterSectionLabel("نام کالا")
                AppTextField(
                    value = draft.nameFilter,
                    onValueChange = { draft = draft.copy(nameFilter = it) },
                    placeholder = "مثلاً شمع",
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = colors.surface2
                )

                Spacer(modifier = Modifier.height(12.dp))
                FilterSectionLabel("محدودهٔ قیمت (تومان)")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppTextField(
                        value = draft.minPriceToman,
                        onValueChange = {
                            draft = draft.copy(minPriceToman = priceDigits(it))
                        },
                        label = "حداقل قیمت",
                        placeholder = "بدون حداقل",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                        containerColor = colors.surface2
                    )
                    AppTextField(
                        value = draft.maxPriceToman,
                        onValueChange = {
                            draft = draft.copy(maxPriceToman = priceDigits(it))
                        },
                        label = "حداکثر قیمت",
                        placeholder = "بدون حداکثر",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                        containerColor = colors.surface2
                    )
                }
                if (invalidPriceRange) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = "حداقل قیمت نباید از حداکثر قیمت بیشتر باشد.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.danger
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                FilterSectionLabel("قفسه")
                FilterChoicesRow(
                    choices = shelfChoices,
                    selected = draft.shelfFilter,
                    onSelect = { draft = draft.copy(shelfFilter = it) }
                )

                Spacer(modifier = Modifier.height(12.dp))
                FilterSectionLabel("برند")
                if (brandChoices.size > 1) {
                    FilterChoicesRow(
                        choices = brandChoices,
                        selected = draft.brandFilter,
                        onSelect = { draft = draft.copy(brandFilter = it) }
                    )
                } else {
                    Text(
                        text = "برندی برای انتخاب ثبت نشده است.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.text3
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                FilterSectionLabel("مرتب‌سازی")
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ProductSort.values().forEach { option ->
                        FilterOptionRow(
                            label = option.label,
                            selected = draft.sort == option,
                            onClick = { draft = draft.copy(sort = option) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                TextButton(onClick = { draft = ProductFilterSelection() }) {
                    Text("پاک کردن انتخاب‌ها")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onApply(draft) },
                enabled = !invalidPriceRange
            ) {
                Text("اعمال فیلترها")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
            }
        }
    )
}

@Composable
private fun FilterSectionLabel(text: String) {
    val colors = LocalAppColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(
            fontSize = 12.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.SemiBold
        ),
        color = colors.text2,
        modifier = Modifier.padding(bottom = 7.dp)
    )
}

private data class FilterChoice(val value: String, val label: String)

@Composable
private fun FilterChoicesRow(
    choices: List<FilterChoice>,
    selected: String,
    onSelect: (String) -> Unit
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(vertical = 2.dp)
    ) {
        items(choices, key = { it.value }) { choice ->
            AppFilterChip(
                text = choice.label,
                selected = selected == choice.value,
                onClick = { onSelect(choice.value) }
            )
        }
    }
}

@Composable
private fun FilterOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (selected) DropIcons.CheckCircle else DropIcons.Circle,
            contentDescription = null,
            tint = if (selected) colors.primary else colors.border2,
            modifier = Modifier.size(17.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.primary else colors.text2,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

/** فقط رقم می‌ماند؛ سقف ۱۲ رقم از سرریز عدد در تبدیل تومان به ریال جلوگیری می‌کند. */
private fun priceDigits(value: String): String =
    value.normalizeDigits().filter { it in '0'..'9' }.take(12)
