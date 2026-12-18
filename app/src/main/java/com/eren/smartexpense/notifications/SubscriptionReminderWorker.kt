/*
 * SubscriptionReminderWorker.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Günde bir kez arka planda çalışır (WorkManager): (1) vakti gelen abonelikleri harcama olarak ekler
 *   (chargeDue), (2) kullanıcının seçtiği "kaç gün önce" (ve istenirse ödeme günü) kuralına uyanlar için bildirim
 *   gösterir. scheduleDailyReminders bu işi her gün kullanıcının seçtiği yerel saate (varsayılan 10:00) planlar.
 *
 * Ne işe yarar:
 *   Uygulama hiç açılmasa da abonelikler zamanında eklensin ve kullanıcı haberdar olsun.
 *   WorkManager: Android'in "bu işi garanti şekilde, uygun bir zamanda çalıştır" kütüphanesi; telefon yeniden
 *   başlasa da planı hatırlar. CoroutineWorker: işi suspend fonksiyon (doWork) içinde yazmamızı sağlar.
 *
 * Kullandığı dosyalar:
 *   - SmartExpenseApplication.kt / AppContainer.kt -> subscriptionRepository ve settingsRepository
 *   - data/subscriptions/UpcomingPayments.kt       -> paymentsToNotify (seçilen güne uyanlar)
 *   - notifications/ReminderNotifications.kt       -> postReminder
 *   - notifications/PaymentQuestionNotification.kt -> postPaymentQuestions ("Kira ödendi mi?")
 *
 * Bu dosyayı kullananlar:
 *   - SmartExpenseApplication.onCreate -> scheduleDailyReminders (kayıtlı saatle, plan varsa dokunmaz)
 *   - MainActivity (saat değişince)    -> scheduleDailyReminders(replaceExisting = true)
 *   - WorkManager                      -> doWork'ü çağırır
 *
 * Elle denemek için (emülatör): adb shell dumpsys jobscheduler | findstr smartexpense ile iş numarasını bulup
 *   adb shell cmd jobscheduler run -f com.eren.smartexpense <işNumarası>
 *   Bildirimler günde bir kez gösterilir (son gün SharedPreferences "reminder_prefs"te); tekrar denemek için
 *   uygulama verisini temizleyin.
 */
package com.eren.smartexpense.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.eren.smartexpense.SmartExpenseApplication
import com.eren.smartexpense.data.subscriptions.paymentsToNotify
import com.eren.smartexpense.data.subscriptions.questionsToNotify
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

private const val UNIQUE_WORK_NAME = "subscription_reminders"
private const val PREFS_NAME = "reminder_prefs"
private const val KEY_LAST_NOTIFIED_DATE = "last_notified_date"
private const val REMINDER_HOUR = 10

class SubscriptionReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as SmartExpenseApplication).container
        val today = LocalDate.now()

        // 1) Önce vakti gelenleri harcama olarak ekle (uygulama açılışındaki işin aynısı).
        container.subscriptionRepository.chargeDue(today)

        // 2) Bugün zaten bildirim gönderdiysek tekrar etme (iş elle ya da yeniden denemeyle iki kez çalışabilir).
        val prefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_LAST_NOTIFIED_DATE, null) == today.toString()) return Result.success()

        // Ayarları oku. Hatırlatmalar kapalıysa hiçbir şey göstermeyiz ve "bugün yapıldı" da yazmayız:
        // kullanıcı gün içinde tekrar açarsa aynı gün içindeki sonraki çalışmada bildirim yine çıkabilsin.
        val settings = container.settingsRepository.settings.first()
        if (!settings.remindersEnabled) return Result.success()

        // İzin yoksa göstermeyi atla ve "yapıldı" yazma: kullanıcı izni sonradan verirse sonraki çalışmada görür.
        if (!hasNotificationPermission(applicationContext)) return Result.success()

        val subscriptions = container.subscriptionRepository.subscriptions.first()
        val toNotify = paymentsToNotify(subscriptions, today, settings.remindDaysBefore, settings.remindOnDueDay)
        for (payment in toNotify) {
            postReminder(applicationContext, payment, settings.amountsHidden)
        }
        // 3) Günü gelmiş "Bana sor" ödemeleri: hepsi tek bildirimde ("Kira ödendi mi?" / "3 ödeme bekliyor").
        postPaymentQuestions(applicationContext, questionsToNotify(subscriptions, today), settings.amountsHidden)
        prefs.edit().putString(KEY_LAST_NOTIFIED_DATE, today.toString()).apply()
        return Result.success()
    }
}

// Bir sonraki hour:minute'a (yerel saat) kaç dakika var? Saat geçtiyse ya da tam şu an ise yarına göre.
internal fun minutesUntilNextReminder(now: LocalDateTime, hour: Int, minute: Int): Long {
    var next = now.toLocalDate().atTime(LocalTime.of(hour, minute))
    if (!next.isAfter(now)) next = next.plusDays(1)
    return Duration.between(now, next).toMinutes()
}

// KEEP: aynı adlı iş zaten planlıysa dokunma (her açılışta çağırsak da tek plan kalır, saati kaymaz).
// hour/minute: kullanıcının Bildirimler sayfasında seçtiği saat. replaceExisting = true: saat değişti, eski planı
// silip yeni saate göre kur (CANCEL_AND_REENQUEUE); false: plan zaten varsa dokunma (KEEP).
fun scheduleDailyReminders(
    context: Context,
    hour: Int = REMINDER_HOUR,
    minute: Int = 0,
    replaceExisting: Boolean = false,
) {
    val request = PeriodicWorkRequestBuilder<SubscriptionReminderWorker>(24, TimeUnit.HOURS)
        .setInitialDelay(minutesUntilNextReminder(LocalDateTime.now(), hour, minute), TimeUnit.MINUTES)
        .build()
    val policy = if (replaceExisting) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP
    WorkManager.getInstance(context).enqueueUniquePeriodicWork(UNIQUE_WORK_NAME, policy, request)
}
