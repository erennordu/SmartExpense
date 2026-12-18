/*
 * HomePaymentsCardTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "Kira ödendi mi?" kartını (HomePaymentsSection) sahte ödemelerle çizer: tek ödemede düğmeler, çok ödemede
 *   liste, değişen tutarda pencere, gizli tutarda sızıntı olmaması ve bekleyen yokken boş kalması.
 *
 * Kullandığı dosyalar: ui/home/HomePaymentsCard.kt, ui/payments/PaymentParts.kt
 * Bu dosyayı kullanan: uygulama kullanmıyor; cihaz/emülatör testi (androidTest).
 */
package com.eren.smartexpense.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.subscriptions.PendingPayment
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class HomePaymentsCardTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val december = YearMonth.of(2026, 12)
    private val paid = mutableListOf<Pair<Long, Long?>>()
    private val skipped = mutableListOf<Long>()
    private val snoozed = mutableListOf<Long>()
    private var opened = 0

    private fun payment(id: Long, name: String, varies: Boolean = false, late: Int = 0) = PendingPayment(
        payment = Subscription(
            id = id, name = name, amountInKurus = 1_500_000, category = Category.RENT, dayOfMonth = 18,
            askFirst = true, amountVaries = varies,
        ),
        month = december, dueDate = december.atDay(18), daysLate = late,
    )

    private fun show(list: List<PendingPayment>, hidden: Boolean = false) = rule.setContent {
        SmartExpenseTheme {
            CompositionLocalProvider(LocalAmountsHidden provides hidden) {
                HomePaymentsSection(
                    pending = list,
                    thisMonth = december,
                    onPay = { p, amount -> paid += p.payment.id to amount },
                    onSkip = { skipped += it.payment.id },
                    onSnooze = { all -> snoozed += all.map { it.payment.id } },
                    onOpenPayments = { opened++ },
                )
            }
        }
    }

    private fun text(id: Int, vararg args: Any) = rule.activity.getString(id, *args)

    @Test
    fun single_paysSkipsAndSnoozes() {
        show(listOf(payment(1, "Kira")))
        rule.onNodeWithText(text(R.string.payment_question, "Kira")).assertIsDisplayed()
        rule.onNodeWithTag("pay_1").performClick()
        rule.onNodeWithTag("payments_snooze").performClick()
        rule.onNodeWithTag("payment_skip_card").performClick()
        assertEquals(listOf<Pair<Long, Long?>>(1L to null), paid)
        assertEquals(listOf(1L), snoozed)
        assertEquals(listOf(1L), skipped)
    }

    @Test
    fun varyingAmount_asksForTheAmount() {
        show(listOf(payment(1, "Elektrik", varies = true)))
        rule.onNodeWithTag("pay_1").performClick()
        rule.onNodeWithTag("payment_amount").performTextClearance()
        rule.onNodeWithTag("payment_dialog_paid").assertIsNotEnabled()
        rule.onNodeWithTag("payment_amount").performTextInput("712,50")
        rule.onNodeWithTag("payment_dialog_paid").performClick()
        assertEquals(listOf<Pair<Long, Long?>>(1L to 71_250L), paid)
    }

    @Test
    fun many_showsThreeRows_andOpensThePage() {
        show((1L..4L).map { payment(it, "Ödeme $it", late = 2) })
        rule.onNodeWithText(rule.activity.resources.getQuantityString(R.plurals.payments_waiting, 4, 4)).assertIsDisplayed()
        rule.onNodeWithTag("pay_3").performClick()
        rule.onAllNodesWithTag("pay_4").assertCountEquals(0)
        rule.onNodeWithTag("payments_see_all").performClick()
        assertEquals(listOf<Pair<Long, Long?>>(3L to null), paid)
        assertEquals(1, opened)
    }

    @Test
    fun hiddenAmounts_neverShowTheNumber() {
        show(listOf(payment(1, "Kira")), hidden = true)
        rule.onAllNodesWithText("15.000", substring = true).assertCountEquals(0)
        rule.onNodeWithTag("payment_other_amount").performClick()
        rule.onAllNodesWithText("15000", substring = true).assertCountEquals(0)
    }

    @Test
    fun nothingPending_drawsNothing() {
        show(emptyList())
        rule.onAllNodesWithTag("home_payments_card").assertCountEquals(0)
    }
}
