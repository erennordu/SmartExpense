/*
 * ExpensesLogicTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   groupByDay ve filterExpenses fonksiyonlarını bilgisayarda (emülatörsüz) dener:
 *   bugün/dün/eski sıralaması, kategori süzmesi, büyük-küçük harf ve ı/i farkının yok sayılması.
 *
 * Ne işe yarar:
 *   Gün başlıklarının ve aramanın yanlış çalışması fark edilmeden kalmasın diye.
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/expenses/ExpensesLogic.kt -> test edilen fonksiyonlar
 *
 * Bu dosyayı kullanan:
 *   - ./gradlew testDebugUnitTest
 */
package com.eren.smartexpense.ui.expenses

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class ExpensesLogicTest {

    private val today = LocalDate.of(2026, 11, 25)

    private fun expense(id: Long, store: String, date: LocalDate, category: Category = Category.GROCERY, note: String? = null) =
        Expense(id = id, storeName = store, amountInKurus = 1000, date = date, category = category, note = note)

    @Test
    fun groupByDay_bugun_dun_eski_sirayla() {
        val list = listOf(
            expense(1, "Eski", today.minusDays(2)),
            expense(2, "Bugun", today),
            expense(3, "Dun", today.minusDays(1)),
            expense(4, "Bugun2", today),
        )
        val groups = groupByDay(list, today)
        assertEquals(listOf(DayLabel.TODAY, DayLabel.YESTERDAY, DayLabel.OTHER), groups.map { it.label })
        assertEquals(listOf(today, today.minusDays(1), today.minusDays(2)), groups.map { it.date })
        // Günün içinde gelen sıra korunur.
        assertEquals(listOf("Bugun", "Bugun2"), groups[0].items.map { it.storeName })
    }

    @Test
    fun groupByDay_bos_liste_bos_doner() {
        assertEquals(emptyList<DayGroup>(), groupByDay(emptyList(), today))
    }

    @Test
    fun filterExpenses_kategoriyeGoreSuzer() {
        val list = listOf(
            expense(1, "Migros", today, Category.GROCERY),
            expense(2, "Kahveci", today, Category.FOOD),
        )
        assertEquals(listOf("Kahveci"), filterExpenses(list, Category.FOOD, "").map { it.storeName })
        assertEquals(2, filterExpenses(list, null, "").size)
    }

    @Test
    fun filterExpenses_buyukKucukHarfiYoksayar() {
        val list = listOf(expense(1, "Migros", today), expense(2, "A101", today))
        assertEquals(listOf("Migros"), filterExpenses(list, null, "MIGROS").map { it.storeName })
    }

    @Test
    fun filterExpenses_noktasizIi_gibi_davranir() {
        // "ı" (noktasız) ile aranınca "i" içeren mağaza bulunur; "İ" ile de.
        val list = listOf(expense(1, "Migros", today), expense(2, "Kahveci", today))
        assertEquals(listOf("Migros"), filterExpenses(list, null, "mıgros").map { it.storeName })
        assertEquals(listOf("Migros"), filterExpenses(list, null, "MİGROS").map { it.storeName })
    }

    @Test
    fun filterExpenses_notta_da_arar() {
        val list = listOf(expense(1, "Migros", today, note = "Doğum günü"), expense(2, "A101", today))
        assertEquals(listOf("Migros"), filterExpenses(list, null, "doğum").map { it.storeName })
    }
}
