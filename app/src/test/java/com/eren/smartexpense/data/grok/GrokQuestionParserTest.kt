/*
 * GrokQuestionParserTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   GrokQuestionParser'ı internete çıkmadan dener: Grok'un cevabı doğru SpendingQuery'ye çevriliyor mu,
 *   gönderilen talimat, düşünme ayarı ve cevap kalıbı (şema) doğru mu?
 *
 * Kullandığı dosyalar:
 *   - main/.../data/grok/GrokQuestionParser.kt -> test edilen sınıf
 *   - GrokClientTest.kt                        -> fakeHttp ve grokReply (sahte internet)
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor; ./gradlew test ile çalışır.
 */
package com.eren.smartexpense.data.grok

import com.eren.smartexpense.data.ask.QueryType
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.receipt.ReceiptScanException
import com.fasterxml.jackson.databind.ObjectMapper
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GrokQuestionParserTest {

    private val today = LocalDate.of(2026, 12, 16)

    private val addReply = """{"type":"ADD_EXPENSE","category":"GROCERY","store":"Migros","from":"2026-12-16","to":null,
        "compareFrom":null,"compareTo":null,"amountInKurus":25000,"note":null,"needsClarification":false}"""

    @Test
    fun `harcama ekleme cümlesi alanlara ayrılır`() {
        var sent = ""
        val http = fakeHttp(200, grokReply(addReply)) { request -> sent = Buffer().also { request.body!!.writeTo(it) }.readUtf8() }
        val query = runBlocking { GrokQuestionParser(GrokClient("k", http)) { today }.parse("Migros'a 250 TL ekle") }
        assertEquals(QueryType.ADD_EXPENSE, query.type)
        assertEquals(25000L, query.amountInKurus)
        assertEquals("Migros", query.store)
        assertEquals(Category.GROCERY, query.category)
        assertEquals(today, query.from)
        // Talimatta bugünün tarihi ve kullanıcının cümlesi olmalı.
        val instruction = ObjectMapper().readTree(sent).at("/input/0/content/0/text").asText()
        assertTrue(instruction.contains("2026-12-16"))
        assertTrue(instruction.contains("Migros'a 250 TL ekle"))
        // Asistan hızlı olsun diye düşünme kapalı gönderilir.
        assertEquals("none", ObjectMapper().readTree(sent).at("/reasoning/effort").asText())
    }

    @Test
    fun `taksit cümlesi alanlara ayrılır`() {
        val reply = """{"type":"ADD_INSTALLMENT","category":"LOAN","store":"Mobilya","from":null,"to":null,
            "compareFrom":null,"compareTo":null,"amountInKurus":200000,"note":null,"needsClarification":false,
            "installments":5,"amountIsMonthly":false,"dayOfMonth":null}"""
        val query = runBlocking {
            GrokQuestionParser(GrokClient("k", fakeHttp(200, grokReply(reply)))) { today }.parse("2000 liralık 5 taksitli mobilya aldım")
        }
        assertEquals(QueryType.ADD_INSTALLMENT, query.type)
        assertEquals("Mobilya", query.store)
        assertEquals(200000L, query.amountInKurus)
        assertEquals(5, query.installments)
    }

    @Test(expected = ReceiptScanException.Unreadable::class)
    fun `anlaşılmayan cevap okunamadı sayılır`() {
        runBlocking { GrokQuestionParser(GrokClient("k", fakeHttp(200, grokReply("merhaba")))) { today }.parse("x") }
    }

    // Grok belgelerinde "yazı ya da null" anyOf ile anlatılıyor; tip listesi ve null içeren enum yok.
    @Test
    fun `şemada tip listesi ve null enum yok, her alan zorunlu`() {
        val schema = ObjectMapper().valueToTree<com.fasterxml.jackson.databind.JsonNode>(grokQuestionSchema())
        assertTrue(schema.at("/properties").fieldNames().asSequence().toSet().containsAll(listOf("installments", "amountIsMonthly", "dayOfMonth")))
        assertTrue(schema.findValues("type").none { it.isArray })
        assertTrue(schema.findValues("enum").all { enum -> enum.none { it.isNull } })
        assertEquals(schema.at("/properties").fieldNames().asSequence().toSet(), schema.at("/required").map { it.asText() }.toSet())
    }
}
