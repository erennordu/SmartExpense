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

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.model.Income
import com.eren.smartexpense.data.model.RecurringIncome
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.formatAmount
import org.junit.Assert.assertEquals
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

    private fun show(
        state: IncomeUiState?,
        amountsHidden: Boolean = false,
        onEditExpense: (Long) -> Unit = {},
        onOpenExpenses: () -> Unit = {},
    ) {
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
                    onEditExpense = onEditExpense,
                    onOpenExpenses = onOpenExpenses,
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

    // ---------- Gelir | Gider seçimi ----------

    // Gelir ₺35.000, gider ₺201 (Migros ₺125,50 + Kahve ₺75,50): ikisi de market.
    private val withExpenses = buildIncomeUiState(
        incomes = listOf(Income(id = 1, name = "Maaş", amountInKurus = 3_500_000, date = LocalDate.now())),
        recurring = emptyList(),
        today = LocalDate.now(),
        expenses = listOf(
            Expense(id = 10, storeName = "Migros", amountInKurus = 12_550, date = LocalDate.now(), category = Category.GROCERY),
            Expense(id = 11, storeName = "Kahve", amountInKurus = 7_550, date = LocalDate.now(), category = Category.GROCERY),
        ),
    )

    @Test
    fun titleIsIncomeExpense_andIncomeSideIsDefault() {
        show(withExpenses)
        composeRule.onNodeWithText(str(R.string.income_expense_title)).assertIsDisplayed()
        composeRule.onNodeWithTag("income_month_total").assertIsDisplayed()
        composeRule.onNodeWithTag("income_add_fab").assertIsDisplayed()
    }

    @Test
    fun expenseSide_showsTotalCategoriesAndRows_withoutAddButton() {
        show(withExpenses)
        composeRule.onNodeWithTag("income_tab_expense").performClick()
        composeRule.onNodeWithTag("expense_month_total").assertTextContains(formatAmount(20_100))
        composeRule.onAllNodesWithTag("expense_category_row").assertCountEquals(1)
        composeRule.onAllNodesWithTag("expense_row").assertCountEquals(2)
        composeRule.onNodeWithText("Migros").assertIsDisplayed()
        // Gelir ekle düğmesi yalnızca Gelir tarafında.
        composeRule.onNodeWithTag("income_add_fab").assertDoesNotExist()
        // Geri Gelir'e geçince gelir kutusu ve düğme döner.
        composeRule.onNodeWithTag("income_tab_income").performClick()
        composeRule.onNodeWithTag("income_add_fab").assertIsDisplayed()
    }

    @Test
    fun expenseRow_opensEdit_andAllLinkOpensExpenses() {
        val edited = mutableListOf<Long>()
        var opened = 0
        show(withExpenses, onEditExpense = { edited += it }, onOpenExpenses = { opened++ })
        composeRule.onNodeWithTag("income_tab_expense").performClick()
        composeRule.onNodeWithText("Kahve").performClick()
        composeRule.onNodeWithTag("expense_all_link").performClick()
        assertEquals(listOf(11L), edited)
        assertEquals(1, opened)
    }

    @Test
    fun expenseSide_withoutIncome_saysNoIncome_andEmptyList() {
        show(emptyState)
        composeRule.onNodeWithTag("income_tab_expense").performClick()
        composeRule.onNodeWithText(str(R.string.expense_no_income_this_month)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.expense_none_this_month)).assertIsDisplayed()
    }
}
