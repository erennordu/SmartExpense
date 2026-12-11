/*
 * HomeDebtsCardTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfadaki Borçlarım kartını (HomeDebtsCard) sahte borçlarla çizer ve kontrol eder:
 *     - "Kalan borç ₺X · ayda ₺Y" özeti ve yaklaşan ödeme satırları görünür
 *     - kart ekstresi satırında tutar yoktur, "Ekstre son ödeme" yazar
 *     - borç yokken davet yazısı ve "Borç ekle" düğmesi görünür, düğme onOpenDebts'i çağırır
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/home/HomeDebtsCard.kt -> test edilen kart
 *   - res/values/strings_home_debts.xml -> beklenen yazılar koddan okunur
 *
 * Bu dosyayı kullanan: uygulama kullanmıyor; cihaz/emülatör testi (androidTest).
 */
package com.eren.smartexpense.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.formatAmount
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class HomeDebtsCardTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val today = LocalDate.of(2026, 12, 10)

    private fun debt(
        id: Long, name: String, kind: PaymentKind, day: Int, kurus: Long, remaining: Int?, total: Int? = null,
    ) = Subscription(
        id = id, name = name, amountInKurus = kurus, category = Category.LOAN, dayOfMonth = day,
        remainingInstallments = remaining, kind = kind, totalInstallments = total,
    )

    private val phone = debt(1, "Telefon", PaymentKind.INSTALLMENT_PURCHASE, 12, 200000, remaining = 9, total = 12)
    private val loan = debt(2, "Konut", PaymentKind.LOAN, 20, 325000, remaining = 9)
    private val card = debt(3, "Bonus", PaymentKind.CARD_STATEMENT, 11, 0, remaining = null)

    private fun string(id: Int, vararg args: Any) = rule.activity.getString(id, *args)

    private fun show(debts: List<Subscription>, onOpenDebts: () -> Unit = {}) {
        rule.setContent {
            SmartExpenseTheme {
                HomeDebtsCard(debts = debts, today = today, amountsHidden = false, onOpenDebts = onOpenDebts)
            }
        }
    }

    @Test
    fun homeDebtsCard_showsRemainingAndNearestPayment() {
        show(listOf(phone, loan))
        // Kalan: 2000x9 + 3250x9 = 47.250; ayda: 5.250
        rule.onNodeWithText(string(R.string.home_debts_summary, formatAmount(4725000L), formatAmount(525000L)))
            .assertIsDisplayed()
        // Kutu yalnız en yakın TEK ödemeyi gösterir: Telefon (12'si); Konut (20'si) görünmez.
        rule.onNodeWithText("Telefon", substring = true).assertIsDisplayed()
        rule.onAllNodesWithText("Konut", substring = true).assertCountEquals(0)
        // Telefon: 12 taksitin 9'u kalmış -> 3 ödenmiş, bu ayki (12'si) henüz ödenmemiş: 4. taksit.
        rule.onNodeWithText(string(R.string.home_debts_installment_progress, 4, 12)).assertIsDisplayed()
    }

    @Test
    fun homeDebtsCard_cardStatementHasNoAmount() {
        show(listOf(card))
        rule.onNodeWithText(string(R.string.home_debts_card_due)).assertIsDisplayed()
        rule.onAllNodesWithText(formatAmount(0L), substring = true).assertCountEquals(0)
    }

    @Test
    fun homeDebtsCard_empty_showsAdd() {
        var opened = false
        show(emptyList(), onOpenDebts = { opened = true })
        rule.onNodeWithText(string(R.string.home_debts_empty_message)).assertIsDisplayed()
        rule.onNodeWithTag("home_debts_add").performClick()
        assertTrue(opened)
    }
}
