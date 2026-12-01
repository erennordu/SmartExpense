/*
 * Type.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulamadaki yazı stillerini (boyut, kalınlık, satır aralığı) tanımlar.
 *   Bu dosya da projeyle birlikte Android Studio tarafından hazır geldi.
 *
 * Ne işe yarar:
 *   Ekranlarda MaterialTheme.typography.headlineMedium, bodyLarge gibi
 *   yazdığımızda gelen stiller buradan çıkıyor. Böylece aynı tür yazı
 *   (başlık, gövde metni...) her ekranda aynı görünüyor.
 *
 * Kullandığı dosyalar:
 *   - Hiçbiri. Sadece Compose'un yazı sınıfları.
 *
 * Bu dosyayı kullanan:
 *   - ui/theme/Theme.kt -> Typography'yi MaterialTheme'e veriyor
 *   - Dolaylı olarak HomeScreen.kt -> MaterialTheme.typography.xxx ile
 */
package com.eren.smartexpense.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Set of Material typography styles to start with
// Burada sadece bodyLarge'ı kendimiz ayarlıyoruz. Yazmadığımız stiller
// (headlineMedium, titleMedium, labelLarge...) Material'ın varsayılan değerleriyle gelir.
// sp: yazı boyutu birimi. Kullanıcı telefonda yazıyı büyütürse sp ile verilen yazılar da büyür.
val Typography = Typography(
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default, // telefonun varsayılan yazı tipi
        fontWeight = FontWeight.Normal,  // kalın değil, normal
        fontSize = 16.sp,
        lineHeight = 24.sp,              // satırlar arası yükseklik
        letterSpacing = 0.5.sp           // harfler arası boşluk
    )
    /* Other default text styles to override
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    )
    */
)
