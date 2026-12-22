/*
 * ChatSaverTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Sohbetin baytlara çevrilip geri okunmasını dener: telefon uygulamayı arka planda kapatınca sohbet kaybolmasın.
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/ask/ChatSaver.kt -> test edilen encodeChat ve decodeChat
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor; ./gradlew test ile çalışır.
 */
package com.eren.smartexpense.ui.ask

import com.eren.smartexpense.R
import com.eren.smartexpense.data.ask.ExpenseDraft
import com.eren.smartexpense.data.ask.QueryType
import com.eren.smartexpense.data.ask.SpendingAnswer
import com.eren.smartexpense.data.ask.SpendingQuery
import com.eren.smartexpense.data.ask.answerQuery
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatSaverTest {

    private val day = LocalDate.of(2026, 12, 11)
    private val draft = ExpenseDraft("Migros", 25000L, day, Category.GROCERY, null)

    private val payment = Subscription(
        name = "Mobilya", amountInKurus = 40000, category = Category.LOAN, dayOfMonth = 11,
        kind = PaymentKind.INSTALLMENT_PURCHASE, remainingInstallments = 5, totalInstallments = 5, totalPriceInKurus = 200000,
    )

    private fun roundTrip(vararg messages: ChatMessage) = decodeChat(encodeChat(messages.toList()))

    @Test
    fun `soru, her tür cevap ve kart aynen geri gelir`() {
        val expenses = listOf(Expense(1, "Migros", 100, day, Category.GROCERY), Expense(2, "Shell", 900, day, Category.TRANSPORT))
        val answers = QueryType.entries.filter { !it.name.startsWith("ADD_") }
            .map { ChatMessage.Answer(answerQuery(SpendingQuery(type = it, from = day, to = day, compareFrom = day, compareTo = day), expenses)) }
        val cards = listOf(SuggestionStatus.Pending, SuggestionStatus.Saved(7), SuggestionStatus.Undone, SuggestionStatus.HandedOff)
            .mapIndexed { i, status -> ChatMessage.ExpenseSuggestion(i + 1L, draft, status) } +
            ChatMessage.PaymentSuggestion(9, payment, day, SuggestionStatus.Saved(3))
        val chat = listOf(ChatMessage.Question("Ne kadar?"), ChatMessage.Answer(SpendingAnswer.Unsupported)) + answers + cards
        assertEquals(chat, decodeChat(encodeChat(chat)))
    }

    @Test
    fun `yarım kalan cevap ve eski hata tekrar dene mesajı olur`() {
        val retry = ChatMessage.Error(R.string.ask_error_unavailable)
        assertEquals(
            listOf(ChatMessage.Question("a"), retry, ChatMessage.Question("b"), retry),
            roundTrip(ChatMessage.Question("a"), ChatMessage.Error(123), ChatMessage.Question("b"), ChatMessage.Thinking),
        )
    }

    // Kaydedildi mi bilmiyoruz: kartı Kaydet düğmesiyle geri getirmek aynı harcamayı iki kez yazdırabilirdi.
    @Test
    fun `kaydı yarım kalan kart geri gelmez`() {
        assertEquals(
            listOf(ChatMessage.Question("ekle")),
            roundTrip(
                ChatMessage.Question("ekle"),
                ChatMessage.ExpenseSuggestion(1, draft, SuggestionStatus.Saving),
                ChatMessage.PaymentSuggestion(2, payment, day, SuggestionStatus.Saving),
            ),
        )
    }

    @Test
    fun `bozuk ya da olmayan kayıt boş sohbet verir`() {
        assertEquals(emptyList<ChatMessage>(), decodeChat(byteArrayOf(1, 2, 3)))
        assertEquals(emptyList<ChatMessage>(), decodeChat(null))
    }

    // Dosya durmadan büyümesin: sığmazsa en eski mesajlar atılır.
    @Test
    fun `çok uzun sohbette son mesajlar kalır`() {
        val chat = List(300) { ChatMessage.Question("$it " + "x".repeat(2000)) }
        val bytes = encodeChat(chat)
        assertTrue(bytes.size <= MAX_CHAT_BYTES)
        val kept = decodeChat(bytes)
        assertTrue(kept.isNotEmpty())
        assertEquals(chat.takeLast(kept.size), kept)
    }
}
