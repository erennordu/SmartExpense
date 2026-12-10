/*
 * ReminderNotifications.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ödeme hatırlatma bildirimlerinin her şeyini yapar:
 *     createReminderChannel      -> bildirim kanalını oluşturur
 *     hasNotificationPermission  -> bildirim izni var mı?
 *     postReminder               -> tek bir yaklaşan ödeme için bildirimi kurar ve gösterir
 *
 * Ne işe yarar:
 *   Kullanıcı uygulamayı açmasa da "Netflix ödemesi 3 gün sonra" ya da "bugün" bildirimini görsün.
 *   Bildirim kanalı (channel): Android 8+ her bildirimin bir kanala ait olmasını ister; kullanıcı Ayarlar'dan
 *   kanalı tek tek kapatabilir. Android 13+ ayrıca POST_NOTIFICATIONS iznini çalışma anında ister.
 *
 * Kullandığı dosyalar:
 *   - data/subscriptions/UpcomingPayments.kt -> UpcomingPayment (hangi abonelik, hangi gün, kaç gün kaldı)
 *   - ui/util/Formatters.kt                  -> tarih ("15 Aralık") ve tutar ("₺149,99") biçimi
 *   - res/values/strings_notifications.xml   -> bildirim metinleri
 *   - res/drawable/ic_notification.xml       -> küçük simge
 *   - MainActivity.kt                        -> bildirime dokununca açılır
 *
 * Bu dosyayı kullananlar:
 *   - SmartExpenseApplication.kt    -> açılışta createReminderChannel
 *   - SubscriptionReminderWorker.kt -> günlük işte postReminder
 */
package com.eren.smartexpense.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.eren.smartexpense.MainActivity
import com.eren.smartexpense.R
import com.eren.smartexpense.data.subscriptions.UpcomingPayment
import com.eren.smartexpense.ui.util.formatAmount
import com.eren.smartexpense.ui.util.formatDayMonth

const val REMINDER_CHANNEL_ID = "payment_reminders"

// Kanal Android 8 (API 26) ve üstünde var; minSdk 26 olduğu için sürüm kontrolü gerekmez.
// Aynı kanalı tekrar oluşturmak zararsız (var olanı değiştirmez), o yüzden her açılışta çağrılabilir.
fun createReminderChannel(context: Context) {
    val channel = NotificationChannel(
        REMINDER_CHANNEL_ID,
        context.getString(R.string.reminder_channel_name),
        NotificationManager.IMPORTANCE_DEFAULT,
    ).apply {
        description = context.getString(R.string.reminder_channel_description)
    }
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
}

// Android 13 (API 33) ve sonrasında POST_NOTIFICATIONS izni verilmiş olmalı. Her sürümde kullanıcı uygulamanın
// bildirimlerini telefon ayarlarından tamamen kapatmış da olabilir: areNotificationsEnabled bunu da yakalar
// (Android 12 ve öncesinde izin yok ama bu kapatma var).
fun hasNotificationPermission(context: Context): Boolean {
    val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
}

// amountsHidden: göz ikonuyla tutarlar gizliyse bildirimde de tutar yazılmaz (kilit ekranında görünür).
// daysLeft == 0 -> "bugün" bildirimi; diğer durum -> "N gün sonra" bildirimi (N = kullanıcının seçtiği gün sayısı).
fun postReminder(context: Context, payment: UpcomingPayment, amountsHidden: Boolean) {
    if (!hasNotificationPermission(context)) return
    createReminderChannel(context)

    val name = payment.subscription.name
    val title: String
    val text: String
    if (payment.daysLeft == 0) {
        title = context.getString(R.string.reminder_today_title, name)
        text = if (amountsHidden) {
            context.getString(R.string.reminder_today_text_hidden)
        } else {
            context.getString(R.string.reminder_today_text, name)
        }
    } else {
        val date = formatDayMonth(payment.date)
        // plurals: sayıya göre doğru çoğul biçimi seçen kaynak ("1 day" / "3 days"). Türkçede biçim aynıdır.
        title = context.resources.getQuantityString(R.plurals.reminder_soon_title_days, payment.daysLeft, name, payment.daysLeft)
        text = if (amountsHidden) {
            context.getString(R.string.reminder_soon_text_hidden, date)
        } else {
            context.getString(R.string.reminder_soon_text, date, formatAmount(payment.subscription.amountInKurus))
        }
    }

    // PendingIntent: "bildirime dokunulunca bunu yap" diye Android'e bırakılan hazır niyet.
    // FLAG_IMMUTABLE: başka uygulama içeriğini değiştiremesin (Android 12+ zorunlu).
    val openApp = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    val notification = NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(title)
        .setContentText(text)
        .setContentIntent(openApp)
        .setAutoCancel(true)
        .build()

    // Kimlik: abonelik + ödeme günü. Aynı ödeme için tekrar çalışırsa yenisini eklemez, aynısını günceller.
    val id = (payment.subscription.id * 100_003L + payment.date.toEpochDay()).toInt()
    // İzni yukarıda kendimiz kontrol ettik; Lint bunu göremediği için uyarıyı bastırıyoruz.
    @Suppress("MissingPermission")
    NotificationManagerCompat.from(context).notify(id, notification)
}
