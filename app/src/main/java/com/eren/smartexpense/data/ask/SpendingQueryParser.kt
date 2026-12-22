/*
 * SpendingQueryParser.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Claude'un soru cevabını (JSON yazısı) çözer ve SpendingQuery paketine çevirir:
 *     {"type":"TOTAL","category":"GROCERY","from":"2026-12-01","to":"2026-12-31"}
 *       -> SpendingQuery(TOTAL, GROCERY, from = 2026-12-01, to = 2026-12-31)
 *
 * Ne işe yarar:
 *   Claude'un cevabına güvenemeyiz: bozuk JSON, bilinmeyen kategori ya da saçma tarih yollayabilir.
 *   Bu dosya her alanı kontrol eder; geçersiz filtreyi null yapar (uygulama çökmez), tür hiç
 *   anlaşılamıyorsa bütün sorgu için null döner.
 *
 * Kullandığı dosyalar:
 *   - data/ask/SpendingQuery.kt -> sonucun konduğu paket
 *   - data/model/Category.kt    -> kategori adlarını tanımak için
 *   - Jackson kütüphanesi       -> JSON yazısını okumak için (ReceiptParser.kt ile aynı yöntem)
 *
 * Bu dosyayı kullananlar:
 *   - data/ask/ClaudeQuestionParser.kt -> Claude'un cevap metnini bununla SpendingQuery'ye çevirir
 *   - data/grok/GrokQuestionParser.kt  -> Grok'un cevap metnini bununla SpendingQuery'ye çevirir
 *   - data/ask/PaymentDraft.kt         -> MAX_AMOUNT_IN_KURUS: kabul edilen en büyük tutar
 *   - test/.../data/ask/SpendingQueryParserTest.kt -> birim testleri
 */
package com.eren.smartexpense.data.ask

import com.eren.smartexpense.data.model.Category
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import java.time.LocalDate

// ObjectMapper: Jackson'ın JSON okuyan ana sınıfı; bir kez oluşturup hep aynısını kullanıyoruz.
private val objectMapper = ObjectMapper()

// Makul tarih penceresi: bunun dışındaki tarihler (ör. yanlış okunmuş "0026-01-01") atılır.
private val earliestDate = LocalDate.of(2000, 1, 1)
private val latestDate = LocalDate.of(2100, 12, 31)

/**
 * JSON cevabını SpendingQuery'ye çevirir. Yazı JSON nesnesi değilse ya da "type" bilinmiyorsa null döner.
 */
fun parseSpendingQueryJson(json: String): SpendingQuery? {
    // readTree: JSON'u bir "ağaca" çevirir (her dal bir alan). runCatching: JSON bozuksa hatayı yakalar,
    // getOrNull(): hata olduysa null verir; ?: return null -> null geldiyse fonksiyondan hemen çık.
    val tree = runCatching { objectMapper.readTree(json) }.getOrNull() ?: return null
    if (!tree.isObject) return null

    // Tür: enum adıyla eşleştir. entries enum'daki bütün değerlerin listesi; find adı eşleşen ilkini
    // bulur, yoksa null. Bilinmeyen tür -> soru anlaşılmadı -> bütün sorgu null.
    val type = tree.textField("type")?.let { name -> QueryType.entries.find { it.name == name } }
        ?: return null

    // Bilinmeyen kategori null olur (OTHER değil): kullanıcı "Diğer" demedi, filtre hiç uygulanmamalı.
    val category = tree.textField("category")?.let { name -> Category.entries.find { it.name == name } }

    // ADD_EXPENSE'te harcamanın TEK bir günü vardır: ham from alınır, to yok sayılır. orderedRange'e sokarsak
    // from > to gelince yer değiştirir ve harcama yanlış güne düşerdi. Diğer türlerde aralık sıralanır.
    // Taksit ve abonelikte tarih yerine ödeme günü (dayOfMonth) vardır: gelen from ve to yok sayılır.
    val (from, to) = when (type) {
        QueryType.ADD_EXPENSE -> Pair(tree.dateField("from"), null)
        QueryType.ADD_INSTALLMENT, QueryType.ADD_SUBSCRIPTION -> Pair(null, null)
        else -> orderedRange(tree.dateField("from"), tree.dateField("to"))
    }
    val (compareFrom, compareTo) = orderedRange(tree.dateField("compareFrom"), tree.dateField("compareTo"))

    // COMPARE'in karşılaştıracağı bir dönem yoksa "bütün zamanlarla" kıyaslamak anlamsız olurdu;
    // soru anlaşılmadı sayılır (null).
    if (type == QueryType.COMPARE && compareFrom == null && compareTo == null) return null

    return SpendingQuery(
        type = type,
        category = category,
        store = tree.textField("store"),
        from = from,
        to = to,
        compareFrom = compareFrom,
        compareTo = compareTo,
        // Üst sınırın üstündeki tutar okunamamış sayılır (null): kart çıkmaz, kullanıcıya sorulur.
        amountInKurus = tree.positiveIntegerField("amountInKurus")?.takeIf { it <= MAX_AMOUNT_IN_KURUS },
        // Not en fazla 200 karakter: aşırı uzun bir metin karta ve veritabanına girmesin.
        note = tree.textField("note")?.take(MAX_NOTE_LENGTH),
        needsClarification = tree.trueField("needsClarification"),
        // Aralık dışındaki sayı (1 taksit, ayın 45'i) null olur. toInt: aralık kontrolünden sonra güvenli, sayı küçük.
        installments = tree.positiveIntegerField("installments")?.takeIf { it in 2L..999L }?.toInt(),
        amountIsMonthly = tree.trueField("amountIsMonthly"),
        dayOfMonth = tree.positiveIntegerField("dayOfMonth")?.takeIf { it in 1L..31L }?.toInt(),
    )
}

