/*
 * ReceiptParserTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   data/receipt/ReceiptParser.kt içindeki parseReceiptJson fonksiyonunu dener: Claude'dan gelebilecek
 *   farklı JSON cevaplarını verip doğru ScannedReceipt paketinin çıktığını kontrol eder.
 *
 * Ne işe yarar:
 *   Claude'a gerçek bir istek atmadan (API anahtarı ve internet olmadan) cevabı çözen kodun doğru
 *   çalıştığını birkaç saniyede gösterir. Claude bazen beklemediğimiz şekilde yazabilir
 *   ("1.250,00", "₺45,90", boş mağaza adı); bu testler o durumlarda uygulamanın çökmediğini kanıtlar.
 *
 * Kullandığı dosyalar:
 *   - main/.../data/receipt/ReceiptParser.kt   -> test edilen parseReceiptJson (aynı paket, import gerekmiyor)
 *   - main/.../data/receipt/ScannedReceipt.kt  -> beklenen sonuç paketi
 *   - main/.../data/model/Category.kt          -> kategoriler
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor. Sadece ./gradlew test (ya da yeşil ▶) çalıştırıyor.
 */
package com.eren.smartexpense.data.receipt

import com.eren.smartexpense.data.model.Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ReceiptParserTest {

    // Üç tırnak ("""...""") ham yazı (raw string): içindeki çift tırnaklar için \" yazmak gerekmiyor.
    // JSON'da her şey çift tırnaklı olduğu için okunması çok daha kolay.

    @Test
    fun `tam fiş okunur`() {
        // Her alan dolu: hepsi doğru tipe çevrilmeli ("245.90" -> 24590 kuruş, "2026-12-03" -> tarih).
        assertEquals(
            ScannedReceipt("Migros", 24_590L, LocalDate.of(2026, 12, 3), Category.GROCERY),
            parseReceiptJson("""{"storeName":"Migros","total":"245.90","date":"2026-12-03","category":"GROCERY"}""", fixedToday),
        )
    }

    @Test
    fun `okunamayan tarih null kalır`() {
        // Eren'in örneği: tarih okunamamış (null), diğerleri dolu.
        assertEquals(
            ScannedReceipt("A101", 8_950L, null, Category.GROCERY),
            parseReceiptJson("""{"storeName":"A101","total":"89.50","date":null,"category":"GROCERY"}"""),
        )
    }

    @Test
    fun `null alanlar null kalır`() {
        assertEquals(
            ScannedReceipt(null, null, null, null),
            parseReceiptJson("""{"storeName":null,"total":null,"date":null,"category":null}"""),
        )
    }

    @Test
    fun `bozuk değerler null olur, bilinmeyen kategori OTHER olur`() {
        // Boşluktan ibaret mağaza adı, harf olan tutar, yanlış biçimli tarih -> null.
        // Listemizde olmayan kategori ("PETS") -> çökmek yerine "Diğer".
        assertEquals(
            ScannedReceipt(null, null, null, Category.OTHER),
            parseReceiptJson("""{"storeName":"   ","total":"abc","date":"03.12.2026","category":"PETS"}"""),
        )
    }

    @Test
    fun `Türkçe yazılmış toplam da okunur`() {
        // Claude'a "nokta ile yaz" diyeceğiz ama yine de Türkçe biçimde yazabilir.
        // ?. : sonuç null ise hata vermeden null ver (paket yoksa amountInKurus'a bakma).
        assertEquals(125_000L, parseReceiptJson("""{"total":"1.250,00"}""")?.amountInKurus)
        assertEquals(4_590L, parseReceiptJson("""{"total":"₺45,90"}""")?.amountInKurus)
        assertNull(parseReceiptJson("""{"total":"0"}""")?.amountInKurus) // ₺0'lık harcama olmaz
    }

    @Test
    fun `mağaza adının boşlukları atılır`() {
        assertEquals("A101", parseReceiptJson("""{"storeName":"  A101 "}""")?.storeName)
    }

    @Test
    fun `JSON olmayan cevap null döner`() {
        // Claude düz yazı gönderirse: paket yok (null). Uygulama "fiş okunamadı" diyecek.
        assertNull(parseReceiptJson("Merhaba, fişi okuyamadım"))
    }

    // Sabit "bugün": testler gerçek tarihe bağlı olmasın.
    private val fixedToday = LocalDate.of(2026, 12, 4)

    @Test
    fun `çok eski yıl null olur`() {
        // "0026-12-03": LocalDate kabul eder ama takvim penceresini çökertir; makul aralık dışı.
        assertNull(parseReceiptJson("""{"date":"0026-12-03"}""", fixedToday)?.date)
    }

    @Test
    fun `bir yıl sonrası null olur`() {
        assertNull(parseReceiptJson("""{"date":"2027-12-04"}""", fixedToday)?.date)
    }

    @Test
    fun `bugün ve yarın kabul edilir`() {
        assertEquals(fixedToday, parseReceiptJson("""{"date":"2026-12-04"}""", fixedToday)?.date)
        assertEquals(fixedToday.plusDays(1), parseReceiptJson("""{"date":"2026-12-05"}""", fixedToday)?.date)
        assertNull(parseReceiptJson("""{"date":"2026-12-06"}""", fixedToday)?.date)
    }

    // --- Eski tarih: yapay zekâ "eminim" dese bile kod uyarır (yıl yanlış okunmuş olabilir) ---

    @Test
    fun `bir yıl eski tarih kontrol ettirilir ama silinmez`() {
        val receipt = parseReceiptJson("""{"date":"2025-12-03","uncertainFields":[]}""", fixedToday)!!
        assertEquals(LocalDate.of(2025, 12, 3), receipt.date)
        assertEquals(setOf(ReceiptField.DATE), receipt.uncertainFields)
        assertEquals(true, receipt.dateLooksOld)
    }

    // Sınır: 60 gün önce normal, 61 gün önce şüpheli.
    @Test
    fun `60 güne kadar uyarı yok`() {
        val recent = parseReceiptJson("""{"date":"${fixedToday.minusDays(60)}"}""", fixedToday)!!
        assertEquals(emptySet<ReceiptField>(), recent.uncertainFields)
        assertEquals(false, recent.dateLooksOld)
        assertEquals(true, parseReceiptJson("""{"date":"${fixedToday.minusDays(61)}"}""", fixedToday)!!.dateLooksOld)
    }

    // --- Güven (confidence) alanları: Claude emin olmadığı alanları uncertainFields içinde bildirir ---

    @Test
    fun `uncertainFields içindeki date DATE olur`() {
        assertEquals(
            setOf(ReceiptField.DATE),
            parseReceiptJson("""{"storeName":"Migros","uncertainFields":["date"]}""")?.uncertainFields,
        )
    }

    @Test
    fun `dört alanın hepsi tanınır`() {
        assertEquals(
            setOf(ReceiptField.STORE, ReceiptField.TOTAL, ReceiptField.DATE, ReceiptField.CATEGORY),
            parseReceiptJson("""{"uncertainFields":["storeName","total","date","category"]}""")?.uncertainFields,
        )
    }

    @Test
    fun `bilinmeyen değer yok sayılır`() {
        // "price" bizde yok: çökmek yerine atlanır; geçerli olan ("total") kalır.
        assertEquals(
            setOf(ReceiptField.TOTAL),
            parseReceiptJson("""{"uncertainFields":["price","total",5,null]}""")?.uncertainFields,
        )
    }

    @Test
    fun `uncertainFields yoksa küme boş`() {
        assertEquals(emptySet<ReceiptField>(), parseReceiptJson("""{"storeName":"Migros"}""")?.uncertainFields)
    }

    @Test
    fun `uncertainFields liste değilse küme boş`() {
        assertEquals(emptySet<ReceiptField>(), parseReceiptJson("""{"uncertainFields":"date"}""")?.uncertainFields)
    }

    @Test
    fun `uncertaintyNote okunur ve boşlukları atılır`() {
        assertEquals(
            "Fişteki tarih bulanık",
            parseReceiptJson("""{"uncertaintyNote":"  Fişteki tarih bulanık "}""")?.uncertaintyNote,
        )
    }

    @Test
    fun `uncertaintyNote null ya da boşsa null`() {
        assertNull(parseReceiptJson("""{"uncertaintyNote":null}""")?.uncertaintyNote)
        assertNull(parseReceiptJson("""{"uncertaintyNote":"  "}""")?.uncertaintyNote)
        assertNull(parseReceiptJson("""{"storeName":"A"}""")?.uncertaintyNote)
    }

    // --- Okunamama nedeni ---

    @Test
    fun `unreadableReason her değeri okur`() {
        mapOf(
            "DARK" to UnreadableReason.DARK,
            "BLURRY" to UnreadableReason.BLURRY,
            "CROPPED" to UnreadableReason.CROPPED,
            "NOT_A_RECEIPT" to UnreadableReason.NOT_A_RECEIPT,
        ).forEach { (name, reason) ->
            assertEquals(reason, parseReceiptJson("""{"unreadableReason":"$name"}""")?.unreadableReason)
        }
    }

    @Test
    fun `unreadableReason bilinmeyen, null ya da yoksa null`() {
        assertNull(parseReceiptJson("""{"unreadableReason":"WET"}""")?.unreadableReason)
        assertNull(parseReceiptJson("""{"unreadableReason":null}""")?.unreadableReason)
        assertNull(parseReceiptJson("""{"storeName":"A"}""")?.unreadableReason)
    }
}
