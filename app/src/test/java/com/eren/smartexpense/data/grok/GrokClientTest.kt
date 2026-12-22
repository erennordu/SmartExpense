/*
 * GrokClientTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   GrokClient'ı internete çıkmadan dener: gönderilen istek doğru mu, cevap ve hatalar doğru çevriliyor mu?
 *   Interceptor (araya giren): OkHttp isteği yollamadan önce yakalayıp hazır bir cevap döndürür.
 *
 * Kullandığı dosyalar:
 *   - main/.../data/grok/GrokClient.kt        -> test edilen sınıf
 *   - main/.../data/receipt/ReceiptScanner.kt -> ReceiptScanException türleri
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor; ./gradlew test ile çalışır.
 */
package com.eren.smartexpense.data.grok

import com.eren.smartexpense.data.receipt.ReceiptScanException
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import java.io.IOException
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Her isteğe aynı cevabı veren sahte istemci. onRequest: gönderilen isteği teste gösterir.
internal fun fakeHttp(code: Int, body: String, onRequest: (Request) -> Unit = {}): OkHttpClient =
    OkHttpClient.Builder().addInterceptor(Interceptor { chain ->
        onRequest(chain.request())
        Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("test")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
    }).build()

// Grok'un cevap biçimi: önce düşünme (reasoning), sonra asıl mesaj.
internal fun grokReply(text: String): String = ObjectMapper().writeValueAsString(
    mapOf(
        "status" to "completed",
        "output" to listOf(
            mapOf("type" to "reasoning", "summary" to emptyList<Any>()),
            mapOf("type" to "message", "content" to listOf(mapOf("type" to "output_text", "text" to text))),
        ),
    )
)

class GrokClientTest {

    private val schema = mapOf("type" to "object")

    private fun ask(code: Int, body: String, key: String = "test-key", onRequest: (Request) -> Unit = {}): String =
        runBlocking { GrokClient(key, fakeHttp(code, body, onRequest)).ask("talimat", "query", schema) }

    private fun errorOf(code: Int, body: String): Exception? =
        try { ask(code, body); null } catch (e: ReceiptScanException) { e }

    @Test
    fun `boş anahtarda internete çıkmaz`() {
        var sent = false
        val error = try { ask(200, grokReply("{}"), key = "  ") { sent = true }; null } catch (e: ReceiptScanException) { e }
        assertTrue(error is ReceiptScanException.NoApiKey)
        assertFalse(sent)
    }

    @Test
    fun `istek doğru adrese ve doğru içerikle gider`() {
        var request: Request? = null
        ask(200, grokReply("{}")) { request = it }
        assertEquals("https://api.grok.com/v1/responses", request!!.url.toString())
        assertEquals("Bearer test-key", request!!.header("Authorization"))
        val json: JsonNode = ObjectMapper().readTree(Buffer().also { request!!.body!!.writeTo(it) }.readUtf8())
        assertEquals("grok-4.3", json.at("/model").asText())
        assertFalse(json.at("/store").asBoolean(true)) // Grok'a "cevabı saklama" deniyor
        assertEquals("low", json.at("/reasoning/effort").asText())
        assertEquals("talimat", json.at("/input/0/content/0/text").asText())
        assertEquals("json_schema", json.at("/text/format/type").asText())
        assertEquals("query", json.at("/text/format/name").asText())
        assertEquals("object", json.at("/text/format/schema/type").asText())
    }

    // Asistan hız için düşünmeyi kapatır; fiş okumada varsayılan (low) kalır (yukarıdaki test).
    @Test
    fun `think false ise düşünme kapalı istenir`() {
        var body = ""
        val http = fakeHttp(200, grokReply("{}")) { request -> body = Buffer().also { request.body!!.writeTo(it) }.readUtf8() }
        runBlocking { GrokClient("k", http).ask("t", "q", schema, think = false) }
        assertEquals("none", ObjectMapper().readTree(body).at("/reasoning/effort").asText())
    }

    @Test
    fun `düşünme bölümü atlanır, yalnızca cevap metni döner`() {
        assertEquals("{\"a\":1}", ask(200, grokReply("{\"a\":1}")))
    }

    @Test
    fun `yarım, boş ya da bozuk cevap okunamadı sayılır`() {
        val half = grokReply("{\"a\":").replace("completed", "incomplete")
        assertTrue(errorOf(200, half) is ReceiptScanException.Unreadable)
        assertTrue(errorOf(200, "{\"status\":\"completed\",\"output\":[]}") is ReceiptScanException.Unreadable)
        assertTrue(errorOf(200, "json değil") is ReceiptScanException.Unreadable)
    }

    // Grok yanlış anahtara 401 yerine 400 de döndürebiliyor; mesajında "API key" geçer.
    @Test
    fun `yanlış anahtar - anahtar geçersiz`() {
        assertTrue(errorOf(401, "{}") is ReceiptScanException.InvalidKey)
        assertTrue(errorOf(403, "{}") is ReceiptScanException.InvalidKey)
        assertTrue(errorOf(400, "{\"error\":\"Incorrect API key provided\"}") is ReceiptScanException.InvalidKey)
    }

    @Test
    fun `bakiye, yoğunluk ve sunucu hatası - hizmet kullanılamıyor`() {
        listOf(400, 402, 429, 500, 503).forEach { code ->
            assertTrue("$code", errorOf(code, "{\"error\":\"x\"}") is ReceiptScanException.Unavailable)
        }
    }

    @Test
    fun `bağlantı kopunca - internet yok`() {
        val http = OkHttpClient.Builder().addInterceptor(Interceptor { throw IOException("kopuk") }).build()
        val error = try {
            runBlocking { GrokClient("test-key", http).ask("t", "q", schema) }
            null
        } catch (e: ReceiptScanException) { e }
        assertTrue(error is ReceiptScanException.Network)
        // Anahtar hatanın hiçbir yerine (mesaj, sebep zinciri) sızmamalı.
        assertFalse(error!!.stackTraceToString().contains("test-key"))
    }
}
