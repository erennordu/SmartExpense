/*
 * Color.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   HCI tasarımının (design/hci/mockup.html) renk jetonlarını (token) isimlendirip saklar.
 *   Her rengin iki hali var: açık tema (Light...) ve koyu tema (Dark...).
 *   Renk jetonu (token): "ana renk", "ikinci yazı rengi", "artış kırmızısı" gibi bir GÖREVE verilmiş renk.
 *   Ekranlar rengin kendisini değil, görevini bilir; tema değişince görevin rengi değişir.
 *
 * Ne işe yarar:
 *   Renkler tek yerde durduğu için bir rengi değiştirmek için sadece burası yeterli.
 *   Ekranlar bu dosyayı doğrudan kullanmaz: renkler Theme.kt üzerinden
 *   MaterialTheme.colorScheme.xxx (Material'ın kendi görevleri) ve MaterialTheme.extraColors.xxx
 *   (Material'da karşılığı olmayan görevler: artış/azalış, uyarı, yapay zekâ) ile gelir.
 *
 * Kullandığı dosyalar:
 *   - Hiçbiri. Sadece Compose'un Color sınıfı.
 *
 * Bu dosyayı kullanan:
 *   - ui/theme/Theme.kt -> açık ve koyu renk şemasını (ColorScheme) ve ExtraColors'u bu renklerle kurar
 */
package com.eren.smartexpense.ui.theme

import androidx.compose.ui.graphics.Color

// Renk kodu okuma: 0xFF 2457D6
//   0x     -> Kotlin'de "bu sayı onaltılık (hex) yazıldı" demek
//   FF     -> saydamlık (FF = tamamen görünür)
//   2457D6 -> kırmızı (24), yeşil (57), mavi (D6) miktarları
// Değerler mockup.html'deki CSS değişkenlerinden birebir alındı (yorumda CSS adı var).

// ---------- Açık tema ----------
val LightBackground = Color(0xFFF6F7FA)       // --bg: ekranın zemini
val LightSurface = Color(0xFFFFFFFF)          // --sf: kartların zemini
val LightSurfaceVariant = Color(0xFFEDEFF4)   // --sv: çip, ikon kutusu gibi ikincil zemin
val LightText = Color(0xFF1A1C22)             // --tx: ana yazı
val LightText2 = Color(0xFF545A68)            // --tx2: ikinci (soluk) yazı
val LightOutline = Color(0xFFDADDE5)          // --ol: çerçeve ve ayırıcı çizgi
val LightPrimary = Color(0xFF2457D6)          // --p: ana renk (butonlar, seçili öğe)
val LightOnPrimary = Color(0xFFFFFFFF)        // --onp: ana rengin üstündeki yazı
val LightPrimaryContainer = Color(0xFFE3EAFB) // --pc: seçili sekme, seçili çip zemini
val LightUp = Color(0xFFC62828)               // --up: harcama ARTTI (kötü haber, kırmızı)
val LightUpContainer = Color(0xFFFDECEA)      // --upc: artış çipinin zemini
val LightDown = Color(0xFF1B7F3B)             // --dn: harcama AZALDI (iyi haber, yeşil)
val LightDownContainer = Color(0xFFE6F4EA)    // --dnc: azalış çipinin zemini
val LightWarn = Color(0xFF7A4D00)             // --wr: "kontrol et" uyarı yazısı
val LightWarnContainer = Color(0xFFFFF1CC)    // --wrc: uyarı kartının zemini (sarı)
val LightWarnBorder = Color(0xFFE0A800)       // --wrb: uyarı kartının çerçevesi
val LightAi = Color(0xFF6B4BD8)               // --ai: yapay zekâ vurgusu (mor)
val LightAiContainer = Color(0xFFEFEAFD)      // --aic: yapay zekâ kutusunun zemini

// ---------- Koyu tema ----------
// Saf siyah değil koyu gri (#121212): saf siyah üstünde parlak yazı gözü yorar.
// Renkler de daha soluk (doygunluğu az): koyu zeminde parlak renk "titreşir".
val DarkBackground = Color(0xFF121212)
val DarkSurface = Color(0xFF1E1F24)
val DarkSurfaceVariant = Color(0xFF2A2B31)
val DarkText = Color(0xFFE6E7EB)
val DarkText2 = Color(0xFFA9ADB8)
val DarkOutline = Color(0xFF34363D)
val DarkPrimary = Color(0xFF9DB5FF)
val DarkOnPrimary = Color(0xFF0E1A3D)
val DarkPrimaryContainer = Color(0xFF26304D)
val DarkUp = Color(0xFFFF8A80)
val DarkUpContainer = Color(0xFF3B2220)
val DarkDown = Color(0xFF81D99A)
val DarkDownContainer = Color(0xFF1C3324)
val DarkWarn = Color(0xFFFFD27A)
val DarkWarnContainer = Color(0xFF3A3018)
val DarkWarnBorder = Color(0xFFC99A2E)
val DarkAi = Color(0xFFC3B2FF)
val DarkAiContainer = Color(0xFF2C2645)
