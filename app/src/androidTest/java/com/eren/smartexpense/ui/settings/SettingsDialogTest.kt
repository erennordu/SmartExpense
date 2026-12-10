/*
 * SettingsDialogTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   SettingsDialog'u cihazda çizer ve dört şeyi kontrol eder:
 *     - "Dil" ve "Görünüm" satırları ile o anki değerleri (Türkçe, Koyu) görünüyor
 *     - Dil satırına dokununca onOpenLanguage çağrılıyor
 *     - Görünüm satırına dokununca onOpenTheme çağrılıyor
 *     - Kapat'a basınca onDismiss çağrılıyor
 *
 * Ne işe yarar:
 *   Ayarlar penceresi bozulursa (satır eksik, yanlış değer, dokunma çalışmıyor) bunu yakalar.
 *   Yazılar strings.xml'den okunur; bu yüzden test telefonun dilinden bağımsız geçer.
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/settings/SettingsDialog.kt -> test edilen pencere
 *   - main/.../ui/language/LanguageOption.kt, data/settings/ThemeMode.kt -> gösterilen değerler
 *   - main/.../ui/theme/Theme.kt             -> SmartExpenseTheme
 *   - res/values/strings.xml (ve values-en)  -> settings_dialog_..., language_dialog_title, theme_...
 *
 * Bu dosyayı kullananlar:
 *   - Uygulama kullanmıyor; emülatör açıkken cihaz testleriyle birlikte çalışıyor.
 */
package com.eren.smartexpense.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.R
import com.eren.smartexpense.data.settings.ThemeMode
import com.eren.smartexpense.ui.language.LanguageOption
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsDialogTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val context get() = composeRule.activity
    private val languageTitle get() = context.getString(R.string.language_dialog_title)
    private val turkishText get() = context.getString(R.string.language_option_turkish)
    private val themeTitle get() = context.getString(R.string.theme_dialog_title)
    private val darkText get() = context.getString(R.string.theme_option_dark)
    private val closeText get() = context.getString(R.string.settings_dialog_close)

    @Test
    fun shows_rows_with_current_values() {
        composeRule.setContent {
            SmartExpenseTheme {
                SettingsDialog(
                    currentLanguage = LanguageOption.TURKISH,
                    currentTheme = ThemeMode.DARK,
                    onOpenLanguage = {},
                    onOpenTheme = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.onNodeWithText(languageTitle).assertIsDisplayed()
        composeRule.onNodeWithText(turkishText).assertIsDisplayed()
        composeRule.onNodeWithText(themeTitle).assertIsDisplayed()
        composeRule.onNodeWithText(darkText).assertIsDisplayed()
    }

    @Test
    fun language_row_opens_language() {
        var opened = false
        composeRule.setContent {
            SmartExpenseTheme {
                SettingsDialog(
                    currentLanguage = LanguageOption.TURKISH,
                    currentTheme = ThemeMode.DARK,
                    onOpenLanguage = { opened = true },
                    onOpenTheme = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.onNodeWithText(languageTitle).performClick()
        assertTrue(opened)
    }

    @Test
    fun theme_row_opens_theme() {
        var opened = false
        composeRule.setContent {
            SmartExpenseTheme {
                SettingsDialog(
                    currentLanguage = LanguageOption.TURKISH,
                    currentTheme = ThemeMode.DARK,
                    onOpenLanguage = {},
                    onOpenTheme = { opened = true },
                    onDismiss = {},
                )
            }
        }
        composeRule.onNodeWithText(themeTitle).performClick()
        assertTrue(opened)
    }

    @Test
    fun close_dismisses() {
        var dismissed = false
        composeRule.setContent {
            SmartExpenseTheme {
                SettingsDialog(
                    currentLanguage = LanguageOption.TURKISH,
                    currentTheme = ThemeMode.DARK,
                    onOpenLanguage = {},
                    onOpenTheme = {},
                    onDismiss = { dismissed = true },
                )
            }
        }
        composeRule.onNodeWithText(closeText).performClick()
        assertTrue(dismissed)
    }
}
