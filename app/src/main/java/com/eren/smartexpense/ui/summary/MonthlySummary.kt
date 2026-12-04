/*
 * MonthlySummary.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Aylık özetin veri kalıplarını ve hesabını içerir:
 *     CategoryTotal       -> bir kategorinin o aydaki toplamı ve toplam içindeki yüzdesi
 *     MonthlySummary      -> bir ayın özeti: ay, toplam harcama, kategori toplamları listesi
 *     buildMonthlySummary -> bütün harcama listesinden verilen ayın özetini çıkarır
 *
 * Ne işe yarar:
 *   "Aralık'ta kategoriye göre ne kadar harcadım?" sorusunun cevabını hesaplar. Ekran (SummaryScreen)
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
/** Bir kategorinin ayın toplamı içindeki payı. percent: 0..100 (yuvarlanmış). */
data class CategoryTotal(val category: Category, val amountInKurus: Long, val percent: Int)

/** Bir ayın özeti. categories: büyükten küçüğe, sadece harcama olan kategoriler. */
data class MonthlySummary(
    val month: YearMonth,
    val totalInKurus: Long,
    val categories: List<CategoryTotal>,
)

// YearMonth: "2026-12" gibi sadece yıl+ay tutan tip. Günü olmadığı için "aynı ay mı?" sorusu
// iki YearMonth'u == ile karşılaştırmaya iner.
fun buildMonthlySummary(expenses: List<Expense>, month: YearMonth): MonthlySummary {
    // filter: şartı sağlayanları bırakır. YearMonth.from(tarih): tarihten yıl+ayı çıkarır.
    // (29 Şubat 2028 -> 2028-02, 1 Mart 2028 -> 2028-03: ay sınırlarını Java kendisi doğru bilir.)
    val inMonth = expenses.filter { YearMonth.from(it.date) == month }
    val total = inMonth.sumOf { it.amountInKurus }

    val categories = inMonth
        // groupBy: aynı kategorideki harcamaları bir araya toplar -> Map<Category, List<Expense>>.
        .groupBy { it.category }
        // map: her gruptan bir CategoryTotal üret. entries üzerinde (kategori, harcamalar) çifti var.
        .map { (category, items) ->
            val amount = items.sumOf { it.amountInKurus }
            // Yüzde: pay / toplam * 100. Double ile bölüp en yakın tam sayıya yuvarlıyoruz.
            // total > 0: harcama tutarları pozitif olduğundan grup varsa toplam da pozitif; yine de
            // sıfıra bölmeyi baştan engelliyoruz.
            val percent = if (total > 0) (amount * 100.0 / total).roundToInt() else 0
            CategoryTotal(category, amount, percent)
        }
        // Sadece harcaması olan kategoriler kalsın (garanti için; grup oluştuysa zaten > 0).
        .filter { it.amountInKurus > 0 }
        // Önce tutara göre azalan, eşitse Category'nin enum sırasına göre (ordinal) artan.
        // sortedWith + compareBy: birden çok kurala göre sıralama.
        .sortedWith(compareByDescending<CategoryTotal> { it.amountInKurus }.thenBy { it.category.ordinal })

    return MonthlySummary(month = month, totalInKurus = total, categories = categories)
}
