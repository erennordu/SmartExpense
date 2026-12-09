/*
 * RecentCategoriesTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   MainViewModel.kt'deki recentCategories fonksiyonunu dener: sadece en yeni 5 harcamaya bakılması,
 *   kategorilerin tekrarsız ve ilk görülme sırasıyla dönmesi.
 *
 * Ne işe yarar:
 *   Form "son kullanılan kategorileri" önce gösterecek; yanlış sıra ya da tekrar orada hemen göze batar.
 *
 * Kullandığı dosyalar:
 *   - main/.../MainViewModel.kt -> recentCategories (aynı pakette, import gerekmiyor)
 *   - main/.../data/model/Expense.kt, Category.kt -> test verisi
 *
 * Bu dosyayı kullananlar:
 *   - Uygulama kullanmıyor. Sadece ./gradlew test çalıştırıyor.
 */
package com.eren.smartexpense

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class RecentCategoriesTest {

    private fun expense(category: Category) =
        Expense(storeName = "Test", amountInKurus = 100, date = LocalDate.of(2026, 12, 9), category = category)

    @Test
    fun `only the five newest expenses count and categories are distinct in order`() {
        val newestFirst = listOf(
            expense(Category.FOOD),
            expense(Category.GROCERY),
            expense(Category.FOOD),
            expense(Category.TRANSPORT),
            expense(Category.GROCERY),
            expense(Category.HEALTH), // 6. harcama: sayılmaz
        )
        assertEquals(
            listOf(Category.FOOD, Category.GROCERY, Category.TRANSPORT),
            recentCategories(newestFirst),
        )
    }

    @Test
    fun `empty list gives no categories`() {
        assertEquals(emptyList<Category>(), recentCategories(emptyList()))
    }
}
