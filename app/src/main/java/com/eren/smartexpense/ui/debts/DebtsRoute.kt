/*
 * DebtsRoute.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Borçlarım sayfasının giriş noktası: ViewModel'i alır, durumu dinler ve DebtsScreen'e verir.
 *
 * Ne işe yarar:
 *   Ekran (DebtsScreen) veri kaynağını bilmesin diye aradaki köprü. "Tutarlar gizli mi" bilgisini de
 *   uygulamanın ortak ayarından (LocalAmountsHidden) okuyup ekrana parametre olarak geçirir.
 *
 * Kullandığı dosyalar:
 *   - DebtsViewModel.kt            -> uiState, save, delete
 *   - DebtsScreen.kt               -> asıl çizim
 *   - ui/components/AmountText.kt  -> LocalAmountsHidden
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt -> Routes.DEBTS adresinin içeriği (☰ menüsü ve ana sayfa kartı bu adrese gider)
 */
package com.eren.smartexpense.ui.debts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eren.smartexpense.ui.components.LocalAmountsHidden

@Composable
fun DebtsRoute(onBack: () -> Unit) {
    val viewModel: DebtsViewModel = viewModel(factory = DebtsViewModel.Factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    DebtsScreen(
        state = state,
        amountsHidden = LocalAmountsHidden.current,
        onSave = viewModel::save,
        onDelete = viewModel::delete,
        onBack = onBack,
    )
}
