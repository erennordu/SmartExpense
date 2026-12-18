/*
 * PaymentParts.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ödeme sorularının birden çok yerde kullanılan parçaları:
 *     paymentDueText      -> "Bugün" / "3 gün gecikti" / "Kasım · 33 gün gecikti"
 *     PendingPaymentRow   -> ikon, ad, gecikme, tutar ve "Ödedim" (ya da "Tutarı gir") düğmesi
 *     PaymentAmountDialog -> ödenen tutarı yazma penceresi; "Bu ay ödeme yok" da burada
 *     AskFirstSwitches    -> ekleme/düzenleme formlarındaki "Bana sor" ve "Tutarı her ay değişir" anahtarları
 *
 * Ne işe yarar:
 *   Ana sayfa kartı ile "Bu ayın ödemeleri" sayfası aynı satırı ve aynı pencereyi gösterir; biri değişince öbürü de değişir.
 *
 * Kullandığı dosyalar:
 *   - data/subscriptions/PaymentQuestions.kt -> PendingPayment
 *   - ui/components/CategoryIcon.kt, AmountText.kt (gizli tutar kuralı), res/values/strings_payments.xml
 *
 * Bu dosyayı kullananlar:
 *   - ui/home/HomePaymentsCard.kt, ui/payments/PaymentsScreen.kt
 *   - ui/subscriptions/SubscriptionEditorDialog.kt, ui/debts/DebtEditorDialog.kt -> AskFirstSwitches
 */
package com.eren.smartexpense.ui.payments

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.subscriptions.PendingPayment
import com.eren.smartexpense.ui.components.CategoryIcon
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.components.hiddenAmountDescription
import com.eren.smartexpense.ui.components.maskedAmountShort
import com.eren.smartexpense.ui.components.spokenAs
import com.eren.smartexpense.ui.theme.extraColors
import com.eren.smartexpense.ui.util.appLocale
import com.eren.smartexpense.ui.util.formatAmountForInput
import com.eren.smartexpense.ui.util.isAmountIncomplete
import com.eren.smartexpense.ui.util.parseAmountToKurus
import java.time.YearMonth
import java.time.format.TextStyle

// Kart ekstresinin tutarı bilinmez ve harcama olarak eklenmez; tutarla ilgili düğmeler onda çıkmaz.
val PendingPayment.hasAmount: Boolean get() = payment.kind != PaymentKind.CARD_STATEMENT

@Composable
fun paymentDueText(pending: PendingPayment, thisMonth: YearMonth): String {
    if (pending.daysLate == 0) return stringResource(R.string.payment_due_today)
    val late = pluralStringResource(R.plurals.payment_days_late, pending.daysLate, pending.daysLate)
    if (pending.month == thisMonth) return late
    // Geçen aydan kalan: hangi ayın ödemesi sorulduğu belli olsun.
    return pending.month.month.getDisplayName(TextStyle.FULL_STANDALONE, appLocale()) + " · " + late
}

// Satıra dokununca (onOpen) tutar penceresi açılır; düğme tutarı sabitse doğrudan öder, değişense aynı pencereyi açar.
@Composable
fun PendingPaymentRow(
    pending: PendingPayment,
    thisMonth: YearMonth,
    onPay: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val payment = pending.payment
    val due = paymentDueText(pending, thisMonth)
    val subtitle = if (payment.amountVaries) {
        due + " · " + stringResource(R.string.payment_last_amount, maskedAmountShort(payment.amountInKurus))
    } else {
        due
    }
    val late = pending.daysLate > 0
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .testTag("pending_payment_${payment.id}")
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(vertical = 6.dp),
    ) {
        CategoryIcon(payment.category, size = 38.dp)
        Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(payment.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (late) FontWeight.SemiBold else null,
                color = if (late) MaterialTheme.extraColors.up else MaterialTheme.extraColors.text2,
                modifier = Modifier.spokenAs(hiddenAmountDescription(subtitle)),
            )
        }
        if (pending.hasAmount && !payment.amountVaries) {
            val amount = maskedAmountShort(payment.amountInKurus)
            Text(
                text = amount,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(end = 8.dp).spokenAs(hiddenAmountDescription(amount)),
            )
        }
        Button(
            onClick = if (payment.amountVaries) onOpen else onPay,
            contentPadding = PaddingValues(horizontal = 14.dp),
            modifier = Modifier.testTag("pay_${payment.id}"),
        ) {
            Text(stringResource(if (payment.amountVaries) R.string.payment_enter_amount else R.string.payment_paid))
        }
    }
}

// onPay(null): tutar sorulmadı (kart ekstresi). Tutarlar gizliyse kutu boş açılır, gizli tutar görünmez.
@Composable
fun PaymentAmountDialog(
    pending: PendingPayment,
    onPay: (Long?) -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
) {
    val hidden = LocalAmountsHidden.current
    var text by rememberSaveable { mutableStateOf(if (hidden) "" else formatAmountForInput(pending.payment.amountInKurus)) }
    val amount = parseAmountToKurus(text)?.takeIf { it > 0L }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.payment_question, pending.payment.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (pending.hasAmount) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text(stringResource(R.string.payment_amount_label)) },
                        singleLine = true,
                        isError = text.isNotBlank() && amount == null && !isAmountIncomplete(text),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().testTag("payment_amount"),
                    )
                }
                TextButton(onClick = onSkip, modifier = Modifier.testTag("payment_skip")) {
                    Text(stringResource(R.string.payment_skip))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onPay(if (pending.hasAmount) amount else null) },
                enabled = !pending.hasAmount || amount != null,
                modifier = Modifier.testTag("payment_dialog_paid"),
            ) { Text(stringResource(R.string.payment_paid)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.payment_cancel)) } },
    )
}

// amountVaries null = bu formda o anahtar yok (kredide tutar sabittir).
@Composable
fun AskFirstSwitches(
    askFirst: Boolean,
    onAskFirstChange: (Boolean) -> Unit,
    amountVaries: Boolean? = null,
    onAmountVariesChange: (Boolean) -> Unit = {},
) {
    Column {
        SwitchLine(R.string.payment_ask_title, R.string.payment_ask_subtitle, askFirst, onAskFirstChange, "payment_ask_switch")
        if (askFirst && amountVaries != null) {
            SwitchLine(R.string.payment_varies_title, R.string.payment_varies_subtitle, amountVaries, onAmountVariesChange, "payment_varies_switch")
        }
    }
}

// toggleable satırın tamamında: yazıya dokunmak da anahtarı çevirir, ekran okuyucu tek öğe okur.
@Composable
private fun SwitchLine(title: Int, subtitle: Int, checked: Boolean, onChange: (Boolean) -> Unit, tag: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 6.dp),
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(stringResource(subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.extraColors.text2)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
