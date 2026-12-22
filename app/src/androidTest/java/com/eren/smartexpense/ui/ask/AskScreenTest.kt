/*
 * AskScreenTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   AskScreen'i internet ve veritabanı olmadan, elle hazırlanmış AskUiState paketleriyle çizer ve kontrol eder:
 *     - mesaj yokken örnek soru ipucu görünüyor mu
 *     - soru ve toplam cevabı balonları görünüyor mu (tutar ve harcama sayısı yazısı)
 *     - karşılaştırma cevabında iki tutar, karşılaştırılan ay ve fark görünüyor mu
 *     - "Düşünüyorum…" balonu ve hata balonu görünüyor mu
 *     - cevap beklenirken gönder butonu kapalı mı
 *     - yazıp gönderince onAsk doğru metinle çağrılıyor ve yazı kutusu boşalıyor mu
 *     - örnek soru çipine dokununca onAsk o soruyla çağrılıyor mu; cevap beklerken çipler kapalı mı
 *     - sohbette mesaj varken örnek sorular artık görünmüyor mu
 *     - taksit / abonelik kartı doğru bilgileri gösteriyor, düğmeleri doğru kart numarasıyla haber veriyor mu
 *     - kaydedilmiş harcama kartında "Şunu kaydedeyim mi?" sorusu yok mu
 *     - başlık ve alt satır görünüyor mu; gizli tutar ekran okuyucuya "Tutar gizli" diye okunuyor mu
 *     - tutarlar gizliyken cevap "••••" gösteriyor, gerçek tutarı göstermiyor mu
 *
 * Ne işe yarar:
 *   Ekranın doğru veriyi doğru yerde gösterdiğini emülatörde elle bakmadan doğrular.
 *   Bu testler cihazda/emülatörde çalışır (androidTest/ klasörü).
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/ask/AskScreen.kt, ChatMessage.kt (AskUiState), data/ask/SpendingAnswer.kt, ExpenseDraft.kt
 *   - main/.../data/model/Subscription.kt, PaymentKind.kt -> taksit / abonelik kartının verisi
 *   - main/.../ui/components/AmountText.kt -> LocalAmountsHidden (gizli tutar testi), amount_hidden metni
 *   - main/.../ui/util/Formatters.kt -> beklenen yazıyı formatAmount ile üretiyoruz (para biçimi görünmez karakterler içerebilir)
 *   - res/values/strings.xml         -> metinler testte de koddan okunuyor; cevap cümleleri de şablondan kurulduğu için
 *                                       test Türkçe ya da İngilizce çalışsa da geçer
 *   - ui-test-junit4 kütüphanesi     -> createAndroidComposeRule
 *
 * Bu dosyayı kullananlar:
 *   - Uygulama kullanmıyor. Emülatör açıkken cihaz testleriyle birlikte çalışır.
 */
