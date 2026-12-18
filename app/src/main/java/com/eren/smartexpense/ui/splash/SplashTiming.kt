/*
 * SplashTiming.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Açılıştaki logo hareketi (drawable-v31/splash_logo.xml) bitti mi, onu hesaplar.
 *
 * Ne işe yarar:
 *   Uygulama hareketten daha hızlı açılırsa logo yarıda kesilirdi; MainActivity bu yüzden hareket bitene kadar
 *   bekler. Süre, uygulama sürecinin başladığı andan sayılır: uygulama zaten açıkken (arka plandan dönüş) süreç
 *   çoktan başlamıştır, hiç beklenmez. Telefon yavaşsa ve açılış zaten uzun sürdüyse de ek bekleme olmaz.
 *
 * Kullandığı dosyalar: (yok)
 *
 * Bu dosyayı kullanan:
 *   - MainActivity.kt -> setKeepOnScreenCondition içinde
 */
package com.eren.smartexpense.ui.splash

// splash_logo.xml'deki hareketin toplam süresi.
const val SPLASH_ANIMATION_MS = 1350L

fun isLogoStillPlaying(processStartMs: Long, nowMs: Long): Boolean =
    nowMs - processStartMs < SPLASH_ANIMATION_MS
