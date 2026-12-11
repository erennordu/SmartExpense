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
 *   Hesap: FAB'ın yüksekliği 56dp + Scaffold'un FAB'ın altına bıraktığı 16dp + son satırla FAB arasında 16dp nefes.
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
val FabContentBottomPadding: Dp = 104.dp // 88 -> 104: son harcama satırının tutarı "Fiş tara" butonunun altında kalıyordu
