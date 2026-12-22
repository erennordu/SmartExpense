/*
 * AddExpenseScreenTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   AddExpenseScreen'i (ve ExpenseFormRoute'u) emülatörde çizer ve şunları dener:
 *     - Success: fişten okunan mağaza, tutar ve tarih kutulara dolar, "Kaydet" açılır
 *     - Loading: "Fiş okunuyor…" yazısı görünür
 *     - Error: form içinde mesaj çizilmez (MainActivity ScanErrorSheet açar); form boş ve kullanılabilir kalır
 *     - Ekran döndürülünce (saklanan durum geri yüklenince) kullanıcının sonradan yaptığı
 *       düzenleme, fişten gelen değerle ezilmez
 *     - Fiş okunurken kullanıcı mağaza adını yazdıysa sonuç onu ezmez; boş kalan tutar yine dolar
 *     - Güven seviyeleri: tarihi şüpheli fişte "Kontrol et" + neden yazısı görünür, diğer alanlarda "Emin" görünür
 *     - Bir alan düzeltilince (tarih onayı, tutar yazma) o alanın güven etiketi kalkar
 *     - Elle girişte banner, "Emin" ve "Kontrol et" yoktur
 *     - Kaydet: fişten gelen harcama fromReceipt = true ile kaydedilir; elle girilen false; düzenlemede eski değer korunur
 *     - "Vazgeç" onCancel'ı çağırır; "Diğer ▾" menüsü kalan kategorileri açar
 *
 * Ne işe yarar:
 *   Güven etiketleri fiş okunduğunda doğru alanlarda çıkmalı, elle girişte hiç çıkmamalı; fromReceipt doğru yazılmalı.
 *   Fiş sonucu forma bir kez uygulanmalı. Her çizimde uygulansaydı, kullanıcı mağaza adını
 *   düzeltse bile telefon yan çevrilince eski (fişten gelen) ad geri gelirdi. Bu test o hatayı yakalar.
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/addexpense/AddExpenseScreen.kt -> test edilen ekran (yazı kutularını TAG_... etiketleriyle buluyoruz)
 *   - main/.../ui/addexpense/ExpenseFormRoute.kt -> Kaydet testleri formu bunun üzerinden çiziyor
 *   - main/.../ui/scan/ReceiptScanState.kt       -> ekrana verilen tarama durumu
 *   - main/.../data/receipt/ScannedReceipt.kt    -> fişten okunan değerler ve güven bilgisi
 *   - main/.../ui/theme/Theme.kt                 -> SmartExpenseTheme
 *   - ui/util/Formatters.kt                      -> beklenen tarih ve tutar yazısını biçimlendirici üretiyor (dil değişse de test geçer)
 *   - res/values/strings.xml, strings_form.xml   -> metinler (testte de koddan okunuyor; dil değişse de test geçer)
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor. Emülatör açıkken cihaz testleriyle birlikte çalışıyor.
 */
