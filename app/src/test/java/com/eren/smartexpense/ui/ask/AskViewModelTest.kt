/*
 * AskViewModelTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   AskViewModel'in harcama EKLEME akışını telefonsuz dener: cümle öneri kartına dönüşüyor mu,
 *   Kaydet ve Geri al doğru zamanda ve tek sefer çalışıyor mu, eski sorular bozulmadan çalışıyor mu?
 *
 * Ne işe yarar:
 *   Parser (Claude) ve veritabanı yerine sahte (fake) sınıflar kullanır. Böylece internet, anahtar ve
 *   emülatör olmadan, "çift basış tek kayıt" gibi kuralları saniyeler içinde denetler.
 *
 * Kullandığı dosyalar:
 *   - ui/ask/AskViewModel.kt, ui/ask/ChatMessage.kt -> test edilen sınıflar
 *   - data/ask/QuestionParser.kt, SpendingQuery.kt, ExpenseDraft.kt -> sahte parser ve beklentiler
 *   - kotlinx-coroutines-test -> Dispatchers.setMain ve CompletableDeferred ile zamanlamayı denetler
 *
 * Bu dosyayı kullananlar:
 *   - Gradle (./gradlew test) -> testleri çalıştırır
 */
package com.eren.smartexpense.ui.ask

