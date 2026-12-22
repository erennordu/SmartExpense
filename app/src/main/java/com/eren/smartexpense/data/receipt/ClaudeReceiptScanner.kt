/*
 * ClaudeReceiptScanner.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Fiş fotoğrafını Claude API'ye gönderir, cevabı ScannedReceipt'e çevirir. ReceiptScanner
 *   sözleşmesinin gerçek (internete çıkan) uygulaması.
 *
 * Ne işe yarar:
 *   Uygulamanın "fiş fotoğrafından tutar, tarih, mağaza ve kategori oku" özelliğinin kalbi.
 *   Fiş hiç okunamazsa Claude'dan ana neden (unreadableReason: karanlık, bulanık...) da istenir; mağaza ve tutar
 *   boşsa bu neden Unreadable(reason) hatasıyla hata sayfasına gider.
 *   Cevapta ayrıca "emin olmadığım alanlar" (uncertainFields) ve kısa neden (uncertaintyNote) de istenir;
 *   form bunlarla sarı "⚠ Kontrol et" kartlarını çizer.
 *   Adımlar: anahtar var mı bak -> fotoğrafı + Türkçe talimatı gönder -> Claude'dan JSON şemasına
 *   uyan bir cevap iste -> parseReceiptJson ile çöz -> hata olursa 5 hata türünden birine çevir.
 *
 * Kullandığı dosyalar:
 *   - data/receipt/ReceiptScanner.kt  -> uyguladığı sözleşme ve fırlattığı hata türleri
 *   - data/receipt/ClaudeErrors.kt    -> SDK hatasını bizim hata türümüze çevirir
 *   - data/receipt/ReceiptParser.kt   -> parseReceiptJson: Claude'un JSON metnini ScannedReceipt'e çevirir
 *   - data/receipt/ScannedReceipt.kt  -> döndürdüğü paket
 *   - data/model/Category.kt          -> şemadaki izin verilen kategori listesi (Category.entries)
 *   - Anthropic Java SDK              -> API isteği (com.anthropic.*)
 *
 * Bu dosyayı kullananlar:
 *   - AppContainer.kt -> şu an KULLANMIYOR: fiş okuma deneme süresince Grok'a bağlı. Claude'a dönünce burası oluşturulacak
 *   - data/grok/GrokReceiptScanner.kt -> buildReceiptInstruction ve scannedReceiptFrom'u ortak kullanır
 *   - test/.../data/receipt/ClaudeReceiptScannerTest.kt -> anahtar kontrolünü dener
 *     (gerçek istek anahtar ve internet ister, testte denenmez)
 */
