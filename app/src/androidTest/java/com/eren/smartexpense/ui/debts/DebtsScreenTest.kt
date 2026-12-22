/*
 * DebtsScreenTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Borçlarım sayfasının cihaz (Compose) testleri: boş durum, tür seçimi, taksitli alışveriş formunun özeti ve
 *   doğrulaması, kart formunda tutar alanının olmaması, kaydedilen satırın içeriği ve düzenlemede toplam fiyatın
 *   aynen geri dolması; hazır bilgiyle (prefill) açılan formun dolu gelmesi ama yeni kayıt sayılması.
 *
 * Ne işe yarar:
 *   DebtsScreen durumsuz (stateless) olduğu için ViewModel olmadan, sahte veriyle doğrudan denenir.
 *
 * Kullandığı dosyalar:
 *   - ui/debts/DebtsScreen.kt, DebtEditorDialog.kt, DebtsViewModel.kt (DebtsUiState)
 *
 * Bu dosyayı kullananlar:
 *   - ./gradlew connectedAndroidTest (elle çalıştırılır)
 */
package com.eren.smartexpense.ui.debts

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.model.SubscriptionIcon
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.formatAmountForInput
import org.junit.Rule
import org.junit.Test

class DebtsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val emptyState = DebtsUiState(debts = emptyList(), remainingInKurus = 0, monthlyInKurus = 0)

    private fun show(
        state: DebtsUiState?,
        onSave: (Subscription) -> Unit = {},
    ) {
        composeRule.setContent {
            SmartExpenseTheme {
                DebtsScreen(
                    state = state,
                    amountsHidden = false,
                    onSave = onSave,
                    onDelete = {},
                    onBack = {},
                )
            }
        }
    }

    // Boş listede "Borç ekle" düğmesi görünür.
    @Test
    fun emptyState_showsAddButton() {
        show(emptyState)
        composeRule.onNodeWithText("Borç ekle").assertIsDisplayed()
    }

    // "Borç ekle" -> üç tür, açıklamalarıyla.
    @Test
    fun chooser_showsThreeKinds() {
        show(emptyState)
        composeRule.onNodeWithText("Borç ekle").performClick()
        composeRule.onNodeWithText("Taksitli alışveriş").assertIsDisplayed()
        composeRule.onNodeWithText("Kredi").assertIsDisplayed()
        composeRule.onNodeWithText("Kart ekstresi").assertIsDisplayed()
        composeRule.onNodeWithText("Telefon, beyaz eşya", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Bankadan çektiğin", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("son ödeme gününde hatırlatma", substring = true).assertIsDisplayed()
    }

    private fun openPurchaseForm() {
        composeRule.onNodeWithText("Borç ekle").performClick()
        composeRule.onNodeWithTag("debt_kind_purchase").performClick()
    }

    private fun fillPurchase(total: String, count: String, paid: String) {
        composeRule.onNodeWithTag("debt_name").performTextInput("Telefon")
        composeRule.onNodeWithTag("debt_amount").performTextInput(total)
        composeRule.onNodeWithTag("debt_count").performTextInput(count)
        composeRule.onNodeWithTag("debt_paid").performTextInput(paid)
        composeRule.onNodeWithTag("debt_day").performTextInput("15")
    }

    @Test
    fun purchaseForm_showsMonthlySummary() {
        show(emptyState)
        openPurchaseForm()
        fillPurchase("24000", "12", "3")
        composeRule.onNodeWithTag("debt_summary").assertIsDisplayed()
        composeRule.onNodeWithText("₺2.000", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("9 taksit kaldı", substring = true).assertIsDisplayed()
    }

    @Test
    fun purchaseForm_paidNotLessThanCount_disablesSave() {
        show(emptyState)
        openPurchaseForm()
        fillPurchase("24000", "12", "12")
        composeRule.onNodeWithTag("debt_save").assertIsNotEnabled()
        composeRule.onNodeWithText("Ödediğin taksit, toplam taksitten az olmalı").assertIsDisplayed()
    }

    @Test
    fun cardForm_hasNoAmountField() {
        show(emptyState)
        composeRule.onNodeWithText("Borç ekle").performClick()
        composeRule.onNodeWithTag("debt_kind_card").performClick()
        composeRule.onNodeWithTag("debt_name").assertIsDisplayed()
        composeRule.onAllNodesWithTag("debt_amount").assertCountEquals(0)
    }

    @Test
    fun purchaseSave_buildsExpectedRow() {
        var saved: Subscription? = null
        show(emptyState, onSave = { saved = it })
        openPurchaseForm()
        fillPurchase("24000", "12", "3")
        composeRule.onNodeWithTag("debt_save").performClick()
        val row = saved!!
        check(row.kind == PaymentKind.INSTALLMENT_PURCHASE)
        check(row.amountInKurus == 200_000L)
        check(row.totalInstallments == 12)
        check(row.remainingInstallments == 9)
        check(row.totalPriceInKurus == 2_400_000L)
        check(row.category == Category.LOAN)
        check(row.dayOfMonth == 15)
        check(row.id == 0L)
    }

    @Test
    fun editPurchase_prefillsExactTotal() {
        val purchase = Subscription(
            id = 5, name = "Kulaklık", amountInKurus = 33_333, category = Category.LOAN, dayOfMonth = 10,
            icon = SubscriptionIcon.LOAN, remainingInstallments = 2, kind = PaymentKind.INSTALLMENT_PURCHASE,
            totalInstallments = 3, totalPriceInKurus = 100_000,
        )
        show(DebtsUiState(listOf(purchase), remainingInKurus = 66_666, monthlyInKurus = 33_333))
        composeRule.onNodeWithText("Kulaklık").performClick()
        composeRule.onNodeWithTag("debt_amount").assert(hasText(formatAmountForInput(100_000)))
    }

    // Asistanın önerdiği taksit: form dolu açılır ama yeni kayıttır (ekle başlığı, Sil yok, id 0).
    @Test
    fun prefilledPurchase_isFilledButSavedAsNew() {
        // id = 7 bilerek verildi: kaydedilen satırda 0 olmalı.
        val prefill = Subscription(
            id = 7, name = "Telefon", amountInKurus = 200_000, category = Category.OTHER, dayOfMonth = 15,
            icon = SubscriptionIcon.PHONE, remainingInstallments = 12, kind = PaymentKind.INSTALLMENT_PURCHASE,
            totalInstallments = 12, totalPriceInKurus = 2_400_000,
        )
        var saved: Subscription? = null
        composeRule.setContent {
            SmartExpenseTheme {
                DebtEditorDialog(
                    kind = PaymentKind.INSTALLMENT_PURCHASE,
                    initial = null,
                    onSave = { saved = it },
                    onDelete = {},
                    onDismiss = {},
                    prefill = prefill,
                )
            }
        }
        composeRule.onNodeWithText("Taksitli alışveriş ekle").assertIsDisplayed()
        composeRule.onNodeWithTag("debt_name").assert(hasText("Telefon"))
        composeRule.onNodeWithTag("debt_amount").assert(hasText(formatAmountForInput(2_400_000)))
        composeRule.onNodeWithTag("debt_count").assert(hasText("12"))
        composeRule.onNodeWithTag("debt_paid").assert(hasText("0"))
        composeRule.onNodeWithTag("debt_day").assert(hasText("15"))
        composeRule.onAllNodesWithTag("debt_delete").assertCountEquals(0)

        composeRule.onNodeWithTag("debt_save").performClick()
        // data class'ta == bütün alanları karşılaştırır: kategori, simge ve tür de prefill'den gelmiş olmalı.
        check(saved == prefill.copy(id = 0))
    }
}
