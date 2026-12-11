/*
 * ExpenseDraftTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   buildExpenseDraft fonksiyonunun birim testleri: Claude'un "harcama ekle" sorgusu
 *   kayda hazır bir taslağa dönüşüyor mu, eksik ya da saçma sorgularda reddediliyor mu?
 *
 * Ne işe yarar:
 *   Telefon ve internet olmadan, "kod doğrular, Claude'a güvenilmez" kuralını denetler:
 *   tutarsız cümle, gelecek tarih ve boş mağaza asla öneri kartına dönüşmemeli.
 *
 * Kullandığı dosyalar:
 *   - data/ask/ExpenseDraft.kt -> test edilen fonksiyonlar
 *   - data/ask/SpendingQuery.kt -> girdinin tipi
 *   - data/model/Category.kt, Expense.kt -> beklenen sonuçlar
 *
 * Bu dosyayı kullananlar:
 *   - Gradle (./gradlew test) -> testleri çalıştırır
 */
package com.eren.smartexpense.data.ask

import com.eren.smartexpense.data.model.Category
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpenseDraftTest {

    private val today = LocalDate.of(2026, 12, 11)

    // Geçerli bir ADD_EXPENSE sorgusu; her test bundan bir şeyi bozarak başlar.
    private fun validQuery() = SpendingQuery(
        type = QueryType.ADD_EXPENSE,
        category = Category.GROCERY,
        store = "Migros",
        from = LocalDate.of(2026, 12, 10),
        amountInKurus = 25000L,
    )

    @Test
    fun `complete query becomes Ready`() {
        val result = buildExpenseDraft(validQuery(), today)
        val expected = ExpenseDraft("Migros", 25000L, LocalDate.of(2026, 12, 10), Category.GROCERY, null)
        assertEquals(DraftResult.Ready(expected), result)
    }

    @Test
    fun `missing amount needs details`() {
        assertEquals(DraftResult.NeedsDetails, buildExpenseDraft(validQuery().copy(amountInKurus = null), today))
    }

    @Test
    fun `blank store needs details`() {
        assertEquals(DraftResult.NeedsDetails, buildExpenseDraft(validQuery().copy(store = null), today))
        assertEquals(DraftResult.NeedsDetails, buildExpenseDraft(validQuery().copy(store = "   "), today))
    }

    @Test
    fun `needsClarification needs details even when everything else is filled`() {
        assertEquals(DraftResult.NeedsDetails, buildExpenseDraft(validQuery().copy(needsClarification = true), today))
    }

    @Test
    fun `future date needs details`() {
        val tomorrow = today.plusDays(1)
        assertEquals(DraftResult.NeedsDetails, buildExpenseDraft(validQuery().copy(from = tomorrow), today))
    }

    @Test
    fun `today itself is allowed`() {
        val result = buildExpenseDraft(validQuery().copy(from = today), today)
        assertTrue(result is DraftResult.Ready)
    }

    @Test
    fun `missing date defaults to today`() {
        val result = buildExpenseDraft(validQuery().copy(from = null), today) as DraftResult.Ready
        assertEquals(today, result.draft.date)
    }

    @Test
    fun `missing category becomes OTHER`() {
        val result = buildExpenseDraft(validQuery().copy(category = null), today) as DraftResult.Ready
        assertEquals(Category.OTHER, result.draft.category)
    }

    @Test
    fun `note is kept`() {
        val result = buildExpenseDraft(validQuery().copy(note = "doğum günü"), today) as DraftResult.Ready
        assertEquals("doğum günü", result.draft.note)
    }

    @Test
    fun `non ADD_EXPENSE query needs details`() {
        assertEquals(DraftResult.NeedsDetails, buildExpenseDraft(validQuery().copy(type = QueryType.TOTAL), today))
    }

    @Test
    fun `toExpense keeps kurus and is not from receipt`() {
        val draft = ExpenseDraft("Migros", 25000L, LocalDate.of(2026, 12, 10), Category.GROCERY, "not")
        val expense = draft.toExpense()
        assertEquals(0L, expense.id)
        assertEquals("Migros", expense.storeName)
        assertEquals(25000L, expense.amountInKurus)
        assertEquals(LocalDate.of(2026, 12, 10), expense.date)
        assertEquals(Category.GROCERY, expense.category)
        assertEquals("not", expense.note)
        assertFalse(expense.fromReceipt)
        assertNull(expense.subscriptionId)
    }
}
