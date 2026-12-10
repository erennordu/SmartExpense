/*
 * SummaryScreenTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Analiz ekranını (SummaryScreen) veritabanı olmadan, elle hazırlanmış SummaryUiState paketleriyle çizer
 *   ve kontrol eder:
 *     - özet paragrafı görünüyor mu (ay eki, sayılar cümlesi, en büyük artış cümlesi, tutar)
 *     - geçen ay verisi yoksa sadece "X harcadın" cümlesi çıkıyor mu
 *     - en çok değişen 4 kategori satırı görünüyor mu; "Tüm kategoriler (N)" ile hepsi açılıyor mu
 *     - "sonraki ay" oku canGoNext = false iken kapalı mı
 *     - tutarlar gizliyken (göz düğmesi) hiçbir tutar yazısı çıkmıyor mu, cümle içindekiler dahil
 *     - boş ayda grafik yerine "Bu ay harcama yok" iletisi çıkıyor mu
 *     - kısa (yatay telefon gibi) alanda alttaki düğmeye kaydırılarak ulaşılabiliyor mu
 *
 * Ne işe yarar:
 *   Ekranın doğru veriyi doğru yerde gösterdiğini emülatörde elle bakmadan doğrular.
 *   Bu testler cihazda/emülatörde çalışır (androidTest/ klasörü).
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/summary/SummaryScreen.kt, SummaryViewModel.kt (SummaryUiState), MonthlySummary.kt
 *   - main/.../ui/components/AmountText.kt -> LocalAmountsHidden (tutar gizleme)
 *   - main/.../ui/util/Formatters.kt       -> beklenen tutar yazısını formatAmount ile üretiyoruz (elle yazmıyoruz:
 *                                             para biçimi boşluk gibi görünmez karakterler içerebilir)
 *   - res/values/strings_analysis.xml, strings.xml -> metinler testte de koddan okunuyor
 *   - ui-test-junit4 kütüphanesi           -> createAndroidComposeRule
 *
 * Bu dosyayı kullananlar:
 *   - Uygulama kullanmıyor. Emülatör açıkken cihaz testleriyle birlikte çalışır.
 */
