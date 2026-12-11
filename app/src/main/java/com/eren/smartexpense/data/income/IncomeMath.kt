/*
 * IncomeMath.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Gelirle ilgili saf (Android'siz) hesaplar:
 *     isIncomeDue               -> her ay gelen gelir BUGÜN bu ayın geliri olarak eklenmeli mi?
 *     incomeInMonth             -> bir aydaki gelirlerin toplamı
 *     upcomingRecurringInKurus  -> bu ay henüz eklenmemiş düzenli gelirlerin toplamı
 *     upcomingPaymentsInKurus   -> bu ay henüz harcama olarak düşmemiş abonelik/taksit/kredi toplamı
 *     endOfMonthEstimate        -> ay sonunda cepte ne kalacağı tahmini
 *
 * Ne işe yarar:
 *   Kurallar tek yerde toplanır ve birim testiyle denenir; veritabanı ve ekran bunları sadece çağırır.
 *
 * Kullandığı dosyalar:
 *   - data/subscriptions/SubscriptionCharging.kt -> chargeDateIn (31 çekmeyen ayda son güne çekme)
 *   - data/model/Income.kt, RecurringIncome.kt, Subscription.kt, PaymentKind.kt
 *
 * Bu dosyayı kullananlar:
 *   - data/IncomeRepository.kt (addDue), ui/income/IncomeViewModel.kt, ui/home/HomeUiState.kt
 *   - test/.../IncomeMathTest.kt
 */
package com.eren.smartexpense.data.income

import com.eren.smartexpense.data.model.Income
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.RecurringIncome
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.subscriptions.chargeDateIn
import java.time.LocalDate
import java.time.YearMonth

// İki şart: (1) bu ayın gelir günü geldi ya da geçti, (2) bu ay için henüz eklenmedi.
// Sadece içinde bulunulan aya bakılır: uygulama aylarca açılmazsa geçmiş aylar geriye dönük eklenmez.
fun isIncomeDue(r: RecurringIncome, today: LocalDate): Boolean {
    val thisMonth = YearMonth.from(today)
    return !today.isBefore(chargeDateIn(thisMonth, r.dayOfMonth)) && r.lastAddedMonth != thisMonth.toString()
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
