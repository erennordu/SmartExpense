/*
 * LanguageDialogTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   LanguageDialog'u cihazda çizer ve üç şeyi kontrol eder:
 *     - üç seçenek görünüyor ve sadece şu anki seçenek seçili
 *     - bir seçeneğe dokununca onSelect doğru seçenekle çağrılıyor
 *     - İptal'e basınca onDismiss çağrılıyor
 *
 * Ne işe yarar:
 *   Dil penceresi bozulursa (seçenek eksik, yanlış işaret, buton çalışmıyor) bunu yakalar.
 *   Yazılar koddan değil strings.xml'den okunur; bu yüzden test telefonun dili Türkçe de olsa
 *   İngilizce de olsa geçer.
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/language/LanguageDialog.kt ve LanguageOption.kt -> test edilen pencere
 *   - main/.../ui/theme/Theme.kt          -> SmartExpenseTheme
 *   - res/values/strings.xml (ve values-en) -> language_option_..., language_dialog_cancel
 *
 * Bu dosyayı kullananlar:
 *   - Uygulama kullanmıyor; emülatör açıkken cihaz testleriyle birlikte çalışıyor.
 */
package com.eren.smartexpense.ui.language

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LanguageDialogTest {

    // Neden createAndroidComposeRule<ComponentActivity>() ve composeRule.activity: beklenen metinleri ekranı
    // çizen Activity'den okuyoruz. Uygulama içi dil (ör. Türkçe) bu Activity'ye uygulanır; targetContext ise
    // telefonun dilini (ör. İngilizce) kullanır. targetContext'ten okusaydık ekran "İptal" yazarken test
    // "Cancel" arardı ve test, kod doğruyken kırmızı olurdu.
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    // get(): her okunduğunda hesaplanır; Activity ancak test başlayınca hazır olduğu için alan olarak saklanamaz.
    private val context get() = composeRule.activity
    private val systemText get() = context.getString(R.string.language_option_system)
    private val turkishText get() = context.getString(R.string.language_option_turkish)
    private val englishText get() = context.getString(R.string.language_option_english)
    private val cancelText get() = context.getString(R.string.language_dialog_cancel)

    @Test
    fun shows_three_options_with_current_selected() {
        composeRule.setContent {
            SmartExpenseTheme {
                LanguageDialog(current = LanguageOption.TURKISH, onSelect = {}, onDismiss = {})
            }
        }
        composeRule.onNodeWithText(systemText).assertIsDisplayed().assertIsNotSelected()
        composeRule.onNodeWithText(turkishText).assertIsDisplayed().assertIsSelected()
        composeRule.onNodeWithText(englishText).assertIsDisplayed().assertIsNotSelected()
    }

    @Test
    fun selecting_an_option_calls_onSelect() {
        var selected: LanguageOption? = null
        composeRule.setContent {
            SmartExpenseTheme {
                LanguageDialog(
                    current = LanguageOption.SYSTEM,
                    onSelect = { selected = it },
                    onDismiss = {},
                )
            }
        }
        composeRule.onNodeWithText(englishText).performClick()
        assertEquals(LanguageOption.ENGLISH, selected)
    }

    @Test
    fun cancel_calls_onDismiss() {
        var dismissed = false
        composeRule.setContent {
            SmartExpenseTheme {
                LanguageDialog(
                    current = LanguageOption.SYSTEM,
                    onSelect = {},
                    onDismiss = { dismissed = true },
                )
            }
        }
        composeRule.onNodeWithText(cancelText).performClick()
        assertTrue(dismissed)
    }
}
