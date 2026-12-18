/*
 * PaymentsScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "Bu ayın ödemeleri" sayfasını çizer: üstte kalan toplam, altında üç bölüm
 *     Bekleyenler -> günü gelmiş, cevap bekleyen (geciken en üstte, "Ödedim" düğmeli)
 *     Yaklaşanlar -> bu ay içinde günü gelecek olanlar
 *     Ödenenler   -> onayladıkların, otomatik eklenenler ve "bu ay ödeme yok" denenler; onayladıklarında "Geri al"
 *   rememberPaymentActions: cevapları ViewModel'e ve alttaki "… eklendi · GERİ AL" yazısına bağlar.
 *
 * Ne işe yarar:
 *   "Neyi ödedim, neyi ödemedim?" tek sayfada. Ana sayfada "Henüz değil" dediğin ödemeyi aynı gün buradan ödersin.
 *
 * Kullandığı dosyalar:
 *   - ui/payments/PaymentsViewModel.kt, PaymentParts.kt
 *   - data/subscriptions/PaymentQuestions.kt -> MonthPayments
 *   - ui/components -> SubPageScaffold, CategoryIcon, maskedAmountShort, LocalAppSnackbar
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt -> Routes.PAYMENTS (☰ menü ve ana sayfa kartı açar)
 *   - ui/home/HomeRoute.kt -> rememberPaymentActions
 */
package com.eren.smartexpense.ui.payments

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.PaymentAnswer
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.subscriptions.DonePayment
import com.eren.smartexpense.data.subscriptions.MonthPayments
import com.eren.smartexpense.data.subscriptions.PendingPayment
import com.eren.smartexpense.ui.components.CategoryIcon
import com.eren.smartexpense.ui.components.LocalAppSnackbar
import com.eren.smartexpense.ui.components.SubPageScaffold
import com.eren.smartexpense.ui.components.hiddenAmountDescription
import com.eren.smartexpense.ui.components.maskedAmountShort
import com.eren.smartexpense.ui.components.spokenAs
import com.eren.smartexpense.ui.theme.extraColors
import com.eren.smartexpense.ui.util.formatDayMonth

// Ekranların ihtiyaç duyduğu iki cevap; yazılar ve GERİ AL bildirimi burada bağlanır.
class PaymentActions(val pay: (PendingPayment, Long?) -> Unit, val skip: (PendingPayment) -> Unit)

@Composable
fun rememberPaymentActions(viewModel: PaymentsViewModel): PaymentActions {
    val snackbar = LocalAppSnackbar.current
    val resources = LocalResources.current
    return remember(viewModel, snackbar, resources) {
        val undo = resources.getString(R.string.snackbar_undo)
        PaymentActions(
            pay = { p, amount ->
                // Kart ekstresi harcamaya eklenmez; "eklendi" demek yanlış olurdu.
                val text = if (p.hasAmount) R.string.payment_added_message else R.string.payment_marked_message
                viewModel.pay(p, amount, snackbar, resources.getString(text, p.payment.name), undo)
            },
            skip = { p -> viewModel.skip(p, snackbar, resources.getString(R.string.payment_skipped_message, p.payment.name), undo) },
        )
    }
}

@Composable
fun PaymentsRoute(onBack: () -> Unit) {
    val viewModel: PaymentsViewModel = viewModel(factory = PaymentsViewModel.Factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actions = rememberPaymentActions(viewModel)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshToday() }
    PaymentsScreen(
        state = state,
        onPay = actions.pay,
        onSkip = actions.skip,
        onUndo = { done -> state?.let { viewModel.undo(done.payment.id, it.month) } },
        onBack = onBack,
    )
}

