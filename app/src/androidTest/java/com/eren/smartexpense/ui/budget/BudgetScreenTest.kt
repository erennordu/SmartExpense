package com.eren.smartexpense.ui.budget

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.platform.app.InstrumentationRegistry
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.settings.SettingsRepository
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.formatAmountShort
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.YearMonth

// Bütçe sayfası: sahte veriyle çizilir; kaydetme isteği doğru kategori ve tutarla gidiyor mu?
class BudgetScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val month = YearMonth.of(2026, 12)
    private val saved = mutableListOf<Pair<Category, Long?>>()

    private fun text(id: Int, vararg args: Any) = rule.activity.getString(id, *args)

    private fun expense(category: Category, kurus: Long, month: YearMonth = this.month) =
        Expense(storeName = "x", amountInKurus = kurus, date = month.atDay(3), category = category)

    private fun show(hidden: Boolean = false) {
        val state = buildBudgetUiState(
            expenses = listOf(
                expense(Category.FOOD, 1_850_00),
                expense(Category.TRANSPORT, 1_650_00),
                expense(Category.GROCERY, 1_920_00, month.minusMonths(1)),
            ),
            budgetInKurus = 8_000_00,
            limits = mapOf(Category.FOOD to 2_000_00L, Category.TRANSPORT to 1_500_00L),
            month = month,
        )
        rule.setContent {
            CompositionLocalProvider(LocalAmountsHidden provides hidden) {
                SmartExpenseTheme {
                    BudgetScreen(state, onSaveBudget = {}, onSaveLimit = { c, k -> saved += c to k }, onBack = {})
                }
            }
        }
    }

    @Test
    fun limits_showOverAndNearTexts() {
        show()
        rule.onNodeWithText(text(R.string.home_budget_over, formatAmountShort(150_00))).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.budget_near_limit, formatAmountShort(150_00))).assertIsDisplayed()
    }

    @Test
    fun suggestionChip_thenSave_sendsCategoryAndAmount() {
        show()
        rule.onNodeWithTag("budget_unlimited_GROCERY").performClick()
        rule.onNodeWithText(formatAmountShort(2_000_00)).performClick()
        rule.onNodeWithText(text(R.string.home_budget_dialog_save)).performClick()
        assertEquals(listOf(Category.GROCERY to 2_000_00L), saved)
    }

    @Test
    fun zeroIsNotALimit_andRemoveSendsNull() {
        show()
        rule.onNodeWithTag("budget_limit_FOOD").performClick()
        rule.onNodeWithTag("budget_limit_input").performTextReplacement("0")
        rule.onNodeWithText(text(R.string.home_budget_dialog_save)).assertIsNotEnabled()
        rule.onNodeWithText(text(R.string.budget_limit_remove)).performClick()
        assertEquals(listOf<Pair<Category, Long?>>(Category.FOOD to null), saved)
    }

    // Gizli tutar, düzenleme pencerelerinden sızmamalı: kutular boş açılır, öneri çıkmaz.
    @Test
    fun hiddenAmounts_dialogAndSheetOpenEmpty() {
        show(hidden = true)
        val empty = SemanticsMatcher("alan boş") { it.config.getOrNull(SemanticsProperties.EditableText)?.text == "" }
        rule.onNodeWithTag("budget_total_card").performClick()
        rule.onNode(hasSetTextAction()).assert(empty)
        rule.onNodeWithText(text(R.string.home_budget_dialog_cancel)).performClick()
        rule.onNodeWithTag("budget_limit_FOOD").performClick()
        rule.onNodeWithTag("budget_limit_input").assert(empty)
        rule.onNodeWithText(formatAmountShort(2_000_00), substring = true).assertDoesNotExist()
    }

    // Sınır telefona yazılıp geri okunuyor; kullanıcının kendi sınırı test sonunda geri konur.
    @Test
    fun limit_isStoredPerCategory() = runBlocking {
        val repository = SettingsRepository(InstrumentationRegistry.getInstrumentation().targetContext)
        val original = repository.settings.first().categoryLimits[Category.INSURANCE]
        try {
            repository.setCategoryLimit(Category.INSURANCE, 300_00)
            assertEquals(300_00L, repository.settings.first().categoryLimits[Category.INSURANCE])
            repository.setCategoryLimit(Category.INSURANCE, null)
            assertEquals(null, repository.settings.first().categoryLimits[Category.INSURANCE])
        } finally {
            repository.setCategoryLimit(Category.INSURANCE, original)
        }
    }
}
