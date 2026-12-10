/*
 * SubscriptionsRoute.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Abonelikler görünümünün giriş noktası: ViewModel'i alır, durumu dinler ve SubscriptionsScreen'e verir.
 *
 * Ne işe yarar:
 *   Ekran (SubscriptionsScreen) veri kaynağını bilmesin diye aradaki köprü. Durum gelmediyse hiçbir şey çizmez.
 *
 * Kullandığı dosyalar:
 *   - SubscriptionsViewModel.kt -> uiState, save, delete
 *   - SubscriptionsScreen.kt    -> asıl çizim
 *
 * Bu dosyayı kullananlar:
 *   - ui/expenses/ExpensesRoute.kt -> "Abonelikler" sekmesinin içeriği olarak
 */
package com.eren.smartexpense.ui.subscriptions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun SubscriptionsRoute(modifier: Modifier = Modifier) {
    val viewModel: SubscriptionsViewModel = viewModel(factory = SubscriptionsViewModel.Factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val current = state ?: return
    // İlk abonelik kaydedilince bildirim izni bir kez sorulur.
    val askNotificationPermission = rememberAskNotificationPermissionOnce()
    SubscriptionsScreen(
        state = current,
        onSave = viewModel::save,
        onDelete = viewModel::delete,
        onFirstSubscriptionSaved = askNotificationPermission,
        modifier = modifier,
    )
}
