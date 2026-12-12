/*
 * ExpensesScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Harcamalar sekmesinin ekranını çizer (HCI ekran 4):
 *     - üstte "Harcamalar" başlığı ve arama ikonu (ikona basınca başlığın yerine arama kutusu açılır)
 *     - kategori çipleri: "Tümü" + her kategori için emojili çip, yatay kaydırılır
 *     - güne göre gruplu liste: "BUGÜN · 25 KASIM", "DÜN · 24 KASIM", "23 KASIM" (yıl, bu yıl değilse eklenir)
 *     - her satır: (yeni kaydedildiyse açık renk yuvarlak zeminle vurgulu) kategori ikonu, mağaza, "Kategori" ya da "Kategori · ✨ fişten", sağda tutar ve ⋮ menüsü
 *       (Düzenle / Sil)
 *     - hiç harcama yoksa boş ekran (EmptyStateView); süzme/arama sonuçsuzsa sade "Sonuç yok"
 *   Ekran durum bilmez ve veritabanına dokunmaz; ne yapılacağını geri çağırmalarla (callback) dışarıya bildirir.
 *   Sadece seçili kategori, arama yazısı ve arama kutusunun açık olması ekranın kendi küçük durumudur.
 *
 * Ne işe yarar:
 *   Kullanıcı harcamalarını güne göre toplu görür, süzer, arar; düzenler ya da siler. Silme "Emin misin?"
 *   sormaz; ViewModel geri alma bildirimini gösterir. Her satırda görünen ⋮ menüsü var: kaydırarak silme gibi gizli
 *   bir jest gerekmez.
 *
 * Kullandığı dosyalar:
 *   - ExpensesLogic.kt -> groupByDay, filterExpenses, DayLabel
 *   - ui/components/AmountText.kt     -> tutar (göz ikonuyla gizlenir)
 *   - ui/components/CategoryVisuals.kt -> CategoryIcon, icon()
 *   - ui/states/StateViews.kt         -> EmptyStateView (hiç harcama yokken)
 *   - ui/components/FabSpacing.kt     -> FabContentBottomPadding (listenin altı FAB'ın altında kalmasın)
 *   - ui/theme/Theme.kt               -> extraColors.text2 (ikinci, soluk yazı rengi)
 *   - ui/util/Formatters.kt           -> appLocale, formatDayMonth
 *   - subscriptionsContent (ExpensesRoute verir; ui/subscriptions/SubscriptionsRoute) -> "Abonelikler" görünümü
 *   - res/values/strings_expenses.xml (+ strings_app.xml ve strings.xml'den mevcut metinler; boş durumun
 *     butonları Ana sayfayla aynı: strings_home.xml'deki home_empty_scan / home_empty_manual)
 *
 * Bu dosyayı kullananlar:
 *   - ui/expenses/ExpensesRoute.kt -> listeyi, geri çağırmaları ve vurgulanacak satırın id'sini verir
 *   - androidTest/.../ui/expenses/ExpensesScreenTest.kt -> ekran testleri
 */
package com.eren.smartexpense.ui.expenses