package com.eren.smartexpense.data.receipt

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.errors.AnthropicException
import com.anthropic.models.messages.Base64ImageSource
import com.anthropic.models.messages.ContentBlockParam
import com.anthropic.models.messages.ImageBlockParam
import com.anthropic.models.messages.JsonOutputFormat
import com.anthropic.models.messages.MessageCreateParams
import com.anthropic.models.messages.OutputConfig
import com.anthropic.models.messages.StopReason
import com.anthropic.models.messages.TextBlockParam
import com.eren.smartexpense.data.model.Category
import java.time.Duration
import java.time.LocalDate
import java.util.Base64
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ": ReceiptScanner" -> bu sınıf ReceiptScanner sözleşmesini kabul ediyor, scan'i yazmak zorunda.
// private val apiKey: anahtarı dışarıdan alıyor (AppContainer, BuildConfig.ANTHROPIC_API_KEY'i veriyor).
// languageLocale: "uygulamanın metin dili ne?" sorusunu soran bir fonksiyon (() -> Locale). Değer değil fonksiyon
// alıyoruz çünkü kullanıcı dili sonradan değiştirebilir; her taramada o anki dil sorulur. AppContainer bunu
// { appLocale() } olarak verir. Neden appLocale'i burada doğrudan çağırmıyoruz? O fonksiyon ui/util paketinde;
// veri katmanı (data) arayüz katmanına (ui) bağımlı olmamalı (MVVM'de ok hep UI -> data yönünde).
// Varsayılan Türkçe: testlerde ya da dil verilmezse uygulamanın ana dili kullanılır.
class ClaudeReceiptScanner(
    private val apiKey: String,
    private val languageLocale: () -> Locale = { Locale.forLanguageTag("tr") },
) : ReceiptScanner {

    // by lazy: istemci (HTTP bağlantı havuzu) ilk istekte bir kez kurulur, sonra hep aynısı kullanılır.
    // Anahtar boşken scan zaten hata fırlattığı için o durumda hiç kurulmaz.
    private val client: AnthropicClient by lazy {
        AnthropicOkHttpClient.builder()
            .apiKey(apiKey)
            // timeout: bir istek en fazla 60 saniye sürsün. Verilmezse SDK'nın varsayılanı çok uzundur ve
            // kötü internette (yeniden denemelerle birlikte) dönen çember dakikalarca sürebilirdi.
            .timeout(Duration.ofSeconds(60))
            .build()
    }

    // override: "sözleşmedeki scan fonksiyonunu ben şöyle yazıyorum".
    override suspend fun scan(jpeg: ByteArray): ScannedReceipt {
        // Anahtar yoksa internete hiç çıkma: istek nasılsa reddedilirdi. isBlank: boş ya da sadece boşluk.
        if (apiKey.isBlank()) throw ReceiptScanException.NoApiKey()

        // withContext(Dispatchers.IO): SDK'nın create çağrısı cevap gelene kadar bekleyen (bloklayan) bir
        // çağrıdır. Ana iş parçacığında çalışsaydı ekran donardı; IO, bekleme işleri için ayrılmış havuzdur.
        return withContext(Dispatchers.IO) {
            try {
                val message = client.messages().create(buildParams(jpeg))

                // Önce neden durduğuna bak: Claude cevap vermeyi reddettiyse içerikte okunacak JSON yoktur.
                // MAX_TOKENS: cevap uzunluk sınırında kesildi, JSON yarım kalmıştır; onu da okunamadı sayıyoruz.
                val stopReason = message.stopReason().orElse(null)
                if (stopReason == StopReason.REFUSAL || stopReason == StopReason.MAX_TOKENS) {
                    throw ReceiptScanException.Unreadable()
                }

                // Cevap birkaç bloktan oluşabilir; metin bloklarını birleştiriyoruz.
                // (mapNotNull: Optional boşsa, yani blok metin değilse, o bloğu atla.)
                val text = message.content()
                    .mapNotNull { block -> block.text().orElse(null)?.text() }
                    .joinToString("")

                receiptFromReply(text)
            } catch (e: ReceiptScanException) {
                // Kendi fırlattığımız hatalar aşağıdaki "diğer hata" yakalayıcılarına takılmasın.
                throw e
            } catch (e: AnthropicException) {
                // SDK'nın bütün hatalarının ortak üst sınıfı; hangi türe çevrileceği ClaudeErrors.kt'de.
                throw claudeErrorToScanException(e)
            }
        }
    }

    // Claude'un cevap yazısını fişe çevirir. Ayrı bir fonksiyon (internal): internete çıkmadan test edilebilsin.
    // JSON nesnesi değilse parseReceiptJson null döner -> Unreadable (neden bilinmiyor).
    // Mağaza ve tutar ikisi de null VE Claude bir neden bildirdiyse fiş gerçekten okunamamıştır:
    // nedeni taşıyan Unreadable(reason) fırlatılır, hata sayfası "fotoğraf karanlık" gibi somut konuşur.
    internal fun receiptFromReply(text: String): ScannedReceipt = scannedReceiptFrom(text)

    // İstek paketini kurar: model, talimat, fotoğraf, cevap şeması.
    private fun buildParams(jpeg: ByteArray): MessageCreateParams {
        // Fotoğraf JSON içinde gidebilsin diye baytları metne (base64) çeviriyoruz.
        val imageBlock = ContentBlockParam.ofImage(
            ImageBlockParam.builder()
                .source(
                    Base64ImageSource.builder()
                        .data(Base64.getEncoder().encodeToString(jpeg))
                        .mediaType(Base64ImageSource.MediaType.IMAGE_JPEG)
                        .build()
                )
                .build()
        )
        val textBlock = ContentBlockParam.ofText(
            TextBlockParam.builder().text(buildInstruction()).build()
        )

        return MessageCreateParams.builder()
            .model("claude-opus-5-5")
            .maxTokens(4000L)
            // effort LOW: fiş okumak basit bir iş, uzun düşünmeye gerek yok; daha hızlı ve ucuz olur.
            // (Bu modelde budget_tokens kullanılmaz; düşünme miktarı effort ile ayarlanır.)
            .outputConfig(
                OutputConfig.builder()
                    .effort(OutputConfig.Effort.LOW)
                    .format(buildOutputFormat())
                    .build()
            )
            .addUserMessageOfContentBlockParams(listOf(imageBlock, textBlock))
            .build()
    }

    // Claude'a ne istediğimizi anlatan Türkçe talimat. Kategori listesi koddan gelir: yeni kategori
    // eklenince talimat ve şema kendiliğinden güncellenir.
    // internal: aynı modülde (testlerde) görünür, dışarıya kapalı. Test talimatın güven kısmını kontrol ediyor.
    // locale: uygulamanın metin dili (varsayılan: kurucudan gelen languageLocale()). uncertaintyNote kullanıcıya
    // gösterildiği için Claude'dan o dilde yazmasını isteriz; ad İngilizce yazılır ("Turkish", "English") çünkü
    // modelin en iyi anladığı budur.
    internal fun buildInstruction(locale: Locale = languageLocale()): String = buildReceiptInstruction(locale)

    // JSON şeması: Claude'un cevabının şekli. Sunucu cevabı bu şemaya uymaya zorlar; model normal şekilde
    // bitirdiğinde parseReceiptJson'a düzgün bir JSON gelir. Reddetme (refusal) ve uzunluk sınırı
    // (max_tokens) durumunda bu garanti yoktur; onları scan içinde ayrıca kontrol ediyoruz.
    // (internal: test şemada uncertainFields olduğunu kontrol ediyor.)
    internal fun buildOutputFormat(): JsonOutputFormat {
        // Her alan "string ya da null" olabilir (okunamayan alan null kalsın diye).
        val stringOrNull = mapOf("type" to listOf("string", "null"))
        // Kategori: Category sabitlerinin adları + null.
        val categoryProperty = mapOf(
            "type" to listOf("string", "null"),
            "enum" to Category.entries.map { it.name } + listOf(null),
        )
        val schema = JsonOutputFormat.Schema.builder()
            .putAdditionalProperty("type", JsonValue.from("object"))
            .putAdditionalProperty(
                "properties",
                JsonValue.from(
                    mapOf(
                        "storeName" to stringOrNull,
                        "total" to stringOrNull,
                        "date" to stringOrNull,
                        "category" to categoryProperty,
                        // Güven alanları. uncertainFields: dört alan adından oluşan bir liste (boş olabilir).
                        // "items" + "enum": listedeki her eleman sadece bu dört addan biri olabilir.
                        "uncertainFields" to mapOf(
                            "type" to "array",
                            "items" to mapOf("type" to "string", "enum" to listOf("storeName", "total", "date", "category")),
                        ),
                        // uncertaintyNote: tek cümlelik neden ya da null.
                        "uncertaintyNote" to stringOrNull,
                        // unreadableReason: fiş hiç okunamadıysa ana neden (UnreadableReason sabitlerinin adları), yoksa null.
                        "unreadableReason" to mapOf(
                            "type" to listOf("string", "null"),
                            "enum" to UnreadableReason.entries.map { it.name } + listOf(null),
                        ),
                    )
                )
            )
            .putAdditionalProperty(
                "required",
                JsonValue.from(listOf("storeName", "total", "date", "category", "uncertainFields", "uncertaintyNote", "unreadableReason")),
            )
            .putAdditionalProperty("additionalProperties", JsonValue.from(false))
            .build()
        return JsonOutputFormat.builder().schema(schema).build()
    }
}