package com.eren.smartexpense.ui.addexpense

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.receipt.ReceiptField
import com.eren.smartexpense.data.receipt.ScannedReceipt
import com.eren.smartexpense.ui.scan.ReceiptScanState
import com.eren.smartexpense.ui.scan.ScanErrorKind
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.formatAmountForInput
import com.eren.smartexpense.ui.util.formatFullDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class AddExpenseScreenTest {

    // Neden createAndroidComposeRule<ComponentActivity>() ve composeRule.activity: beklenen metinleri ekranı
    // çizen Activity'den okuyoruz. Uygulama içi dil (ör. Türkçe) bu Activity'ye uygulanır; targetContext ise
    // telefonun dilini (ör. İngilizce) kullanır. targetContext'ten okusaydık ekran "Vazgeç" yazarken test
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
        composeRule.onNodeWithText(context.getString(R.string.form_save)).assertIsEnabled()
    }

    @Test
    fun loading_shows_message() {
        showForm(ReceiptScanState.Loading)
        composeRule.onNodeWithText(context.getString(R.string.scan_loading)).assertIsDisplayed()
    }

    @Test
    fun error_draws_no_inline_message_and_form_stays_usable() {
        showForm(ReceiptScanState.Error(R.string.scan_error_no_key, ScanErrorKind.NO_API_KEY))
        // Hata mesajını MainActivity'nin ScanErrorSheet'i gösterir; formun içinde çizilmez.
        composeRule.onNodeWithText(context.getString(R.string.scan_error_no_key)).assertDoesNotExist()
        // Form boş ve kullanılabilir: Kaydet kapalı, ama mağaza ve tutar yazılınca açılır.
        composeRule.onNodeWithText(context.getString(R.string.form_save)).assertIsNotEnabled()
        composeRule.onNodeWithTag(TAG_STORE_FIELD).performTextInput("Bakkal")
        composeRule.onNodeWithTag(TAG_AMOUNT_FIELD).performTextInput("12,50")
        composeRule.onNodeWithText(context.getString(R.string.form_save)).assertIsEnabled()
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
        composeRule.onNodeWithTag(TAG_STORE_FIELD).performTextReplacement("Şok")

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
        composeRule.onNodeWithTag(TAG_STORE_FIELD).performTextInput("Benim Marketim")

        state = ReceiptScanState.Success(receipt)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Benim Marketim").assertIsDisplayed()
        composeRule.onNodeWithText("Migros").assertDoesNotExist()
        composeRule.onNodeWithText(formatAmountForInput(24_590)).assertIsDisplayed()
    }

    // --- Güven seviyeleri ---

    // Tarihi şüpheli fiş: Claude tarih için "emin değilim" demiş ve nedenini yazmış.
    private val uncertainDateReceipt = receipt.copy(
        uncertainFields = setOf(ReceiptField.DATE),
        uncertaintyNote = "Fişteki tarih bulanık, ayı tahmin ettim.",
    )

    // Bir kartın içinde (testTag ile bulunan) şu yazı var mı? useUnmergedTree: kartın içindeki ayrı Text'lere de bakar.
    private fun assertCardHas(tag: String, text: String) {
        composeRule.onNodeWithTag(tag, useUnmergedTree = true).assert(hasAnyDescendant(hasText(text)))
    }

    private fun assertCardLacks(tag: String, text: String) {
        composeRule.onNodeWithTag(tag, useUnmergedTree = true).assert(!hasAnyDescendant(hasText(text)))
    }

    @Test
    fun old_date_shows_our_own_warning() {
        showForm(ReceiptScanState.Success(receipt.copy(
            date = LocalDate.of(2025, 12, 3), uncertainFields = setOf(ReceiptField.DATE), dateLooksOld = true,
        )))
        assertCardHas(TAG_DATE_CARD, context.getString(R.string.form_check))
        assertCardHas(TAG_DATE_CARD, context.getString(R.string.form_old_date_note))
        assertCardHas(TAG_AMOUNT_CARD, context.getString(R.string.form_confident))
    }

    @Test
    fun uncertain_date_shows_check_label_and_note_while_certain_fields_show_sure() {
        showForm(ReceiptScanState.Success(uncertainDateReceipt))
        val sure = context.getString(R.string.form_confident)
        val check = context.getString(R.string.form_check)
        // Tarih kartı sarı: "Kontrol et" ve neden yazısı o kartın içinde.
        assertCardHas(TAG_DATE_CARD, check)
        assertCardHas(TAG_DATE_CARD, "Fişteki tarih bulanık, ayı tahmin ettim.")
        assertCardLacks(TAG_DATE_CARD, sure)
        // Tutar ve mağaza kartları emin.
        assertCardHas(TAG_AMOUNT_CARD, sure)
        assertCardLacks(TAG_AMOUNT_CARD, check)
        assertCardHas(TAG_STORE_CARD, sure)
        assertCardLacks(TAG_STORE_CARD, check)
        // Banner ve alt uyarı görünür.
        composeRule.onNodeWithText(context.getString(R.string.form_banner_body)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.form_ai_disclaimer)).assertIsDisplayed()
    }

    @Test
    fun editing_the_date_clears_its_check_label() {
        showForm(ReceiptScanState.Success(uncertainDateReceipt))
        assertCardHas(TAG_DATE_CARD, context.getString(R.string.form_check))
        // Tarih kartına dokun, takvimde "Tamam"a bas: kullanıcı tarihi onayladı, sarı etiket ve neden kalkar.
        composeRule.onNodeWithText(formatFullDate(LocalDate.of(2026, 12, 3))).performClick()
        composeRule.onNodeWithText(context.getString(R.string.date_picker_ok)).performClick()
        assertCardLacks(TAG_DATE_CARD, context.getString(R.string.form_check))
        composeRule.onNodeWithText("Fişteki tarih bulanık, ayı tahmin ettim.").assertDoesNotExist()
    }

    @Test
    fun editing_the_amount_clears_its_sure_label() {
        showForm(ReceiptScanState.Success(receipt))
        assertCardHas(TAG_AMOUNT_CARD, context.getString(R.string.form_confident))
        composeRule.onNodeWithTag(TAG_AMOUNT_FIELD).performTextReplacement("300,00")
        assertCardLacks(TAG_AMOUNT_CARD, context.getString(R.string.form_confident))
    }

    @Test
    fun field_the_scan_could_not_read_is_marked_check() {
        // Tarih okunamadı (null) ve Claude ayrıca bir şey bildirmedi: yine de "Kontrol et" çıkmalı.
        showForm(ReceiptScanState.Success(receipt.copy(date = null)))
        composeRule.onAllNodesWithText(context.getString(R.string.form_check)).assertCountEquals(1)
    }

    @Test
    fun manual_mode_has_no_banner_and_no_confidence_labels() {
        showForm(ReceiptScanState.Idle)
        composeRule.onNodeWithText(context.getString(R.string.form_title_add)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.form_banner_body)).assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.form_ai_disclaimer)).assertDoesNotExist()
        composeRule.onAllNodesWithText(context.getString(R.string.form_confident)).assertCountEquals(0)
        composeRule.onAllNodesWithText(context.getString(R.string.form_check)).assertCountEquals(0)
    }

    @Test
    fun scan_title_is_shown_on_success() {
        showForm(ReceiptScanState.Success(receipt))
        composeRule.onNodeWithText(context.getString(R.string.form_title_review)).assertIsDisplayed()
    }

    // --- Kaydet ve fromReceipt ---

    private fun showRoute(
        existing: Expense? = null,
        scanState: ReceiptScanState,
        onSave: (Expense) -> Unit,
        onCancel: () -> Unit = {},
    ) {
        composeRule.setContent {
            SmartExpenseTheme {
                ExpenseFormRoute(
                    existing = existing,
                    scanState = scanState,
                    recentCategories = listOf(Category.FOOD),
                    onSave = onSave,
                    onCancel = onCancel,
                )
            }
        }
    }

    @Test
    fun save_after_scan_success_reports_fromReceipt_true() {
        var saved: Expense? = null
        showRoute(scanState = ReceiptScanState.Success(receipt), onSave = { saved = it })
        composeRule.onNodeWithText(context.getString(R.string.form_save)).performClick()
        // !!: "burada null olamaz" (Kaydet'e basınca onSave mutlaka çağrılmış olmalı); olmadıysa test hata verir.
        assertTrue(saved!!.fromReceipt)
        assertEquals("Migros", saved!!.storeName)
        assertEquals(24_590L, saved!!.amountInKurus)
        assertEquals(Category.GROCERY, saved!!.category)
    }

    @Test
    fun manual_save_reports_fromReceipt_false() {
        var saved: Expense? = null
        showRoute(scanState = ReceiptScanState.Idle, onSave = { saved = it })
        composeRule.onNodeWithTag(TAG_STORE_FIELD).performTextInput("Kasap")
        composeRule.onNodeWithTag(TAG_AMOUNT_FIELD).performTextInput("50,25")
        composeRule.onNodeWithTag(TAG_NOTE_FIELD).performTextInput("  akşam yemeği ")
        composeRule.onNodeWithText(context.getString(R.string.form_save)).performClick()
        assertFalse(saved!!.fromReceipt)
        assertEquals(5_025L, saved!!.amountInKurus)
        assertEquals("akşam yemeği", saved!!.note) // baştaki/sondaki boşluklar atılır
    }

    @Test
    fun editing_a_receipt_expense_keeps_fromReceipt_true() {
        var saved: Expense? = null
        val existing = Expense(
            id = 7,
            storeName = "Migros",
            amountInKurus = 12_550,
            date = LocalDate.of(2026, 12, 1),
            category = Category.GROCERY,
            fromReceipt = true,
        )
        showRoute(existing = existing, scanState = ReceiptScanState.Idle, onSave = { saved = it })
        // Düzenlemede başlık "Harcamayı düzenle", etiketler yok.
        composeRule.onNodeWithText(context.getString(R.string.form_title_edit)).assertIsDisplayed()
        composeRule.onAllNodesWithText(context.getString(R.string.form_confident)).assertCountEquals(0)
        composeRule.onAllNodesWithText(context.getString(R.string.form_check)).assertCountEquals(0)
        composeRule.onNodeWithText(context.getString(R.string.form_save)).performClick()
        assertEquals(7L, saved!!.id)
        assertTrue(saved!!.fromReceipt)
    }

    @Test
    fun cancel_button_calls_onCancel() {
        var cancelled = false
        showRoute(scanState = ReceiptScanState.Idle, onSave = {}, onCancel = { cancelled = true })
        composeRule.onNodeWithText(context.getString(R.string.form_cancel)).performClick()
        assertTrue(cancelled)
    }

    // --- Kategori çipleri ---

    @Test
    fun suggested_category_is_labelled_suggested() {
        showForm(ReceiptScanState.Success(receipt))
        // substring = true: etiketin başında "✨" gibi başka karakterler olsa da eşleşir.
        composeRule.onNodeWithText(context.getString(R.string.form_category_suggested), substring = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(Category.GROCERY.labelRes)).assertIsDisplayed()
    }

    @Test
    fun more_chip_opens_the_rest_of_the_categories() {
        showForm(ReceiptScanState.Idle)
        // Menü kapalıyken Sağlık henüz yok (ilk 4 çip: Market, Yeme-İçme, Ulaşım, Faturalar).
        composeRule.onNodeWithText(context.getString(Category.HEALTH.labelRes), substring = true).assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.form_category_more), substring = true).performClick()
        // Menüde çip olarak görünmeyen kategorilerden biri (Sağlık) çıkar.
        composeRule.onNodeWithText(context.getString(Category.HEALTH.labelRes), substring = true).assertIsDisplayed()
    }

    // --- Fiş küçük resmi (banner) ---

    private fun showFormWithImage(uri: android.net.Uri?, loader: suspend (android.net.Uri) -> android.graphics.Bitmap?) {
        composeRule.setContent {
            SmartExpenseTheme {
                AddExpenseScreen(
                    onSave = {},
                    scanState = ReceiptScanState.Success(receipt),
                    receiptImageUri = uri,
                    loadReceiptBitmap = loader,
                )
            }
        }
    }

    @Test
    fun banner_shows_thumbnail_when_image_is_given() {
        val fake = android.graphics.Bitmap.createBitmap(10, 20, android.graphics.Bitmap.Config.ARGB_8888)
        showFormWithImage(android.net.Uri.parse("content://test/receipt")) { fake }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(context.getString(R.string.form_receipt_photo)).assertIsDisplayed()
    }

    @Test
    fun banner_shows_without_image_when_uri_is_null() {
        showFormWithImage(null) { error("çağrılmamalı") }
        composeRule.onNodeWithText(context.getString(R.string.form_banner_body)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(context.getString(R.string.form_receipt_photo)).assertDoesNotExist()
    }

    @Test
    fun banner_shows_without_image_when_decoding_fails() {
        showFormWithImage(android.net.Uri.parse("content://broken")) { null }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.form_banner_body)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(context.getString(R.string.form_receipt_photo)).assertDoesNotExist()
    }
}
