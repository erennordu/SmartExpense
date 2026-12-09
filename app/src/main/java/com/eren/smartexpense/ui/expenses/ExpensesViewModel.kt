/*
 * ExpensesViewModel.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Harcamalar ekranının ViewModel'i:
 *     expenses            -> veritabanındaki canlı liste (null = henüz gelmedi)
 *     deleteExpense(...)  -> harcamayı siler, "X silindi · GERİ AL" bildirimi gösterir;
 *                            GERİ AL'a basılırsa harcamayı ESKİ id'siyle geri koyar
 *     deleteWithUndo(...) -> (dosya düzeyinde fonksiyon) işin suspend hali; birim testi doğrudan çağırabilir
 *
 * Ne işe yarar:
 *   Silme + GERİ AL bekleme işi expensesUndoScope'ta (uygulama süreciyle yaşayan alan) çalışır; ne
 *   viewModelScope'ta ne de ekrana özel rememberCoroutineScope'ta. İkisi de sekme geri tuşuyla kapanınca
 *   iptal olur ve bildirim hâlâ ekrandayken GERİ AL çalışmazdı. Alan yalnız repository'yi ve bildirim
 *   kumandasını tutar, ViewModel'i değil.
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// Uygulama süreci yaşadığı sürece yaşayan coroutine alanı ("GERİ AL" için).
// Neden viewModelScope değil: Harcamalar sekmesindeyken geri tuşuna basılınca bu sekmenin kaydı gezinme
// yığınından çıkar, ViewModel temizlenir ve viewModelScope İPTAL OLUR. Bildirim hâlâ ekrandayken GERİ AL'ı
// bekleyen coroutine ölürse harcama geri gelmezdi. Bu alan ViewModel'e bağlı olmadığından silme+geri alma sürer.
// SupervisorJob: içindeki bir iş hata verirse diğerlerini iptal etmez.
// Dispatchers.Main.immediate: ana iş parçacığında çalışır (bildirim kumandası oradan kullanılır).
// by lazy: ilk kullanıldığında kurulur (birim testlerinde Android ana iş parçacığı olmadan dosya yüklenebilsin).
internal val expensesUndoScope: CoroutineScope by lazy {
    CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
}

// Sil + bildirim + (basılırsa) geri koy. ViewModel'den bağımsız tutuldu: yalnız repository ve kumandayı alır,
// böylece ViewModel'i yakalayıp bellekte tutmaz. expense bu çağrıya özel kopyadır.
suspend fun deleteWithUndo(
    repository: ExpenseRepository,
    expense: Expense,
    snackbar: SnackbarHostState,
    message: String,
    undoLabel: String,
) {
    repository.deleteExpense(expense)
    if (snackbar.showUndo(message, undoLabel)) {
        repository.restoreExpense(expense)
    }
}

// undoScope: null ise expensesUndoScope kullanılır; testler kendi alanını verir.
class ExpensesViewModel(
    private val repository: ExpenseRepository,
    private val undoScope: CoroutineScope? = null,
) : ViewModel() {

    // stateIn: soğuk Flow'u, ekranın sürekli okuyabildiği StateFlow'a çevirir.
    // initialValue = null: "liste henüz gelmedi" (boş liste ise "hiç harcama yok" demek).
    // WhileSubscribed(5_000): ekran 5 sn boyunca dinlemezse veritabanı sorgusunu durdurur (ekran döndürmede kapanmasın).
    val expenses: StateFlow<List<Expense>?> = repository.expenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Ekranın çağırdığı fonksiyon: işi ViewModel'den bağımsız alanda başlatır ve hemen döner.
    // repository'yi yerel değişkene alıyoruz: lambda "this"i (ViewModel'i) yakalamasın.
    fun deleteExpense(expense: Expense, snackbar: SnackbarHostState, message: String, undoLabel: String) {
        val repo = repository
        (undoScope ?: expensesUndoScope).launch { deleteWithUndo(repo, expense, snackbar, message, undoLabel) }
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
