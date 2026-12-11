/*
 * IncomeExpenseSummaryTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Gelir – Gider sayfasının "Gider" tarafının hesabını (buildIncomeUiState içindeki gider özeti) dener:
 *     - yalnızca bu ayın harcamaları alınır (geçen ay ve gelecek ay dışarıda)
 *     - harcamalar yeniden eskiye sıralanır
 *     - toplam gider doğru toplanır
 *     - kategoriler tutara göre büyükten küçüğe dizilir
 *     - gelire oran ve kalan doğru hesaplanır; gelir yoksa oran yoktur (null)
 *
 * Ne işe yarar:
 *   Para hesabı yanlış olursa kullanıcı yanlış "kaldı" görür. Bu saf (Android'siz) bir fonksiyon olduğu için
 *   bilgisayarda hızlıca denenir (test/ klasörü, emülatör gerekmez).
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/income/IncomeViewModel.kt -> buildIncomeUiState, IncomeUiState, CategoryTotal
 */
package com.eren.smartexpense.ui.income

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.model.Income
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class IncomeExpenseSummaryTest {

    private val today = LocalDate.of(2026, 12, 12)

    private fun expense(id: Long, amount: Long, date: LocalDate, category: Category = Category.GROCERY) =
        Expense(id = id, storeName = "S$id", amountInKurus = amount, date = date, category = category)

    @Test
    fun onlyThisMonthsExpenses_newestFirst_andTotal() {
        val state = buildIncomeUiState(
            incomes = emptyList(),
            recurring = emptyList(),
            today = today,
            expenses = listOf(
                expense(1, 12_550, LocalDate.of(2026, 12, 8)),
                expense(2, 7_550, LocalDate.of(2026, 12, 2)),
                expense(3, 99_900, LocalDate.of(2026, 11, 30)), // geçen ay: dışarıda
                expense(4, 5_000, LocalDate.of(2027, 1, 1)), // gelecek ay: dışarıda
                expense(5, 1_000, LocalDate.of(2026, 12, 10)),
            ),
        )
        assertEquals(listOf(5L, 1L, 2L), state.expensesThisMonth.map { it.id })
        assertEquals(21_100L, state.expenseTotalInKurus)
    }

    @Test
    fun categories_sortedByAmountDescending() {
        val state = buildIncomeUiState(
            incomes = emptyList(),
            recurring = emptyList(),
            today = today,
            expenses = listOf(
                expense(1, 1_000, today, Category.FOOD),
                expense(2, 5_000, today, Category.GROCERY),
                expense(3, 2_000, today, Category.FOOD),
                expense(4, 500, today, Category.TRANSPORT),
            ),
        )
        assertEquals(
            listOf(
                CategoryTotal(Category.GROCERY, 5_000),
                CategoryTotal(Category.FOOD, 3_000),
                CategoryTotal(Category.TRANSPORT, 500),
            ),
            state.expenseByCategory,
        )
    }

    @Test
    fun ratioAndLeft_useThisMonthsIncome() {
        val state = buildIncomeUiState(
            incomes = listOf(Income(id = 1, name = "Maaş", amountInKurus = 1_000_000, date = today)),
            recurring = emptyList(),
            today = today,
            expenses = listOf(expense(1, 250_000, today)),
        )
        assertEquals(0.25, state.expenseShareOfIncome!!, 1e-9)
        assertEquals(750_000L, state.leftInKurus)
    }

    @Test
    fun noIncome_meansNoRatio_andNegativeLeft() {
        val state = buildIncomeUiState(
            incomes = emptyList(),
            recurring = emptyList(),
            today = today,
            expenses = listOf(expense(1, 20_100, today)),
        )
        assertNull(state.expenseShareOfIncome)
        assertEquals(-20_100L, state.leftInKurus)
    }
}
