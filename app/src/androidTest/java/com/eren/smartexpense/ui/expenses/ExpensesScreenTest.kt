/*
 * ExpensesScreenTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   ExpensesScreen'i elle hazırlanmış harcama listesiyle çizer ve şunları dener:
 *     - satırlar gün başlıklarının (BUGÜN / DÜN / tarih) altında gruplanır
 *     - ⋮ menüsü -> Sil, silme geri çağırmasını harcamayla birlikte çağırır
 *     - kategori çipine dokununca liste süzülür
 *     - arama ikonu arama kutusunu açar; yazılan yazı mağaza adına göre süzer (MIGROS -> Migros)
 *     - tutarlar gizliyken ekranda görünmez (LocalAmountsHidden = true)
 *     - hiç harcama yoksa boş ekran, süzme sonuçsuzsa "Sonuç yok"
 *
 * Ne işe yarar:
 *   Ekranın gerçek Compose çizimiyle çalıştığını (silme düğmesi görünür mü, süzme çalışıyor mu) kontrol eder.
 *   Beklenen yazılar composeRule.activity'den okunur (targetContext telefonun dilini kullanır, ekran ise
 *   uygulama dilini; ikisi farklıysa test boş yere kırmızı olurdu).
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/expenses/ExpensesScreen.kt -> test edilen ekran
 *   - main/.../ui/components/AmountText.kt   -> LocalAmountsHidden
 *   - main/.../ui/util/Formatters.kt         -> beklenen tutar ve gün yazıları
 *
 * Bu dosyayı kullanan:
 *   - Emülatör açıkken cihaz testleri (./gradlew connectedDebugAndroidTest)
 */
package com.eren.smartexpense.ui.expenses

