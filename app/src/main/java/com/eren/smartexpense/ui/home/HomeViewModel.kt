/*
 * HomeViewModel.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Harcama listesini (Room) ve ayarları (DataStore) birlikte dinler, her ikisi değiştiğinde ana sayfa paketini
 *   (HomeUiState) yeniden hazırlar ve ekrana sadece okunabilir şekilde açar (uiState).
 *   Ekrandan gelen iki isteği ayarlar deposuna iletir: aylık bütçeyi kaydet/kaldır (setBudget) ve tutarları
 *   gizle/göster (toggleAmountsHidden). Bugünün tarihini de tutar (refreshToday): ay değişimi yakalansın.
 *
 * Ne işe yarar:
 *   MVVM'deki "ViewModel" katmanı: ekranın arkasındaki mantık. HomeScreen sadece çizer; veriyi toplamak
 *   buranın, sayıları hesaplamak buildHomeUiState'in (HomeUiState.kt) işi.
 *   Telefon yan çevrildiğinde ekran baştan kurulur ama ViewModel silinmez.
 *
 * Kullandığı dosyalar:
 *   - data/ExpenseRepository.kt          -> expenses: canlı harcama listesi (Flow)
 *   - data/settings/SettingsRepository.kt -> settings akışı, setMonthlyBudget, setAmountsHidden
 *   - ui/home/HomeUiState.kt             -> buildHomeUiState: iki kaynaktan paketi üretir
 *   - SmartExpenseApplication.kt         -> Factory, iki depoyu oradaki AppContainer'dan alıyor
 *   - lifecycle-viewmodel-compose kütüphanesi -> ViewModel, viewModelScope, viewModelFactory
 *   - kotlinx-coroutines -> combine, stateIn, launch
 *
 * Bu dosyayı kullanan:
 *   - ui/home/HomeRoute.kt -> viewModel(factory = HomeViewModel.Factory) ile bu sınıfı istiyor, uiState'i
 *                             dinleyip HomeScreen'e veriyor; bütçe ve göz düğmesi isteklerini buraya iletiyor
 */
package com.eren.smartexpense.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.eren.smartexpense.SmartExpenseApplication
import com.eren.smartexpense.data.ExpenseRepository
import com.eren.smartexpense.data.IncomeRepository
import com.eren.smartexpense.notifications.cancelIncomeQuestion
import com.eren.smartexpense.data.SubscriptionRepository
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

