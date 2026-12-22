/*
 * PaymentDraft.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Asistana "2000 liralık 5 taksitli mobilya aldım" ya da "Netflix aboneliğim var ayda 229,99" denince yapay zekânın
 *   verdiği sorguyu KAYDA HAZIR bir Subscription'a çevirir:
 *     buildPayment     -> bilgileri doğrular, aylık taksidi hesaplar, satırı kurar (eksik varsa null)
 *     firstPaymentDate -> ilk ödemenin hangi gün olacağını bulur (kartta göstermek için)
 *
 * Ne işe yarar:
 *   ExpenseDraft.kt'nin taksit ve abonelik için olan kardeşi. Kural aynı: "yapay zekâ yorumlar, hesabı ve kontrolü kod
 *   yapar". Yapay zekâ sadece "2000 TL, 5 taksit" der; 2000 / 5 = 400 bölmesi burada yapılır.
 *   Buradaki fonksiyonlar hiçbir şey kaydetmez; kayıt, kullanıcı kartta Kaydet'e basınca yapılır.
 *
 * Kullandığı dosyalar:
 *   - data/ask/SpendingQuery.kt                  -> yapay zekânın sorgusu (tutar, taksit sayısı, ödeme günü)
 *   - data/ask/SpendingQueryParser.kt            -> MAX_AMOUNT_IN_KURUS: kabul edilen en büyük tutar
 *   - data/model/Subscription.kt                 -> üretilen satır (taksitler de abonelikler tablosunda durur)
 *   - data/model/PaymentKind.kt, SubscriptionIcon.kt, Category.kt -> satırın türü, simgesi ve kategorisi
 *   - data/subscriptions/DebtMath.kt             -> monthlyFromTotal: toplam fiyat / taksit sayısı
 *   - data/subscriptions/SubscriptionCharging.kt -> ödeme günü kuralları (chargeDateIn, initialLastChargedMonth)
 *
 * Bu dosyayı kullananlar:
 *   - ui/ask/AskViewModel.kt -> ADD_INSTALLMENT ve ADD_SUBSCRIPTION gelince satırı ve ilk ödeme gününü buradan alır
 *   - test/.../data/ask/PaymentDraftTest.kt -> birim testleri
 *   - test/.../data/grok/GrokLiveTest.kt    -> gerçek Grok cevabından doğru kayıt çıkıyor mu diye bakar
 */
package com.eren.smartexpense.data.ask

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.model.SubscriptionIcon
import com.eren.smartexpense.data.subscriptions.chargeDateIn
import com.eren.smartexpense.data.subscriptions.initialLastChargedMonth
import com.eren.smartexpense.data.subscriptions.monthlyFromTotal
import java.time.LocalDate
import java.time.YearMonth

/**
 * Sorguyu kaydedilecek satıra çevirir. null = bilgi eksik ya da geçersiz; kart çıkmaz, kullanıcıya sorulur.
 * Ödeme günü söylenmediyse bugünün günü alınır (bugün ayın 16'sıysa her ayın 16'sı).
 */
fun buildPayment(query: SpendingQuery, today: LocalDate): Subscription? {
    if (query.needsClarification) return null
    // ?: return null -> soldaki null ise fonksiyondan hemen çık.
    val name = query.store?.trim()?.ifEmpty { null } ?: return null
    val amount = query.amountInKurus?.takeIf { it > 0 } ?: return null
    val day = query.dayOfMonth ?: today.dayOfMonth

    return when (query.type) {
        QueryType.ADD_INSTALLMENT -> {
            val count = query.installments?.takeIf { it >= 2 } ?: return null
            // Söylenen tutar aylıksa toplamı çarparak, toplamsa aylığı bölerek buluruz.
            val total = if (query.amountIsMonthly) amount * count else amount
            if (total > MAX_AMOUNT_IN_KURUS) return null
            val monthly = if (query.amountIsMonthly) amount else monthlyFromTotal(total, count)
            // Çok küçük bir toplam çok taksite bölünürse aylık 0 kuruş çıkar; böyle bir kayıt anlamsız.
            if (monthly <= 0) return null
            // Kategori ve simge, Borçlarım formunun (DebtEditorDialog.kt) kaydettiğiyle aynı: LOAN.
            Subscription(
                name = name,
                amountInKurus = monthly,
                category = Category.LOAN,
                dayOfMonth = day,
                icon = SubscriptionIcon.LOAN,
                kind = PaymentKind.INSTALLMENT_PURCHASE,
                remainingInstallments = count, // yeni alındı: hiçbir taksit ödenmedi
                totalInstallments = count,
                totalPriceInKurus = total,
            )
        }

        // Taksit alanları yazılmadığı için null kalır: abonelik süresizdir.
        QueryType.ADD_SUBSCRIPTION -> Subscription(
            name = name,
            amountInKurus = amount,
            category = query.category ?: Category.OTHER,
            dayOfMonth = day,
            icon = SubscriptionIcon.OTHER,
            kind = PaymentKind.SUBSCRIPTION,
        )

        // Diğer türler taksit ya da abonelik kaydı değil.
        else -> null
    }
}

/**
 * İlk ödemenin tarihi. Kayıt sırasında kullanılan kuralın (initialLastChargedMonth) aynısına bakar, böylece kartta yazan
 * tarih ile harcamanın gerçekten ekleneceği tarih hep aynı olur:
 *   - ödeme günü bugünse ya da bu ay geçtiyse bu ay atlanır -> gelecek ay;
 *   - henüz gelmediyse -> bu ay.
 * chargeDateIn kısa ayları halleder: 31. gün, Şubat'ta ayın son günü olur.
 */
fun firstPaymentDate(dayOfMonth: Int, today: LocalDate): LocalDate {
    val thisMonth = YearMonth.from(today)
    // null değilse "bu ay eklendi say" demektir.
    val skipsThisMonth = initialLastChargedMonth(dayOfMonth, today) != null
    return chargeDateIn(if (skipsThisMonth) thisMonth.plusMonths(1) else thisMonth, dayOfMonth)
}
