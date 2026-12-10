/*
 * ClaudeReceiptScannerTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   ClaudeReceiptScanner'ın internete çıkmadan kontrol edilebilen kuralını dener:
 *   API anahtarı boşsa hemen NoApiKey hatası fırlatmalı.
 *
 * Ne işe yarar:
 *   Anahtar henüz yokken (projenin sonuna kadar böyle) uygulamanın boşuna istek atmadığını ve
 *   ekranın "anahtar henüz eklenmedi" diyebileceğini kanıtlar. Gerçek Claude isteği burada denenmez
 *   (anahtar ve internet ister); onu anahtarı aldığımızda emülatörde deneyeceğiz.
 *
 * Kullandığı dosyalar:
 *   - main/.../data/receipt/ClaudeReceiptScanner.kt -> test edilen sınıf
 *   - main/.../data/receipt/ReceiptScanner.kt       -> ReceiptScanException.NoApiKey
 *   - kotlinx-coroutines -> runBlocking (suspend fonksiyonu testten çağırmak için)
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor. Sadece ./gradlew test çalıştırıyor.
 */
package com.eren.smartexpense.data.receipt

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class ClaudeReceiptScannerTest {

    // expected = ...: "bu test, şu hata fırlatılırsa BAŞARILI sayılır". Hata fırlatılmazsa ya da
    // başka bir hata fırlatılırsa test kırmızı olur.
    // ::class -> sınıfın kendisi (nesnesi değil). JUnit hangi hatayı beklediğini böyle anlıyor.
    @Test(expected = ReceiptScanException.NoApiKey::class)
    fun `anahtar boşsa internete çıkmadan NoApiKey`() {
        // runBlocking: suspend fonksiyonu normal (suspend olmayan) bir yerden çağırmanın yolu.
        // İçindeki iş bitene kadar bekler. Uygulamada kullanılmaz (ekranı dondurur), testte uygundur.
        // byteArrayOf(1): içinde tek bayt olan sahte bir "fotoğraf"; anahtar kontrolü ona hiç bakmadan dönmeli.
        runBlocking {
            ClaudeReceiptScanner(apiKey = "").scan(byteArrayOf(1))
        }
    }

    @Test(expected = ReceiptScanException.NoApiKey::class)
    fun `sadece boşluktan oluşan anahtar da yok sayılır`() {
        runBlocking {
            ClaudeReceiptScanner(apiKey = "   ").scan(byteArrayOf(1))
        }
    }

    // --- Güven alanları: şema ve talimat, Claude'a "emin olmadığın alanı bildir" dediğimizi kanıtlar ---

    @Test
    fun `şema uncertainFields ve uncertaintyNote içerir`() {
        val schema = ClaudeReceiptScanner(apiKey = "x").buildOutputFormat().toString()
        assertTrue(schema, schema.contains("uncertainFields"))
        assertTrue(schema, schema.contains("uncertaintyNote"))
        // Dört alan adı şemada (enum olarak) geçmeli.
        listOf("storeName", "total", "date", "category").forEach { assertTrue(schema, schema.contains(it)) }
    }

    @Test
    fun `şemada uncertainFields dört alan adından oluşan bir dizidir`() {
        // JSON'a çevirmeden toString ile bakıyoruz: dizi tipi, elemanların yazı olması ve enum listesi bir arada.
        val schema = ClaudeReceiptScanner(apiKey = "x").buildOutputFormat().toString()
        val compact = schema.replace(" ", "")
        assertTrue(schema, compact.contains("uncertainFields={type=array,items={type=string,enum=[storeName,total,date,category]}}"))
        // Yapılandırılmış çıktı: her alan required'da olmalı.
        assertTrue(schema, compact.contains("required=[storeName,total,date,category,uncertainFields,uncertaintyNote,unreadableReason]"))
    }

    @Test
    fun `talimat güven alanlarını anlatır`() {
        val instruction = ClaudeReceiptScanner(apiKey = "x").buildInstruction()
        assertTrue(instruction.contains("uncertainFields"))
        assertTrue(instruction.contains("uncertaintyNote"))
    }

    @Test
    fun `talimat uygulama diline göre not dilini ister`() {
        val scanner = ClaudeReceiptScanner(apiKey = "x")
        assertTrue(scanner.buildInstruction(Locale("tr")).contains("Turkish"))
        assertTrue(scanner.buildInstruction(Locale.ENGLISH).contains("English"))
    }

    // --- Okunamama nedeni ---

    @Test
    fun `şema unreadableReason alanını dört nedenle içerir`() {
        val schema = ClaudeReceiptScanner(apiKey = "x").buildOutputFormat().toString().replace(" ", "")
        assertTrue(schema, schema.contains("unreadableReason={type=[string,null],enum=[DARK,BLURRY,CROPPED,NOT_A_RECEIPT,null]}"))
        assertTrue(schema, schema.contains("uncertaintyNote,unreadableReason]"))
    }

    @Test
    fun `talimat unreadableReason alanını anlatır`() {
        assertTrue(ClaudeReceiptScanner(apiKey = "x").buildInstruction().contains("unreadableReason"))
    }

    @Test
    fun `sadece neden içeren cevap Unreadable(reason) fırlatır`() {
        val scanner = ClaudeReceiptScanner(apiKey = "x")
        val e = runCatching {
            scanner.receiptFromReply("""{"storeName":null,"total":null,"unreadableReason":"DARK"}""")
        }.exceptionOrNull()
        assertTrue(e is ReceiptScanException.Unreadable)
        assertEquals(UnreadableReason.DARK, (e as ReceiptScanException.Unreadable).reason)
    }

    @Test
    fun `mağaza ya da tutar okunduysa neden olsa da fiş döner`() {
        val scanner = ClaudeReceiptScanner(apiKey = "x")
        val receipt = scanner.receiptFromReply("""{"storeName":"Migros","total":null,"unreadableReason":"BLURRY"}""")
        assertEquals("Migros", receipt.storeName)
    }

    @Test
    fun `neden yoksa ve alanlar boşsa fiş yine döner`() {
        val receipt = ClaudeReceiptScanner(apiKey = "x").receiptFromReply("""{"storeName":null,"total":null}""")
        assertNull(receipt.storeName)
    }

    @Test(expected = ReceiptScanException.Unreadable::class)
    fun `JSON değilse Unreadable`() {
        ClaudeReceiptScanner(apiKey = "x").receiptFromReply("merhaba")
    }
}
