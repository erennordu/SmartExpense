package com.eren.smartexpense.data.subscriptions

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Subscription
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class SubscriptionChargingTest {

    private fun sub(day: Int, last: String? = null) = Subscription(
        name = "Netflix",
        amountInKurus = 14999,
        category = Category.entries.first(),
        dayOfMonth = day,
        lastChargedMonth = last,
    )

    @Test
    fun clamp31InApril() {
        assertEquals(LocalDate.of(2026, 4, 30), chargeDateIn(YearMonth.of(2026, 4), 31))
    }

    @Test
    fun clamp31InFebruary2027() {
        assertEquals(LocalDate.of(2027, 2, 28), chargeDateIn(YearMonth.of(2027, 2), 31))
    }

    @Test
    fun day29InLeapFebruary() {
        assertEquals(LocalDate.of(2028, 2, 29), chargeDateIn(YearMonth.of(2028, 2), 29))
    }

    @Test
    fun dueOnTheDay() {
        assertTrue(isDue(sub(15), LocalDate.of(2026, 12, 15)))
    }

    @Test
    fun notDueDayBefore() {
        assertFalse(isDue(sub(15), LocalDate.of(2026, 12, 14)))
    }

    @Test
    fun notDueIfAlreadyChargedThisMonth() {
        assertFalse(isDue(sub(15, last = "2026-12"), LocalDate.of(2026, 12, 20)))
    }

    @Test
    fun dueAgainNextMonth() {
        assertTrue(isDue(sub(15, last = "2026-12"), LocalDate.of(2027, 1, 15)))
    }

    @Test
    fun initialLastChargedMonthBeforeDay() {
        assertNull(initialLastChargedMonth(20, LocalDate.of(2026, 12, 10)))
    }

    @Test
    fun initialLastChargedMonthOnOrAfterDay() {
        assertEquals("2026-12", initialLastChargedMonth(10, LocalDate.of(2026, 12, 10)))
        assertEquals("2026-12", initialLastChargedMonth(5, LocalDate.of(2026, 12, 10)))
    }

    @Test
    fun notDueWhenFinished() {
        assertFalse(isDue(sub(15).copy(remainingInstallments = 0), LocalDate.of(2026, 12, 20)))
    }

    @Test
    fun dueWhenInstallmentsRemain() {
        assertTrue(isDue(sub(15).copy(remainingInstallments = 2), LocalDate.of(2026, 12, 15)))
    }

    @Test
    fun isDue_cardStatement_neverDue() {
        val card = sub(15).copy(kind = com.eren.smartexpense.data.model.PaymentKind.CARD_STATEMENT)
        assertFalse(isDue(card, LocalDate.of(2026, 12, 15)))
    }
}
