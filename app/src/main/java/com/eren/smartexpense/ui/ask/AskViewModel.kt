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
 *   Soru yerine KAYIT isteği gelirse:
 *     - Harcama ("dün Migros'a 250 TL ekle"): buildExpenseDraft doğrular ve kayıt HEMEN yazılır. Kartta "Kaydedildi"
 *       ve "Geri al" çıkar. Yazılamazsa kart Kaydet / Düzenle düğmeleriyle kalır.
 *     - Taksit ya da abonelik: buildPayment doğrular, kart önce SORAR; kullanıcı Kaydet'e basınca yazılır. Her ay
 *       tekrarlayan bir kaydın yanlış girilmesi tek bir harcamadan daha zararlı olduğu için.
 *   undoSuggestion ("Geri al") iki türde de kaydı siler.
 *   Düzenle: harcamada editSuggestion kartı forma devreder (HandedOff). Taksit/abonelikte pendingPayment bilgileri
 *   düzenleme penceresine verir, saveEditedPayment pencerede düzeltilen kaydı yazar.
 *   Ek dosyalar: data/ask/ExpenseDraft.kt ve PaymentDraft.kt (doğrulama), data/ExpenseRepository.kt ve
 *   data/SubscriptionRepository.kt (kaydetme/silme fonksiyonlarının gerçek karşılığı).
 *
 * Ne işe yarar:
 *   MVVM'deki "ViewModel": AskScreen sadece çizer, sorunun nasıl cevaplanacağı burada. Sohbet burada
 *   durduğu için telefon yan çevrilince ya da başka sekmeye geçince kaybolmaz (ViewModel uygulama penceresine bağlı,
 *   bkz. AskRoute.kt). Diske de yazıldığı için (ChatSaver.kt) uygulama tamamen
 *   kapansa bile geri gelir. clearChat ("Temizle") siler.
 *
 * Kullandığı dosyalar:
 *   - data/ask/QuestionParser.kt   -> soruyu sorguya çeviren sözleşme (constructor'dan gelir)
 *   - data/ask/SpendingAnswer.kt   -> answerQuery: sorgu + harcamalar -> cevap
 *   - data/model/Expense.kt        -> harcama listesinin eleman tipi
 *   - data/receipt/ReceiptScanner.kt -> ReceiptScanException: hata türüne göre mesaj seçmek için
 *   - ui/ask/ChatMessage.kt        -> ChatMessage ve AskUiState
 *   - ui/ask/ChatSaver.kt          -> encodeChat / decodeChat: sohbeti saklanabilir baytlara çevirir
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
import com.eren.smartexpense.data.ask.buildPayment
import com.eren.smartexpense.data.ask.firstPaymentDate
import com.eren.smartexpense.data.ask.toExpense
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.model.Subscription
import java.time.LocalDate
import com.eren.smartexpense.data.receipt.ReceiptScanException
import com.eren.smartexpense.ui.scan.scanErrorMessage
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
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
    // Taksit ve abonelik için aynısı (gerçekte SubscriptionRepository.add ve delete).
    private val savePayment: suspend (Subscription, LocalDate) -> Long,
    private val deletePayment: suspend (Subscription) -> Unit,
    // Bugünün tarihi dışarıdan verilir ki test "bugün 2026-12-11" diyebilsin. Varsayılan: gerçek bugün.
    private val today: () -> LocalDate = { LocalDate.now() },
    // Sohbetin diskteki kopyası: uygulama kapanıp açılınca buradan okunur (bkz. ChatSaver.kt).
    private val memory: ChatMemory = ChatMemory(),
) : ViewModel() {

    // Önceki açılıştan kalan sohbet (yoksa boş).
    private val restored = decodeChat(memory.bytes)

    // Her öneri kartına verilen sıra numarası (kartı sohbet listesinde bulmak için).
    // Geri gelen kartlar varsa onların en büyüğünden devam eder; aynı numara iki karta verilmesin.
    private var nextSuggestionId = (restored.filterIsInstance<ChatMessage.Suggestion>().maxOfOrNull { it.id } ?: 0L) + 1

    // Job: başlatılan işin "kumandası"; sohbet temizlenince süren soruyu iptal etmek için tutuyoruz.
    private var askJob: Job? = null

    // MutableStateFlow: "şu anki değeri" olan, değiştirilebilir akış. private: sadece bu sınıf değiştirir.
    private val _uiState = MutableStateFlow(AskUiState(messages = restored))

    // Ekrana sadece-okunur hali açılır; ekran dinler ama değiştiremez (ReceiptScanViewModel'deki kalıp).
    val uiState: StateFlow<AskUiState> = _uiState.asStateFlow()

    init {
        // collect: sohbet her değiştiğinde yeni halini sakla. Boş sohbette dosya da silinir.
        viewModelScope.launch {
            _uiState.collect { memory.bytes = if (it.messages.isEmpty()) null else encodeChat(it.messages) }
        }
        // Temizle ya da Ayarlar > Tüm verileri sil: beklenen cevabı da iptal et ki boş sohbete sonradan düşmesin.
        viewModelScope.launch {
            memory.cleared.collect {
                askJob?.cancel()
                _uiState.value = AskUiState()
            }
        }
    }

    /** Ekran "Kaydedildi" animasyonunu başlattı: aynı kartta bir daha oynamasın. */
    fun savedAnimationShown(messageId: Long) {
        _uiState.update { if (it.justSavedId == messageId) it.copy(justSavedId = null) else it }
    }

    /** "Temizle"ye basıldı: yalnızca sohbet silinir, kaydedilen harcama ve taksitler durur. */
    fun clearChat() = memory.clear()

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
        askJob = viewModelScope.launch {
            val reply: ChatMessage = try {
                val query = parser.parse(trimmed)
                when (query.type) {
                    // Kayıt isteği: hesap yok, kod önce bilgileri doğrular. Hazırsa kart, değilse yönlendirme.
                    QueryType.ADD_EXPENSE -> when (val result = buildExpenseDraft(query, today())) {
                        is DraftResult.Ready -> ChatMessage.ExpenseSuggestion(nextSuggestionId++, result.draft)
                        DraftResult.NeedsDetails -> ChatMessage.Error(R.string.assistant_add_needs_details)
                    }

                    QueryType.ADD_INSTALLMENT, QueryType.ADD_SUBSCRIPTION -> {
                        val payment = buildPayment(query, today())
                        if (payment == null) {
                            ChatMessage.Error(R.string.assistant_payment_needs_details)
                        } else {
                            ChatMessage.PaymentSuggestion(nextSuggestionId++, payment, firstPaymentDate(payment.dayOfMonth, today()))
                        }
                    }

                    // first(): akışın ilk (yani şu anki güncel) listesini alıp akışı dinlemeyi bırakır.
                    else -> ChatMessage.Answer(answerQuery(query, expenses.first()))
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
            // Harcama için ayrıca sormuyoruz: Kaydet'e basılmış gibi hemen yaz (yanlışsa kartta "Geri al" var).
            if (reply is ChatMessage.ExpenseSuggestion) confirmSuggestion(reply.id)
        }
    }

    /**
     * Kartı kaydeder: harcamada kendiliğinden, taksit/abonelikte "Kaydet"e basılınca çağrılır. Yalnızca kart Pending
     * ise çalışır; ilk çağrıda kart HEMEN Saving olur, böylece kayıt bitmeden gelen ikinci basış (çift dokunuş) yok
     * sayılır ve tek kayıt yazılır.
     */
    fun confirmSuggestion(messageId: Long) {
        val card = takeCard(messageId, from = { it == SuggestionStatus.Pending }, to = SuggestionStatus.Saving) ?: return
        viewModelScope.launch {
            try {
                val newId = when (card) {
                    is ChatMessage.ExpenseSuggestion -> saveExpense(card.draft.toExpense())
                    is ChatMessage.PaymentSuggestion -> savePayment(card.payment, today())
                }
                _uiState.update { state ->
                    val saved = state.withStatus(messageId, SuggestionStatus.Saved(newId))
                    // Kayıt sürerken sohbet temizlendiyse kart yoktur; oynatacak bir şey de yok.
                    if (state.messages.any { it is ChatMessage.Suggestion && it.id == messageId }) {
                        saved.copy(justSavedId = messageId)
                    } else {
                        saved
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Kayıt başarısız: kart düğmeli haline döner, kullanıcı tekrar deneyebilir.
                _uiState.update { it.withStatus(messageId, SuggestionStatus.Pending) }
            }
        }
    }

    /** Taksit/abonelik kartında "Düzenle": pencereye doldurulacak bilgiler. Kart Pending değilse null (pencere açılmaz). */
    fun pendingPayment(messageId: Long): Subscription? =
        (_uiState.value.suggestion(messageId) as? ChatMessage.PaymentSuggestion)
            ?.takeIf { it.status == SuggestionStatus.Pending }?.payment

    /** Düzenleme penceresinde Kaydet: kartın bilgilerini düzeltilenle değiştirir ve kaydeder. */
    fun saveEditedPayment(messageId: Long, edited: Subscription) {
        if (pendingPayment(messageId) == null) return
        _uiState.update { state ->
            state.withCard(messageId) {
                if (it is ChatMessage.PaymentSuggestion) {
                    it.copy(payment = edited, firstPayment = firstPaymentDate(edited.dayOfMonth, today()))
                } else {
                    it
                }
            }
        }
        confirmSuggestion(messageId)
    }

    /**
     * "Düzenle"ye basıldı. Yalnızca kart Pending ise çalışır: kartı HEMEN HandedOff yapar ve formda açılacak
     * taslağı döndürür. Kart Pending değilse (zaten kaydedildi, geri alındı, devredildi) null döner ve form açılmaz.
     * Çağıran (AskRoute) taslağı alıp formu açar. Kart devredildiği için karttaki Kaydet artık çalışmaz;
     * böylece formda kaydedip geri dönünce aynı harcama ikinci kez yazılmaz.
     */
    fun editSuggestion(messageId: Long): ExpenseDraft? {
        // Taksit/abonelik kartının kendi yolu var (pendingPayment); onu devretme.
        if (_uiState.value.suggestion(messageId) !is ChatMessage.ExpenseSuggestion) return null
        val card = takeCard(messageId, from = { it == SuggestionStatus.Pending }, to = SuggestionStatus.HandedOff)
        return (card as? ChatMessage.ExpenseSuggestion)?.draft
    }

    /**
     * "Geri al"a basıldı. Yalnızca kart Saved ise çalışır; kart HEMEN Undone olur (ikinci basış yok sayılır),
     * sonra kaydedilen harcama (gerçek numarasıyla) silinir.
     */
    fun undoSuggestion(messageId: Long) {
        val card = takeCard(messageId, from = { it is SuggestionStatus.Saved }, to = SuggestionStatus.Undone) ?: return
        // Kartın geri almadan önceki aşaması; kaydın gerçek numarası içinde.
        val saved = card.status as SuggestionStatus.Saved
        viewModelScope.launch {
            try {
                // copy(id = ...): karttaki bilgilerin numarasını, veritabanındaki gerçek numarayla değiştirir.
                when (card) {
                    is ChatMessage.ExpenseSuggestion -> deleteExpense(card.draft.toExpense().copy(id = saved.expenseId))
                    is ChatMessage.PaymentSuggestion -> deletePayment(card.payment.copy(id = saved.expenseId))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Silinemedi: kart "Kaydedildi" haline döner, kayıt hâlâ duruyor.
                _uiState.update { it.withStatus(messageId, saved) }
            }
        }
    }

    // Kart beklenen aşamadaysa (from) yeni aşamaya (to) geçirir ve kartın ESKİ halini verir; değilse null.
    // Kontrol ve değişiklik tek adımda (update) olduğu için iki hızlı basıştan yalnızca biri kartı alabilir.
    private fun takeCard(messageId: Long, from: (SuggestionStatus) -> Boolean, to: SuggestionStatus): ChatMessage.Suggestion? {
        var taken: ChatMessage.Suggestion? = null
        _uiState.update { state ->
            // update lambda'sı çakışmada yeniden çalışabilir: taken her seferinde baştan atanır.
            taken = state.suggestion(messageId)?.takeIf { from(it.status) }
            if (taken == null) state else state.withStatus(messageId, to)
        }
        return taken
    }

    // Sohbetteki belirli numaralı kartı bulur (yoksa null).
    private fun AskUiState.suggestion(messageId: Long): ChatMessage.Suggestion? =
        messages.filterIsInstance<ChatMessage.Suggestion>().find { it.id == messageId }

    // O kartı change'in verdiğiyle değiştirir; diğer balonlara dokunmaz.
    private fun AskUiState.withCard(messageId: Long, change: (ChatMessage.Suggestion) -> ChatMessage): AskUiState =
        copy(messages = messages.map { if (it is ChatMessage.Suggestion && it.id == messageId) change(it) else it })

    // O kartın aşamasını değiştirir. when'in iki dalı da copy çağırır; copy her data class'ın kendisinindir.
    private fun AskUiState.withStatus(messageId: Long, status: SuggestionStatus): AskUiState = withCard(messageId) {
        when (it) {
            is ChatMessage.ExpenseSuggestion -> it.copy(status = status)
            is ChatMessage.PaymentSuggestion -> it.copy(status = status)
        }
    }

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
                    savePayment = application.container.subscriptionRepository::add,
                    deletePayment = application.container.subscriptionRepository::delete,
                    memory = application.container.chatMemory,
                )
            }
        }
    }
}
