/*
 * BudgetUiState.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Bütçe sayfasının verisi ve kategori sınırlarının KURALLARI (ekran çizmez, sadece hesaplar):
 *     categoryLimits     -> sınırı olan kategoriler: bu ay ne harcandı, yüzde kaç; en sıkışık olan en üstte
 *     CategoryLimit.status -> OK (%80'in altı), NEAR (%80-100), OVER (sınır aşıldı)
 *     limitToWarn        -> ana sayfadaki kutuda yazacak TEK uyarı (yoksa null)
 *     suggestedLimits    -> geçen ayki harcamaya göre önerilen üç sınır
 *     buildBudgetUiState -> hepsini sayfanın istediği pakette toplar
 *
 * Ne işe yarar:
 *   Kurallar ekrandan ayrı, saf fonksiyonlar: aynı girdi hep aynı sonucu verir. Bu yüzden emülatör açmadan
 *   birim testiyle (CategoryLimitsTest) saniyeler içinde denenir.
 *
 * Kullandığı dosyalar:
 *   - ui/home/HomeUiState.kt -> budgetProgress (yüzde, kalan, aşım hesabı; toplam bütçeyle aynı hesap)
 *   - data/model/Expense.kt, Category.kt
 *
 * Bu dosyayı kullanan:
 *   - ui/budget/BudgetViewModel.kt -> buildBudgetUiState
 *   - ui/budget/BudgetScreen.kt    -> durumu çizer
 *   - ui/home/HomeUiState.kt       -> categoryLimits + limitToWarn (Bütçe kutusundaki uyarı)
 */
package com.eren.smartexpense.ui.budget

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.ui.home.BudgetProgress
import com.eren.smartexpense.ui.home.budgetProgress
import java.time.YearMonth

// Sınıra "yaklaştın" demeye başlanan yüzde.
const val NEAR_LIMIT_PERCENT = 80

enum class LimitStatus { OK, NEAR, OVER }

// Sınırı olan bir kategorinin bu ayki durumu.
data class CategoryLimit(
    val category: Category,
    val limitInKurus: Long,
    val spentInKurus: Long,
    val progress: BudgetProgress,
) {
    // Yuvarlanmış yüzdeye değil kuruşlara bakarız: 79,6 ekranda %80 yazar ama henüz uyarı değildir.
    val status: LimitStatus
        get() = limitStatus(spentInKurus, limitInKurus)
}

// Kategori sınırı ve toplam bütçe bildirimi de aynı kuralı kullanır (notifications/NoticeRules.kt).
fun limitStatus(spentInKurus: Long, limitInKurus: Long): LimitStatus = when {
    spentInKurus > limitInKurus -> LimitStatus.OVER
    spentInKurus * 100 >= limitInKurus * NEAR_LIMIT_PERCENT -> LimitStatus.NEAR
    else -> LimitStatus.OK
}

// Sınırı olmayan kategori ve bu ay harcanan tutar (0 olabilir).
data class UnlimitedCategory(val category: Category, val spentInKurus: Long)

data class BudgetUiState(
    val month: YearMonth,
    val totalInKurus: Long,
    val budgetInKurus: Long?,                        // toplam aylık bütçe; null = belirlenmemiş
    val limits: List<CategoryLimit>,
    val unlimited: List<UnlimitedCategory>,
    val previousSpending: Map<Category, Long>,       // geçen ay kategori başına harcama (öneriler için)
    val monthlyIncomeInKurus: Long? = null,          // toplam bütçe penceresindeki gelir ipucu
) {
    val limitSumInKurus: Long get() = limits.sumOf { it.limitInKurus }

    // Kategori sınırları toplam bütçeden fazlaysa sayfada küçük bir uyarı çıkar; kaydetmeyi engellemez.
    val limitsExceedBudget: Boolean get() = budgetInKurus != null && limitSumInKurus > budgetInKurus
}

// Bir ayın harcamaları kategori kategori toplanır. groupingBy + fold yerine okunması kolay iki adım.
fun spendingByCategory(expenses: List<Expense>, month: YearMonth): Map<Category, Long> =
    expenses.filter { YearMonth.from(it.date) == month }
        .groupBy { it.category }
        .mapValues { (_, list) -> list.sumOf { it.amountInKurus } }

fun categoryLimits(limits: Map<Category, Long>, spending: Map<Category, Long>): List<CategoryLimit> =
    limits.mapNotNull { (category, limit) ->
        val spent = spending[category] ?: 0L
        // budgetProgress 0 ya da eksi sınırda null verir; öyle bir kayıt varsa satırı atlarız.
        budgetProgress(spent, limit)?.let { CategoryLimit(category, limit, spent, it) }
    }.sortedWith(
        // Doluluk oranı en yüksek olan üstte; eşitlikte kategori listesindeki sıra (sonuç hep aynı olsun).
        compareByDescending<CategoryLimit> { it.spentInKurus.toDouble() / it.limitInKurus }.thenBy { it.category.ordinal },
    )

// Liste zaten en sıkışıktan başlar: ilk satır uyarı gerektirmiyorsa hiçbiri gerektirmez.
fun limitToWarn(limits: List<CategoryLimit>): CategoryLimit? = limits.firstOrNull()?.takeIf { it.status != LimitStatus.OK }

// Geçen ay ₺1.920 harcandıysa: 1.750, 2.000, 2.250 (en yakın yuvarlak tutar ve bir adım altı/üstü).
// Adım tutarla büyür ki öneriler hep yuvarlak görünsün. Geçen ay harcama yoksa öneri de yok.
fun suggestedLimits(previousInKurus: Long): List<Long> {
    if (previousInKurus <= 0L) return emptyList()
    val step = when {
        previousInKurus < 500_00 -> 50_00L
        previousInKurus < 5_000_00 -> 250_00L
        previousInKurus < 20_000_00 -> 1_000_00L
        else -> 5_000_00L
    }
    // + step / 2: tam sayı bölmesi aşağı yuvarlar; yarım adım eklemek en yakına yuvarlar.
    val nearest = (previousInKurus + step / 2) / step * step
    return listOf(nearest - step, nearest, nearest + step).filter { it > 0L }
}

fun buildBudgetUiState(
    expenses: List<Expense>,
    budgetInKurus: Long?,
    limits: Map<Category, Long>,
    month: YearMonth,
    monthlyIncomeInKurus: Long? = null,
): BudgetUiState {
    val spending = spendingByCategory(expenses, month)
    val rows = categoryLimits(limits, spending)
    val limited = rows.map { it.category }.toSet()
    return BudgetUiState(
        month = month,
        totalInKurus = spending.values.sum(),
        budgetInKurus = budgetInKurus,
        limits = rows,
        // sortedByDescending sıralı (stable): harcaması eşit olanlar kategori listesindeki sırasını korur.
        unlimited = Category.entries.filterNot { it in limited }
            .map { UnlimitedCategory(it, spending[it] ?: 0L) }
            .sortedByDescending { it.spentInKurus },
        previousSpending = spendingByCategory(expenses, month.minusMonths(1)),
        monthlyIncomeInKurus = monthlyIncomeInKurus,
    )
}
