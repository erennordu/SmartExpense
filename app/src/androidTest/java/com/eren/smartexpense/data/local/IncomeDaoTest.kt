/*
 * IncomeDaoTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Gelir tablolarını ve RoomIncomeRepository'yi bellekteki bir veritabanıyla cihazda dener:
 *   onayla / farklı tutar / ertele / ek ödeme (sessiz ekleme YOK), şablon düzenleme ve silme, şablon silinince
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
import com.eren.smartexpense.data.income.pendingIncomes
import com.eren.smartexpense.data.model.RecurringIncome
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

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

    private suspend fun template() = repo.recurring.first().single()

    // Yeni şablon: gün geçmiş olsa bile ARTIK sessizce gelir eklenmez; kart sorar.
    @Test
    fun addRecurring_dayPassed_addsNothingSilently() = runBlocking {
        val today = LocalDate.of(2026, 12, 11)
        repo.addRecurring(salary, today)
        assertTrue(repo.incomes.first().isEmpty())
        // Yeni şablon için geçen ay sorulmaz (az önce eklendi), sadece bu ay.
        assertEquals(listOf(YearMonth.of(2026, 12)), pendingIncomes(repo.recurring.first(), today).map { it.month })
    }

    @Test
    fun confirm_addsIncomeOnPayday_andMarksMonth_once() = runBlocking {
        val today = LocalDate.of(2026, 12, 11)
        repo.addRecurring(salary, today)
        val id = template().id
        repo.confirm(id, YearMonth.of(2026, 12))
        repo.confirm(id, YearMonth.of(2026, 12)) // ikinci onay tekrar eklememeli
        val incomes = repo.incomes.first()
        assertEquals(1, incomes.size)
        assertEquals(LocalDate.of(2026, 12, 5), incomes.single().date)
        assertEquals(3_200_000L, incomes.single().amountInKurus)
        assertEquals(id, incomes.single().recurringId)
        assertEquals("2026-12", template().lastAddedMonth)
        assertTrue(pendingIncomes(repo.recurring.first(), today).isEmpty())
    }

    // "Farklı tutar": o ayın geliri yazılan tutar olur, şablon değişmez.
    @Test
    fun confirm_withDifferentAmount_savesTypedAmount_templateUnchanged() = runBlocking {
        repo.addRecurring(salary, LocalDate.of(2026, 12, 11))
        repo.confirm(template().id, YearMonth.of(2026, 12), amountInKurus = 2_950_000)
        assertEquals(2_950_000L, repo.incomes.first().single().amountInKurus)
        assertEquals(3_200_000L, template().amountInKurus)
    }

    @Test
    fun confirm_previousMonth_usesThatMonthsPayday() = runBlocking {
        // Kasım'ın başında eklenen şablon (lastAddedMonth = Ekim): 30 Kasım maaşı Aralık'ın 2'sinde hâlâ bekliyor.
        repo.addRecurring(salary.copy(dayOfMonth = 30), LocalDate.of(2026, 11, 2))
        assertEquals(listOf(YearMonth.of(2026, 11)), pendingIncomes(repo.recurring.first(), LocalDate.of(2026, 12, 2)).map { it.month })
        repo.confirm(template().id, YearMonth.of(2026, 11))
        assertEquals(LocalDate.of(2026, 11, 30), repo.incomes.first().single().date)
        assertEquals("2026-11", template().lastAddedMonth)
    }

    // Şablon arada silindiyse onay hiçbir şey eklemez (çökmez).
    @Test
    fun confirm_missingTemplate_doesNothing() = runBlocking {
        repo.confirm(999, YearMonth.of(2026, 12))
        assertTrue(repo.incomes.first().isEmpty())
    }

    @Test
    fun snooze_hidesUntilTomorrow_thenShowsAgain() = runBlocking {
        val today = LocalDate.of(2026, 12, 11)
        repo.addRecurring(salary, today)
        repo.snooze(template().id, today)
        assertEquals(today.plusDays(1), template().snoozedUntil)
        assertTrue(pendingIncomes(repo.recurring.first(), today).isEmpty())
        assertEquals(1, pendingIncomes(repo.recurring.first(), today.plusDays(1)).size)
        assertTrue(repo.incomes.first().isEmpty()) // erteleme gelir eklemez
    }

    // Ek ödeme: ayrı satır, aynı recurringId, kart cevaplanana kadar durur.
    @Test
    fun addExtra_addsSeparateRow_cardStays() = runBlocking {
        val today = LocalDate.of(2026, 12, 11)
        repo.addRecurring(salary, today)
        val id = template().id
        repo.addExtra(id, "Prim", 500_000, LocalDate.of(2026, 12, 5))
        val extra = repo.incomes.first().single()
        assertEquals("Prim", extra.name)
        assertEquals(id, extra.recurringId)
        assertTrue(extra.isExtra)
        assertEquals(1, pendingIncomes(repo.recurring.first(), today).size)
        assertNull(template().lastAddedMonth?.takeIf { it >= "2026-12" })
    }

    // Eski düzeltmeler: şablon düzenlenince bu ayın ASIL satırı düzelir, ek ödemeye dokunulmaz, geçmiş ay değişmez.
    @Test
    fun updateRecurring_fixesThisMonthsMainRow_notExtraNorPastMonths() = runBlocking {
        repo.addRecurring(salary.copy(amountInKurus = 320_000), LocalDate.of(2026, 11, 11))
        repo.confirm(template().id, YearMonth.of(2026, 11))
        repo.confirm(template().id, YearMonth.of(2026, 12))
        repo.addExtra(template().id, "Prim", 500_000, LocalDate.of(2026, 12, 5))
        repo.updateRecurring(template().copy(amountInKurus = 3_200_000), LocalDate.of(2026, 12, 11))
        val byName = repo.incomes.first().filter { it.date.monthValue == 12 }.associate { it.name to it.amountInKurus }
        assertEquals(3_200_000L, byName["Maaş"])
        assertEquals(500_000L, byName["Prim"])
        assertEquals(320_000L, repo.incomes.first().single { it.date.monthValue == 11 }.amountInKurus)
    }

    // Şablon silinince geçmiş aylar kalır, bu ayın otomatik (asıl) satırı silinir; ek ödeme gerçek para olduğu için kalır.
    @Test
    fun deleteRecurring_keepsPastMonthsAndExtras_removesThisMonthsMainRow() = runBlocking {
        repo.addRecurring(salary, LocalDate.of(2026, 11, 11))
        repo.confirm(template().id, YearMonth.of(2026, 11))
        repo.confirm(template().id, YearMonth.of(2026, 12))
        repo.addExtra(template().id, "Prim", 500_000, LocalDate.of(2026, 12, 5))
        repo.deleteRecurring(template(), LocalDate.of(2026, 12, 11))
        assertTrue(repo.recurring.first().isEmpty())
        assertEquals(
            setOf(LocalDate.of(2026, 11, 5) to "Maaş", LocalDate.of(2026, 12, 5) to "Prim"),
            repo.incomes.first().map { it.date to it.name }.toSet(),
        )
    }

    // Form açıkken eski kopya (lastAddedMonth = null, snoozedUntil = null) kaydedilirse cevap/erteleme kaybolmaz.
    @Test
    fun updateRecurring_staleCopy_keepsAnswerAndSnooze() = runBlocking {
        val today = LocalDate.of(2026, 12, 11)
        repo.addRecurring(salary, today)
        val stale = template().copy(lastAddedMonth = null)
        repo.confirm(template().id, YearMonth.of(2026, 12))
        repo.snooze(template().id, today)
        repo.updateRecurring(stale.copy(name = "Maaş 2"), today)
        assertEquals("2026-12", template().lastAddedMonth)
        assertEquals(today.plusDays(1), template().snoozedUntil)
        assertEquals(1, repo.incomes.first().size)
        assertEquals("Maaş 2", repo.incomes.first().single().name)
    }

    @Test
    fun deleteAll_clearsBothTables() = runBlocking {
        repo.addRecurring(salary, LocalDate.of(2026, 12, 11))
        repo.confirm(template().id, YearMonth.of(2026, 12))
        repo.deleteAll()
        assertTrue(repo.incomes.first().isEmpty())
        assertTrue(repo.recurring.first().isEmpty())
    }

    // Gün bu aya geçmişe taşınırsa gelir sessizce eklenmez; kart sorar.
    @Test
    fun updateRecurring_dayMovedIntoPast_becomesPending_notAdded() = runBlocking {
        val today = LocalDate.of(2026, 12, 11)
        repo.addRecurring(salary.copy(dayOfMonth = 25), today)
        repo.updateRecurring(template().copy(dayOfMonth = 5), today)
        assertTrue(repo.incomes.first().isEmpty())
        assertEquals(1, pendingIncomes(repo.recurring.first(), today).size)
    }

    // Denetçi bulgusu: "Farklı tutar"la onaylanan ay, şablon sadece yeniden adlandırılınca eski şablon tutarına dönmemeli.
    @Test
    fun updateRecurring_keepsDifferentAmountOfConfirmedMonth() = runBlocking {
        val today = LocalDate.of(2026, 12, 11)
        repo.addRecurring(salary, today)
        repo.confirm(template().id, YearMonth.of(2026, 12), amountInKurus = 3_500_000)
        repo.updateRecurring(template().copy(name = "Maaş 2"), today)
        val row = repo.incomes.first().single()
        assertEquals(3_500_000L, row.amountInKurus)
        assertEquals("Maaş 2", row.name)
    }

    // Denetçi bulgusu (geri alma): onaylanmış asıl satırı silmek ayı yeniden "bekleyen" yapar.
    @Test
    fun deleteConfirmedMainRow_makesMonthPendingAgain() = runBlocking {
        val today = LocalDate.of(2026, 12, 11)
        repo.addRecurring(salary, today)
        repo.confirm(template().id, YearMonth.of(2026, 12))
        repo.deleteOneTime(repo.incomes.first().single())
        assertTrue(repo.incomes.first().isEmpty())
        assertEquals(1, pendingIncomes(repo.recurring.first(), today).size)
    }

    // Ek ödemeyi silmek ana gelirin cevabını bozmaz.
    @Test
    fun deleteExtra_doesNotReopenMonth() = runBlocking {
        val today = LocalDate.of(2026, 12, 11)
        repo.addRecurring(salary, today)
        repo.confirm(template().id, YearMonth.of(2026, 12))
        repo.addExtra(template().id, "Prim", 100_000, LocalDate.of(2026, 12, 5))
        repo.deleteOneTime(repo.incomes.first().single { it.isExtra })
        assertTrue(pendingIncomes(repo.recurring.first(), today).isEmpty())
    }
}
