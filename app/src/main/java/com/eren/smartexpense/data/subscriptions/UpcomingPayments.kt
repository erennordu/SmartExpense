/*
 * UpcomingPayments.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Saf hesap (Android yok): bugünden itibaren her aboneliğin SIRADAKİ ödeme tarihini ve kaç gün kaldığını bulur.
 *     - nextPaymentDate     -> bu ayın ödeme günü bugün ya da sonraysa o gün, değilse gelecek ayınki
 *     - upcomingPayments    -> bitmemiş abonelikler, en yakından uzağa sıralı (ana sayfa kartı ilk 3'ünü gösterir)
 *     - paymentsToNotify    -> bugün bildirim gerekenler: ödeme bugün (0 gün) ya da 3 gün sonra
 *
 * Ne işe yarar:
 *   Ana sayfadaki "Yaklaşan ödemeler" kartı ve günlük bildirim işi (Worker) aynı hesabı kullanır; hesap tek yerde,
 *   birim testiyle denenir.
 *
 * Kullandığı dosyalar:
 *   - data/subscriptions/SubscriptionCharging.kt -> chargeDateIn (ay kısa ise ayın son günü)
 *   - data/model/Subscription.kt                 -> isFinished (taksitler bitti mi)
 *
 * Bu dosyayı kullananlar:
 *   - ui/home/... (ana sayfa Abonelikler kartı), notifications/... (günlük bildirim işi)
 */
package com.eren.smartexpense.data.subscriptions

import com.eren.smartexpense.data.model.Subscription
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

// Ödemeden kaç gün önce hatırlatılsın.
const val REMIND_DAYS_BEFORE = 3

// Bir yaklaşan ödeme: hangi abonelik, hangi gün, bugünden kaç gün sonra (0 = bugün, 1 = yarın).
data class UpcomingPayment(
    val subscription: Subscription,
    val date: LocalDate,
    val daysLeft: Int,
)

// Sıradaki ödeme tarihi. Not: bu ay zaten harcama olarak eklendiyse (lastChargedMonth == bu ay) ve gün bugünse,
// "bugün" yine gösterilir (kullanıcı bugün çekildiğini görsün); bugün geçtiyse gelecek aya geçilir.
fun nextPaymentDate(dayOfMonth: Int, today: LocalDate): LocalDate {
    val thisMonth = YearMonth.from(today)
    val thisMonthDate = chargeDateIn(thisMonth, dayOfMonth)
    return if (!thisMonthDate.isBefore(today)) thisMonthDate else chargeDateIn(thisMonth.plusMonths(1), dayOfMonth)
}

fun upcomingPayments(subscriptions: List<Subscription>, today: LocalDate): List<UpcomingPayment> =
    subscriptions
        .filterNot { it.isFinished }
        .map { sub ->
            val date = nextPaymentDate(sub.dayOfMonth, today)
            UpcomingPayment(sub, date, ChronoUnit.DAYS.between(today, date).toInt())
        }
        .sortedWith(compareBy<UpcomingPayment> { it.date }.thenBy { it.subscription.name.lowercase() })

fun paymentsToNotify(subscriptions: List<Subscription>, today: LocalDate): List<UpcomingPayment> =
    upcomingPayments(subscriptions, today).filter { it.daysLeft == 0 || it.daysLeft == REMIND_DAYS_BEFORE }
