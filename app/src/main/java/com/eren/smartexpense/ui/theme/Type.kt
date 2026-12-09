/*
 * Type.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulamadaki yazı stillerini (boyut, kalınlık, satır aralığı) tanımlar: Typography.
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Burada sadece bodyLarge'ı kendimiz ayarlıyoruz. Yazmadığımız stiller
// (headlineMedium, titleMedium, labelLarge...) Material'ın varsayılan değerleriyle gelir;
// istersek onları da buraya ekleyip değiştirebiliriz.
// sp: yazı boyutu birimi. Kullanıcı telefonda yazıyı büyütürse sp ile verilen yazılar da büyür.
val Typography = Typography(
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default, // telefonun varsayılan yazı tipi
        fontWeight = FontWeight.Normal,  // kalın değil, normal
        fontSize = 16.sp,
        lineHeight = 24.sp,              // satırlar arası yükseklik
        letterSpacing = 0.5.sp           // harfler arası boşluk
    )
)

// Tutar yazılarının ek stili. fontFeatureSettings: yazı tipinin isteğe bağlı özelliklerini açar.
// "tnum" (tabular numbers): her rakam AYNI genişlikte çizilir. Normalde "1" dar, "8" geniştir; alt alta
// duran tutarlarda basamaklar kayar ve karşılaştırmak zorlaşır. tnum ile virgüller ve basamaklar hizalanır.
// Tek başına bir stil değil, bir "ek": AmountText bunu verilen stille birleştirir
// (style.merge(AmountTextStyle): boyut ve kalınlık verilen stilden, rakam ayarı buradan gelir).
val AmountTextStyle = TextStyle(fontFeatureSettings = "tnum")
