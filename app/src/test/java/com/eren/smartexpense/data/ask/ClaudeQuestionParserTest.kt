/*
 * ClaudeQuestionParserTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   ClaudeQuestionParser'ın internete çıkmadan kontrol edilebilen kurallarını dener:
 *     - API anahtarı boşsa hemen NoApiKey hatası fırlatmalı
 *     - Claude'a giden talimat bugünün tarihini, soruyu ve her kategori adını içermeli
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
}
