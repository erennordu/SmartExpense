/*
 * FabSpacing.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   FabContentBottomPadding: "📷 Fiş tara" butonunun (FAB) altında kalan ekranlarda içeriğin en altına
 *   bırakılan boşluk. Tek bir sabit (değişmeyen değer).
 *
 * Ne işe yarar:
 *   FAB, MainActivity'deki Scaffold'da içeriğin ÜSTÜNDE yüzer. İçeriğin altında boşluk bırakmazsak listenin son
 *   satırı ya da boş durumun son butonu FAB'ın altında kalır ve dokunulamaz. Eskiden Ana sayfa 88dp, Harcamalar
 *   96dp yazıyordu; aynı iş için iki farklı sayı kafa karıştırır. Şimdi hepsi bu sabiti kullanır: değiştirmek
 *   gerekirse tek yerden değişir.
 *   Eski hesap (FAB yüzerken) 104dp idi; FAB kalkınca 24dp nefes payı yetiyor (aşağıdaki not).
 *
 * Kullandığı dosyalar:
 *   - Compose'un dp birimi (androidx.compose.ui.unit)
 *
 * Bu dosyayı kullananlar:
 *   - ui/home/HomeScreen.kt         -> kaydırılan içeriğin alt boşluğu
 *   - ui/expenses/ExpensesScreen.kt -> LazyColumn'un contentPadding'i (alt)
 *   - ui/states/StateViews.kt       -> EmptyStateView'in alt boşluğu (son buton / not FAB'ın altında kalmasın)
 */
package com.eren.smartexpense.ui.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// val (const değil): Dp bir Kotlin "value class"; const val sadece sayı ve yazı gibi temel tiplerle olur.
// 104 -> 24: "Fiş tara" artık içeriğin üstünde yüzen bir buton değil, alt çubuğun (AppBottomBar) ortasındaki düğme.
// Çubuk Scaffold'un bottomBar yuvasında olduğu için içerik zaten çubuğun (ve yükselen düğmenin) üstünde biter;
// burada yalnızca son satırla çubuk arasına küçük bir nefes payı kalıyor.
val FabContentBottomPadding: Dp = 24.dp
