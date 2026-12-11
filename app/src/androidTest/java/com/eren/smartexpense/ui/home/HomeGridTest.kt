/*
 * HomeGridTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfanın 2×2 kart düzenini cihazda dener: dört kart görünür, Gelir – Gider kartında eksi kalan
 *   gösterilir, karta dokununca Gelirlerim açılır, büyük yazı tipinde kartlar alt alta dizilir.
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/home/HomeScreen.kt, HomeIncomeCard.kt, HomeBudgetCard.kt, HomeUiState.kt
 */
package com.eren.smartexpense.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.formatAmount
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class HomeGridTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val today = LocalDate.of(2026, 12, 10)

    private fun state(income: Long = 3_500_000, total: Long = 2_140_000) = HomeUiState(
        isLoading = false,
        today = today,
        month = YearMonth.of(2026, 12),
        totalInKurus = total,
        hasExpensesThisMonth = true,
        recentExpenses = listOf(
            Expense(id = 1, storeName = "Market", amountInKurus = total, date = today, category = Category.GROCERY),
        ),
        budgetInKurus = 3_000_000,
        incomeInKurus = income,
        leftInKurus = income - total,
        endOfMonthEstimateInKurus = income - total,
        hasAnyIncome = true,
    )

    private fun show(uiState: HomeUiState, fontScale: Float? = null, onOpenIncome: () -> Unit = {}) {
        rule.setContent {
            val base = LocalDensity.current
            val density = if (fontScale != null) Density(base.density, fontScale) else base
            CompositionLocalProvider(LocalDensity provides density) {
                SmartExpenseTheme {
                    HomeScreen(
                        uiState = uiState,
                        onOpenAnalysis = {},
                        onOpenExpenses = {},
                        onOpenMenu = {},
                        onEditExpense = {},
                        onScanReceipt = {},
                        onAddManually = {},
                        onReadPendingReceipt = {},
                        onHowItWorks = {},
                        onToggleAmountsHidden = {},
                        onSaveBudget = {},
                        onOpenIncome = onOpenIncome,
                    )
                }
            }
        }
    }

    @Test
    fun fourCards_shown() {
        show(state())
        for (tag in listOf("home_income_card", "home_budget_card", "home_debts_card", "home_subscriptions_card")) {
            rule.onNodeWithTag(tag).assertIsDisplayed()
        }
    }

    @Test
    fun incomeCard_negativeLeft_shown() {
        show(state(income = 100_000, total = 150_000))
        rule.onNodeWithTag("home_income_left", useUnmergedTree = true).assertTextContains(formatAmount(-50_000))
    }

    @Test
    fun incomeCard_click_opensIncome() {
        var opened = false
        show(state(), onOpenIncome = { opened = true })
        rule.onNodeWithTag("home_income_card").performClick()
        assertTrue(opened)
    }

    @Test
    fun largeFont_singleColumn() {
        show(state(), fontScale = 1.5f)
        val first = rule.onNodeWithTag("home_income_card").getUnclippedBoundsInRoot()
        val second = rule.onNodeWithTag("home_budget_card").getUnclippedBoundsInRoot()
        assertTrue("second.top=${second.top} first.bottom=${first.bottom}", second.top > first.bottom)
    }
}
