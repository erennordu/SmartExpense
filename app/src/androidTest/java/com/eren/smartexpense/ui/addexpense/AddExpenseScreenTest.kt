/*
 * AddExpenseScreenTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   AddExpenseScreen'i emülatörde çizer ve fiş okuma ile ilgili durumları dener:
 *     - Success: fişten okunan mağaza, tutar ve tarih kutulara dolar, "Kaydet" açılır
 *     - Loading: "Fiş okunuyor…" yazısı görünür
 *     - Error: hata mesajı görünür
 *     - Ekran döndürülünce (saklanan durum geri yüklenince) kullanıcının sonradan yaptığı
 *       düzenleme, fişten gelen değerle ezilmez
 *     - Fiş okunurken kullanıcı mağaza adını yazdıysa sonuç onu ezmez; boş kalan tutar yine dolar
 *
 * Ne işe yarar:
 *   Fiş sonucu forma bir kez uygulanmalı. Her çizimde uygulansaydı, kullanıcı mağaza adını
 *   düzeltse bile telefon yan çevrilince eski (fişten gelen) ad geri gelirdi. Bu test o hatayı yakalar.
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/addexpense/AddExpenseScreen.kt -> test edilen ekran
 *   - main/.../ui/scan/ReceiptScanState.kt       -> ekrana verilen tarama durumu
 *   - main/.../data/receipt/ScannedReceipt.kt    -> fişten okunan değerler
 *   - main/.../ui/theme/Theme.kt                 -> SmartExpenseTheme
 *   - ui/util/Formatters.kt                      -> beklenen tarih ve tutar yazısını biçimlendirici üretiyor (dil değişse de test geçer)
 *   - res/values/strings.xml                     -> metinler (testte de koddan okunuyor; dil değişse de test geçer)
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor. Emülatör açıkken cihaz testleriyle birlikte çalışıyor.
 */
package com.eren.smartexpense.ui.addexpense

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.receipt.ScannedReceipt
import com.eren.smartexpense.ui.scan.ReceiptScanState
import com.eren.smartexpense.ui.scan.ScanErrorKind
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.formatAmountForInput
import com.eren.smartexpense.ui.util.formatFullDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class AddExpenseScreenTest {

    // Neden createAndroidComposeRule<ComponentActivity>() ve composeRule.activity: beklenen metinleri ekranı
    // çizen Activity'den okuyoruz. Uygulama içi dil (ör. Türkçe) bu Activity'ye uygulanır; targetContext ise
    // telefonun dilini (ör. İngilizce) kullanır. targetContext'ten okusaydık ekran "İptal" yazarken test
    // "Cancel" arardı ve test, kod doğruyken kırmızı olurdu.
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    // Metinleri strings.xml'den okuyoruz; metin değişirse test de kendiliğinden uyar.
    // get(): her okunduğunda hesaplanır; Activity ancak test başlayınca hazır olduğu için alan olarak saklanamaz.
    private val context get() = composeRule.activity

    private val receipt = ScannedReceipt(
        storeName = "Migros",
        amountInKurus = 24_590,
        date = LocalDate.of(2026, 12, 3),
        category = Category.GROCERY,
    )

    private fun showForm(scanState: ReceiptScanState) {
        composeRule.setContent {
            SmartExpenseTheme {
                AddExpenseScreen(onSave = {}, scanState = scanState)
            }
        }
    }

    @Test
    fun success_fills_fields() {
        showForm(ReceiptScanState.Success(receipt))
        composeRule.onNodeWithText("Migros").assertIsDisplayed()
        composeRule.onNodeWithText(formatAmountForInput(24_590)).assertIsDisplayed()
        composeRule.onNodeWithText(formatFullDate(LocalDate.of(2026, 12, 3))).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.add_expense_save)).assertIsEnabled()
    }

    @Test
    fun loading_shows_message() {
        showForm(ReceiptScanState.Loading)
        composeRule.onNodeWithText(context.getString(R.string.scan_loading)).assertIsDisplayed()
    }

    @Test
    fun error_shows_message() {
        showForm(ReceiptScanState.Error(R.string.scan_error_no_key, ScanErrorKind.NO_API_KEY))
        composeRule.onNodeWithText(context.getString(R.string.scan_error_no_key)).assertIsDisplayed()
    }

    @Test
    fun rotation_keeps_user_edit_after_scan() {
        // StateRestorationTester: ekran döndürmeyi taklit eder. Ekranın rememberSaveable
        // değerleri kaydedilir, ekran baştan kurulur ve değerler geri yüklenir.
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent {
            SmartExpenseTheme {
                AddExpenseScreen(onSave = {}, scanState = ReceiptScanState.Success(receipt))
            }
        }
        composeRule.onNodeWithText("Migros").performTextReplacement("Şok")

        restorationTester.emulateSavedInstanceStateRestore()

        // Fiş sonucu hâlâ "Success" ama ikinci kez uygulanmamalı: "Şok" kalmalı, "Migros" dönmemeli.
        composeRule.onNodeWithText("Şok").assertIsDisplayed()
        composeRule.onNodeWithText("Migros").assertDoesNotExist()
    }

    @Test
    fun typed_store_name_is_kept_but_blank_amount_is_filled() {
        // Kullanıcı "Fiş okunuyor…" sürerken mağaza adını yazdı; sonuç gelince ad ezilmemeli,
        // ama hâlâ boş olan tutar fişten dolmalı. mutableStateOf: durumu testten değiştirebilelim diye.
        var state by mutableStateOf<ReceiptScanState>(ReceiptScanState.Loading)
        composeRule.setContent {
            SmartExpenseTheme {
                AddExpenseScreen(onSave = {}, scanState = state)
            }
        }
        composeRule.onNodeWithText(context.getString(R.string.add_expense_store_label))
            .performTextInput("Benim Marketim")

        state = ReceiptScanState.Success(receipt)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Benim Marketim").assertIsDisplayed()
        composeRule.onNodeWithText("Migros").assertDoesNotExist()
        composeRule.onNodeWithText(formatAmountForInput(24_590)).assertIsDisplayed()
    }
}
