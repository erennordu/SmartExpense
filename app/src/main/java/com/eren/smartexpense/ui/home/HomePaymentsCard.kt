/*
 * HomePaymentsCard.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfanın üstündeki "Kira ödendi mi?" kartını çizer.
 *     Bir ödeme bekliyorsa     -> büyük kart: tutar, Ödedim / Farklı tutar / Henüz değil / Bu ay ödeme yok
 *     Birden çok bekliyorsa    -> tek kartta liste ("3 ödeme bekliyor"), her satırda kendi "Ödedim" düğmesi
 *     Hiç yoksa                -> hiçbir şey çizmez, yer kaplamaz
 *
 * Ne işe yarar:
 *   Kira gibi elle yapılan ödemeler ancak kullanıcı onaylayınca harcamalara yazılır. Kart sadece haber verir
 *   (callback); işi HomeRoute -> PaymentsViewModel -> SubscriptionRepository yapar, kart kendiliğinden kaybolur.
 *
 * Kullandığı dosyalar:
 *   - data/subscriptions/PaymentQuestions.kt -> PendingPayment
 *   - ui/payments/PaymentParts.kt            -> satır, tutar penceresi, gecikme yazısı
 *
 * Bu dosyayı kullananlar:
 *   - ui/home/HomeScreen.kt
 */
package com.eren.smartexpense.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.subscriptions.PendingPayment
import com.eren.smartexpense.ui.components.AmountText
import com.eren.smartexpense.ui.components.CategoryIcon
import com.eren.smartexpense.ui.payments.PaymentAmountDialog
import com.eren.smartexpense.ui.payments.PendingPaymentRow
import com.eren.smartexpense.ui.payments.hasAmount
import com.eren.smartexpense.ui.payments.paymentDueText
import com.eren.smartexpense.ui.theme.extraColors
import java.time.YearMonth

// Kartta en fazla bu kadar satır; fazlası "Bu ayın ödemeleri" sayfasında.
private const val MAX_PAYMENT_ROWS = 3

@Composable
fun HomePaymentsSection(
    pending: List<PendingPayment>,
    thisMonth: YearMonth,
    onPay: (PendingPayment, Long?) -> Unit,
    onSkip: (PendingPayment) -> Unit,
    onSnooze: (List<PendingPayment>) -> Unit,
    onOpenPayments: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Kart kapanırken içi bir an daha çizilsin diye son dolu liste hatırlanır (gelir kartıyla aynı yöntem).
    var lastShown by remember { mutableStateOf(pending) }
    if (pending.isNotEmpty()) lastShown = pending
    // Tutar penceresi hangi ödeme için açık? null = kapalı.
    var dialogId by rememberSaveable { mutableStateOf<Long?>(null) }

    AnimatedVisibility(
        visible = pending.isNotEmpty(),
        enter = fadeIn(tween(HOME_ROW_ANIMATION_MS)) + expandVertically(tween(HOME_ROW_ANIMATION_MS)),
        exit = fadeOut(tween(HOME_ROW_ANIMATION_MS)) + shrinkVertically(tween(HOME_ROW_ANIMATION_MS)),
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.extraColors.warnContainer,
            border = BorderStroke(1.dp, MaterialTheme.extraColors.warnBorder),
            modifier = Modifier.fillMaxWidth().testTag("home_payments_card"),
        ) {
            val single = lastShown.singleOrNull()
            if (single != null) {
                SinglePayment(
                    pending = single,
                    thisMonth = thisMonth,
                    onPay = { onPay(single, null) },
                    onOtherAmount = { dialogId = single.payment.id },
                    onSnooze = { onSnooze(listOf(single)) },
                    onSkip = { onSkip(single) },
                )
            } else {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = pluralStringResource(R.plurals.payments_waiting, lastShown.size, lastShown.size),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    lastShown.take(MAX_PAYMENT_ROWS).forEach { p ->
                        PendingPaymentRow(p, thisMonth, onPay = { onPay(p, null) }, onOpen = { dialogId = p.payment.id })
                    }
                    FlowRow(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { onSnooze(lastShown) }, modifier = Modifier.testTag("payments_snooze")) {
                            Text(stringResource(R.string.payment_not_yet))
                        }
                        TextButton(onClick = onOpenPayments, modifier = Modifier.testTag("payments_see_all")) {
                            Text(stringResource(R.string.payments_see_all))
                        }
                    }
                }
            }
        }
    }

    pending.firstOrNull { it.payment.id == dialogId }?.let { p ->
        PaymentAmountDialog(
            pending = p,
            onPay = { dialogId = null; onPay(p, it) },
            onSkip = { dialogId = null; onSkip(p) },
            onDismiss = { dialogId = null },
        )
    }
}

@Composable
private fun SinglePayment(
    pending: PendingPayment,
    thisMonth: YearMonth,
    onPay: () -> Unit,
    onOtherAmount: () -> Unit,
    onSnooze: () -> Unit,
    onSkip: () -> Unit,
) {
    val payment = pending.payment
    val late = pending.daysLate > 0
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryIcon(payment.category, size = 36.dp)
            Column(modifier = Modifier.padding(start = 10.dp)) {
                Text(
                    text = stringResource(R.string.payment_question, payment.name),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = paymentDueText(pending, thisMonth),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (late) FontWeight.SemiBold else null,
                    color = if (late) MaterialTheme.extraColors.up else MaterialTheme.extraColors.text2,
                )
            }
        }
        if (pending.hasAmount) {
            if (payment.amountVaries) {
                Text(
                    text = stringResource(R.string.payment_last_amount_label),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.extraColors.text2,
                )
            }
            AmountText(
                amountInKurus = payment.amountInKurus,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }
        // FlowRow: dar ekranda ya da büyük yazıda sığmayan düğme alt satıra iner.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = if (payment.amountVaries) onOtherAmount else onPay,
                modifier = Modifier.testTag("pay_${payment.id}"),
            ) {
                Text(stringResource(if (payment.amountVaries) R.string.payment_enter_amount else R.string.payment_paid))
            }
            if (pending.hasAmount && !payment.amountVaries) {
                TextButton(onClick = onOtherAmount, modifier = Modifier.testTag("payment_other_amount")) {
                    Text(stringResource(R.string.payment_other_amount))
                }
            }
            TextButton(onClick = onSnooze, modifier = Modifier.testTag("payments_snooze")) {
                Text(stringResource(R.string.payment_not_yet))
            }
            TextButton(onClick = onSkip, modifier = Modifier.testTag("payment_skip_card")) {
                Text(stringResource(R.string.payment_skip), color = MaterialTheme.extraColors.text2)
            }
        }
    }
}
