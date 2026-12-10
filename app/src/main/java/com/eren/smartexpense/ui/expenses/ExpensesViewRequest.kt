/*
 * ExpensesViewRequest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Küçük bir "istek bayrağı": ana sayfadaki Abonelikler kartında "Tümü ›"ye basılınca showSubscriptions = true
 *   yapılır ve Harcamalar sekmesine geçilir; ExpensesScreen bayrağı görünce "Abonelikler" görünümünü seçer
 *   ve bayrağı hemen söndürür (bir kez kullanılır).
 *
 * Ne işe yarar:
 *   Ekranlar birbirini tanımadığı için sekme açılırken "hangi görünüm" bilgisini taşımanın en basit yolu.
 *   mutableStateOf: değişince Compose'u uyandıran değer.
 *
 * Kullananlar:
 *   - MainActivity.kt (home -> onOpenSubscriptions) bayrağı kaldırır; ui/expenses/ExpensesScreen.kt tüketir
 */
package com.eren.smartexpense.ui.expenses

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object ExpensesViewRequest {
    var showSubscriptions by mutableStateOf(false)
}
