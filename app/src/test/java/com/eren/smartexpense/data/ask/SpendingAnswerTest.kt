/*
 * SpendingAnswerTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   answerQuery fonksiyonunun birim testleri: toplam, karşılaştırma, en çok harcanan kategori,
 *   en pahalı harcama ve desteklenmeyen soru cevapları doğru hesaplanıyor mu?
 *
 * Ne işe yarar:
 *   Para hesabının (Long kuruş) ve filtre kurallarının (tarih sınırları, Türkçe büyük/küçük harf)
 *   telefon olmadan denenmesini sağlar.
 *
 * Kullandığı dosyalar:
 *   - data/ask/SpendingAnswer.kt -> test edilen fonksiyon ve cevap tipleri
 *   - data/ask/SpendingQuery.kt  -> soru kalıbı
 *   - data/model/Expense.kt      -> test harcamaları
 *
 * Bu dosyayı kullananlar:
 *   - Gradle (./gradlew test) -> testleri çalıştırır
 */
package com.eren.smartexpense.data.ask

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpendingAnswerTest {

    private var nextId = 1L

    private fun expense(
        amount: Long,
        date: LocalDate,
        category: Category = Category.GROCERY,
        store: String = "Migros",
    ) = Expense(
        id = nextId++,
        storeName = store,
        amountInKurus = amount,
        date = date,
        category = category,
    )

    private val dec1 = LocalDate.of(2026, 12, 1)
    private val dec31 = LocalDate.of(2026, 12, 31)

    @Test
    fun `total counts inclusive bounds`() {
        val expenses = listOf(
            expense(100, LocalDate.of(2026, 11, 30)),
            expense(200, dec1),
            expense(400, dec31),
            expense(800, LocalDate.of(2027, 1, 1)),
        )
        val answer = answerQuery(SpendingQuery(QueryType.TOTAL, from = dec1, to = dec31), expenses)
        assertEquals(600L, (answer as SpendingAnswer.Total).amountInKurus)
        assertEquals(2, answer.count)
    }

    @Test
    fun `null bounds mean all time`() {
        val expenses = listOf(expense(100, LocalDate.of(2020, 1, 1)), expense(200, dec31))
        val answer = answerQuery(SpendingQuery(QueryType.TOTAL), expenses) as SpendingAnswer.Total
        assertEquals(300L, answer.amountInKurus)
        assertEquals(2, answer.count)
    }

    @Test
    fun `store match ignores case in Turkish`() {
        val expenses = listOf(
            expense(500, dec1, store = "MİGROS JET"),
            expense(700, dec1, store = "BİM"),
        )
        val answer = answerQuery(SpendingQuery(QueryType.TOTAL, store = "migros"), expenses) as SpendingAnswer.Total
        assertEquals(500L, answer.amountInKurus)
        assertEquals(1, answer.count)
    }

    @Test
    fun `empty result is zero`() {
        val query = SpendingQuery(QueryType.TOTAL, category = Category.HEALTH)
        val answer = answerQuery(query, listOf(expense(100, dec1)))
        assertEquals(SpendingAnswer.Total(query, 0, 0), answer)
    }

    @Test
    fun `compare gives both periods and difference`() {
        val expenses = listOf(
            expense(1000, dec1),
            expense(500, LocalDate.of(2026, 11, 10)),
            expense(250, LocalDate.of(2026, 11, 20)),
        )
        val query = SpendingQuery(
            QueryType.COMPARE,
            from = dec1, to = dec31,
            compareFrom = LocalDate.of(2026, 11, 1), compareTo = LocalDate.of(2026, 11, 30),
        )
        val answer = answerQuery(query, expenses) as SpendingAnswer.Compare
        assertEquals(1000L, answer.amountInKurus)
        assertEquals(1, answer.count)
        assertEquals(750L, answer.compareAmountInKurus)
        assertEquals(2, answer.compareCount)
        assertEquals(250L, answer.differenceInKurus)
    }

    @Test
    fun `top category picks highest sum and ignores category filter`() {
        val expenses = listOf(
            expense(300, dec1, Category.FOOD),
            expense(200, dec1, Category.FOOD),
            expense(400, dec1, Category.GROCERY),
        )
        // category = GROCERY verilse bile yok sayılmalı; FOOD 500 ile önde.
        val query = SpendingQuery(QueryType.TOP_CATEGORY, category = Category.GROCERY)
        val answer = answerQuery(query, expenses) as SpendingAnswer.TopCategory
        assertEquals(Category.FOOD, answer.category)
        assertEquals(500L, answer.amountInKurus)
    }

    @Test
    fun `top category with no expenses is null`() {
        val answer = answerQuery(SpendingQuery(QueryType.TOP_CATEGORY), emptyList()) as SpendingAnswer.TopCategory
        assertNull(answer.category)
        assertEquals(0L, answer.amountInKurus)
    }

    @Test
    fun `top expense picks most expensive`() {
        val big = expense(9000, dec1)
        val answer = answerQuery(
            SpendingQuery(QueryType.TOP_EXPENSE),
            listOf(expense(100, dec1), big, expense(500, dec31)),
        ) as SpendingAnswer.TopExpense
        assertEquals(big, answer.expense)
    }

    @Test
    fun `unsupported`() {
        assertEquals(
            SpendingAnswer.Unsupported,
            answerQuery(SpendingQuery(QueryType.UNSUPPORTED), listOf(expense(100, dec1))),
        )
    }

    @Test
    fun `store match works for ASCII uppercase I`() {
        val answer = answerQuery(
            SpendingQuery(QueryType.TOTAL, store = "migros"),
            listOf(expense(500, dec1, store = "MIGROS JET")),
        ) as SpendingAnswer.Total
        assertEquals(1, answer.count)
    }

    @Test
    fun `query with dotless i still matches`() {
        val answer = answerQuery(
            SpendingQuery(QueryType.TOTAL, store = "BIM"),
            listOf(expense(500, dec1, store = "Bım"), expense(300, dec1, store = "bİm")),
        ) as SpendingAnswer.Total
        assertEquals(2, answer.count)
    }

    @Test
    fun `top expense tie goes to newest date`() {
        val newer = expense(900, dec31)
        val answer = answerQuery(
            SpendingQuery(QueryType.TOP_EXPENSE),
            listOf(expense(900, dec1), newer),
        ) as SpendingAnswer.TopExpense
        assertEquals(newer, answer.expense)
    }
}
