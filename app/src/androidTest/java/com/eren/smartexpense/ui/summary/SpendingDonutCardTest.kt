/*
 * SpendingDonutCardTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Halka grafik kartını telefonda çizip dener:
 *     - başta ortada "Toplam" yazar
 *     - listedeki bir satıra dokununca ortada o kategorinin adı yazar, tekrar dokununca "Toplam"a döner
 *     - tutarlar gizliyken gerçek tutar ekranda görünmez
 *     - bu ay harcama yoksa kart hiç çizilmez
 * Beklenen metinler composeRule.activity'den okunur (uygulama içi dil oraya uygulanır).
 */
package com.eren.smartexpense.ui.summary

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.formatAmount
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class SpendingDonutCardTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()
    private val context get() = composeRule.activity

    private val summary = MonthlySummary(
        month = YearMonth.of(2026, 12),
        totalInKurus = 400_000,
        categories = listOf(
            CategoryTotal(Category.GROCERY, 300_000, 75, previousAmountInKurus = 0),
            CategoryTotal(Category.FOOD, 100_000, 25, previousAmountInKurus = 0),
        ),
        previousTotalInKurus = 0,
    )

    private fun show(value: MonthlySummary, hidden: Boolean = false) {
        composeRule.setContent {
            SmartExpenseTheme {
                CompositionLocalProvider(LocalAmountsHidden provides hidden) {
                    SpendingDonutCard(value)
                }
            }
        }
    }

    private fun rowDescription(category: Category, percent: Int, amount: Long): String =
        context.getString(
            R.string.analysis_donut_row_description,
            context.getString(category.labelRes),
            percent,
            formatAmount(amount),
        )

    @Test
    fun startsWithTotal() {
        show(summary)
        composeRule.onNodeWithTag(DONUT_CENTER_TITLE_TAG)
            .assertTextEquals(context.getString(R.string.analysis_donut_total))
    }

    @Test
    fun tappingRow_showsCategory_thenTotalAgain() {
        show(summary)
        val row = composeRule.onNodeWithContentDescription(rowDescription(Category.FOOD, 25, 100_000))

        row.performClick()
        composeRule.onNodeWithTag(DONUT_CENTER_TITLE_TAG)
            .assertTextEquals(context.getString(Category.FOOD.labelRes))

        row.performClick()
        composeRule.onNodeWithTag(DONUT_CENTER_TITLE_TAG)
            .assertTextEquals(context.getString(R.string.analysis_donut_total))
    }

    @Test
    fun hiddenAmounts_doNotShowRealTotal() {
        show(summary, hidden = true)
        assertEquals(0, composeRule.onAllNodesWithText(formatAmount(400_000), substring = true).fetchSemanticsNodes().size)
    }

    @Test
    fun noSpendingThisMonth_drawsNothing() {
        show(
            summary.copy(
                totalInKurus = 0,
                categories = listOf(CategoryTotal(Category.FOOD, 0, 0, previousAmountInKurus = 5_000)),
            ),
        )
        assertEquals(0, composeRule.onAllNodesWithTag(DONUT_CENTER_TITLE_TAG).fetchSemanticsNodes().size)
    }
}
