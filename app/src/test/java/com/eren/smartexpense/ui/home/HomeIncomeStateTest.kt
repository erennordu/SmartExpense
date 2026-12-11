/*
 * HomeIncomeStateTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   buildHomeUiState'in gelir alanlarını dener: gelen, kalan (gelen - giden), ay sonu tahmini ve
 *   "hiç gelir yok" durumu.
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/home/HomeUiState.kt (buildHomeUiState)
 */
package com.eren.smartexpense.ui.home

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.model.Income
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.RecurringIncome
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HomeIncomeStateTest {

    private val today = LocalDate.of(2026, 12, 10)

    @Test
    fun income_left_andEstimate() {
        val state = buildHomeUiState(
            expenses = listOf(
                Expense(id = 1, storeName = "Market", amountInKurus = 2_140_000, date = today, category = Category.GROCERY),
            ),
            settings = AppSettings(),
            today = today,
            subscriptions = listOf(
                Subscription(
                    name = "Telefon", amountInKurus = 200_000, category = Category.LOAN, dayOfMonth = 20,
                    kind = PaymentKind.INSTALLMENT_PURCHASE, remainingInstallments = 5, lastChargedMonth = "2026-11",
                ),
            ),
            incomes = listOf(
                Income(name = "Maaş", amountInKurus = 3_500_000, date = LocalDate.of(2026, 12, 1), recurringId = 1),
                Income(name = "Eski", amountInKurus = 999_999, date = LocalDate.of(2026, 11, 1)),
            ),
            recurringIncomes = listOf(
                RecurringIncome(id = 1, name = "Maaş", amountInKurus = 3_500_000, dayOfMonth = 1, lastAddedMonth = "2026-12"),
            ),
        )
        assertTrue(state.hasAnyIncome)
        assertEquals(3_500_000L, state.incomeInKurus)
        assertEquals(1_360_000L, state.leftInKurus)
        assertEquals(1_160_000L, state.endOfMonthEstimateInKurus)
    }

    @Test
    fun noIncome_hasAnyIncomeFalse() {
        val state = buildHomeUiState(expenses = emptyList(), settings = AppSettings(), today = today)
        assertFalse(state.hasAnyIncome)
        assertEquals(0L, state.incomeInKurus)
    }

    // Onay bekleyen gelir ana sayfa paketine girer ve ay sonu tahmininde beklenen gelir olarak sayılmaya devam eder.
    @Test
    fun pendingIncome_isInState_andStillCountedInEstimate() {
        val state = buildHomeUiState(
            expenses = emptyList(),
            settings = AppSettings(),
            today = today,
            recurringIncomes = listOf(
                RecurringIncome(id = 1, name = "Maaş", amountInKurus = 3_500_000, dayOfMonth = 1, lastAddedMonth = "2026-11"),
            ),
        )
        assertEquals(1, state.pendingIncomes.size)
        assertEquals(3_500_000L, state.endOfMonthEstimateInKurus)
    }

    @Test
    fun snoozedIncome_notInState() {
        val state = buildHomeUiState(
            expenses = emptyList(),
            settings = AppSettings(),
            today = today,
            recurringIncomes = listOf(
                RecurringIncome(
                    id = 1, name = "Maaş", amountInKurus = 3_500_000, dayOfMonth = 1, lastAddedMonth = "2026-11",
                    snoozedUntil = today.plusDays(1),
                ),
            ),
        )
        assertTrue(state.pendingIncomes.isEmpty())
    }
}
