/*
 * Type.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulamadaki yazı stillerini (boyut, kalınlık, satır aralığı) tanımlar: Typography.
 *   Bu dosya da projeyle birlikte Android Studio şablonundan hazır geldi.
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
 *   - Dolaylı olarak (MaterialTheme.typography.xxx ile):
 *       ui/home/HomeScreen.kt, ui/addexpense/AddExpenseScreen.kt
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
