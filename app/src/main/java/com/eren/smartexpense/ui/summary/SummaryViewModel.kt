/*
 * SummaryViewModel.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Aylık özet ekranının arkasındaki mantık. İki şeyi birleştirir:
 *     1) Repository'den gelen canlı harcama listesi
 *     2) Kullanıcının seçtiği ay (başta bu ay; previousMonth() / nextMonth() ile değişir)
 *   Birleşince buildMonthlySummary ile özeti çıkarır ve SummaryUiState paketi olarak sunar (uiState).
 *   Gelecek aya geçilemez: nextMonth() bu aydayken hiçbir şey yapmaz, canGoNext false olur.
 *
 * Ne işe yarar:
 *   MVVM'deki "ViewModel": SummaryScreen sadece çizer, hesap ve durum burada. Harcama eklenir ya da
 *   silinirse Room yeni liste gönderir ve özet kendiliğinden güncellenir. Seçili ay burada durduğu için
 *   telefon yan çevrilince ay sıfırlanmaz. Ekran kapanıp ViewModel silinince (geri tuşu) yine bu aya döner.
 *
 * Kullandığı dosyalar:
 *   - data/ExpenseRepository.kt     -> expenses akışı (veri kaynağı, constructor'dan gelir)
 *   - ui/summary/MonthlySummary.kt  -> buildMonthlySummary ve özet tipleri
 *   - SmartExpenseApplication.kt    -> Factory, Repository'yi oradaki AppContainer'dan alıyor
 *   - lifecycle-viewmodel-compose kütüphanesi -> ViewModel, viewModelScope, viewModelFactory
 *   - kotlinx-coroutines -> MutableStateFlow, combine, stateIn
 *
 * Bu dosyayı kullananlar:
 *   - ui/summary/AnalysisRoute.kt -> "analysis" sekmesinde viewModel(factory = SummaryViewModel.Factory) ile ister,
 *                        uiState'i SummaryScreen'e verir, ok butonlarını previousMonth / nextMonth'a bağlar
 *   - ui/summary/SummaryScreen.kt -> SummaryUiState'i çizer
 *
 * Veri yolu: Room -> ExpenseRepository.expenses --\
 *                                                   combine -> buildMonthlySummary -> uiState -> SummaryScreen
 *            selectedMonth (ok butonları) --------/
 */
package com.eren.smartexpense.ui.summary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.eren.smartexpense.SmartExpenseApplication
import com.eren.smartexpense.data.ExpenseRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.YearMonth

/**
 * Ekranın tek paketi.
 * canGoNext: "sonraki ay" oku açık mı (gelecek aya gidilemez).
 * isLoading: veritabanından ilk liste gelene kadar true; ekran bu sırada "harcama yok" demesin.
 */
data class SummaryUiState(
    val summary: MonthlySummary,
    val canGoNext: Boolean,
    val isLoading: Boolean = true,
)

// today: "bugün" bilgisini dışarıdan alıyoruz (varsayılan: gerçek bugün). LocalDate::now bir fonksiyon
// referansı: "şimdi" lazım olunca çağrılır. Testte sabit bir tarih verip ay geçişlerini deneyebiliriz.
class SummaryViewModel(
    repository: ExpenseRepository,
    private val today: () -> LocalDate = LocalDate::now,
) : ViewModel() {

    // MutableStateFlow: değeri değiştirilebilen, "şu anki değeri" olan akış. Seçili ayı tutuyor.
    // private: dışarıdan sadece previousMonth() / nextMonth() ile değişsin.
    private val selectedMonth = MutableStateFlow(YearMonth.from(today()))

    // combine: iki akıştan HERHANGİ biri değişince (yeni harcama listesi ya da başka ay seçildi)
    // lambda'yı son iki değerle yeniden çalıştırıp tek bir yeni değer üretir.
    val uiState: StateFlow<SummaryUiState> = combine(repository.expenses, selectedMonth) { expenses, month ->
        SummaryUiState(
            summary = buildMonthlySummary(expenses, month),
            canGoNext = month < YearMonth.from(today()),
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        // HomeViewModel'deki gibi: dinleyen kalmayınca 5 saniye bekle (ekran döndürmede sorgu kapanıp açılmasın).
        started = SharingStarted.WhileSubscribed(5_000),
        // İlk liste gelene kadar: boş özet + yükleniyor. canGoNext false: ay bu ay, ileri gidilemez.
        initialValue = SummaryUiState(
            summary = MonthlySummary(selectedMonth.value, 0L, emptyList(), 0L),
            canGoNext = false,
        ),
    )

    // update: değeri "eskisinden yenisini üret" diye güvenli şekilde değiştirir. minusMonths(1): bir ay geri.
    fun previousMonth() {
        selectedMonth.update { it.minusMonths(1) }
    }

    // Bu aydan ileri gidilmez: seçili ay bu aydan küçükse bir ay ileri al, değilse aynen bırak.
    fun nextMonth() {
        val currentMonth = YearMonth.from(today())
        selectedMonth.update { if (it < currentMonth) it.plusMonths(1) else it }
    }

    companion object {
        // HomeViewModel.Factory ile aynı kalıp: Repository'yi AppContainer'dan alıp ViewModel'i kurar.
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as SmartExpenseApplication
                SummaryViewModel(application.container.expenseRepository)
            }
        }
    }
}
