/*
 * PaymentQuestions.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "Kira ödendi mi?" sorusunun KURALLARI (Android'siz, sadece hesap):
 *     pendingPayments    -> günü gelmiş, henüz cevaplanmamış ödemeler; en çok geciken en üstte
 *     questionsToNotify  -> bugün bildirimi gidecek olanlar (ilk 7 gün her gün, sonra haftada bir)
 *     startMonthForAsking-> "Bana sor" yeni açılınca geçmiş ayların sorulmasını önleyen başlangıç işareti
 *     afterPaid / afterSkipped / afterUndo -> cevap verilince kaydın yeni hali
 *     buildMonthPayments -> "Bu ayın ödemeleri" sayfasının üç listesi ve toplamı
 *
 * Ne işe yarar:
 *   Ana sayfa kartı, ödemeler sayfası ve bildirim aynı kuralı kullanır; biri "ödendi" derken öbürü sormaz.
 *   Saf fonksiyonlar olduğu için birim testiyle (PaymentQuestionsTest) emülatörsüz denenir.
 *
 * Kullandığı dosyalar:
 *   - data/model/Subscription.kt                 -> askFirst, snoozedUntil, lastAnswer alanları
 *   - data/subscriptions/SubscriptionCharging.kt -> chargeDateIn (ay kısa ise ayın son günü)
 *
 * Bu dosyayı kullananlar:
 *   - data/RoomSubscriptionRepository.kt             -> cevapları veritabanına yazar
 *   - ui/home/HomeUiState.kt, ui/payments/...        -> ekranda gösterilecekler
 *   - notifications/SubscriptionReminderWorker.kt    -> günlük bildirim
 */
package com.eren.smartexpense.data.subscriptions

import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.model.PaymentAnswer
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

// Cevap bekleyen bir ödeme: hangi kayıt, hangi ayın ödemesi, son günü ne zamandı, kaç gün gecikti (0 = bugün).
data class PendingPayment(
    val payment: Subscription,
    val month: YearMonth,
    val dueDate: LocalDate,
    val daysLate: Int,
)

// Sıradaki cevapsız ay: son cevaplanan ayın bir sonrası. Hiç cevap yoksa bu ay.
private fun nextUnansweredMonth(sub: Subscription, today: LocalDate): YearMonth =
    sub.lastChargedMonth?.let { YearMonth.parse(it).plusMonths(1) } ?: YearMonth.from(today)

// Aynı ödemenin birden çok ayı birikmişse sadece EN ESKİSİ sorulur; cevaplanınca sıradaki ay görünür.
// includeSnoozed: ana sayfa kartı "Henüz değil" denenleri o gün gizler, ödemeler sayfası gizlemez.
fun pendingPayments(
    subscriptions: List<Subscription>,
    today: LocalDate,
    includeSnoozed: Boolean = false,
): List<PendingPayment> =
    subscriptions
        .filter { it.askFirst && !it.isFinished }
        .filter { includeSnoozed || it.snoozedUntil == null || !today.isBefore(it.snoozedUntil) }
        .mapNotNull { sub ->
            val month = nextUnansweredMonth(sub, today)
            val due = chargeDateIn(month, sub.dayOfMonth)
            if (today.isBefore(due)) null else PendingPayment(sub, month, due, ChronoUnit.DAYS.between(due, today).toInt())
        }
        .sortedWith(compareBy<PendingPayment> { it.dueDate }.thenBy { it.payment.name.lowercase() })

// Bildirim bıktırmasın: ödeme günü ve sonraki 7 gün her gün, ondan sonra 7 günde bir.
// includeLate false (Bildirimler > Geciken ödemeler kapalı): sadece ödeme gününde sorulur.
fun questionsToNotify(subscriptions: List<Subscription>, today: LocalDate, includeLate: Boolean = true): List<PendingPayment> =
    pendingPayments(subscriptions, today).filter {
        it.daysLate == 0 || (includeLate && (it.daysLate <= 7 || it.daysLate % 7 == 0))
    }

// "Bana sor" yeni açıldı (ya da yeni ödeme eklendi): bu ayın günü geçtiyse bu ay, geçmediyse geçen ay "kapandı"
// sayılır (günü bugünse hemen bugün sorulur). Böylece kullanıcıya hiç sorulmamış eski aylar "45 gün gecikti" diye çıkmaz.
fun startMonthForAsking(sub: Subscription, today: LocalDate): String {
    val thisMonth = YearMonth.from(today)
    val dayPassed = today.isAfter(chargeDateIn(thisMonth, sub.dayOfMonth))
    val start = (if (dayPassed) thisMonth else thisMonth.minusMonths(1)).toString()
    // "2026-11" < "2026-12": yıl-ay yazısı alfabetik karşılaştırınca da doğru sıralanır.
    return maxOf(start, sub.lastChargedMonth ?: start)
}

