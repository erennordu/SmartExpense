/*
 * SpendingQueryParserTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   parseSpendingQueryJson fonksiyonunun birim testleri: Claude'un JSON cevabı doğru SpendingQuery'ye
 *   çevriliyor mu, bozuk cevaplarda null dönüyor mu?
 *
 * Ne işe yarar:
 *   Telefon ya da internet olmadan, JSON çözme kurallarını saniyeler içinde denetler.
 *
 * Kullandığı dosyalar:
 *   - data/ask/SpendingQueryParser.kt -> test edilen fonksiyon
 *   - data/ask/SpendingQuery.kt       -> beklenen sonucun tipi
 *   - data/model/Category.kt          -> kategori beklentileri
 *
 * Bu dosyayı kullananlar:
 *   - Gradle (./gradlew test) -> testleri çalıştırır
 */
package com.eren.smartexpense.data.ask

import com.eren.smartexpense.data.model.Category
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpendingQueryParserTest {

    @Test
    fun `full TOTAL query is parsed`() {
        val json = """{"type":"TOTAL","category":"GROCERY","store":null,"from":"2026-12-01","to":"2026-12-31","compareFrom":null,"compareTo":null}"""
        val expected = SpendingQuery(
            type = QueryType.TOTAL,
            category = Category.GROCERY,
            from = LocalDate.of(2026, 12, 1),
            to = LocalDate.of(2026, 12, 31),
        )
        assertEquals(expected, parseSpendingQueryJson(json))
    }

    @Test
    fun `bad json returns null`() {
        assertNull(parseSpendingQueryJson("merhaba"))
    }

    @Test
    fun `unknown type returns null`() {
        assertNull(parseSpendingQueryJson("""{"type":"DANCE"}"""))
        assertNull(parseSpendingQueryJson("""{"category":"FOOD"}"""))
    }

    @Test
    fun `unknown category becomes null`() {
        val query = parseSpendingQueryJson("""{"type":"TOTAL","category":"PETS"}""")
        assertEquals(QueryType.TOTAL, query?.type)
        assertNull(query?.category)
    }

    @Test
    fun `blank store becomes null`() {
        val query = parseSpendingQueryJson("""{"type":"TOTAL","store":"  "}""")
        assertEquals(QueryType.TOTAL, query?.type)
        assertNull(query?.store)
    }

    @Test
    fun `nonsense date becomes null`() {
        val query = parseSpendingQueryJson("""{"type":"TOTAL","from":"0026-01-01","to":"abc"}""")
        assertEquals(QueryType.TOTAL, query?.type)
        assertNull(query?.from)
        assertNull(query?.to)
    }

    @Test
    fun `reversed range is swapped`() {
        val query = parseSpendingQueryJson(
            """{"type":"COMPARE","from":"2026-12-31","to":"2026-12-01","compareFrom":"2026-11-30","compareTo":"2026-11-01"}"""
        )
        assertEquals(LocalDate.of(2026, 12, 1), query?.from)
        assertEquals(LocalDate.of(2026, 12, 31), query?.to)
        assertEquals(LocalDate.of(2026, 11, 1), query?.compareFrom)
        assertEquals(LocalDate.of(2026, 11, 30), query?.compareTo)
    }

    @Test
    fun `compare without compare range returns null`() {
        assertNull(parseSpendingQueryJson("""{"type":"COMPARE","from":"2026-12-01","to":"2026-12-31"}"""))
    }

    @Test
    fun `single day range from equals to`() {
        val query = parseSpendingQueryJson("""{"type":"TOTAL","from":"2026-12-05","to":"2026-12-05"}""")
        assertEquals(LocalDate.of(2026, 12, 5), query?.from)
        assertEquals(LocalDate.of(2026, 12, 5), query?.to)
    }

    @Test
    fun `non-text values become null`() {
        val query = parseSpendingQueryJson("""{"type":"TOTAL","from":20261201,"store":5}""")
        assertEquals(QueryType.TOTAL, query?.type)
        assertNull(query?.from)
        assertNull(query?.store)
    }

    // --- ADD_EXPENSE: asistana "dün Migros'a 250 TL ekle" denince gelen JSON ---

    @Test
    fun `parses add expense with amount store and date`() {
        val json = """{"type":"ADD_EXPENSE","category":"GROCERY","store":"Migros","from":"2026-12-10","to":null,"compareFrom":null,"compareTo":null,"amountInKurus":25000,"note":null,"needsClarification":false}"""
        val expected = SpendingQuery(
            type = QueryType.ADD_EXPENSE,
            category = Category.GROCERY,
            store = "Migros",
            from = LocalDate.of(2026, 12, 10),
            amountInKurus = 25000L,
        )
        assertEquals(expected, parseSpendingQueryJson(json))
    }

    @Test
    fun `add expense with non integer amount gets null amount`() {
        val query = parseSpendingQueryJson("""{"type":"ADD_EXPENSE","store":"Migros","amountInKurus":250.5}""")
        assertEquals(QueryType.ADD_EXPENSE, query?.type)
        assertNull(query?.amountInKurus)
    }

    @Test
    fun `add expense with negative amount gets null amount`() {
        val query = parseSpendingQueryJson("""{"type":"ADD_EXPENSE","store":"Migros","amountInKurus":-500}""")
        assertNull(query?.amountInKurus)
    }

    @Test
    fun `needsClarification true is read`() {
        val query = parseSpendingQueryJson("""{"type":"ADD_EXPENSE","store":"Starbucks","needsClarification":true}""")
        assertEquals(true, query?.needsClarification)
    }

    @Test
    fun `add expense keeps the raw from date and ignores to`() {
        // from > to olsa bile ADD_EXPENSE'te tek bir gün vardır: orderedRange yer değiştirmemeli.
        val json = """{"type":"ADD_EXPENSE","store":"Migros","amountInKurus":25000,"from":"2026-12-10","to":"2026-12-01"}"""
        val query = parseSpendingQueryJson(json)
        assertEquals(LocalDate.of(2026, 12, 10), query?.from)
        assertNull(query?.to)
    }

    @Test
    fun `reversed range is still swapped for other types`() {
        val query = parseSpendingQueryJson("""{"type":"TOTAL","from":"2026-12-31","to":"2026-12-01"}""")
        assertEquals(LocalDate.of(2026, 12, 1), query?.from)
        assertEquals(LocalDate.of(2026, 12, 31), query?.to)
    }

    @Test
    fun `amount above the cap is unreadable and becomes null`() {
        val atCap = parseSpendingQueryJson("""{"type":"ADD_EXPENSE","store":"Migros","amountInKurus":100000000}""")
        val aboveCap = parseSpendingQueryJson("""{"type":"ADD_EXPENSE","store":"Migros","amountInKurus":100000001}""")
        assertEquals(100_000_000L, atCap?.amountInKurus)
        assertNull(aboveCap?.amountInKurus)
    }

    @Test
    fun `amount too large for a Long becomes null without wrapping`() {
        // 2^64 + 5: asLong() sessizce 5'e sarardı. canConvertToLong kontrolü bunu null yapmalı.
        val json = """{"type":"ADD_EXPENSE","store":"Migros","amountInKurus":18446744073709551621}"""
        assertNull(parseSpendingQueryJson(json)?.amountInKurus)
    }

    @Test
    fun `note is capped at 200 characters`() {
        val longNote = "a".repeat(300)
        val query = parseSpendingQueryJson("""{"type":"ADD_EXPENSE","store":"Migros","amountInKurus":100,"note":"$longNote"}""")
        assertEquals(200, query?.note?.length)
    }

    @Test
    fun `short note is kept as is`() {
        val query = parseSpendingQueryJson("""{"type":"ADD_EXPENSE","store":"Migros","amountInKurus":100,"note":"doğum günü"}""")
        assertEquals("doğum günü", query?.note)
    }

    @Test
    fun `existing total query keeps needsClarification false and null amount`() {
        val query = parseSpendingQueryJson("""{"type":"TOTAL","category":"FOOD"}""")
        assertEquals(false, query?.needsClarification)
        assertNull(query?.amountInKurus)
        assertNull(query?.note)
    }
}
