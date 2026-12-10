/*
 * OnboardingScreenTest.kt
 * ------------------------------------------------------------
 * Ne yapar: OnboardingScreen'i cihazda çizer ve kontrol eder:
 *   - ilk sayfanın başlığı görünüyor
 *   - "Atla" onFinish'i çağırıyor
 *   - 3 kez sola kaydırınca son sayfada "Başla" çıkıyor ve tıklayınca onFinish tam bir kez çağrılıyor
 * Düğmeler ve başlıklar dilden bağımsız olsun diye testTag ile bulunur.
 * Kullandığı dosyalar: main/.../ui/onboarding/OnboardingScreen.kt, ui/theme/Theme.kt
 * Bu dosyayı kullananlar: Uygulama kullanmıyor; emülatör açıkken cihaz testleriyle çalışır.
 */
package com.eren.smartexpense.ui.onboarding

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnboardingScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun show(onFinish: () -> Unit) {
        rule.setContent { SmartExpenseTheme { OnboardingScreen(onFinish = onFinish) } }
    }

    @Test
    fun onboarding_firstPageTitleShown() {
        show {}
        rule.onNodeWithTag(ONBOARDING_PAGE_TITLE_TAG_PREFIX + 0).assertIsDisplayed()
    }

    @Test
    fun onboarding_skipCallsFinish() {
        var finished = 0
        show { finished++ }
        rule.onNodeWithTag(ONBOARDING_SKIP_TAG).performClick()
        assertEquals(1, finished)
    }

    @Test
    fun onboarding_lastPageShowsStart() {
        var finished = 0
        show { finished++ }
        repeat(3) {
            rule.onNodeWithTag(ONBOARDING_PAGER_TAG).performTouchInput { swipeLeft() }
            rule.waitForIdle()
        }
        rule.onNodeWithTag(ONBOARDING_START_TAG).assertIsDisplayed()
        rule.onNodeWithTag(ONBOARDING_START_TAG).performClick()
        assertEquals(1, finished)
    }
}
