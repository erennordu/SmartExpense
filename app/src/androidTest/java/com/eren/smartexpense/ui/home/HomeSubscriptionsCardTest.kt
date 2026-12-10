/*
 * HomeSubscriptionsCardTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfadaki Abonelikler kartını (HomeSubscriptionsCard) sahte aboneliklerle çizer ve kontrol eder:
 *     - 4 abonelik verilince sadece en yakın 3 ödeme satırı görünür, etiketleri doğrudur
 *       (Bugün, Yarın, "3 gün sonra"); dördüncü (uzak) abonelik görünmez
 *     - abonelik yokken davet yazısı ve "Abonelik ekle" düğmesi görünür; düğme onAdd'i çağırır
 *     - tutarlar gizliyken (LocalAmountsHidden = true) gerçek tutar yazılmaz
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/home/HomeSubscriptionsCard.kt -> test edilen kart
 *   - res/values/strings_home_subscriptions.xml -> beklenen yazılar koddan okunur
 *
 * Bu dosyayı kullanan: uygulama kullanmıyor; cihaz/emülatör testi (androidTest).
 */
package com.eren.smartexpense.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.formatAmount
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class HomeSubscriptionsCardTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    // Sabit "bugün": 10 Aralık 2026 (Perşembe). Ödeme günleri buna göre seçildi.
    private val today = LocalDate.of(2026, 12, 10)

    private fun sub(name: String, day: Int, kurus: Long = 10000L, installments: Int? = null) = Subscription(
        id = day.toLong(),
        name = name,
        amountInKurus = kurus,
        category = Category.BILLS,
        dayOfMonth = day,
        remainingInstallments = installments,
    )

    private fun string(id: Int, vararg args: Any) = rule.activity.getString(id, *args)

    private fun show(subs: List<Subscription>, hidden: Boolean = false, onAdd: () -> Unit = {}) {
        rule.setContent {
            SmartExpenseTheme {
                CompositionLocalProvider(LocalAmountsHidden provides hidden) {
                    HomeSubscriptionsCard(subscriptions = subs, today = today, onSeeAll = {}, onAdd = onAdd)
                }
            }
        }
    }

    @Test
    fun showsThreeNearestWithTags() {
        show(
            listOf(
                sub("Gym", 13, installments = 3), // 3 gün sonra
                sub("Netflix", 10), // bugün
                sub("Spotify", 11), // yarın
                sub("Cloud", 25), // uzak: ilk 3'e girmez
            ),
        )
        rule.onAllNodesWithTag("home_upcoming_row").assertCountEquals(3)
        rule.onNodeWithText(string(R.string.home_subs_tag_today)).assertIsDisplayed()
        rule.onNodeWithText(string(R.string.home_subs_tag_tomorrow)).assertIsDisplayed()
        rule.onNodeWithText(string(R.string.home_subs_tag_days, 3)).assertIsDisplayed()
        rule.onAllNodesWithText("Cloud").assertCountEquals(0)
        rule.onNodeWithText(rule.activity.resources.getQuantityString(R.plurals.subs_installments_left, 3, 3))
            .assertIsDisplayed()
    }

    @Test
    fun emptyShowsInvitationAndAddButton() {
        var added = false
        show(emptyList(), onAdd = { added = true })
        rule.onNodeWithText(string(R.string.home_subs_empty_message)).assertIsDisplayed()
        rule.onNodeWithTag("home_subscriptions_add").performClick()
        assertTrue(added)
    }

    @Test
    fun hiddenAmountsDoNotShowRealAmount() {
        show(listOf(sub("Netflix", 10, kurus = 14999L)), hidden = true)
        rule.onAllNodesWithText(formatAmount(14999L), substring = true).assertCountEquals(0)
    }
}