// Eklenecek bir kaydın kabul edilen en büyük tutarı: 100.000.000 kuruş = 1.000.000 TL. Daha büyüğü okunamamıştır.
// internal: PaymentDraft.kt de aynı sınırı kullanıyor (aylık taksit x sayı bunu aşmasın diye).
internal const val MAX_AMOUNT_IN_KURUS = 100_000_000L

// Notun en uzun hali (karakter).
private const val MAX_NOTE_LENGTH = 200

// Tam sayı ve 0'dan büyük değilse null: "250.5" (ondalık), "250" (yazı), -500 ve 0 tutar sayılmaz.
// isIntegralNumber: JSON'daki sayı ondalıksız mı? canConvertToLong: Long'a SIĞIYOR mu? Sığmayan çok büyük bir
// sayıda asLong() sessizce "sarar" (taşan kısmı atar) ve küçük, geçerli görünen bir tutar üretirdi; o yüzden önce sorarız.
private fun JsonNode.positiveIntegerField(name: String): Long? =
    get(name)?.takeIf { it.isIntegralNumber && it.canConvertToLong() && it.asLong() > 0 }?.asLong()

// Yalnızca gerçek JSON true'su true sayılır; alan yoksa, null ise ya da "true" yazısıysa false.
private fun JsonNode.trueField(name: String): Boolean =
    get(name)?.takeIf { it.isBoolean }?.asBoolean() ?: false

// İki ucu da doluysa ve başlangıç bitişten sonraysa ikisinin yerini değiştirir. Biri null ise dokunmaz.
// Pair: iki değeri bir arada taşıyan küçük kalıp; çağıran "val (a, b) = ..." ile ikisini ayırır.
private fun orderedRange(from: LocalDate?, to: LocalDate?): Pair<LocalDate?, LocalDate?> =
    if (from != null && to != null && from > to) Pair(to, from) else Pair(from, to)

// Uzantı fonksiyonu (extension function): JsonNode'a dışarıdan yeni bir fonksiyon ekler.
// Alan yoksa, null ise ya da yazı değilse -> null. Boşlukları atar; geriye bir şey kalmadıysa -> null.
private fun JsonNode.textField(name: String): String? {
    val node = get(name) ?: return null
    if (!node.isTextual) return null
    return node.asText().trim().ifBlank { null }
}

// "2026-12-01" biçimindeki yazıyı LocalDate'e çevirir. Biçim yanlışsa LocalDate.parse hata fırlatır,
// runCatching yakalar -> null. takeIf: koşul sağlanmazsa null verir; yani 2000-01-01..2100-12-31 dışı null olur.
private fun JsonNode.dateField(name: String): LocalDate? =
    textField(name)
        ?.let { text -> runCatching { LocalDate.parse(text) }.getOrNull() }
        ?.takeIf { it >= earliestDate && it <= latestDate }
