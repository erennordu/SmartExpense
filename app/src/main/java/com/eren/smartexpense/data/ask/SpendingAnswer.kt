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
 *   Her cevap ayrıca "basis" (dayanak) taşır: sayının hesaplandığı harcamaların listesi, en yeni önce.
 *   Böylece ekran "Dayandığı harcamalar (N)" satırıyla cevabın hangi kayıtlardan çıktığını gösterebilir (kontrol edilebilirlik).
 *   Ekran sadece bu paketi okuyup cümleye çevirir. Düz bir fonksiyon olduğu için telefon olmadan test edilir.
 *
 * Kullandığı dosyalar:
 *   - data/ask/SpendingQuery.kt -> sorunun filtreleri
 *   - data/model/Expense.kt     -> hesaplanan her eleman bir harcama
 *   - data/model/Category.kt    -> en çok harcanan kategori; eşit tutarda enum sırası belirleyici
 *   - data/SearchText.kt        -> normalizeForSearch: mağaza adı karşılaştırmasında Türkçe büyük/küçük harf ve ı/i kuralı
 *
 * Bu dosyayı kullananlar:
 *   - ui/ask/AskViewModel.kt -> answerQuery ile cevabı hesaplatır
 *   - ui/ask/ChatMessage.kt  -> Answer balonu SpendingAnswer taşır
 *   - ui/ask/AnswerText.kt   -> cevabı cümleye çevirir
 *   - ui/ask/AskScreen.kt    -> basis'ten "Dayandığı harcamalar" satırını ve alt sayfayı çizer
 *   - test/.../data/ask/SpendingAnswerTest.kt -> birim testleri
 */
package com.eren.smartexpense.data.ask

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.normalizeForSearch
import java.io.Serializable
import java.time.LocalDate

/**
 * Cevap türleri. sealed interface: olası türler (aşağıdaki alt tipler) bu dosyada kapalı bir listedir;
 * Kotlin "when" ile hepsini işlediğimizi derleyici denetleyebilir, unutulan tür derleme hatası verir.
 */
sealed interface SpendingAnswer : Serializable { // bayta çevrilebilir: sohbet saklanırken gerekir (ui/ask/ChatSaver.kt)
    // Sayının hesaplandığı harcamalar, en yeni önce. Unsupported'da boş. Her tür bunu kendi kurucusunda alır
    // (override val): varsayılanı boş liste, böylece elle kurulan örneklerde (test) yazmak zorunda kalmayız.
    val basis: List<Expense>

    data class Total(
        val query: SpendingQuery,
        val amountInKurus: Long,
        val count: Int,
        override val basis: List<Expense> = emptyList(),
    ) : SpendingAnswer

    data class Compare(
        val query: SpendingQuery,
        val amountInKurus: Long,
        val count: Int,
        val compareAmountInKurus: Long,
        val compareCount: Int,
        override val basis: List<Expense> = emptyList(),
    ) : SpendingAnswer {
        // Artı: ilk dönemde fazla harcandı, eksi: az harcandı. Her okunduğunda hesaplanır.
        val differenceInKurus: Long get() = amountInKurus - compareAmountInKurus
    }

    // category null = filtreye uyan hiç harcama yok.
    data class TopCategory(
        val query: SpendingQuery,
        val category: Category?,
        val amountInKurus: Long,
        override val basis: List<Expense> = emptyList(),
    ) : SpendingAnswer

    // expense null = filtreye uyan hiç harcama yok.
    data class TopExpense(
        val query: SpendingQuery,
        val expense: Expense?,
        override val basis: List<Expense> = emptyList(),
    ) : SpendingAnswer

    // data object: bilgi taşımayan, tek örneği olan tür.
    data object Unsupported : SpendingAnswer {
        override val basis: List<Expense> = emptyList()
    }
}

// Dayanak listesi sırası: önce en yeni tarih, aynı günde en büyük id (en son eklenen) önce.
private val newestFirst = compareByDescending<Expense> { it.date }.thenByDescending { it.id }

/** Sorguyu harcama listesine uygular ve cevabı hesaplar. */
fun answerQuery(query: SpendingQuery, expenses: List<Expense>): SpendingAnswer {
    // when: bir değere göre dallanır; enum'un her değeri için bir dal yazdığımızdan else gerekmez.
    return when (query.type) {
        QueryType.TOTAL -> {
            val matched = expenses.filter { matches(it, query.category, query.store, query.from, query.to) }
            SpendingAnswer.Total(query, matched.sumOf { it.amountInKurus }, matched.size, matched.sortedWith(newestFirst))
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
                // İki dönem aralığı kesişirse aynı harcama iki kez listelenmesin: distinct.
                (current + previous).distinct().sortedWith(newestFirst),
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
            // basis: kazanan kategori değil, filtreye uyan HER harcama (kategoriler karşılaştırılırken hepsi hesaba girdi).
            SpendingAnswer.TopCategory(query, top?.key, top?.value ?: 0L, matched.sortedWith(newestFirst))
        }

        QueryType.TOP_EXPENSE -> {
            val matched = expenses.filter { matches(it, query.category, query.store, query.from, query.to) }
            // Önce tutar, eşitse en yeni tarih, o da eşitse en büyük id. maxWithOrNull: liste boşsa null.
            val top = matched.maxWithOrNull(
                compareBy<Expense> { it.amountInKurus }.thenBy { it.date }.thenBy { it.id }
            )
            SpendingAnswer.TopExpense(query, top, matched.sortedWith(newestFirst))
        }

        // ADD_ türleri hesap sorusu değil, kayıt isteğidir; AskViewModel onları bu fonksiyona hiç göndermez (karta çevirir).
        // when'in kapsayıcı olması için burada güvenli bir karşılık veriyoruz.
        QueryType.UNSUPPORTED, QueryType.ADD_EXPENSE, QueryType.ADD_INSTALLMENT, QueryType.ADD_SUBSCRIPTION ->
            SpendingAnswer.Unsupported
    }
}

// Harcama tüm filtrelere uyuyor mu? null filtre "uygulama" demektir.
// Mağaza adı normalizeForSearch (data/SearchText.kt) ile karşılaştırılır: "MIGROS", "MİGROS", "migros" aynı sayılır.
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
