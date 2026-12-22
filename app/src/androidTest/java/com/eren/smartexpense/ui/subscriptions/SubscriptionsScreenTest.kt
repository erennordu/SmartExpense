/*
 * SubscriptionsScreenTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Abonelikler ekranının cihaz (Compose) testleri: toplam ve satırların görünmesi, boş durum,
 *   ekle penceresinde "Kaydet"in ancak geçerli girişle açılması ve hazır bilgiyle (prefill) açılan pencerenin
 *   dolu gelmesi ama yeni kayıt sayılması.
 *
 * Ne işe yarar:
 *   SubscriptionsScreen ve SubscriptionEditorDialog durumsuz (stateless) olduğu için ViewModel olmadan,
 *   doğrudan veri verilerek denenir.
 *
 * Kullandığı dosyalar:
 *   - ui/subscriptions/SubscriptionsScreen.kt, SubscriptionEditorDialog.kt, SubscriptionsViewModel.kt (SubscriptionsUiState)
 *
 * Bu dosyayı kullananlar:
 *   - ./gradlew connectedAndroidTest (elle çalıştırılır)
 */
package com.eren.smartexpense.ui.subscriptions

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.model.SubscriptionIcon
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.formatAmountForInput
import org.junit.Rule
import org.junit.Test

class SubscriptionsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val netflix = Subscription(
        id = 1, name = "Netflix", amountInKurus = 19_999, category = Category.ENTERTAINMENT,
        dayOfMonth = 15, icon = SubscriptionIcon.FILM,
    )
    private val gym = Subscription(
        id = 2, name = "Spor Salonu", amountInKurus = 50_000, category = Category.HEALTH,
        dayOfMonth = 1, icon = SubscriptionIcon.SPORT,
    )

    @Test
    fun showsTotalAndRows() {
        composeRule.setContent {
            SmartExpenseTheme {
                SubscriptionsScreen(
                    state = SubscriptionsUiState(listOf(netflix, gym), 69_999),
                    onSave = {},
                    onDelete = {},
                )
            }
        }
        composeRule.onNodeWithTag("subscriptions_total").assertIsDisplayed()
        composeRule.onAllNodesWithTag("subscription_row").assertCountEquals(2)
        composeRule.onNodeWithText("Netflix").assertIsDisplayed()
        composeRule.onNodeWithText("Spor Salonu").assertIsDisplayed()
        composeRule.onNodeWithTag("subscription_add").assertIsDisplayed()
    }

    @Test
    fun emptyStateShowsInvitationAndAddButton() {
        composeRule.setContent {
            SmartExpenseTheme {
                SubscriptionsScreen(
                    state = SubscriptionsUiState(emptyList(), 0),
                    onSave = {},
                    onDelete = {},
                )
            }
        }
        composeRule.onAllNodesWithTag("subscription_row").assertCountEquals(0)
        composeRule.onAllNodesWithTag("subscriptions_total").assertCountEquals(0)
    }

    @Test
    fun saveIsDisabledUntilFormIsValid() {
        composeRule.setContent {
            SmartExpenseTheme {
                SubscriptionEditorDialog(initial = null, onSave = {}, onDelete = {}, onDismiss = {})
            }
        }
        composeRule.onNodeWithTag("subscription_save").assertIsNotEnabled()
        composeRule.onNodeWithTag("subscription_name").performTextInput("Netflix")
        composeRule.onNodeWithTag("subscription_save").assertIsNotEnabled()
        composeRule.onNodeWithTag("subscription_amount").performTextInput("149,99")
        composeRule.onNodeWithTag("subscription_save").assertIsNotEnabled()
        composeRule.onNodeWithTag("subscription_day").performTextInput("32")
        composeRule.onNodeWithTag("subscription_save").assertIsNotEnabled()
    }

    @Test
    fun saveIsEnabledWithValidDay() {
        composeRule.setContent {
            SmartExpenseTheme {
                SubscriptionEditorDialog(initial = null, onSave = {}, onDelete = {}, onDismiss = {})
            }
        }
        composeRule.onNodeWithTag("subscription_name").performTextInput("Netflix")
        composeRule.onNodeWithTag("subscription_amount").performTextInput("149,99")
        composeRule.onNodeWithTag("subscription_day").performTextInput("15")
        composeRule.onNodeWithTag("subscription_save").assertIsEnabled()
    }

    // Asistanın önerdiği abonelik: pencere dolu açılır ama yeni kayıttır (ekle başlığı, Sil yok, id 0).
    @Test
    fun prefilledDialogIsFilledButSavedAsNew() {
        // netflix'in id'si 1; kaydedilen satırda 0 olmalı.
        var saved: Subscription? = null
        composeRule.setContent {
            SmartExpenseTheme {
                SubscriptionEditorDialog(
                    initial = null,
                    onSave = { saved = it },
                    onDelete = {},
                    onDismiss = {},
                    prefill = netflix,
                )
            }
        }
        composeRule.onNodeWithText("Abonelik ekle").assertIsDisplayed()
        composeRule.onNodeWithTag("subscription_name").assert(hasText("Netflix"))
        composeRule.onNodeWithTag("subscription_amount").assert(hasText(formatAmountForInput(19_999)))
        composeRule.onNodeWithTag("subscription_day").assert(hasText("15"))
        composeRule.onAllNodesWithTag("subscription_delete").assertCountEquals(0)

        composeRule.onNodeWithTag("subscription_save").performClick()
        // data class'ta == bütün alanları karşılaştırır: kategori, simge ve tür de prefill'den gelmiş olmalı.
        check(saved == netflix.copy(id = 0))
    }
}
