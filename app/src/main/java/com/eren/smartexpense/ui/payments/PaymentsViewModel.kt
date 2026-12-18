/*
 * PaymentsViewModel.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "Bu ayın ödemeleri" sayfasının listesini hazırlar ve ödeme cevaplarını kaydettirir:
 *     pay    -> "Ödedim": harcama eklenir, altta "… eklendi · GERİ AL" çıkar
 *     skip   -> "Bu ay ödeme yok"        snooze -> "Henüz değil" (yarına kadar)        undo -> cevabı geri alır
 *
 * Ne işe yarar:
 *   Ana sayfa kartı da aynı ViewModel'i kullanır (HomeRoute); cevap nereden verilirse verilsin aynı yoldan geçer.
 *   İş viewModelScope'ta yürür: GERİ AL yazısı ekrandayken sayfa yeniden çizilse de iş yarıda kalmaz.
 *
 * Kullandığı dosyalar:
 *   - data/SubscriptionRepository.kt         -> markPaid, skipMonth, snoozePayment, undoAnswer
 *   - data/subscriptions/PaymentQuestions.kt -> buildMonthPayments
 *   - ui/components/AppSnackbar.kt           -> showUndo
 *   - notifications/PaymentQuestionNotification.kt -> cevap verilince telefondaki soru bildirimi kaldırılır
 *
 * Bu dosyayı kullananlar:
 *   - ui/payments/PaymentsScreen.kt (PaymentsRoute), ui/home/HomeRoute.kt
 */
package com.eren.smartexpense.ui.payments

import androidx.compose.material3.SnackbarHostState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.eren.smartexpense.SmartExpenseApplication
import com.eren.smartexpense.data.ExpenseRepository
import com.eren.smartexpense.data.SubscriptionRepository
import com.eren.smartexpense.data.subscriptions.MonthPayments
import com.eren.smartexpense.data.subscriptions.PendingPayment
import com.eren.smartexpense.data.subscriptions.buildMonthPayments
import com.eren.smartexpense.notifications.cancelPaymentQuestion
import com.eren.smartexpense.ui.components.showUndo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

// onAnswered: soru cevaplanınca çağrılır (bildirimi kaldırır). ViewModel Android'in Context'ini tutmasın diye fonksiyon.
class PaymentsViewModel(
    expenseRepository: ExpenseRepository,
    private val repository: SubscriptionRepository,
    private val onAnswered: () -> Unit = {},
) : ViewModel() {

    private val today = MutableStateFlow(LocalDate.now())

    // null: veriler henüz gelmedi.
    val uiState: StateFlow<MonthPayments?> =
        combine(repository.subscriptions, expenseRepository.expenses, today, ::buildMonthPayments)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Ekran öne gelince: gece yarısı geçtiyse gecikme günleri yenilensin.
    fun refreshToday() {
        today.value = LocalDate.now()
    }

    // markPaid false dönerse (ör. az önce bildirimden cevaplandı) hiçbir şey eklenmedi; "eklendi" de denmez.
    fun pay(p: PendingPayment, amountInKurus: Long?, snackbar: SnackbarHostState, message: String, undoLabel: String) {
        viewModelScope.launch {
            if (!repository.markPaid(p.payment.id, p.month, amountInKurus, LocalDate.now())) return@launch
            onAnswered()
            if (snackbar.showUndo(message, undoLabel)) repository.undoAnswer(p.payment.id, p.month)
        }
    }

    fun skip(p: PendingPayment, snackbar: SnackbarHostState, message: String, undoLabel: String) {
        viewModelScope.launch {
            if (!repository.skipMonth(p.payment.id, p.month, LocalDate.now())) return@launch
            onAnswered()
            if (snackbar.showUndo(message, undoLabel)) repository.undoAnswer(p.payment.id, p.month)
        }
    }

    fun snooze(payments: List<PendingPayment>) {
        viewModelScope.launch {
            payments.forEach { repository.snoozePayment(it.payment.id, LocalDate.now()) }
            onAnswered()
        }
    }

    fun undo(paymentId: Long, month: YearMonth) {
        viewModelScope.launch { repository.undoAnswer(paymentId, month) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as SmartExpenseApplication
                PaymentsViewModel(
                    expenseRepository = application.container.expenseRepository,
                    repository = application.container.subscriptionRepository,
                    onAnswered = { cancelPaymentQuestion(application) },
                )
            }
        }
    }
}
