/*
 * NoticeRulesTest.kt
 * ------------------------------------------------------------
 * Ne yapar: Maaş, bütçe ve ay sonu bildirimlerinin ne zaman gideceğini (NoticeRules.kt) dener.
 * Bu dosyayı kullanan: uygulama kullanmıyor; ./gradlew test çalıştırır (emülatör gerekmez).
 */
package com.eren.smartexpense.notifications

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.model.RecurringIncome
import com.eren.smartexpense.ui.budget.LimitStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class NoticeRulesTest {

    private val december = YearMonth.of(2026, 12)

    private fun expense(amount: Long, category: Category, date: String) =
        Expense(storeName = "x", amountInKurus = amount, date = LocalDate.parse(date), category = category)

    private val salary = RecurringIncome(id = 1, name = "Maaş", amountInKurus = 3_500_000, dayOfMonth = 5, lastAddedMonth = "2026-11")

    private fun asked(day: Int, r: RecurringIncome = salary) =
        incomeQuestionsToNotify(listOf(r), LocalDate.of(2026, 12, day)).isNotEmpty()

    @Test
    fun salary_dailyForAWeek_thenWeekly() {
        assertEquals(listOf(5, 6, 7, 8, 9, 10, 11, 12, 19, 26), (1..31).filter { asked(it) })
    }

    @Test
    fun salary_notAskedWhenAnsweredOrSnoozed() {
        assertTrue(!asked(5, salary.copy(lastAddedMonth = "2026-12")))
        val snoozed = salary.copy(snoozedUntil = LocalDate.of(2026, 12, 6))
        assertTrue(!asked(5, snoozed))
        assertTrue(asked(6, snoozed))
    }

    @Test
    fun budget_alertsFrom80Percent_totalFirst() {
        val expenses = listOf(
            expense(80_000, Category.TRANSPORT, "2026-12-02"),
            expense(79_999, Category.GROCERY, "2026-12-03"),
            expense(500_000, Category.GROCERY, "2026-11-03"), // geçen ay sayılmaz
        )
        val limits = mapOf(Category.TRANSPORT to 100_000L, Category.GROCERY to 100_000L)
        val alerts = budgetAlerts(expenses, 150_000, limits, december)
        assertEquals(listOf(null to LimitStatus.OVER, Category.TRANSPORT to LimitStatus.NEAR), alerts.map { it.category to it.status })
        assertEquals(80, alerts[1].percent)
        assertTrue(budgetAlerts(expenses, null, emptyMap(), december).isEmpty())
    }

    @Test
    fun budget_nearAndOverAreToldOnceEach() {
        val near = BudgetAlert(Category.GROCERY, 100_000, 90_000, LimitStatus.NEAR)
        val over = near.copy(spentInKurus = 110_000, status = LimitStatus.OVER)
        fun isNew(alert: BudgetAlert, told: BudgetAlert?, toldMonth: YearMonth = december) =
            newBudgetAlerts(listOf(alert), told?.let { mapOf(it.key to it.mark(toldMonth)) } ?: emptyMap(), december).isNotEmpty()

        assertTrue(isNew(near, null))
        assertTrue(!isNew(near, near))
        assertTrue(isNew(over, near))
        assertTrue(!isNew(over, over))
        assertTrue(!isNew(near, over))
        assertTrue(isNew(near, near, december.minusMonths(1)))              // yeni ay
        assertTrue(isNew(near, near.copy(limitInKurus = 95_000)))           // sınır değişti
    }

    @Test
    fun summary_sentOnceInFirstWeekOfNextMonth() {
        val expenses = listOf(
            expense(100_000, Category.GROCERY, "2026-12-31"),
            expense(50_000, Category.TRANSPORT, "2026-12-01"),
            expense(200_000, Category.GROCERY, "2026-11-10"),
        )
        val january = LocalDate.of(2027, 1, 1)
        assertEquals(MonthSummary(december, 150_000, -50_000, Category.GROCERY), monthSummaryToNotify(expenses, january, "2026-11"))
        assertNull(monthSummaryToNotify(expenses, january, "2026-12"))
        assertNull(monthSummaryToNotify(expenses, LocalDate.of(2027, 1, 8), null))
        assertNull(monthSummaryToNotify(expenses, LocalDate.of(2026, 12, 31), "2026-11"))
        assertNull(monthSummaryToNotify(emptyList(), january, null))
        assertNull(monthSummaryToNotify(expenses.take(2), january, null)!!.differenceInKurus)
    }
}
