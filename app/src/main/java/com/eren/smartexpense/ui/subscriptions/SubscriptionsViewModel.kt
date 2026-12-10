/*
 * SubscriptionsViewModel.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Abonelikler ekranının durumunu (liste + aylık toplam) hazırlar; ekle / güncelle / sil işlerini
 *   repository'ye iletir.
 *
 * Ne işe yarar:
 *   Ekran (SubscriptionsScreen) veritabanını bilmez. ViewModel listeyi dinler, toplamı hesaplar ve
 *   ekrana tek bir StateFlow olarak verir. Ekle/sil gibi işler suspend olduğu için viewModelScope içinde başlatılır.
 *
 * Kullandığı dosyalar:
 *   - data/SubscriptionRepository.kt -> subscriptions akışı, add / update / delete
 *   - data/model/Subscription.kt     -> liste öğesi
 *   - AppContainer.kt                -> subscriptionRepository (Factory'de container'dan alınır)
 *
 * Bu dosyayı kullananlar:
 *   - ui/subscriptions/SubscriptionsRoute.kt -> viewModel(factory = SubscriptionsViewModel.Factory)
 */
package com.eren.smartexpense.ui.subscriptions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.eren.smartexpense.SmartExpenseApplication
import com.eren.smartexpense.data.SubscriptionRepository
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

// Ekranın çizdiği durum: abonelik listesi ve hepsinin aylık toplamı (kuruş).
data class SubscriptionsUiState(
    val subscriptions: List<Subscription>,
    val monthlyTotalInKurus: Long,
)

// Tablodaki bütün satırlardan YALNIZ abonelikleri alır (taksit/kredi/kart ekstresi Borçlarım sayfasındadır)
// ve aylık toplamı hesaplar. Düz fonksiyon olduğu için telefon açmadan birim testiyle denenir.
fun buildSubscriptionsUiState(rows: List<Subscription>): SubscriptionsUiState {
    val list = rows.filter { it.kind == PaymentKind.SUBSCRIPTION }
    return SubscriptionsUiState(list, list.filterNot { it.isFinished }.sumOf { it.amountInKurus })
}

class SubscriptionsViewModel(
    private val repository: SubscriptionRepository,
) : ViewModel() {

    // null: liste henüz gelmedi. map: her yeni listeden toplamı da hesaplayıp tek durum nesnesi üretir.
    val uiState: StateFlow<SubscriptionsUiState?> = repository.subscriptions
        .map { list -> buildSubscriptionsUiState(list) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // id == 0: yeni abonelik (Room id'yi kendisi verir); aksi halde var olan güncellenir.
    fun save(subscription: Subscription) {
        viewModelScope.launch {
            if (subscription.id == 0L) {
                repository.add(subscription, LocalDate.now())
            } else {
                repository.update(subscription)
            }
        }
    }

    fun delete(subscription: Subscription) {
        viewModelScope.launch { repository.delete(subscription) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as SmartExpenseApplication
                SubscriptionsViewModel(application.container.subscriptionRepository)
            }
        }
    }
}
