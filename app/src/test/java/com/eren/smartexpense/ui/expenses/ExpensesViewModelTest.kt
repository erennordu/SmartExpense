/*
 * ExpensesViewModelTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   ExpensesViewModel.deleteWithUndo'yu sahte (bellekte duran) bir DAO ile dener:
 *     - sil + GERİ AL: harcama AYNI id, tarih ve fromReceipt ile geri gelir
 *     - sil + bildirim kendiliğinden kapanır: harcama silinmiş kalır
 *     - art arda iki silme: ilk bildirim kapanır; ikinci bildirimdeki GERİ AL SADECE ikinci harcamayı geri koyar
 *
 * Ne işe yarar:
 *   "Geri alma yarışı" hatalarını yakalar: bir silmenin kopyası başka bir silmeyle karışırsa yanlış harcama
 *   geri gelirdi ya da biri sonsuza dek kaybolurdu.
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/expenses/ExpensesViewModel.kt -> test edilen sınıf
 *   - main/.../data/ExpenseRepository.kt, local/ExpenseDao.kt -> sahte DAO bunun yerine geçer
 *
 * Bu dosyayı kullanan:
 *   - ./gradlew testDebugUnitTest
 */
package com.eren.smartexpense.ui.expenses

import androidx.compose.material3.SnackbarHostState
import com.eren.smartexpense.data.ExpenseRepository
import com.eren.smartexpense.data.local.ExpenseDao
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test

// Sahte DAO: gerçek veritabanı yerine bir listede tutar. insertOrIgnore gerçeğindeki gibi aynı id varsa atlar.
private class FakeExpenseDao(initial: List<Expense>) : ExpenseDao {
    val rows = MutableStateFlow(initial)
    override fun getAll(): Flow<List<Expense>> = rows
    override suspend fun insert(expense: Expense): Long {
        rows.value = rows.value + expense
        return expense.id
    }
    override suspend fun insertOrIgnore(expense: Expense) {
        if (rows.value.none { it.id == expense.id }) rows.value = rows.value + expense
    }
    override suspend fun delete(expense: Expense) {
        rows.value = rows.value.filter { it.id != expense.id }
    }
    override suspend fun update(expense: Expense) {
        rows.value = rows.value.map { if (it.id == expense.id) expense else it }
    }
}

class ExpensesViewModelTest {

    private val a = Expense(1, "Migros", 64250, LocalDate.of(2026, 11, 25), Category.GROCERY, note = "not", fromReceipt = true)
    private val b = Expense(2, "Kahveci", 8500, LocalDate.of(2026, 11, 24), Category.FOOD)

    // Bildirim ekrana gelene kadar sırayı diğer coroutine'e bırakarak bekler (yield).
    private suspend fun SnackbarHostState.awaitSnackbar() {
        while (currentSnackbarData == null) yield()
    }

    @Test
    fun geriAl_ayniHarcamayiAyniIdTarihVeFisBilgisiyleGeriKoyar() = runBlocking {
        val dao = FakeExpenseDao(listOf(a, b))
        val vm = ExpensesViewModel(ExpenseRepository(dao))
        val host = SnackbarHostState()

        val job = launch { vm.deleteWithUndo(a, host, "Migros silindi", "GERİ AL") }
        host.awaitSnackbar()
        assertEquals(listOf(b), dao.rows.value) // silindi
        host.currentSnackbarData!!.performAction()
        job.join()

        // data class eşitliği: id, tarih, kategori, not ve fromReceipt dahil her alan aynı olmalı.
        assertEquals(setOf(a, b), dao.rows.value.toSet())
    }

    @Test
    fun bildirimKapaninca_harcamaSilinmisKalir() = runBlocking {
        val dao = FakeExpenseDao(listOf(a, b))
        val vm = ExpensesViewModel(ExpenseRepository(dao))
        val host = SnackbarHostState()

        val job = launch { vm.deleteWithUndo(a, host, "Migros silindi", "GERİ AL") }
        host.awaitSnackbar()
        host.currentSnackbarData!!.dismiss()
        job.join()

        assertEquals(listOf(b), dao.rows.value)
    }

    @Test
    fun ikinciSilme_birincininKopyasiniKaristirmaz() = runBlocking {
        val dao = FakeExpenseDao(listOf(a, b))
        val vm = ExpensesViewModel(ExpenseRepository(dao))
        val host = SnackbarHostState()

        val first = launch { vm.deleteWithUndo(a, host, "Migros silindi", "GERİ AL") }
        host.awaitSnackbar()
        // İkinci silme: showUndo ilk bildirimi kapatır (ilk çağrı false döner), sonra ikincisini gösterir.
        val second = launch { vm.deleteWithUndo(b, host, "Kahveci silindi", "GERİ AL") }
        first.join()
        while (host.currentSnackbarData?.visuals?.message != "Kahveci silindi") yield()
        assertEquals(emptyList<Expense>(), dao.rows.value) // ikisi de silindi

        host.currentSnackbarData!!.performAction()
        second.join()

        // Sadece ikinci harcama geri geldi; birincinin bildirimi kapandığı için o silinmiş kalır.
        assertEquals(listOf(b), dao.rows.value)
    }
}
