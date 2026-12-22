/*
 * GrokClient.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Grok'un (xAI) internet adresine istek gönderir ve cevabın metnini döndürür. Projenin "postacısı".
 *
 * Ne işe yarar:
 *   Claude'un hazır kütüphanesi Grok ile çalışmıyor; bu yüzden isteği kendimiz gönderiyoruz. Sorunun ne olduğunu
 *   bilmez (harcama, mağaza...): sadece talimatı ve cevap kalıbını (şema) taşır. Hataları bizim ortak hata
 *   türlerimize çevirir, böylece ekran Claude ile Grok'u ayırt etmek zorunda kalmaz.
 *   Deneme içindir: asıl hedef Claude. Claude dosyaları (ClaudeQuestionParser.kt...) yerinde duruyor.
 *
 * Kullandığı dosyalar:
 *   - data/receipt/ReceiptScanner.kt -> fırlattığı hata türleri (ReceiptScanException)
 *   - OkHttp                         -> internet isteği
 *   - Jackson                        -> JSON yazma ve okuma
 *
 * Bu dosyayı kullananlar:
 *   - data/grok/GrokQuestionParser.kt -> asistana yazılan cümleyi bununla gönderir
 *   - data/grok/GrokReceiptScanner.kt -> fiş fotoğrafını bununla gönderir
 *   - AppContainer.kt                 -> BuildConfig.XAI_API_KEY ile oluşturur
 *   - test/.../data/grok/             -> sahte internetle dener
 */
package com.eren.smartexpense.data.grok

import com.eren.smartexpense.data.receipt.ReceiptScanException
import com.fasterxml.jackson.databind.ObjectMapper
import java.io.IOException
import java.util.Base64
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

private const val GROK_URL = "https://api.grok.com/v1/responses"

// Cümleden ve fiş fotoğrafından bilgi ayıklayabilen, ucuz model.
private const val GROK_MODEL = "grok-4.3"

private val objectMapper = ObjectMapper()

// apiKey: local.properties'ten derleme sırasında gelen Grok anahtarı.
// http: isteği gönderen OkHttp istemcisi. Parametre olmasının sebebi: testte internete çıkmayan sahte bir tane verebilmek.
class GrokClient(
    private val apiKey: String,
    private val http: OkHttpClient = defaultHttp(),
) {

    /**
     * Talimatı gönderir, cevabın metnini (schema'ya uyan bir JSON yazısı) döndürür.
     * jpeg: varsa talimattan önce gönderilecek fotoğraf (fiş). Yoksa sadece yazı gider.
     * think: cevaptan önce düşünsün mü? Fişte evet (doğruluk), asistanda hayır (hız: 5,5 yerine yaklaşık 1,4 saniye).
     * schemaName: kalıba verilen kısa ad; Grok istiyor, anlamı yok.
     * Başarısız olursa ReceiptScanException türlerinden birini fırlatır.
     */
    suspend fun ask(instruction: String, schemaName: String, schema: Map<String, Any?>, jpeg: ByteArray? = null, think: Boolean = true): String {
        // Anahtar yoksa internete hiç çıkma: istek nasılsa reddedilirdi.
        if (apiKey.isBlank()) throw ReceiptScanException.NoApiKey()

        val request = Request.Builder()
            .url(GROK_URL)
            .header("Authorization", "Bearer $apiKey")
            .post(requestJson(instruction, schemaName, schema, jpeg, think).toRequestBody("application/json".toMediaType()))
            .build()

        // Dispatchers.IO: execute() cevap gelene kadar bekler; ana iş parçacığında çalışsa ekran donardı.
        return withContext(Dispatchers.IO) {
            try {
                // use: iş bitince (hata olsa bile) bağlantıyı kapatır.
                http.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) throw errorFor(response.code, body)
                    replyText(body) ?: throw ReceiptScanException.Unreadable()
                }
            } catch (e: IOException) { // internet yok, bağlantı koptu ya da süre doldu
                throw ReceiptScanException.Network()
            }
        }
    }

    // İsteğin gövdesi. mapOf'larla kurup JSON yazısına çeviriyoruz; tırnak ve özel karakterleri Jackson halleder.
    private fun requestJson(instruction: String, schemaName: String, schema: Map<String, Any?>, jpeg: ByteArray?, think: Boolean): String =
        objectMapper.writeValueAsString(
            mapOf(
                "model" to GROK_MODEL,
                // store = false: "bu konuşmayı saklama". Yazılmazsa Grok 30 gün saklıyor.
                "store" to false,
                // low: biraz düşün. none: hiç düşünme, hemen cevap ver.
                "reasoning" to mapOf("effort" to if (think) "low" else "none"),
                "input" to listOf(
                    // listOfNotNull: null olan parçayı (fotoğraf yoksa) listeye koymaz.
                    mapOf("role" to "user", "content" to listOfNotNull(jpeg?.let(::imagePart), mapOf("type" to "input_text", "text" to instruction)))
                ),
                // Cevabın şekli: Grok bu kalıba uyan bir JSON yazmak zorunda.
                "text" to mapOf(
                    "format" to mapOf("type" to "json_schema", "name" to schemaName, "schema" to schema, "strict" to true)
                ),
            )
        )

    // Fotoğraf JSON içinde gidebilsin diye baytlar yazıya (base64) çevrilir; baştaki "data:image/jpeg" türünü söyler.
    // detail = high: fişteki küçük yazılar okunabilsin diye resme ayrıntılı bak.
    private fun imagePart(jpeg: ByteArray): Map<String, Any?> = mapOf(
        "type" to "input_image",
        "image_url" to "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(jpeg),
        "detail" to "high",
    )

    // Cevap birkaç parçadan oluşur (düşünme özeti, mesaj...). Bize yalnızca "message" içindeki "output_text" lazım.
    // Cevap yarım kaldıysa (status "completed" değil) ya da metin yoksa null: yarım JSON'u kullanmak tehlikeli olurdu.
    private fun replyText(body: String): String? {
        val tree = runCatching { objectMapper.readTree(body) }.getOrNull() ?: return null
        if (tree.path("status").asText() != "completed") return null
        return tree.path("output")
            .filter { it.path("type").asText() == "message" }
            .flatMap { it.path("content") }
            .filter { it.path("type").asText() == "output_text" }
            .joinToString("") { it.path("text").asText() }
            .ifBlank { null }
    }

    // HTTP kodu -> bizim hata türümüz. Grok yanlış anahtara 400 de döndürebildiği için o durumda mesaja da bakıyoruz.
    private fun errorFor(code: Int, body: String): ReceiptScanException = when {
        code == 401 || code == 403 -> ReceiptScanException.InvalidKey()
        code == 400 && body.contains("api key", ignoreCase = true) -> ReceiptScanException.InvalidKey()
        // Bakiye bitti, çok istek (429), sunucu hatası (5xx) ve kalanlar.
        else -> ReceiptScanException.Unavailable()
    }

    companion object {
        // callTimeout: bir istek baştan sona en fazla 60 saniye sürsün. OkHttp'nin normal okuma sınırı 10 saniyedir,
        // yapay zekâ cevabı için kısa kalabilir; onu da uzatıyoruz.
        fun defaultHttp(): OkHttpClient = OkHttpClient.Builder()
            .callTimeout(60, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }
}