import com.eren.smartexpense.ui.components.categoryInk
import androidx.compose.foundation.layout.size
import com.eren.smartexpense.ui.components.AppIcons
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import com.eren.smartexpense.ui.components.FabContentBottomPadding
import com.eren.smartexpense.ui.components.icon
import com.eren.smartexpense.ui.states.EmptyStateView
import com.eren.smartexpense.ui.theme.extraColors
import com.eren.smartexpense.ui.util.appLocale
import com.eren.smartexpense.ui.util.formatDayMonth
import com.eren.smartexpense.ui.util.formatFullDate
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
    // Vurgulanacak (yeni kaydedilen) harcamanın id'si; null = hiçbiri. ExpensesRoute'tan gelir.
    // O satır açık renkli (primaryContainer) yuvarlak bir zeminle işaretlenir; satır görünmüyorsa liste ona kayar.
    highlightedExpenseId: Long? = null,
    // Abonelikler görünümü (null = abonelik özelliği yok, ekran eskisi gibi). Doluysa başlığın altında
    // "Harcamalar | Abonelikler" anahtarı çıkar; Abonelikler seçilince bu içerik çizilir.
    subscriptionsContent: (@Composable (Modifier) -> Unit)? = null,
) {
    // Hangi yan seçili: false = Harcamalar (varsayılan), true = Abonelikler.
    var showSubscriptions by rememberSaveable { mutableStateOf(false) }
    // Ana sayfadan "Tümü ›" ile gelindiyse Abonelikler görünümünü seç ve isteği tüket.
    LaunchedEffect(ExpensesViewRequest.showSubscriptions) {
        if (ExpensesViewRequest.showSubscriptions) {
            showSubscriptions = true
            ExpensesViewRequest.showSubscriptions = false
        }
    }
    val viewSwitch: (@Composable () -> Unit)? = subscriptionsContent?.let {
        { ViewSwitch(subscriptionsSelected = showSubscriptions, onChange = { showSubscriptions = it }) }
    }
    if (subscriptionsContent != null && showSubscriptions) {
        Column(modifier = modifier.fillMaxSize()) {
            ScreenTitle()
            viewSwitch?.invoke()
            subscriptionsContent(Modifier.weight(1f))
        }
        return
    }

    // rememberSaveable: ekran döndürülünce ya da süreç kapatılıp açılınca değer korunur (remember korumaz).
    // Kategoriyi enum yerine adıyla (String?) saklıyoruz: Bundle'a doğrudan yazılabilen basit bir tür.
    // Bu durumlar erken return'den ÖNCE: liste boşalıp dolunca (ör. son harcama silinip GERİ AL) seçimler kaybolmasın.
    var categoryName by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    // runCatching: valueOf bilinmeyen bir ad görürse hata fırlatır; yakalayıp null (= Tümü) sayıyoruz.
    val selectedCategory = categoryName?.let { name -> runCatching { Category.valueOf(name) }.getOrNull() }

    // Hiç harcama yoksa liste, çipler ve arama anlamsız: sadece boş ekran.
    if (expenses.isEmpty()) {
        Column(modifier = modifier.fillMaxSize()) {
            if (viewSwitch != null) {
                ScreenTitle()
                viewSwitch()
            }
        EmptyStateView(
            icon = AppIcons.Receipt,
            title = stringResource(R.string.expenses_placeholder_empty_title),
            message = stringResource(R.string.expenses_placeholder_empty_message),
            // Butonlar Ana sayfanın boş durumuyla aynı yazıları kullanır ("İlk fişini tara" / "Elle ekle"):
            // aynı iş iki ekranda iki farklı adla anılmasın.
            primaryLabel = stringResource(R.string.home_empty_scan),
            primaryIcon = AppIcons.Camera,
            secondaryIcon = AppIcons.Pencil,
            onPrimary = onScanReceipt,
            secondaryLabel = stringResource(R.string.home_empty_manual),
            onSecondary = onAddManually,
            modifier = Modifier.weight(1f),
        )
        }
        return
    }

    // BackHandler: arama açıkken geri tuşu önce aramayı kapatır (sekmeden çıkmaz).
    BackHandler(enabled = searchOpen) {
        searchOpen = false
        query = ""
    }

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
        viewSwitch?.invoke()
        CategoryChips(selected = selectedCategory, onSelect = { categoryName = it?.name })

        if (groups.isEmpty()) {
            // Süzme ya da arama hiçbir şey bulamadı: sade bir yazı.
            Box(modifier = Modifier.fillMaxSize().padding(top = 48.dp), contentAlignment = Alignment.TopCenter) {
                Text(
                    text = stringResource(R.string.expenses_no_results),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.extraColors.text2,
                )
            }
        } else {
            // contentPadding alt boşluğu: "Fiş tara" butonu (FAB) son satırı kapatmasın (ortak sabit, FabSpacing.kt).
            // LazyListState: listenin kaydırma durumu; kodla belirli bir satıra kaydırmak için gerekir.
            val listState = rememberLazyListState()
            // LaunchedEffect(anahtar): anahtar değişince bir kez çalışır. Vurgulu satır ekranda değilse
            // (ör. liste uzun, satır aşağıda) o satıra kayar; satır zaten görünüyorsa dokunmaz.
            // found dışarıda, her çizimde güncel listeden hesaplanır: yeni satır Room'dan bir kare geç gelirse
            // found -1'den gerçek sıraya değişir ve efekt (anahtarı found olduğu için) yeniden çalışır.
            var found = -1
            if (highlightedExpenseId != null) {
                var index = 0
                for (group in groups) {
                    index++ // gün başlığı da listede bir öğedir
                    val position = group.items.indexOfFirst { it.id == highlightedExpenseId }
                    if (position >= 0) {
                        found = index + position
                        break
                    }
                    index += group.items.size
                }
            }
            LaunchedEffect(highlightedExpenseId, found) {
                val isVisible = listState.layoutInfo.visibleItemsInfo.any { it.index == found }
                if (found >= 0 && !isVisible) listState.animateScrollToItem(found)
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = FabContentBottomPadding),
            ) {
                groups.forEach { group ->
                    // stickyHeader yerine item: gün başlığı normal satır gibi kayar (sade).
                    // key: Compose satırı kimliğiyle tanır; "day-" öneki satır id'leriyle çakışmasın diye.
                    item(key = "day-${group.date}") {
                        DayHeader(group = group, today = today)
                    }
                    items(group.items, key = { it.id }) { expense ->
                        ExpenseRow(
                            expense = expense,
                            highlighted = expense.id == highlightedExpenseId,
                            onEdit = { onEditExpense(expense.id) },
                            onDelete = { onDeleteExpense(expense) },
                        )
                    }
                }
            }
        }
    }
}

