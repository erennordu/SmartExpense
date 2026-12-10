/*
 * AboutScreenTest.kt
 * ------------------------------------------------------------
 * Ne yapar: AboutScreen'i cihazda çizer; sürüm adı ve geliştirici adı görünüyor mu, lisanslar satırına
 * dokununca onOpenLicenses çağrılıyor mu kontrol eder. Emülatör açıkken cihaz testleriyle çalışır.
 * Kullandığı dosyalar: main/.../ui/about/AboutScreen.kt, ui/theme/Theme.kt, res strings_about.xml
 */
package com.eren.smartexpense.ui.about

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.BuildConfig
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AboutScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun about_showsVersionAndDeveloper() {
        composeRule.setContent { SmartExpenseTheme { AboutScreen(onBack = {}, onOpenLicenses = {}) } }
        composeRule.onNodeWithText(BuildConfig.VERSION_NAME, substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Eren Ordu", substring = true).assertIsDisplayed()
    }

    @Test
    fun about_licensesRow_callsOnOpenLicenses() {
        var opened = false
        composeRule.setContent { SmartExpenseTheme { AboutScreen(onBack = {}, onOpenLicenses = { opened = true }) } }
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.about_licenses)).performClick()
        assertTrue(opened)
    }
}
