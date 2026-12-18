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
 *   Soru yerine "dün Migros'a 250 TL ekle" gibi bir KAYIT isteği gelirse (ADD_EXPENSE): buildExpenseDraft taslağı
 *   doğrular; hazırsa sohbette "Şunu kaydedeyim mi?" kartı çıkar. Kayıt ancak kullanıcı Kaydet'e basınca
 *   confirmSuggestion ile yazılır; undoSuggestion ("Geri al") kaydı siler.
 *   editSuggestion ("Düzenle") kartı forma devreder (HandedOff) ve taslağı verir; böylece formda kaydedip
 *   dönünce karttaki Kaydet aynı harcamayı ikinci kez yazmaz.
 *   Ek dosyalar: data/ask/ExpenseDraft.kt (doğrulama), data/ExpenseRepository.kt (saveExpense/deleteExpense'in gerçek karşılığı).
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
import com.eren.smartexpense.data.ask.DraftResult
import com.eren.smartexpense.data.ask.ExpenseDraft
import com.eren.smartexpense.data.ask.QueryType
import com.eren.smartexpense.data.ask.QuestionParser
import com.eren.smartexpense.data.ask.answerQuery
import com.eren.smartexpense.data.ask.buildExpenseDraft
import com.eren.smartexpense.data.ask.toExpense
import com.eren.smartexpense.data.model.Expense
import java.time.LocalDate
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
// Anahtar yok, ağ hatası ve hizmet kullanılamıyor için soru ekranına özel mesajlar var: taramadaki mesajlar "elle girebilirsin"
// der, bu ekranda yanlış olurdu. Geçersiz anahtar mesajı iki ekranda da aynı olduğundan taramadan alınır.
// ReceiptScanException.Unreadable'ın mesajı "Fiş okunamadı"dır; soru ekranında anlamsız olacağı için
// o ve beklenmeyen her hata "Soruyu anlayamadım" mesajına gider.
@StringRes
fun askErrorMessage(error: Throwable): Int = when (error) {
    is ReceiptScanException.NoApiKey -> R.string.ask_error_no_key
    is ReceiptScanException.Network -> R.string.ask_error_network
    is ReceiptScanException.InvalidKey -> scanErrorMessage(error)
    // Bakiye bitti / Claude yoğun: soruyu değiştirmek işe yaramaz, "anlayamadım" demek yanıltırdı.
    is ReceiptScanException.Unavailable -> R.string.ask_error_unavailable
    else -> R.string.ask_error_not_understood
}

class AskViewModel(
    private val parser: QuestionParser,
    // Flow: zamanla değişen değerler akışı. Room, liste değiştikçe yeni liste gönderir; biz sadece
    // soru sorulduğu andaki güncel listeyi okuruz (aşağıda first()).
    private val expenses: Flow<List<Expense>>,
    // suspend (Expense) -> Long: "bir harcama alıp (kaydedip) yeni numarasını veren, bekleyebilen fonksiyon".
    // Gerçek uygulamada ExpenseRepository.addExpense; testte sahtesi. ViewModel veritabanını doğrudan bilmez.
    private val saveExpense: suspend (Expense) -> Long,
    private val deleteExpense: suspend (Expense) -> Unit,
    // Bugünün tarihi dışarıdan verilir ki test "bugün 2026-12-11" diyebilsin. Varsayılan: gerçek bugün.
    private val today: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {

    // Her öneri kartına verilen sıra numarası (kartı sohbet listesinde bulmak için).
    private var nextSuggestionId = 1L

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
                if (query.type == QueryType.ADD_EXPENSE) {
                    // Kayıt isteği: hesap yok, kod önce taslağı doğrular. Hazırsa öneri kartı, değilse yönlendirme.
                    when (val result = buildExpenseDraft(query, today())) {
                        is DraftResult.Ready -> ChatMessage.ExpenseSuggestion(nextSuggestionId++, result.draft)
                        DraftResult.NeedsDetails -> ChatMessage.Error(R.string.assistant_add_needs_details)
                    }
                } else {
                    // first(): akışın ilk (yani şu anki güncel) listesini alıp akışı dinlemeyi bırakır.
                    ChatMessage.Answer(answerQuery(query, expenses.first()))
                }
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

    /**
     * Karttaki "Kaydet"e basıldı. Yalnızca kart Pending ise çalışır; ilk basışta kart HEMEN Saving olur,
     * böylece kayıt bitmeden gelen ikinci basış (çift dokunuş) yok sayılır ve tek harcama yazılır.
     */
    fun confirmSuggestion(messageId: Long) {
        var toSave: ChatMessage.ExpenseSuggestion? = null
        _uiState.update { state ->
            // update lambda'sı çakışmada yeniden çalışabilir: toSave her seferinde baştan atanır.
            toSave = null
            val card = state.suggestion(messageId)
            if (card != null && card.status == SuggestionStatus.Pending) {
                toSave = card
                state.withStatus(messageId, SuggestionStatus.Saving)
            } else {
                state
            }
        }
        val card = toSave ?: return
        viewModelScope.launch {
            try {
                val newId = saveExpense(card.draft.toExpense())
                _uiState.update { it.withStatus(messageId, SuggestionStatus.Saved(newId)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Kayıt başarısız: kart eski haline döner, kullanıcı tekrar deneyebilir.
                _uiState.update { it.withStatus(messageId, SuggestionStatus.Pending) }
            }
        }
    }

    /**
     * "Düzenle"ye basıldı. Yalnızca kart Pending ise çalışır: kartı HEMEN HandedOff yapar ve formda açılacak
     * taslağı döndürür. Kart Pending değilse (zaten kaydedildi, geri alındı, devredildi) null döner ve form açılmaz.
     * Çağıran (AskRoute) taslağı alıp formu açar. Kart devredildiği için karttaki Kaydet artık çalışmaz;
     * böylece formda kaydedip geri dönünce aynı harcama ikinci kez yazılmaz.
     */
    fun editSuggestion(messageId: Long): ExpenseDraft? {
        var handedOff: ExpenseDraft? = null
        _uiState.update { state ->
            handedOff = null
            val card = state.suggestion(messageId)
            if (card != null && card.status == SuggestionStatus.Pending) {
                handedOff = card.draft
                state.withStatus(messageId, SuggestionStatus.HandedOff)
            } else {
                state
            }
        }
        return handedOff
    }

    /**
     * "Geri al"a basıldı. Yalnızca kart Saved ise çalışır; kart HEMEN Undone olur (ikinci basış yok sayılır),
     * sonra kaydedilen harcama (gerçek numarasıyla) silinir.
     */
    fun undoSuggestion(messageId: Long) {
        var toDelete: Expense? = null
        _uiState.update { state ->
            toDelete = null
            val card = state.suggestion(messageId)
            val status = card?.status
            if (card != null && status is SuggestionStatus.Saved) {
                // copy(id = ...): taslaktan kurulan Expense'in numarasını, kaydedilenin gerçek numarasıyla değiştirir.
                toDelete = card.draft.toExpense().copy(id = status.expenseId)
                state.withStatus(messageId, SuggestionStatus.Undone)
            } else {
                state
            }
        }
        val expense = toDelete ?: return
        viewModelScope.launch {
            try {
                deleteExpense(expense)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Silinemedi: kart "Kaydedildi" haline döner, kayıt hâlâ duruyor.
                _uiState.update { it.withStatus(messageId, SuggestionStatus.Saved(expense.id)) }
            }
        }
    }

    // Sohbetteki belirli numaralı öneri kartını bulur (yoksa null).
    private fun AskUiState.suggestion(messageId: Long): ChatMessage.ExpenseSuggestion? =
        messages.filterIsInstance<ChatMessage.ExpenseSuggestion>().find { it.id == messageId }

    // O kartın aşamasını değiştirilmiş yeni bir AskUiState verir; diğer balonlara dokunmaz.
    private fun AskUiState.withStatus(messageId: Long, status: SuggestionStatus): AskUiState =
        copy(messages = messages.map {
            if (it is ChatMessage.ExpenseSuggestion && it.id == messageId) it.copy(status = status) else it
        })

    companion object {
        // SummaryViewModel.Factory ile aynı kalıp: gerekenleri AppContainer'dan alıp ViewModel'i kurar.
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as SmartExpenseApplication
                val repository = application.container.expenseRepository
                AskViewModel(
                    parser = application.container.questionParser,
                    expenses = repository.expenses,
                    // ::addExpense: "bu fonksiyonun kendisi" (çağırmadan). ViewModel ihtiyaç olunca çağırır.
                    saveExpense = repository::addExpense,
                    deleteExpense = repository::deleteExpense,
                )
            }
        }
    }
}
