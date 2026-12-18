/*
 * SubscriptionCharging.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Abonelik tarihlerinin saf (Android'siz) hesapları:
 *     chargeDateIn            -> bir ayda ödemenin hangi güne denk geldiği (31 çekmeyen ayda son güne çekilir)
 *     isDue                   -> abonelik BUGÜN harcama olarak eklenmeli mi?
 *     initialLastChargedMonth -> yeni eklenen aboneliğin "son eklenen ay" alanının başlangıç değeri
 *
 * Ne işe yarar:
 *   "Ne zaman harcama eklensin?" kuralını tek yerde toplar; veritabanı ve ekran bilmeden birim testiyle
 *   denenebilir. Bu fonksiyonlar sadece hesap yapar, hiçbir şey kaydetmez.
 *
 * Kullandığı dosyalar:
 *   - data/model/Subscription.kt -> dayOfMonth ve lastChargedMonth alanları
 *
 * Bu dosyayı kullananlar:
 *   - data/RoomSubscriptionRepository.kt -> add() ve chargeDue()
 *   - test/.../SubscriptionChargingTest.kt -> birim testleri
 */
package com.eren.smartexpense.data.subscriptions

import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import java.time.LocalDate
import java.time.YearMonth

// minOf: iki sayıdan küçüğü. lengthOfMonth(): ayın kaç çektiği (Nisan 30, Şubat 28 ya da 29).
// Örnek: 31. gün + Nisan -> min(31, 30) = 30. Nisan'ın 30'u.
fun chargeDateIn(month: YearMonth, dayOfMonth: Int): LocalDate =
    month.atDay(minOf(dayOfMonth, month.lengthOfMonth()))

// İki şart birden: (1) bu ayın ödeme günü geldi ya da geçti, (2) bu ay için henüz harcama eklenmedi.
// YearMonth.toString() "2026-12" verir; lastChargedMonth da bu biçimde saklanıyor.
// Taksidi bitmiş abonelik (isFinished) hiçbir zaman "due" olmaz.
fun isDue(sub: Subscription, today: LocalDate): Boolean {
    if (sub.isFinished) return false
    // "Bana sor" açıksa kendiliğinden eklenmez; kullanıcı "Ödedim" deyince eklenir (PaymentQuestions.kt).
    if (sub.askFirst) return false
    // Kart ekstresi harcama olarak eklenmez (tutarı belli değil); sadece hatırlatma gösterilir.
    if (sub.kind == PaymentKind.CARD_STATEMENT) return false
    val thisMonth = YearMonth.from(today)
    return !today.isBefore(chargeDateIn(thisMonth, sub.dayOfMonth)) &&
        sub.lastChargedMonth != thisMonth.toString()
}

// Yeni abonelikte ödeme günü bu ay zaten geçtiyse bu ayı "eklendi" say: geriye dönük harcama yazılmasın
// (kullanıcı bu ayınkini elle girmiş olabilir). Gün henüz gelmediyse null: gün gelince eklenir.
fun initialLastChargedMonth(dayOfMonth: Int, today: LocalDate): String? {
    val thisMonth = YearMonth.from(today)
    return if (!today.isBefore(chargeDateIn(thisMonth, dayOfMonth))) thisMonth.toString() else null
}