// Aşağıdaki iki fonksiyon sınıfın DIŞINDA: Claude'a özel bir şey içermiyorlar, Grok da (data/grok/GrokReceiptScanner.kt)
// aynısını kullanıyor. Böylece talimatı bir yerde düzeltmek ikisi için de yeter.

// Yapay zekânın JSON cevabını fişe çevirir (açıklaması yukarıda, receiptFromReply'da).
internal fun scannedReceiptFrom(text: String): ScannedReceipt {
    val receipt = parseReceiptJson(text) ?: throw ReceiptScanException.Unreadable()
    val reason = receipt.unreadableReason
    if (reason != null && receipt.storeName == null && receipt.amountInKurus == null) {
        throw ReceiptScanException.Unreadable(reason)
    }
    return receipt
}

// Fiş okuma talimatı (açıklaması yukarıda, buildInstruction'da). locale: uncertaintyNote'un yazılacağı dil.
internal fun buildReceiptInstruction(locale: Locale): String {
    val noteLanguage = locale.getDisplayLanguage(Locale.ENGLISH)
    val categories = Category.entries.joinToString(", ") { it.name }
    return "Bu bir market/alışveriş fişi fotoğrafı. Şu bilgileri oku: " +
        "storeName (mağaza adı), total (toplam tutar), date (tarih), category (kategori). " +
        "Toplam tutarı sadece rakam olarak yaz, ondalık ayırıcı nokta olsun, binlik ayırıcı ve para birimi simgesi olmasın " +
        "(örnek: \"1250.90\"). " +
        "Tarihi YYYY-MM-DD biçiminde yaz. " +
        "Bugünün tarihi: ${LocalDate.now()}. İki haneli yılları buna göre tamamla. " +
        "Okuyamadığın her alan için null ver. " +
        "Fişi hiç okuyamıyorsan alanları null bırak ve unreadableReason alanına ana nedeni yaz: " +
        "DARK (fotoğraf çok karanlık), BLURRY (bulanık), CROPPED (fişin bir kısmı görünmüyor) ya da " +
        "NOT_A_RECEIPT (fotoğrafta fiş yok). Fiş okunduysa unreadableReason null olsun. " +
        "Bir alanı tahmin ettiysen ya da fişteki yazı net değilse, o alanın adını (storeName, total, date, category) " +
        "uncertainFields listesine yaz; emin olduğun alanları yazma. " +
        "uncertainFields boş değilse uncertaintyNote alanına nedeni tek kısa cümleyle yaz; cümlenin dili: $noteLanguage " +
        "(örnek, Türkçe için: \"Fişteki tarih bulanık, ayı tahmin ettim.\"); liste boşsa uncertaintyNote null olsun. " +
        "Kategoriyi şu listeden seç: $categories."
}
