/*
 * HomeGridTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfanın iki satırlı kart düzenini ve aç/kapa davranışını cihazda dener: dört kart görünür, Gelir – Gider kartında eksi kalan
 *   gösterilir, karta dokununca Gelirlerim açılır, büyük yazı tipinde kartlar alt alta dizilir.
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/home/HomeScreen.kt, HomeIncomeCard.kt, HomeBudgetCard.kt, HomeUiState.kt
 */
package com.eren.smartexpense.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.test.platform.app.InstrumentationRegistry
import com.eren.smartexpense.R
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.ui.budget.categoryLimits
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

    private fun show(
        uiState: HomeUiState,
        fontScale: Float? = null,
        screenWidthDp: Int? = null,
        onOpenIncome: () -> Unit = {},
        onOpenDebts: () -> Unit = {},
        onOpenBudget: () -> Unit = {},
        onToggleTopRow: () -> Unit = {},
    ) {
        rule.setContent {
            val base = LocalDensity.current
            // screenWidthDp: ekranı o genişlikte (dp) bir telefonmuş gibi çizer; piksel sayısı aynı, yoğunluk değişir.
            val scale = screenWidthDp?.let { rule.activity.resources.displayMetrics.widthPixels / it.toFloat() } ?: base.density
            val density = Density(scale, fontScale ?: base.fontScale)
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
                        onOpenDebts = onOpenDebts,
                        onOpenBudget = onOpenBudget,
                        onToggleTopRow = onToggleTopRow,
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

    // Dar telefon + biraz büyük yazı: kutulardaki hiçbir yazı kelimenin ortasından bölünmemeli ("Lef/t") ya da kırpılmamalı.
    // Uzun kelimeler İngilizcede ("Subscriptions", "15 January"); en zorlu hali uygulama dili İngilizceyken görülür.
    @Test
    fun narrowScreen_cardTextsNeverBreakInsideWords() {
        val phone = Subscription(
            id = 1, name = "Telefon", amountInKurus = 1_466_667, category = Category.LOAN, dayOfMonth = 5,
            kind = PaymentKind.INSTALLMENT_PURCHASE, totalInstallments = 3, remainingInstallments = 2,
            lastChargedMonth = "2026-12",
        )
        val bill = Subscription(
            id = 2, name = "Fatura", amountInKurus = 166_500, category = Category.BILLS, dayOfMonth = 5,
            lastChargedMonth = "2026-12",
        )
        show(
            state(total = 1_749_167).copy(debts = listOf(phone), subscriptions = listOf(bill)),
            fontScale = 1.25f,
            screenWidthDp = 360,
        )
        rule.waitForIdle()
        val problems = mutableListOf<String>()
        for (tag in listOf("home_income_card", "home_budget_card", "home_debts_card", "home_subscriptions_card")) {
            val texts = rule.onAllNodes(
                hasAnyAncestor(hasTestTag(tag)) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
                useUnmergedTree = true,
            ).fetchSemanticsNodes()
            assertTrue(tag, texts.isNotEmpty())
            for (node in texts) {
                val layouts = mutableListOf<TextLayoutResult>()
                node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
                val layout = layouts.single()
                val text = layout.layoutInput.text.text
                // Satır, boşlukta bitiyorsa bölünme düzgün; başka bir harfte bitiyorsa kelime ortadan bölünmüş.
                val brokenWord = (0 until layout.lineCount - 1).any { !text[layout.getLineEnd(it) - 1].isWhitespace() }
                val tooWide = (0 until layout.lineCount).any { layout.getLineRight(it) - layout.getLineLeft(it) > layout.size.width + 1 }
                // Son satır metnin sonuna varmıyorsa yazının kuyruğu görünmüyor ("Subscriptio").
                val last = layout.lineCount - 1
                val cut = layout.isLineEllipsized(last) || layout.getLineEnd(last) < text.length
                if (brokenWord || tooWide || cut) problems += "$tag: $text"
            }
        }
        assertTrue("Bölünen ya da taşan yazılar: $problems", problems.isEmpty())
    }

    // --- aç / kapa ---

    @Test
    fun expanded_showsDetails_collapsed_hidesThem() {
        show(state())
        rule.onNodeWithTag("home_income_left", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithTag("home_budget_percent", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun collapsedTopRow_hidesDetails_butKeepsTitles() {
        show(state().copy(topRowExpanded = false))
        rule.onNodeWithTag("home_income_card").assertIsDisplayed()
        rule.onNodeWithTag("home_budget_card").assertIsDisplayed()
        rule.onNodeWithTag("home_income_left", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag("home_budget_percent", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun collapsedBottomRow_hidesDebtsAndSubscriptionDetails() {
        show(state().copy(bottomRowExpanded = false))
        rule.onNodeWithTag("home_debts_add", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag("home_subscriptions_add", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag("home_debts_card").assertIsDisplayed()
    }

    @Test
    fun collapsedCard_click_opensItsPage() {
        var incomeOpened = false
        var debtsOpened = false
        show(
            state().copy(topRowExpanded = false, bottomRowExpanded = false),
            onOpenIncome = { incomeOpened = true },
            onOpenDebts = { debtsOpened = true },
        )
        rule.onNodeWithTag("home_income_card").performClick()
        rule.onNodeWithTag("home_debts_card").performClick()
        assertTrue(incomeOpened)
        assertTrue(debtsOpened)
    }

    @Test
    fun collapsedBudgetCard_click_opensBudgetPage() {
        var opened = false
        show(state().copy(topRowExpanded = false), onOpenBudget = { opened = true })
        rule.onNodeWithTag("home_budget_card").performClick()
        assertTrue(opened)
    }

    @Test
    fun categoryLimitExceeded_showsWarningAndDot() {
        val limit = categoryLimits(mapOf(Category.FOOD to 100_00L), mapOf(Category.FOOD to 120_00L)).single()
        show(state().copy(limitWarning = limit))
        rule.onNodeWithTag("home_limit_warning", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithTag("home_budget_card_urgent_dot", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun arrow_callsToggle_andKeepsOnClickAction() {
        var toggled = 0
        show(state(), onToggleTopRow = { toggled++ })
        // TalkBack / Switch Access için ok düğmesinin OnClick eylemi olmalı (clearAndSetSemantics onu siliyordu).
        rule.onNodeWithTag("home_top_row_toggle")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))
            .performClick()
        assertTrue(toggled == 1)
    }

    // Satır başlığı kalkınca TalkBack satırın açık mı kapalı mı olduğunu oktan duymalı (stateDescription).
    @Test
    fun arrow_announcesOpenOrClosedState() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        show(state().copy(topRowExpanded = true, bottomRowExpanded = false))
        rule.onNodeWithTag("home_top_row_toggle")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, ctx.getString(R.string.home_row_state_open)))
        rule.onNodeWithTag("home_bottom_row_toggle")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, ctx.getString(R.string.home_row_state_closed)))
    }

    @Test
    fun expandedCard_titleClick_opensItsPage() {
        var opened = false
        show(state(), onOpenIncome = { opened = true })
        rule.onNodeWithText(rule.activity.getString(com.eren.smartexpense.R.string.home_income_title)).performClick()
        assertTrue(opened)
    }

    // --- ok sağ kutunun köşesinde, satır başlıkları yok ---

    @Test
    fun rowHeaders_areGone() {
        show(state())
        rule.onAllNodesWithText("Para durumu").assertCountEquals(0)
        rule.onAllNodesWithText("Düzenli ödemeler").assertCountEquals(0)
    }

    @Test
    fun arrows_liveInsideTheRightHandCards() {
        show(state())
        rule.onNode(hasTestTag("home_top_row_toggle") and hasAnyAncestor(hasTestTag("home_budget_card"))).assertExists()
        rule.onNode(hasTestTag("home_bottom_row_toggle") and hasAnyAncestor(hasTestTag("home_subscriptions_card"))).assertExists()
    }

    @Test
    fun arrow_togglesDetails_andNeverOpensThePage() {
        var incomeOpened = false
        var expanded by mutableStateOf(true)
        rule.setContent {
            SmartExpenseTheme {
                HomeScreen(
                    uiState = state().copy(topRowExpanded = expanded),
                    onOpenAnalysis = {}, onOpenExpenses = {}, onOpenMenu = {}, onEditExpense = {},
                    onScanReceipt = {}, onAddManually = {}, onReadPendingReceipt = {}, onHowItWorks = {},
                    onToggleAmountsHidden = {}, onSaveBudget = {},
                    onOpenIncome = { incomeOpened = true },
                    onToggleTopRow = { expanded = !expanded },
                )
            }
        }
        rule.onNodeWithTag("home_top_row_toggle").performClick()
        rule.waitUntil(3_000) {
            rule.onAllNodes(hasTestTag("home_income_left"), useUnmergedTree = true).fetchSemanticsNodes().isEmpty() &&
                rule.onAllNodes(hasTestTag("home_budget_percent"), useUnmergedTree = true).fetchSemanticsNodes().isEmpty()
        }
        // Bütçe penceresi de açılmamalı (ok kutunun tıklamasına geçmemeli).
        rule.onNodeWithText(rule.activity.getString(com.eren.smartexpense.R.string.home_budget_dialog_title)).assertDoesNotExist()
        assertTrue(!incomeOpened)
        rule.onNodeWithTag("home_top_row_toggle").performClick()
        rule.waitUntil(3_000) {
            rule.onAllNodes(hasTestTag("home_income_left"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() &&
                rule.onAllNodes(hasTestTag("home_budget_percent"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    // --- sarı nokta ---

    @Test
    fun budgetExceeded_showsDot() {
        show(state(total = 3_500_000).copy(topRowExpanded = false))
        rule.onNodeWithTag("home_budget_card_urgent_dot", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun budgetWithinLimit_hasNoDot() {
        show(state())
        rule.onNodeWithTag("home_budget_card_urgent_dot", useUnmergedTree = true).assertDoesNotExist()
    }
}
