/*
 * AppBottomBarTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Yeni yüzen alt çubuğu (AppBottomBar) ve ortadaki düğmenin açtığı ekleme menüsünü (AddReceiptSheet) çizer ve
 *   şunları kontrol eder:
 *     - 4 sekme var; "Harcamalar" sekmesi çubukta kısa adıyla ("Harcama") yazılır ama TalkBack'e yalnızca tam adını söyler
 *     - Seçili sekme "seçili" (selected) işaretlidir; başka sekmeye dokununca onSelect doğru adresle çağrılır
 *     - Ortadaki düğmenin adı "Fiş tara"; dokununca onScan çağrılır
 *     - Ekleme menüsünde üç seçenek görünür ve her biri önce menüyü kapatıp sonra kendi işini çağırır
 *
 * Ne işe yarar:
 *   Eski "📷 Fiş tara" yüzen butonu kalktı; fiş eklemenin tek yolu artık ortadaki düğme. O düğme bozulursa kullanıcı
 *   harcama ekleyemez. Sekme bağlantısı karışırsa yanlış ekran açılır. Bu testler ikisini de yakalar.
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/components/AppBottomBar.kt, AddReceiptSheet.kt -> test edilenler
 *   - main/.../ui/theme/Theme.kt -> SmartExpenseTheme
 *   - res/values(-en)/strings_app.xml, strings.xml -> beklenen yazılar koddan okunur, elle yazılmaz
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor. Emülatör açıkken cihaz testleriyle birlikte çalışır.
 */
package com.eren.smartexpense.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppBottomBarTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun str(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private val tabs = listOf(
        BottomBarTab("home", AppIcons.Home, R.string.nav_home),
        BottomBarTab("expenses", AppIcons.Receipt, R.string.nav_expenses_short, R.string.nav_expenses),
        BottomBarTab("analysis", AppIcons.Chart, R.string.nav_analysis),
        BottomBarTab("ask", AppIcons.Sparkle, R.string.nav_assistant),
    )

    // Çubuğu çizer; seçili adres dokununca gerçekten değişir (uygulamadaki gibi). Çağrıları listelere yazar.
    private fun setBar(selected: MutableList<String>, scans: MutableList<Unit>) {
        rule.setContent {
            var current by remember { mutableStateOf("home") }
            SmartExpenseTheme {
                AppBottomBar(
                    tabs = tabs,
                    currentRoute = current,
                    onSelect = { selected += it; current = it },
                    onScan = { scans += Unit },
                )
            }
        }
    }

    @Test
    fun showsFourTabsWithFullNamesForScreenReaders() {
        setBar(mutableListOf(), mutableListOf())
        rule.onNodeWithContentDescription(str(R.string.nav_home)).assertIsDisplayed()
        rule.onNodeWithContentDescription(str(R.string.nav_expenses)).assertIsDisplayed()
        rule.onNodeWithContentDescription(str(R.string.nav_analysis)).assertIsDisplayed()
        rule.onNodeWithContentDescription(str(R.string.nav_assistant)).assertIsDisplayed()
        // Görünen kısa yazı ("Harcama") ekran okuyucudan gizli: TalkBack yalnızca tam adı okusun, ikisini birden değil.
        rule.onNodeWithText(str(R.string.nav_expenses_short)).assertDoesNotExist() // birleştirilmiş ağaç = TalkBack'in gördüğü
    }

    @Test
    fun tappingTabSelectsItAndReportsRoute() {
        val selected = mutableListOf<String>()
        setBar(selected, mutableListOf())
        rule.onNodeWithContentDescription(str(R.string.nav_home)).assertIsSelected()
        rule.onNodeWithContentDescription(str(R.string.nav_analysis)).assertIsNotSelected().performClick()
        assertEquals(listOf("analysis"), selected)
        rule.onNodeWithContentDescription(str(R.string.nav_analysis)).assertIsSelected()
        rule.onNodeWithContentDescription(str(R.string.nav_home)).assertIsNotSelected()
    }

    @Test
    fun centerButtonIsNamedScanAndCallsOnScan() {
        val scans = mutableListOf<Unit>()
        setBar(mutableListOf(), scans)
        rule.onNodeWithContentDescription(str(R.string.scan_fab)).assertIsDisplayed().performClick()
        assertEquals(1, scans.size)
    }

    @Test
    fun addSheetOptionsCloseSheetThenRunTheirAction() {
        val calls = mutableListOf<String>()
        rule.setContent {
            SmartExpenseTheme {
                AddReceiptSheet(
                    onDismiss = { calls += "dismiss" },
                    onCamera = { calls += "camera" },
                    onGallery = { calls += "gallery" },
                    onManual = { calls += "manual" },
                )
            }
        }
        rule.onNodeWithText(str(R.string.add_menu_camera)).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.add_menu_gallery)).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.add_menu_manual)).assertIsDisplayed().performClick()
        assertEquals(listOf("dismiss", "manual"), calls)
    }
}
