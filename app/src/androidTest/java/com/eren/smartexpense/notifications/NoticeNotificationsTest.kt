/*
 * NoticeNotificationsTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Maaş bildirimindeki "Evet, yattı" ve "Geri al" düğmelerine gerçekten basar (gelir bir kez eklenir, sonra silinir),
 *   "Henüz değil"in yarına ertelediğini ve tutarlar gizliyken bildirimlerde tutar yazmadığını dener.
 *   Uygulamanın kendi veritabanını kullanır; eklediği deneme gelirini sonunda siler.
 *
 * Kullandığı dosyalar: notifications/NoticeNotifications.kt, AndroidManifest.xml (alıcı kaydı)
 * Bu dosyayı kullanan: uygulama kullanmıyor; cihaz/emülatör testi (androidTest).
 */
package com.eren.smartexpense.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.eren.smartexpense.R
import com.eren.smartexpense.SmartExpenseApplication
import com.eren.smartexpense.data.income.PendingIncome
import com.eren.smartexpense.data.income.pendingIncomes
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.RecurringIncome
import com.eren.smartexpense.ui.budget.LimitStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class NoticeNotificationsTest {

    private val app = ApplicationProvider.getApplicationContext<SmartExpenseApplication>()
    private val repository = app.container.incomeRepository
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val name = "Test Gelir ${System.nanoTime()}"
    private val today = LocalDate.now()

    @Before
    fun allowNotifications() {
        if (Build.VERSION.SDK_INT >= 33) {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(app.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    @After
    fun removeTestIncome() = runBlocking {
        testIncomes().forEach { repository.deleteOneTime(it) }
        repository.recurring.first().filter { it.name == name }.forEach { repository.deleteRecurring(it, today) }
        cancelIncomeQuestion(app)
    }

    private fun titles() = manager.activeNotifications.map { it.notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString() }

    private suspend fun waitForNotification(matches: (String) -> Boolean): Notification = withTimeout(10_000) {
        var found: Notification? = null
        while (found == null) {
            found = manager.activeNotifications.map { it.notification }
                .firstOrNull { matches(it.extras.getCharSequence(Notification.EXTRA_TITLE).toString()) }
            if (found == null) delay(100)
        }
        found
    }

    private suspend fun testIncomes() = repository.incomes.first().filter { it.name == name }

    private suspend fun pending(): List<PendingIncome> =
        pendingIncomes(repository.recurring.first(), today).filter { it.recurring.name == name }

    private suspend fun askAboutTestIncome(): Notification {
        repository.addRecurring(RecurringIncome(name = name, amountInKurus = 12_345, dayOfMonth = today.dayOfMonth), today)
        postIncomeQuestions(app, pending(), amountsHidden = true)
        return waitForNotification { it.contains("Test Gelir") }
    }

    @Test
    fun arrivedButton_addsIncome_andUndoBringsTheQuestionBack() = runBlocking {
        val asked = askAboutTestIncome()
        assertFalse(asked.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("123"))
        asked.actions[0].actionIntent.send()

        val added = waitForNotification { it == app.getString(R.string.notice_income_added, name) }
        assertEquals(1, testIncomes().size)
        assertEquals(0, pending().size)

        added.actions[0].actionIntent.send()
        withTimeout(10_000) { while (testIncomes().isNotEmpty()) delay(100) }
        assertEquals(1, pending().size)
    }

    @Test
    fun notYetButton_hidesUntilTomorrow() = runBlocking {
        askAboutTestIncome().actions[1].actionIntent.send()
        withTimeout(10_000) { while (pending().isNotEmpty()) delay(100) }
        assertEquals(0, testIncomes().size)
        val tomorrow = pendingIncomes(repository.recurring.first(), today.plusDays(1)).filter { it.recurring.name == name }
        assertEquals(1, tomorrow.size)
    }

    @Test
    fun budgetAndSummary_showAmountsOnlyWhenNotHidden() = runBlocking {
        val alert = BudgetAlert(Category.TRANSPORT, 150_000, 140_000, LimitStatus.NEAR)
        val summary = MonthSummary(YearMonth.of(2026, 11), 500_000, -82_000, Category.GROCERY)
        for (hidden in listOf(true, false)) {
            manager.cancelAll()
            postBudgetAlerts(app, listOf(alert), hidden)
            postMonthSummary(app, summary, hidden)
            withTimeout(10_000) { while (titles().size < 2) delay(100) }
            val texts = manager.activeNotifications.joinToString { it.notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString() }
            assertEquals(!hidden, texts.contains("820"))
            assertEquals(!hidden, texts.contains("100"))
            assertEquals(true, texts.contains("93"))
        }
    }
}
