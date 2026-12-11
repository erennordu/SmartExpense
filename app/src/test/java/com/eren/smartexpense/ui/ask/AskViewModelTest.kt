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
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AskViewModelTest {

    private val today = LocalDate.of(2026, 12, 11)

    // Sahte parser: ne verirsek onu döndürür; Claude'a hiç gitmez.
    private class FakeParser(var result: SpendingQuery) : QuestionParser {
        override suspend fun parse(question: String): SpendingQuery = result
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

    private fun viewModel(parser: FakeParser, store: FakeStore) = AskViewModel(
        parser = parser,
        expenses = flowOf(emptyList()),
        saveExpense = store::save,
        deleteExpense = store::delete,
        today = { today },
    )

    private fun AskViewModel.lastSuggestion() =
        uiState.value.messages.last() as ChatMessage.ExpenseSuggestion

    @Test
    fun `add expense question produces a pending suggestion`() {
        val store = FakeStore()
        val vm = viewModel(FakeParser(addQuery), store)

        vm.ask("dün Migros'a 250 TL ekle")

        val suggestion = vm.lastSuggestion()
        assertEquals(SuggestionStatus.Pending, suggestion.status)
        assertEquals("Migros", suggestion.draft.storeName)
        assertEquals(25000L, suggestion.draft.amountInKurus)
        assertEquals(false, vm.uiState.value.isAsking)
        assertTrue("Kaydet'e basılmadan hiçbir şey yazılmamalı", store.saved.isEmpty())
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
    fun `confirm saves the expense and marks the card saved`() {
        val store = FakeStore()
        val vm = viewModel(FakeParser(addQuery), store)
        vm.ask("dün Migros'a 250 TL ekle")

        vm.confirmSuggestion(vm.lastSuggestion().id)

        assertEquals(1, store.saved.size)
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

        vm.confirmSuggestion(vm.lastSuggestion().id)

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
        val vm = viewModel(FakeParser(addQuery), store)
        vm.ask("dün Migros'a 250 TL ekle")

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
        val vm = viewModel(FakeParser(addQuery), store)
        vm.ask("dün Migros'a 250 TL ekle")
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
        val vm = viewModel(FakeParser(addQuery), store)
        vm.ask("dün Migros'a 250 TL ekle")
        val id = vm.lastSuggestion().id
        vm.editSuggestion(id)

        vm.confirmSuggestion(id)

        assertTrue(store.saved.isEmpty())
        assertEquals(SuggestionStatus.HandedOff, vm.lastSuggestion().status)
    }

    @Test
    fun `edit twice hands off only once`() {
        val vm = viewModel(FakeParser(addQuery), FakeStore())
        vm.ask("dün Migros'a 250 TL ekle")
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
        val vm = viewModel(FakeParser(addQuery), store)
        vm.ask("dün Migros'a 250 TL ekle")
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
}
