/*
 * DebtKindChooser.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "Borç ekle"ye basınca açılan küçük pencere: üç tür, her biri ikon + ad + kısa açıklamayla
 *   (Taksitli alışveriş, Kredi, Kart ekstresi). Birine dokunulunca o türün formu açılır.
 *
 * Ne işe yarar:
 *   Üç borç türünün soruları farklı olduğu için önce türü seçtiriyoruz; her tür kendi sade formunu alır.
 *
 * Kullandığı dosyalar:
 *   - data/model/PaymentKind.kt  -> seçilen tür (INSTALLMENT_PURCHASE / LOAN / CARD_STATEMENT)
 *   - ui/debts/DebtsScreen.kt    -> debtKindIcon (ikon tablosu)
 *   - res/values/strings_debts.xml
 *
 * Bu dosyayı kullananlar:
 *   - ui/debts/DebtsScreen.kt -> "Borç ekle" düğmesi (boş durum ve yüzen buton)
 */
package com.eren.smartexpense.ui.debts

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.ui.theme.extraColors

// Tek bir seçenek: hangi tür, test adı parçası, ad ve açıklama yazı kaynakları.
private data class KindOption(val kind: PaymentKind, val tag: String, val nameRes: Int, val descriptionRes: Int)

private val kindOptions = listOf(
    KindOption(PaymentKind.INSTALLMENT_PURCHASE, "purchase", R.string.debts_kind_purchase, R.string.debts_kind_purchase_description),
    KindOption(PaymentKind.LOAN, "loan", R.string.debts_kind_loan, R.string.debts_kind_loan_description),
    KindOption(PaymentKind.CARD_STATEMENT, "card", R.string.debts_kind_card, R.string.debts_kind_card_description),
)

@Composable
fun DebtKindChooser(onPick: (PaymentKind) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.debts_chooser_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                kindOptions.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .testTag("debt_kind_${option.tag}")
                            .clickable { onPick(option.kind) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            debtKindIcon(option.kind),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                stringResource(option.nameRes),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                stringResource(option.descriptionRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.extraColors.text2,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.debts_cancel)) }
        },
    )
}