@Composable
fun PaymentsScreen(
    state: MonthPayments?,
    onPay: (PendingPayment, Long?) -> Unit,
    onSkip: (PendingPayment) -> Unit,
    onUndo: (DonePayment) -> Unit,
    onBack: () -> Unit,
) {
    var dialogId by rememberSaveable { mutableStateOf<Long?>(null) }
    SubPageScaffold(title = stringResource(R.string.payments_title), onBack = onBack) { padding ->
        if (state == null) return@SubPageScaffold
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).testTag("payments_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        ) {
            if (state.isEmpty) {
                item {
                    Text(
                        text = stringResource(R.string.payments_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.extraColors.text2,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
                return@LazyColumn
            }
            item { SummaryCard(state) }
            if (state.waiting.isNotEmpty()) {
                item { SectionLabel(R.string.payments_section_waiting) }
                items(state.waiting, key = { "w${it.payment.id}" }) { p ->
                    PendingPaymentRow(p, state.month, onPay = { onPay(p, null) }, onOpen = { dialogId = p.payment.id })
                }
            }
            if (state.coming.isNotEmpty()) {
                item { SectionLabel(R.string.payments_section_coming) }
                items(state.coming, key = { "c${it.payment.id}" }) { c ->
                    val amount = c.payment.amountInKurus.takeIf { it > 0 }
                    PaymentLine(c.payment, formatDayMonth(c.dueDate), amount)
                }
            }
            if (state.done.isNotEmpty()) {
                item { SectionLabel(R.string.payments_section_done) }
                items(state.done, key = { "d${it.payment.id}" }) { d ->
                    val how = stringResource(
                        when (d.answer) {
                            PaymentAnswer.PAID -> R.string.payment_done_confirmed
                            PaymentAnswer.SKIPPED -> R.string.payment_done_skipped
                            null -> R.string.payment_done_auto
                        },
                    )
                    val subtitle = if (d.date == null) how else formatDayMonth(d.date) + " · " + how
                    // Otomatik eklenende Geri al yok: ertesi açılışta zaten yeniden eklenirdi.
                    PaymentLine(d.payment, subtitle, d.amountInKurus, onUndo = if (d.answer == null) null else ({ onUndo(d) }))
                }
            }
        }
    }
    state?.waiting?.firstOrNull { it.payment.id == dialogId }?.let { p ->
        PaymentAmountDialog(
            pending = p,
            onPay = { dialogId = null; onPay(p, it) },
            onSkip = { dialogId = null; onSkip(p) },
            onDismiss = { dialogId = null },
        )
    }
}

@Composable
private fun SectionLabel(text: Int) {
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.extraColors.text2,
        modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
    )
}

@Composable
private fun SummaryCard(state: MonthPayments) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.payments_left_label),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.extraColors.text2,
            )
            val left = maskedAmountShort(state.leftInKurus)
            Text(
                text = left,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("payments_left").spokenAs(hiddenAmountDescription(left)),
            )
            if (state.totalCount > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(state.paidCount.toFloat() / state.totalCount)
                            .fillMaxHeight()
                            .background(MaterialTheme.extraColors.down),
                    )
                }
                Text(
                    text = stringResource(R.string.payments_progress, state.paidCount, state.totalCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.extraColors.text2,
                )
            }
        }
    }
}

// Yaklaşan ve ödenen satırı. amountInKurus null = tutar yazılmaz.
@Composable
private fun PaymentLine(payment: Subscription, subtitle: String, amountInKurus: Long?, onUndo: (() -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp).testTag("payment_line_${payment.id}"),
    ) {
        CategoryIcon(payment.category, size = 38.dp)
        Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(payment.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.extraColors.text2)
        }
        if (amountInKurus != null) {
            val amount = maskedAmountShort(amountInKurus)
            Text(
                text = amount,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.spokenAs(hiddenAmountDescription(amount)),
            )
        }
        if (onUndo != null) {
            TextButton(onClick = onUndo, modifier = Modifier.testTag("payment_undo_${payment.id}")) {
                Text(stringResource(R.string.payment_undo))
            }
        }
    }
}
