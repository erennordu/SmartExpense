/*
 * SpendingAnswer.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Bir SpendingQuery'nin cevabını harcama listesinden hesaplar:
 *     SpendingAnswer -> cevabın türleri (Total, Compare, TopCategory, TopExpense, Unsupported)
 *     answerQuery    -> sorguyu ve harcamaları alır, cevabı üretir
 *
 * Ne işe yarar:
 *   "Bu ay markete ne kadar harcadım?" cevabındaki sayıyı Claude değil bu dosya hesaplar; böylece
 *   para Long kuruş olarak, yuvarlama hatası olmadan ve veritabanındaki gerçek verilerle bulunur.
 *   Ekran sadece bu paketi okuyup cümleye çevirir. Düz bir fonksiyon olduğu için telefon olmadan test edilir.
 *
 * Kullandığı dosyalar:
 *   - data/ask/SpendingQuery.kt -> sorunun filtreleri
 *   - data/model/Expense.kt     -> hesaplanan her eleman bir harcama
 *   - data/model/Category.kt    -> en çok harcanan kategori; eşit tutarda enum sırası belirleyici
 *   - java.util.Locale          -> mağaza adı karşılaştırmasında Türkçe büyük/küçük harf kuralı
 *
 * Bu dosyayı kullananlar:
 *   - ui/ask/AskViewModel.kt -> answerQuery ile cevabı hesaplatır
 *   - ui/ask/ChatMessage.kt  -> Answer balonu SpendingAnswer taşır
 *   - ui/ask/AnswerText.kt   -> cevabı cümleye çevirir
 *   - test/.../data/ask/SpendingAnswerTest.kt -> birim testleri
 */
package com.eren.smartexpense.data.ask

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import java.time.LocalDate
import java.util.Locale

/**
 * Cevap türleri. sealed interface: olası türler (aşağıdaki alt tipler) bu dosyada kapalı bir listedir;
 * Kotlin "when" ile hepsini işlediğimizi derleyici denetleyebilir, unutulan tür derleme hatası verir.
 */
sealed interface SpendingAnswer {
    data class Total(val query: SpendingQuery, val amountInKurus: Long, val count: Int) : SpendingAnswer

    data class Compare(
        val query: SpendingQuery,
        val amountInKurus: Long,
        val count: Int,
        val compareAmountInKurus: Long,
        val compareCount: Int,
    ) : SpendingAnswer {
        // Artı: ilk dönemde fazla harcandı, eksi: az harcandı. Her okunduğunda hesaplanır.
        val differenceInKurus: Long get() = amountInKurus - compareAmountInKurus
    }

    // category null = filtreye uyan hiç harcama yok.
    data class TopCategory(val query: SpendingQuery, val category: Category?, val amountInKurus: Long) : SpendingAnswer

    // expense null = filtreye uyan hiç harcama yok.
    data class TopExpense(val query: SpendingQuery, val expense: Expense?) : SpendingAnswer

    // data object: bilgi taşımayan, tek örneği olan tür.
    data object Unsupported : SpendingAnswer
}

/** Sorguyu harcama listesine uygular ve cevabı hesaplar. */
fun answerQuery(query: SpendingQuery, expenses: List<Expense>): SpendingAnswer {
    // when: bir değere göre dallanır; enum'un her değeri için bir dal yazdığımızdan else gerekmez.
    return when (query.type) {
        QueryType.TOTAL -> {
            val matched = expenses.filter { matches(it, query.category, query.store, query.from, query.to) }
            SpendingAnswer.Total(query, matched.sumOf { it.amountInKurus }, matched.size)
        }

        QueryType.COMPARE -> {
            val current = expenses.filter { matches(it, query.category, query.store, query.from, query.to) }
            val previous = expenses.filter {
                matches(it, query.category, query.store, query.compareFrom, query.compareTo)
            }
            SpendingAnswer.Compare(
                query,
                current.sumOf { it.amountInKurus }, current.size,
                previous.sumOf { it.amountInKurus }, previous.size,
            )
        }

        QueryType.TOP_CATEGORY -> {
            // Kategori filtresi bu türde anlamsız (hepsini karşılaştırıyoruz), o yüzden null veriyoruz.
            val matched = expenses.filter { matches(it, null, query.store, query.from, query.to) }
            // groupBy: aynı kategorideki harcamaları gruplar; sonra her grubun tutarlarını toplarız.
            val totals = matched.groupBy { it.category }.mapValues { (_, list) -> list.sumOf { it.amountInKurus } }
            // Eşitlikte Category enum sırası kazansın: önce tutara (azalan), sonra sıraya (artan) göre sırala.
            val top = totals.entries.sortedWith(
                compareByDescending<Map.Entry<Category, Long>> { it.value }.thenBy { it.key.ordinal }
            ).firstOrNull()
            SpendingAnswer.TopCategory(query, top?.key, top?.value ?: 0L)
        }

        QueryType.TOP_EXPENSE -> {
            val matched = expenses.filter { matches(it, query.category, query.store, query.from, query.to) }
            // Önce tutar, eşitse en yeni tarih, o da eşitse en büyük id. maxWithOrNull: liste boşsa null.
            val top = matched.maxWithOrNull(
                compareBy<Expense> { it.amountInKurus }.thenBy { it.date }.thenBy { it.id }
            )
            SpendingAnswer.TopExpense(query, top)
        }

        QueryType.UNSUPPORTED -> SpendingAnswer.Unsupported
    }
}

// Türkçe kuralı: "İ" küçülünce "i" olur. Locale'siz lowercase() cihazın diline bağlı kalırdı.
private val turkish: Locale = Locale.forLanguageTag("tr")

// Arama için yazıyı eşitler. Türkçede iki ayrı I var: noktalı İ/i ve noktasız I/ı. Türkçe kuralıyla
// "MIGROS" -> "mıgros" (noktasız ı) olur ve kullanıcının yazdığı "migros" ile eşleşmezdi; fişlerde de
// sorularda da insanlar bu harfleri karıştırır. Bu yüzden küçülttükten sonra 'ı' harfini 'i' yaparız:
// "MIGROS", "MİGROS", "Migros", "migros" hepsi "migros" olur.
private fun normalizeForSearch(text: String): String =
    text.lowercase(turkish).replace('ı', 'i')

// Harcama tüm filtrelere uyuyor mu? null filtre "uygulama" demektir.
// from..to iki ucu da dahil: from <= date <= to.
private fun matches(
    expense: Expense,
    category: Category?,
    store: String?,
    from: LocalDate?,
    to: LocalDate?,
): Boolean {
    if (category != null && expense.category != category) return false
    if (store != null && !normalizeForSearch(expense.storeName).contains(normalizeForSearch(store))) return false
    if (from != null && expense.date < from) return false
    if (to != null && expense.date > to) return false
    return true
}
