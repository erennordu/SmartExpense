/*
 * ReceiptParser.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Claude'un fiş cevabını (JSON yazısı) çözer ve ScannedReceipt paketine çevirir:
 *     {"storeName":"Migros","total":"245.90","date":"2026-12-03","category":"GROCERY"}
 *       -> ScannedReceipt("Migros", 24590, 2026-12-03, Category.GROCERY)
 *   Güven alanlarını da okur: "uncertainFields":["date"] -> {ReceiptField.DATE}, "uncertaintyNote" -> kısa neden.
 *   Fiş okunamadıysa "unreadableReason":"DARK" gibi ana nedeni de okur; bilinmeyen değer null olur.
 *   Bilinmeyen bir alan adı ya da alanın hiç olmaması çökertmez: küme boş kalır.
 *
 * Ne işe yarar:
 *   JSON sadece bir yazıdır; Kotlin onu kendiliğinden nesne olarak tanımaz. Bu dosya yazıyı parçalarına
 *   ayırır (buna "parse etmek" denir) ve her parçayı doğru tipe çevirir. Claude bir alanı bulamadıysa
 *   ya da garip yazdıysa o alan null olur; uygulama çökmez, kullanıcı formda kendisi tamamlar.
 *
 * Kullandığı dosyalar:
 *   - data/receipt/ScannedReceipt.kt -> sonucun konduğu paket
 *   - data/model/Category.kt         -> kategori listesi
 *   - ui/util/Formatters.kt          -> parseAmountToKurus: "245.90" -> 24590 (formdaki tutar kuralının aynısı)
 *   - Jackson kütüphanesi (Claude kütüphanesiyle birlikte geldi) -> JSON yazısını okumak için
 *
 * Bu dosyayı kullananlar:
 *   - test/.../data/receipt/ReceiptParserTest.kt -> birim testleri
 *   - data/receipt/ClaudeReceiptScanner.kt -> Claude'un cevabını bu fonksiyona verir
 */
package com.eren.smartexpense.data.receipt

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.ui.util.parseAmountToKurus
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import java.time.LocalDate

// ObjectMapper: Jackson'ın JSON okuyan/yazan ana sınıfı. Bir kez oluşturup hep aynısını kullanıyoruz
// (her çağrıda yenisini oluşturmak gereksiz yere yavaş olurdu).
private val objectMapper = ObjectMapper()

// Bundan daha eski (gün) fiş tarihleri kullanıcıya kontrol ettirilir.
private const val OLD_RECEIPT_DAYS = 60L

// JSON'daki alan adı -> ReceiptField. Şemadaki enum listesiyle (ClaudeReceiptScanner) aynı dört ad.
private val fieldsByJsonName = mapOf(
    "storeName" to ReceiptField.STORE,
    "total" to ReceiptField.TOTAL,
    "date" to ReceiptField.DATE,
    "category" to ReceiptField.CATEGORY,
)

/**
 * Claude'un JSON cevabını ScannedReceipt'e çevirir. Yazı bir JSON nesnesi değilse null döner.
 * today: "bugün" (varsayılan gerçek bugün). Tarih sınırını kontrol etmek için; testte sabit bir gün verebilelim diye parametre.
 */
