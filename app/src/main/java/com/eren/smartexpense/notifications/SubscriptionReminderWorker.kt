/*
 * SubscriptionReminderWorker.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Günde bir kez arka planda çalışır (WorkManager): (1) vakti gelen abonelikleri harcama olarak ekler
 *   (chargeDue), (2) kullanıcının seçtiği "kaç gün önce" (ve istenirse ödeme günü) kuralına uyanlar için bildirim
 *   gösterir, (3) maaş sorusunu, bütçe uyarısını ve (açıksa) ay sonu özetini gönderir. scheduleDailyReminders bu işi her gün kullanıcının seçtiği yerel saate (varsayılan 10:00) planlar.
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
 *   - notifications/NoticeRules.kt                 -> maaş, bütçe ve özet kuralları
 *   - notifications/NoticeNotifications.kt         -> bu üç bildirimi gösterir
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
import android.content.SharedPreferences
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.eren.smartexpense.AppContainer
import com.eren.smartexpense.SmartExpenseApplication
import com.eren.smartexpense.data.settings.AppSettings
import com.eren.smartexpense.data.subscriptions.paymentsToNotify
import com.eren.smartexpense.data.subscriptions.questionsToNotify
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.util.concurrent.TimeUnit

private const val UNIQUE_WORK_NAME = "subscription_reminders"
private const val PREFS_NAME = "reminder_prefs"
private const val KEY_LAST_NOTIFIED_DATE = "last_notified_date"
private const val KEY_LAST_INCOME_DATE = "last_income_date"
private const val KEY_BUDGET_TOLD = "budget_told_"
private const val KEY_LAST_SUMMARY_MONTH = "last_summary_month"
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

        // 2) İzin yoksa hiçbir şey gösterme ve "yapıldı" yazma: izin sonradan verilirse sonraki çalışmada görünür.
        if (!hasNotificationPermission(applicationContext)) return Result.success()
        val settings = container.settingsRepository.settings.first()
        val prefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // 3) Her bildirim türünün kendi anahtarı (Bildirimler sayfası) ve kendi "haber verildi" işareti var:
        // biri kapalıyken diğerleri etkilenmez.
        if (settings.remindersEnabled) notifyPayments(container, settings, prefs, today)
        if (settings.incomeNotices) notifyIncomes(container, settings, prefs, today)
        if (settings.budgetNotices) notifyBudget(container, settings, prefs, today)
        if (settings.monthSummaryNotice) notifyMonthSummary(container, settings, prefs, today)
        return Result.success()
    }

    // Yaklaşan ödemeler ve günü gelmiş "Bana sor" ödemeleri. Günde bir kez: iş iki kez çalışırsa tekrar etmez.
    private suspend fun notifyPayments(container: AppContainer, settings: AppSettings, prefs: SharedPreferences, today: LocalDate) {
        if (prefs.getString(KEY_LAST_NOTIFIED_DATE, null) == today.toString()) return
        val subscriptions = container.subscriptionRepository.subscriptions.first()
        for (payment in paymentsToNotify(subscriptions, today, settings.remindDaysBefore, settings.remindOnDueDay)) {
            postReminder(applicationContext, payment, settings.amountsHidden)
        }
        // Hepsi tek bildirimde ("Kira ödendi mi?" / "3 ödeme bekliyor").
        postPaymentQuestions(
            applicationContext,
            questionsToNotify(subscriptions, today, includeLate = settings.remindLatePayments),
            settings.amountsHidden,
        )
        prefs.edit().putString(KEY_LAST_NOTIFIED_DATE, today.toString()).apply()
    }

    // "Maaşın yattı mı?" Günde bir kez.
    private suspend fun notifyIncomes(container: AppContainer, settings: AppSettings, prefs: SharedPreferences, today: LocalDate) {
        if (prefs.getString(KEY_LAST_INCOME_DATE, null) == today.toString()) return
        val questions = incomeQuestionsToNotify(container.incomeRepository.recurring.first(), today)
        postIncomeQuestions(applicationContext, questions, settings.amountsHidden)
        prefs.edit().putString(KEY_LAST_INCOME_DATE, today.toString()).apply()
    }

    // Her sınır için "yaklaştın" ve "aştın" ayda birer kez; ne dendiği "budget_told_GROCERY" gibi anahtarlarda durur.
    private suspend fun notifyBudget(container: AppContainer, settings: AppSettings, prefs: SharedPreferences, today: LocalDate) {
        val month = YearMonth.from(today)
        val alerts = budgetAlerts(container.expenseRepository.expenses.first(), settings.monthlyBudgetInKurus, settings.categoryLimits, month)
        val marks = alerts.mapNotNull { alert -> prefs.getString(KEY_BUDGET_TOLD + alert.key, null)?.let { alert.key to it } }.toMap()
        val fresh = newBudgetAlerts(alerts, marks, month)
        postBudgetAlerts(applicationContext, fresh, settings.amountsHidden)
        prefs.edit().apply { fresh.forEach { putString(KEY_BUDGET_TOLD + it.key, it.mark(month)) } }.apply()
    }

    // Biten ayın özeti, yeni ayın ilk günlerinde bir kez.
    private suspend fun notifyMonthSummary(container: AppContainer, settings: AppSettings, prefs: SharedPreferences, today: LocalDate) {
        val lastSent = prefs.getString(KEY_LAST_SUMMARY_MONTH, null)
        val summary = monthSummaryToNotify(container.expenseRepository.expenses.first(), today, lastSent) ?: return
        postMonthSummary(applicationContext, summary, settings.amountsHidden)
        prefs.edit().putString(KEY_LAST_SUMMARY_MONTH, summary.month.toString()).apply()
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
