/*
 * IncomeScreenTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Gelirlerim ekranını cihazda çizer ve dener: boş durum, form türü seçimi, düzenli gelir özeti,
 *   liste bölümleri ve tutar gizleme.
 *
 * Kullandığı dosyalar:
 *   - ui/income/IncomeScreen.kt, IncomeViewModel.kt (IncomeUiState), IncomeEditorDialog.kt
 */
package com.eren.smartexpense.ui.income

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Income
import com.eren.smartexpense.data.model.RecurringIncome
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.formatAmount
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class IncomeScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun str(id: Int) = context.getString(id)

    private val emptyState = IncomeUiState(recurring = emptyList(), oneTimeThisMonth = emptyList(), monthTotalInKurus = 0)

    private val fullState = IncomeUiState(
        recurring = listOf(RecurringIncome(id = 1, name = "Maaş", amountInKurus = 3_200_000, dayOfMonth = 15)),
        oneTimeThisMonth = listOf(
            Income(id = 2, name = "Ek iş", amountInKurus = 300_000, date = LocalDate.now()),
        ),
        monthTotalInKurus = 3_500_000,
    )

    private fun show(state: IncomeUiState?, amountsHidden: Boolean = false) {
        composeRule.setContent {
            SmartExpenseTheme {
                IncomeScreen(
                    state = state,
                    amountsHidden = amountsHidden,
                    onSaveRecurring = {},
                    onSaveOneTime = {},
                    onDeleteRecurring = {},
                    onDeleteOneTime = {},
                    onBack = {},
                )
            }
        }
    }

    @Test
    fun empty_showsAddButton() {
        show(emptyState)
        composeRule.onNodeWithText(str(R.string.income_add)).assertIsDisplayed()
    }

    @Test
    fun form_switchToOneTime_showsDateField() {
        show(emptyState)
        composeRule.onNodeWithText(str(R.string.income_add)).performClick()
        // Varsayılan "Her ay": gün alanı var.
        composeRule.onNodeWithTag("income_day").assertIsDisplayed()
        composeRule.onNodeWithTag("income_type_one_time").performClick()
        composeRule.onNodeWithTag("income_date").assertIsDisplayed()
    }

    @Test
    fun form_recurring_showsSummaryLine() {
        show(emptyState)
        composeRule.onNodeWithText(str(R.string.income_add)).performClick()
        composeRule.onNodeWithTag("income_name").performTextInput("Maaş")
        composeRule.onNodeWithTag("income_amount").performTextInput("32000")
        composeRule.onNodeWithTag("income_day").performTextInput("15")
        val expected = context.getString(R.string.income_summary_recurring, 15, formatAmount(3_200_000))
        composeRule.onNodeWithTag("income_summary").assertTextContains(expected)
    }

    @Test
    fun list_showsMonthTotal_andBothSections() {
        show(fullState)
        composeRule.onNodeWithTag("income_month_total").assertTextContains(formatAmount(3_500_000))
        composeRule.onNodeWithText(str(R.string.income_section_recurring)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.income_section_one_time)).assertIsDisplayed()
        composeRule.onNodeWithText("Maaş").assertIsDisplayed()
        composeRule.onNodeWithText("Ek iş").assertIsDisplayed()
    }

    @Test
    fun amountsHidden_hidesAmounts() {
        show(fullState, amountsHidden = true)
        composeRule.onNodeWithTag("income_month_total").assertTextContains(str(R.string.amount_hidden))
        composeRule.onNodeWithText(formatAmount(3_500_000), substring = true).assertDoesNotExist()
        composeRule.onNodeWithText(formatAmount(3_200_000), substring = true).assertDoesNotExist()
    }
}
