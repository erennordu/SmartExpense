/*
 * AskViewModel.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Soru ekranının arkasındaki mantık. ask(soru) çağrılınca sırayla:
 *     1) soruyu ve "Düşünüyorum…" balonunu listeye ekler,
 *     2) QuestionParser ile soruyu SpendingQuery'ye çevirtir (Claude'a internet isteği),
 *     3) Room'daki harcamaları okur ve answerQuery ile cevabı HESAPLAR (para hesabı Claude'da değil, bizde),
 *     4) "Düşünüyorum…" balonunu cevapla (hata olursa hata balonuyla) değiştirir.
 *   Durum AskUiState olarak uiState'ten akar.
 *
 * Ne işe yarar:
 *   MVVM'deki "ViewModel": AskScreen sadece çizer, sorunun nasıl cevaplanacağı burada. Sohbet burada
 *   durduğu için telefon yan çevrilince kaybolmaz. Ekrandan çıkılınca (geri) ViewModel de silinir ve
 *   sohbet silinir; sohbet veritabanına kaydedilmez (tasarım böyle).
 *
 * Kullandığı dosyalar:
 *   - data/ask/QuestionParser.kt   -> soruyu sorguya çeviren sözleşme (constructor'dan gelir)
 *   - data/ask/SpendingAnswer.kt   -> answerQuery: sorgu + harcamalar -> cevap
 *   - data/model/Expense.kt        -> harcama listesinin eleman tipi
 *   - data/receipt/ReceiptScanner.kt -> ReceiptScanException: hata türüne göre mesaj seçmek için
 *   - ui/ask/ChatMessage.kt        -> ChatMessage ve AskUiState
 *   - ui/scan/ReceiptScanViewModel.kt -> scanErrorMessage: geçersiz anahtar mesajı ortak
 *   - AppContainer.kt              -> Factory, parser'ı ve harcama akışını oradan alıyor
 *   - lifecycle-viewmodel-compose, kotlinx-coroutines -> ViewModel, viewModelScope, MutableStateFlow
 *
 * Bu dosyayı kullananlar:
 *   - ui/ask/AskRoute.kt -> "ask" sekmesinin içinde viewModel(factory = AskViewModel.Factory) ile ister;
 *                        uiState'i AskScreen'e, ask fonksiyonunu onAsk'a bağlar
 *
 * Veri yolu: AskScreen -> ask(soru) -> QuestionParser.parse -> answerQuery(sorgu, Room harcamaları)
 *            -> uiState -> AskScreen
 */
package com.eren.smartexpense.ui.ask

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.eren.smartexpense.R
import com.eren.smartexpense.SmartExpenseApplication
import com.eren.smartexpense.data.ask.QuestionParser
import com.eren.smartexpense.data.ask.answerQuery
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.receipt.ReceiptScanException
import com.eren.smartexpense.ui.scan.scanErrorMessage
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Hata -> mesaj eşlemesi (top-level: ViewModel olmadan test edilebilir). Anahtar yok / geçersiz / ağ hatası
// Anahtar yok ve ağ hatası için soru ekranına özel mesajlar var: taramadaki mesajlar "elle girebilirsin"
// der, bu ekranda yanlış olurdu. Geçersiz anahtar mesajı iki ekranda da aynı olduğundan taramadan alınır.
// ReceiptScanException.Unreadable'ın mesajı "Fiş okunamadı"dır; soru ekranında anlamsız olacağı için
// o ve beklenmeyen her hata "Soruyu anlayamadım" mesajına gider.
@StringRes
fun askErrorMessage(error: Throwable): Int = when (error) {
    is ReceiptScanException.NoApiKey -> R.string.ask_error_no_key
    is ReceiptScanException.Network -> R.string.ask_error_network
    is ReceiptScanException.InvalidKey -> scanErrorMessage(error)

    else -> R.string.ask_error_not_understood
}

class AskViewModel(
    private val parser: QuestionParser,
    // Flow: zamanla değişen değerler akışı. Room, liste değiştikçe yeni liste gönderir; biz sadece
    // soru sorulduğu andaki güncel listeyi okuruz (aşağıda first()).
    private val expenses: Flow<List<Expense>>,
) : ViewModel() {

    // MutableStateFlow: "şu anki değeri" olan, değiştirilebilir akış. private: sadece bu sınıf değiştirir.
    private val _uiState = MutableStateFlow(AskUiState())

    // Ekrana sadece-okunur hali açılır; ekran dinler ama değiştiremez (ReceiptScanViewModel'deki kalıp).
    val uiState: StateFlow<AskUiState> = _uiState.asStateFlow()

    fun ask(question: String) {
        // trim: baştaki ve sondaki boşlukları atar.
        val trimmed = question.trim()
        // Boş soruyu hiç işleme alma.
        if (trimmed.isEmpty()) return

        // update { }: değeri "eskisinden yenisini üret" diye güvenli değiştirir; kontrol ve değişiklik tek adımda
        // yapıldığı için iki istek aynı anda gelse de sadece biri isAsking'i false'tan true'ya çevirebilir.
        // (update çakışmada lambda'yı yeniden çalıştırabilir; bu yüzden accepted her seferinde baştan atanır.)
        // copy: data class'ın bir kopyasını, verdiğimiz alanlar değişmiş halde üretir.
        // Liste + eleman: sonuna eleman eklenmiş yeni liste.
        var accepted = false
        _uiState.update { state ->
            if (state.isAsking) {
                accepted = false
                state
            } else {
                accepted = true
                state.copy(messages = state.messages + ChatMessage.Question(trimmed) + ChatMessage.Thinking, isAsking = true)
            }
        }
        // Önceki soru hâlâ cevaplanıyorsa bu istek sayılmadı: bir şey başlatma.
        if (!accepted) return

        // viewModelScope.launch: bir coroutine başlatır. Bu coroutine ana iş parçacığında (Main) çalışır; ekran
        // donmaz çünkü parser ağ çağrısını Dispatchers.IO'ya geçirir ve cevap beklerken coroutine askıya
        // alınır (suspend), ana iş parçacığını bloklamaz. ViewModel silinirse iş kendiliğinden iptal edilir.
        viewModelScope.launch {
            val reply: ChatMessage = try {
                val query = parser.parse(trimmed)
                // first(): akışın ilk (yani şu anki güncel) listesini alıp akışı dinlemeyi bırakır.
                ChatMessage.Answer(answerQuery(query, expenses.first()))
            } catch (e: CancellationException) {
                // İptal bir hata değildir; yutarsak coroutine düzgün kapanmaz. Aynen yukarı fırlatıyoruz.
                throw e
            } catch (e: Exception) {
                ChatMessage.Error(askErrorMessage(e))
            }
            // Listedeki "Düşünüyorum…" balonunu cevapla değiştir, kalanları olduğu gibi bırak.
            _uiState.update { state ->
                state.copy(
                    messages = state.messages.map { if (it === ChatMessage.Thinking) reply else it },
                    isAsking = false,
                )
            }
        }
    }

    companion object {
        // SummaryViewModel.Factory ile aynı kalıp: gerekenleri AppContainer'dan alıp ViewModel'i kurar.
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as SmartExpenseApplication
                AskViewModel(
                    parser = application.container.questionParser,
                    expenses = application.container.expenseRepository.expenses,
                )
            }
        }
    }
}
