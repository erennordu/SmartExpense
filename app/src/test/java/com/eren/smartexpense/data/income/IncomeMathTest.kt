/*
 * IncomeMathTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   IncomeMath.kt'deki saf gelir hesaplarının birim testleri (telefon gerekmez).
 *
 * Kullandığı dosyalar:
 *   - data/income/IncomeMath.kt, data/model/Income.kt, data/model/RecurringIncome.kt, data/model/Subscription.kt
 */
package com.eren.smartexpense.data.income

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Income
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.RecurringIncome
import com.eren.smartexpense.data.model.Subscription
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class IncomeMathTest {

    private fun salary(day: Int, last: String? = null, amount: Long = 3_200_000) =
        RecurringIncome(name = "Maaş", amountInKurus = amount, dayOfMonth = day, lastAddedMonth = last)

    private fun sub(
        amount: Long,
        day: Int = 20,
        kind: PaymentKind = PaymentKind.SUBSCRIPTION,
        last: String? = null,
        remaining: Int? = null,
    ) = Subscription(
        name = "S",
        amountInKurus = amount,
        category = Category.entries.first(),
        dayOfMonth = day,
        kind = kind,
        lastChargedMonth = last,
        remainingInstallments = remaining,
    )

    @Test
    fun isIncomeDue_dayReached_notAddedThisMonth_true() {
        assertTrue(isIncomeDue(salary(15, last = "2026-11"), LocalDate.of(2026, 12, 15)))
    }

    @Test
    fun isIncomeDue_alreadyAddedThisMonth_false() {
        assertFalse(isIncomeDue(salary(15, last = "2026-12"), LocalDate.of(2026, 12, 20)))
    }

    @Test
    fun isIncomeDue_dayNotReached_false() {
        assertFalse(isIncomeDue(salary(15), LocalDate.of(2026, 12, 14)))
    }

    @Test
    fun isIncomeDue_day31_inFebruary_dueOn28th() {
        assertTrue(isIncomeDue(salary(31, last = "2027-01"), LocalDate.of(2027, 2, 28)))
    }

    @Test
    fun incomeInMonth_sumsOnlyThatMonth() {
        val incomes = listOf(
            Income(name = "Ek iş", amountInKurus = 100_000, date = LocalDate.of(2026, 11, 30)),
            Income(name = "Maaş", amountInKurus = 3_500_000, date = LocalDate.of(2026, 12, 1)),
            Income(name = "Satış", amountInKurus = 100_000, date = LocalDate.of(2026, 12, 31)),
        )
        assertEquals(3_600_000L, incomeInMonth(incomes, YearMonth.of(2026, 12)))
    }

    @Test
    fun upcomingRecurringInKurus_countsOnlyNotYetAdded() {
        val today = LocalDate.of(2026, 12, 10)
        val recurring = listOf(
            salary(1, last = "2026-12", amount = 3_000_000), // bu ay eklendi -> sayılmaz
            salary(25, last = "2026-11", amount = 500_000),  // henüz gelmedi -> sayılır
            salary(28, last = null, amount = 200_000),       // hiç eklenmemiş -> sayılır
        )
        assertEquals(700_000L, upcomingRecurringInKurus(recurring, today))
    }

    @Test
    fun upcomingPaymentsInKurus_skipsCardStatement_finished_andAlreadyCharged() {
        val today = LocalDate.of(2026, 12, 10)
        val subs = listOf(
            sub(10_000),                                                   // sayılır
            sub(200_000, kind = PaymentKind.LOAN, remaining = 3),          // sayılır
            sub(999_999, kind = PaymentKind.CARD_STATEMENT),               // kart ekstresi -> sayılmaz
            sub(50_000, kind = PaymentKind.INSTALLMENT_PURCHASE, remaining = 0), // bitti -> sayılmaz
            sub(70_000, day = 5, last = "2026-12"),                        // bu ay düştü -> sayılmaz
        )
        assertEquals(210_000L, upcomingPaymentsInKurus(subs, today))
    }

    @Test
    fun endOfMonthEstimate_canBeNegative() {
        assertEquals(-250_000L, endOfMonthEstimate(-50_000, 0, 200_000))
    }
}
