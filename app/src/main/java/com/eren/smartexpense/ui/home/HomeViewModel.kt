/*
 * HomeViewModel.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfanın ihtiyaç duyduğu her şeyi hazırlar: Repository'den (yani veritabanından)
 *   gelen canlı harcama listesini dinler, toplamı hesaplar ve ikisini tek pakette
 *   (HomeUiState) ekrana "sadece okunabilir" şekilde açar (uiState).
 *   addExpense ile yeni harcamayı Repository'ye (veritabanına) kaydettirir,
 *   deleteExpense ile bir harcamayı sildirir, updateExpense ile düzenlenmiş halini kaydettirir.
 *
 * Ne işe yarar:
 *   Ekranın arkasındaki mantık katmanı. HomeScreen sadece çizer,
 *   veriyi hazırlamak ve hesaplamak buranın işi.
 *   Telefon yan çevrildiğinde ekran baştan kurulur ama ViewModel silinmez.
 *   Uygulama tamamen kapanınca ViewModel de silinir, ama veriler artık veritabanında
 *   olduğu için tekrar açınca geri gelir.
 *
 * Kullandığı dosyalar:
 *   - data/ExpenseRepository.kt     -> verinin kaynağı (constructor'dan geliyor)
 *   - ui/home/HomeUiState.kt        -> ekrana gönderilen paket (liste + toplam)
 *   - data/model/Expense.kt         -> addExpense'e verilen harcamanın tipi
 *   - SmartExpenseApplication.kt    -> Factory, Repository'yi oradaki AppContainer'dan alıyor
 *   - lifecycle-viewmodel-compose kütüphanesi -> ViewModel, viewModelScope, viewModelFactory
 *
 * Bu dosyayı kullanan:
 *   - MainActivity.kt -> viewModel(factory = HomeViewModel.Factory) ile bu sınıfı istiyor,
 *                        uiState'i dinleyip HomeScreen'e veriyor,
 *                        formdan (AddExpenseScreen) gelen harcamayı addExpense() ile kaydediyor,
 *                        düzenleme modundaki formdan geleni updateExpense() ile güncelliyor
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
    //   repository.expenses  -> veritabanından gelen canlı liste akışı: Flow<List<Expense>>
    //   .map { ... }          -> akıştan gelen HER yeni listeyi bir HomeUiState paketine çevir
    //   .stateIn(...)         -> bu Flow'u StateFlow'a çevir (her zaman bir "şu anki değeri" olan akış),
    //                            böylece MainActivity collectAsStateWithLifecycle ile dinleyebiliyor
    //
    // Artık MutableStateFlow ve update yok: listeyi biz elle değiştirmiyoruz.
    // Veritabanı değişince Room yeni listeyi gönderiyor, map yeni paketi yapıyor, ekran yeniden çiziliyor.
    val uiState: StateFlow<HomeUiState> = repository.expenses
        .map { expenses ->
            HomeUiState(
                expenses = expenses,
                // Toplam burada, ViewModel'de hesaplanıyor. Ekran sadece sonucu gösteriyor.
                totalInKurus = expenses.sumOf { it.amountInKurus },
            )
        }
        .stateIn(
            // viewModelScope: ViewModel'e bağlı coroutine alanı. ViewModel silinince içindeki işler de durur.
            scope = viewModelScope,
            // WhileSubscribed(5_000): biri dinlediği sürece veritabanını dinle. Son dinleyici gidince 5 saniye
            // bekle, sonra dur. Telefon yan çevrilirken ekran ~1 saniye dinlemeyi bırakır; 5 saniye sayesinde
            // bu arada veritabanı sorgusu boşuna kapanıp yeniden açılmaz.
            started = SharingStarted.WhileSubscribed(5_000),
            // Veritabanından ilk liste gelene kadar (birkaç milisaniye) ekranın göreceği boş paket.
            initialValue = HomeUiState(),
        )

    // Yeni harcamayı kaydeder. Ekran veriyi kendisi değiştiremez, "şunu ekle" diye bu fonksiyonu çağırır.
    fun addExpense(expense: Expense) {
        // launch: yeni bir coroutine başlat. repository.addExpense suspend olduğu için ancak bir coroutine
        // içinden çağrılabilir. Room yazma işini kendi arka plan iş parçacığında yapar, ekran donmaz.
        // Id'yi artık Room veriyor (Expense'teki autoGenerate = true): harcama id = 0 ile gelir,
        // Room sıradaki numarayı koyar. Kayıt bitince Room getAll() akışından yeni listeyi gönderir,
        // yukarıdaki uiState kendiliğinden güncellenir. Burada listeyle hiç uğraşmıyoruz.
        viewModelScope.launch {
            repository.addExpense(expense)
        }
    }

    // Harcamayı siler. addExpense ile aynı kalıp: coroutine başlat, Repository'ye ilet.
    // Listeden çıkarma işini biz yapmıyoruz: Room silince getAll() akışı yeni listeyi gönderir,
    // uiState kendiliğinden güncellenir, kart ekrandan kalkar ve toplam düşer.
    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            repository.deleteExpense(expense)
        }
    }

    // Düzenlenen harcamayı kaydeder. Yine aynı kalıp: coroutine başlat, Repository'ye ilet.
    // Room satırı güncelleyince getAll() akışı yeni listeyi gönderir, kart yeni değerlerle çizilir.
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
