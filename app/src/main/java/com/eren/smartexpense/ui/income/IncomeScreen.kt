/*
 * IncomeScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Gelir – Gider sayfasını çizer. En üstte "Gelir | Gider" seçimi var:
 *     - Gelir: yeşil "Bu ay toplam gelir" kutusu, "Düzenli gelirler" ve "Bu ayki tek seferlik" bölümleri,
 *       sağ altta "Gelir ekle" düğmesi. Satıra dokununca düzenleme formu açılır.
 *     - Gider: bu ayın özeti. Kırmızı "Bu ay toplam gider" kutusu (gelire oranı ve kalan), kategorilere göre
 *       dağılım, bu ayın giderleri (dokununca harcama düzenleme formu) ve "Tüm harcamalar ›" bağlantısı.
 *       Gider eklemek için ayrı düğme yok: bunu alt çubuğun ortasındaki tarama düğmesi yapıyor.
 *
 * Ne işe yarar:
 *   Sadece çizer ve olayları dışarı bildirir (onSave.../onDelete...); veriyi IncomeRoute verir.
 *   Borçlarım sayfasıyla (ui/debts/DebtsScreen.kt) aynı düzen.
 *
 * Kullandığı dosyalar:
 *   - ui/income/IncomeViewModel.kt (IncomeUiState), ui/income/IncomeEditorDialog.kt (form)
 *   - ui/components/SubPageScaffold.kt, AmountText.kt, ui/states/StateViews.kt (EmptyStateView)
 *   - ui/subscriptions/SubscriptionsScreen.kt (IconTile)
 *
 * Bu dosyayı kullananlar:
 *   - ui/income/IncomeRoute.kt, androidTest/.../IncomeScreenTest.kt
 */
package com.eren.smartexpense.ui.income

import com.eren.smartexpense.ui.components.categoryInk
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import com.eren.smartexpense.ui.components.AppIcons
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Income
import com.eren.smartexpense.data.model.RecurringIncome
import com.eren.smartexpense.ui.components.AmountText
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.components.SubPageScaffold
import com.eren.smartexpense.ui.components.maskedAmount
import com.eren.smartexpense.ui.states.EmptyStateView
import com.eren.smartexpense.ui.subscriptions.IconTile
import com.eren.smartexpense.ui.theme.extraColors
import com.eren.smartexpense.ui.util.formatDayMonth
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.ui.components.CategoryIcon
import com.eren.smartexpense.ui.components.categoryColor
import com.eren.smartexpense.ui.components.icon
import com.eren.smartexpense.ui.util.appLocale
import java.text.NumberFormat

// Açık form yok / yeni ya da düzenlenen düzenli gelir / yeni ya da düzenlenen tek seferlik gelir.
// Saklanabilir (rememberSaveable) olsun diye düz sayı tutuyoruz.
private const val FORM_NONE = 0
private const val FORM_NEW = 1
private const val FORM_EDIT_RECURRING = 2
private const val FORM_EDIT_ONE_TIME = 3

