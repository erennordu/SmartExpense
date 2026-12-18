/*
 * NoticeNotifications.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ödeme dışındaki üç bildirimi kurar ve gösterir:
 *     postIncomeQuestions  -> "Maaşın yattı mı?"; tek gelirde "Evet, yattı" / "Henüz değil" düğmeli
 *     postBudgetAlerts     -> "Ulaşım sınırına yaklaştın" / "... aştın"
 *     postMonthSummary     -> "Aralık özeti hazır"
 *     IncomeActionReceiver -> maaş bildiriminin düğmelerini dinler, cevabı veritabanına yazdırır
 *
 * Ne işe yarar:
 *   Kullanıcı maaşını uygulamayı açmadan onaylar; bütçesini ay bitmeden görür. Ana sayfadaki maaş kartı da
 *   IncomeRepository.confirm'i çağırır: hangisinden cevaplanırsa cevaplansın gelir bir kez eklenir.
 *
 * Kullandığı dosyalar:
 *   - notifications/NoticeRules.kt                 -> BudgetAlert, MonthSummary
 *   - notifications/PaymentQuestionNotification.kt -> baseNotification, showNotification (ortak kurulum)
 *   - ui/home/HomeIncomeConfirmCard.kt             -> incomeQuestion (kartla aynı cümle)
 *   - data/IncomeRepository.kt                     -> confirm, snooze, deleteOneTime (geri al)
 *   - AndroidManifest.xml                          -> IncomeActionReceiver kaydı (exported=false)
 *
 * Bu dosyayı kullananlar:
 *   - notifications/SubscriptionReminderWorker.kt -> günde bir kez
 *   - ui/home/HomeViewModel.kt                    -> cancelIncomeQuestion (kartta cevap verilince)
 */
package com.eren.smartexpense.notifications

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.eren.smartexpense.R
import com.eren.smartexpense.SmartExpenseApplication
import com.eren.smartexpense.data.income.PendingIncome
import com.eren.smartexpense.data.income.pendingIncomes
import com.eren.smartexpense.ui.budget.LimitStatus
import com.eren.smartexpense.ui.home.incomeQuestion
import com.eren.smartexpense.ui.util.appLocale
import com.eren.smartexpense.ui.util.formatAmountShort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import kotlin.math.abs

private const val INCOME_NOTIFICATION_ID = 7002
private const val BUDGET_NOTIFICATION_ID = 7003
private const val SUMMARY_NOTIFICATION_ID = 7004

private const val ACTION_ARRIVED = "com.eren.smartexpense.INCOME_ARRIVED"
private const val ACTION_NOT_YET = "com.eren.smartexpense.INCOME_NOT_YET"
private const val ACTION_UNDO = "com.eren.smartexpense.INCOME_UNDO"
private const val EXTRA_ID = "income_id"
private const val EXTRA_MONTH = "income_month"

// --- Maaş ---

fun cancelIncomeQuestion(context: Context) = NotificationManagerCompat.from(context).cancel(INCOME_NOTIFICATION_ID)

private fun questionText(context: Context, pending: PendingIncome): String {
    val (textRes, args) = incomeQuestion(pending, YearMonth.now(), appLocale())
    return context.getString(textRes, *args.toTypedArray())
}

fun postIncomeQuestions(context: Context, incomes: List<PendingIncome>, amountsHidden: Boolean) {
    if (incomes.isEmpty()) return
    val builder = baseNotification(context, NOTICE_CHANNEL_ID)
    val single = incomes.singleOrNull()
    if (single != null) {
        val text = if (amountsHidden) {
            context.getString(R.string.notice_income_text_hidden)
        } else {
            context.getString(R.string.notice_income_text, formatAmountShort(single.recurring.amountInKurus))
        }
        builder
            .setContentTitle(questionText(context, single))
            .setContentText(text)
            .addAction(0, context.getString(R.string.income_confirm_yes), incomeIntent(context, ACTION_ARRIVED, single.recurring.id, single.month))
            .addAction(0, context.getString(R.string.income_confirm_snooze), incomeIntent(context, ACTION_NOT_YET, single.recurring.id, single.month))
    } else {
        val lines = NotificationCompat.InboxStyle()
        incomes.forEach { lines.addLine(questionText(context, it)) }
        builder
            .setContentTitle(context.resources.getQuantityString(R.plurals.notice_incomes_waiting, incomes.size, incomes.size))
            .setContentText(incomes.joinToString { it.recurring.name })
            .setStyle(lines)
    }
    showNotification(context, INCOME_NOTIFICATION_ID, builder)
}

private fun incomeIntent(context: Context, action: String, id: Long, month: YearMonth): PendingIntent =
    PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, IncomeActionReceiver::class.java)
            .setAction(action)
            .putExtra(EXTRA_ID, id)
            .putExtra(EXTRA_MONTH, month.toString()),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

class IncomeActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ID, -1L)
        val month = intent.getStringExtra(EXTRA_MONTH)?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
        if (id < 0 || month == null) return
        val app = context.applicationContext as SmartExpenseApplication
        // goAsync: veritabanı işi bitene kadar Android süreci kapatmasın (PaymentActionReceiver ile aynı kalıp).
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                answer(app, intent.action, id, month)
            } finally {
                result.finish()
            }
        }
    }

    private suspend fun answer(app: SmartExpenseApplication, action: String?, id: Long, month: YearMonth) {
        val repository = app.container.incomeRepository
        cancelIncomeQuestion(app)
        when (action) {
            ACTION_NOT_YET -> repository.snooze(id, LocalDate.now())
            ACTION_UNDO -> {
                // Onayın eklediği asıl satır silinir; deleteOneTime o ayı yeniden "bekliyor" yapar, kart geri gelir.
                repository.incomes.first()
                    .firstOrNull { it.recurringId == id && !it.isExtra && YearMonth.from(it.date) == month }
                    ?.let { repository.deleteOneTime(it) }
            }
            ACTION_ARRIVED -> {
                // Uygulamada zaten cevaplandıysa ya da gelir silindiyse hiçbir şey yapılmaz.
                val pending = pendingIncomes(repository.recurring.first(), LocalDate.now())
                    .firstOrNull { it.recurring.id == id && it.month == month } ?: return
                repository.confirm(id, month)
                showNotification(
                    app,
                    INCOME_NOTIFICATION_ID,
                    baseNotification(app, NOTICE_CHANNEL_ID)
                        .setContentTitle(app.getString(R.string.notice_income_added, pending.recurring.name))
                        .setTimeoutAfter(UNDO_VISIBLE_MS)
                        .setSilent(true)
                        .addAction(0, app.getString(R.string.payment_undo), incomeIntent(app, ACTION_UNDO, id, month)),
                )
            }
        }
    }
}

// --- Bütçe ---

private fun alertTitle(context: Context, alert: BudgetAlert): String {
    val over = alert.status == LimitStatus.OVER
    val category = alert.category
        ?: return context.getString(if (over) R.string.notice_budget_over_title else R.string.notice_budget_near_title)
    return context.getString(
        if (over) R.string.notice_limit_over_title else R.string.notice_limit_near_title,
        context.getString(category.labelRes),
    )
}

private fun alertText(context: Context, alert: BudgetAlert, amountsHidden: Boolean): String {
    val difference = formatAmountShort(abs(alert.limitInKurus - alert.spentInKurus))
    val limit = formatAmountShort(alert.limitInKurus)
    return when {
        alert.status == LimitStatus.OVER && amountsHidden -> context.getString(R.string.notice_limit_over_text_hidden)
        alert.status == LimitStatus.OVER -> context.getString(R.string.notice_limit_over_text, limit, difference)
        amountsHidden -> context.getString(R.string.notice_limit_near_text_hidden, alert.percent)
        else -> context.getString(R.string.notice_limit_near_text, limit, alert.percent, difference)
    }
}

// Aynı gün birden çok sınır varsa tek bildirimde listelenir; telefon art arda ötmez.
fun postBudgetAlerts(context: Context, alerts: List<BudgetAlert>, amountsHidden: Boolean) {
    if (alerts.isEmpty()) return
    val builder = baseNotification(context, NOTICE_CHANNEL_ID)
    val single = alerts.singleOrNull()
    if (single != null) {
        builder.setContentTitle(alertTitle(context, single)).setContentText(alertText(context, single, amountsHidden))
    } else {
        val lines = NotificationCompat.InboxStyle()
        alerts.forEach { lines.addLine(alertTitle(context, it)) }
        builder
            .setContentTitle(context.resources.getQuantityString(R.plurals.notice_budget_many, alerts.size, alerts.size))
            .setContentText(alertTitle(context, alerts.first()))
            .setStyle(lines)
    }
    showNotification(context, BUDGET_NOTIFICATION_ID, builder)
}

// --- Ay sonu özeti ---

fun postMonthSummary(context: Context, summary: MonthSummary, amountsHidden: Boolean) {
    val difference = summary.differenceInKurus
    val change = when {
        difference == null && amountsHidden -> null
        difference == null -> context.getString(R.string.notice_summary_total, formatAmountShort(summary.totalInKurus))
        difference == 0L -> context.getString(R.string.notice_summary_same)
        amountsHidden -> context.getString(if (difference < 0) R.string.notice_summary_less_hidden else R.string.notice_summary_more_hidden)
        else -> context.getString(
            if (difference < 0) R.string.notice_summary_less else R.string.notice_summary_more,
            formatAmountShort(abs(difference)),
        )
    }
    val top = context.getString(R.string.notice_summary_top, context.getString(summary.topCategory.labelRes))
    val text = listOfNotNull(change, top).joinToString(" ")
    val monthName = summary.month.month.getDisplayName(TextStyle.FULL_STANDALONE, appLocale())
    showNotification(
        context,
        SUMMARY_NOTIFICATION_ID,
        baseNotification(context, NOTICE_CHANNEL_ID)
            .setContentTitle(context.getString(R.string.notice_summary_title, monthName))
            .setContentText(text)
            // BigTextStyle: uzun yazı kesilmesin, bildirim açılınca tamamı görünsün.
            .setStyle(NotificationCompat.BigTextStyle().bigText(text)),
    )
}
