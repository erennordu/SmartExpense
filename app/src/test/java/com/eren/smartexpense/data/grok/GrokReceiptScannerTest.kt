/*
 * GrokReceiptScannerTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   GrokReceiptScanner'ı internete çıkmadan dener: fotoğraf isteğe doğru konuyor mu, cevap fişe doğru çevriliyor mu?
 *
 * Kullandığı dosyalar:
 *   - main/.../data/grok/GrokReceiptScanner.kt -> test edilen sınıf
 *   - GrokClientTest.kt                        -> fakeHttp ve grokReply (sahte internet)
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor; ./gradlew test ile çalışır.
 */
package com.eren.smartexpense.data.grok

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.receipt.ReceiptField
import com.eren.smartexpense.data.receipt.ReceiptScanException
import com.eren.smartexpense.data.receipt.ScannedReceipt
import com.eren.smartexpense.data.receipt.UnreadableReason
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import java.time.LocalDate
import java.util.Base64
import java.util.Locale
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import okio.Buffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GrokReceiptScannerTest {

    private val photo = byteArrayOf(1, 2, 3)

    private fun scan(reply: String, locale: Locale = Locale.forLanguageTag("tr"), onRequest: (Request) -> Unit = {}): ScannedReceipt =
        runBlocking { GrokReceiptScanner(GrokClient("k", fakeHttp(200, grokReply(reply), onRequest)), { locale }).scan(photo) }

    private fun reply(store: String?, total: String?, reason: String? = null) = ObjectMapper().writeValueAsString(
        mapOf(
            "storeName" to store, "total" to total, "date" to "2026-12-03", "category" to "GROCERY",
            "uncertainFields" to listOf("date"), "uncertaintyNote" to "Tarih bulanık.", "unreadableReason" to reason,
        )
    )

    @Test
    fun `cevap fişe çevrilir`() {
        val receipt = scan(reply("Migros", "1250.90"))
        assertEquals("Migros", receipt.storeName)
        assertEquals(125090L, receipt.amountInKurus)
        assertEquals(LocalDate.of(2026, 12, 3), receipt.date)
        assertEquals(Category.GROCERY, receipt.category)
        assertEquals(setOf(ReceiptField.DATE), receipt.uncertainFields)
    }

    @Test
    fun `istekte önce fotoğraf sonra talimat gider, not uygulama dilinde istenir`() {
        var json: JsonNode? = null
        scan(reply("Migros", "10.00"), Locale.ENGLISH) { request ->
            json = ObjectMapper().readTree(Buffer().also { request.body!!.writeTo(it) }.readUtf8())
        }
        val image = json!!.at("/input/0/content/0")
        assertEquals("input_image", image.path("type").asText())
        val prefix = "data:image/jpeg;base64,"
        val url = image.path("image_url").asText()
        assertTrue(url.startsWith(prefix))
        assertArrayEquals(photo, Base64.getDecoder().decode(url.removePrefix(prefix)))
        assertEquals("input_text", json!!.at("/input/0/content/1/type").asText())
        assertTrue(json!!.at("/input/0/content/1/text").asText().contains("English"))
    }

    @Test
    fun `okunamayan fişte neden taşınır`() {
        val error = try { scan(reply(null, null, "DARK")); null } catch (e: ReceiptScanException) { e }
        assertEquals(UnreadableReason.DARK, (error as ReceiptScanException.Unreadable).reason)
    }

    @Test
    fun `şemada tip listesi ve null enum yok, her alan zorunlu`() {
        val schema = ObjectMapper().valueToTree<JsonNode>(grokReceiptSchema())
        assertTrue(schema.findValues("type").none { it.isArray })
        assertTrue(schema.findValues("enum").all { enum -> enum.none { it.isNull } })
        assertEquals(schema.at("/properties").fieldNames().asSequence().toSet(), schema.at("/required").map { it.asText() }.toSet())
    }
}