import com.eren.smartexpense.R
import com.eren.smartexpense.data.ask.QueryType
import com.eren.smartexpense.data.ask.QuestionParser
import com.eren.smartexpense.data.ask.SpendingAnswer
import com.eren.smartexpense.data.ask.SpendingQuery
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.model.Subscription
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class AskViewModelTest {

    // TemporaryFolder: her test için boş bir klasör açar, test bitince siler.
    @get:Rule
    val folder = TemporaryFolder()

    private val today = LocalDate.of(2026, 12, 11)

    // Sahte parser: ne verirsek onu döndürür; Claude'a hiç gitmez.
    // gate: verilirse açılana kadar cevap gelmez (yavaş internet gibi).
    private class FakeParser(var result: SpendingQuery, val gate: CompletableDeferred<Unit>? = null) : QuestionParser {
        override suspend fun parse(question: String): SpendingQuery {
            gate?.await()
            return result
        }
    }

    // Kaydetme ve silme çağrılarını sayan sahte depo.
    private class FakeStore {
        val saved = mutableListOf<Expense>()
        val deleted = mutableListOf<Expense>()
        var newId = 77L
        var failSave = false
        var saveGate: CompletableDeferred<Unit>? = null

        suspend fun save(expense: Expense): Long {
            saveGate?.await() // kapı açılana kadar bekler: "ilk kayıt hâlâ sürerken" durumunu taklit eder
            if (failSave) throw IllegalStateException("disk full")
            saved += expense
            return newId
        }

        val savedPayments = mutableListOf<Subscription>()
        val deletedPayments = mutableListOf<Subscription>()

        suspend fun savePayment(payment: Subscription, today: LocalDate): Long {
            saveGate?.await()
            if (failSave) throw IllegalStateException("disk full")
            savedPayments += payment
            return newId
        }

        suspend fun delete(expense: Expense) {
            deleted += expense
        }
    }

    private val addQuery = SpendingQuery(
        type = QueryType.ADD_EXPENSE,
        category = Category.GROCERY,
        store = "Migros",
        from = LocalDate.of(2026, 12, 10),
        amountInKurus = 25000L,
    )

    @Before
    fun setUp() {
        // UnconfinedTestDispatcher: viewModelScope.launch içindeki iş hemen (ilk askıya alma noktasına kadar) çalışır.
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(parser: FakeParser, store: FakeStore, memory: ChatMemory = ChatMemory()) = AskViewModel(
        parser = parser,
        expenses = flowOf(emptyList()),
        saveExpense = store::save,
        deleteExpense = store::delete,
        savePayment = store::savePayment,
        deletePayment = { store.deletedPayments += it },
        today = { today },
        memory = memory,
    )

    private fun AskViewModel.lastSuggestion() =
        uiState.value.messages.last() as ChatMessage.ExpenseSuggestion

    private fun AskViewModel.lastPayment() =
        uiState.value.messages.last() as ChatMessage.PaymentSuggestion

    // Harcama hemen kaydedildiği için Pending kart yalnızca ilk kayıt başarısız olursa kalır; o durumu kurar.
    private fun viewModelWithPendingCard(store: FakeStore): AskViewModel {
        store.failSave = true
        val vm = viewModel(FakeParser(addQuery), store)
        vm.ask("dün Migros'a 250 TL ekle")
        store.failSave = false
        return vm
    }

    @Test
    fun `harcama Kaydet'e basılmadan hemen kaydedilir`() {
        val store = FakeStore()
        val vm = viewModel(FakeParser(addQuery), store)

        vm.ask("dün Migros'a 250 TL ekle")

        val suggestion = vm.lastSuggestion()
        assertEquals(SuggestionStatus.Saved(77L), suggestion.status)
        assertEquals("Migros", store.saved.single().storeName)
        assertEquals(25000L, store.saved.single().amountInKurus)
        assertEquals(LocalDate.of(2026, 12, 10), store.saved.single().date)
        assertEquals(false, vm.uiState.value.isAsking)
    }

    // Uygulama tamamen kapanıp açılırsa: yeni ChatMemory aynı dosyayı okur.
    @Test
    fun `sohbet uygulama kapatılıp açılınca dosyadan geri gelir`() {
        val file = File(folder.root, "chat.bin")
        val first = viewModel(FakeParser(addQuery), FakeStore(), ChatMemory(file))
        first.ask("dün Migros'a 250 TL ekle")

        val second = viewModel(FakeParser(addQuery), FakeStore(), ChatMemory(file))
        assertEquals(first.uiState.value.messages, second.uiState.value.messages)
        // Eski kayıt için animasyon yeniden oynamamalı.
        assertEquals(null, second.uiState.value.justSavedId)

        // Yeni kart eskisiyle aynı numarayı almamalı (yoksa Geri al ikisini karıştırırdı).
        second.ask("dün Migros'a 250 TL ekle")
        assertEquals(listOf(1L, 2L), second.uiState.value.messages.filterIsInstance<ChatMessage.ExpenseSuggestion>().map { it.id })
    }

    @Test
    fun `temizle sohbeti ve dosyayı siler, kayıtlara dokunmaz`() {
        val file = File(folder.root, "chat.bin")
        val store = FakeStore()
        val vm = viewModel(FakeParser(addQuery), store, ChatMemory(file))
        vm.ask("dün Migros'a 250 TL ekle")
        assertTrue(file.exists())

        vm.clearChat()

        assertEquals(AskUiState(), vm.uiState.value)
        assertEquals(false, file.exists())
        assertTrue(store.deleted.isEmpty())
    }

    @Test
    fun `kaydedilen kart animasyon için bir kez işaretlenir`() {
        val vm = viewModel(FakeParser(addQuery), FakeStore())
        vm.ask("dün Migros'a 250 TL ekle")
        assertEquals(1L, vm.uiState.value.justSavedId)

        vm.savedAnimationShown(1L)
        assertEquals(null, vm.uiState.value.justSavedId)

        // İkinci kayıt gelmişken birincinin geç kalan haberi ikincinin animasyonunu iptal etmemeli.
        vm.ask("dün Migros'a 250 TL ekle")
        vm.savedAnimationShown(1L)
        assertEquals(2L, vm.uiState.value.justSavedId)
    }

    // Cevap beklerken temizlenirse geç gelen cevap boş sohbete düşmemeli, harcama da kaydedilmemeli.
    @Test
    fun `cevap beklerken temizlenince soru iptal olur`() {
        val gate = CompletableDeferred<Unit>()
        val store = FakeStore()
        val vm = viewModel(FakeParser(addQuery, gate), store)
        vm.ask("dün Migros'a 250 TL ekle")
        vm.clearChat()
        gate.complete(Unit)

        assertEquals(AskUiState(), vm.uiState.value)
        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun `missing amount produces an error bubble and no card`() {
        val vm = viewModel(FakeParser(addQuery.copy(amountInKurus = null)), FakeStore())

        vm.ask("kahve ekle")

        val last = vm.uiState.value.messages.last()
        assertEquals(ChatMessage.Error(R.string.assistant_add_needs_details), last)
    }

    @Test
    fun `future date produces an error bubble and no card`() {
        val vm = viewModel(FakeParser(addQuery.copy(from = today.plusDays(1))), FakeStore())

        vm.ask("yarın Migros'a 250 TL ekle")

        assertEquals(ChatMessage.Error(R.string.assistant_add_needs_details), vm.uiState.value.messages.last())
    }

    @Test
    fun `confirm after a failed save tries again`() {
        val store = FakeStore()
        val vm = viewModelWithPendingCard(store)

        vm.confirmSuggestion(vm.lastSuggestion().id)

        assertEquals(25000L, store.saved.single().amountInKurus)
        assertEquals(SuggestionStatus.Saved(77L), vm.lastSuggestion().status)
    }

    @Test
    fun `confirm twice while the first save is still running saves once`() {
        val store = FakeStore().apply { saveGate = CompletableDeferred() }
        val vm = viewModel(FakeParser(addQuery), store)
        vm.ask("dün Migros'a 250 TL ekle")
        val id = vm.lastSuggestion().id

        vm.confirmSuggestion(id)
        vm.confirmSuggestion(id) // ikinci hızlı dokunuş
        store.saveGate!!.complete(Unit)

        assertEquals(1, store.saved.size)
        assertEquals(SuggestionStatus.Saved(77L), vm.lastSuggestion().status)
    }

    @Test
    fun `failed save puts the card back to pending`() {
        val store = FakeStore().apply { failSave = true }
        val vm = viewModel(FakeParser(addQuery), store)
        vm.ask("dün Migros'a 250 TL ekle")

        assertEquals(SuggestionStatus.Pending, vm.lastSuggestion().status)
        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun `undo deletes the saved expense with its real id`() {
        val store = FakeStore()
        val vm = viewModel(FakeParser(addQuery), store)
        vm.ask("dün Migros'a 250 TL ekle")
        val id = vm.lastSuggestion().id
        vm.confirmSuggestion(id)

        vm.undoSuggestion(id)

        assertEquals(1, store.deleted.size)
        assertEquals(77L, store.deleted.single().id)
        assertEquals(SuggestionStatus.Undone, vm.lastSuggestion().status)
    }

    @Test
    fun `undo twice deletes once`() {
        val store = FakeStore()
        val vm = viewModel(FakeParser(addQuery), store)
        vm.ask("dün Migros'a 250 TL ekle")
        val id = vm.lastSuggestion().id
        vm.confirmSuggestion(id)

        vm.undoSuggestion(id)
        vm.undoSuggestion(id)

        assertEquals(1, store.deleted.size)
    }

    @Test
    fun `undo on a pending card does nothing`() {
        val store = FakeStore()
        val vm = viewModelWithPendingCard(store)

        vm.undoSuggestion(vm.lastSuggestion().id)

        assertTrue(store.deleted.isEmpty())
        assertEquals(SuggestionStatus.Pending, vm.lastSuggestion().status)
    }

    @Test
    fun `confirm after undo does nothing`() {
        val store = FakeStore()
        val vm = viewModel(FakeParser(addQuery), store)
        vm.ask("dün Migros'a 250 TL ekle")
        val id = vm.lastSuggestion().id
        vm.confirmSuggestion(id)
        vm.undoSuggestion(id)

        vm.confirmSuggestion(id)

        assertEquals(1, store.saved.size)
        assertEquals(SuggestionStatus.Undone, vm.lastSuggestion().status)
    }

    @Test
    fun `edit hands the card off and returns its draft`() {
        val store = FakeStore()
        val vm = viewModelWithPendingCard(store)
        val card = vm.lastSuggestion()

        val handedDraft = vm.editSuggestion(card.id)

        assertEquals(card.draft, handedDraft)
        assertEquals(SuggestionStatus.HandedOff, vm.lastSuggestion().status)
        assertTrue("Düzenle kaydetmez, formu açar", store.saved.isEmpty())
    }

    @Test
    fun `confirm after edit saves nothing`() {
        // Düzenle → formda Kaydet → Asistan sekmesine dönüş → karttaki Kaydet: ikinci kayıt olmamalı.
        val store = FakeStore()
        val vm = viewModelWithPendingCard(store)
        val id = vm.lastSuggestion().id
        vm.editSuggestion(id)

        vm.confirmSuggestion(id)

        assertTrue(store.saved.isEmpty())
        assertEquals(SuggestionStatus.HandedOff, vm.lastSuggestion().status)
    }

    @Test
    fun `edit twice hands off only once`() {
        val vm = viewModelWithPendingCard(FakeStore())
        val id = vm.lastSuggestion().id

        val first = vm.editSuggestion(id)
        val second = vm.editSuggestion(id)

        assertTrue(first != null)
        assertEquals(null, second)
    }

    @Test
    fun `edit after confirm does nothing`() {
        val store = FakeStore()
        val vm = viewModel(FakeParser(addQuery), store)
        vm.ask("dün Migros'a 250 TL ekle")
        val id = vm.lastSuggestion().id
        vm.confirmSuggestion(id)

        val result = vm.editSuggestion(id)

        assertEquals(null, result)
        assertEquals(SuggestionStatus.Saved(77L), vm.lastSuggestion().status)
    }

    @Test
    fun `undo after edit does nothing`() {
        val store = FakeStore()
        val vm = viewModelWithPendingCard(store)
        val id = vm.lastSuggestion().id
        vm.editSuggestion(id)

        vm.undoSuggestion(id)

        assertTrue(store.deleted.isEmpty())
        assertEquals(SuggestionStatus.HandedOff, vm.lastSuggestion().status)
    }

    @Test
    fun `total question still produces an answer`() {
        val totalQuery = SpendingQuery(type = QueryType.TOTAL, category = Category.GROCERY)
        val vm = viewModel(FakeParser(totalQuery), FakeStore())

        vm.ask("markete ne kadar harcadım?")

        val last = vm.uiState.value.messages.last()
        assertTrue(last is ChatMessage.Answer)
        assertTrue((last as ChatMessage.Answer).answer is SpendingAnswer.Total)
    }

    @Test
    fun `unsupported question still produces an unsupported answer`() {
        val vm = viewModel(FakeParser(SpendingQuery(type = QueryType.UNSUPPORTED)), FakeStore())

        vm.ask("bugün hava nasıl?")

        val last = vm.uiState.value.messages.last() as ChatMessage.Answer
        assertEquals(SpendingAnswer.Unsupported, last.answer)
    }

    // --- Taksit ve abonelik: önce sorulur ---

    private val installmentQuery = SpendingQuery(
        type = QueryType.ADD_INSTALLMENT, store = "Mobilya", amountInKurus = 200000L, installments = 5,
    )

    @Test
    fun `taksit önce sorulur, Kaydet'e basınca bir kez yazılır`() {
        val store = FakeStore()
        val vm = viewModel(FakeParser(installmentQuery), store)
        vm.ask("2000 liralık 5 taksitli mobilya aldım")

        val card = vm.lastPayment()
        assertEquals(SuggestionStatus.Pending, card.status)
        assertEquals(40000L, card.payment.amountInKurus)
        assertEquals(LocalDate.of(2027, 1, 11), card.firstPayment)
        assertTrue("Kaydet'e basılmadan yazılmamalı", store.savedPayments.isEmpty())

        vm.confirmSuggestion(card.id)
        vm.confirmSuggestion(card.id)
        assertEquals(listOf(card.payment), store.savedPayments)
        assertEquals(SuggestionStatus.Saved(77L), vm.lastPayment().status)
    }

    @Test
    fun `kaydedilen taksit geri alınınca gerçek numarasıyla silinir`() {
        val store = FakeStore()
        val vm = viewModel(FakeParser(installmentQuery), store)
        vm.ask("mobilya")
        vm.confirmSuggestion(vm.lastPayment().id)
        vm.undoSuggestion(vm.lastPayment().id)

        assertEquals(77L, store.deletedPayments.single().id)
        assertEquals(SuggestionStatus.Undone, vm.lastPayment().status)
    }

    @Test
    fun `pencerede düzeltilen taksit kaydedilir ve kart düzeltilmiş halini gösterir`() {
        val store = FakeStore()
        val vm = viewModel(FakeParser(installmentQuery), store)
        vm.ask("mobilya")
        val id = vm.lastPayment().id
        assertEquals("Harcama yolu bu kartı devretmemeli", null, vm.editSuggestion(id))
        val edited = vm.pendingPayment(id)!!.copy(name = "Koltuk", dayOfMonth = 20)

        vm.saveEditedPayment(id, edited)

        assertEquals(listOf(edited), store.savedPayments)
        assertEquals("Koltuk", vm.lastPayment().payment.name)
        assertEquals(LocalDate.of(2026, 12, 20), vm.lastPayment().firstPayment)
        assertEquals("Kaydedilen kart bir daha düzenlenmez", null, vm.pendingPayment(id))
        vm.saveEditedPayment(id, edited)
        assertEquals(1, store.savedPayments.size)
    }

    @Test
    fun `eksik taksit bilgisi kart yerine yönlendirme verir`() {
        val vm = viewModel(FakeParser(installmentQuery.copy(installments = null)), FakeStore())
        vm.ask("taksitle mobilya aldım")
        assertEquals(ChatMessage.Error(R.string.assistant_payment_needs_details), vm.uiState.value.messages.last())
    }
}
