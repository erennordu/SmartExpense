/*
 * HomeRulesTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   ui/home/HomeRules.kt içindeki saf kuralları dener: sarı nokta (acil mi), "Ay sonu" satırı ne zaman
 *   görünür, "En çok değişenler" ne zaman görünür; ayrıca iki satır açık/kapalı ayarının ekran paketine geçişi.
 *
 * Bu dosyayı kullananlar: sadece ./gradlew testDebugUnitTest.
 */
package com.eren.smartexpense.ui.home

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.settings.AppSettings
import com.eren.smartexpense.ui.summary.CategoryTotal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HomeRulesTest {

    private val today = LocalDate.of(2026, 12, 10)

    private fun sub(day: Int, kind: PaymentKind = PaymentKind.SUBSCRIPTION, remaining: Int? = null) = Subscription(
        id = day.toLong(), name = "S$day", amountInKurus = 1000, category = Category.OTHER, dayOfMonth = day,
        remainingInstallments = remaining, kind = kind,
    )

    // --- sarı nokta ---
    @Test
    fun budgetUrgent_onlyWhenExceeded() {
        assertTrue(isBudgetUrgent(spentInKurus = 200, budgetInKurus = 100))
        assertFalse(isBudgetUrgent(spentInKurus = 100, budgetInKurus = 100))
        assertFalse(isBudgetUrgent(spentInKurus = 50, budgetInKurus = 100))
        assertFalse(isBudgetUrgent(spentInKurus = 500, budgetInKurus = null))
    }

    @Test
    fun paymentUrgent_todayAndTomorrowOnly() {
        assertTrue(hasUrgentPayment(listOf(sub(10)), today))   // bugün
        assertTrue(hasUrgentPayment(listOf(sub(11)), today))   // yarın
        assertFalse(hasUrgentPayment(listOf(sub(12)), today))  // 2 gün sonra
        assertFalse(hasUrgentPayment(emptyList(), today))
    }

    @Test
    fun paymentUrgent_finishedIgnored() {
        assertFalse(hasUrgentPayment(listOf(sub(10, remaining = 0)), today))
    }

    // --- Ay sonu satırı ---
    @Test
    fun endOfMonth_shownOnlyWhenDifferentFromLeft() {
        assertFalse(shouldShowEndOfMonth(leftInKurus = 500, estimateInKurus = 500))
        assertTrue(shouldShowEndOfMonth(leftInKurus = 500, estimateInKurus = 300))
        assertTrue(shouldShowEndOfMonth(leftInKurus = -500, estimateInKurus = 100))
    }

    // --- En çok değişenler ---
    private val change = CategoryTotal(Category.FOOD, 3_000, 20, 500)

    @Test
    fun topChanges_hiddenWithoutPreviousMonthSpending() {
        assertFalse(shouldShowTopChanges(listOf(change), previousTotalInKurus = 0))
        assertFalse(shouldShowTopChanges(emptyList(), previousTotalInKurus = 9_000))
        assertTrue(shouldShowTopChanges(listOf(change), previousTotalInKurus = 9_000))
    }

    // --- satır durumu ayarlardan gelir ---
    @Test
    fun rowStates_defaultExpanded_andFollowSettings() {
        val defaults = buildHomeUiState(emptyList(), AppSettings(), today)
        assertTrue(defaults.topRowExpanded)
        assertTrue(defaults.bottomRowExpanded)
        val closed = buildHomeUiState(
            emptyList(), AppSettings(homeTopRowExpanded = false, homeBottomRowExpanded = false), today,
        )
        assertEquals(false, closed.topRowExpanded)
        assertEquals(false, closed.bottomRowExpanded)
    }

    @Test
    fun turkishYourForm_followsVowelHarmony() {
        assertEquals("Maaşın", turkishYourForm("Maaş"))
        assertEquals("Kira gelirin", turkishYourForm("Kira geliri"))
        assertEquals("Bursun", turkishYourForm("Burs"))
        assertEquals("Primin", turkishYourForm("Prim"))
        assertEquals("Harçlığın", turkishYourForm("Harçlık"))
        assertEquals("Emekli maaşın", turkishYourForm("Emekli maaşı"))
        assertEquals("Kiran", turkishYourForm("Kira"))
        assertEquals("Ek işin", turkishYourForm("Ek iş"))
        assertEquals("", turkishYourForm("  "))
    }
}
