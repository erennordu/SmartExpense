/*
 * PaymentsScreenTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "Bu ayın ödemeleri" sayfasını sahte listeyle çizer: üç bölüm, kalan toplam, "Geri al" sadece kullanıcının
 *   cevapladığı satırda, boş ay yazısı.
 *
 * Kullandığı dosyalar: ui/payments/PaymentsScreen.kt
 * Bu dosyayı kullanan: uygulama kullanmıyor; cihaz/emülatör testi (androidTest).
 */
package com.eren.smartexpense.ui.payments

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.PaymentAnswer
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.subscriptions.ComingPayment
import com.eren.smartexpense.data.subscriptions.DonePayment
import com.eren.smartexpense.data.subscriptions.MonthPayments
import com.eren.smartexpense.data.subscriptions.PendingPayment
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class PaymentsScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val december = YearMonth.of(2026, 12)
    private val paid = mutableListOf<Long>()
    private val undone = mutableListOf<Long>()

    private fun sub(id: Long, name: String, kurus: Long) =
        Subscription(id = id, name = name, amountInKurus = kurus, category = Category.BILLS, dayOfMonth = 18, askFirst = true)

    private fun show(state: MonthPayments) = rule.setContent {
        SmartExpenseTheme {
            PaymentsScreen(state, onPay = { p, _ -> paid += p.payment.id }, onSkip = {}, onUndo = { undone += it.payment.id }, onBack = {})
        }
    }

    @Test
    fun showsSections_paysAndUndoes() {
        show(
            MonthPayments(
                month = december,
                waiting = listOf(PendingPayment(sub(1, "Kira", 1_500_000), december, december.atDay(18), 2)),
                coming = listOf(ComingPayment(sub(2, "Kredi", 320_000), december.atDay(25))),
                done = listOf(
                    DonePayment(sub(3, "Aidat", 75_000), PaymentAnswer.PAID, december.atDay(5), 75_000),
                    DonePayment(sub(4, "Netflix", 23_000), null, december.atDay(7), 23_000),
                ),
            ),
        )
        rule.onNodeWithTag("payments_left").assertTextContains("18.200", substring = true)
        rule.onNodeWithText(rule.activity.getString(R.string.payments_progress, 2, 4)).assertIsDisplayed()
        rule.onNodeWithTag("payment_line_2").assertIsDisplayed()
        rule.onNodeWithTag("pay_1").performClick()
        rule.onNodeWithTag("payment_undo_3").performClick()
        rule.onAllNodesWithTag("payment_undo_4").assertCountEquals(0)
        assertEquals(listOf(1L), paid)
        assertEquals(listOf(3L), undone)
    }

    @Test
    fun emptyMonth_explainsWhy() {
        show(MonthPayments(december, emptyList(), emptyList(), emptyList()))
        rule.onNodeWithText(rule.activity.getString(R.string.payments_empty)).assertIsDisplayed()
    }
}
