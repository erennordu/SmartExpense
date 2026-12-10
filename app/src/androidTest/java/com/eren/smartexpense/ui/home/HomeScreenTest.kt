/*
 * HomeScreenTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   HomeScreen'i gerçek veritabanı olmadan, elle hazırlanmış HomeUiState paketleriyle çizer ve ekranın
 *   doğru yazıları gösterip göstermediğini kontrol eder:
 *     - yükleniyorken boş durum görünmez; yükleme bitip bu ay harcama yoksa boş durum görünür
 *     - toplam ve bütçe yazıları ("Bütçe X · %85 kullanıldı", "Y kaldı") görünür
 *     - bütçe aşılınca "Z aştın" görünür, "kaldı" görünmez
 *     - bütçe yoksa "Bütçe belirle" görünür; ona dokununca bütçe penceresi açılır
 *     - tutarlar gizliyken (LocalAmountsHidden = true) hiçbir tutar yazılmaz
 *     - son harcamalar 3 satır gösterir; satıra dokunmak onEditExpense'i id ile çağırır
 *     - boş durumda da göz düğmesi görünür
 *     - tutarlar gizliyken bütçe penceresindeki kutu boş açılır
 *
 * Ne işe yarar:
 *   Ana sayfanın ekranı Compose testi ekranı çizip içindeki yazıları arayabildiği için cihazda/emülatörde
 *   çalışır (androidTest/ klasörü). Review odağı 2 ve 3'ü (gizli tutar, bütçe yok / aşıldı) güvenceye alır.
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/home/HomeScreen.kt   -> test edilen ekran
 *   - main/.../ui/home/HomeUiState.kt  -> ekrana verilen paket
 *   - main/.../ui/components/AmountText.kt -> LocalAmountsHidden (gizli tutar testi)
 *   - main/.../ui/theme/Theme.kt       -> SmartExpenseTheme: ekran renkleri/yazı stilleri olmadan çizilemez
 *   - res/values/strings_home.xml      -> beklenen yazılar koddan okunuyor, elle yazılmıyor
 *   - ui-test-junit4 kütüphanesi (app/build.gradle.kts'te androidTestImplementation) -> createAndroidComposeRule
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor. Emülatör açıkken cihaz testleriyle birlikte çalışıyor
 *     (Android Studio'da sınıf adının yanındaki yeşil ▶).
 */
