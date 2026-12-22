/*
 * SpendingDonutCardTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Halka grafik kartını telefonda çizip dener:
 *     - başta ortada "Toplam" yazar
 *     - listedeki bir satıra dokununca ortada o kategorinin adı yazar, tekrar dokununca "Toplam"a döner
 *     - tutarlar gizliyken gerçek tutar ekranda görünmez
 *     - bu ay harcama yoksa kart hiç çizilmez
 *     - ortadaki yazılar (uzun ad, büyük tutar, büyük yazı ayarı) halkanın üstüne taşmaz
 * Beklenen metinler composeRule.activity'den okunur (uygulama içi dil oraya uygulanır).
 */
package com.eren.smartexpense.ui.summary

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.formatAmount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.YearMonth
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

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

    // ---- Ortadaki yazılar halkaya taşmamalı ----

    @Test
    fun longCategoryName_staysInsideRing() = assertCenterFits(amount = 1_466_667)

    @Test
    fun hugeAmount_staysInsideRing() = assertCenterFits(amount = 12_500_000_000)

    @Test
    fun largeSystemFont_staysInsideRing() = assertCenterFits(amount = 1_466_667, fontScale = 2f)

    // En uzun adı (İngilizce "Loans and installments") seçer, sonra her yazının dört köşesinin de halkanın
    // boşluğunda kaldığını ölçer. Boşluğun yarıçapı: 220/2 - 36 (seçili dilimin kalınlığı) = 74 dp.
    private fun assertCenterFits(amount: Long, fontScale: Float = 1f) {
        val config = Configuration(context.resources.configuration).apply { setLocale(Locale.ENGLISH) }
        val english = context.createConfigurationContext(config)
        val value = summary.copy(
            totalInKurus = amount,
            categories = listOf(CategoryTotal(Category.LOAN, amount, 100, previousAmountInKurus = 0)),
        )
        composeRule.setContent {
            SmartExpenseTheme {
                CompositionLocalProvider(
                    LocalAmountsHidden provides false,
                    LocalContext provides english,
                    LocalConfiguration provides config,
                    LocalDensity provides Density(LocalDensity.current.density, fontScale),
                ) { SpendingDonutCard(value) }
            }
        }
        val name = english.getString(Category.LOAN.labelRes)
        composeRule.onNodeWithContentDescription(
            english.getString(R.string.analysis_donut_row_description, name, 100, formatAmount(amount)),
        ).performClick()
        composeRule.onNodeWithTag(DONUT_CENTER_TITLE_TAG).assertTextEquals(name)

        val texts = listOf(
            composeRule.onNodeWithTag(DONUT_CENTER_TITLE_TAG),
            composeRule.onNodeWithText(formatAmount(amount)),
            composeRule.onNodeWithText(english.getString(R.string.analysis_donut_share, 100)),
        ).map { it.getUnclippedBoundsInRoot() }
        // Yazı grubu halkanın tam ortasında durduğu için grubun ortası = halkanın ortası.
        val centerX = (texts[0].left + texts[0].right).value / 2
        val centerY = (texts.first().top + texts.last().bottom).value / 2
        texts.forEach { box ->
            val dx = max(centerX - box.left.value, box.right.value - centerX)
            val dy = max(abs(box.top.value - centerY), abs(box.bottom.value - centerY))
            val corner = hypot(dx, dy)
            assertTrue("Yazı halkaya taşıyor: köşe $corner dp, boşluk 74 dp", corner <= 74f)
        }
    }
}
