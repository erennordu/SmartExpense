/*
 * ExpensesViewModel.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Harcamalar ekranının ViewModel'i:
 *     expenses            -> veritabanındaki canlı liste (null = henüz gelmedi)
 *     deleteExpense(...)  -> harcamayı siler, "X silindi · GERİ AL" bildirimi gösterir;
 *                            GERİ AL'a basılırsa harcamayı ESKİ id'siyle geri koyar
 *     deleteWithUndo(...) -> aynı işin suspend hali (birim testi doğrudan çağırabilsin diye)
 *
 * Ne işe yarar:
 *   Silmeyi viewModelScope'ta yapıyoruz: bu coroutine alt sekmeler arasında gezince ya da ekran döndürülünce
 *   ölmez. (Ekrana özel rememberCoroutineScope, ekran composition'dan çıkınca iptal olurdu; kullanıcı silip
 *   hemen başka sekmeye geçse GERİ AL çalışmazdı.)
 *   Her silme KENDİ Expense kopyasını fonksiyon parametresinde tutar. İkinci bir silme birinciyi geçersiz
 *   kılmaz: showUndo önceki bildirimi kapatıp onun çağrısı için false döndürür (birinci silme artık geri
 *   alınamaz, bildirimi kapandı); ikinci bildirimde GERİ AL'a basılınca ikinci harcama geri gelir.
 *   Yani her GERİ AL yalnız kendi bildiriminin harcamasını geri koyar, hiçbiri karışmaz.
 *
 * Kullandığı dosyalar:
 *   - data/ExpenseRepository.kt -> expenses, deleteExpense, restoreExpense
 *   - ui/components/AppSnackbar.kt -> showUndo (bildirimi gösterir, GERİ AL'a basıldı mı döner)
 *   - SmartExpenseApplication.kt -> Factory, AppContainer'dan repository'yi alır
 *
 * Bu dosyayı kullananlar:
 *   - ui/expenses/ExpensesRoute.kt -> viewModel(factory = ExpensesViewModel.Factory)
 *   - test/.../ui/expenses/ExpensesViewModelTest.kt -> silme ve geri alma testleri
 */
package com.eren.smartexpense.ui.expenses

import androidx.compose.material3.SnackbarHostState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.eren.smartexpense.SmartExpenseApplication
import com.eren.smartexpense.data.ExpenseRepository
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.ui.components.showUndo
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ExpensesViewModel(private val repository: ExpenseRepository) : ViewModel() {

    // stateIn: soğuk Flow'u, ekranın sürekli okuyabildiği StateFlow'a çevirir.
    // initialValue = null: "liste henüz gelmedi" (boş liste ise "hiç harcama yok" demek).
    // WhileSubscribed(5_000): ekran 5 sn boyunca dinlemezse veritabanı sorgusunu durdurur (ekran döndürmede kapanmasın).
    val expenses: StateFlow<List<Expense>?> = repository.expenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Ekranın çağırdığı fonksiyon: işi viewModelScope'ta başlatır ve hemen döner.
    fun deleteExpense(expense: Expense, snackbar: SnackbarHostState, message: String, undoLabel: String) {
        viewModelScope.launch { deleteWithUndo(expense, snackbar, message, undoLabel) }
    }

    // Önce siler, sonra bildirimi gösterip bekler. GERİ AL'a basıldıysa AYNI nesneyi (aynı id, tarih,
    // fromReceipt) geri koyar. expense parametresi bu çağrıya özel; başka bir silme onu değiştiremez.
    suspend fun deleteWithUndo(expense: Expense, snackbar: SnackbarHostState, message: String, undoLabel: String) {
        repository.deleteExpense(expense)
        if (snackbar.showUndo(message, undoLabel)) {
            repository.restoreExpense(expense)
        }
    }

    companion object {
        // Factory: ViewModel'i nasıl kuracağımızı söyleyen tarif (HomeViewModel ile aynı kalıp).
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as SmartExpenseApplication
                ExpensesViewModel(application.container.expenseRepository)
            }
        }
    }
}
