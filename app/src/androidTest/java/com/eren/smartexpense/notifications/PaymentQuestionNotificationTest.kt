/*
 * PaymentQuestionNotificationTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Bildirimdeki "Ödedim" düğmesine gerçekten basar: harcama bir kez eklenir, ardından gelen bildirimdeki
 *   "Geri al" onu siler. Uygulamanın kendi veritabanını kullanır; eklediği deneme ödemesini sonunda siler,
 *   kullanıcının harcamalarına dokunmaz.
 *
 * Kullandığı dosyalar: notifications/PaymentQuestionNotification.kt, AndroidManifest.xml (alıcı kaydı)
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
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.subscriptions.pendingPayments
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class PaymentQuestionNotificationTest {

    private val app = ApplicationProvider.getApplicationContext<SmartExpenseApplication>()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val name = "Test Kira ${System.nanoTime()}"

    @Before
    fun allowNotifications() {
        // Bildirim izni Android 13'te (API 33) geldi; daha eskisinde istenmez.
        if (Build.VERSION.SDK_INT >= 33) {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(app.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private suspend fun waitForNotification(title: String): Notification = withTimeout(10_000) {
        var found: Notification? = null
        while (found == null) {
            found = manager.activeNotifications.map { it.notification }
                .firstOrNull { it.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() == title }
            if (found == null) delay(100)
        }
        found
    }

    private suspend fun testExpenses() = app.container.expenseRepository.expenses.first().filter { it.storeName == name }

    @Test
    fun paidButton_addsExpense_andUndoRemovesIt() = runBlocking {
        val repository = app.container.subscriptionRepository
        val today = LocalDate.now()
        repository.add(
            Subscription(name = name, amountInKurus = 12_345, category = Category.RENT, dayOfMonth = today.dayOfMonth, askFirst = true),
            today,
        )
        val saved = repository.subscriptions.first().first { it.name == name }
        try {
            val question = pendingPayments(repository.subscriptions.first(), today).filter { it.payment.id == saved.id }
            postPaymentQuestions(app, question, amountsHidden = true)

            val asked = waitForNotification(app.getString(R.string.payment_question, name))
            assertFalse(asked.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("123"))
            asked.actions[0].actionIntent.send()

            val added = waitForNotification(app.getString(R.string.payment_added_message, name))
            assertTrue(testExpenses().size == 1)
            added.actions[0].actionIntent.send()
            withTimeout(10_000) { while (testExpenses().isNotEmpty()) delay(100) }
        } finally {
            testExpenses().forEach { app.container.expenseRepository.deleteExpense(it) }
            repository.subscriptions.first().firstOrNull { it.id == saved.id }?.let { repository.delete(it) }
            cancelPaymentQuestion(app)
        }
    }
}
