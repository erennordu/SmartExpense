/*
 * SummaryScreenTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   SummaryScreen'i veritabanı olmadan, elle hazırlanmış SummaryUiState paketleriyle çizer ve kontrol eder:
 *     - toplam ve kategori satırları (ad, yüzde) görünüyor mu
 *     - harcamasız ayda "Bu ay harcama yok" yazısı çıkıyor mu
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
 *   - ui-test-junit4 kütüphanesi     -> createComposeRule
 *
 * Bu dosyayı kullananlar:
 *   - Uygulama kullanmıyor. Emülatör açıkken cihaz testleriyle birlikte çalışır.
 */
package com.eren.smartexpense.ui.summary

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.formatAmount
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class SummaryScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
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
                CategoryTotal(Category.GROCERY, 150_000, 75),
                CategoryTotal(Category.FOOD, 50_000, 25),
            ),
        )
        showSummary(SummaryUiState(summary, canGoNext = false, isLoading = false))

        composeRule.onNodeWithText(context.getString(R.string.summary_total, formatAmount(200_000)))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(Category.GROCERY.labelRes)).assertIsDisplayed()
        composeRule.onNodeWithText("%75").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(Category.FOOD.labelRes)).assertIsDisplayed()
        composeRule.onNodeWithText("%25").assertIsDisplayed()
    }

    @Test
    fun empty_month_shows_empty_message() {
        val summary = MonthlySummary(month, 0L, emptyList())
        showSummary(SummaryUiState(summary, canGoNext = false, isLoading = false))

        composeRule.onNodeWithText(context.getString(R.string.summary_empty)).assertIsDisplayed()
    }

    @Test
    fun next_arrow_disabled_when_canGoNext_is_false() {
        val summary = MonthlySummary(month, 0L, emptyList())
        showSummary(SummaryUiState(summary, canGoNext = false, isLoading = false))

        composeRule.onNodeWithContentDescription(context.getString(R.string.summary_next_month_description))
            .assertIsNotEnabled()
    }
}
