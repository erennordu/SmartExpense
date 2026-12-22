/*
 * PaymentDraftTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   buildPayment ve firstPaymentDate fonksiyonlarının birim testleri: aylık taksit doğru hesaplanıyor mu, eksik bilgide
 *   null dönüyor mu, ilk ödeme günü doğru aya düşüyor mu?
 *
 * Ne işe yarar:
 *   Asistanın yanlış tutarda ya da yanlış günde bir taksit veya abonelik önermesini, telefon olmadan yakalar.
 *
 * Kullandığı dosyalar:
 *   - data/ask/PaymentDraft.kt   -> test edilen fonksiyonlar
 *   - data/ask/SpendingQuery.kt  -> girdi
 *   - data/model/Subscription.kt -> beklenen satır
 *   - data/subscriptions/SubscriptionCharging.kt -> isDue, initialLastChargedMonth: ilk ödeme günü bunlarla uyuşmalı
 *
 * Bu dosyayı kullananlar:
 *   - Gradle (./gradlew test) -> testleri çalıştırır
 */
package com.eren.smartexpense.data.ask

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.model.SubscriptionIcon
import com.eren.smartexpense.data.subscriptions.initialLastChargedMonth
import com.eren.smartexpense.data.subscriptions.isDue
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentDraftTest {

    private val today = LocalDate.of(2026, 12, 16)

    // Eksiksiz iki örnek; testler copy ile tek bir alanı değiştirir.
    private val furniture = SpendingQuery(
        type = QueryType.ADD_INSTALLMENT, store = "Mobilya", amountInKurus = 200_000, installments = 5,
    )
    private val netflix = SpendingQuery(
        type = QueryType.ADD_SUBSCRIPTION, category = Category.ENTERTAINMENT, store = "Netflix", amountInKurus = 22_999, dayOfMonth = 5,
    )

    // --- Taksitli alışveriş ---

    @Test
    fun `2000 TL in 5 installments is 400 TL a month`() {
        val expected = Subscription(
            name = "Mobilya",
            amountInKurus = 40_000,
            category = Category.LOAN,
            dayOfMonth = 16, // gün söylenmedi: bugünün günü
            icon = SubscriptionIcon.LOAN,
            kind = PaymentKind.INSTALLMENT_PURCHASE,
            remainingInstallments = 5,
            totalInstallments = 5,
            totalPriceInKurus = 200_000,
        )
        assertEquals(expected, buildPayment(furniture, today))
    }

    @Test
    fun `monthly amount is kept and the total is multiplied`() {
        val payment = buildPayment(furniture.copy(amountInKurus = 40_000, amountIsMonthly = true, dayOfMonth = 3), today)
        assertEquals(40_000L, payment?.amountInKurus)
        assertEquals(200_000L, payment?.totalPriceInKurus)
        assertEquals(3, payment?.dayOfMonth)
    }

    @Test
    fun `monthly installment is rounded and the total stays as said`() {
        // 1000 TL / 3 = 333,33 TL; 1000,01 TL / 2 = 500,005 -> yarım yukarı 500,01 TL
        val thirds = buildPayment(furniture.copy(amountInKurus = 100_000, installments = 3), today)
        assertEquals(33_333L, thirds?.amountInKurus)
        assertEquals(100_000L, thirds?.totalPriceInKurus)
        assertEquals(50_001L, buildPayment(furniture.copy(amountInKurus = 100_001, installments = 2), today)?.amountInKurus)
    }

    @Test
    fun `installment that rounds to zero is rejected`() {
        assertNull(buildPayment(furniture.copy(amountInKurus = 1, installments = 3), today))
    }

    @Test
    fun `total above the cap is rejected`() {
        // 250.000 TL x 4 tam sınırda (1.000.000 TL), x 5 sınırın üstünde.
        val monthly = furniture.copy(amountInKurus = 25_000_000, amountIsMonthly = true)
        assertEquals(100_000_000L, buildPayment(monthly.copy(installments = 4), today)?.totalPriceInKurus)
        assertNull(buildPayment(monthly.copy(installments = 5), today))
    }

    @Test
    fun `installment with a missing piece is rejected`() {
        assertNull(buildPayment(furniture.copy(store = null), today))
        assertNull(buildPayment(furniture.copy(store = "  "), today))
        assertNull(buildPayment(furniture.copy(amountInKurus = null), today))
        assertNull(buildPayment(furniture.copy(installments = null), today))
        assertNull(buildPayment(furniture.copy(needsClarification = true), today))
    }

    // --- Abonelik ---

    @Test
    fun `subscription keeps its amount category and day`() {
        val expected = Subscription(
            name = "Netflix",
            amountInKurus = 22_999,
            category = Category.ENTERTAINMENT,
            dayOfMonth = 5,
            icon = SubscriptionIcon.OTHER,
            kind = PaymentKind.SUBSCRIPTION,
        )
        assertEquals(expected, buildPayment(netflix, today))
    }

    @Test
    fun `subscription without category and day gets OTHER and today`() {
        val payment = buildPayment(netflix.copy(category = null, dayOfMonth = null), today)
        assertEquals(Category.OTHER, payment?.category)
        assertEquals(16, payment?.dayOfMonth)
    }

    @Test
    fun `subscription with a missing piece is rejected`() {
        assertNull(buildPayment(netflix.copy(store = null), today))
        assertNull(buildPayment(netflix.copy(amountInKurus = null), today))
        assertNull(buildPayment(netflix.copy(needsClarification = true), today))
    }

    @Test
    fun `other query types never become a payment`() {
        val paymentTypes = setOf(QueryType.ADD_INSTALLMENT, QueryType.ADD_SUBSCRIPTION)
        (QueryType.entries - paymentTypes).forEach { assertNull(it.name, buildPayment(furniture.copy(type = it), today)) }
    }

    // --- İlk ödeme günü ---

    @Test
    fun `day later this month is paid this month`() {
        assertEquals(LocalDate.of(2026, 12, 17), firstPaymentDate(17, today))
    }

    @Test
    fun `day today or earlier is paid next month`() {
        // Aralık'tan sonra yıl da değişir.
        assertEquals(LocalDate.of(2027, 1, 16), firstPaymentDate(16, today))
        assertEquals(LocalDate.of(2027, 1, 5), firstPaymentDate(5, today))
    }

    @Test
    fun `day 31 falls on the last day of short months`() {
        assertEquals(LocalDate.of(2027, 4, 30), firstPaymentDate(31, LocalDate.of(2027, 4, 29)))
        // 30 Nisan'da Nisan'ın ödeme günü gelmiştir -> 31 Mayıs.
        assertEquals(LocalDate.of(2027, 5, 31), firstPaymentDate(31, LocalDate.of(2027, 4, 30)))
        assertEquals(LocalDate.of(2027, 2, 28), firstPaymentDate(31, LocalDate.of(2027, 1, 31)))
        assertEquals(LocalDate.of(2028, 2, 29), firstPaymentDate(31, LocalDate.of(2028, 1, 31))) // artık yıl
    }

    @Test
    fun `first payment date is the first day the app would charge`() {
        // Kaydedilen satır, gösterilen tarihte eklenmeli; bir gün önce eklenmemeli.
        listOf(1, 15, 16, 17, 31).forEach { day ->
            val row = buildPayment(netflix.copy(dayOfMonth = day), today)!!
                .copy(lastChargedMonth = initialLastChargedMonth(day, today))
            val first = firstPaymentDate(day, today)
            assertTrue("day $day", isDue(row, first))
            assertFalse("day $day", isDue(row, first.minusDays(1)))
        }
    }
}
