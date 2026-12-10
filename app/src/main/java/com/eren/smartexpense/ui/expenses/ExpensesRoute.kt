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
 *   - MainActivity.kt -> NavHost'taki "expenses" adresinde çizer; yeni eklenen harcamanın id'sini highlightedExpenseId olarak verir
 */
package com.eren.smartexpense.ui.expenses

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.components.LocalAppSnackbar
import com.eren.smartexpense.ui.subscriptions.SubscriptionsRoute
import java.time.LocalDate

@Composable
fun ExpensesRoute(
    onEditExpense: (Long) -> Unit,
    onScanReceipt: () -> Unit,
    onAddManually: () -> Unit,
    // Yeni kaydedilen harcamanın id'si (yoksa null). MainActivity "kaydedildi · GERİ AL" bildirimi açıkken verir.
    highlightedExpenseId: Long? = null,
) {
    // viewModel(factory = ...): ViewModel'i Factory'deki tarifle kurar; ekran döndürülünce aynısını verir.
    val viewModel: ExpensesViewModel = viewModel(factory = ExpensesViewModel.Factory)
    // null: liste henüz gelmedi. Gelmeden boş ekranı göstermeyelim.
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    // today: "bugün". Uygulama gece yarısını aşıp arka plandan dönerse BUGÜN/DÜN başlıkları bayatlamasın diye
    // ekrana her dönüşte (ON_RESUME) yeniden okunur. LifecycleEventEffect: yaşam döngüsü olayında blok çalıştırır.
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { today = LocalDate.now() }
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
        today = today,
        // Vurgulanacak satırın id'si ExpensesScreen'e iletilir; boyama ve kaydırma orada yapılır.
        highlightedExpenseId = highlightedExpenseId,
        // Abonelikler sekmesi: seçilince SubscriptionsRoute çizilir (kendi ViewModel'ini kendisi alır).
        subscriptionsContent = { contentModifier -> SubscriptionsRoute(contentModifier) },
    )
}