// (private val ...): ViewModel verileri kendisi bulmuyor, iki depoyu dışarıdan alıyor.
// viewModel() parametreli bir ViewModel'i kendisi oluşturamaz; bu yüzden aşağıda bir Factory var.
class HomeViewModel(
    private val expenseRepository: ExpenseRepository,
    private val settingsRepository: SettingsRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val incomeRepository: IncomeRepository,
    private val onIncomeAnswered: () -> Unit, // kartta cevap verilince aynı sorunun bildirimi kaldırılır
) : ViewModel() {

    // Bugünün tarihi de bir akış: gece yarısı geçince ya da uygulama günler sonra öne gelince
    // refreshToday() değeri günceller, ay ve "Bugün/Dün" yazıları kendiliğinden yenilenir.
    // MutableStateFlow: değeri elle değiştirilebilen, her zaman bir şu anki değeri olan akış.
    private val today = MutableStateFlow(LocalDate.now())

    // combine: üç akışı birleştirir; HERHANGİ biri yeni değer gönderince hepsinin son değerleriyle bloğu
    // yeniden çalıştırır. Harcama eklenince, bütçe değişince ya da gün değişince ekran güncel kalır.
    // stateIn: akışı "her zaman bir şu anki değeri olan" StateFlow'a çevirir (collectAsStateWithLifecycle için).
    // Gelirler ve düzenli gelirler önce kendi aralarında bir çifte (Pair) birleştirilir: combine'ın hazır hali en fazla
    // 5 akış alır, toplam 6 akış var.
    private val incomeData = combine(incomeRepository.incomes, incomeRepository.recurring) { incomes, recurring ->
        incomes to recurring
    }

    val uiState: StateFlow<HomeUiState> = combine(
        expenseRepository.expenses,
        settingsRepository.settings,
        today,
        subscriptionRepository.subscriptions,
        incomeData,
    ) { expenses, settings, todayDate, subscriptions, (incomes, recurring) ->
        buildHomeUiState(expenses, settings, todayDate, subscriptions, incomes, recurring)
    }.stateIn(
        // viewModelScope: ViewModel'e bağlı coroutine alanı. ViewModel silinince içindeki işler de durur.
        scope = viewModelScope,
        // WhileSubscribed(5_000): dinleyen kalmayınca 5 saniye bekle, sonra dur (ekran döndürmede sorgu
        // boşuna kapanıp açılmasın).
        started = SharingStarted.WhileSubscribed(5_000),
        // İlk veri gelene kadar ekranın göreceği paket: HomeUiState() varsayılan olarak isLoading = true.
        initialValue = HomeUiState(),
    )

    // HomeRoute ekran her öne geldiğinde (ON_RESUME) çağırır: bugünü yeniden okur.
    fun refreshToday() {
        today.value = LocalDate.now()
    }

    // Aylık bütçeyi kaydeder; null = bütçeyi kaldır. launch: suspend fonksiyonu çağırmak için coroutine başlatır.
    fun setBudget(kurus: Long?) {
        viewModelScope.launch { settingsRepository.setMonthlyBudget(kurus) }
    }

    // Ana sayfadaki "Abonelik ekle" penceresinden gelen yeni aboneliği kaydeder (Room id'yi kendisi verir).
    fun addSubscription(subscription: Subscription) {
        viewModelScope.launch { subscriptionRepository.add(subscription, LocalDate.now()) }
    }

    // --- "Maaşın yattı mı?" kartı: her istek depoya gider, kart durum akışından kendiliğinden güncellenir ---
    // amountInKurus null = şablon tutarı ("Evet, yattı"), dolu = "Farklı tutar".
    fun confirmIncome(recurringId: Long, month: YearMonth, amountInKurus: Long? = null) {
        onIncomeAnswered()
        viewModelScope.launch { incomeRepository.confirm(recurringId, month, amountInKurus) }
    }

    // "Henüz değil": yarına kadar gizle.
    fun snoozeIncome(recurringId: Long) {
        onIncomeAnswered()
        viewModelScope.launch { incomeRepository.snooze(recurringId, LocalDate.now()) }
    }

    // "+ Prim / ek ödeme": ayrı satır, gelir günü tarihli.
    fun addIncomeExtra(recurringId: Long, name: String, amountInKurus: Long, date: LocalDate) {
        viewModelScope.launch { incomeRepository.addExtra(recurringId, name, amountInKurus, date) }
    }

    // Göz düğmesi: şu anki duruma bakıp tersini kaydeder. first(): akışın şu anki ilk değerini alır.
    // MainActivity aynı ayarı dinleyip LocalAmountsHidden'ı günceller; böylece bütün ekranlardaki tutarlar değişir.
    fun toggleAmountsHidden() {
        viewModelScope.launch {
            val hidden = settingsRepository.settings.first().amountsHidden
            settingsRepository.setAmountsHidden(!hidden)
        }
    }

    // Ok düğmeleri: satırın açık/kapalı durumunu DataStore'da tersine çevirir; uiState akışı yeni değerle kendiliğinden güncellenir.
    fun toggleTopRow() {
        viewModelScope.launch { settingsRepository.toggleHomeTopRowExpanded() }
    }

    fun toggleBottomRow() {
        viewModelScope.launch { settingsRepository.toggleHomeBottomRowExpanded() }
    }

    // companion object: sınıfa ait, nesne oluşturmadan ulaşılan kısım (HomeViewModel.Factory).
    companion object {
        // Factory: viewModel() fonksiyonuna "HomeViewModel'i ŞÖYLE oluştur" tarifini verir.
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as SmartExpenseApplication
                HomeViewModel(
                    expenseRepository = application.container.expenseRepository,
                    settingsRepository = application.container.settingsRepository,
                    subscriptionRepository = application.container.subscriptionRepository,
                    incomeRepository = application.container.incomeRepository,
                    onIncomeAnswered = { cancelIncomeQuestion(application) },
                )
            }
        }
    }
}
