/*
 * IncomePresetsTest.kt
 * ------------------------------------------------------------
 * Ne yapar: Gelir ekleme penceresindeki hazır ad düğmelerini (Maaş, Kira geliri...) cihazda dener:
 *   - düğmeye dokununca ad kutusu dolar, kullanıcı yine kendi adını yazabilir,
 *   - "Tek seferlik"e geçince o türün düğmeleri görünür,
 *   - düzenlemede hazır düğmeler görünmez.
 * Kim çağırır: ./gradlew connectedDebugAndroidTest (emülatör/telefon gerekir).
 * Ne çağırır: IncomeEditorDialog (ui/income/IncomeEditorDialog.kt)
 */
package com.eren.smartexpense.ui.income

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.RecurringIncome
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IncomePresetsTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun presets(id: Int): Array<String> = composeRule.activity.resources.getStringArray(id)

    private fun show(existing: RecurringIncome? = null) {
        composeRule.setContent {
            SmartExpenseTheme {
                IncomeEditorDialog(
                    initialRecurring = existing,
                    initialOneTime = null,
                    onSaveRecurring = {},
                    onSaveOneTime = {},
                    onDeleteRecurring = {},
                    onDeleteOneTime = {},
                    onDismiss = {},
                )
            }
        }
    }

    @Test
    fun presetFillsName_andNameStaysEditable() {
        show()
        val salary = presets(R.array.income_presets_recurring).first()
        composeRule.onNodeWithText(salary).performClick()
        composeRule.onNodeWithTag("income_name").assertTextContains(salary)
        // Kendi adını yazabilir: önce temizle, sonra yaz.
        composeRule.onNodeWithTag("income_name").performTextClearance()
        composeRule.onNodeWithTag("income_name").performTextInput("Freelance")
        composeRule.onNodeWithTag("income_name").assertTextContains("Freelance")
    }

    @Test
    fun oneTimeShowsItsOwnPresets() {
        show()
        composeRule.onNodeWithTag("income_type_one_time").performClick()
        val oneTime = presets(R.array.income_presets_one_time).first()
        composeRule.onNodeWithText(oneTime).assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("income_name").assertTextContains(oneTime)
        composeRule.onNodeWithText(presets(R.array.income_presets_recurring).first()).assertDoesNotExist()
    }

    @Test
    fun editingShowsNoPresets() {
        show(RecurringIncome(id = 1, name = "Özel gelir", amountInKurus = 100_00, dayOfMonth = 5))
        composeRule.onNodeWithText(presets(R.array.income_presets_recurring).first()).assertDoesNotExist()
    }
}