// Soru hâlâ geçerli mi? Bildirimdeki düğmeye iki kez basılırsa ya da eski bildirime dokunulursa
// aynı ay ikinci kez eklenmesin diye cevaptan önce bakılır.
fun canAnswer(sub: Subscription, month: YearMonth, today: LocalDate): Boolean =
    pendingPayments(listOf(sub), today, includeSnoozed = true).any { it.month == month }

// amountInKurus: gerçekten ödenen. Tutarı değişen faturada yeni tutar saklanır; gelecek ay "geçen ay ₺640" diye görünür.
fun afterPaid(sub: Subscription, month: YearMonth, expenseId: Long?, amountInKurus: Long): Subscription = sub.copy(
    lastChargedMonth = month.toString(),
    remainingInstallments = sub.remainingInstallments?.minus(1),
    snoozedUntil = null,
    lastAnswer = PaymentAnswer.PAID,
    lastExpenseId = expenseId,
    amountInKurus = if (sub.amountVaries) amountInKurus else sub.amountInKurus,
)

// "Bu ay ödeme yok": harcama eklenmez, taksit azalmaz, o ay bir daha sorulmaz.
fun afterSkipped(sub: Subscription, month: YearMonth): Subscription = sub.copy(
    lastChargedMonth = month.toString(),
    snoozedUntil = null,
    lastAnswer = PaymentAnswer.SKIPPED,
    lastExpenseId = null,
)

// Geri al: kayıt o ay için yeniden "cevapsız" olur; ödendi denmişse azalan taksit geri eklenir.
fun afterUndo(sub: Subscription, month: YearMonth): Subscription = sub.copy(
    lastChargedMonth = month.minusMonths(1).toString(),
    remainingInstallments = if (sub.lastAnswer == PaymentAnswer.PAID) sub.remainingInstallments?.plus(1) else sub.remainingInstallments,
    snoozedUntil = null,
    lastAnswer = null,
    lastExpenseId = null,
)

// --- "Bu ayın ödemeleri" sayfası ---

data class ComingPayment(val payment: Subscription, val dueDate: LocalDate)

// answer null = otomatik eklendi. amountInKurus null = tutarı yok (kart ekstresi ya da "bu ay ödeme yok").
data class DonePayment(val payment: Subscription, val answer: PaymentAnswer?, val date: LocalDate?, val amountInKurus: Long?)

data class MonthPayments(
    val month: YearMonth,
    val waiting: List<PendingPayment>,
    val coming: List<ComingPayment>,
    val done: List<DonePayment>,
) {
    val leftInKurus: Long get() = waiting.sumOf { it.payment.amountInKurus } + coming.sumOf { it.payment.amountInKurus }

    // "Bu ay yok" denenler ne ödendi ne bekliyor; sayıma girmez.
    val paidCount: Int get() = done.count { it.answer != PaymentAnswer.SKIPPED }
    val totalCount: Int get() = paidCount + waiting.size + coming.size
    val isEmpty: Boolean get() = waiting.isEmpty() && coming.isEmpty() && done.isEmpty()
}

fun buildMonthPayments(subscriptions: List<Subscription>, expenses: List<Expense>, today: LocalDate): MonthPayments {
    val month = YearMonth.from(today)
    val coming = subscriptions
        .filter { !it.isFinished && it.lastChargedMonth != month.toString() }
        .map { ComingPayment(it, chargeDateIn(month, it.dayOfMonth)) }
        .filter { it.dueDate.isAfter(today) }
        .sortedBy { it.dueDate }
    val done = subscriptions
        .filter { it.lastChargedMonth == month.toString() }
        .mapNotNull { sub ->
            val expense = expenses.firstOrNull { it.id == sub.lastExpenseId }
                ?: expenses.firstOrNull { it.subscriptionId == sub.id && YearMonth.from(it.date) == month }
            when (sub.lastAnswer) {
                PaymentAnswer.SKIPPED -> DonePayment(sub, PaymentAnswer.SKIPPED, null, null)
                PaymentAnswer.PAID -> DonePayment(
                    sub, PaymentAnswer.PAID, expense?.date,
                    // Harcama sonradan elle silindiyse kayıttaki tutar yazılır.
                    if (sub.kind == PaymentKind.CARD_STATEMENT) null else expense?.amountInKurus ?: sub.amountInKurus,
                )
                // Cevap yok: ya otomatik eklendi (harcaması var) ya da ay ortasında yeni girildi (listeye girmez).
                null -> expense?.let { DonePayment(sub, null, it.date, it.amountInKurus) }
            }
        }
        .sortedByDescending { it.date }
    return MonthPayments(month, pendingPayments(subscriptions, today, includeSnoozed = true), coming, done)
}
