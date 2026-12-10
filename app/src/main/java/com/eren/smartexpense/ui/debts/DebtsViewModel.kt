/*
 * DebtsViewModel.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Borçlarım sayfasının durumunu hazırlar: borç satırlarının listesi (bitmemişler önce, sonra tamamlananlar,
 *   her grup kendi içinde ada göre), toplam kalan borç ve aylık toplam. Ekle / güncelle / sil işlerini repository'ye iletir.
 *
 * Ne işe yarar:
 *   Ekran (DebtsScreen) veritabanını bilmez. ViewModel tek bir StateFlow verir; ekran sadece çizer.
 *   Repository bütün satırları (abonelik + borç) tek akışta verir; borç olmayanları (abonelikleri) burada süzeriz.
 *   Toplamlar data/subscriptions/DebtMath.kt'deki saf (Android'siz) fonksiyonlardan gelir.
 *
 * Kullandığı dosyalar:
 *   - data/SubscriptionRepository.kt   -> subscriptions akışı, add / update / delete
 *   - data/subscriptions/DebtMath.kt   -> remainingDebtInKurus, monthlyDebtInKurus
 *   - data/model/Subscription.kt, PaymentKind.kt
 *   - AppContainer.kt                  -> subscriptionRepository (Factory'de container'dan alınır)
 *
 * Bu dosyayı kullananlar:
 *   - ui/debts/DebtsRoute.kt -> viewModel(factory = DebtsViewModel.Factory)
 *   - ui/debts/DebtsScreen.kt -> DebtsUiState'i çizer
 *   - androidTest/.../ui/debts/DebtsScreenTest.kt
 */
package com.eren.smartexpense.ui.debts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.eren.smartexpense.SmartExpenseApplication
import com.eren.smartexpense.data.SubscriptionRepository
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.subscriptions.monthlyDebtInKurus
import com.eren.smartexpense.data.subscriptions.remainingDebtInKurus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

// Ekranın çizdiği durum. debts: yalnızca borç türündeki satırlar (abonelik yok).
data class DebtsUiState(
    val debts: List<Subscription>,
    val remainingInKurus: Long,
    val monthlyInKurus: Long,
)

// Bütün satırlardan ekran durumunu üretir. Saf fonksiyon: Android'e bağlı değil, birim testle denenebilir.
// sortedWith(compareBy(...)): önce "bitti mi" (false < true, yani bitmemişler önce), sonra ad (büyük/küçük harf fark etmez).
fun buildDebtsUiState(rows: List<Subscription>): DebtsUiState {
    val debts = rows
        .filter { it.kind.isDebt }
        .sortedWith(compareBy<Subscription> { it.isFinished }.thenBy { it.name.lowercase() })
    return DebtsUiState(
        debts = debts,
        remainingInKurus = remainingDebtInKurus(debts),
        monthlyInKurus = monthlyDebtInKurus(debts),
    )
}

class DebtsViewModel(
    private val repository: SubscriptionRepository,
) : ViewModel() {

    // null: liste henüz gelmedi.
    val uiState: StateFlow<DebtsUiState?> = repository.subscriptions
        .map { rows -> buildDebtsUiState(rows) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // id == 0: yeni borç (Room id'yi kendisi verir). Yeni satır add'den geçer: ödeme günü bu ay geçtiyse
    // bu ay "eklendi" sayılır (initialLastChargedMonth). Düzenleme update'ten geçer: id ve lastChargedMonth korunur.
    fun save(debt: Subscription) {
        viewModelScope.launch {
            if (debt.id == 0L) {
                repository.add(debt, LocalDate.now())
            } else {
                repository.update(debt)
            }
        }
    }

    fun delete(debt: Subscription) {
        viewModelScope.launch { repository.delete(debt) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as SmartExpenseApplication
                DebtsViewModel(application.container.subscriptionRepository)
            }
        }
    }
}
