/*
 * MonthlySummaryTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   ui/summary/MonthlySummary.kt içindeki buildMonthlySummary fonksiyonunu dener:
 *   sadece seçilen ayın harcamalarının sayılması, kategori toplamları, büyükten küçüğe sıralama,
 *   yüzde hesabı, boş ay ve artık gün (29 Şubat); ayrıca geçen ayla karşılaştırma:
 *   kategori başına geçen ay tutarı, fark, "yeni" kategori, sadece geçen ay olan kategori,
 *   ocak-aralık yıl geçişi ve toplam fark.
 *
 * Ne işe yarar:
 *   Hesap hatası bir ekranda "yanlış rakam" olarak görünür ve emülatörde fark etmesi zordur.
 *   Bu testler hesabı saniyeler içinde, telefon açmadan doğrular (birim testi: bilgisayarda çalışır).
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/summary/MonthlySummary.kt -> test edilen fonksiyon (aynı pakette, import gerekmiyor)
 *   - main/.../data/model/Expense.kt, Category.kt -> test verisi
 *   - JUnit kütüphanesi -> @Test, assertEquals
 *
 * Bu dosyayı kullananlar:
 *   - Uygulama kullanmıyor. Sadece ./gradlew test çalıştırıyor.
 */
package com.eren.smartexpense.ui.summary

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class MonthlySummaryTest {

    // Test yardımcısı: her testte Expense'in bütün alanlarını yazmamak için kısa yol.
    private fun expense(amountKurus: Long, date: LocalDate, category: Category) = Expense(
        storeName = "Test",
        amountInKurus = amountKurus,
        date = date,
        category = category,
    )

    @Test
    fun `only expenses of the given month are counted`() {
        val expenses = listOf(
            expense(10000, LocalDate.of(2026, 11, 30), Category.GROCERY),
            expense(2000, LocalDate.of(2026, 12, 1), Category.GROCERY),
            expense(3000, LocalDate.of(2026, 12, 31), Category.FOOD),
            expense(5000, LocalDate.of(2027, 1, 1), Category.GROCERY),
        )
        val summary = buildMonthlySummary(expenses, YearMonth.of(2026, 12))
        assertEquals(5000L, summary.totalInKurus)
        assertEquals(YearMonth.of(2026, 12), summary.month)
    }

    @Test
    fun `amounts are summed per category and sorted descending`() {
        val day = LocalDate.of(2026, 12, 10)
        val expenses = listOf(
            expense(1000, day, Category.GROCERY),
            expense(500, day, Category.GROCERY),
            expense(2000, day, Category.FOOD),
            expense(300, day, Category.TRANSPORT),
        )
        val summary = buildMonthlySummary(expenses, YearMonth.of(2026, 12))
        assertEquals(
            listOf(Category.FOOD, Category.GROCERY, Category.TRANSPORT),
            summary.categories.map { it.category },
        )
        assertEquals(listOf(2000L, 1500L, 300L), summary.categories.map { it.amountInKurus })
    }

    @Test
    fun `percent is rounded share of total`() {
        val day = LocalDate.of(2026, 12, 10)
        val expenses = listOf(
            expense(1, day, Category.GROCERY),
            expense(2, day, Category.FOOD),
        )
        val summary = buildMonthlySummary(expenses, YearMonth.of(2026, 12))
        // 1/3 -> 33, 2/3 -> 67 (sıralama: FOOD önce)
        assertEquals(listOf(67, 33), summary.categories.map { it.percent })
    }

    @Test
    fun `single category is 100 percent`() {
        val expenses = listOf(expense(4200, LocalDate.of(2026, 12, 10), Category.BILLS))
        val summary = buildMonthlySummary(expenses, YearMonth.of(2026, 12))
        assertEquals(1, summary.categories.size)
        assertEquals(100, summary.categories[0].percent)
    }

    @Test
    fun `empty month gives zero total and no categories`() {
        val summary = buildMonthlySummary(emptyList(), YearMonth.of(2026, 12))
        assertEquals(0L, summary.totalInKurus)
        assertTrue(summary.categories.isEmpty())
    }

    @Test
    fun `leap day belongs to february`() {
        val expenses = listOf(expense(1000, LocalDate.of(2028, 2, 29), Category.FOOD))
        assertEquals(1000L, buildMonthlySummary(expenses, YearMonth.of(2028, 2)).totalInKurus)
        assertEquals(0L, buildMonthlySummary(expenses, YearMonth.of(2028, 3)).totalInKurus)
    }

    @Test
    fun `ties are ordered by category enum order`() {
        val day = LocalDate.of(2026, 12, 10)
        val expenses = listOf(
            expense(100, day, Category.FOOD),
            expense(100, day, Category.GROCERY),
        )
        val summary = buildMonthlySummary(expenses, YearMonth.of(2026, 12))
        assertEquals(listOf(Category.GROCERY, Category.FOOD), summary.categories.map { it.category })
    }

    // --- Geçen ayla karşılaştırma ---

    @Test
    fun `previous month amounts are attached per category`() {
        val expenses = listOf(
            expense(1000, LocalDate.of(2026, 11, 15), Category.GROCERY),
            expense(1500, LocalDate.of(2026, 12, 10), Category.GROCERY),
        )
        val grocery = buildMonthlySummary(expenses, YearMonth.of(2026, 12)).categories.single()
        assertEquals(1000L, grocery.previousAmountInKurus)
        assertEquals(500L, grocery.differenceInKurus)
        assertFalse(grocery.isNew)
    }

    @Test
    fun `category only in current month is new`() {
        val expenses = listOf(expense(700, LocalDate.of(2026, 12, 10), Category.TRANSPORT))
        val transport = buildMonthlySummary(expenses, YearMonth.of(2026, 12)).categories.single()
        assertEquals(0L, transport.previousAmountInKurus)
        assertTrue(transport.isNew)
    }

    @Test
    fun `category only in previous month is listed with zero current`() {
        val expenses = listOf(
            expense(800, LocalDate.of(2026, 11, 20), Category.FOOD),
            expense(300, LocalDate.of(2026, 12, 10), Category.GROCERY),
        )
        val summary = buildMonthlySummary(expenses, YearMonth.of(2026, 12))
        val food = summary.categories.first { it.category == Category.FOOD }
        assertEquals(0L, food.amountInKurus)
        assertEquals(-800L, food.differenceInKurus)
        assertEquals(0, food.percent)
        assertFalse(food.isNew)
        // Bu ayki tutarı büyük olan önce gelir: GROCERY (300) sonra FOOD (0).
        assertEquals(listOf(Category.GROCERY, Category.FOOD), summary.categories.map { it.category })
    }

    @Test
    fun `equal current amounts are ordered by previous amount then enum order`() {
        val expenses = listOf(
            expense(100, LocalDate.of(2026, 11, 5), Category.TRANSPORT),
            expense(900, LocalDate.of(2026, 11, 5), Category.BILLS),
            expense(100, LocalDate.of(2026, 11, 5), Category.GROCERY),
        )
        // Bu ay hiçbir harcama yok: hepsi 0; geçen ay tutarı büyük olan önce, eşitse enum sırası.
        val summary = buildMonthlySummary(expenses, YearMonth.of(2026, 12))
        assertEquals(
            listOf(Category.BILLS, Category.GROCERY, Category.TRANSPORT),
            summary.categories.map { it.category },
        )
    }

    @Test
    fun `january compares with december of previous year`() {
        val expenses = listOf(
            expense(2000, LocalDate.of(2026, 12, 31), Category.BILLS),
            expense(2500, LocalDate.of(2027, 1, 1), Category.BILLS),
        )
        val summary = buildMonthlySummary(expenses, YearMonth.of(2027, 1))
        assertEquals(2000L, summary.previousTotalInKurus)
        assertEquals(2000L, summary.categories.single().previousAmountInKurus)
    }

    @Test
    fun `total difference is current minus previous`() {
        val expenses = listOf(
            expense(1000, LocalDate.of(2026, 11, 15), Category.GROCERY),
            expense(400, LocalDate.of(2026, 11, 16), Category.FOOD),
            expense(1500, LocalDate.of(2026, 12, 10), Category.GROCERY),
        )
        val summary = buildMonthlySummary(expenses, YearMonth.of(2026, 12))
        assertEquals(1400L, summary.previousTotalInKurus)
        assertEquals(1500L, summary.totalInKurus)
        assertEquals(100L, summary.totalDifferenceInKurus)
    }

    @Test
    fun `empty current month with non-empty previous month still lists categories`() {
        val expenses = listOf(expense(800, LocalDate.of(2026, 11, 20), Category.FOOD))
        val summary = buildMonthlySummary(expenses, YearMonth.of(2026, 12))
        assertEquals(0L, summary.totalInKurus)
        assertEquals(800L, summary.previousTotalInKurus)
        assertEquals(-800L, summary.totalDifferenceInKurus)
        assertEquals(listOf(Category.FOOD), summary.categories.map { it.category })
        assertEquals(0, summary.categories.single().percent)
    }
}
