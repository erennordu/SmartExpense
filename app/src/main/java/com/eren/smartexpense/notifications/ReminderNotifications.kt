/*
 * ReminderNotifications.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ödeme hatırlatma bildirimlerinin her şeyini yapar:
 *     createReminderChannel      -> bildirim kanalını oluşturur
 *     hasNotificationPermission  -> bildirim izni var mı?
 *     reminderTextIds            -> hangi ödeme türü için hangi metin kaynağı seçilecek (saf, test edilebilir)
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
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.subscriptions.UpcomingPayment
import com.eren.smartexpense.ui.util.formatAmount
import com.eren.smartexpense.ui.util.formatDayMonth

const val REMINDER_CHANNEL_ID = "payment_reminders"

// Maaş, bütçe ve ay sonu özeti ayrı kanalda: kullanıcı telefon ayarlarından ödemelere dokunmadan kapatabilir.
const val NOTICE_CHANNEL_ID = "income_budget_notices"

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
    val notices = NotificationChannel(
        NOTICE_CHANNEL_ID,
        context.getString(R.string.notice_channel_name),
        NotificationManager.IMPORTANCE_DEFAULT,
    ).apply {
        description = context.getString(R.string.notice_channel_description)
    }
    context.getSystemService(NotificationManager::class.java).createNotificationChannels(listOf(channel, notices))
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

// Bildirimde hangi metin kaynaklarının hangi değerlerle kullanılacağı. Android'e (Context) bağlı değil,
// o yüzden birim testiyle denenebilir; metni gerçekten kuran iş postReminder'da.
//   titleRes/textRes : R.string.* ya da (titleIsPlural ise) R.plurals.* numarası
//   titleQuantity    : plurals için "N gün" sayısı (doğru çoğul biçimi seçer)
//   titleArgs/textArgs: metindeki %1$s, %2$d boşluklarını dolduran değerler
data class ReminderText(
    val titleRes: Int,
    val titleIsPlural: Boolean,
    val titleQuantity: Int,
    val titleArgs: List<Any>,
    val textRes: Int,
    val textArgs: List<Any>,
)

// Kart ekstresi için ayrı metin: ekstre bir harcama değil, borç; bu yüzden asla "harcamalarına eklendi" denmez.
// Diğer türler (abonelik, taksitli alışveriş, kredi) eski metinleri kullanır.
// daysLeft == 0 -> "bugün"; diğer durum -> "N gün sonra". amountsHidden: tutar gizliyse metinde tutar yazılmaz.
fun reminderTextIds(payment: UpcomingPayment, amountsHidden: Boolean): ReminderText {
    val name = payment.subscription.name
    val daysLeft = payment.daysLeft
    val isCard = payment.subscription.kind == PaymentKind.CARD_STATEMENT
    val date = formatDayMonth(payment.date)

    if (isCard) {
        return if (daysLeft == 0) {
            ReminderText(R.string.reminder_card_today_title, false, 0, listOf(name), R.string.reminder_card_text, emptyList())
        } else {
            ReminderText(R.plurals.reminder_card_soon_title_days, true, daysLeft, listOf(name, daysLeft), R.string.reminder_card_text, emptyList())
        }
    }
    // Elle ödenen (Bana sor) ödemede "çekilecek" denmez: parayı kullanıcı kendisi yatırır. Günü gelince ayrı soru gider.
    if (payment.subscription.askFirst) {
        val title = ReminderText(R.plurals.reminder_soon_title_days, true, daysLeft, listOf(name, daysLeft), R.string.reminder_ask_soon_text_hidden, listOf(date))
        return if (amountsHidden || payment.subscription.amountVaries) {
            title
        } else {
            title.copy(textRes = R.string.reminder_ask_soon_text, textArgs = listOf(date, formatAmount(payment.subscription.amountInKurus)))
        }
    }
    if (daysLeft == 0) {
        return if (amountsHidden) {
            ReminderText(R.string.reminder_today_title, false, 0, listOf(name), R.string.reminder_today_text_hidden, emptyList())
        } else {
            ReminderText(R.string.reminder_today_title, false, 0, listOf(name), R.string.reminder_today_text, listOf(name))
        }
    }
    return if (amountsHidden) {
        ReminderText(R.plurals.reminder_soon_title_days, true, daysLeft, listOf(name, daysLeft), R.string.reminder_soon_text_hidden, listOf(date))
    } else {
        ReminderText(
            R.plurals.reminder_soon_title_days, true, daysLeft, listOf(name, daysLeft),
            R.string.reminder_soon_text, listOf(date, formatAmount(payment.subscription.amountInKurus)),
        )
    }
}

// amountsHidden: göz ikonuyla tutarlar gizliyse bildirimde de tutar yazılmaz (kilit ekranında görünür).
// Hangi metnin seçileceğine reminderTextIds karar verir; burada sadece gerçek metne çevrilir.
fun postReminder(context: Context, payment: UpcomingPayment, amountsHidden: Boolean) {
    if (!hasNotificationPermission(context)) return
    createReminderChannel(context)

    val ids = reminderTextIds(payment, amountsHidden)
    // plurals: sayıya göre doğru çoğul biçimi seçen kaynak ("1 day" / "3 days"). Türkçede biçim aynıdır.
    val title = if (ids.titleIsPlural) {
        context.resources.getQuantityString(ids.titleRes, ids.titleQuantity, *ids.titleArgs.toTypedArray())
    } else {
        context.getString(ids.titleRes, *ids.titleArgs.toTypedArray())
    }
    val text = context.getString(ids.textRes, *ids.textArgs.toTypedArray())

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
