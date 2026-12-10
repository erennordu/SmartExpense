/*
 * ThemeDialogTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   ThemeDialog'u cihazda çizer ve dört şeyi kontrol eder:
 *     - üç seçenek görünüyor ve sadece şu anki seçenek seçili
 *     - bir seçeneğe dokununca onSelect doğru seçenekle çağrılıyor
 *     - zaten seçili olana dokununca da onSelect o değerle çağrılıyor
 *     - İptal'e basınca onDismiss çağrılıyor
 *
 * Ne işe yarar:
 *   Görünüm penceresi bozulursa (seçenek eksik, yanlış işaret, buton çalışmıyor) bunu yakalar.
 *   Yazılar koddan değil strings.xml'den okunur; bu yüzden test telefonun dili Türkçe de olsa
 *   İngilizce de olsa geçer.
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/settings/ThemeDialog.kt -> test edilen pencere
 *   - main/.../data/settings/ThemeMode.kt -> seçenekler
 *   - main/.../ui/theme/Theme.kt          -> SmartExpenseTheme
 *   - res/values/strings.xml (ve values-en) -> theme_option_..., language_dialog_cancel
 *
 * Bu dosyayı kullananlar:
 *   - Uygulama kullanmıyor; emülatör açıkken cihaz testleriyle birlikte çalışıyor.
 */
package com.eren.smartexpense.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.R
import com.eren.smartexpense.data.settings.ThemeMode
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ThemeDialogTest {

    // Metinler composeRule.activity'den okunur (LanguageDialogTest'teki gerekçe aynı: uygulama içi dil
    // Activity'ye uygulanır, targetContext'e değil).
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val context get() = composeRule.activity
    private val systemText get() = context.getString(R.string.theme_option_system)
    private val lightText get() = context.getString(R.string.theme_option_light)
    private val darkText get() = context.getString(R.string.theme_option_dark)
    private val cancelText get() = context.getString(R.string.language_dialog_cancel)

    @Test
    fun shows_three_options_with_current_selected() {
        composeRule.setContent {
            SmartExpenseTheme {
                ThemeDialog(current = ThemeMode.DARK, onSelect = {}, onDismiss = {})
            }
        }
        composeRule.onNodeWithText(systemText).assertIsDisplayed().assertIsNotSelected()
        composeRule.onNodeWithText(lightText).assertIsDisplayed().assertIsNotSelected()
        composeRule.onNodeWithText(darkText).assertIsDisplayed().assertIsSelected()
    }

    @Test
    fun clicking_option_reports_it() {
        var selected: ThemeMode? = null
        composeRule.setContent {
            SmartExpenseTheme {
                ThemeDialog(current = ThemeMode.SYSTEM, onSelect = { selected = it }, onDismiss = {})
            }
        }
        composeRule.onNodeWithText(lightText).performClick()
        assertEquals(ThemeMode.LIGHT, selected)
    }

    @Test
    fun clicking_current_option_reports_it() {
        var selected: ThemeMode? = null
        composeRule.setContent {
            SmartExpenseTheme {
                ThemeDialog(current = ThemeMode.DARK, onSelect = { selected = it }, onDismiss = {})
            }
        }
        composeRule.onNodeWithText(darkText).performClick()
        assertEquals(ThemeMode.DARK, selected)
    }

    @Test
    fun cancel_dismisses() {
        var dismissed = false
        composeRule.setContent {
            SmartExpenseTheme {
                ThemeDialog(current = ThemeMode.SYSTEM, onSelect = {}, onDismiss = { dismissed = true })
            }
        }
        composeRule.onNodeWithText(cancelText).performClick()
        assertTrue(dismissed)
    }
}
