/*
 * StatesTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Üç durum ekranını (boş durum, kamera tanıtımı, fiş okuma hata sayfası) tek tek çizer ve şunları kontrol eder:
 *     - EmptyStateView: ana ve ikinci butona basınca doğru callback çağrılıyor; footer verilince görünüyor
 *     - CameraIntroScreen: 4 eylemin (Kamerayı aç, Şimdi değil, Galeriden seç, Elle gir) her biri kendi callback'ini çağırıyor;
 *       ✕ (kapat) de "Şimdi değil" ile aynı callback'i çağırıyor
 *     - CameraIntroScreen'de "izin" / "permission" sözcüğü geçmiyor (uygulama izin istemez)
 *     - ScanErrorSheet: Geri tuşu onDismiss'i çağırıyor
 *     - ScanErrorSheet: NETWORK'te "Sonra oku" var, UNREADABLE'da yok; UNREADABLE'da 3 ipucu görünüyor,
 *       NETWORK'te ipucu yok; her hata türünün başlığı doğru
 *
 * Ne işe yarar:
 *   Butonlar yanlış callback'e bağlanırsa ya da "Sonra oku" yanlış hatada çıkarsa kullanıcı çıkmaza girer.
 *   Bu testler o hataları yakalar. Compose testi ekranı çizip yazıları arayabildiği için cihazda/emülatörde
 *   çalışır (androidTest/ klasörü).
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/states/StateViews.kt, CameraIntroScreen.kt, ScanErrorSheet.kt -> test edilen ekranlar
 *   - main/.../ui/scan/ReceiptScanState.kt -> ScanErrorKind
 *   - main/.../ui/theme/Theme.kt           -> SmartExpenseTheme
 *   - res/values/strings_states.xml, strings_app.xml, strings.xml -> beklenen yazılar koddan okunur, elle yazılmaz
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor. Emülatör açıkken cihaz testleriyle birlikte çalışır.
 */
package com.eren.smartexpense.ui.states

