/*
 * Type.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulamadaki yazı stillerini (boyut, kalınlık, satır aralığı) tanımlar: Typography.
 *   ManropeFontFamily: bütün yazılar Manrope yazı tipiyle çizilir (res/font/manrope.ttf).
 *   Bu dosya da projeyle birlikte Android Studio şablonundan hazır geldi.
 *   AmountTextStyle: tutarlar için "eşit genişlikli rakam" (tabular digits) ayarı.
 *
 * Ne işe yarar:
 *   UI katmanının görünüşünün bir parçası. Ekranlarda MaterialTheme.typography.headlineMedium,
 *   bodyLarge gibi yazdığımızda gelen stiller buradan çıkıyor. Böylece aynı tür yazı
 *   (başlık, gövde metni...) her ekranda aynı görünüyor.
 *
 * Kullandığı dosyalar:
 *   - Hiçbiri. Sadece Compose'un yazı sınıfları.
 *
 * Bu dosyayı kullanan:
 *   - ui/theme/Theme.kt -> Typography'yi MaterialTheme'e veriyor
 *   - ui/components/AmountText.kt -> AmountTextStyle'ı her tutar yazısının stiline ekler (merge)
 *   - ui/components/ChangeChip.kt -> çipin yazı stiline AmountTextStyle'ı ekler (merge)
 *   - ui/summary/SummaryScreen.kt -> çubuk yanındaki tutarların stiline AmountTextStyle'ı ekler
 *   - ui/addexpense/AddExpenseScreen.kt -> tutar kutusunun stiline AmountTextStyle'ı ekler
 *   - Dolaylı olarak (MaterialTheme.typography.xxx ile):
 *       ui/home/HomeScreen.kt, ui/expenses/ExpensesScreen.kt, ui/summary/SummaryScreen.kt, ui/ask/AskScreen.kt,
 *       ui/addexpense/AddExpenseScreen.kt, ui/addexpense/ExpenseFormParts.kt,
 *       ui/states/StateViews.kt, ui/states/CameraIntroScreen.kt, ui/states/ScanErrorSheet.kt
 */
package com.eren.smartexpense.ui.theme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.eren.smartexpense.R

// Manrope bir "variable font" (değişken yazı tipi): tek dosyanın içinde 200'den 800'e kadar
// bütün kalınlıklar var. Kalınlık bir "eksen" (axis), yani sürgü gibi: istediğimiz değeri seçiyoruz.
// FontVariation.weight(N): o sürgüyü N kalınlığına ayarlar. Aynı dosyayı her ağırlık için bir kez
// yazıyoruz; Compose, istenen FontWeight'e uyan satırı seçer.
// @OptIn: FontVariation henüz "deneysel" API; bunu bilerek kullandığımızı derleyiciye söyler.
@OptIn(ExperimentalTextApi::class)
val ManropeFontFamily = FontFamily(
    Font(R.font.manrope, weight = FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.manrope, weight = FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.manrope, weight = FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.manrope, weight = FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    Font(R.font.manrope, weight = FontWeight.ExtraBold, variationSettings = FontVariation.Settings(FontVariation.weight(800)))
)

// Material'ın hazır (varsayılan) 15 stilini alıp her birinin sadece yazı tipini Manrope yapıyoruz.
// copy(fontFamily = ...): stilin boyut, kalınlık, satır aralığı gibi diğer her şeyini korur.
// Eskiden bodyLarge'ı elle yazmıştık; Material'ın varsayılan bodyLarge'ı (16sp, 24sp, 0.5sp) zaten aynı değerler.
private val DefaultTypography = Typography()

val Typography = Typography(
    displayLarge = DefaultTypography.displayLarge.copy(fontFamily = ManropeFontFamily),
    displayMedium = DefaultTypography.displayMedium.copy(fontFamily = ManropeFontFamily),
    displaySmall = DefaultTypography.displaySmall.copy(fontFamily = ManropeFontFamily),
    headlineLarge = DefaultTypography.headlineLarge.copy(fontFamily = ManropeFontFamily),
    headlineMedium = DefaultTypography.headlineMedium.copy(fontFamily = ManropeFontFamily),
    headlineSmall = DefaultTypography.headlineSmall.copy(fontFamily = ManropeFontFamily),
    titleLarge = DefaultTypography.titleLarge.copy(fontFamily = ManropeFontFamily),
    titleMedium = DefaultTypography.titleMedium.copy(fontFamily = ManropeFontFamily),
    titleSmall = DefaultTypography.titleSmall.copy(fontFamily = ManropeFontFamily),
    bodyLarge = DefaultTypography.bodyLarge.copy(fontFamily = ManropeFontFamily),
    bodyMedium = DefaultTypography.bodyMedium.copy(fontFamily = ManropeFontFamily),
    bodySmall = DefaultTypography.bodySmall.copy(fontFamily = ManropeFontFamily),
    labelLarge = DefaultTypography.labelLarge.copy(fontFamily = ManropeFontFamily),
    labelMedium = DefaultTypography.labelMedium.copy(fontFamily = ManropeFontFamily),
    labelSmall = DefaultTypography.labelSmall.copy(fontFamily = ManropeFontFamily)
)

// Tutar yazılarının ek stili. fontFeatureSettings: yazı tipinin isteğe bağlı özelliklerini açar.
// "tnum" (tabular numbers): her rakam AYNI genişlikte çizilir. Normalde "1" dar, "8" geniştir; alt alta
// duran tutarlarda basamaklar kayar ve karşılaştırmak zorlaşır. tnum ile virgüller ve basamaklar hizalanır.
// Tek başına bir stil değil, bir "ek": AmountText bunu verilen stille birleştirir
// (style.merge(AmountTextStyle): boyut ve kalınlık verilen stilden, rakam ayarı buradan gelir).
val AmountTextStyle = TextStyle(fontFeatureSettings = "tnum")
