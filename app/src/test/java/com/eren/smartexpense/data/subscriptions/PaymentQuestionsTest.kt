package com.eren.smartexpense.data.subscriptions

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.model.PaymentAnswer
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

// "Kira ödendi mi?" kuralları: PaymentQuestions.kt (saf fonksiyonlar).
class PaymentQuestionsTest {

    private val december = YearMonth.of(2026, 12)
    private fun day(d: Int) = december.atDay(d)

    private val rent = Subscription(
        id = 1, name = "Kira", amountInKurus = 15_000_00, category = Category.RENT, dayOfMonth = 18,
        askFirst = true, lastChargedMonth = "2026-11",
    )

    private fun pending(sub: Subscription, today: LocalDate) = pendingPayments(listOf(sub), today).singleOrNull()

    @Test
    fun asksOnDueDay_andCountsLateDays() {
        assertNull(pending(rent, day(17)))
        assertEquals(0, pending(rent, day(18))?.daysLate)
        assertEquals(2, pending(rent, day(20))?.daysLate)
    }

    @Test
    fun automaticPayment_isNeverAsked_andAskedPaymentIsNeverCharged() {
        assertNull(pending(rent.copy(askFirst = false), day(20)))
        assertTrue(isDue(rent.copy(askFirst = false), day(20)))
        assertFalse(isDue(rent, day(20)))
    }

    @Test
    fun notYet_hidesUntilTomorrow_butStaysOnPaymentsPage() {
        val snoozed = rent.copy(snoozedUntil = day(19))
        assertNull(pending(snoozed, day(18)))
        assertEquals(1, pendingPayments(listOf(snoozed), day(18), includeSnoozed = true).size)
        assertEquals(1, pending(snoozed, day(19))?.daysLate)
        assertTrue(questionsToNotify(listOf(snoozed), day(18)).isEmpty())
    }

    @Test
    fun unansweredMonths_areAskedOldestFirst_acrossYearEnd() {
        val january = LocalDate.of(2027, 1, 20)
        assertEquals(december, pending(rent, january)?.month)
        assertEquals(YearMonth.of(2027, 1), pending(afterSkipped(rent, december), january)?.month)
    }

    // Bildirimler > Geciken ödemeler kapalı: yalnız ödeme gününde sorulur.
    @Test
    fun lateNotificationsOff_asksOnlyOnDueDay() {
        val days = (0..22).filter { questionsToNotify(listOf(rent), day(18).plusDays(it.toLong()), includeLate = false).isNotEmpty() }
        assertEquals(listOf(0), days)
    }

    @Test
    fun notifications_dailyForAWeek_thenWeekly() {
        val days = (0..22).filter { questionsToNotify(listOf(rent), day(18).plusDays(it.toLong())).isNotEmpty() }
        assertEquals((0..7).toList() + listOf(14, 21), days)
    }

    @Test
    fun turningAskOn_neverAsksOldMonths() {
        // Eylül'de girilmiş kart; 18 Aralık'ta "Bana sor" açılıyor.
        val old = rent.copy(lastChargedMonth = "2026-09")
        assertEquals("2026-12", startMonthForAsking(old.copy(dayOfMonth = 10), day(18)))
        assertEquals("2026-11", startMonthForAsking(old.copy(dayOfMonth = 25), day(18)))
        // Günü tam bugün: bugün sorulsun.
        assertEquals("2026-11", startMonthForAsking(old.copy(dayOfMonth = 18), day(18)))
        assertEquals("2026-11", startMonthForAsking(old.copy(dayOfMonth = 25, lastChargedMonth = null), day(18)))
        assertEquals("2026-12", startMonthForAsking(old.copy(dayOfMonth = 25, lastChargedMonth = "2026-12"), day(18)))
    }

    @Test
    fun paid_thenUndo_returnsToTheSameQuestion() {
        val loan = rent.copy(kind = PaymentKind.LOAN, remainingInstallments = 1)
        val paid = afterPaid(loan, december, expenseId = 9, amountInKurus = loan.amountInKurus)
        assertTrue(paid.isFinished)
        assertFalse(canAnswer(paid, december, day(20)))
        assertEquals(loan, afterUndo(paid, december))
    }

    @Test
    fun skipped_doesNotUseAnInstallment_evenAfterUndo() {
        val loan = rent.copy(remainingInstallments = 5)
        val skipped = afterSkipped(loan, december)
        assertEquals(5, skipped.remainingInstallments)
        assertEquals(loan, afterUndo(skipped, december))
    }

    @Test
    fun canAnswer_onlyTheMonthBeingAsked() {
        assertTrue(canAnswer(rent, december, day(18)))
        assertFalse(canAnswer(rent, december, day(17)))
        assertFalse(canAnswer(rent, YearMonth.of(2026, 11), day(18)))
    }

    @Test
    fun varyingBill_remembersThePaidAmount_fixedRentDoesNot() {
        assertEquals(700_00L, afterPaid(rent.copy(amountVaries = true), december, 1, 700_00).amountInKurus)
        assertEquals(15_000_00L, afterPaid(rent, december, 1, 14_000_00).amountInKurus)
    }

    @Test
    fun monthPage_splitsWaitingComingAndDone() {
        val today = day(18)
        val loan = rent.copy(id = 2, name = "Kredi", amountInKurus = 3_200_00, dayOfMonth = 22)
        val netflix = rent.copy(id = 3, name = "Netflix", askFirst = false, dayOfMonth = 7, lastChargedMonth = "2026-12")
        val skipped = afterSkipped(rent.copy(id = 4, name = "Aidat", dayOfMonth = 5), december)
        val justAdded = rent.copy(id = 5, name = "Yeni", dayOfMonth = 2, lastChargedMonth = "2026-12")
        val card = afterPaid(rent.copy(id = 6, name = "Kart", amountInKurus = 0, kind = PaymentKind.CARD_STATEMENT, dayOfMonth = 3), december, null, 0)
        val expenses = listOf(
            Expense(id = 8, storeName = "Netflix", amountInKurus = 230_00, date = day(7), category = Category.OTHER, subscriptionId = 3),
        )

        val page = buildMonthPayments(listOf(rent, loan, netflix, skipped, justAdded, card), expenses, today)

        assertEquals(listOf("Kira"), page.waiting.map { it.payment.name })
        assertEquals(listOf("Kredi"), page.coming.map { it.payment.name })
        assertEquals(setOf("Netflix", "Aidat", "Kart"), page.done.map { it.payment.name }.toSet())
        assertNull(page.done.first { it.payment.name == "Netflix" }.answer)
        assertEquals(PaymentAnswer.PAID, page.done.first { it.payment.name == "Kart" }.answer)
        assertEquals(18_200_00L, page.leftInKurus)
        assertEquals(2, page.paidCount)
        assertEquals(4, page.totalCount)
    }
}