// Sadece başlık ("Harcamalar"): Abonelikler görünümünde arama yok, o yüzden ExpensesHeader yerine bu.
@Composable
private fun ScreenTitle() {
    Text(
        text = stringResource(R.string.nav_expenses),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).semantics { heading() },
    )
}

// "Harcamalar | Abonelikler" iki seçenekli anahtar (M3 SingleChoiceSegmentedButtonRow).
@Composable
private fun ViewSwitch(subscriptionsSelected: Boolean, onChange: (Boolean) -> Unit) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        SegmentedButton(
            selected = !subscriptionsSelected,
            onClick = { onChange(false) },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            modifier = Modifier.testTag("segment_expenses"),
        ) { Text(stringResource(R.string.subs_segment_expenses)) }
        SegmentedButton(
            selected = subscriptionsSelected,
            onClick = { onChange(true) },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            modifier = Modifier.testTag("segment_subscriptions"),
        ) { Text(stringResource(R.string.subs_segment_subscriptions)) }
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
    // FocusRequester: bir alana "odaklan" (klavye açılsın, yazı oraya gitsin) diyebilmenin kolu.
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (searchOpen) {
            // LaunchedEffect(Unit): arama kutusu ekrana geldiğinde bir kez çalışır; kutuya odaklanır.
            LaunchedEffect(Unit) { focusRequester.requestFocus() }
            TextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f).focusRequester(focusRequester),
                singleLine = true,
                placeholder = { Text(stringResource(R.string.expenses_search_hint)) },
                // Klavyedeki ana tuş "Ara" olur.
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                // "Ara" tuşuna basınca odak bırakılır, klavye kapanır; süzme zaten yazdıkça uygulanıyor.
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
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
                // heading(): ekran okuyucu bunu sayfa başlığı olarak tanır (diğer ekranların başlıkları gibi).
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            // Taslaktaki gibi yuvarlak, surfaceVariant zeminli arama düğmesi.
            IconButton(
                onClick = onOpenSearch,
                modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
            ) {
                Icon(Icons.Default.Search, contentDescription = stringResource(R.string.expenses_search_description))
            }
        }
    }
}

// Yatay kaydırılan çipler. selected null = "Tümü". Çipin içinde ikon + ad: renk tek başına bilgi taşımaz.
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
                label = { Text(stringResource(category.labelRes)) },
                leadingIcon = {
                    Icon(category.icon(), contentDescription = null, tint = categoryInk(category), modifier = Modifier.size(18.dp))
                },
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
    val dateText = if (group.date.year == today.year) dayMonth else formatFullDate(group.date, locale)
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
        color = MaterialTheme.extraColors.text2,
        // Üst boşluk alt boşluktan büyük: başlık kendi satırlarına yakın, önceki güne uzak durur (yakınlık ilkesi).
        // semantics { heading() }: ekran okuyucuya "bu bir başlık" der; kullanıcı başlıktan başlığa atlayabilir.
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp)
            .semantics { heading() },
    )
}

@Composable
private fun ExpenseRow(expense: Expense, highlighted: Boolean, onEdit: () -> Unit, onDelete: () -> Unit) {
    // Menünün açık olup olmadığı bu satıra özel küçük durum.
    var menuOpen by remember { mutableStateOf(false) }
    val categoryName = stringResource(expense.category.labelRes)
    // animateColorAsState: renk bir anda değişmez, yumuşakça açılıp kapanır (vurgu belirir ve söner).
    val highlightColor by animateColorAsState(
        targetValue = if (highlighted) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        label = "expenseHighlight",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // Yatay 8 dp iç boşluk: vurgu zemini ekran kenarlarına yapışmasın (taslaktaki gibi).
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(highlightColor)
            // testTag: cihaz testi vurgulu satırı bu etiketten ayırt eder.
            .testTag(if (highlighted) "expense_row_highlighted" else "expense_row")
            .heightIn(min = 64.dp)
            // onClickLabel: ekran okuyucu "iki kez dokun: Düzenle" diye söyler.
            .clickable(onClickLabel = stringResource(R.string.expenses_menu_edit), onClick = onEdit)
            .padding(start = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CategoryIcon(expense.category, size = 44.dp)
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(expense.storeName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                if (expense.subscriptionId != null) {
                    // Aboneliğin kendiliğinden eklediği harcama: mağaza adının yanında küçük tekrar ikonu.
                    val subscriptionDescription = stringResource(R.string.subs_marker_description)
                    Icon(
                        AppIcons.Repeat,
                        contentDescription = subscriptionDescription,
                        modifier = Modifier.padding(start = 6.dp).size(14.dp),
                    )
                }
            }
            Text(
                text = if (expense.fromReceipt) {
                    stringResource(R.string.expenses_row_subtitle_receipt, categoryName)
                } else {
                    categoryName
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.extraColors.text2,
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
