/*
 * IncomeViewModel.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Gelirlerim sayfasının ViewModel'i. IncomeRepository'deki iki akışı (gelirler + düzenli gelir şablonları)
 *   birleştirip ekranın çizeceği IncomeUiState'i üretir; kaydet/sil isteklerini depoya iletir.
 *
 * Ne işe yarar:
 *   Ekran (IncomeScreen) veritabanını bilmez; sadece bu durumu çizer ve olayları buraya bildirir (MVVM).
 *
 * Kullandığı dosyalar:
 *   - data/IncomeRepository.kt   -> akışlar ve kaydet/sil
 *   - data/income/IncomeMath.kt  -> incomeInMonth (bu ayın toplamı)
 *
 * Bu dosyayı kullananlar:
 *   - ui/income/IncomeRoute.kt -> ViewModel'i oluşturur, durumu ekrana verir
 */
package com.eren.smartexpense.ui.income

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.eren.smartexpense.SmartExpenseApplication
import com.eren.smartexpense.data.IncomeRepository
import com.eren.smartexpense.data.income.incomeInMonth
import com.eren.smartexpense.data.model.Income
import com.eren.smartexpense.data.model.RecurringIncome
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

// Ekranın çizdiği durum:
//   recurring         -> her ay gelen gelir şablonları
//   oneTimeThisMonth  -> bu ay elle girilmiş tek seferlik gelirler (recurringId == null)
//   monthTotalInKurus -> bu ay gelen TÜM gelirlerin toplamı (eklenmiş maaşlar dahil)
data class IncomeUiState(
    val recurring: List<RecurringIncome>,
    val oneTimeThisMonth: List<Income>,
    val monthTotalInKurus: Long,
)

// Saf fonksiyon: Android'siz, birim testle denenebilir.
fun buildIncomeUiState(incomes: List<Income>, recurring: List<RecurringIncome>, today: LocalDate): IncomeUiState {
    val month = YearMonth.from(today)
    return IncomeUiState(
        recurring = recurring,
        // Bu ayki bütün gelir satırları (onaylanmış maaşlar ve ek ödemeler dahil) burada görünür: yanlış onay düzeltilebilsin ya da
        // silinip (geri alınıp) yeniden sorulsun.
        oneTimeThisMonth = incomes.filter { YearMonth.from(it.date) == month },
        monthTotalInKurus = incomeInMonth(incomes, month),
    )
}

class IncomeViewModel(private val repository: IncomeRepository) : ViewModel() {

    // combine: iki akıştan herhangi biri yeni değer yayınlayınca ikisinin son değeriyle yeni durum üretir.
    // null: veriler henüz gelmedi.
    val uiState: StateFlow<IncomeUiState?> = combine(repository.incomes, repository.recurring) { incomes, recurring ->
        buildIncomeUiState(incomes, recurring, LocalDate.now())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // id == 0: yeni şablon -> addRecurring (günü bu ay geçtiyse bu ayın geliri hemen eklenir).
    // Düzenleme: updateRecurring; bu ay eklenmiş satır da düzeltilir, geçmiş aylar değişmez.
    fun saveRecurring(r: RecurringIncome) {
        viewModelScope.launch {
            if (r.id == 0L) repository.addRecurring(r, LocalDate.now()) else repository.updateRecurring(r, LocalDate.now())
        }
    }

    // "+ Ek ödeme" (Gelirlerim satırı): bugünün tarihiyle ayrı bir gelir satırı ekler.
    fun addExtra(recurringId: Long, name: String, amountInKurus: Long) {
        viewModelScope.launch { repository.addExtra(recurringId, name, amountInKurus, LocalDate.now()) }
    }

    fun saveOneTime(i: Income) {
        viewModelScope.launch {
            if (i.id == 0L) repository.addOneTime(i) else repository.updateOneTime(i)
        }
    }

    fun deleteRecurring(r: RecurringIncome) {
        viewModelScope.launch { repository.deleteRecurring(r, LocalDate.now()) }
    }

    fun deleteOneTime(i: Income) {
        viewModelScope.launch { repository.deleteOneTime(i) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as SmartExpenseApplication
                IncomeViewModel(application.container.incomeRepository)
            }
        }
    }
}