package com.eren.smartexpense.ui.summary

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.formatAmount
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class SummaryScreenTest {

    // Neden createAndroidComposeRule<ComponentActivity>() ve composeRule.activity: beklenen metinleri ekranı
    // çizen Activity'den okuyoruz. Uygulama içi dil (ör. Türkçe) bu Activity'ye uygulanır; targetContext ise
    // telefonun dilini (ör. İngilizce) kullanır. targetContext'ten okusaydık ekran "Aralık'ta" yazarken test
    // "In December" arardı ve test, kod doğruken kırmızı olurdu.
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    // get(): her okunduğunda hesaplanır; Activity ancak test başlayınca hazır olduğu için alan olarak saklanamaz.
    private val context get() = composeRule.activity
    private val month = YearMonth.of(2026, 12)

    // 6 kategorili örnek ay (tutarlar kuruş). Farklar: Yeme-İçme +810, Alışveriş -660, Ulaşım -360, Market +340,
    // Faturalar +10, Sağlık 0. "En çok değişen 4": ilk dördü; Faturalar ve Sağlık sadece "Tüm kategoriler"de.
    private val sixCategories = MonthlySummary(
        month = month,
        totalInKurus = 1_105_000,
        categories = listOf(
            CategoryTotal(Category.GROCERY, 412_000, 37, previousAmountInKurus = 378_000),
            CategoryTotal(Category.FOOD, 326_000, 29, previousAmountInKurus = 245_000),
            CategoryTotal(Category.SHOPPING, 198_000, 18, previousAmountInKurus = 264_000),
            CategoryTotal(Category.TRANSPORT, 154_000, 14, previousAmountInKurus = 190_000),
            CategoryTotal(Category.BILLS, 10_000, 1, previousAmountInKurus = 9_000),
            CategoryTotal(Category.HEALTH, 5_000, 0, previousAmountInKurus = 5_000),
        ),
        previousTotalInKurus = 1_091_000,
    )

    private fun showSummary(uiState: SummaryUiState, amountsHidden: Boolean = false) {
        composeRule.setContent {
            SmartExpenseTheme {
                // CompositionLocalProvider: gizleme anahtarını ekran ağacına verir (MainActivity'nin yaptığı gibi).
                CompositionLocalProvider(LocalAmountsHidden provides amountsHidden) {
                    SummaryScreen(uiState = uiState, onPreviousMonth = {}, onNextMonth = {})
                }
            }
        }
    }

    // LazyColumn'da ekran dışındaki parçalar henüz çizilmediği için önce oraya kaydırıyoruz.
    private fun scrollTo(text: String) {
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText(text))
    }

    private fun categoryName(category: Category) = context.getString(category.labelRes)

    @Test
    fun shows_summary_paragraph_with_amount_counts_and_biggest_increase() {
        showSummary(SummaryUiState(sixCategories, canGoNext = false, isLoading = false))

        val monthIn = context.resources.getStringArray(R.array.analysis_month_in)[11]
        // Kategoriler: Market, Yeme-İçme, Faturalar arttı (3); Alışveriş, Ulaşım azaldı (2).
        val up = context.resources.getQuantityString(R.plurals.analysis_count_up, 3, 3)
        val down = context.resources.getQuantityString(R.plurals.analysis_count_down, 2, 2)
        val counts = context.getString(R.string.analysis_counts_both, up, down)

        composeRule.onNodeWithText(monthIn, substring = true).assertIsDisplayed()
        // Toplam artık halka grafiğin ortasında da yazıyor; bu test özet PARAGRAFINI denediği için ay adını da
        // içeren düğümü arıyoruz (paragraf = "Aralık'ta ₺11.050,00 harcadın ...").
        composeRule.onNode(
            hasText(monthIn, substring = true) and hasText(formatAmount(1_105_000), substring = true),
        ).assertIsDisplayed()
        composeRule.onNodeWithText(counts, substring = true).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.analysis_biggest_food), substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun without_previous_month_only_the_spent_sentence_shows() {
        val summary = MonthlySummary(
            month = month,
            totalInKurus = 50_000,
            categories = listOf(CategoryTotal(Category.FOOD, 50_000, 100, previousAmountInKurus = 0)),
            previousTotalInKurus = 0,
        )
        showSummary(SummaryUiState(summary, canGoNext = false, isLoading = false))

        val monthIn = context.resources.getStringArray(R.array.analysis_month_in)[11]
        composeRule.onNodeWithText(context.getString(R.string.analysis_summary_first, monthIn, formatAmount(50_000)))
            .assertIsDisplayed()
    }

    @Test
    fun shows_top_four_categories_and_all_categories_expand() {
        showSummary(SummaryUiState(sixCategories, canGoNext = false, isLoading = false))

        // İlk dört: Yeme-İçme, Alışveriş, Ulaşım, Market.
        val topFour = listOf(Category.FOOD, Category.SHOPPING, Category.TRANSPORT, Category.GROCERY)
        topFour.forEach { category ->
            scrollTo(categoryName(category))
            composeRule.onNodeWithText(categoryName(category)).assertIsDisplayed()
        }
        // Faturalar ve Sağlık henüz listede değil.
        composeRule.onNodeWithText(categoryName(Category.BILLS)).assertDoesNotExist()
        composeRule.onNodeWithText(categoryName(Category.HEALTH)).assertDoesNotExist()

        // "Tüm kategoriler (6) ›" -> hepsi açılır.
        val showAll = context.getString(R.string.analysis_show_all, 6)
        scrollTo(showAll)
        composeRule.onNodeWithText(showAll).performClick()
        Category.entries.filter { it in sixCategories.categories.map { c -> c.category } }.forEach { category ->
            scrollTo(categoryName(category))
            composeRule.onNodeWithText(categoryName(category)).assertIsDisplayed()
        }
    }

    @Test
    fun next_arrow_disabled_when_canGoNext_is_false() {
        showSummary(SummaryUiState(sixCategories, canGoNext = false, isLoading = false))

        composeRule.onNodeWithContentDescription(context.getString(R.string.summary_next_month_description))
            .assertIsNotEnabled()
    }

    @Test
    fun hidden_amounts_do_not_show_any_amount_text() {
        showSummary(SummaryUiState(sixCategories, canGoNext = false, isLoading = false), amountsHidden = true)

        // Cümledeki toplam hiçbir yerde görünmemeli.
        composeRule.onNodeWithText(formatAmount(1_105_000), substring = true).assertDoesNotExist()
        // Çubuk yanındaki tutar (Yeme-İçme, bu ay) ve çipteki fark da gizli.
        scrollTo(categoryName(Category.FOOD))
        composeRule.onNodeWithText(formatAmount(326_000), substring = true).assertDoesNotExist()
        composeRule.onNodeWithText(formatAmount(81_000), substring = true).assertDoesNotExist()
        // Yer tutucu yazı ise var. Ekranda birden çok gizli tutar olduğu için (cümle, çubuklar, çipler)
        // onNodeWithText "tek düğüm bekliyordum" diye hata verirdi; onAllNodesWithText hepsini toplar.
        val masked = composeRule.onAllNodesWithText(context.getString(R.string.amount_hidden), substring = true)
            .fetchSemanticsNodes()
        assertTrue(masked.isNotEmpty())
    }

    @Test
    fun empty_month_shows_empty_message_and_no_chart() {
        val summary = MonthlySummary(month, 0L, emptyList(), 0L)
        showSummary(SummaryUiState(summary, canGoNext = false, isLoading = false))

        composeRule.onNodeWithText(context.getString(R.string.analysis_empty_title)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.analysis_top_title, 4), substring = true)
            .assertDoesNotExist()
    }

    @Test
    fun show_all_button_reachable_in_short_landscape_like_space() {
        // Yatay telefon gibi kısa bir alan: ekran tek kaydırılabilir liste olduğu için düğmeye kaydırılıp ulaşılır.
        composeRule.setContent {
            SmartExpenseTheme {
                Box(Modifier.size(width = 800.dp, height = 360.dp)) {
                    SummaryScreen(
                        uiState = SummaryUiState(sixCategories, canGoNext = false, isLoading = false),
                        onPreviousMonth = {},
                        onNextMonth = {},
                    )
                }
            }
        }

        val showAll = context.getString(R.string.analysis_show_all, 6)
        scrollTo(showAll)
        composeRule.onNodeWithText(showAll).assertIsDisplayed()
    }
}
