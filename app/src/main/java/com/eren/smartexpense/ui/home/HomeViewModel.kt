/*
 * HomeViewModel.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfanın ihtiyaç duyduğu her şeyi hazırlar: harcama listesini alır,
 *   toplamı hesaplar ve ikisini tek pakette (HomeUiState) ekrana "sadece okunabilir"
 *   şekilde açar (uiState). Paket değişirse ekran bunu StateFlow sayesinde
 *   kendiliğinden fark eder. addExpense ile listeye yeni harcama eklenir.
 *
 * Ne işe yarar:
 *   Ekranın arkasındaki mantık katmanı. HomeScreen sadece çizer,
 *   veriyi hazırlamak ve hesaplamak buranın işi.
 *   Telefon yan çevrildiğinde ekran baştan kurulur ama ViewModel silinmez,
 *   böylece veri kaybolmaz.
 *
 * Kullandığı dosyalar:
 *   - data/SampleData.kt     -> başlangıçtaki harcama listesi (geçici)
 *   - ui/home/HomeUiState.kt -> ekrana gönderilen paket (liste + toplam)
 *   - data/model/Expense.kt  -> addExpense'e verilen harcamanın tipi
 *   - lifecycle-viewmodel-compose kütüphanesi (app/build.gradle.kts'te ekli) -> ViewModel sınıfı
 *
 * Bu dosyayı kullanan:
 *   - MainActivity.kt -> viewModel() ile bu sınıfı istiyor, uiState'i dinleyip HomeScreen'e veriyor,
 *                        formdan (AddExpenseScreen) gelen harcamayı addExpense() ile ekliyor
 *
 * Yapılacaklar:
 *   - Room gelince SampleData yerine Repository'den gelen veri kullanılacak.
 */
package com.eren.smartexpense.ui.home

import androidx.lifecycle.ViewModel
import com.eren.smartexpense.data.SampleData
import com.eren.smartexpense.data.model.Expense
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

// ": ViewModel()" -> HomeViewModel bir ViewModel'dir.
// Ekran döndürülünce silinmeme özelliği oradan geliyor, biz ayrıca bir şey yazmıyoruz.
class HomeViewModel : ViewModel() {

    // Ekranın ihtiyacı olan her şey tek pakette: liste + hesaplanmış toplam.
    // Değeri değiştirilebilen kutu (MutableStateFlow).
    // private: ekran bu kutuya dokunamaz, içini sadece ViewModel değiştirebilir.
    // Başındaki alt çizgi (_) bir gelenek: "bu içerideki, değiştirilebilen versiyon" demek.
    private val _uiState = MutableStateFlow(
        HomeUiState(
            expenses = SampleData.expenses,
            // Toplam burada, ViewModel'de hesaplanıyor. Ekran sadece sonucu gösteriyor.
            totalInKurus = SampleData.expenses.sumOf { it.amountInKurus },
        )
    )

    // Aynı kutunun dışarıya açılan, sadece okunabilen hali. MainActivity bunu dinliyor.
    // StateFlow<HomeUiState>: içinde ekran paketi olan, değişince haber veren bir akış.
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    // Listeye yeni bir harcama ekler. Ekran veriyi kendisi değiştiremez,
    // "şunu ekle" diye bu fonksiyonu çağırır. Değiştirme işi sadece burada yapılır.
    fun addExpense(expense: Expense) {
        // update: kutudaki mevcut paketi (current) alır, süslü parantezin
        // sonunda döndürdüğümüz yeni paketi kutuya koyar. Kutu değişince
        // uiState'i dinleyen MainActivity bunu fark eder ve ekran yeniden çizilir.
        _uiState.update { current ->
            // Yeni id = listedeki en büyük id + 1. Liste boşsa maxOfOrNull null döner,
            // ?: (Elvis) o zaman 0L'yi kullanır, yani ilk harcamanın id'si 1 olur.
            // Id'yi ekran değil ViewModel veriyor, çünkü listede hangi id'lerin dolu olduğunu sadece burası biliyor.
            // (Room gelince id'yi veritabanı kendisi verecek, bu satır gidecek.)
            val nextId = (current.expenses.maxOfOrNull { it.id } ?: 0L) + 1
            // Gelen harcamanın kopyası, sadece id'si yeni.
            // Aynı id'li iki satır olursa HomeScreen'deki LazyColumn (key = { it.id }) çöker.
            val newExpense = expense.copy(id = nextId)

            // List değiştirilemez, o yüzden + ile yeni bir liste oluşturuyoruz.
            // Yeni harcama en üstte, eskiler onun altında.
            val newList = listOf(newExpense) + current.expenses
            // copy: eski paketi bozmadan, verdiğimiz alanları değiştirilmiş yeni bir paket yapar.
            current.copy(
                expenses = newList,
                totalInKurus = newList.sumOf { it.amountInKurus }, // toplam yeni listeye göre yeniden hesaplanıyor
            )
        }
    }
}   
