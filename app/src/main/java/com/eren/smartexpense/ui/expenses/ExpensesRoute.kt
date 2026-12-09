/*
 * ExpensesRoute.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "expenses" (Harcamalar) sekmesinin giriş noktası. ViewModel'i alır, listeyi dinler ve ExpensesScreen'e verir.
 *   Silme gelince ViewModel'e "sil, 'X silindi · GERİ AL' göster" der.
 *
 * Ne işe yarar:
 *   Ekran (ExpensesScreen) veri kaynağını bilmesin, sadece verilen listeyi çizsin diye aradaki köprü.
 *   Liste henüz gelmediyse hiçbir şey çizmez (boş ekran bir an yanıp sönmesin).
 *
 * Kullandığı dosyalar:
 *   - ExpensesViewModel.kt -> liste ve deleteExpense
 *   - ExpensesScreen.kt    -> asıl ekran
 *   - ui/components/AppSnackbar.kt -> LocalAppSnackbar: uygulamanın tek bildirim kumandası
 *   - res/values/strings_app.xml -> snackbar_deleted ("%1$s silindi"), snackbar_undo ("GERİ AL")
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt -> NavHost'taki "expenses" adresinde çizer (imza değişmez)
 */
package com.eren.smartexpense.ui.expenses

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.components.LocalAppSnackbar

@Composable
fun ExpensesRoute(onEditExpense: (Long) -> Unit, onScanReceipt: () -> Unit, onAddManually: () -> Unit) {
    // viewModel(factory = ...): ViewModel'i Factory'deki tarifle kurar; ekran döndürülünce aynısını verir.
    val viewModel: ExpensesViewModel = viewModel(factory = ExpensesViewModel.Factory)
    // null: liste henüz gelmedi. Gelmeden boş ekranı göstermeyelim.
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val list = expenses ?: return

    // Bildirim kumandası ve yazıları. Yazıları silme anında (tıklama içinde) okumak için resources (kaynak okuyucu) alıyoruz:
    // stringResource sadece composable içinde çalışır, tıklama fonksiyonu composable değildir.
    val snackbar = LocalAppSnackbar.current
    val resources = LocalResources.current

    ExpensesScreen(
        expenses = list,
        onEditExpense = onEditExpense,
        onDeleteExpense = { expense ->
            viewModel.deleteExpense(
                expense = expense,
                snackbar = snackbar,
                message = resources.getString(R.string.snackbar_deleted, expense.storeName),
                undoLabel = resources.getString(R.string.snackbar_undo),
            )
        },
        onScanReceipt = onScanReceipt,
        onAddManually = onAddManually,
    )
}
