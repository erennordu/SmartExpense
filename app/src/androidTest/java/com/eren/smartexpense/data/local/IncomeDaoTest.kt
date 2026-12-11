/*
 * IncomeDaoTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Gelir tablolarını ve RoomIncomeRepository'yi bellekteki bir veritabanıyla cihazda dener:
 *   günü gelen maaşın bir kez eklenmesi, yeni şablonun bu ay hemen eklenmesi, şablon silinince
 *   geçmiş gelirlerin kalması, Tüm verileri sil.
 *
 * Kullandığı dosyalar:
 *   - data/local/ExpenseDatabase.kt, data/local/IncomeDao.kt, data/IncomeRepository.kt
 */
package com.eren.smartexpense.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.eren.smartexpense.data.RoomIncomeRepository
import com.eren.smartexpense.data.model.RecurringIncome
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class IncomeDaoTest {

    private lateinit var database: ExpenseDatabase
    private lateinit var repo: RoomIncomeRepository

    @Before
    fun create() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, ExpenseDatabase::class.java).build()
        repo = RoomIncomeRepository(database)
    }

    @After
    fun close() {
        database.close()
    }

    private val salary = RecurringIncome(name = "Maaş", amountInKurus = 3_200_000, dayOfMonth = 5)

    @Test
    fun addRecurring_dayPassed_addsThisMonthOnce() = runBlocking {
        val today = LocalDate.of(2026, 12, 11)
        repo.addRecurring(salary, today)
        repo.addDue(today) // ikinci çağrı tekrar eklememeli
        val incomes = repo.incomes.first()
        assertEquals(1, incomes.size)
        assertEquals(LocalDate.of(2026, 12, 5), incomes.single().date)
        assertEquals("2026-12", repo.recurring.first().single().lastAddedMonth)
    }

    @Test
    fun addRecurring_dayNotReached_addsNothingUntilDay() = runBlocking {
        repo.addRecurring(salary.copy(dayOfMonth = 20), LocalDate.of(2026, 12, 11))
        assertTrue(repo.incomes.first().isEmpty())
        repo.addDue(LocalDate.of(2026, 12, 20))
        assertEquals(1, repo.incomes.first().size)
    }

    @Test
    fun skippedMonths_onlyCurrentMonthAdded() = runBlocking {
        repo.addRecurring(salary, LocalDate.of(2026, 9, 10))
        repo.addDue(LocalDate.of(2026, 12, 10)) // Ekim ve Kasım geriye dönük eklenmez
        assertEquals(
            listOf(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 9, 5)),
            repo.incomes.first().map { it.date },
        )
    }

    // Şablon silinince geçmiş ayların gelirleri kalır; bu ayın otomatik satırı da silinir
    // (yoksa listede görünmeyen, silinemeyen bir gelir kalırdı).
    @Test
    fun deleteRecurring_keepsPastMonths_removesThisMonth() = runBlocking {
        repo.addRecurring(salary, LocalDate.of(2026, 11, 11))
        repo.addDue(LocalDate.of(2026, 12, 11))
        repo.deleteRecurring(repo.recurring.first().single(), LocalDate.of(2026, 12, 11))
        assertTrue(repo.recurring.first().isEmpty())
        assertEquals(listOf(LocalDate.of(2026, 11, 5)), repo.incomes.first().map { it.date })
    }

    @Test
    fun deleteAll_clearsBothTables() = runBlocking {
        repo.addRecurring(salary, LocalDate.of(2026, 12, 11))
        repo.deleteAll()
        assertTrue(repo.incomes.first().isEmpty())
        assertTrue(repo.recurring.first().isEmpty())
    }

    // İnceleme bulgusu: maaş yanlış yazıldıysa (₺3.200 yerine ₺32.000) düzeltmek bu ay eklenmiş satırı da düzeltir.
    @Test
    fun updateRecurring_fixesThisMonthsAddedRow_notPastMonths() = runBlocking {
        repo.addRecurring(salary.copy(amountInKurus = 320_000), LocalDate.of(2026, 11, 11)) // Kasım eklendi
        repo.addDue(LocalDate.of(2026, 12, 11))                                            // Aralık eklendi
        val template = repo.recurring.first().single()
        repo.updateRecurring(template.copy(amountInKurus = 3_200_000), LocalDate.of(2026, 12, 11))
        val byMonth = repo.incomes.first().associate { it.date.monthValue to it.amountInKurus }
        assertEquals(3_200_000L, byMonth[12])
        assertEquals(320_000L, byMonth[11]) // geçmiş ay değişmez
    }

    // İnceleme bulgusu: form açıkken eski (lastAddedMonth = null) kopya kaydedilirse maaş iki kez eklenmemeli.
    @Test
    fun updateRecurring_staleCopy_doesNotAddTwice() = runBlocking {
        val today = LocalDate.of(2026, 12, 11)
        repo.addRecurring(salary, today)
        val stale = repo.recurring.first().single().copy(lastAddedMonth = null)
        repo.updateRecurring(stale.copy(name = "Maaş 2"), today)
        repo.addDue(today)
        assertEquals(1, repo.incomes.first().size)
        assertEquals("Maaş 2", repo.incomes.first().single().name)
    }

    // Gün değişip bu ay geçtiyse gelir hemen eklenir (uygulamayı yeniden açmayı beklemez).
    @Test
    fun updateRecurring_dayMovedIntoPast_addsNow() = runBlocking {
        val today = LocalDate.of(2026, 12, 11)
        repo.addRecurring(salary.copy(dayOfMonth = 25), today)
        repo.updateRecurring(repo.recurring.first().single().copy(dayOfMonth = 5), today)
        assertEquals(1, repo.incomes.first().size)
    }
}
