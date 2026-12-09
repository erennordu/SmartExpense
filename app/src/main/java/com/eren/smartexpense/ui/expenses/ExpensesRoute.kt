/*
 * ExpensesRoute.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "expenses" (Harcamalar) sekmesinin giriş noktası. ŞİMDİLİK basit bir taslak (stub): bütün harcamaları
 *   alt alta listeler (ikon, mağaza, kategori, tutar); bir satıra dokununca o harcamayı düzenlemeye açar.
 *   Hiç harcama yoksa "Fiş tara" ve "Elle gir" butonlu boş ekran gösterir.
 *   HCI Harcamalar ekranı (Görev 3) bu dosyanın İÇİNİ yeniden yazacak; imza DEĞİŞMEYECEK.
 *
 * Ne işe yarar:
 *   Alt sekmeler eklendiği için "Harcamalar" sekmesinin şimdiden çalışan bir ekranı olsun diye.
 *
 * Kullandığı dosyalar:
 *   - SmartExpenseApplication.kt -> AppContainer.expenseRepository.expenses (canlı harcama listesi)
 *   - ui/components/CategoryVisuals.kt -> CategoryIcon
 *   - ui/components/AmountText.kt      -> AmountText (gizleme ayarına uyan tutar)
 *   - ui/states/StateViews.kt          -> EmptyStateView (liste boşken)
 *   - res/values/strings.xml, strings_app.xml -> nav_expenses, expenses_placeholder_empty_..., add_menu_manual, scan_fab
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt -> NavHost'taki "expenses" adresinde çizer
 */
package com.eren.smartexpense.ui.expenses

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eren.smartexpense.R
import com.eren.smartexpense.SmartExpenseApplication
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.ui.components.AmountText
import com.eren.smartexpense.ui.components.CategoryIcon
import com.eren.smartexpense.ui.states.EmptyStateView

@Composable
fun ExpensesRoute(onEditExpense: (Long) -> Unit, onScanReceipt: () -> Unit, onAddManually: () -> Unit) {
    val context = LocalContext.current
    // remember: akışı her yeniden çizimde tekrar almamak için bir kez alıp saklar.
    val expensesFlow = remember {
        (context.applicationContext as SmartExpenseApplication).container.expenseRepository.expenses
    }
    // null başlangıç: "liste henüz gelmedi". Gelmeden boş ekranı göstermeyelim (yanıp sönmesin).
    val expenses: List<Expense>? by expensesFlow.collectAsStateWithLifecycle(initialValue = null)
    val list = expenses ?: return

    if (list.isEmpty()) {
        EmptyStateView(
            emoji = "🧾",
            title = stringResource(R.string.expenses_placeholder_empty_title),
            message = stringResource(R.string.expenses_placeholder_empty_message),
            primaryLabel = stringResource(R.string.scan_fab),
            onPrimary = onScanReceipt,
            secondaryLabel = stringResource(R.string.add_menu_manual),
            onSecondary = onAddManually,
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.nav_expenses),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(16.dp),
        )
        LazyColumn(modifier = Modifier.weight(1f)) {
            // key: Compose'un satırları id ile tanıması (silinince doğru satır kalksın).
            items(list, key = { it.id }) { expense ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable { onEditExpense(expense.id) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CategoryIcon(expense.category, size = 40.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(expense.storeName, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = stringResource(expense.category.labelRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    AmountText(expense.amountInKurus, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
