/*
 * BudgetProgressTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   ui/home/HomeUiState.kt içindeki budgetProgress ve buildHomeUiState fonksiyonlarını dener:
 *     - bütçenin %85'i harcanmışsa yüzde, kalan ve çubuk oranı doğru mu
 *     - bütçe aşılmışsa "aşım" dolu, "kalan" 0 (eksi değil) ve çubuk tam dolu mu
 *     - bütçe yoksa ya da 0 ise sıfıra bölme olmadan "bütçe yok" (null) dönüyor mu
 *     - ana sayfa paketi doğru ayı, geçen ayla farkı, en son harcamayı ve ayarları topluyor mu
 *
 * Ne işe yarar:
 *   Ana sayfadaki bütçe çubuğunun ve toplam kartının sayıları ekrandan ayrı düz fonksiyonlarda hesaplanıyor;
 *   bu yüzden telefon açmadan, saniyeler içinde birim testiyle denenebiliyor.
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/home/HomeUiState.kt -> test edilen budgetProgress, buildHomeUiState (aynı paket, import yok)
 *   - main/.../data/settings/SettingsRepository.kt -> AppSettings (ayarlar paketi)
 *   - main/.../data/model/Expense.kt, Category.kt -> sahte harcamalar
 *   - JUnit kütüphanesi -> @Test, assertEquals
 *
 * Bu dosyayı kullananlar:
 *   - Uygulama kullanmıyor. Sadece ./gradlew test çalıştırıyor.
 */
package com.eren.smartexpense.ui.home

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class BudgetProgressTest {

    @Test
    fun budget_partly_used() {
        val progress = budgetProgress(spentInKurus = 15_300_00, budgetInKurus = 18_000_00)!!
        assertEquals(85, progress.percentUsed)
        assertEquals(2_700_00L, progress.leftInKurus)
        assertEquals(0L, progress.overInKurus)
        assertEquals(0.85f, progress.fraction, 0.0001f)
    }

    @Test
    fun budget_exceeded_has_overage_and_no_negative_left() {
        val progress = budgetProgress(spentInKurus = 20_000_00, budgetInKurus = 18_000_00)!!
        assertEquals(2_000_00L, progress.overInKurus)
        assertEquals(0L, progress.leftInKurus)
        assertEquals(1f, progress.fraction, 0f)
        assertEquals(111, progress.percentUsed)
    }

    @Test
    fun exactly_on_budget_is_not_over() {
        val progress = budgetProgress(spentInKurus = 18_000_00, budgetInKurus = 18_000_00)!!
        assertEquals(0L, progress.overInKurus)
        assertEquals(0L, progress.leftInKurus)
        assertEquals(100, progress.percentUsed)
        assertEquals(1f, progress.fraction, 0f)
    }

    @Test
    fun nothing_spent_yet() {
        val progress = budgetProgress(spentInKurus = 0, budgetInKurus = 18_000_00)!!
        assertEquals(0, progress.percentUsed)
        assertEquals(18_000_00L, progress.leftInKurus)
        assertEquals(0f, progress.fraction, 0f)
    }

    @Test
    fun no_budget_or_zero_budget_means_no_progress() {
        assertNull(budgetProgress(spentInKurus = 100_00, budgetInKurus = null))
        // 0 bütçe: sıfıra bölme olmaz, "bütçe yok" gibi ele alınır.
        assertNull(budgetProgress(spentInKurus = 100_00, budgetInKurus = 0))
        assertNull(budgetProgress(spentInKurus = 0, budgetInKurus = 0))
    }

    private fun expense(id: Long, date: LocalDate, kurus: Long, category: Category = Category.GROCERY) =
        Expense(id = id, storeName = "Store$id", amountInKurus = kurus, date = date, category = category)

    @Test
    fun home_state_collects_month_previous_month_latest_and_settings() {
        val today = LocalDate.of(2026, 12, 9)
        val expenses = listOf(
            expense(1, LocalDate.of(2026, 12, 9), 100_00, Category.FOOD),
            expense(2, LocalDate.of(2026, 12, 2), 200_00, Category.FOOD),
            expense(3, LocalDate.of(2026, 11, 20), 100_00, Category.FOOD),
            expense(4, LocalDate.of(2026, 11, 5), 50_00, Category.TRANSPORT),
            expense(5, LocalDate.of(2026, 12, 9), 10_00, Category.GROCERY),
        )
        val state = buildHomeUiState(
            expenses = expenses,
            settings = AppSettings(monthlyBudgetInKurus = 500_00, amountsHidden = true, pendingReceiptUri = "content://x"),
            today = today,
        )
        assertFalse(state.isLoading)
        assertEquals(YearMonth.of(2026, 12), state.month)
        assertEquals(310_00L, state.totalInKurus)
        assertEquals(150_00L, state.previousTotalInKurus)
        assertTrue(state.hasExpensesThisMonth)
        assertEquals(500_00L, state.budgetInKurus)
        assertTrue(state.amountsHidden)
        assertTrue(state.hasPendingReceipt)
        assertEquals(today, state.today)
        // Son harcamalar: en yeni 3; aynı gün iki harcama varsa id'si büyük olan (sonradan eklenen) önce gelir.
        assertEquals(listOf(5L, 1L, 2L), state.recentExpenses.map { it.id })
        // Aralık: FOOD 300 (önceki 100, +200), GROCERY 10 (önceki 0, +10), TRANSPORT 0 (önceki 50, -50).
        // Farkın büyüklüğüne göre sıralı: FOOD (200), TRANSPORT (50), GROCERY (10).
        assertEquals(
            listOf(Category.FOOD, Category.TRANSPORT, Category.GROCERY),
            state.topChanges.map { it.category },
        )
    }

    @Test
    fun recent_expenses_skip_future_dates_and_keep_three() {
        val today = LocalDate.of(2026, 12, 9)
        val state = buildHomeUiState(
            expenses = listOf(
                expense(1, LocalDate.of(2026, 12, 20), 10_00), // gelecek tarihli: sayılmaz
                expense(2, LocalDate.of(2026, 12, 8), 10_00),
                expense(3, LocalDate.of(2026, 12, 7), 10_00),
                expense(4, LocalDate.of(2026, 12, 6), 10_00),
                expense(5, LocalDate.of(2026, 12, 5), 10_00),
            ),
            settings = AppSettings(),
            today = today,
        )
        assertEquals(listOf(2L, 3L, 4L), state.recentExpenses.map { it.id })
    }

    @Test
    fun home_state_with_no_expenses_this_month_is_empty() {
        val state = buildHomeUiState(
            expenses = listOf(expense(1, LocalDate.of(2026, 11, 20), 100_00)),
            settings = AppSettings(),
            today = LocalDate.of(2026, 12, 9),
        )
        assertFalse(state.hasExpensesThisMonth)
        assertEquals(0L, state.totalInKurus)
        assertNull(state.budgetInKurus)
        assertFalse(state.hasPendingReceipt)
    }
}
