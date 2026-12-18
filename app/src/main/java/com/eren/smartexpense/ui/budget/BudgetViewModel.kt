/*
 * BudgetViewModel.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Bütçe sayfasının verisini hazırlar ve kullanıcının değişikliklerini kaydettirir.
 *     uiState      -> harcamalar + ayarlar + gelirler birleşir, buildBudgetUiState ile sayfanın durumuna çevrilir
 *     setBudget    -> toplam aylık bütçe (null = kaldır)
 *     setLimit     -> bir kategorinin sınırı (null = kaldır)
 *
 * Ne işe yarar:
 *   Ekran hiçbir şeyi kendisi saklamaz. Sınır kaydedilince SettingsRepository'nin akışı yeni değer yayınlar,
 *   combine yeniden hesaplar, sayfa VE ana sayfadaki Bütçe kutusu kendiliğinden güncellenir.
 *
 * Kullandığı dosyalar:
 *   - data/ExpenseRepository.kt, data/IncomeRepository.kt, data/settings/SettingsRepository.kt
 *   - data/income/IncomeMath.kt -> monthlyIncomeForBudget (toplam bütçe penceresindeki gelir ipucu)
 *   - ui/budget/BudgetUiState.kt -> buildBudgetUiState
 *
 * Bu dosyayı kullanan:
 *   - ui/budget/BudgetScreen.kt -> BudgetRoute
 */
package com.eren.smartexpense.ui.budget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.eren.smartexpense.SmartExpenseApplication
import com.eren.smartexpense.data.ExpenseRepository
import com.eren.smartexpense.data.IncomeRepository
import com.eren.smartexpense.data.income.monthlyIncomeForBudget
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.settings.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth

class BudgetViewModel(
    expenseRepository: ExpenseRepository,
    incomeRepository: IncomeRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    // null: veriler henüz gelmedi.
    val uiState: StateFlow<BudgetUiState?> = combine(
        expenseRepository.expenses,
        settingsRepository.settings,
        incomeRepository.incomes,
        incomeRepository.recurring,
    ) { expenses, settings, incomes, recurring ->
        val month = YearMonth.now()
        buildBudgetUiState(
            expenses = expenses,
            budgetInKurus = settings.monthlyBudgetInKurus,
            limits = settings.categoryLimits,
            month = month,
            monthlyIncomeInKurus = monthlyIncomeForBudget(recurring, incomes, month),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setBudget(kurus: Long?) {
        viewModelScope.launch { settingsRepository.setMonthlyBudget(kurus) }
    }

    fun setLimit(category: Category, kurus: Long?) {
        viewModelScope.launch { settingsRepository.setCategoryLimit(category, kurus) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as SmartExpenseApplication).container
                BudgetViewModel(container.expenseRepository, container.incomeRepository, container.settingsRepository)
            }
        }
    }
}