fun parseReceiptJson(json: String, today: LocalDate = LocalDate.now()): ScannedReceipt? {
    // 1) Yazıyı oku. readTree, JSON'u bir "ağaca" çevirir: ağaçtaki her dal bir alan ("storeName" gibi).
    //    runCatching { }: içindeki kod hata fırlatırsa (yazı JSON değilse) çökmek yerine hatayı yakalar.
    //    getOrNull(): hata olduysa null ver. ?: return null -> null geldiyse fonksiyondan hemen çık.
    val tree = runCatching { objectMapper.readTree(json) }.getOrNull() ?: return null

    // JSON geçerli ama { } paketi değilse (ör. sadece "123" ya da bir liste) de fiş sayılmaz.
    if (!tree.isObject) return null

    // 2) Alanları tek tek çek ve temizle. textField aşağıda: yazı yoksa ya da boşsa null verir.
    val storeName = tree.textField("storeName")

    // 3) Her alanı kendi tipine çevir.
    // Tutar: "₺" ve "TL" işaretlerini, boşlukları at; kalanı formdaki tutar kuralıyla kuruşa çevir.
    // ?.let { }: değer null değilse süslü parantezin içini çalıştır, null ise null bırak.
    // Böylece "1.250,00" (Türkçe) de "1250.00" da doğru okunur; "abc" ya da "0" null olur.
    val amountInKurus = tree.textField("total")?.let { total ->
        parseAmountToKurus(total.replace("₺", "").replace("TL", "").replace(" ", ""))
    }

    // Tarih: "2026-12-03" biçimini LocalDate'e çevir. Biçim yanlışsa (ör. "03.12.2026")
    // LocalDate.parse hata fırlatır; runCatching onu yakalar ve tarih null olur.
    // filter: sadece makul tarihleri tut: 2000-01-01 ile yarın arası. "0026-12-03" gibi yanlış okunmuş
    // yıllar LocalDate'e uyar ama takvim penceresini çökertirdi; gelecekteki tarih de fiş olamaz
    // (yarına kadar izin: saat dilimi farkı yüzünden). Dışında kalırsa null; kullanıcı formda kendisi seçer.
    val earliest = LocalDate.of(2000, 1, 1)
    val latest = today.plusDays(1)
    val date = tree.textField("date")
        ?.let { text -> runCatching { LocalDate.parse(text) }.getOrNull() }
        ?.takeIf { it >= earliest && it <= latest }

    // Kategori: Claude'dan Category'deki adlardan biri gelmeli ("GROCERY", "FOOD"...).
    // entries: enum'daki bütün değerlerin listesi. find: adı eşleşen ilkini bulur, yoksa null.
    // Listemizde olmayan bir ad gelirse (ör. "PETS") çökmek yerine "Diğer" (OTHER) kullan.
    // Hiç kategori yoksa (null) null kalır; form o zaman kendi varsayılanını kullanır.
    val category = tree.textField("category")?.let { name ->
        Category.entries.find { it.name == name } ?: Category.OTHER
    }

    // Güven: Claude emin olmadığı alanların JSON adlarını bir listeye yazar (["date"] gibi).
    // Önce adı ReceiptField'a çeviren bir tablo kuruyoruz; JSON adı (storeName) enum adından (STORE) farklı.
    // Listede olmayan/yazı olmayan değerler mapNotNull ile atlanır; alan hiç yoksa get null verir -> boş küme.
    val uncertainFields = (tree.get("uncertainFields")?.takeIf { it.isArray } ?: emptyList<JsonNode>())
        .mapNotNull { node -> if (node.isTextual) fieldsByJsonName[node.asText()] else null }
        .toSet()

    // Fişler genelde yakın günlerde okutulur. Tarih çok eskiyse yıl ya da ay yanlış okunmuş olabilir; tarihi silmiyoruz
    // (gerçekten eski bir fiş de olabilir), yalnızca kullanıcıya "Kontrol et" dedirtiyoruz.
    val dateLooksOld = date != null && date < today.minusDays(OLD_RECEIPT_DAYS)
    val fieldsToCheck = if (dateLooksOld) uncertainFields + ReceiptField.DATE else uncertainFields
    val uncertaintyNote = tree.textField("uncertaintyNote")

    // Okunamama nedeni: JSON'daki yazıyı UnreadableReason'a çevir. find: adı eşleşen ilk sabit; bilinmeyen
    // bir ad (ör. "WET") ya da null/yok ise null kalır, çökmez.
    val unreadableReason = tree.textField("unreadableReason")?.let { name ->
        UnreadableReason.entries.find { it.name == name }
    }

    // 4) Hepsini pakete koy.
    return ScannedReceipt(storeName, amountInKurus, date, category, fieldsToCheck, uncertaintyNote, unreadableReason, dateLooksOld)
}

// Uzantı fonksiyonu (extension function): JsonNode sınıfına dışarıdan yeni bir fonksiyon ekler.
// Sanki Jackson'ın kendi fonksiyonuymuş gibi tree.textField("...") diye çağırabiliyoruz.
// Alan hiç yoksa, null ise ya da yazı değilse -> null. Yazıysa baştaki/sondaki boşlukları atar;
// geriye bir şey kalmadıysa ("   ") -> null.
private fun JsonNode.textField(name: String): String? {
    val node = get(name) ?: return null           // alan hiç yoksa
    if (!node.isTextual) return null               // null ya da sayı gibi yazı olmayan bir değerse
    return node.asText().trim().ifBlank { null }   // ifBlank: yazı boşsa süslü parantezdekini ver
}
