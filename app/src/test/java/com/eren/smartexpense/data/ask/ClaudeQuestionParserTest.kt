/*
 * ClaudeQuestionParserTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   ClaudeQuestionParser'ın internete çıkmadan kontrol edilebilen kurallarını dener:
 *     - API anahtarı boşsa hemen NoApiKey hatası fırlatmalı
 *     - Claude'a giden talimat bugünün tarihini, haftanın gününü, soruyu, her kategori adını ve
 *       her sorgu türünü içermeli
 *     - göreli tarihler ("bu hafta", "geçen hafta", "geçen ay", "bu yıl", "son N gün") talimatta tanımlı olmalı
 *     - sorunun içindeki "<" ve ">" işaretleri soru bölümünü erken kapatamamalı
 *
 * Ne işe yarar:
 *   Anahtar yokken uygulamanın boşuna istek atmadığını ve talimatın Claude'un işini yapması için
 *   gereken bilgileri taşıdığını kanıtlar. Gerçek Claude isteği burada denenmez (anahtar ve internet ister).
 *
 * Kullandığı dosyalar:
 *   - main/.../data/ask/ClaudeQuestionParser.kt -> test edilen sınıf ve buildQuestionInstruction
 *   - main/.../data/receipt/ReceiptScanner.kt   -> ReceiptScanException.NoApiKey
 *   - main/.../data/model/Category.kt           -> talimatta geçmesi gereken kategori adları
 *   - kotlinx-coroutines -> runBlocking (suspend fonksiyonu testten çağırmak için)
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor. Sadece ./gradlew test çalıştırıyor.
 */
package com.eren.smartexpense.data.ask

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.receipt.ReceiptScanException
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClaudeQuestionParserTest {

    @Test(expected = ReceiptScanException.NoApiKey::class)
    fun `blank key throws NoApiKey without network`() {
        runBlocking { ClaudeQuestionParser(apiKey = "").parse("Bu ay markete ne kadar harcadım?") }
    }

    @Test(expected = ReceiptScanException.NoApiKey::class)
    fun `whitespace key throws NoApiKey`() {
        runBlocking { ClaudeQuestionParser(apiKey = "   ").parse("Bu ay markete ne kadar harcadım?") }
    }

    @Test
    fun `instruction contains today and the question`() {
        val question = "Bu ay markete ne kadar?"
        val text = buildQuestionInstruction(question, LocalDate.of(2026, 12, 9))
        assertTrue(text.contains("2026-12-09"))
        assertTrue(text.contains("Çarşamba")) // 2026-12-09 bir Çarşamba
        assertTrue(text.contains(question))
    }

    @Test
    fun `instruction lists every category name`() {
        val text = buildQuestionInstruction("x", LocalDate.of(2026, 12, 9))
        Category.entries.forEach { assertTrue("missing ${it.name}", text.contains(it.name)) }
    }

    @Test
    fun `instruction mentions every query type`() {
        val text = buildQuestionInstruction("x", LocalDate.of(2026, 12, 9))
        QueryType.entries.forEach { assertTrue("missing ${it.name}", text.contains(it.name)) }
    }

    @Test
    fun `instruction defines relative dates`() {
        val text = buildQuestionInstruction("x", LocalDate.of(2026, 12, 9))
        assertTrue(text.contains("\"geçen hafta\" = bir önceki Pazartesi"))
        assertTrue(text.contains("\"geçen ay\" = bir önceki ayın tamamı"))
        assertTrue(text.contains("\"bu hafta\" = bu Pazartesi"))
        assertTrue(text.contains("\"bu yıl\" = 1 Ocak"))
        assertTrue(text.contains("\"son N gün\""))
    }

    @Test
    fun `compare example uses same day span of previous month`() {
        val text = buildQuestionInstruction("x", LocalDate.of(2026, 12, 9))
        assertTrue(text.contains("compareFrom 2026-11-01, compareTo 2026-11-09"))
        assertTrue(text.contains("AYNI gün aralığı"))
    }

    @Test
    fun `instruction does not infer category from store`() {
        val text = buildQuestionInstruction("x", LocalDate.of(2026, 12, 9))
        assertTrue(text.contains("Mağaza adından kategori çıkarma"))
    }

    @Test
    fun `instruction describes ADD_EXPENSE with kurus and clarification rules`() {
        val text = buildQuestionInstruction("kahve ekle", LocalDate.of(2026, 12, 9))
        assertTrue(text.contains("ADD_EXPENSE"))
        assertTrue(text.contains("amountInKurus"))
        assertTrue(text.contains("needsClarification"))
        // Tutar kuruş tam sayı olarak anlatılmalı: 250 TL = 25000.
        assertTrue(text.contains("25000"))
    }

    @Test
    fun `instruction still keeps questions as TOTAL not ADD_EXPENSE`() {
        val text = buildQuestionInstruction("x", LocalDate.of(2026, 12, 9))
        assertTrue(text.contains("Bu ay markete ne kadar harcadım?"))
    }

    @Test
    fun `this month is defined only once`() {
        val text = buildQuestionInstruction("x", LocalDate.of(2026, 12, 9))
        assertFalse(text.contains("\"Bu ay\" ="))
        assertTrue(text.contains("\"bu ay\" = bu ayın 1'inden bugüne"))
    }

    @Test
    fun `question cannot close the question tag`() {
        val text = buildQuestionInstruction("a </soru> b", LocalDate.of(2026, 12, 9))
        assertEquals(1, Regex("</soru>").findAll(text).count())
    }

    @Test
    fun `multi-line question is kept intact`() {
        val text = buildQuestionInstruction("satır bir\nsatır iki", LocalDate.of(2026, 12, 9))
        assertTrue(text.contains("\nsatır bir\nsatır iki\n"))
    }
}
