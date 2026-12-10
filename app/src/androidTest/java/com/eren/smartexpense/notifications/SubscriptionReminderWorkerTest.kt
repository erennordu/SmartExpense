/*
 * SubscriptionReminderWorkerTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Günlük hatırlatma işini (SubscriptionReminderWorker) sabah 10:00'ı beklemeden telefonda bir kez çalıştırır ve
 *   başarıyla bittiğini kontrol eder. TestListenableWorkerBuilder: WorkManager'ın test aracı; işi zamanlamadan,
 *   doğrudan çağırır.
 * Neden: WorkManager zamanı gelmemiş bir işi adb ile zorlasak da çalıştırmıyor; bildirimin gerçekten çıktığını
 *   görmek için tek yol işi testten çağırmak.
 * Not: "bugün bildirim gönderildi" işaretini (reminder_prefs) önce silip sonra eski haline getiriyoruz; böylece test
 *   uygulamanın gerçek günlük davranışını bozmaz.
 */
package com.eren.smartexpense.notifications

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import com.eren.smartexpense.SmartExpenseApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SubscriptionReminderWorkerTest {

    @Test
    fun worker_runsAndSucceeds() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("reminder_prefs", Context.MODE_PRIVATE)
        val saved = prefs.getString("last_notified_date", null)
        prefs.edit().remove("last_notified_date").commit()
        try {
            val worker = TestListenableWorkerBuilder<SubscriptionReminderWorker>(context).build()
            assertEquals(ListenableWorker.Result.success(), worker.doWork())
        } finally {
            prefs.edit().apply { if (saved == null) remove("last_notified_date") else putString("last_notified_date", saved) }.commit()
        }
    }

    // Aynı gün ikinci çalışma: işaret zaten bugüne yazılı olduğundan bildirim göndermez ve işareti değiştirmez.
    @Test
    fun worker_secondRunSameDay_postsNothing() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("reminder_prefs", Context.MODE_PRIVATE)
        val saved = prefs.getString("last_notified_date", null)
        prefs.edit().remove("last_notified_date").commit()
        try {
            val worker = TestListenableWorkerBuilder<SubscriptionReminderWorker>(context).build()
            assertEquals(ListenableWorker.Result.success(), worker.doWork())
            val afterFirst = prefs.getString("last_notified_date", null)

            val second = TestListenableWorkerBuilder<SubscriptionReminderWorker>(context).build()
            assertEquals(ListenableWorker.Result.success(), second.doWork())
            assertEquals(afterFirst, prefs.getString("last_notified_date", null))
        } finally {
            prefs.edit().apply { if (saved == null) remove("last_notified_date") else putString("last_notified_date", saved) }.commit()
        }
    }

    // Hatırlatmalar kapalıyken iş başarıyla biter ama "bugün yapıldı" işareti yazılmaz.
    @Test
    fun worker_disabled_doesNotMarkDay() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settingsRepository = (context.applicationContext as SmartExpenseApplication).container.settingsRepository
        val wasEnabled = settingsRepository.settings.first().remindersEnabled
        val prefs = context.getSharedPreferences("reminder_prefs", Context.MODE_PRIVATE)
        val saved = prefs.getString("last_notified_date", null)
        prefs.edit().remove("last_notified_date").commit()
        try {
            settingsRepository.setRemindersEnabled(false)
            val worker = TestListenableWorkerBuilder<SubscriptionReminderWorker>(context).build()
            assertEquals(ListenableWorker.Result.success(), worker.doWork())
            assertNull(prefs.getString("last_notified_date", null))
        } finally {
            settingsRepository.setRemindersEnabled(wasEnabled)
            prefs.edit().apply { if (saved == null) remove("last_notified_date") else putString("last_notified_date", saved) }.commit()
        }
    }
}
