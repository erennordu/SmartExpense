/*
 * SummaryScreenTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   SummaryScreen'i veritabanı olmadan, elle hazırlanmış SummaryUiState paketleriyle çizer ve kontrol eder:
 *     - toplam ve kategori satırları (ad, yüzde) görünüyor mu
 *     - harcamasız ayda "Bu ay harcama yok" yazısı çıkıyor mu
 *     - artış farkı ve "Yeni" etiketi görünüyor mu
 *     - kısa (yatay telefon gibi) alanda kategori satırlarına kaydırılarak ulaşılabiliyor mu
 *     - bu ay boş ama geçen ay dolu ise liste hâlâ geçen ayın kategorilerini düşüşle gösteriyor mu
 *     - canGoNext = false iken "sonraki ay" oku kapalı mı
 *
 * Ne işe yarar:
 *   Ekranın doğru veriyi doğru yerde gösterdiğini emülatörde elle bakmadan doğrular.
 *   Bu testler cihazda/emülatörde çalışır (androidTest/ klasörü).
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/summary/SummaryScreen.kt, SummaryViewModel.kt (SummaryUiState), MonthlySummary.kt
 *   - main/.../ui/util/Formatters.kt -> beklenen yazıyı formatAmount ile üretiyoruz (elle yazmıyoruz:
 *                                       para biçimi boşluk gibi görünmez karakterler içerebilir)
 *   - res/values/strings.xml         -> metinler testte de koddan okunuyor
 *   - ui-test-junit4 kütüphanesi     -> createAndroidComposeRule
 *
 * Bu dosyayı kullananlar:
 *   - Uygulama kullanmıyor. Emülatör açıkken cihaz testleriyle birlikte çalışır.
 */
