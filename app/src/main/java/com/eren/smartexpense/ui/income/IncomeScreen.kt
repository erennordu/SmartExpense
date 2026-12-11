/*
 * IncomeScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Gelirlerim sayfasını çizer: üstte yeşil "Bu ay toplam gelir" kutusu, altında "Düzenli gelirler" ve
 *   "Bu ayki tek seferlik" bölümleri, sağ altta "Gelir ekle" düğmesi. Satıra dokununca düzenleme formu açılır.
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
) {
    CompositionLocalProvider(LocalAmountsHidden provides amountsHidden) {
        var form by rememberSaveable { mutableStateOf(FORM_NONE) }
        var editingId by rememberSaveable { mutableLongStateOf(0L) }
        // Ek ödeme penceresi hangi düzenli gelir için açık (0 = kapalı).
        var extraForId by rememberSaveable { mutableLongStateOf(0L) }
        val openAdd = {
            editingId = 0L
            form = FORM_NEW
        }

        SubPageScaffold(title = stringResource(R.string.income_title), onBack = onBack) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                if (state != null) {
                    if (state.recurring.isEmpty() && state.oneTimeThisMonth.isEmpty() && state.monthTotalInKurus == 0L) {
                        EmptyStateView(
                            emoji = "💰",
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
        IconTile(emoji = "💰", size = 44)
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
