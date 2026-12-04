/*
 * HomeViewModel.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Repository'den (yani veritabanından) gelen canlı harcama listesini dinler, toplamı hesaplar
 *   ve ikisini tek pakette (HomeUiState) ekrana sadece okunabilir şekilde açar (uiState).
 *   addExpense / updateExpense / deleteExpense ile ekleme, güncelleme ve silme isteklerini
 *   Repository'ye iletir.
 *
 * Ne işe yarar:
 *   MVVM'deki "ViewModel" katmanı: ekranın arkasındaki mantık. HomeScreen ve AddExpenseScreen
 *   sadece çizer; veriyi hazırlamak ve hesaplamak buranın işi.
 *   Telefon yan çevrildiğinde ekran baştan kurulur ama ViewModel silinmez. Uygulama tamamen
 *   kapanınca ViewModel de silinir; veriler veritabanında (Room) durduğu için tekrar açınca geri gelir.
 *
 * Kullandığı dosyalar:
 *   - data/ExpenseRepository.kt     -> verinin kaynağı (constructor'dan geliyor)
 *   - ui/home/HomeUiState.kt        -> ekrana gönderilen paket (liste + toplam)
 *   - data/model/Expense.kt         -> eklenen, güncellenen ve silinen harcamanın tipi
 *   - SmartExpenseApplication.kt    -> Factory, Repository'yi oradaki AppContainer'dan alıyor
 *   - lifecycle-viewmodel-compose kütüphanesi -> ViewModel, viewModelScope, viewModelFactory
 *   - kotlinx-coroutines (lifecycle kütüphaneleriyle birlikte gelir) -> launch, map, stateIn
 *
 * Bu dosyayı kullanan:
 *   - MainActivity.kt -> viewModel(factory = HomeViewModel.Factory) ile bu sınıfı istiyor,
 *                        uiState'i dinleyip HomeScreen'e veriyor,
 *                        ekleme formundan gelen harcamayı addExpense() ile kaydediyor,
 *                        düzenleme formundan geleni updateExpense() ile güncelliyor,
 *                        ana sayfadaki silme onayında deleteExpense() çağırıyor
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
import com.eren.smartexpense.data.model.Expense
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// (private val repository: ExpenseRepository): ViewModel veriyi kendisi bulmuyor, Repository'yi dışarıdan alıyor.
// Ama viewModel() fonksiyonu parametreli bir ViewModel'i kendisi oluşturamaz; bu yüzden aşağıda bir Factory var.
class HomeViewModel(private val repository: ExpenseRepository) : ViewModel() {

    // Ekranın dinlediği paket. Adım adım:
    //   repository.expenses  -> veritabanından gelen canlı liste akışı (Flow<List<Expense>>)
    //   .map { ... }          -> akıştan gelen HER yeni listeyi bir HomeUiState paketine çevir
    //   .stateIn(...)         -> bu akışı StateFlow'a çevir (her zaman bir "şu anki değeri" olan akış),
    //                            böylece MainActivity collectAsStateWithLifecycle ile dinleyebiliyor
    //
    // Listeyi biz elle değiştirmiyoruz (MutableStateFlow yok): tek doğru kaynak veritabanı.
    // Veritabanı değişince Room yeni listeyi gönderiyor, map yeni paketi yapıyor, ekran yeniden çiziliyor.
    val uiState: StateFlow<HomeUiState> = repository.expenses
        .map { expenses ->
            HomeUiState(
                expenses = expenses,
                // Toplam burada hesaplanıyor; ekran sadece sonucu gösteriyor.
                totalInKurus = expenses.sumOf { it.amountInKurus },
                // Buraya geldiysek veritabanı cevap verdi: liste boş olsa bile bu artık GERÇEK durum.
                isLoading = false,
            )
        }
        .stateIn(
            // viewModelScope: ViewModel'e bağlı coroutine alanı. ViewModel silinince içindeki işler de durur.
            scope = viewModelScope,
            // WhileSubscribed(5_000): biri dinlediği sürece veritabanını dinle. Son dinleyici gidince 5 saniye
            // bekle, sonra dur. Telefon yan çevrilirken ekran ~1 saniye dinlemeyi bırakır; 5 saniye sayesinde
            // bu arada veritabanı sorgusu boşuna kapanıp yeniden açılmaz.
            started = SharingStarted.WhileSubscribed(5_000),
            // Veritabanından ilk liste gelene kadar (birkaç milisaniye) ekranın göreceği paket.
            // HomeUiState() varsayılan olarak isLoading = true; ekran bu sırada "Henüz harcama yok" demiyor.
            initialValue = HomeUiState(),
        )

    // Yeni harcamayı kaydeder. Ekran veriyi kendisi değiştiremez, "şunu ekle" diye bu fonksiyonu çağırır.
    fun addExpense(expense: Expense) {
        // launch: yeni bir coroutine başlat. repository.addExpense suspend olduğu için ancak bir coroutine
        // içinden çağrılabilir. Room yazma işini kendi arka plan iş parçacığında yapar, ekran donmaz.
        // Harcama id = 0 ile gelir; Room (Expense'teki autoGenerate = true) sıradaki numarayı koyar.
        // Kayıt bitince Room getAll() akışından yeni listeyi gönderir, uiState kendiliğinden güncellenir.
        viewModelScope.launch {
            repository.addExpense(expense)
        }
    }

    // Harcamayı siler. Aynı kalıp: coroutine başlat, Repository'ye ilet. Silinince getAll() akışı
    // yeni listeyi gönderir; kart ekrandan kalkar, toplam düşer.
    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            repository.deleteExpense(expense)
        }
    }

    // Düzenlenen harcamayı kaydeder. Aynı kalıp. Room satırı id'sine göre bulup günceller,
    // getAll() akışı yeni listeyi gönderir, kart yeni değerlerle çizilir.
    fun updateExpense(expense: Expense) {
        viewModelScope.launch {
            repository.updateExpense(expense)
        }
    }

    // companion object: sınıfa ait, nesne oluşturmadan ulaşılan kısım (HomeViewModel.Factory).
    companion object {
        // Factory (fabrika): viewModel() fonksiyonuna "HomeViewModel'i ŞÖYLE oluştur" tarifini veren nesne.
        // viewModelFactory { initializer { ... } }: tarifi yazmanın kısa yolu. initializer'ın içi,
        // ViewModel ilk kez istendiğinde çalışır (yan çevirmede tekrar çalışmaz, eski ViewModel verilir).
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                // this[APPLICATION_KEY]: çalışan uygulamanın Application nesnesi.
                // as SmartExpenseApplication: "bu bizim Application sınıfımız" diye tipini belirtiyoruz
                // (Manifest'teki android:name sayesinde gerçekten öyle).
                val application = this[APPLICATION_KEY] as SmartExpenseApplication
                HomeViewModel(application.container.expenseRepository)
            }
        }
    }
}
