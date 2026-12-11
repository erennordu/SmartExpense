/*
 * DebtMath.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Borçlarım için saf (Android'siz) hesaplar ve form doğrulamaları:
 *     monthlyFromTotal    -> toplam fiyat / taksit sayısı = aylık tutar (yarım yukarı yuvarlar)
 *     remainingDebtInKurus-> kalan toplam borç (tutar x kalan taksit)
 *     monthlyDebtInKurus  -> her ay ödenecek toplam
 *     lastInstallmentMonth-> son taksidin hangi ay olduğu
 *     validatePurchase / validateLoan / validateCard -> hatalı alanların kümesi (boşsa form geçerli)
 *
 * Ne işe yarar:
 *   Borç kurallarını tek yerde toplar; ekran ve veritabanı bilmeden birim testiyle denenebilir.
 *
 * Kullandığı dosyalar:
 *   - data/model/Subscription.kt, PaymentKind.kt -> satırlar ve türleri
 *   - data/subscriptions/SubscriptionCharging.kt -> (aynı kural: ayın ödeme günü geçti mi)
 *   - ui/util/Formatters.kt (parseAmountToKurus) -> yazılan tutarı kuruşa çevirir
 *
 * Bu dosyayı kullananlar:
 *   - Borçlarım ekranları, formlar ve ana sayfa kartı (sonraki görevler)
 *   - test/.../DebtMathTest.kt -> birim testleri
 */
package com.eren.smartexpense.data.subscriptions

import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.ui.util.parseAmountToKurus
import java.time.LocalDate
import java.time.YearMonth

// Toplam fiyatı taksite böler, yarım yukarı yuvarlar: (toplam + sayı/2) / sayı. Long bölmesi küsuratı atar,
// o yüzden yarım sayıyı önceden ekleriz. Örnek: 100000 / 3 = 33333,33 -> 33333; 100001 / 2 = 50000,5 -> 50001.
fun monthlyFromTotal(totalInKurus: Long, installments: Int): Long =
    (totalInKurus + installments / 2) / installments

// Hâlâ taksidi süren taksitli alışveriş ve krediler (abonelik, kart ekstresi ve bitmiş olanlar hariç).
private fun activeInstallmentDebts(rows: List<Subscription>): List<Subscription> =
    rows.filter {
        (it.kind == PaymentKind.INSTALLMENT_PURCHASE || it.kind == PaymentKind.LOAN) && !it.isFinished
    }

// Kalan toplam borç: her satırda aylık tutar x kalan taksit, hepsinin toplamı.
// Kalan taksit null ise (taksitli değil) 0 sayılır.
fun remainingDebtInKurus(rows: List<Subscription>): Long =
    activeInstallmentDebts(rows).sumOf { it.amountInKurus * (it.remainingInstallments ?: 0) }

// Her ay ödenecek toplam: bitmemiş taksit ve kredilerin aylık tutarlarının toplamı.
fun monthlyDebtInKurus(rows: List<Subscription>): Long =
    activeInstallmentDebts(rows).sumOf { it.amountInKurus }

// Son taksit hangi ayda? İlk ödenmemiş ay: bu ay henüz eklenmediyse bu ay, eklendiyse gelecek ay.
// Son taksit = ilk ödenmemiş ay + (kalan - 1) ay. Kalan yoksa ya da 0 ise null.
fun lastInstallmentMonth(sub: Subscription, today: LocalDate): YearMonth? {
    val remaining = sub.remainingInstallments ?: return null
    if (remaining <= 0) return null
    val thisMonth = YearMonth.from(today)
    val firstUnpaid = if (sub.lastChargedMonth != thisMonth.toString()) thisMonth else thisMonth.plusMonths(1)
    return firstUnpaid.plusMonths((remaining - 1).toLong())
}

// Formda hatalı olabilecek alanlar. Ekran, kümede olan alanın altına hata yazısı koyar.
enum class DebtFieldError { AMOUNT, INSTALLMENTS, PAID, DAY, NAME }

// Yazıyı tam sayıya çevirir; sayı değilse null (toIntOrNull çökmez).
private fun parseInt(text: String): Int? = text.trim().toIntOrNull()

private fun isValidDay(text: String): Boolean = parseInt(text) in 1..31

// Taksitli alışveriş: ad dolu, toplam > 0, taksit sayısı 1..999, ödenen 0..sayı-1, gün 1..31.
// allowAllPaid: taksitleri bitmiş bir alışverişi düzenlerken "ödenen = sayı" da kabul edilir (yoksa adı bile değişmezdi).
fun validatePurchase(
    name: String,
    totalText: String,
    countText: String,
    paidText: String,
    dayText: String,
    allowAllPaid: Boolean = false,
): Set<DebtFieldError> {
    val errors = mutableSetOf<DebtFieldError>()
    if (name.isBlank()) errors += DebtFieldError.NAME
    val total = parseAmountToKurus(totalText)
    val count = parseInt(countText)
    // Toplam yoksa ya da bölünce aylık taksit 0 kuruş çıkıyorsa (0,01 TL / 3) tutar hatalıdır.
    if (total == null || (count != null && count > 0 && monthlyFromTotal(total, count) <= 0L)) errors += DebtFieldError.AMOUNT
    if (count == null || count !in 1..999) errors += DebtFieldError.INSTALLMENTS
    val paid = parseInt(paidText)
    // Taksit sayısı geçersizse "ödenen" için üst sınır bilinmez; yine de kendi başına negatif/boş olamaz.
    val maxPaid = if (count == null) null else if (allowAllPaid) count else count - 1
    if (paid == null || paid < 0 || (maxPaid != null && paid > maxPaid)) errors += DebtFieldError.PAID
    if (!isValidDay(dayText)) errors += DebtFieldError.DAY
    return errors
}

// Kredi: ad dolu, aylık tutar > 0, kalan taksit 1..999 (biten krediyi düzenlerken 0'a izin verilebilir), gün 1..31.
fun validateLoan(
    name: String,
    amountText: String,
    remainingText: String,
    dayText: String,
    allowZeroRemaining: Boolean = false,
): Set<DebtFieldError> {
    val errors = mutableSetOf<DebtFieldError>()
    if (name.isBlank()) errors += DebtFieldError.NAME
    if (parseAmountToKurus(amountText) == null) errors += DebtFieldError.AMOUNT
    val remaining = parseInt(remainingText)
    val minRemaining = if (allowZeroRemaining) 0 else 1
    if (remaining == null || remaining !in minRemaining..999) errors += DebtFieldError.INSTALLMENTS
    if (!isValidDay(dayText)) errors += DebtFieldError.DAY
    return errors
}

// Kart ekstresi: sadece ad ve son ödeme günü.
fun validateCard(name: String, dayText: String): Set<DebtFieldError> {
    val errors = mutableSetOf<DebtFieldError>()
    if (name.isBlank()) errors += DebtFieldError.NAME
    if (!isValidDay(dayText)) errors += DebtFieldError.DAY
    return errors
}
