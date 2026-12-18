/*
 * IncomeRoute.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Gelirlerim sayfasının "bağlantı" katmanı: IncomeViewModel'i oluşturur, durumunu dinler ve
 *   IncomeScreen'e verir; ekrandaki olayları ViewModel'in fonksiyonlarına bağlar.
 *
 * Ne işe yarar:
 *   IncomeScreen ViewModel'siz kalır, böylece testte sahte durumla çizilebilir (DebtsRoute ile aynı kalıp).
 *
 * Kullandığı dosyalar:
 *   - ui/income/IncomeViewModel.kt, ui/income/IncomeScreen.kt, ui/components/AmountText.kt (LocalAmountsHidden)
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt -> Routes.INCOME adresinde çizer
 */
package com.eren.smartexpense.ui.income

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.subscriptions.rememberAskNotificationPermissionOnce

@Composable
// onEditExpense: Gider tarafında bir harcamaya dokununca (düzenleme formu). onOpenExpenses: "Tüm harcamalar ›".
fun IncomeRoute(onBack: () -> Unit, onEditExpense: (Long) -> Unit = {}, onOpenExpenses: () -> Unit = {}) {
    val viewModel: IncomeViewModel = viewModel(factory = IncomeViewModel.Factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Maaş günü bildirimi gidebilsin diye izin bir kez sorulur (daha önce sorulduysa bir şey yapmaz).
    val askNotificationPermission = rememberAskNotificationPermissionOnce()
    IncomeScreen(
        state = state,
        amountsHidden = LocalAmountsHidden.current,
        onSaveRecurring = {
            viewModel.saveRecurring(it)
            askNotificationPermission()
        },
        onSaveOneTime = viewModel::saveOneTime,
        onDeleteRecurring = viewModel::deleteRecurring,
        onDeleteOneTime = viewModel::deleteOneTime,
        onBack = onBack,
        onAddExtra = viewModel::addExtra,
        onEditExpense = onEditExpense,
        onOpenExpenses = onOpenExpenses,
    )
}