package com.eren.smartexpense.ui.summary

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.formatAmount
import com.eren.smartexpense.ui.util.formatDifference
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class SummaryScreenTest {

    // Neden createAndroidComposeRule<ComponentActivity>() ve composeRule.activity: beklenen metinleri ekranı
    // çizen Activity'den okuyoruz. Uygulama içi dil (ör. Türkçe) bu Activity'ye uygulanır; targetContext ise
    // telefonun dilini (ör. İngilizce) kullanır. targetContext'ten okusaydık ekran "İptal" yazarken test
    // "Cancel" arardı ve test, kod doğruyken kırmızı olurdu.
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    // get(): her okunduğunda hesaplanır; Activity ancak test başlayınca hazır olduğu için alan olarak saklanamaz.
    private val context get() = composeRule.activity
    private val month = YearMonth.of(2026, 12)

    // Ekranı verilen paketle çizer. Oklara basma bu testlerde önemsiz, o yüzden boş { }.
    private fun showSummary(uiState: SummaryUiState) {
        composeRule.setContent {
            SmartExpenseTheme {
                SummaryScreen(
                    uiState = uiState,
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onBack = {},
                )
            }
        }
    }

    @Test
    fun shows_total_and_category_rows() {
        val summary = MonthlySummary(
            month = month,
            totalInKurus = 200_000,
            categories = listOf(
                CategoryTotal(Category.GROCERY, 150_000, 75, previousAmountInKurus = 150_000),
                CategoryTotal(Category.FOOD, 50_000, 25, previousAmountInKurus = 50_000),
            ),
            previousTotalInKurus = 200_000,
        )
        showSummary(SummaryUiState(summary, canGoNext = false, isLoading = false))

        composeRule.onNodeWithText(context.getString(R.string.summary_total, formatAmount(200_000)))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(Category.GROCERY.labelRes)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.summary_percent, 75)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(Category.FOOD.labelRes)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.summary_percent, 25)).assertIsDisplayed()
    }

    @Test
    fun empty_month_shows_empty_message() {
        val summary = MonthlySummary(month, 0L, emptyList(), 0L)
        showSummary(SummaryUiState(summary, canGoNext = false, isLoading = false))

        composeRule.onNodeWithText(context.getString(R.string.summary_empty)).assertIsDisplayed()
    }

    @Test
    fun shows_increase_and_new_labels() {
        val summary = MonthlySummary(
            month = month,
            totalInKurus = 2_200,
            categories = listOf(
                CategoryTotal(Category.GROCERY, 1_500, 68, previousAmountInKurus = 1_000),
                CategoryTotal(Category.TRANSPORT, 700, 32, previousAmountInKurus = 0),
            ),
            previousTotalInKurus = 1_000,
        )
        showSummary(SummaryUiState(summary, canGoNext = false, isLoading = false))

        // Market: 1000 -> 1500, fark +500 ve artış oku.
        composeRule.onNodeWithText(context.getString(R.string.summary_difference_up, formatDifference(500)))
            .assertIsDisplayed()
        // Ulaşım geçen ay yoktu: fark yerine "Yeni".
        composeRule.onNodeWithText(context.getString(R.string.summary_new)).assertIsDisplayed()
        // Toplam: 1000 -> 2200, fark +1200 (önekli toplam satırı ekranda tek kez geçer).
        composeRule.onNodeWithText(
            context.getString(
                R.string.summary_compare,
                context.getString(R.string.summary_difference_up, formatDifference(1_200)),
            ),
        ).assertIsDisplayed()
    }

    @Test
    fun empty_current_month_still_lists_previous_categories() {
        val summary = MonthlySummary(
            month = month,
            totalInKurus = 0L,
            categories = listOf(
                CategoryTotal(Category.FOOD, 0L, 0, previousAmountInKurus = 800),
            ),
            previousTotalInKurus = 800,
        )
        showSummary(SummaryUiState(summary, canGoNext = false, isLoading = false))

        composeRule.onNodeWithText(context.getString(R.string.summary_empty)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(Category.FOOD.labelRes)).assertIsDisplayed()
        // Düşüş: -800 ve aşağı ok (satırda).
        composeRule.onNodeWithText(context.getString(R.string.summary_difference_down, formatDifference(-800)))
            .assertIsDisplayed()
    }

    @Test
    fun category_rows_visible_in_short_landscape_like_space() {
        val summary = MonthlySummary(
            month = month,
            totalInKurus = 200_000,
            categories = listOf(
                CategoryTotal(Category.GROCERY, 150_000, 75, previousAmountInKurus = 100_000),
                CategoryTotal(Category.FOOD, 50_000, 25, previousAmountInKurus = 60_000),
            ),
            previousTotalInKurus = 160_000,
        )
        // Yatay telefon gibi kısa bir alan: üst çubuk, ay satırı, toplam ve halka grafik neredeyse
        // bütün yüksekliği doldurur. Ekran tek kaydırılabilir liste ise son satıra kaydırılıp ulaşılır.
        composeRule.setContent {
            SmartExpenseTheme {
                Box(Modifier.size(width = 800.dp, height = 360.dp)) {
                    SummaryScreen(
                        uiState = SummaryUiState(summary, canGoNext = false, isLoading = false),
                        onPreviousMonth = {},
                        onNextMonth = {},
                        onBack = {},
                    )
                }
            }
        }

        // hasScrollAction: kaydırılabilen düğüm (LazyColumn). Hiçbiri yoksa (ekran kaydırılamıyorsa) test kırılır.
        composeRule.onNode(hasScrollAction())
            .performScrollToNode(hasText(context.getString(Category.FOOD.labelRes)))
        composeRule.onNodeWithText(context.getString(Category.FOOD.labelRes)).assertIsDisplayed()
    }

    @Test
    fun next_arrow_disabled_when_canGoNext_is_false() {
        val summary = MonthlySummary(month, 0L, emptyList(), 0L)
        showSummary(SummaryUiState(summary, canGoNext = false, isLoading = false))

        composeRule.onNodeWithContentDescription(context.getString(R.string.summary_next_month_description))
            .assertIsNotEnabled()
    }
}
