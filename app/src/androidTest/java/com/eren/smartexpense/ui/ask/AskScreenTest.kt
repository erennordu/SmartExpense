/*
 * AskScreenTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   AskScreen'i internet ve veritabanı olmadan, elle hazırlanmış AskUiState paketleriyle çizer ve kontrol eder:
 *     - mesaj yokken örnek soru ipucu görünüyor mu
 *     - soru ve toplam cevabı balonları görünüyor mu (tutar ve "2 harcama" yazısı)
 *     - karşılaştırma cevabında iki tutar, karşılaştırılan ay ve fark görünüyor mu
 *     - "Düşünüyorum…" balonu ve hata balonu görünüyor mu
 *     - cevap beklenirken gönder butonu kapalı mı
 *     - yazıp gönderince onAsk doğru metinle çağrılıyor ve yazı kutusu boşalıyor mu
 *
 * Ne işe yarar:
 *   Ekranın doğru veriyi doğru yerde gösterdiğini emülatörde elle bakmadan doğrular.
 *   Bu testler cihazda/emülatörde çalışır (androidTest/ klasörü).
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/ask/AskScreen.kt, ChatMessage.kt (AskUiState), data/ask/SpendingAnswer.kt
 *   - main/.../ui/util/Formatters.kt -> beklenen yazıyı formatAmount ile üretiyoruz (para biçimi görünmez karakterler içerebilir)
 *   - res/values/strings.xml         -> metinler testte de koddan okunuyor
 *   - ui-test-junit4 kütüphanesi     -> createComposeRule
 *
 * Bu dosyayı kullananlar:
 *   - Uygulama kullanmıyor. Emülatör açıkken cihaz testleriyle birlikte çalışır.
 */
package com.eren.smartexpense.ui.ask

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.eren.smartexpense.R
import com.eren.smartexpense.data.ask.QueryType
import com.eren.smartexpense.data.ask.SpendingAnswer
import com.eren.smartexpense.data.ask.SpendingQuery
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.formatAmount
import com.eren.smartexpense.ui.util.formatDifference
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class AskScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun setScreen(
        state: AskUiState,
        onAsk: (String) -> Unit = {},
    ) {
        composeRule.setContent {
            SmartExpenseTheme {
                AskScreen(uiState = state, onAsk = onAsk, onBack = {})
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
        composeRule.onNodeWithText("2 harcama", substring = true).assertIsDisplayed()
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

        // Cümle: "Aralık 2026 ayında toplam için ₺500,00 harcadın. Karşılaştırılan dönem (Kasım 2026): ₺300,00. Fark: +₺200,00 ↑."
        composeRule.onNodeWithText(formatAmount(50000), substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Kasım 2026", substring = true).assertIsDisplayed()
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

        composeRule.onNodeWithText("Aralık 2026 ayında toplam ${formatAmount(19850)} harcadın (2 harcama).")
            .assertIsDisplayed()
    }

    @Test
    fun totalWithStoreOnlyReadsNaturally() {
        showAnswer(SpendingAnswer.Total(december.copy(store = "Migros"), 19850, 2))

        composeRule.onNodeWithText("Aralık 2026 ayında Migros için ${formatAmount(19850)} harcadın (2 harcama).")
            .assertIsDisplayed()
    }

    @Test
    fun totalWithStoreAndCategoryReadsNaturally() {
        showAnswer(
            SpendingAnswer.Total(december.copy(store = "Migros", category = Category.GROCERY), 19850, 2),
        )

        composeRule.onNodeWithText(
            "Aralık 2026 ayında Migros için Market kategorisine ${formatAmount(19850)} harcadın (2 harcama).",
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
            "Aralık 2026 ayında Migros için en çok Market kategorisine ${formatAmount(19850)} harcadın.",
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
        composeRule.onNodeWithText(context.getString(R.string.ask_input_placeholder)).assertIsDisplayed()
    }
}
