/*
 * BudgetIncomeTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Bütçe penceresinin gelir ipucu hesaplarını dener:
 *     suggestedBudgetInKurus   -> gelirin %80'i, aşağı doğru tam ₺100'e yuvarlanmış
 *     monthlyIncomeForBudget   -> düzenli gelirler toplamı; yoksa bu ayın geliri; o da yoksa null
 *
 * Kullandığı dosyalar:
 *   - main/.../data/income/IncomeMath.kt
 */
package com.eren.smartexpense.data.income

import com.eren.smartexpense.data.model.Income
import com.eren.smartexpense.data.model.RecurringIncome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class BudgetIncomeTest {

    @Test
    fun suggested_isEightyPercent() {
        assertEquals(2_800_000L, suggestedBudgetInKurus(3_500_000L))
    }

    @Test
    fun suggested_roundsDownToWholeHundredLira() {
        // %80 = 2_809_876 kuruş (₺28.098,76) -> aşağı doğru ₺28.000
        assertEquals(2_800_000L, suggestedBudgetInKurus(3_512_345L))
    }

    @Test
    fun suggested_zeroIncomeIsZero() {
        assertEquals(0L, suggestedBudgetInKurus(0L))
    }

    private val month = YearMonth.of(2026, 12)

    @Test
    fun monthlyIncome_prefersRecurringSum() {
        val recurring = listOf(
            RecurringIncome(name = "Maaş", amountInKurus = 3_000_000, dayOfMonth = 1),
            RecurringIncome(name = "Kira", amountInKurus = 500_000, dayOfMonth = 5),
        )
        val incomes = listOf(Income(name = "Prim", amountInKurus = 100_000, date = LocalDate.of(2026, 12, 3)))
        assertEquals(3_500_000L, monthlyIncomeForBudget(recurring, incomes, month))
    }

    @Test
    fun monthlyIncome_fallsBackToThisMonthsIncome() {
        val incomes = listOf(
            Income(name = "Prim", amountInKurus = 100_000, date = LocalDate.of(2026, 12, 3)),
            Income(name = "Eski", amountInKurus = 999_999, date = LocalDate.of(2026, 11, 3)),
        )
        assertEquals(100_000L, monthlyIncomeForBudget(emptyList(), incomes, month))
    }

    @Test
    fun monthlyIncome_noneIsNull() {
        assertNull(monthlyIncomeForBudget(emptyList(), emptyList(), month))
    }
}
