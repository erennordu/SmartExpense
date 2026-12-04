/*
 * Color.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulamanın kendi renklerini isimlendirip saklar (mor, gri-mor, pembe tonları ve
 *   "tasarruf" yeşili). İlk altı renk projeyle birlikte Android Studio şablonundan hazır geldi.
 *
 * Ne işe yarar:
 *   UI katmanının görünüşünün bir parçası. Renkleri kodun içine tek tek yazmak yerine burada
 *   bir kez tanımlayıp adlarıyla kullanıyoruz; bir rengi değiştirmek için sadece burası yeterli.
 *   Ekranlar bu renkleri doğrudan kullanmaz, Theme.kt üzerinden MaterialTheme.colorScheme ile alır.
 *
 * Kullandığı dosyalar:
 *   - Hiçbiri. Sadece Compose'un Color sınıfı.
 *
 * Bu dosyayı kullanan:
 *   - ui/theme/Theme.kt -> mor/gri-mor/pembe renklerden açık ve koyu renk şemasını kuruyor
 *   - ui/summary/SummaryScreen.kt -> SavingsGreenLight / SavingsGreenDark: geçen aya göre azalan harcamanın rengi
 *
 * Not: Android 12 ve üstü telefonlarda Theme.kt duvar kâğıdından üretilen renkleri
 * (dynamic color) kullandığı için bu renkler sadece daha eski telefonlarda görünür.
 */
package com.eren.smartexpense.ui.theme

import androidx.compose.ui.graphics.Color

// Renk kodu okuma: 0xFF D0BCFF
//   0x     -> Kotlin'de "bu sayı onaltılık (hex) yazıldı" demek
//   FF     -> saydamlık (FF = tamamen görünür)
//   D0BCFF -> kırmızı (D0), yeşil (BC), mavi (FF) miktarları
//
// Sondaki 80 / 40 sayıları rengin açıklık tonu:
//   80'ler açık tonlar -> koyu temada kullanılıyor (koyu zeminde açık renk okunur)
//   40'lar koyu tonlar -> açık temada kullanılıyor
val Purple80 = Color(0xFFD0BCFF)
val PurpleGrey80 = Color(0xFFCCC2DC)
val Pink80 = Color(0xFFEFB8C8)

val Purple40 = Color(0xFF6650a4)
val PurpleGrey40 = Color(0xFF625b71)
val Pink40 = Color(0xFF7D5260)

// Geçen aya göre HARCAMA AZALDI rengi (iyi haber = yeşil). Şema dışı, kendi rengimiz; MaterialTheme'de
// "yeşil" diye hazır bir rol olmadığı için burada adlandırıyoruz. İki ton var çünkü tek yeşil iki zeminde
// birden okunmaz: koyu yeşil açık zeminde, açık yeşil koyu zeminde net görünür.
val SavingsGreenLight = Color(0xFF2E7D32) // açık temada (koyu ton)
val SavingsGreenDark = Color(0xFF81C784)  // koyu temada (açık ton)
