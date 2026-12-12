/*
 * DebtsScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Borçlarım sayfasını çizer: üstte geri oklu başlık, "Toplam kalan borç" + "Ayda ₺Y" özet kartı, altında borç
 *   satırları (tür emojisi, ad, ayrıntı satırı) ve sağ altta "Borç ekle" yüzen düğmesi. Hiç borç yoksa davet yazısı
 *   ve aynı düğme. "Borç ekle" -> tür seçimi (DebtKindChooser) -> o türün formu (DebtEditorDialog).
 *   Bir satıra dokununca aynı form, o satırın bilgileriyle dolu açılır.
 *
 * Ne işe yarar:
 *   Kullanıcı taksit, kredi ve kart ekstrelerini tek yerde görür, ekler, düzenler, siler. Ekran durum tutmaz
 *   (stateless): liste dışarıdan gelir; kaydet / sil geri çağırmalarla (callback) dışarı bildirilir. Ekranın kendi
 *   küçük durumu sadece "hangi pencere açık" bilgisidir (rememberSaveable: ekran dönünce de kalır).
 *
 * Kullandığı dosyalar:
 *   - DebtsViewModel.kt (DebtsUiState)       -> çizilecek veri
 *   - DebtKindChooser.kt, DebtEditorDialog.kt -> tür seçimi ve form pencereleri
 *   - ui/components/SubPageScaffold.kt       -> üst çubuk (geri oku + başlık)
 *   - ui/components/AmountText.kt            -> tutar (LocalAmountsHidden: gizli tutar kuralı)
 *   - ui/states/StateViews.kt                -> EmptyStateView (hiç borç yokken)
 *   - ui/util/Formatters.kt                  -> formatAmount (satır ayrıntısı)
 *   - data/subscriptions/DebtMath.kt         -> (dolaylı) toplamlar ViewModel'de hesaplanır
 *   - res/values/strings_debts.xml           -> metinler
 *
 * Bu dosyayı kullananlar:
 *   - ui/debts/DebtsRoute.kt -> durumu ve callback'leri verir
 *   - androidTest/.../ui/debts/DebtsScreenTest.kt
 */
package com.eren.smartexpense.ui.debts

import com.eren.smartexpense.ui.components.AppIcons
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.ui.components.AmountText
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.components.SubPageScaffold
import com.eren.smartexpense.ui.components.maskedAmount
import com.eren.smartexpense.ui.states.EmptyStateView
import com.eren.smartexpense.ui.subscriptions.IconTile
import com.eren.smartexpense.ui.theme.extraColors

// Tür -> ikon (satırda, tür seçiminde ve ana sayfa kartında aynı simge). Abonelik burada hiç görünmez; yine de when tam olsun diye var.
fun debtKindIcon(kind: PaymentKind): ImageVector = when (kind) {
    PaymentKind.INSTALLMENT_PURCHASE -> AppIcons.Bag
    PaymentKind.LOAN -> AppIcons.Bank
    PaymentKind.CARD_STATEMENT -> AppIcons.Card
    PaymentKind.SUBSCRIPTION -> AppIcons.Repeat
}

// Hangi pencerenin açık olduğu. Saklanabilir (rememberSaveable) olsun diye düz sayı/yazı tutuyoruz.
private const val STAGE_NONE = 0
private const val STAGE_CHOOSER = 1
private const val STAGE_FORM = 2

