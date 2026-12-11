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

    // ---- pendingIncomes: "Maaşın yattı mı?" kartında sorulacak gelirler ----
    private fun pending(list: List<RecurringIncome>, today: LocalDate) = pendingIncomes(list, today)

    @Test
    fun pending_dayReached_isPending() {
        val result = pending(listOf(salary(15, last = "2026-11")), LocalDate.of(2026, 12, 15))
        assertEquals(1, result.size)
        assertEquals(YearMonth.of(2026, 12), result.single().month)
        assertEquals(LocalDate.of(2026, 12, 15), result.single().payday)
    }

    @Test
    fun pending_dayNotReached_isNotPending() {
        assertTrue(pending(listOf(salary(15, last = "2026-11")), LocalDate.of(2026, 12, 14)).isEmpty())
    }

    // 30'unda yatan maaş ayın 2'sinde de sorulur (geçen ay).
    @Test
    fun pending_previousMonth_stillAsked() {
        val result = pending(listOf(salary(30, last = "2026-10")), LocalDate.of(2026, 12, 2))
        assertEquals(listOf(YearMonth.of(2026, 11)), result.map { it.month })
    }

    // İki ay geriye gidilmez: Ekim sorulmaz.
    @Test
    fun pending_twoMonthsBack_notAsked() {
        val result = pending(listOf(salary(30, last = "2026-09")), LocalDate.of(2026, 12, 2))
        assertEquals(listOf(YearMonth.of(2026, 11)), result.map { it.month })
    }

    // Aynı şablon için en eski bekleyen ay sorulur; cevaplanınca sıradaki ay görünür (yoksa yeni ay eskiyi örterdi).
    @Test
    fun pending_bothMonths_onlyOldestPerTemplate() {
        val result = pending(listOf(salary(1, last = "2026-10")), LocalDate.of(2026, 12, 5))
        assertEquals(listOf(YearMonth.of(2026, 11)), result.map { it.month })
        val after = pending(listOf(salary(1, last = "2026-11")), LocalDate.of(2026, 12, 5))
        assertEquals(listOf(YearMonth.of(2026, 12)), after.map { it.month })
    }

    @Test
    fun pending_alreadyAnswered_notPending() {
        assertTrue(pending(listOf(salary(15, last = "2026-12")), LocalDate.of(2026, 12, 20)).isEmpty())
    }

    // Bu ay cevaplandıysa geçen ay da cevaplanmış sayılır (lastAddedMonth "şu aya kadar" demektir).
    @Test
    fun pending_thisMonthAnswered_previousNotAskedAgain() {
        assertTrue(pending(listOf(salary(1, last = "2026-12")), LocalDate.of(2026, 12, 5)).isEmpty())
    }

    @Test
    fun pending_snoozedUntilTomorrow_hiddenToday() {
        val s = salary(5, last = "2026-11").copy(snoozedUntil = LocalDate.of(2026, 12, 11))
        assertTrue(pending(listOf(s), LocalDate.of(2026, 12, 10)).isEmpty())
    }

    @Test
    fun pending_snoozeEnds_shownAgainTomorrow() {
        val s = salary(5, last = "2026-11").copy(snoozedUntil = LocalDate.of(2026, 12, 11))
        assertEquals(1, pending(listOf(s), LocalDate.of(2026, 12, 11)).size)
    }

    @Test
    fun pending_day31_inFebruary_pendingOn28th() {
        val s = salary(31, last = "2027-01")
        assertTrue(pending(listOf(s), LocalDate.of(2027, 2, 27)).isEmpty())
        val result = pending(listOf(s), LocalDate.of(2027, 2, 28))
        assertEquals(LocalDate.of(2027, 2, 28), result.single().payday)
    }

    @Test
    fun pending_neverAnswered_newTemplateGuard_notRelevantHere() {
        // lastAddedMonth = null: ikisi de sorulur. (Yeni şablonu geçen aya "cevaplandı" yazmak depoya ait: IncomeDaoTest.)
        val result = pending(listOf(salary(1)), LocalDate.of(2026, 12, 5))
        assertEquals(listOf(YearMonth.of(2026, 11)), result.map { it.month })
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
