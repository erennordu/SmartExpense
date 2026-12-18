/*
 * PaymentQuestionNotification.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "Kira ödendi mi?" bildirimini gösterir ve düğmelerini dinler:
 *     postPaymentQuestions  -> tek ödeme: "Ödedim" / "Yarın hatırlat" düğmeli; birden çok: tek bildirimde liste
 *     cancelPaymentQuestion -> uygulamada cevap verilince bildirimi kaldırır
 *     PaymentActionReceiver -> düğmeye basılınca Android'in çağırdığı sınıf; cevabı veritabanına yazdırır
 *
 * Ne işe yarar:
 *   Kullanıcı uygulamayı açmadan ödemesini işaretler. BroadcastReceiver: ekranı olmayan, bir "haber" (Intent)
 *   gelince kısa bir iş yapıp kapanan Android parçası. Bildirim düğmeleri ona haber yollar.
 *
 * Kullandığı dosyalar:
 *   - data/subscriptions/PaymentQuestions.kt -> PendingPayment
 *   - data/SubscriptionRepository.kt         -> markPaid, snoozePayment, undoAnswer
 *   - notifications/ReminderNotifications.kt -> kanal, izin kontrolü
 *   - AndroidManifest.xml                    -> PaymentActionReceiver kaydı (exported=false: başka uygulama çağıramaz)
 *
 * Bu dosyayı kullananlar:
 *   - notifications/SubscriptionReminderWorker.kt -> günde bir kez postPaymentQuestions
 *   - notifications/NoticeNotifications.kt        -> baseNotification, showNotification (ortak kurulum)
 *   - ui/payments/PaymentsViewModel.kt            -> cancelPaymentQuestion
 */
package com.eren.smartexpense.notifications

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.eren.smartexpense.MainActivity
import com.eren.smartexpense.R
import com.eren.smartexpense.SmartExpenseApplication
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.subscriptions.PendingPayment
import com.eren.smartexpense.ui.util.formatAmountShort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

// Tek kimlik: yeni soru eskisinin yerine geçer, telefonda aynı anda en fazla bir soru bildirimi durur.
private const val QUESTION_NOTIFICATION_ID = 7001

private const val ACTION_PAID = "com.eren.smartexpense.PAYMENT_PAID"
private const val ACTION_TOMORROW = "com.eren.smartexpense.PAYMENT_TOMORROW"
private const val ACTION_UNDO = "com.eren.smartexpense.PAYMENT_UNDO"
private const val EXTRA_ID = "payment_id"
private const val EXTRA_MONTH = "payment_month"

// "Kira ödendi · GERİ AL" bildirimi bu süre sonunda kendiliğinden kapanır.
internal const val UNDO_VISIBLE_MS = 60_000L

fun cancelPaymentQuestion(context: Context) = NotificationManagerCompat.from(context).cancel(QUESTION_NOTIFICATION_ID)

private fun lateText(context: Context, p: PendingPayment): String =
    if (p.daysLate == 0) {
        context.getString(R.string.payment_due_today)
    } else {
        context.resources.getQuantityString(R.plurals.payment_days_late, p.daysLate, p.daysLate)
    }

// amountsHidden: tutarlar gizliyse bildirimde de yazılmaz (kilit ekranında başkası görebilir).
fun postPaymentQuestions(context: Context, payments: List<PendingPayment>, amountsHidden: Boolean) {
    if (payments.isEmpty() || !hasNotificationPermission(context)) return

    fun line(p: PendingPayment): String {
        val showAmount = !amountsHidden && p.payment.kind != PaymentKind.CARD_STATEMENT && !p.payment.amountVaries
        return lateText(context, p) + if (showAmount) " · " + formatAmountShort(p.payment.amountInKurus) else ""
    }

    val single = payments.singleOrNull()
    val builder = baseNotification(context)
    if (single != null) {
        builder
            .setContentTitle(context.getString(R.string.payment_question, single.payment.name))
            .setContentText(line(single))
        // Tutarı değişen faturada tutar bildirimden yazılamaz; bildirime dokununca ana sayfadaki kart sorar.
        if (!single.payment.amountVaries) {
            builder.addAction(0, context.getString(R.string.payment_paid), actionIntent(context, ACTION_PAID, single.payment.id, single.month))
        }
        builder.addAction(0, context.getString(R.string.payment_remind_tomorrow), actionIntent(context, ACTION_TOMORROW, single.payment.id, single.month))
    } else {
        // InboxStyle: bildirim açılınca her ödeme ayrı satırda.
        val style = NotificationCompat.InboxStyle()
        payments.forEach { style.addLine(it.payment.name + " · " + line(it)) }
        builder
            .setContentTitle(context.resources.getQuantityString(R.plurals.payments_waiting, payments.size, payments.size))
            .setContentText(payments.joinToString { it.payment.name })
            .setStyle(style)
    }
    showNotification(context, QUESTION_NOTIFICATION_ID, builder)
}

// Bütün bildirimlerin ortak kurulumu: simge, dokununca uygulamayı aç, dokununca kapan.
internal fun baseNotification(context: Context, channelId: String = REMINDER_CHANNEL_ID): NotificationCompat.Builder {
    createReminderChannel(context)
    val openApp = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    return NotificationCompat.Builder(context, channelId)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentIntent(openApp)
        .setAutoCancel(true)
}

// İzin hasNotificationPermission ile bakıldı; Lint bunu göremediği için uyarı bastırılır.
@SuppressLint("MissingPermission")
internal fun showNotification(context: Context, id: Int, builder: NotificationCompat.Builder) {
    if (hasNotificationPermission(context)) {
        NotificationManagerCompat.from(context).notify(id, builder.build())
    }
}

// Android iki PendingIntent'i action'larına bakarak ayırır, ek bilgilere (extra) bakmaz. Aynı anda tek soru
// gösterildiği için UPDATE_CURRENT ile ek bilgiler yeni ödemeninkiyle değişir.
private fun actionIntent(context: Context, action: String, id: Long, month: YearMonth): PendingIntent =
    PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, PaymentActionReceiver::class.java)
            .setAction(action)
            .putExtra(EXTRA_ID, id)
            .putExtra(EXTRA_MONTH, month.toString()),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

class PaymentActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ID, -1L)
        val month = intent.getStringExtra(EXTRA_MONTH)?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
        if (id < 0 || month == null) return
        val app = context.applicationContext as SmartExpenseApplication
        // goAsync: onReceive hemen bitmeli; veritabanı işi sürerken Android süreci kapatmasın diye süre ister.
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
        val repository = app.container.subscriptionRepository
        cancelPaymentQuestion(app)
        when (action) {
            ACTION_TOMORROW -> repository.snoozePayment(id, LocalDate.now())
            ACTION_UNDO -> repository.undoAnswer(id, month)
            ACTION_PAID -> {
                val payment = repository.subscriptions.first().firstOrNull { it.id == id } ?: return
                // false: uygulamada zaten cevaplanmış; ikinci kez eklenmedi, bildirim de çıkmaz.
                if (!repository.markPaid(id, month, null, LocalDate.now())) return
                val message = if (payment.kind == PaymentKind.CARD_STATEMENT) R.string.payment_marked_message else R.string.payment_added_message
                showNotification(
                    app,
                    QUESTION_NOTIFICATION_ID,
                    baseNotification(app)
                        .setContentTitle(app.getString(message, payment.name))
                        .setTimeoutAfter(UNDO_VISIBLE_MS)
                        .setSilent(true)
                        .addAction(0, app.getString(R.string.payment_undo), actionIntent(app, ACTION_UNDO, id, month)),
                )
            }
        }
    }
}
