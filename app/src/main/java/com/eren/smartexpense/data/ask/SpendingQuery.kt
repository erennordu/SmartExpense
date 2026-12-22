/*
 * SpendingQuery.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Kullanıcının yazdığı tutar sorusunun "makine anlayacağı" halini tarif eder:
 *     QueryType     -> sorunun türü (toplam mı, karşılaştırma mı, en çok harcanan kategori mi...)
 *     SpendingQuery -> türün yanında filtreler: kategori, mağaza, tarih aralığı, karşılaştırma aralığı
 *
 * Ne işe yarar:
 *   "Bu ay markete ne kadar harcadım?" gibi bir cümle Kotlin için sadece yazıdır. Claude cümleyi
 *   JSON'a çevirir, SpendingQueryParser.kt o JSON'u bu kalıba koyar, SpendingAnswer.kt de kalıbın
 *   içindeki filtrelere göre harcamalardan cevabı hesaplar. Boş (null) bir filtre "bu filtreyi uygulama"
 *   demektir. Para hesabını Claude değil biz yaparız.
 *
 * Kullandığı dosyalar:
 *   - data/model/Category.kt -> kategori filtresinin tipi
 *   - java.time.LocalDate    -> tarih tipi (Java'nın hazır sınıfı)
 *
 * Bu dosyayı kullananlar:
 *   - data/ask/SpendingQueryParser.kt -> JSON'dan bu kalıbı üretir
 *   - data/ask/SpendingAnswer.kt      -> bu kalıba göre cevabı hesaplar
 *   - data/ask/QuestionParser.kt      -> parse'ın döndürdüğü paket
 *   - data/ask/ClaudeQuestionParser.kt -> şemayı ve talimattaki tür listesini QueryType'tan kurar
 *   - ui/ask/AnswerText.kt            -> cevap cümlesinde dönem, kategori ve mağaza filtrelerini okur
 *   - test/.../data/ask/ klasörü      -> birim testleri
 */
package com.eren.smartexpense.data.ask

import com.eren.smartexpense.data.model.Category
import java.io.Serializable
import java.time.LocalDate

/**
 * Sorunun türü. enum class: değerleri önceden belli, sabit bir liste (Category gibi).
 */
enum class QueryType {
    TOTAL,          // belirli filtreyle toplam harcama
    COMPARE,        // iki dönemin toplamını karşılaştır
    TOP_CATEGORY,   // en çok harcanan kategori
    TOP_EXPENSE,    // en pahalı tek harcama
    UNSUPPORTED,    // anlaşılmayan ya da desteklenmeyen soru
    ADD_EXPENSE,    // soru değil, KAYIT isteği: "dün Migros'a 250 TL ekle" (cevap yerine öneri kartı çıkar)
    ADD_INSTALLMENT,  // taksitli alışveriş kaydı: "2000 liralık 5 taksitli mobilya aldım"
    ADD_SUBSCRIPTION, // abonelik kaydı: "Netflix aboneliğim var, ayda 229 TL, ayın 5'i"
}

/**
 * Bir sorunun filtreleri. Varsayılan değeri "= null" olan alanlar yazılmazsa null olur;
 * null = "bu filtreyi uygulama" (ör. from ve to null ise bütün zamanlar).
 * data class: eşitlik ve toString kendiliğinden gelir; testte iki sorguyu == ile karşılaştırabiliriz.
 * from/to ve compareFrom/compareTo aralıkları iki ucu da DAHİL sayılır (inclusive).
 */
data class SpendingQuery(
    val type: QueryType,
    val category: Category? = null,
    val store: String? = null,
    val from: LocalDate? = null,
    val to: LocalDate? = null,
    val compareFrom: LocalDate? = null,
    val compareTo: LocalDate? = null,
    // Yalnızca ADD_EXPENSE'te kullanılır; diğer türlerde hep varsayılan (boş) kalır.
    // amountInKurus: eklenecek harcamanın tutarı, kuruş cinsinden (250 TL = 25000). Yoksa ya da geçersizse null.
    val amountInKurus: Long? = null,
    // note: isteğe bağlı kısa not ("doğum günü hediyesi" gibi).
    val note: String? = null,
    // needsClarification: Claude "tutar ya da mağaza yok, kullanıcıya sormak lazım" derse true.
    val needsClarification: Boolean = false,
    // Yalnızca ADD_INSTALLMENT'ta: taksit sayısı (5 taksit = 5).
    val installments: Int? = null,
    // Yalnızca ADD_INSTALLMENT'ta: true ise amountInKurus toplam fiyat değil, AYLIK taksittir ("ayda 400 TL, 5 taksit").
    // Çarpmayı yapay zekâ değil kod yapar.
    val amountIsMonthly: Boolean = false,
    // ADD_INSTALLMENT ve ADD_SUBSCRIPTION'da: ödeme günü (1..31). Söylenmediyse null.
    val dayOfMonth: Int? = null,
) : Serializable // bayta çevrilebilir: sohbet saklanırken gerekir (ui/ask/ChatSaver.kt)
