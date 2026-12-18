package com.eren.smartexpense.ui.budget

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.settings.AppSettings
import com.eren.smartexpense.ui.home.buildHomeUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

// Kategori sınırlarının kuralları: BudgetUiState.kt (saf fonksiyonlar, emülatör gerekmez).
class CategoryLimitsTest {

    private val december = YearMonth.of(2026, 12)

    private fun expense(category: Category, lira: Long, date: LocalDate = december.atDay(5)) =
        Expense(storeName = "x", amountInKurus = lira * 100, date = date, category = category)

    private fun limit(spentKurus: Long, limitKurus: Long) =
        categoryLimits(mapOf(Category.FOOD to limitKurus), mapOf(Category.FOOD to spentKurus)).single()

    @Test
    fun status_changesAt80PercentAndAboveLimit() {
        assertEquals(LimitStatus.OK, limit(79_99, 100_00).status)
        assertEquals(LimitStatus.NEAR, limit(80_00, 100_00).status)
        assertEquals(LimitStatus.NEAR, limit(100_00, 100_00).status) // tam sınırda: henüz aşılmadı
        assertEquals(LimitStatus.OVER, limit(100_01, 100_00).status)
    }

    @Test
    fun limits_sortedByFullness_notByAmount() {
        val rows = categoryLimits(
            mapOf(Category.GROCERY to 3_000_00L, Category.FOOD to 2_000_00L, Category.TRANSPORT to 1_500_00L),
            mapOf(Category.GROCERY to 1_640_00L, Category.FOOD to 1_850_00L, Category.TRANSPORT to 1_650_00L),
        )
        assertEquals(listOf(Category.TRANSPORT, Category.FOOD, Category.GROCERY), rows.map { it.category })
        assertEquals(150_00L, rows.first().progress.overInKurus)
    }

    @Test
    fun warning_onlyWhenNearOrOver() {
        assertNull(limitToWarn(emptyList()))
        assertNull(limitToWarn(listOf(limit(50_00, 100_00))))
        assertEquals(Category.FOOD, limitToWarn(listOf(limit(90_00, 100_00)))?.category)
    }

    @Test
    fun suggestions_areRoundAroundLastMonth() {
        assertEquals(listOf(1_750_00L, 2_000_00L, 2_250_00L), suggestedLimits(1_920_00))
        assertEquals(emptyList<Long>(), suggestedLimits(0))
        assertEquals(listOf(50_00L), suggestedLimits(10_00)) // 0 ve eksi öneriler atılır
    }

    @Test
    fun state_countsOnlyThisMonth_andSplitsCategories() {
        val state = buildBudgetUiState(
            expenses = listOf(
                expense(Category.FOOD, 100),
                expense(Category.BILLS, 640),
                expense(Category.FOOD, 900, LocalDate.of(2026, 11, 30)),
            ),
            budgetInKurus = 1_000_00,
            limits = mapOf(Category.FOOD to 2_000_00L),
            month = december,
        )
        assertEquals(740_00L, state.totalInKurus)
        assertEquals(100_00L, state.limits.single().spentInKurus)
        assertEquals(900_00L, state.previousSpending[Category.FOOD])
        assertEquals(UnlimitedCategory(Category.BILLS, 640_00), state.unlimited.first())
        assertEquals(Category.entries.size - 1, state.unlimited.size)
        assertTrue(state.limitsExceedBudget)
        assertFalse(state.copy(budgetInKurus = null).limitsExceedBudget)
    }

    @Test
    fun home_getsTheMostFilledLimitAsWarning() {
        val settings = AppSettings(categoryLimits = mapOf(Category.FOOD to 100_00L, Category.BILLS to 500_00L))
        val state = buildHomeUiState(listOf(expense(Category.FOOD, 120), expense(Category.BILLS, 450)), settings, december.atDay(10))
        assertEquals(Category.FOOD, state.limitWarning?.category)
        assertEquals(LimitStatus.OVER, state.limitWarning?.status)
    }
}
