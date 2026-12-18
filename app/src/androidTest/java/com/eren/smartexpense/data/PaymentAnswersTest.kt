/*
 * PaymentAnswersTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "Ödedim / Bu ay ödeme yok / Henüz değil / Geri al" cevaplarını gerçek Room ile, bellekteki boş bir
 *   veritabanında dener (uygulamanın kendi verisine dokunmaz).
 *
 * Kullandığı dosyalar: data/RoomSubscriptionRepository.kt, data/subscriptions/PaymentQuestions.kt
 * Bu dosyayı kullanan: uygulama kullanmıyor; cihaz/emülatör testi (androidTest).
 */
package com.eren.smartexpense.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.data.local.ExpenseDatabase
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class PaymentAnswersTest {

    private lateinit var database: ExpenseDatabase
    private lateinit var repository: RoomSubscriptionRepository
    private val december = YearMonth.of(2026, 12)
    private val today = december.atDay(20)
    private val rent = Subscription(
        id = 1, name = "Kira", amountInKurus = 1_500_000, category = Category.RENT, dayOfMonth = 18,
        askFirst = true, lastChargedMonth = "2026-11",
    )

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ExpenseDatabase::class.java).build()
        repository = RoomSubscriptionRepository(database)
    }

    @After
    fun tearDown() = database.close()

    private suspend fun expenses() = database.expenseDao().getAll().first()
    private suspend fun saved() = database.subscriptionDao().getById(1)!!

    @Test
    fun paidTwice_addsOneExpense_andUndoRemovesIt() = runBlocking {
        val loan = rent.copy(kind = PaymentKind.LOAN, remainingInstallments = 4)
        database.subscriptionDao().insert(loan)

        assertTrue(repository.markPaid(1, december, 1_400_000, today))
        assertFalse(repository.markPaid(1, december, null, today))

        val expense = expenses().single()
        assertEquals(1_400_000L, expense.amountInKurus)
        assertEquals(today, expense.date)
        assertEquals(3, saved().remainingInstallments)

        repository.undoAnswer(1, december)
        repository.undoAnswer(1, december)
        assertTrue(expenses().isEmpty())
        assertEquals(loan, saved())
    }

    @Test
    fun askedPayment_isNotChargedAutomatically() = runBlocking {
        database.subscriptionDao().insert(rent)
        repository.chargeDue(today)
        assertTrue(expenses().isEmpty())
    }

    @Test
    fun cardStatement_andSkippedMonth_addNoExpense() = runBlocking {
        database.subscriptionDao().insert(rent.copy(kind = PaymentKind.CARD_STATEMENT, amountInKurus = 0))
        database.subscriptionDao().insert(rent.copy(id = 2))
        assertTrue(repository.markPaid(1, december, null, today))
        assertTrue(repository.skipMonth(2, december, today))
        assertTrue(expenses().isEmpty())
        assertEquals("2026-12", saved().lastChargedMonth)
    }

    @Test
    fun snooze_thenPaySameDay_works() = runBlocking {
        database.subscriptionDao().insert(rent)
        repository.snoozePayment(1, today)
        assertEquals(today.plusDays(1), saved().snoozedUntil)
        assertTrue(repository.markPaid(1, december, null, today))
        assertEquals(null, saved().snoozedUntil)
    }

    @Test
    fun turningAskOn_startsFromTheCurrentMonth() = runBlocking {
        database.subscriptionDao().insert(rent.copy(askFirst = false, lastChargedMonth = "2026-01"))
        repository.update(rent.copy(lastChargedMonth = "2026-01"))
        // Gerçek bugüne göre: en fazla bir ay geriden başlar, 2026-02'den beri sorulmaz.
        assertTrue(saved().lastChargedMonth!! >= YearMonth.from(LocalDate.now()).minusMonths(1).toString())
    }
}