// state null: liste henüz gelmedi; sadece üst çubuk çizilir.
@Composable
fun DebtsScreen(
    state: DebtsUiState?,
    amountsHidden: Boolean,
    onSave: (Subscription) -> Unit,
    onDelete: (Subscription) -> Unit,
    onBack: () -> Unit,
) {
    // Bu ekranın içindeki bütün tutarlar (AmountText / maskedAmount) parametredeki gizlilik kuralına uysun.
    CompositionLocalProvider(LocalAmountsHidden provides amountsHidden) {
        var stage by rememberSaveable { mutableStateOf(STAGE_NONE) }
        // Form açıkken: hangi tür (PaymentKind adı) ve düzenlenen satırın id'si (0 = yeni).
        var formKindName by rememberSaveable { mutableStateOf(PaymentKind.LOAN.name) }
        var editingId by rememberSaveable { mutableLongStateOf(0L) }

        val openAdd = { stage = STAGE_CHOOSER }
        val editing = state?.debts?.firstOrNull { it.id == editingId && editingId != 0L }

        SubPageScaffold(title = stringResource(R.string.debts_title), onBack = onBack) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                if (state != null) {
                    if (state.debts.isEmpty()) {
                        EmptyStateView(
                            icon = AppIcons.Card,
                            title = stringResource(R.string.debts_empty_title),
                            message = stringResource(R.string.debts_empty_message),
                            primaryLabel = stringResource(R.string.debts_add),
                            onPrimary = openAdd,
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 96.dp),
                        ) {
                            item(key = "summary") { SummaryCard(state) }
                            items(state.debts, key = { it.id }) { debt ->
                                DebtRow(debt) {
                                    editingId = debt.id
                                    formKindName = debt.kind.name
                                    stage = STAGE_FORM
                                }
                            }
                        }
                        ExtendedFloatingActionButton(
                            onClick = openAdd,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(16.dp)
                                .testTag("debt_add_fab"),
                        ) {
                            Text(stringResource(R.string.debts_add))
                        }
                    }
                }
            }
        }

        when (stage) {
            STAGE_CHOOSER -> DebtKindChooser(
                onPick = { kind ->
                    editingId = 0L
                    formKindName = kind.name
                    stage = STAGE_FORM
                },
                onDismiss = { stage = STAGE_NONE },
            )
            STAGE_FORM -> {
                // Düzenlenen satır arada silindiyse (id var ama bulunamadı) formu kapat.
                // state null ise liste henüz yüklenmedi (ör. uygulama arka planda kapatılıp geri açıldı): formu kapatma.
                if (editingId != 0L && editing == null && state != null) {
                    stage = STAGE_NONE
                } else {
                    DebtEditorDialog(
                        kind = PaymentKind.fromStored(formKindName),
                        initial = editing,
                        onSave = {
                            stage = STAGE_NONE
                            onSave(it)
                        },
                        onDelete = {
                            stage = STAGE_NONE
                            onDelete(it)
                        },
                        onDismiss = { stage = STAGE_NONE },
                    )
                }
            }
        }
    }
}

// Üstteki özet kartı: "Toplam kalan borç ₺X" ve "Ayda ₺Y".
@Composable
private fun SummaryCard(state: DebtsUiState) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.debts_total_remaining_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.extraColors.text2,
            )
            AmountText(
                amountInKurus = state.remainingInKurus,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("debts_remaining"),
            )
            Text(
                text = stringResource(R.string.debts_monthly_line, maskedAmount(state.monthlyInKurus)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.extraColors.text2,
                modifier = Modifier.testTag("debts_monthly"),
            )
        }
    }
}

// Tek satır: tür emojisi (renkli kare içinde), ad, ayrıntı satırı. Bitmiş borç "Tamamlandı" der ve soluk durur.
@Composable
private fun DebtRow(debt: Subscription, onClick: () -> Unit) {
    val amount = maskedAmount(debt.amountInKurus)
    val remaining = debt.remainingInstallments ?: 0
    val detail = when {
        debt.isFinished -> stringResource(R.string.debts_row_finished)
        debt.kind == PaymentKind.CARD_STATEMENT -> stringResource(R.string.debts_row_card, debt.dayOfMonth)
        debt.kind == PaymentKind.INSTALLMENT_PURCHASE && debt.totalInstallments != null ->
            // Sıradaki taksidin numarası = toplam - kalan + 1 (12'nin 9'u kaldıysa "4/12"); ana sayfa kartıyla aynı.
            stringResource(
                R.string.debts_row_purchase,
                amount,
                debt.totalInstallments - remaining + 1,
                debt.totalInstallments,
                debt.dayOfMonth,
            )
        else -> stringResource(
            R.string.debts_row_loan,
            amount,
            pluralStringResource(R.plurals.debts_installments_left, remaining, remaining),
            debt.dayOfMonth,
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .testTag("debt_row")
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconTile(icon = debtKindIcon(debt.kind), size = 44)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                debt.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (debt.isFinished) MaterialTheme.extraColors.text2 else Color.Unspecified,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.extraColors.text2,
            )
        }
    }
}
