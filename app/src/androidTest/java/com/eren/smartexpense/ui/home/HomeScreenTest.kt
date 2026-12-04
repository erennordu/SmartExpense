/*
 * HomeScreenTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   HomeScreen'i gerçek veritabanı olmadan, elle hazırlanmış HomeUiState paketleriyle çizer ve
 *   "Henüz harcama yok" yazısının doğru zamanda görünüp görünmediğini kontrol eder:
 *     - yükleniyorken (isLoading = true) yazı GÖRÜNMEMELİ
 *     - yükleme bitti ve liste gerçekten boşsa yazı GÖRÜNMELİ
 *
 * Ne işe yarar:
 *   Uygulama açılırken veritabanı cevap verene kadar liste bir an boş geliyor. Eskiden bu anda
 *   "Henüz harcama yok" yazısı yanıp sönüyordu (harcaman olsa bile). Bu test o hatanın geri
 *   gelmesini engeller.
 *   Compose testi ekranı çizip içindeki yazıları arayabildiği için cihazda/emülatörde çalışır
 *   (androidTest/ klasörü).
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/home/HomeScreen.kt   -> test edilen ekran
 *   - main/.../ui/home/HomeUiState.kt  -> ekrana verilen paket (isLoading alanı)
 *   - main/.../ui/theme/Theme.kt       -> SmartExpenseTheme: ekran renkleri/yazı stilleri olmadan çizilemez
 *   - res/values/strings.xml           -> home_empty_list yazısı (testte de koddan okunuyor, elle yazılmıyor)
 *   - ui-test-junit4 kütüphanesi (app/build.gradle.kts'te androidTestImplementation) -> createComposeRule
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor. Emülatör açıkken cihaz testleriyle birlikte çalışıyor
 *     (Android Studio'da sınıf adının yanındaki yeşil ▶).
 */
package com.eren.smartexpense.ui.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {

    // @get:Rule: her testten önce boş bir test ekranı hazırlar, sonra kapatır.
    // createComposeRule: içine setContent ile istediğimiz Compose ekranını koyabildiğimiz test ortamı.
    @get:Rule
    val composeRule = createComposeRule()

    // Yazıyı strings.xml'den okuyoruz; metin değişirse test de kendiliğinden uyar.
    private val emptyText = InstrumentationRegistry.getInstrumentation()
        .targetContext.getString(R.string.home_empty_list)

    // Ekranı verilen paketle çizer. Silme ve karta dokunma bu testlerde önemsiz, o yüzden boş { }.
    private fun showHome(uiState: HomeUiState) {
        composeRule.setContent {
            SmartExpenseTheme {
                HomeScreen(uiState = uiState, onDeleteExpense = {}, onExpenseClick = {})
            }
        }
    }

    @Test
    fun yuklenirken_bos_liste_yazisi_gorunmez() {
        showHome(HomeUiState(isLoading = true))
        // assertDoesNotExist: bu yazıyı taşıyan hiçbir öğe ekranda olmamalı.
        composeRule.onNodeWithText(emptyText).assertDoesNotExist()
    }

    @Test
    fun yukleme_bitince_bos_liste_yazisi_gorunur() {
        showHome(HomeUiState(isLoading = false))
        composeRule.onNodeWithText(emptyText).assertIsDisplayed()
    }
}
