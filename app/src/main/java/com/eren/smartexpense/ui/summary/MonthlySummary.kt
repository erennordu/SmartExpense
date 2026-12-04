/*
 * MonthlySummary.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Aylık özetin veri kalıplarını ve hesabını içerir:
 *     CategoryTotal       -> bir kategorinin o aydaki toplamı ve toplam içindeki yüzdesi,
 *                            geçen ayki tutarı ve aradaki fark
 *     MonthlySummary      -> bir ayın özeti: ay, toplam harcama, kategori toplamları listesi,
 *                            geçen ayın toplamı ve aradaki fark
 *     buildMonthlySummary -> bütün harcama listesinden verilen ayın (ve bir önceki ayın) özetini çıkarır
 *
 * Ne işe yarar:
 *   "Aralık'ta kategoriye göre ne kadar harcadım, geçen aya göre ne kadar fazla ya da az?" sorusunun
 *   cevabını hesaplar. Ekran (SummaryScreen)
 *   hesap yapmaz, sadece bu dosyanın ürettiği paketi çizer. Hesap ekrandan ayrı, düz bir fonksiyon
 *   olduğu için telefon olmadan birim testiyle denenebiliyor (MonthlySummaryTest).
 *   Para her yerde Long kuruş: Double'ın yuvarlama hataları olmasın diye.
 *
 * Kullandığı dosyalar:
 *   - data/model/Expense.kt  -> hesaplanan her eleman bir Expense (tarih, tutar, kategori)
 *   - data/model/Category.kt -> gruplama anahtarı; eşit tutarlarda enum sırası belirleyici
 *   - java.time.YearMonth    -> "yıl + ay" tipi (Java'nın hazır sınıfı)
 *
 * Bu dosyayı kullananlar:
 *   - ui/summary/SummaryViewModel.kt -> buildMonthlySummary'i her yeni liste ya da ay seçiminde çağırır
 *   - ui/summary/SummaryScreen.kt    -> MonthlySummary / CategoryTotal'ı çizer
 *   - test/.../ui/summary/MonthlySummaryTest.kt -> hesabın birim testleri
 */
package com.eren.smartexpense.ui.summary

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import java.time.YearMonth
import kotlin.math.roundToInt

// data class: sadece veri taşıyan sınıf. Kotlin eşitlik (==), toString ve copy'yi kendisi yazar.
/**
 * Bir kategorinin ayın toplamı içindeki payı ve geçen ayla karşılaştırması.
 * percent: 0..100 (yuvarlanmış, BU ayın toplamına göre). previousAmountInKurus: geçen ayki tutar.
 */
data class CategoryTotal(
    val category: Category,
    val amountInKurus: Long,
    val percent: Int,
    val previousAmountInKurus: Long,
) {
    // "get() =" (özel getter): bu alan constructor'da verilmez, her okunduğunda yeniden hesaplanır.
    // Böylece fark, tutarlardan ayrı bir değer olarak saklanıp "tutarsız" kalamaz.
    // Pozitif = bu ay daha çok harcandı, negatif = daha az harcandı.
    val differenceInKurus: Long get() = amountInKurus - previousAmountInKurus

    // "Yeni": geçen ay hiç harcanmamış, bu ay harcanmış. Geçen ay 0 olduğu için "yüzde kaç arttı"
    // hesaplanamaz (0'a bölme); ekran bu durumda farkı değil "Yeni" yazar.
    val isNew: Boolean get() = previousAmountInKurus == 0L && amountInKurus > 0L
}

/**
 * Bir ayın özeti. categories: bu ay ya da geçen ay harcaması olan kategoriler (bu ayki tutara göre büyükten küçüğe).
 * previousTotalInKurus: geçen ayın toplamı.
 */
data class MonthlySummary(
    val month: YearMonth,
    val totalInKurus: Long,
    val categories: List<CategoryTotal>,
    val previousTotalInKurus: Long,
) {
    // Toplam farkı da aynı mantıkla, okunduğunda hesaplanır.
    val totalDifferenceInKurus: Long get() = totalInKurus - previousTotalInKurus
}

// YearMonth: "2026-12" gibi sadece yıl+ay tutan tip. Günü olmadığı için "aynı ay mı?" sorusu
// iki YearMonth'u == ile karşılaştırmaya iner.
fun buildMonthlySummary(expenses: List<Expense>, month: YearMonth): MonthlySummary {
    // filter: şartı sağlayanları bırakır. YearMonth.from(tarih): tarihten yıl+ayı çıkarır.
    // (29 Şubat 2028 -> 2028-02, 1 Mart 2028 -> 2028-03: ay sınırlarını Java kendisi doğru bilir.)
    val inMonth = expenses.filter { YearMonth.from(it.date) == month }
    // minusMonths(1): bir ay geri. Ocak'ta bir önceki yılın Aralık'ına kendiliğinden geçer.
    val inPreviousMonth = expenses.filter { YearMonth.from(it.date) == month.minusMonths(1) }
    val total = inMonth.sumOf { it.amountInKurus }
    val previousTotal = inPreviousMonth.sumOf { it.amountInKurus }

    // Kategori başına toplam: Map<Category, Long>. İki ay için aynı işi yapıyoruz.
    // groupBy: aynı kategorideki harcamaları bir araya toplar. mapValues: her grubu toplam tutara çevirir.
    val currentByCategory = inMonth.groupBy { it.category }
        .mapValues { (_, items) -> items.sumOf { it.amountInKurus } }
    val previousByCategory = inPreviousMonth.groupBy { it.category }
        .mapValues { (_, items) -> items.sumOf { it.amountInKurus } }

    // Liste, iki aydan en az birinde harcaması olan her kategoriyi içermeli. keys + keys: iki haritanın
    // anahtarlarını birleştirir; Set (küme) olduğu için aynı kategori iki kez yer almaz.
    val categories = (currentByCategory.keys + previousByCategory.keys)
        .map { category ->
            // getOrDefault: haritada yoksa 0 ver (o ay o kategoride harcama yok).
            val amount = currentByCategory.getOrDefault(category, 0L)
            // Yüzde: pay / toplam * 100. Double ile bölüp en yakın tam sayıya yuvarlıyoruz.
            // total > 0 koşulu: bu ay hiç harcama yoksa (sadece geçen ay varsa) sıfıra bölmeyi engeller; yüzde 0 olur.
            val percent = if (total > 0) (amount * 100.0 / total).roundToInt() else 0
            CategoryTotal(category, amount, percent, previousByCategory.getOrDefault(category, 0L))
        }
        // Önce bu ayki tutara göre azalan, eşitse geçen ayki tutara göre azalan, o da eşitse enum sırasına
        // (ordinal) göre artan. sortedWith + compareBy: birden çok kurala göre sıralama.
        .sortedWith(
            compareByDescending<CategoryTotal> { it.amountInKurus }
                .thenByDescending { it.previousAmountInKurus }
                .thenBy { it.category.ordinal },
        )

    return MonthlySummary(
        month = month,
        totalInKurus = total,
        categories = categories,
        previousTotalInKurus = previousTotal,
    )
}