import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.hasText
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.appLocale
import com.eren.smartexpense.ui.util.formatAmount
import com.eren.smartexpense.ui.util.formatDayMonth
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpensesScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val today = LocalDate.of(2026, 11, 25)
    private val migros = Expense(1, "Migros", 64250, today, Category.GROCERY, fromReceipt = true)
    private val coffee = Expense(2, "Kahveci", 8500, today, Category.FOOD)
    private val ticket = Expense(3, "İstanbulkart", 15000, today.minusDays(1), Category.TRANSPORT)
    private val old = Expense(4, "Ocakbaşı", 94000, today.minusDays(2), Category.FOOD)
    private val all = listOf(migros, coffee, ticket, old)

    private fun str(id: Int, vararg args: Any) = composeRule.activity.getString(id, *args)

    private fun show(
        expenses: List<Expense> = all,
        hidden: Boolean = false,
        onDelete: (Expense) -> Unit = {},
        onScan: () -> Unit = {},
        highlightedId: Long? = null,
    ) {
        composeRule.setContent {
            SmartExpenseTheme {
                CompositionLocalProvider(LocalAmountsHidden provides hidden) {
                    ExpensesScreen(
                        expenses = expenses,
                        onEditExpense = {},
                        onDeleteExpense = onDelete,
                        onScanReceipt = onScan,
                        onAddManually = {},
                        today = today,
                        highlightedExpenseId = highlightedId,
                    )
                }
            }
        }
    }

    @Test
    fun satirlar_gunBasliklarinin_altindaGruplanir() {
        show()
        val locale = appLocale()
        val todayHeader = str(R.string.expenses_day_today, formatDayMonth(today, locale)).uppercase(locale)
        val yesterdayHeader = str(R.string.expenses_day_yesterday, formatDayMonth(today.minusDays(1), locale)).uppercase(locale)
        val olderHeader = formatDayMonth(today.minusDays(2), locale).uppercase(locale)
        composeRule.onNodeWithText(todayHeader).assertIsDisplayed()
        composeRule.onNodeWithText(yesterdayHeader).assertIsDisplayed()
        composeRule.onNodeWithText(olderHeader).assertIsDisplayed()
        composeRule.onNodeWithText("Migros").assertIsDisplayed()
        composeRule.onNodeWithText("Ocakbaşı").assertIsDisplayed()
    }

    @Test
    fun vurguluId_sadeceOSatiriIsaretler() {
        show(highlightedId = 1L)
        composeRule.onAllNodesWithTag("expense_row_highlighted").assertCountEquals(1)
        composeRule.onAllNodesWithTag("expense_row").assertCountEquals(3)
    }

    @Test
    fun vurguIdsiNull_hicbirSatirIsaretlenmez() {
        show(highlightedId = null)
        composeRule.onAllNodesWithTag("expense_row_highlighted").assertCountEquals(0)
    }

    @Test
    fun fistenOkunanSatirda_fistenYazisiVardir() {
        show()
        composeRule.onNodeWithText(str(R.string.expenses_row_subtitle_receipt, str(R.string.category_grocery)))
            .assertIsDisplayed()
    }

    @Test
    fun menuden_sil_silmeGeriCagirmasiniHarcamayla_cagirir() {
        val deleted = mutableListOf<Expense>()
        show(onDelete = { deleted.add(it) })
        composeRule.onNodeWithContentDescription(str(R.string.expenses_row_menu_description, "Migros")).performClick()
        composeRule.onNodeWithText(str(R.string.expenses_menu_delete)).performClick()
        assertEquals(listOf(migros), deleted)
    }

    @Test
    fun kategoriCipineDokununca_liste_suzulur() {
        show()
        composeRule.onNodeWithText("Kahveci").assertIsDisplayed()
        // Çipin yazısı kategori adı; "Market" satırlarda da geçtiği için seçilebilir olanı (çipi) arıyoruz.
        composeRule.onNode(hasText(str(R.string.category_grocery)) and isSelectable()).performClick()
        composeRule.onNodeWithText("Migros").assertIsDisplayed()
        composeRule.onNodeWithText("Kahveci").assertDoesNotExist()
    }

    @Test
    fun arama_magazaAdinaGore_suzer_buyukKucukHarfFarketmez() {
        show()
        composeRule.onNodeWithContentDescription(str(R.string.expenses_search_description)).performClick()
        composeRule.onNodeWithText(str(R.string.expenses_search_hint)).performTextInput("MIGROS")
        composeRule.onNodeWithText("Migros").assertIsDisplayed()
        composeRule.onNodeWithText("Kahveci").assertDoesNotExist()
    }

    @Test
    fun sonucYoksa_sonucYokYazisiGorunur() {
        show()
        composeRule.onNodeWithContentDescription(str(R.string.expenses_search_description)).performClick()
        composeRule.onNodeWithText(str(R.string.expenses_search_hint)).performTextInput("zzzz")
        composeRule.onNodeWithText(str(R.string.expenses_no_results)).assertIsDisplayed()
    }

    @Test
    fun tutarlarGizliyken_tutarGorunmez() {
        show(hidden = true)
        composeRule.onNodeWithText(formatAmount(migros.amountInKurus)).assertDoesNotExist()
        composeRule.onNodeWithText(formatAmount(old.amountInKurus)).assertDoesNotExist()
    }

    @Test
    fun tutarlarGorunurken_tutarGorunur() {
        show()
        composeRule.onNodeWithText(formatAmount(migros.amountInKurus)).assertIsDisplayed()
    }

    @Test
    fun hicHarcamaYoksa_bosEkranVeFisTaraButonu() {
        var scanned = false
        show(expenses = emptyList(), onScan = { scanned = true })
        composeRule.onNodeWithText(str(R.string.expenses_placeholder_empty_title)).assertIsDisplayed()
        // Boş durumun ana butonu Ana sayfadakiyle aynı yazıyı taşır ("📷 İlk fişini tara").
        composeRule.onNodeWithText(str(R.string.home_empty_scan)).performClick()
        assertEquals(true, scanned)
    }

    @Test
    fun vurgulananSatirSonradanGelirse_liste_ona_kayar() {
        // 40 harcama, her biri ayrı günde: hedef satır (id 1000) listenin çok altında.
        val many = (1..40).map { Expense(it.toLong(), "Dukkan$it", 1000L, today.minusDays(it.toLong()), Category.FOOD) }
        val target = Expense(1000, "HedefDukkan", 5000L, today.minusDays(41), Category.FOOD)
        val shown = mutableStateOf(many)
        val highlighted = mutableStateOf<Long?>(1000L)
        composeRule.setContent {
            SmartExpenseTheme {
                ExpensesScreen(
                    expenses = shown.value,
                    onEditExpense = {},
                    onDeleteExpense = {},
                    onScanReceipt = {},
                    onAddManually = {},
                    today = today,
                    highlightedExpenseId = highlighted.value,
                )
            }
        }
        // Yeni satır Room'dan bir kare geç gelir: önce listede yok, sonra gelir.
        composeRule.onNodeWithText("HedefDukkan").assertDoesNotExist()
        shown.value = many + target
        composeRule.waitForIdle()
        composeRule.onNodeWithText("HedefDukkan").assertIsDisplayed()
    }
}
