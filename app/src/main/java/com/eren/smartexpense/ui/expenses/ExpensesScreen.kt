/*
 * ExpensesScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Harcamalar sekmesinin ekranını çizer (HCI ekran 4):
 *     - üstte "Harcamalar" başlığı ve arama ikonu (ikona basınca başlığın yerine arama kutusu açılır)
 *     - kategori çipleri: "Tümü" + her kategori için emojili çip, yatay kaydırılır
 *     - güne göre gruplu liste: "BUGÜN · 25 KASIM", "DÜN · 24 KASIM", "23 KASIM" (yıl, bu yıl değilse eklenir)
 *     - her satır: kategori ikonu, mağaza, "Kategori" ya da "Kategori · ✨ fişten", sağda tutar ve ⋮ menüsü
 *       (Düzenle / Sil)
 *     - hiç harcama yoksa boş ekran (EmptyStateView); süzme/arama sonuçsuzsa sade "Sonuç yok"
 *   Ekran durum bilmez ve veritabanına dokunmaz; ne yapılacağını geri çağırmalarla (callback) dışarıya bildirir.
 *   Sadece seçili kategori, arama yazısı ve arama kutusunun açık olması ekranın kendi küçük durumudur.
 *
 * Ne işe yarar:
 *   Kullanıcı harcamalarını güne göre toplu görür, süzer, arar; düzenler ya da siler. Silme "Emin misin?"
 *   sormaz; Route geri alma bildirimi gösterir. Her satırda görünen ⋮ menüsü var: kaydırarak silme gibi gizli
 *   bir jest gerekmez.
 *
 * Kullandığı dosyalar:
 *   - ExpensesLogic.kt -> groupByDay, filterExpenses, DayLabel
 *   - ui/components/AmountText.kt     -> tutar (göz ikonuyla gizlenir)
 *   - ui/components/CategoryVisuals.kt -> CategoryIcon, emoji()
 *   - ui/states/StateViews.kt         -> EmptyStateView (hiç harcama yokken)
 *   - ui/util/Formatters.kt           -> appLocale, formatDayMonth
 *   - res/values/strings_expenses.xml (+ strings_app.xml, strings.xml'den mevcut metinler)
 *
 * Bu dosyayı kullananlar:
 *   - ui/expenses/ExpensesRoute.kt -> listeyi ve geri çağırmaları verir
 *   - androidTest/.../ui/expenses/ExpensesScreenTest.kt -> ekran testleri
 */
package com.eren.smartexpense.ui.expenses

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.ui.components.AmountText
import com.eren.smartexpense.ui.components.CategoryIcon
import com.eren.smartexpense.ui.components.emoji
import com.eren.smartexpense.ui.states.EmptyStateView
import com.eren.smartexpense.ui.util.appLocale
import com.eren.smartexpense.ui.util.formatDayMonth
import java.time.LocalDate

// today: varsayılanı LocalDate.now(); testler sabit bir gün verebilsin diye parametre.
@Composable
fun ExpensesScreen(
    expenses: List<Expense>,
    onEditExpense: (Long) -> Unit,
    onDeleteExpense: (Expense) -> Unit,
    onScanReceipt: () -> Unit,
    onAddManually: () -> Unit,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
) {
    // Hiç harcama yoksa liste, çipler ve arama anlamsız: sadece boş ekran.
    if (expenses.isEmpty()) {
        EmptyStateView(
            emoji = "🧾",
            title = stringResource(R.string.expenses_placeholder_empty_title),
            message = stringResource(R.string.expenses_placeholder_empty_message),
            primaryLabel = stringResource(R.string.scan_fab),
            onPrimary = onScanReceipt,
            secondaryLabel = stringResource(R.string.add_menu_manual),
            onSecondary = onAddManually,
            modifier = modifier,
        )
        return
    }

    // rememberSaveable: ekran döndürülünce ya da süreç kapatılıp açılınca değer korunur (remember korumaz).
    // Kategoriyi enum yerine adıyla (String?) saklıyoruz: Bundle'a doğrudan yazılabilen basit bir tür.
    var categoryName by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    val selectedCategory = categoryName?.let { Category.valueOf(it) }

    // remember(anahtarlar): anahtarlardan biri değişmedikçe hesaplamayı tekrarlamaz.
    val groups = remember(expenses, selectedCategory, query, today) {
        groupByDay(filterExpenses(expenses, selectedCategory, query), today)
    }

    Column(modifier = modifier.fillMaxSize()) {
        ExpensesHeader(
            searchOpen = searchOpen,
            query = query,
            onQueryChange = { query = it },
            onOpenSearch = { searchOpen = true },
            onCloseSearch = {
                // Arama kapanınca yazı da silinir: görünmeyen bir süzme listeyi boşaltıp şaşırtmasın.
                searchOpen = false
                query = ""
            },
        )
        CategoryChips(selected = selectedCategory, onSelect = { categoryName = it?.name })

        if (groups.isEmpty()) {
            // Süzme ya da arama hiçbir şey bulamadı: sade bir yazı.
            Box(modifier = Modifier.fillMaxSize().padding(top = 48.dp), contentAlignment = Alignment.TopCenter) {
                Text(
                    text = stringResource(R.string.expenses_no_results),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            // contentPadding alt boşluğu: "Fiş tara" butonu (FAB) son satırı kapatmasın.
            LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 96.dp)) {
                groups.forEach { group ->
                    // stickyHeader yerine item: gün başlığı normal satır gibi kayar (sade).
                    // key: Compose satırı kimliğiyle tanır; "day-" öneki satır id'leriyle çakışmasın diye.
                    item(key = "day-${group.date}") {
                        DayHeader(group = group, today = today)
                    }
                    items(group.items, key = { it.id }) { expense ->
                        ExpenseRow(
                            expense = expense,
                            onEdit = { onEditExpense(expense.id) },
                            onDelete = { onDeleteExpense(expense) },
                        )
                    }
                }
            }
        }
    }
}

