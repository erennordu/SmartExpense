/*
 * SettingsScreenTest.kt
 * ------------------------------------------------------------
 * Ne yapar: Ayarlar sayfasını (SettingsScreen) cihazda dener: yeşil yuvarlağa dokununca onPickAccent(GREEN)
 *   çağrılır; "Tüm verileri sil" önce onay penceresi açar ve yalnızca onay düğmesi onDeleteAllData'yı çağırır.
 * Kim çağırır: ./gradlew connectedDebugAndroidTest (emülatör/telefon gerekir).
 * Ne çağırır: SettingsScreen
 */
package com.eren.smartexpense.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.R
import com.eren.smartexpense.data.settings.AccentColor
import com.eren.smartexpense.data.settings.AppSettings
import com.eren.smartexpense.ui.language.LanguageOption
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val context get() = composeRule.activity

    private var pickedAccent: AccentColor? = null
    private var deleteCalls = 0

    private fun showScreen() {
        composeRule.setContent {
            SmartExpenseTheme {
                SettingsScreen(
                    settings = AppSettings(),
                    currentLanguage = LanguageOption.SYSTEM,
                    onBack = {},
                    onPickTheme = {},
                    onPickAccent = { pickedAccent = it },
                    onPickLanguage = {},
                    onSaveBudget = {},
                    onSetAmountsHidden = {},
                    onExportCsv = { true },
                    onDeleteAllData = { deleteCalls++ },
                    onShowOnboarding = {},
                )
            }
        }
    }

    @Test
    fun tappingGreenDot_callsOnPickAccentWithGreen() {
        showScreen()
        composeRule.onNodeWithContentDescription(context.getString(R.string.settings_accent_green)).performClick()
        assertEquals(AccentColor.GREEN, pickedAccent)
    }

    @Test
    fun deleteRow_showsConfirmDialog_andOnlyConfirmDeletes() {
        showScreen()
        composeRule.onNodeWithText(context.getString(R.string.settings_delete_all)).performScrollTo().performClick()
        composeRule.onNodeWithText(context.getString(R.string.settings_delete_all_message)).assertIsDisplayed()
        assertEquals(0, deleteCalls)

        // Vazgeç: silme çağrılmaz.
        composeRule.onNodeWithText(context.getString(R.string.settings_delete_all_cancel)).performClick()
        assertEquals(0, deleteCalls)

        // Tekrar aç ve onayla: tam bir kez çağrılır.
        composeRule.onNodeWithText(context.getString(R.string.settings_delete_all)).performScrollTo().performClick()
        composeRule.onNodeWithText(context.getString(R.string.settings_delete_all_confirm)).performClick()
        assertEquals(1, deleteCalls)
    }
}
