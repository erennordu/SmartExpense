/*
 * BudgetDialogIncomeTest.kt
 * ------------------------------------------------------------
 * Ne yapar: Bütçe penceresinin (BudgetDialog) gelir ipucunu cihazda dener:
 *   - "%80" çipine dokununca tutar kutusu önerilen tutarla dolar,
 *   - gelirden büyük bütçe yazılınca kırmızı uyarı çıkar (Kaydet yine basılabilir),
 *   - gelir yoksa (null) ek satırların hiçbiri görünmez.
 * Kim çağırır: ./gradlew connectedDebugAndroidTest (emülatör/telefon gerekir).
 * Ne çağırır: BudgetDialog (ui/home/HomeScreen.kt), suggestedBudgetInKurus (data/income/IncomeMath.kt)
 */
package com.eren.smartexpense.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.formatAmount
import com.eren.smartexpense.ui.util.formatAmountForInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BudgetDialogIncomeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun text(id: Int, vararg args: Any) = composeRule.activity.getString(id, *args)

    private fun showDialog(income: Long?) {
        composeRule.setContent {
            SmartExpenseTheme {
                BudgetDialog(
                    initialText = "",
                    hasBudget = false,
                    onSave = {},
                    onDismiss = {},
                    monthlyIncomeInKurus = income,
                )
            }
        }
    }

    @Test
    fun chipFillsField_andWarningShowsWhenOverIncome() {
        showDialog(income = 3_500_000)
        composeRule.onNodeWithText(text(R.string.home_budget_dialog_income, formatAmount(3_500_000))).assertIsDisplayed()

        // Çipe dokun -> kutu ₺28.000 ile dolar; gelirin altında olduğu için uyarı yok.
        composeRule.onNodeWithText(text(R.string.home_budget_dialog_suggest, formatAmount(2_800_000))).performClick()
        composeRule.onNode(hasSetTextAction()).assertTextContains(formatAmountForInput(2_800_000))
        composeRule.onNodeWithText(text(R.string.home_budget_dialog_over_income)).assertDoesNotExist()

        // Gelirden büyük bütçe -> uyarı çıkar ama Kaydet basılabilir kalır.
        composeRule.onNode(hasSetTextAction()).performTextReplacement("40000")
        composeRule.onNodeWithText(text(R.string.home_budget_dialog_over_income)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.home_budget_dialog_save)).assertIsEnabled()
    }

    @Test
    fun noIncome_noExtraLines() {
        showDialog(income = null)
        composeRule.onNode(hasSetTextAction()).performTextReplacement("40000")
        composeRule.onNodeWithText(text(R.string.home_budget_dialog_title)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.home_budget_dialog_income, formatAmount(0)).substringBefore(':'), substring = true)
            .assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.home_budget_dialog_suggest, formatAmount(0)).substringBefore(':'), substring = true)
            .assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.home_budget_dialog_over_income)).assertDoesNotExist()
    }
}