import com.eren.smartexpense.ui.components.AppIcons
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.eren.smartexpense.R
import com.eren.smartexpense.data.receipt.UnreadableReason
import com.eren.smartexpense.ui.scan.ScanErrorKind
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StatesTest {

    // Beklenen yazıları ekranı çizen Activity'den okuyoruz (uygulama içi dil o Activity'ye uygulanır).
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun str(id: Int) = composeRule.activity.getString(id)

    // ---------- EmptyStateView ----------

    @Test
    fun emptyState_buttonsCallTheirCallbacks_andFooterShows() {
        var primary = 0
        var secondary = 0
        composeRule.setContent {
            SmartExpenseTheme {
                EmptyStateView(
                    icon = AppIcons.Receipt,
                    title = "Başlık",
                    message = "Açıklama",
                    primaryLabel = "Ana buton",
                    onPrimary = { primary++ },
                    secondaryLabel = "İkinci buton",
                    onSecondary = { secondary++ },
                    footer = "Alt not",
                )
            }
        }
        composeRule.onNodeWithText("Alt not").assertIsDisplayed()
        composeRule.onNodeWithText("Ana buton").performClick()
        composeRule.onNodeWithText("İkinci buton").performClick()
        assertEquals(1, primary)
        assertEquals(1, secondary)
    }

    // ---------- CameraIntroScreen ----------

    @Test
    fun cameraIntro_fourActionsCallTheirCallbacks() {
        val calls = mutableListOf<String>()
        composeRule.setContent {
            SmartExpenseTheme {
                CameraIntroScreen(
                    onOpenCamera = { calls += "camera" },
                    onNotNow = { calls += "notNow" },
                    onPickGallery = { calls += "gallery" },
                    onManual = { calls += "manual" },
                )
            }
        }
        // Ekran kaydırılabilir olduğu için aşağıdaki düğmelere basmadan önce performScrollTo ile görünür yapılır.
        composeRule.onNodeWithText(str(R.string.camera_intro_open)).performScrollTo().performClick()
        composeRule.onNodeWithText(str(R.string.camera_intro_not_now)).performScrollTo().performClick()
        composeRule.onNodeWithText(str(R.string.add_menu_gallery), substring = true).performScrollTo().performClick()
        composeRule.onNodeWithText(str(R.string.add_menu_manual), substring = true).performScrollTo().performClick()
        composeRule.onNodeWithContentDescription(str(R.string.camera_intro_close_description)).performClick()
        assertEquals(listOf("camera", "notNow", "gallery", "manual", "notNow"), calls)
    }

    @Test
    fun cameraIntro_showsTitleAndAlternativesNote() {
        composeRule.setContent {
            SmartExpenseTheme { CameraIntroScreen({}, {}, {}, {}) }
        }
        composeRule.onNodeWithText(str(R.string.camera_intro_title)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.camera_intro_alternatives)).performScrollTo().assertIsDisplayed()
    }

    // Kamera tanıtımı izin istemez (sistem kamera uygulaması kullanılıyor); "izin" / "permission" geçmemeli.
    @Test
    fun cameraIntro_hasNoPermissionWording() {
        composeRule.setContent {
            SmartExpenseTheme { CameraIntroScreen({}, {}, {}, {}) }
        }
        composeRule.onNodeWithText("izin", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("permission", substring = true, ignoreCase = true).assertDoesNotExist()
    }

    // ---------- ScanErrorSheet ----------

    private fun showSheet(kind: ScanErrorKind, onLater: (() -> Unit)?) {
        composeRule.setContent {
            SmartExpenseTheme {
                ScanErrorSheet(kind = kind, onRetake = {}, onManual = {}, onLater = onLater, onDismiss = {})
            }
        }
    }

    @Test
    fun errorSheet_network_showsReadLater_andNoTips() {
        var later = 0
        showSheet(ScanErrorKind.NETWORK, onLater = { later++ })
        composeRule.onNodeWithText(str(R.string.scan_error_title_network)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.scan_error_later), substring = true).performClick()
        assertEquals(1, later)
        composeRule.onNodeWithText(str(R.string.scan_error_tip_light)).assertDoesNotExist()
    }

    @Test
    fun errorSheet_unreadable_hasNoReadLater_andShowsThreeTips() {
        showSheet(ScanErrorKind.UNREADABLE, onLater = null)
        composeRule.onNodeWithText(str(R.string.scan_error_title_unreadable)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.scan_error_later), substring = true).assertDoesNotExist()
        composeRule.onNodeWithText(str(R.string.scan_error_tip_light)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.scan_error_tip_flat)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.scan_error_tip_frame)).assertIsDisplayed()
    }

    @Test
    fun errorSheet_darkReason_showsDarkSubtitleAndTips() {
        composeRule.setContent {
            SmartExpenseTheme {
                ScanErrorSheet(
                    kind = ScanErrorKind.UNREADABLE,
                    reason = UnreadableReason.DARK,
                    onRetake = {}, onManual = {}, onLater = null, onDismiss = {},
                )
            }
        }
        composeRule.onNodeWithText(str(R.string.scan_error_reason_dark)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.scan_error_tip_light)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.scan_error_tip_flat)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.scan_error_tip_frame)).assertIsDisplayed()
    }

    // Geri tuşu sayfayı kapatma isteği olarak gelir; onDismiss çağrılmalı.
    @Test
    fun errorSheet_backPressCallsOnDismiss() {
        var dismissed = 0
        composeRule.setContent {
            SmartExpenseTheme {
                ScanErrorSheet(
                    kind = ScanErrorKind.NETWORK,
                    onRetake = {},
                    onManual = {},
                    onLater = null,
                    onDismiss = { dismissed++ },
                )
            }
        }
        composeRule.onNodeWithText(str(R.string.scan_error_title_network)).assertIsDisplayed()
        // Neden Espresso.pressBack() değil: sayfa (bottom sheet) kendi ayrı penceresinde açılır. Espresso geri
        // tuşuna basmadan önce "odaktaki pencere"yi arar; yavaş emülatörde sayfa henüz odağı almadan Activity'nin
        // penceresini seçip 10 sn odak bekliyor ve test bazen düşüyordu (RootViewWithoutFocusException).
        // waitForIdle: sayfanın açılış animasyonu bitsin. sendKeyDownUpSync: geri tuşunu doğrudan sisteme gönderir;
        // tuş, o an odakta olan pencereye (sayfaya) gider. Pencere seçme/bekleme adımı yok, bu yüzden kararlı.
        composeRule.waitForIdle()
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        // waitUntil: kapanma isteği gelene kadar en fazla 5 sn bekler (sabit bir süre uyumaktan daha güvenli).
        composeRule.waitUntil(timeoutMillis = 5_000) { dismissed > 0 }
        assertEquals(1, dismissed)
    }

    @Test
    fun errorSheet_retakeAndManualCallTheirCallbacks() {
        val calls = mutableListOf<String>()
        composeRule.setContent {
            SmartExpenseTheme {
                ScanErrorSheet(
                    kind = ScanErrorKind.NO_API_KEY,
                    onRetake = { calls += "retake" },
                    onManual = { calls += "manual" },
                    onLater = null,
                    onDismiss = {},
                )
            }
        }
        composeRule.onNodeWithText(str(R.string.scan_error_title_no_key)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.scan_error_retake), substring = true).performClick()
        composeRule.onNodeWithText(str(R.string.add_menu_manual), substring = true).performClick()
        assertEquals(listOf("retake", "manual"), calls)
    }
}