// Başlık satırı: arama kapalıyken "Harcamalar" + arama ikonu, açıkken arama kutusu + kapat ikonu.
@Composable
private fun ExpensesHeader(
    searchOpen: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (searchOpen) {
            TextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text(stringResource(R.string.expenses_search_hint)) },
                // Klavyedeki ana tuş "Ara" olur.
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            )
            IconButton(onClick = onCloseSearch) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.expenses_search_close))
            }
        } else {
            Text(
                text = stringResource(R.string.nav_expenses),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onOpenSearch) {
                Icon(Icons.Default.Search, contentDescription = stringResource(R.string.expenses_search_description))
            }
        }
    }
}

// Yatay kaydırılan çipler. selected null = "Tümü". Çipin içinde emoji + ad: renk tek başına bilgi taşımaz.
@Composable
private fun CategoryChips(selected: Category?, onSelect: (Category?) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterChip(
                selected = selected == null,
                onClick = { onSelect(null) },
                label = { Text(stringResource(R.string.expenses_filter_all)) },
            )
        }
        // Category.entries: enum'un bütün değerleri, tanım sırasıyla.
        items(Category.entries) { category ->
            FilterChip(
                selected = selected == category,
                onClick = { onSelect(category) },
                label = { Text(category.emoji() + " " + stringResource(category.labelRes)) },
            )
        }
    }
}

// Gün başlığı: "BUGÜN · 25 KASIM", "DÜN · 24 KASIM", "23 KASIM" (bu yıl değilse "23 KASIM 2025").
@Composable
private fun DayHeader(group: DayGroup, today: LocalDate) {
    val locale = appLocale()
    val dayMonth = formatDayMonth(group.date, locale)
    // Yıl sadece başka bir yıla aitse eklenir: bu yılın günlerinde gereksiz kalabalık olmasın.
    val dateText = if (group.date.year == today.year) dayMonth else "$dayMonth ${group.date.year}"
    val text = when (group.label) {
        DayLabel.TODAY -> stringResource(R.string.expenses_day_today, dateText)
        DayLabel.YESTERDAY -> stringResource(R.string.expenses_day_yesterday, dateText)
        DayLabel.OTHER -> dateText
    }
    Text(
        // uppercase(locale): dilin kurallarıyla büyük harf (Türkçede "i" -> "İ").
        text = text.uppercase(locale),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        // Üst boşluk alt boşluktan büyük: başlık kendi satırlarına yakın, önceki güne uzak durur (yakınlık ilkesi).
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
    )
}

@Composable
private fun ExpenseRow(expense: Expense, onEdit: () -> Unit, onDelete: () -> Unit) {
    // Menünün açık olup olmadığı bu satıra özel küçük durum.
    var menuOpen by remember { mutableStateOf(false) }
    val categoryName = stringResource(expense.category.labelRes)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onEdit)
            .padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CategoryIcon(expense.category, size = 44.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(expense.storeName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(
                text = if (expense.fromReceipt) {
                    stringResource(R.string.expenses_row_subtitle_receipt, categoryName)
                } else {
                    categoryName
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Tutar sağda; AmountText eşit genişlikli rakam kullandığı için tutarlar alt alta hizalı durur.
        AmountText(
            amountInKurus = expense.amountInKurus,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
        )
        // Box: DropdownMenu, kendini içinde durduğu öğenin (⋮ düğmesi) altına açar.
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(
                    Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.expenses_row_menu_description, expense.storeName),
                )
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.expenses_menu_edit)) },
                    onClick = {
                        menuOpen = false
                        onEdit()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.expenses_menu_delete)) },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    },
                )
            }
        }
    }
}
