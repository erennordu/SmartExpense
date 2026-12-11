/*
 * IncomeMath.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Gelirle ilgili saf (Android'siz) hesaplar:
 *     pendingIncomes            -> onay kartında sorulacak (günü gelmiş, cevaplanmamış, ertelenmemiş) gelirler
 *     incomeInMonth             -> bir aydaki gelirlerin toplamı
 *     upcomingRecurringInKurus  -> bu ay henüz eklenmemiş düzenli gelirlerin toplamı
 *     upcomingPaymentsInKurus   -> bu ay henüz harcama olarak düşmemiş abonelik/taksit/kredi toplamı
 *     endOfMonthEstimate        -> ay sonunda cepte ne kalacağı tahmini
 *     monthlyIncomeForBudget    -> bütçe penceresinde gösterilen aylık gelir (yoksa null)
 *     suggestedBudgetInKurus    -> önerilen bütçe: gelirin %80'i, aşağı doğru tam ₺100
 *
 * Ne işe yarar:
 *   Kurallar tek yerde toplanır ve birim testiyle denenir; veritabanı ve ekran bunları sadece çağırır.
 *
 * Kullandığı dosyalar:
 *   - data/subscriptions/SubscriptionCharging.kt -> chargeDateIn (31 çekmeyen ayda son güne çekme)
 *   - data/model/Income.kt, RecurringIncome.kt, Subscription.kt, PaymentKind.kt
 *
 * Bu dosyayı kullananlar:
 *   - data/IncomeRepository.kt, ui/income/IncomeViewModel.kt, ui/home/HomeUiState.kt (onay kartı)
 *   - ui/home/HomeBudgetCard.kt, ui/settings/SettingsScreen.kt (bütçe penceresine gelir ipucu)
 *   - test/.../IncomeMathTest.kt, test/.../BudgetIncomeTest.kt
 */
package com.eren.smartexpense.data.income

import com.eren.smartexpense.data.model.Income
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.RecurringIncome
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.subscriptions.chargeDateIn
import java.time.LocalDate
import java.time.YearMonth

// Onay kartında sorulacak bir gelir: hangi şablon, hangi ay için, para hangi gün gelmeliydi.
data class PendingIncome(
    val recurring: RecurringIncome,
    val month: YearMonth,
    val payday: LocalDate,
)

// "Maaşın yattı mı?" kartı için bekleyen gelirler. Bir şablon bir ay için bekleyendir, eğer:
//   (1) o ayın gelir günü geldi ya da geçti (chargeDateIn: 31 çekmeyen ayda son gün),
//   (2) o ay henüz cevaplanmadı: lastAddedMonth o aydan küçük (yazı olarak "2026-11" < "2026-12" doğru sıralanır),
//   (3) ertelenmemiş: snoozedUntil yok ya da bugün o tarihe ulaştı.
// Sadece bu ay ve GEÇEN ay bakılır (30'unda yatan maaş ayın 2'sinde de sorulsun); daha eskisi sorulmaz.
// Aynı şablon için sadece EN ESKİ bekleyen ay döner: o cevaplanınca sıradaki ay görünür. (Yoksa yeni ayı onaylamak
// "cevaplandı" işaretini ileri alıp eski ayı sessizce yutardı.)
// Sonuç: önce eski ay, aynı ayda ada göre.
fun pendingIncomes(recurring: List<RecurringIncome>, today: LocalDate): List<PendingIncome> {
    val thisMonth = YearMonth.from(today)
    val months = listOf(thisMonth.minusMonths(1), thisMonth)
    return recurring
        .filter { it.snoozedUntil == null || !today.isBefore(it.snoozedUntil) }
        .mapNotNull { r ->
            months.firstNotNullOfOrNull { month ->
                val payday = chargeDateIn(month, r.dayOfMonth)
                val answered = r.lastAddedMonth != null && r.lastAddedMonth >= month.toString()
                if (today.isBefore(payday) || answered) null else PendingIncome(r, month, payday)
            }
        }
        .sortedWith(compareBy<PendingIncome> { it.month }.thenBy { it.recurring.name.lowercase() })
}

// YearMonth.from(date) == month: gelirin tarihi o ayın içinde mi?
fun incomeInMonth(incomes: List<Income>, month: YearMonth): Long =
    incomes.filter { YearMonth.from(it.date) == month }.sumOf { it.amountInKurus }

// Bu ay henüz eklenmemiş düzenli gelirler: ay sonuna kadar gelmesi beklenen para.
fun upcomingRecurringInKurus(recurring: List<RecurringIncome>, today: LocalDate): Long {
    val thisMonth = YearMonth.from(today).toString()
    return recurring.filter { it.lastAddedMonth != thisMonth }.sumOf { it.amountInKurus }
}

// Bu ay henüz harcama olarak düşmemiş ödemeler. Kart ekstresi sayılmaz (tutarı harcamalarda zaten var),
// taksidi bitmiş olanlar da sayılmaz.
fun upcomingPaymentsInKurus(subs: List<Subscription>, today: LocalDate): Long {
    val thisMonth = YearMonth.from(today).toString()
    return subs
        .filter { it.kind != PaymentKind.CARD_STATEMENT && !it.isFinished && it.lastChargedMonth != thisMonth }
        .sumOf { it.amountInKurus }
}

// Ay sonu tahmini = şu an kalan + gelecek gelir − gelecek ödemeler. Eksi olabilir.
fun endOfMonthEstimate(leftInKurus: Long, upcomingIncome: Long, upcomingPayments: Long): Long =
    leftInKurus + upcomingIncome - upcomingPayments

// Bütçe penceresindeki "aylık gelirin": önce her ay gelen gelirlerin toplamı (maaş gibi, en güvenilir tahmin).
// Hiç düzenli gelir yoksa bu ay eklenmiş gelirlerin toplamı; o da 0 ise null (pencere ipucu göstermez).
fun monthlyIncomeForBudget(recurring: List<RecurringIncome>, incomes: List<Income>, month: YearMonth): Long? {
    val recurringSum = recurring.sumOf { it.amountInKurus }
    if (recurringSum > 0L) return recurringSum
    val thisMonth = incomeInMonth(incomes, month)
    return if (thisMonth > 0L) thisMonth else null
}

// Önerilen bütçe: gelirin %80'i, aşağı doğru tam ₺100'e yuvarlanır (₺100 = 10_000 kuruş).
// Long bölmesi küsuratı atar: 2_809_876 / 10_000 = 280 -> 280 * 10_000 = 2_800_000. Önce *80/100 yapıyoruz.
fun suggestedBudgetInKurus(incomeInKurus: Long): Long {
    val eightyPercent = incomeInKurus * 80 / 100
    return eightyPercent / 10_000 * 10_000
}
