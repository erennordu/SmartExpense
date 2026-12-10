/*
 * UpcomingPaymentsTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   UpcomingPayments.kt'deki saf hesapları dener: sıradaki ödeme tarihi, yaklaşanlar listesi, bildirim seçimi.
 * Ne işe yarar:
 *   Ay sonu, şubat, yıl sonu gibi kenar durumlarda tarih hesabının doğru çıktığını güvenceye alır.
 * Kullandığı dosyalar:
 *   - data/subscriptions/UpcomingPayments.kt, data/model/Subscription.kt
 * Bu dosyayı kullananlar:
 *   - Sadece ./gradlew test
 */
package com.eren.smartexpense.data.subscriptions

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Subscription
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class UpcomingPaymentsTest {

    private fun sub(day: Int, name: String = "Netflix", remaining: Int? = null) = Subscription(
        name = name,
        amountInKurus = 14999,
        category = Category.entries.first(),
        dayOfMonth = day,
        remainingInstallments = remaining,
    )

    @Test
    fun day31InThirtyDayMonthClampsToLastDay() {
        assertEquals(LocalDate.of(2026, 4, 30), nextPaymentDate(31, LocalDate.of(2026, 4, 10)))
    }

    @Test
    fun day31InFebruaryClampsTo28() {
        assertEquals(LocalDate.of(2027, 2, 28), nextPaymentDate(31, LocalDate.of(2027, 2, 1)))
    }

    @Test
    fun day30AfterPassingRollsToNextMonth() {
        // 31 Ocak'ta 30. gün isteyen: bu ayki geçti -> Şubat'ın son günü.
        assertEquals(LocalDate.of(2027, 2, 28), nextPaymentDate(30, LocalDate.of(2027, 1, 31)))
    }

    @Test
    fun yearBoundaryDecToJan() {
        val result = upcomingPayments(listOf(sub(5)), LocalDate.of(2026, 12, 30)).single()
        assertEquals(LocalDate.of(2027, 1, 5), result.date)
        assertEquals(6, result.daysLeft)
    }

    @Test
    fun todayIsPaymentDayGivesZeroDaysLeft() {
        val result = upcomingPayments(listOf(sub(15)), LocalDate.of(2026, 12, 15)).single()
        assertEquals(LocalDate.of(2026, 12, 15), result.date)
        assertEquals(0, result.daysLeft)
    }

    @Test
    fun finishedSubscriptionsAreExcluded() {
        val list = upcomingPayments(listOf(sub(15, remaining = 0), sub(16, "Spor")), LocalDate.of(2026, 12, 10))
        assertEquals(listOf("Spor"), list.map { it.subscription.name })
    }

    @Test
    fun sortedByDateThenName() {
        val list = upcomingPayments(
            listOf(sub(20, "Zeta"), sub(12, "beta"), sub(12, "Alfa")),
            LocalDate.of(2026, 12, 10),
        )
        assertEquals(listOf("Alfa", "beta", "Zeta"), list.map { it.subscription.name })
    }

    // today = 12 Aralık; ödemesi 12'sinde (bugün) ve 13'ünde (yarın) olan abonelikler.
    private val today = LocalDate.of(2026, 12, 12)

    @Test
    fun notify_oneDayBefore_andDueDay() {
        val subs = listOf(sub(12, "Bugun"), sub(13, "Yarin"), sub(15, "UcGun"))
        val result = paymentsToNotify(subs, today, daysBefore = 1, onDueDay = true)
        assertEquals(listOf("Bugun", "Yarin"), result.map { it.subscription.name })
    }

    @Test
    fun notify_dueDayOff_excludesToday() {
        val subs = listOf(sub(12, "Bugun"), sub(13, "Yarin"))
        val result = paymentsToNotify(subs, today, daysBefore = 1, onDueDay = false)
        assertEquals(listOf("Yarin"), result.map { it.subscription.name })
    }

    @Test
    fun notify_sevenDaysBefore() {
        val subs = listOf(sub(12, "Bugun"), sub(13, "Yarin"), sub(19, "YediGun"))
        val result = paymentsToNotify(subs, today, daysBefore = 7, onDueDay = false)
        assertEquals(listOf("YediGun"), result.map { it.subscription.name })
        assertTrue(result.all { it.daysLeft == 7 })
    }
}
