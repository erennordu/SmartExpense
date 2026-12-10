/*
 * ReminderTextTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   reminderTextIds'i dener: hangi bildirim metni (kaynak numarası) hangi ödeme türü için seçiliyor?
 * Ne işe yarar:
 *   Kart ekstresi bildirimi asla "harcamalarına eklendi" demesin; borç/abonelik metinleri eskisi gibi kalsın.
 * Kullandığı dosyalar:
 *   - notifications/ReminderNotifications.kt (reminderTextIds, ReminderText)
 *   - data/subscriptions/UpcomingPayments.kt (UpcomingPayment)
 * Bu dosyayı kullananlar:
 *   - Sadece ./gradlew test
 */
package com.eren.smartexpense.notifications

import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.subscriptions.UpcomingPayment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReminderTextTest {

    private fun payment(kind: PaymentKind, daysLeft: Int) = UpcomingPayment(
        subscription = Subscription(
            name = "Garanti",
            amountInKurus = 50000,
            category = Category.entries.first(),
            dayOfMonth = 15,
            kind = kind,
        ),
        date = LocalDate.of(2026, 12, 15),
        daysLeft = daysLeft,
    )

    @Test
    fun cardStatement_today_usesCardTexts() {
        for (hidden in listOf(false, true)) {
            val t = reminderTextIds(payment(PaymentKind.CARD_STATEMENT, 0), hidden)
            assertEquals(R.string.reminder_card_today_title, t.titleRes)
            assertFalse(t.titleIsPlural)
            assertEquals(listOf<Any>("Garanti"), t.titleArgs)
            assertEquals(R.string.reminder_card_text, t.textRes)
            assertTrue(t.textArgs.isEmpty())
        }
    }

    @Test
    fun cardStatement_soon_usesCardPlural() {
        val t = reminderTextIds(payment(PaymentKind.CARD_STATEMENT, 3), false)
        assertEquals(R.plurals.reminder_card_soon_title_days, t.titleRes)
        assertTrue(t.titleIsPlural)
        assertEquals(3, t.titleQuantity)
        assertEquals(listOf<Any>("Garanti", 3), t.titleArgs)
        assertEquals(R.string.reminder_card_text, t.textRes)
    }

    @Test
    fun loan_today_usesExistingTexts() {
        val shown = reminderTextIds(payment(PaymentKind.LOAN, 0), false)
        assertEquals(R.string.reminder_today_title, shown.titleRes)
        assertEquals(R.string.reminder_today_text, shown.textRes)
        val hidden = reminderTextIds(payment(PaymentKind.LOAN, 0), true)
        assertEquals(R.string.reminder_today_text_hidden, hidden.textRes)
    }

    @Test
    fun subscription_soon_usesExistingPlural() {
        val t = reminderTextIds(payment(PaymentKind.SUBSCRIPTION, 2), true)
        assertEquals(R.plurals.reminder_soon_title_days, t.titleRes)
        assertEquals(2, t.titleQuantity)
        assertEquals(R.string.reminder_soon_text_hidden, t.textRes)
    }
}