package com.eren.smartexpense.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.summary.CategoryTotal
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.formatAmount
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {

    // @get:Rule: her testten önce boş bir test ekranı hazırlar, sonra kapatır.
    // Neden createAndroidComposeRule<ComponentActivity>() ve composeRule.activity: beklenen metinleri ekranı
    // çizen Activity'den okuyoruz. Uygulama içi dil (ör. Türkçe) bu Activity'ye uygulanır; targetContext ise
    // telefonun dilini (ör. İngilizce) kullanır. targetContext'ten okusaydık ekran "Bütçe belirle" yazarken test
    // "Set a budget" arardı ve test, kod doğruyken kırmızı olurdu.
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    // Yazıyı strings_home.xml'den okuyoruz; metin değişirse test de kendiliğinden uyar.
    private fun text(id: Int, vararg args: Any): String = composeRule.activity.getString(id, *args)

    private val today = LocalDate.of(2026, 12, 9)

    private val migros = Expense(
        id = 7,
        storeName = "Migros",
        amountInKurus = 642_50,
        date = today,
        category = Category.GROCERY,
    )
    private val starbucks = Expense(
        id = 8,
        storeName = "Starbucks",
        amountInKurus = 95_00,
        date = today.minusDays(1),
        category = Category.FOOD,
    )
    private val biletix = Expense(
        id = 9,
        storeName = "Biletix",
        amountInKurus = 410_00,
        date = today.minusDays(5),
        category = Category.ENTERTAINMENT,
    )

    // Dolu bir ay: toplam 15.300 TL, bütçe 18.000 TL (%85), en çok değişen bir kategori, üç son harcama.
    private fun filledState(
        total: Long = 15_300_00,
        budget: Long? = 18_000_00,
        hidden: Boolean = false,
    ) = HomeUiState(
        isLoading = false,
        today = today,
        month = YearMonth.of(2026, 12),
        totalInKurus = total,
        previousTotalInKurus = 15_000_00,
        hasExpensesThisMonth = true,
        topChanges = listOf(CategoryTotal(Category.FOOD, 3_260_00, 21, 2_450_00)),
        recentExpenses = listOf(migros, starbucks, biletix),
        budgetInKurus = budget,
        amountsHidden = hidden,
    )

    // Ekranı verilen paketle çizer. Callback'ler bu testlerde önemsiz, o yüzden boş { }.
    private fun showHome(
        uiState: HomeUiState,
        amountsHidden: Boolean = false,
        onEditExpense: (Long) -> Unit = {},
        onHowItWorks: () -> Unit = {},
    ) {
        composeRule.setContent {
            // CompositionLocalProvider: MainActivity'nin yaptığı gibi "tutarlar gizli mi" bilgisini dağıtır.
            CompositionLocalProvider(LocalAmountsHidden provides amountsHidden) {
                SmartExpenseTheme {
                    HomeScreen(
                        uiState = uiState,
                        onOpenAnalysis = {},
                        onOpenExpenses = {},
                        onOpenSettings = {},
                        onEditExpense = onEditExpense,
                        onScanReceipt = {},
                        onAddManually = {},
                        onReadPendingReceipt = {},
                        onHowItWorks = onHowItWorks,
                        onToggleAmountsHidden = {},
                        onSaveBudget = {},
                    )
                }
            }
        }
    }

    @Test
    fun yuklenirken_bos_durum_gorunmez() {
        showHome(HomeUiState(isLoading = true))
        // assertDoesNotExist: bu yazıyı taşıyan hiçbir öğe ekranda olmamalı.
        composeRule.onNodeWithText(text(R.string.home_empty_title)).assertDoesNotExist()
    }

    @Test
    fun yukleme_bitince_bu_ay_harcama_yoksa_bos_durum_gorunur() {
        showHome(HomeUiState(isLoading = false, hasExpensesThisMonth = false))
        composeRule.onNodeWithText(text(R.string.home_empty_title)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.home_empty_scan)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.home_empty_manual)).assertIsDisplayed()
    }

    @Test
    fun bos_durumda_nasil_calisir_baglantisi_gorunur_ve_dokununca_haber_verir() {
        var clicks = 0
        showHome(HomeUiState(isLoading = false, hasExpensesThisMonth = false), onHowItWorks = { clicks++ })
        composeRule.onNodeWithText(text(R.string.home_empty_how_it_works)).assertIsDisplayed().performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun toplam_ve_butce_yazilari_gorunur() {
        showHome(filledState())
        composeRule.onNodeWithText(formatAmount(15_300_00)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.home_budget_summary, formatAmount(18_000_00), 85)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.home_budget_left, formatAmount(2_700_00))).assertIsDisplayed()
    }

    @Test
    fun butce_asilinca_asim_yazisi_gorunur_kaldi_gorunmez() {
        showHome(filledState(total = 20_000_00))
        composeRule.onNodeWithText(text(R.string.home_budget_over, formatAmount(2_000_00))).assertIsDisplayed()
        composeRule.onAllNodesWithText(text(R.string.home_budget_left, formatAmount(0)), substring = true)
            .assertCountEquals(0)
    }

    @Test
    fun butce_yoksa_butce_belirle_gorunur_ve_dokununca_pencere_acilir() {
        showHome(filledState(budget = null))
        composeRule.onNodeWithText(text(R.string.home_budget_set)).assertIsDisplayed().performClick()
        composeRule.onNodeWithText(text(R.string.home_budget_dialog_title)).assertIsDisplayed()
        // Bütçe yokken "Bütçeyi kaldır" düğmesi de olmamalı.
        composeRule.onNodeWithText(text(R.string.home_budget_dialog_remove)).assertDoesNotExist()
    }

    @Test
    fun gizliyken_hicbir_tutar_yazilmaz() {
        // Bilinen tutarlar: toplam 324,00, bütçe 1.000,00, kategori 3.260,00, son harcama 642,50.
        showHome(filledState(total = 324_00, budget = 1_000_00, hidden = true), amountsHidden = true)
        // substring = true: tutar başka bir yazının (ör. "Bütçe ₺1.000,00 · ...") içinde de geçmesin.
        for (kurus in listOf(324_00L, 1_000_00L, 3_260_00L, 642_50L)) {
            composeRule.onAllNodesWithText(formatAmount(kurus), substring = true).assertCountEquals(0)
        }
        // Yerine gizli yazısı çıkıyor: en az bir öğede "•••• ₺" var. get(0): ilk eşleşen öğe, yoksa test kırılır.
        composeRule.onAllNodesWithText(text(R.string.amount_hidden), substring = true)[0].assertExists()
    }

    @Test
    fun son_harcamalar_uc_satir_gosterir_ve_dokununca_id_ile_haber_verir() {
        var clickedId: Long? = null
        showHome(filledState(), onEditExpense = { clickedId = it })
        composeRule.onNodeWithText("Migros").assertIsDisplayed()
        composeRule.onNodeWithText("Biletix").assertIsDisplayed()
        // Ikinci satira dokunmak onEditExpense'i o harcamanin id'siyle cagirir.
        composeRule.onNodeWithText("Starbucks").performClick()
        assertEquals(8L, clickedId)
    }

    @Test
    fun bos_durumda_goz_dugmesi_gorunur() {
        showHome(HomeUiState(isLoading = false, hasExpensesThisMonth = false, amountsHidden = true))
        // Tutarlari gizlemis biri bos bir ayda da gizlemeyi kaldirabilmeli: gizliyken dugmenin adi "goster".
        composeRule.onNodeWithContentDescription(text(R.string.home_show_amounts_description)).assertIsDisplayed()
    }

    @Test
    fun gizliyken_butce_penceresindeki_kutu_bos_acilir() {
        // Gizli + bütçe var: pencere bütçeyi kutuya yazmamalı (gizli tutar sızmasın).
        showHome(filledState(hidden = true), amountsHidden = true)
        composeRule.onNodeWithText(text(R.string.home_budget_summary, text(R.string.amount_hidden), 85)).performClick()
        composeRule.onNodeWithText(text(R.string.home_budget_dialog_title)).assertIsDisplayed()
        composeRule.onNode(hasSetTextAction()).assert(
            SemanticsMatcher("alan bos") { it.config.getOrNull(SemanticsProperties.EditableText)?.text == "" },
        )
        // Bütçe var olduğu için "Bütçeyi kaldır" da görünür.
        composeRule.onNodeWithText(text(R.string.home_budget_dialog_remove)).assertIsDisplayed()
    }
}
