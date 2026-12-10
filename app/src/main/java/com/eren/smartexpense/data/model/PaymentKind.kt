/*
 * PaymentKind.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Bir "tekrarlayan ödeme" satırının TÜRÜNÜ tanımlar: abonelik, taksitli alışveriş, kredi ya da kart ekstresi.
 *
 * Ne işe yarar:
 *   Borçlar ayrı bir tabloda değil, abonelikler tablosunda (subscriptions) duruyor; satırın hangi türden
 *   olduğunu bu enum söyler. Ekranlar bu türe bakarak satırları süzer (Abonelikler sayfası sadece SUBSCRIPTION'ları,
 *   Borçlarım sayfası geri kalanları gösterir).
 *
 * Kullandığı dosyalar:
 *   - (yok; saf bir enum)
 *
 * Bu dosyayı kullananlar:
 *   - data/model/Subscription.kt          -> kind alanı
 *   - data/local/Converters.kt            -> tabloya yazı olarak yazar / yazıdan okur
 *   - data/subscriptions/DebtMath.kt      -> hangi satırlar borç sayılır
 *   - data/subscriptions/SubscriptionCharging.kt -> kart ekstresi hiç harcama olarak eklenmez
 */
package com.eren.smartexpense.data.model

// enum class: önceden bilinen sınırlı seçenekler.
enum class PaymentKind {
    SUBSCRIPTION,
    INSTALLMENT_PURCHASE,
    LOAN,
    CARD_STATEMENT,
    ;

    // Abonelik dışındaki her tür borç sayılır.
    val isDebt: Boolean get() = this != SUBSCRIPTION

    companion object {
        // Veritabanındaki yazıyı seçeneğe çevirir. Tanınmayan ya da boş değer -> SUBSCRIPTION (çökme yok).
        fun fromStored(text: String?): PaymentKind = entries.firstOrNull { it.name == text } ?: SUBSCRIPTION
    }
}
