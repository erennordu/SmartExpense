/*
 * IncomeViewModel.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Gelir – Gider sayfasının ViewModel'i. Üç akışı (gelirler + düzenli gelir şablonları + harcamalar)
 *   birleştirip ekranın çizeceği IncomeUiState'i üretir; kaydet/sil isteklerini depoya iletir.
 *   Harcamalar yalnızca okunur: sayfanın "Gider" tarafındaki bu ayın özeti için (toplam, kategoriler, liste).
 *
 * Ne işe yarar:
 *   Ekran (IncomeScreen) veritabanını bilmez; sadece bu durumu çizer ve olayları buraya bildirir (MVVM).
 *
 * Kullandığı dosyalar:
 *   - data/IncomeRepository.kt   -> akışlar ve kaydet/sil
 *   - data/ExpenseRepository.kt  -> harcamalar akışı (yalnızca okuma)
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
import com.eren.smartexpense.data.ExpenseRepository
import com.eren.smartexpense.data.IncomeRepository
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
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
//   --- "Gider" tarafı (bu ay) ---
//   expensesThisMonth    -> bu ayın harcamaları, yeniden eskiye
//   expenseTotalInKurus  -> bu ayın toplam gideri
//   expenseByCategory    -> kategori toplamları, büyükten küçüğe
//   expenseShareOfIncome -> gider / gelir (0.25 = %25); bu ay hiç gelir yoksa null (oran anlamsız)
//   leftInKurus          -> gelir - gider (eksi olabilir)
data class IncomeUiState(
    val recurring: List<RecurringIncome>,
    val oneTimeThisMonth: List<Income>,
    val monthTotalInKurus: Long,
    val expensesThisMonth: List<Expense> = emptyList(),
    val expenseTotalInKurus: Long = 0,
    val expenseByCategory: List<CategoryTotal> = emptyList(),
    val expenseShareOfIncome: Double? = null,
    val leftInKurus: Long = monthTotalInKurus - expenseTotalInKurus,
)

// Bir kategorinin bu ayki toplam harcaması ("🛒 Market ₺201,00").
data class CategoryTotal(val category: Category, val amountInKurus: Long)

// Saf fonksiyon: Android'siz, birim testle denenebilir.
fun buildIncomeUiState(
    incomes: List<Income>,
    recurring: List<RecurringIncome>,
    today: LocalDate,
    expenses: List<Expense> = emptyList(),
): IncomeUiState {
    val month = YearMonth.from(today)
    val incomeTotal = incomeInMonth(incomes, month)
    // Bu ayın harcamaları; aynı gündekiler için en son eklenen (büyük id) üstte.
    val monthExpenses = expenses
        .filter { YearMonth.from(it.date) == month }
        .sortedWith(compareByDescending<Expense> { it.date }.thenByDescending { it.id })
    val expenseTotal = monthExpenses.sumOf { it.amountInKurus }
    // groupBy: kategoriye göre gruplar; her grubun tutarları toplanır, sonra büyükten küçüğe dizilir.
    val byCategory = monthExpenses
        .groupBy { it.category }
        .map { (category, list) -> CategoryTotal(category, list.sumOf { it.amountInKurus }) }
        .sortedByDescending { it.amountInKurus }
    return IncomeUiState(
        expensesThisMonth = monthExpenses,
        expenseTotalInKurus = expenseTotal,
        expenseByCategory = byCategory,
        expenseShareOfIncome = if (incomeTotal > 0) expenseTotal.toDouble() / incomeTotal else null,
        leftInKurus = incomeTotal - expenseTotal,
        recurring = recurring,
        // Bu ayki bütün gelir satırları (onaylanmış maaşlar ve ek ödemeler dahil) burada görünür: yanlış onay düzeltilebilsin ya da
        // silinip (geri alınıp) yeniden sorulsun.
        oneTimeThisMonth = incomes.filter { YearMonth.from(it.date) == month },
        monthTotalInKurus = incomeTotal,
    )
}

class IncomeViewModel(
    private val repository: IncomeRepository,
    expenseRepository: ExpenseRepository,
) : ViewModel() {

    // combine: üç akıştan herhangi biri yeni değer yayınlayınca hepsinin son değeriyle yeni durum üretir.
    // null: veriler henüz gelmedi.
    val uiState: StateFlow<IncomeUiState?> = combine(
        repository.incomes,
        repository.recurring,
        expenseRepository.expenses,
    ) { incomes, recurring, expenses ->
        buildIncomeUiState(incomes, recurring, LocalDate.now(), expenses)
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
                IncomeViewModel(application.container.incomeRepository, application.container.expenseRepository)
            }
        }
    }
}