@Composable
fun IncomeScreen(
    state: IncomeUiState?,
    amountsHidden: Boolean,
    onSaveRecurring: (RecurringIncome) -> Unit,
    onSaveOneTime: (Income) -> Unit,
    onDeleteRecurring: (RecurringIncome) -> Unit,
    onDeleteOneTime: (Income) -> Unit,
    onBack: () -> Unit,
    // "+ Ek ödeme" (düzenli gelir satırında): şablonun id'si, ad, tutar.
    onAddExtra: (recurringId: Long, name: String, amountInKurus: Long) -> Unit = { _, _, _ -> },
    // Gider tarafı: satıra dokununca harcamanın düzenleme formu; "Tüm harcamalar ›" -> Harcamalar sekmesi.
    onEditExpense: (Long) -> Unit = {},
    onOpenExpenses: () -> Unit = {},
) {
    CompositionLocalProvider(LocalAmountsHidden provides amountsHidden) {
        var form by rememberSaveable { mutableStateOf(FORM_NONE) }
        var editingId by rememberSaveable { mutableLongStateOf(0L) }
        // Ek ödeme penceresi hangi düzenli gelir için açık (0 = kapalı).
        var extraForId by rememberSaveable { mutableLongStateOf(0L) }
        // Üstteki seçim: false = Gelir (varsayılan, kart "Gelir – Gider" diye başlıyor), true = Gider.
        var showExpenses by rememberSaveable { mutableStateOf(false) }
        val openAdd = {
            editingId = 0L
            form = FORM_NEW
        }

        SubPageScaffold(title = stringResource(R.string.income_expense_title), onBack = onBack) { padding ->
            Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (state != null) IncomeExpenseSwitch(showExpenses = showExpenses, onChange = { showExpenses = it })
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                if (state != null && showExpenses) {
                    ExpenseSummary(state = state, onEditExpense = onEditExpense, onOpenExpenses = onOpenExpenses)
                } else if (state != null) {
                    if (state.recurring.isEmpty() && state.oneTimeThisMonth.isEmpty() && state.monthTotalInKurus == 0L) {
                        EmptyStateView(
                            icon = AppIcons.Wallet,
                            title = stringResource(R.string.income_empty_title),
                            message = stringResource(R.string.income_empty_message),
                            primaryLabel = stringResource(R.string.income_add),
                            onPrimary = openAdd,
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 96.dp),
                        ) {
                            item(key = "total") { MonthTotalCard(state.monthTotalInKurus) }
                            item(key = "h_recurring") { SectionHeader(stringResource(R.string.income_section_recurring)) }
                            items(state.recurring, key = { "r${it.id}" }) { r ->
                                IncomeRow(
                                    name = r.name,
                                    detail = stringResource(R.string.income_row_recurring, maskedAmount(r.amountInKurus), r.dayOfMonth),
                                    onExtra = { extraForId = r.id },
                                ) {
                                    editingId = r.id
                                    form = FORM_EDIT_RECURRING
                                }
                            }
                            item(key = "h_one_time") { SectionHeader(stringResource(R.string.income_section_one_time)) }
                            if (state.oneTimeThisMonth.isEmpty()) {
                                item(key = "none") {
                                    Text(
                                        text = stringResource(R.string.income_none_one_time),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.extraColors.text2,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                    )
                                }
                            }
                            items(state.oneTimeThisMonth, key = { "o${it.id}" }) { i ->
                                IncomeRow(
                                    name = i.name,
                                    detail = stringResource(R.string.income_row_one_time, maskedAmount(i.amountInKurus), formatDayMonth(i.date)),
                                ) {
                                    editingId = i.id
                                    form = FORM_EDIT_ONE_TIME
                                }
                            }
                        }
                        ExtendedFloatingActionButton(
                            onClick = openAdd,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(16.dp)
                                .testTag("income_add_fab"),
                        ) {
                            Text(stringResource(R.string.income_add))
                        }
                    }
                }
            }
            } // Column
        }

        if (extraForId != 0L) {
            IncomeExtraDialog(
                onSave = { name, kurus -> onAddExtra(extraForId, name, kurus); extraForId = 0L },
                onDismiss = { extraForId = 0L },
            )
        }

        val close = { form = FORM_NONE }
        when (form) {
            FORM_NEW -> IncomeEditorDialog(
                initialRecurring = null,
                initialOneTime = null,
                onSaveRecurring = { close(); onSaveRecurring(it) },
                onSaveOneTime = { close(); onSaveOneTime(it) },
                onDeleteRecurring = {},
                onDeleteOneTime = {},
                onDismiss = close,
            )
            FORM_EDIT_RECURRING, FORM_EDIT_ONE_TIME -> {
                val recurring = state?.recurring?.firstOrNull { it.id == editingId }
                    ?.takeIf { form == FORM_EDIT_RECURRING }
                val oneTime = state?.oneTimeThisMonth?.firstOrNull { it.id == editingId }
                    ?.takeIf { form == FORM_EDIT_ONE_TIME }
                // Düzenlenen satır arada silindiyse formu kapat; state null ise liste henüz gelmedi, bekle.
                if (state != null && recurring == null && oneTime == null) {
                    form = FORM_NONE
                } else if (recurring != null || oneTime != null) {
                    IncomeEditorDialog(
                        initialRecurring = recurring,
                        initialOneTime = oneTime,
                        onSaveRecurring = { close(); onSaveRecurring(it) },
                        onSaveOneTime = { close(); onSaveOneTime(it) },
                        onDeleteRecurring = { close(); onDeleteRecurring(it) },
                        onDeleteOneTime = { close(); onDeleteOneTime(it) },
                        onDismiss = close,
                    )
                }
            }
        }
    }
}

// Üstteki yeşil kutu: "Bu ay toplam gelir ₺X". Yeşil: bu uygulamada "down" rengi iyi haberdir.
@Composable
private fun MonthTotalCard(totalInKurus: Long) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.extraColors.downContainer),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.income_month_total_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.extraColors.down,
            )
            AmountText(
                amountInKurus = totalInKurus,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.extraColors.down,
                modifier = Modifier.testTag("income_month_total"),
            )
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.extraColors.text2,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

// Tek satır: para emojisi, ad, ayrıntı (tutar + gün/tarih).
@Composable
private fun IncomeRow(name: String, detail: String, onExtra: (() -> Unit)? = null, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .testTag("income_row")
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconTile(icon = AppIcons.Wallet, size = 44)
        Column(modifier = Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(text = detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.extraColors.text2)
        }
        // Sadece düzenli gelir satırlarında: maaşın yanına prim/ek ödeme ekler.
        if (onExtra != null) {
            TextButton(onClick = onExtra, modifier = Modifier.testTag("income_extra_button")) {
                Text(stringResource(R.string.income_extra_add))
            }
        }
    }
}