package com.eren.smartexpense.ui.ask

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.R
import com.eren.smartexpense.data.ask.ExpenseDraft
import com.eren.smartexpense.data.ask.QueryType
import com.eren.smartexpense.data.ask.SpendingAnswer
import com.eren.smartexpense.data.ask.SpendingQuery
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.summary.analysisMonthName
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.appLocale
import com.eren.smartexpense.ui.util.formatAmount
import com.eren.smartexpense.ui.util.formatDifference
import com.eren.smartexpense.ui.util.formatFullDate
import com.eren.smartexpense.ui.util.formatMonthYear
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class AskScreenTest {

    // Neden createAndroidComposeRule<ComponentActivity>() ve composeRule.activity: beklenen metinleri ekranı
    // çizen Activity'den okuyoruz. Uygulama içi dil (ör. Türkçe) bu Activity'ye uygulanır; targetContext ise
    // telefonun dilini (ör. İngilizce) kullanır. targetContext'ten okusaydık ekran "İptal" yazarken test
    // "Cancel" arardı ve test, kod doğruyken kırmızı olurdu.
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    // get(): her okunduğunda hesaplanır; Activity ancak test başlayınca hazır olduğu için alan olarak saklanamaz.
    private val context get() = composeRule.activity

    // Cevap cümlesini testte de uygulamadaki şablonlardan kuruyoruz (elle Türkçe/İngilizce yazmıyoruz):
    // böylece test hangi dilde çalışırsa çalışsın doğru cümleyi bekler. Cümleyi kuran asıl kod AnswerText.kt'de.
    private fun monthPeriod(month: YearMonth) =
        context.getString(R.string.ask_period_month, formatMonthYear(month))

    private fun expenseCount(count: Int) =
        context.resources.getQuantityString(R.plurals.ask_expense_count, count, count)

    private fun categoryLabel(category: Category) = context.getString(category.labelRes)

    private fun setScreen(
        state: AskUiState,
        onAsk: (String) -> Unit = {},
    ) {
        composeRule.setContent {
            SmartExpenseTheme {
                AskScreen(uiState = state, onAsk = onAsk)
            }
        }
    }

    @Test
    fun emptyStateShowsExampleHint() {
        setScreen(AskUiState())

        composeRule.onNodeWithText(context.getString(R.string.ask_empty_hint)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.ask_example_1)).assertIsDisplayed()
    }

    @Test
    fun questionAndTotalAnswerBubblesAreShown() {
        val query = SpendingQuery(
            type = QueryType.TOTAL,
            from = LocalDate.of(2026, 12, 1),
            to = LocalDate.of(2026, 12, 31),
        )
        val state = AskUiState(
            messages = listOf(
                ChatMessage.Question("Bu ay ne kadar harcadım?"),
                ChatMessage.Answer(SpendingAnswer.Total(query, amountInKurus = 19850, count = 2)),
            ),
        )
        setScreen(state)

        composeRule.onNodeWithText("Bu ay ne kadar harcadım?").assertIsDisplayed()
        // Cümlenin tamamını yazmak yerine içinde tutar ve "2 harcama" geçiyor mu bakıyoruz.
        composeRule.onNodeWithText(formatAmount(19850), substring = true).assertIsDisplayed()
        composeRule.onNodeWithText(expenseCount(2), substring = true).assertIsDisplayed()
    }

    @Test
    fun compareAnswerShowsBothAmountsAndDifference() {
        val query = SpendingQuery(
            type = QueryType.COMPARE,
            from = LocalDate.of(2026, 12, 1),
            to = LocalDate.of(2026, 12, 31),
            compareFrom = LocalDate.of(2026, 11, 1),
            compareTo = LocalDate.of(2026, 11, 30),
        )
        val answer = SpendingAnswer.Compare(
            query,
            amountInKurus = 50000, count = 3,
            compareAmountInKurus = 30000, compareCount = 2,
        )
        setScreen(AskUiState(messages = listOf(ChatMessage.Answer(answer))))

        // Cümle (Türkçe örnek): "Aralık 2026 ayında toplam ₺500,00 harcadın. Karşılaştırılan dönem (Kasım 2026): ₺300,00. Fark: +₺200,00 ↑."
        composeRule.onNodeWithText(formatAmount(50000), substring = true).assertIsDisplayed()
        composeRule.onNodeWithText(formatMonthYear(YearMonth.of(2026, 11)), substring = true).assertIsDisplayed()
        composeRule.onNodeWithText(formatAmount(30000), substring = true).assertIsDisplayed()
        composeRule.onNodeWithText(formatDifference(20000) + " ↑", substring = true).assertIsDisplayed()
    }

    private val december = SpendingQuery(
        type = QueryType.TOTAL,
        from = LocalDate.of(2026, 12, 1),
        to = LocalDate.of(2026, 12, 31),
    )

    private fun showAnswer(answer: SpendingAnswer) {
        setScreen(AskUiState(messages = listOf(ChatMessage.Answer(answer))))
    }

    @Test
    fun totalWithoutFiltersReadsNaturally() {
        showAnswer(SpendingAnswer.Total(december, 19850, 2))

        composeRule.onNodeWithText(
            context.getString(
                R.string.ask_answer_total,
                monthPeriod(YearMonth.of(2026, 12)),
                context.getString(R.string.ask_scope_total),
                formatAmount(19850),
                expenseCount(2),
            ),
        ).assertIsDisplayed()
    }

    @Test
    fun totalWithStoreOnlyReadsNaturally() {
        showAnswer(SpendingAnswer.Total(december.copy(store = "Migros"), 19850, 2))

        composeRule.onNodeWithText(
            context.getString(
                R.string.ask_answer_total,
                monthPeriod(YearMonth.of(2026, 12)),
                context.getString(R.string.ask_scope_store, "Migros"),
                formatAmount(19850),
                expenseCount(2),
            ),
        ).assertIsDisplayed()
    }

    @Test
    fun totalWithStoreAndCategoryReadsNaturally() {
        showAnswer(
            SpendingAnswer.Total(december.copy(store = "Migros", category = Category.GROCERY), 19850, 2),
        )

        composeRule.onNodeWithText(
            context.getString(
                R.string.ask_answer_total,
                monthPeriod(YearMonth.of(2026, 12)),
                context.getString(R.string.ask_scope_store_category, "Migros", categoryLabel(Category.GROCERY)),
                formatAmount(19850),
                expenseCount(2),
            ),
        ).assertIsDisplayed()
    }

    @Test
    fun topCategoryWithStoreMentionsStore() {
        showAnswer(
            SpendingAnswer.TopCategory(
                december.copy(type = QueryType.TOP_CATEGORY, store = "Migros"),
                Category.GROCERY,
                19850,
            ),
        )

        composeRule.onNodeWithText(
            context.getString(
                R.string.ask_answer_top_category_store,
                monthPeriod(YearMonth.of(2026, 12)),
                "Migros",
                categoryLabel(Category.GROCERY),
                formatAmount(19850),
            ),
        ).assertIsDisplayed()
    }

    @Test
    fun thinkingBubbleShowsThinkingText() {
        setScreen(
            AskUiState(
                messages = listOf(ChatMessage.Question("Soru?"), ChatMessage.Thinking),
                isAsking = true,
            ),
        )

        composeRule.onNodeWithText(context.getString(R.string.ask_thinking)).assertIsDisplayed()
    }

    @Test
    fun errorBubbleShowsMessage() {
        setScreen(
            AskUiState(
                messages = listOf(
                    ChatMessage.Question("Soru?"),
                    ChatMessage.Error(R.string.ask_error_not_understood),
                ),
            ),
        )

        composeRule.onNodeWithText(context.getString(R.string.ask_error_not_understood)).assertIsDisplayed()
    }

    @Test
    fun sendIsDisabledWhileAsking() {
        setScreen(AskUiState(messages = listOf(ChatMessage.Thinking), isAsking = true))

        // Yazı dolu olsa bile cevap beklenirken gönder kapalı olmalı.
        composeRule.onNode(hasSetTextAction()).performTextInput("yeni soru")

        composeRule.onNodeWithContentDescription(context.getString(R.string.ask_send_description))
            .assertIsNotEnabled()
    }

    @Test
    fun typingAndSendingCallsOnAskWithTextAndClearsField() {
        val asked = mutableListOf<String>()
        setScreen(AskUiState(), onAsk = { asked += it })

        composeRule.onNode(hasSetTextAction()).performTextInput("Bu ay markete ne kadar harcadım?")
        composeRule.onNodeWithContentDescription(context.getString(R.string.ask_send_description)).performClick()

        assertEquals(listOf("Bu ay markete ne kadar harcadım?"), asked)
        // Yazı kutusu boşalınca ipucu yazısı (placeholder) yeniden görünür.
        composeRule.onNodeWithText(context.getString(R.string.assistant_input_placeholder)).assertIsDisplayed()
    }

    @Test
    fun tappingSuggestionChipSendsThatExactQuestion() {
        val asked = mutableListOf<String>()
        setScreen(AskUiState(), onAsk = { asked += it })

        composeRule.onNodeWithText(context.getString(R.string.ask_example_2)).performClick()

        assertEquals(listOf(context.getString(R.string.ask_example_2)), asked)
    }

    @Test
    fun suggestionChipsAreDisabledWhileAsking() {
        val asked = mutableListOf<String>()
        setScreen(AskUiState(isAsking = true), onAsk = { asked += it })

        composeRule.onNodeWithText(context.getString(R.string.ask_example_1)).assertIsNotEnabled()
        composeRule.onNodeWithText(context.getString(R.string.ask_example_1)).performClick()

        assertEquals(emptyList<String>(), asked)
    }

    @Test
    fun exampleQuestionsAreNotShownOnceThereIsAMessage() {
        showAnswer(totalWithBasis)

        for (example in listOf(R.string.ask_example_1, R.string.ask_example_2, R.string.ask_example_3)) {
            composeRule.onAllNodesWithText(context.getString(example)).assertCountEquals(0)
        }
    }

    @Test
    fun hiddenAmountsShowDotsAndNotTheNumberInAnswer() {
        composeRule.setContent {
            SmartExpenseTheme {
                // CompositionLocalProvider: LocalAmountsHidden'ı bu ekran için true yapar (göz ikonu kapalı gibi).
                CompositionLocalProvider(LocalAmountsHidden provides true) {
                    AskScreen(
                        uiState = AskUiState(
                            messages = listOf(ChatMessage.Answer(SpendingAnswer.Total(december, 19850, 2))),
                        ),
                        onAsk = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.amount_hidden), substring = true).assertIsDisplayed()
        composeRule.onAllNodesWithText(formatAmount(19850), substring = true).assertCountEquals(0)
    }

    @Test
    fun hiddenAmountsAlsoHideCompareAndDifference() {
        val query = SpendingQuery(
            type = QueryType.COMPARE,
            from = LocalDate.of(2026, 12, 1),
            to = LocalDate.of(2026, 12, 31),
            compareFrom = LocalDate.of(2026, 11, 1),
            compareTo = LocalDate.of(2026, 11, 30),
        )
        val answer = SpendingAnswer.Compare(query, 50000, 3, 30000, 2)
        composeRule.setContent {
            SmartExpenseTheme {
                CompositionLocalProvider(LocalAmountsHidden provides true) {
                    AskScreen(uiState = AskUiState(messages = listOf(ChatMessage.Answer(answer))), onAsk = {})
                }
            }
        }

        composeRule.onAllNodesWithText(formatAmount(50000), substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText(formatAmount(30000), substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText(formatAmount(20000), substring = true).assertCountEquals(0)
    }

    @Test
    fun hiddenAmountsAreReadAsAmountHiddenByScreenReader() {
        composeRule.setContent {
            SmartExpenseTheme {
                CompositionLocalProvider(LocalAmountsHidden provides true) {
                    AskScreen(
                        uiState = AskUiState(
                            messages = listOf(ChatMessage.Answer(SpendingAnswer.Total(december, 19850, 2))),
                        ),
                        onAsk = {},
                    )
                }
            }
        }

        // contentDescription: ekran okuyucunun okuduğu metin; gizli tutar yerine "Tutar gizli" olmalı.
        composeRule.onNodeWithContentDescription(
            context.getString(R.string.amount_hidden_description),
            substring = true,
        ).assertIsDisplayed()
    }

    @Test
    fun headerShowsAssistantTitleAndSubtitle() {
        setScreen(AskUiState())

        composeRule.onNodeWithText(context.getString(R.string.assistant_title)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.assistant_subtitle)).assertIsDisplayed()
    }

    @Test
    fun clearButtonShowsOnlyWhenThereIsAChatAndCallsOnClear() {
        var state by mutableStateOf(AskUiState())
        var cleared = 0
        composeRule.setContent {
            SmartExpenseTheme { AskScreen(uiState = state, onAsk = {}, onClear = { cleared++ }) }
        }
        val clear = context.getString(R.string.assistant_clear)
        composeRule.onNodeWithText(clear).assertDoesNotExist()
        state = AskUiState(messages = listOf(ChatMessage.Question("Bu ay?")))
        composeRule.onNodeWithText(clear).performClick()
        assertEquals(1, cleared)
    }

    // ---- Dayandığı harcamalar (basis) ve karşılaştırma çubukları ----

    private val migros = Expense(
        id = 11, storeName = "Migros", amountInKurus = 12550,
        date = LocalDate.of(2026, 12, 20), category = Category.GROCERY,
    )
    private val starbucks = Expense(
        id = 12, storeName = "Starbucks", amountInKurus = 7300,
        date = LocalDate.of(2026, 12, 2), category = Category.FOOD,
    )
    private val totalWithBasis = SpendingAnswer.Total(december, 19850, 2, basis = listOf(migros, starbucks))

    private fun basisTitle(count: Int) = context.getString(R.string.assistant_basis_title, count)

    private fun setScreenWithHidden(state: AskUiState, hidden: Boolean, onEdit: (Long) -> Unit = {}) {
        composeRule.setContent {
            SmartExpenseTheme {
                CompositionLocalProvider(LocalAmountsHidden provides hidden) {
                    AskScreen(uiState = state, onAsk = {}, onEditExpense = onEdit)
                }
            }
        }
    }

    @Test
    fun basisRowShowsTheExpenseCount() {
        showAnswer(totalWithBasis)

        composeRule.onNodeWithText(basisTitle(2)).assertIsDisplayed()
    }

    @Test
    fun emptyBasisShowsNoBasisRow() {
        showAnswer(SpendingAnswer.Total(december, 0, 0))

        composeRule.onAllNodesWithText(basisTitle(0), substring = true).assertCountEquals(0)
    }

    @Test
    fun tappingBasisRowOpensSheetListingTheExpenses() {
        showAnswer(totalWithBasis)

        composeRule.onNodeWithText(basisTitle(2)).performClick()

        composeRule.onNodeWithText("Migros").assertIsDisplayed()
        composeRule.onNodeWithText("Starbucks").assertIsDisplayed()
        composeRule.onNodeWithText(formatAmount(12550)).assertIsDisplayed()
    }

    @Test
    fun sheetMasksAmountsWhenHidden() {
        setScreenWithHidden(AskUiState(messages = listOf(ChatMessage.Answer(totalWithBasis))), hidden = true)

        composeRule.onNodeWithText(basisTitle(2)).performClick()

        composeRule.onNodeWithText("Migros").assertIsDisplayed()
        composeRule.onAllNodesWithText(formatAmount(12550), substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText(formatAmount(7300), substring = true).assertCountEquals(0)
        // İki satır, ikisinde de "Tutar gizli" açıklaması.
        composeRule.onAllNodesWithContentDescription(context.getString(R.string.amount_hidden_description))
            .assertCountEquals(2)
    }

    @Test
    fun tappingSheetRowCallsOnEditExpenseWithItsId() {
        var edited: Long? = null
        setScreenWithHidden(
            AskUiState(messages = listOf(ChatMessage.Answer(totalWithBasis))),
            hidden = false,
            onEdit = { edited = it },
        )

        composeRule.onNodeWithText(basisTitle(2)).performClick()
        composeRule.onNodeWithText("Starbucks").performClick()

        assertEquals(12L, edited)
    }

    @Test
    fun compareAnswerShowsTwoLabelledBarsWithAmounts() {
        val query = SpendingQuery(
            type = QueryType.COMPARE,
            from = LocalDate.of(2026, 12, 1),
            to = LocalDate.of(2026, 12, 31),
            compareFrom = LocalDate.of(2026, 11, 1),
            compareTo = LocalDate.of(2026, 11, 30),
        )
        showAnswer(SpendingAnswer.Compare(query, 50000, 3, 30000, 2, basis = listOf(migros)))

        val locale = appLocale()
        val december = analysisMonthName(YearMonth.of(2026, 12), short = false, locale = locale)
        val november = analysisMonthName(YearMonth.of(2026, 11), short = false, locale = locale)
        composeRule.onNodeWithContentDescription(
            context.getString(R.string.assistant_bar_description, december, formatAmount(50000)),
        ).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(
            context.getString(R.string.assistant_bar_description, november, formatAmount(30000)),
        ).assertIsDisplayed()
    }

    @Test
    fun compareBarsHaveTracksOfEqualWidthEvenWithDifferentLabels() {
        // "Aralık" (6 harf) ile kısa/uzun etiketli bir dönem: etiket genişliği sabit olduğu için çubuk izleri eşit olmalı.
        val query = SpendingQuery(
            type = QueryType.COMPARE,
            from = LocalDate.of(2026, 12, 1),
            to = LocalDate.of(2026, 12, 31),
            compareFrom = LocalDate.of(2026, 10, 5),
            compareTo = LocalDate.of(2026, 10, 20),
        )
        showAnswer(SpendingAnswer.Compare(query, 50000, 3, 30000, 2, basis = listOf(migros)))

        val tracks = composeRule.onAllNodesWithTag("bar_track", useUnmergedTree = true)
        tracks.assertCountEquals(2)
        val first = tracks[0].getUnclippedBoundsInRoot()
        val second = tracks[1].getUnclippedBoundsInRoot()
        assertEquals(first.width, second.width)
        assertEquals(first.left, second.left)
    }

    // ---- Harcama ve taksit / abonelik kartları ----

    private val furniture = ChatMessage.PaymentSuggestion(
        id = 7,
        payment = Subscription(
            name = "Mobilya", amountInKurus = 40000, category = Category.SHOPPING, dayOfMonth = 5,
            remainingInstallments = 5, kind = PaymentKind.INSTALLMENT_PURCHASE,
            totalInstallments = 5, totalPriceInKurus = 200000,
        ),
        firstPayment = LocalDate.of(2027, 1, 5),
    )
    private val netflix = ChatMessage.PaymentSuggestion(
        id = 8,
        payment = Subscription(
            name = "Netflix", amountInKurus = 14999, category = Category.ENTERTAINMENT, dayOfMonth = 10,
        ),
        firstPayment = LocalDate.of(2027, 1, 10),
    )

    // Tek kartlı ekran. Düğmelere basılınca kart numarası ilgili fonksiyona gelir.
    private fun showCard(
        card: ChatMessage.Suggestion,
        hidden: Boolean = false,
        onConfirm: (Long) -> Unit = {},
        onUndo: (Long) -> Unit = {},
        onEdit: (Long) -> Unit = {},
    ) {
        composeRule.setContent {
            SmartExpenseTheme {
                CompositionLocalProvider(LocalAmountsHidden provides hidden) {
                    AskScreen(
                        uiState = AskUiState(messages = listOf(card)),
                        onAsk = {},
                        onConfirmSuggestion = onConfirm,
                        onUndoSuggestion = onUndo,
                        onEditSuggestion = onEdit,
                    )
                }
            }
        }
    }

    private fun installmentsText(count: Int, amount: String) =
        context.resources.getQuantityString(R.plurals.assistant_payment_installments, count, count, amount)

    @Test
    fun installmentCardShowsTotalInstallmentsAndFirstDate() {
        showCard(furniture)

        composeRule.onNodeWithText(context.getString(R.string.assistant_payment_title_installment)).assertIsDisplayed()
        composeRule.onNodeWithText("Mobilya").assertIsDisplayed()
        composeRule.onNodeWithText(formatAmount(200000)).assertIsDisplayed()
        composeRule.onNodeWithText(installmentsText(5, formatAmount(40000))).assertIsDisplayed()
        composeRule.onNodeWithText(
            context.getString(R.string.assistant_payment_first_installment, formatFullDate(furniture.firstPayment)),
        ).assertIsDisplayed()
    }

    @Test
    fun subscriptionCardShowsMonthlyAmountCategoryAndFirstDate() {
        showCard(netflix)

        composeRule.onNodeWithText(context.getString(R.string.assistant_payment_title_subscription)).assertIsDisplayed()
        composeRule.onNodeWithText("Netflix").assertIsDisplayed()
        composeRule.onNodeWithText(formatAmount(14999)).assertIsDisplayed()
        composeRule.onNodeWithText(
            context.getString(R.string.assistant_payment_monthly, categoryLabel(Category.ENTERTAINMENT)),
        ).assertIsDisplayed()
        composeRule.onNodeWithText(
            context.getString(R.string.assistant_payment_first_payment, formatFullDate(netflix.firstPayment)),
        ).assertIsDisplayed()
    }

    @Test
    fun paymentCardSaveAndEditReportTheCardId() {
        val confirmed = mutableListOf<Long>()
        val edited = mutableListOf<Long>()
        showCard(furniture, onConfirm = { confirmed += it }, onEdit = { edited += it })

        composeRule.onNodeWithText(context.getString(R.string.assistant_suggestion_save)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.assistant_suggestion_edit)).performClick()

        assertEquals(listOf(7L), confirmed)
        assertEquals(listOf(7L), edited)
    }

    @Test
    fun savedPaymentCardHasNoTitleAndUndoReportsTheCardId() {
        val undone = mutableListOf<Long>()
        // expenseId (99) kaydın numarası; Geri al ise KARTIN numarasını (8) bildirmeli.
        showCard(netflix.copy(status = SuggestionStatus.Saved(expenseId = 99)), onUndo = { undone += it })

        composeRule.onAllNodesWithText(context.getString(R.string.assistant_payment_title_subscription))
            .assertCountEquals(0)
        composeRule.onNodeWithText(context.getString(R.string.assistant_suggestion_undo)).performClick()

        assertEquals(listOf(8L), undone)
    }

    @Test
    fun paymentCardHidesBothAmounts() {
        showCard(furniture, hidden = true)

        composeRule.onNodeWithText(context.getString(R.string.amount_hidden)).assertIsDisplayed()
        composeRule.onNodeWithText(installmentsText(5, context.getString(R.string.amount_hidden))).assertIsDisplayed()
        composeRule.onAllNodesWithText(formatAmount(200000), substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText(formatAmount(40000), substring = true).assertCountEquals(0)
        // Ekran okuyucu cümledeki noktalar yerine "Tutar gizli" demeli.
        composeRule.onNodeWithContentDescription(
            installmentsText(5, context.getString(R.string.amount_hidden_description)),
        ).assertIsDisplayed()
    }

    private val coffee = ChatMessage.ExpenseSuggestion(
        id = 3,
        draft = ExpenseDraft("Starbucks", 7300, LocalDate.of(2026, 12, 2), Category.FOOD, note = null),
    )

    @Test
    fun savedExpenseCardShowsNoQuestionTitle() {
        showCard(coffee.copy(status = SuggestionStatus.Saved(expenseId = 12)))

        composeRule.onNodeWithText("Starbucks").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.assistant_suggestion_saved)).assertIsDisplayed()
        composeRule.onAllNodesWithText(context.getString(R.string.assistant_suggestion_title)).assertCountEquals(0)
    }

    @Test
    fun pendingExpenseCardAsksWhetherToSave() {
        showCard(coffee)

        composeRule.onNodeWithText(context.getString(R.string.assistant_suggestion_title)).assertIsDisplayed()
    }

    // Animasyon bir kez başlar ve bunu haber verir; sürerken Geri al çalışır.
    @Test
    fun savedAnimationReportsOnceAndUndoWorksWhileItPlays() {
        val saved = coffee.copy(status = SuggestionStatus.Saved(expenseId = 12))
        var state by mutableStateOf(AskUiState(messages = listOf(saved), justSavedId = saved.id))
        val shown = mutableListOf<Long>()
        val undone = mutableListOf<Long>()
        // autoAdvance = false: zamanı test ilerletir, animasyonun ortasında durabiliriz.
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            SmartExpenseTheme {
                AskScreen(
                    uiState = state,
                    onAsk = {},
                    onUndoSuggestion = { undone += it },
                    onSavedAnimationShown = { shown += it; state = state.copy(justSavedId = null) },
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.onNodeWithText(context.getString(R.string.assistant_suggestion_undo)).performClick()
        composeRule.mainClock.advanceTimeBy(3_000)

        assertEquals(listOf(saved.id), shown)
        assertEquals(listOf(saved.id), undone)
    }
}