// "Gelir | Gider" iki seçenekli anahtar (Harcamalar sayfasındaki "Harcamalar | Abonelikler" ile aynı bileşen).
@Composable
private fun IncomeExpenseSwitch(showExpenses: Boolean, onChange: (Boolean) -> Unit) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        SegmentedButton(
            selected = !showExpenses,
            onClick = { onChange(false) },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            modifier = Modifier.testTag("income_tab_income"),
        ) { Text(stringResource(R.string.income_tab_income)) }
        SegmentedButton(
            selected = showExpenses,
            onClick = { onChange(true) },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            modifier = Modifier.testTag("income_tab_expense"),
        ) { Text(stringResource(R.string.income_tab_expense)) }
    }
}

// Yüzde biçimi: Türkçede "%0,6", İngilizcede "0.6%". En fazla bir ondalık.
private fun formatPercent(fraction: Double): String =
    NumberFormat.getPercentInstance(appLocale()).apply { maximumFractionDigits = 1 }.format(fraction)

// "Gider" tarafı: bu ayın özeti. Veriyi IncomeUiState'in gider alanlarından alır (IncomeViewModel.kt hesaplar).
@Composable
private fun ExpenseSummary(state: IncomeUiState, onEditExpense: (Long) -> Unit, onOpenExpenses: () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("expense_summary"),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "expense_total") { ExpenseTotalCard(state) }
        if (state.expenseByCategory.isNotEmpty()) {
            item(key = "h_category") { SectionHeader(stringResource(R.string.expense_section_by_category)) }
            items(state.expenseByCategory, key = { "c${it.category.name}" }) { total ->
                CategoryShareRow(total = total, grandTotalInKurus = state.expenseTotalInKurus)
            }
        }
        item(key = "h_expenses") { SectionHeader(stringResource(R.string.expense_section_this_month)) }
        if (state.expensesThisMonth.isEmpty()) {
            item(key = "no_expenses") {
                Text(
                    text = stringResource(R.string.expense_none_this_month),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.extraColors.text2,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
        items(state.expensesThisMonth, key = { "e${it.id}" }) { expense ->
            ExpenseSummaryRow(expense = expense, onClick = { onEditExpense(expense.id) })
        }
        item(key = "all_link") {
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), contentAlignment = Alignment.CenterEnd) {
                TextButton(onClick = onOpenExpenses, modifier = Modifier.testTag("expense_all_link")) {
                    Text(stringResource(R.string.expense_all_expenses_link))
                }
            }
        }
    }
}

// Üstteki kırmızı kutu: "Bu ay toplam gider ₺X" ve altında "Gelire oranı %Y · Kalan ₺Z".
// Kırmızı: bu uygulamada "up" rengi harcamayı (paranın çıkışını) anlatır; gelir kutusu yeşildir.
@Composable
private fun ExpenseTotalCard(state: IncomeUiState) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.extraColors.upContainer),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.expense_month_total_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.extraColors.up,
            )
            AmountText(
                amountInKurus = state.expenseTotalInKurus,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.extraColors.up,
                modifier = Modifier.testTag("expense_month_total"),
            )
            val share = state.expenseShareOfIncome
            Text(
                text = if (share != null) {
                    stringResource(R.string.expense_share_of_income, formatPercent(share), maskedAmount(state.leftInKurus))
                } else {
                    stringResource(R.string.expense_no_income_this_month)
                },
                style = MaterialTheme.typography.bodySmall,
                // Gider geliri aştıysa (kalan eksi) ana sayfadaki gibi kırmızı.
                color = if (share != null && state.leftInKurus < 0) MaterialTheme.extraColors.up else MaterialTheme.extraColors.text2,
                modifier = Modifier.testTag("expense_share"),
            )
        }
    }
}

// Kategori satırı: "🛒 Market   ₺201,00 · %100" ve altında kategorinin renginde ince bir çubuk (payı kadar dolu).
@Composable
private fun CategoryShareRow(total: CategorySpend, grandTotalInKurus: Long) {
    val fraction = if (grandTotalInKurus > 0) total.amountInKurus.toFloat() / grandTotalInKurus else 0f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("expense_category_row"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                total.category.icon(),
                contentDescription = null,
                tint = categoryInk(total.category),
                modifier = Modifier.padding(end = 8.dp).size(18.dp),
            )
            Text(
                text = stringResource(total.category.labelRes),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            AmountText(amountInKurus = total.amountInKurus, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(
                text = stringResource(R.string.expense_category_share, formatPercent(fraction.toDouble())),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.extraColors.text2,
            )
        }
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(categoryColor(total.category)),
            )
        }
    }
}

// Harcama satırı: kategori simgesi, mağaza, "Kategori · 8 Aralık", sağda tutar. Dokununca düzenleme formu açılır.
@Composable
private fun ExpenseSummaryRow(expense: Expense, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .testTag("expense_row")
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            // onClickLabel: TalkBack "düzenlemek için iki kez dokunun" der (Harcamalar listesindeki satırla aynı).
            .clickable(onClickLabel = stringResource(R.string.expenses_menu_edit), onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CategoryIcon(category = expense.category, size = 40.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(expense.storeName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(
                text = stringResource(R.string.expense_row_subtitle, stringResource(expense.category.labelRes), formatDayMonth(expense.date)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.extraColors.text2,
            )
        }
        AmountText(amountInKurus = expense.amountInKurus, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}
