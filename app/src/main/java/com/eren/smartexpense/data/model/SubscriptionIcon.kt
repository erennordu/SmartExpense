/*
 * SubscriptionIcon.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Bir aboneliğin yanında görünen simgelerin listesi (enum): film, müzik, oyun, spor ... ve "diğer".
 *   Her seçenek bir emoji ve ekran okuyucu için bir ad (string kaynağı) taşır.
 *
 * Ne işe yarar:
 *   Marka logoları (Netflix, Spotify ...) marka hakkı yüzünden kullanılmıyor; onların yerine genel simgeler.
 *   Uygulamadaki kategoriler de emoji ile gösterildiği için abonelikler aynı tarzda görünür.
 *   Veritabanında simgenin ADI (name, ör. "FILM") yazı olarak saklanır; emoji değişse bile kayıt bozulmaz.
 *
 * Kullandığı dosyalar:
 *   - res/values/strings_subscriptions.xml (ve values-en) -> subscription_icon_... adları
 *
 * Bu dosyayı kullananlar:
 *   - data/model/Subscription.kt        -> aboneliğin icon alanı
 *   - ui/subscriptions/...              -> listede simgeyi çizer, eklerken simge tablosunu gösterir
 */
package com.eren.smartexpense.data.model

import androidx.annotation.StringRes
import com.eren.smartexpense.R

// enum class: önceden bilinen sınırlı seçenekler. Parantezdeki değerler her seçeneğin yanında taşıdığı bilgiler.
enum class SubscriptionIcon(val emoji: String, @param:StringRes val labelRes: Int) {
    FILM("🎬", R.string.subscription_icon_film),
    MUSIC("🎵", R.string.subscription_icon_music),
    GAME("🎮", R.string.subscription_icon_game),
    SPORT("🏋️", R.string.subscription_icon_sport),
    PHONE("📱", R.string.subscription_icon_phone),
    INTERNET("🌐", R.string.subscription_icon_internet),
    CLOUD("☁️", R.string.subscription_icon_cloud),
    EDUCATION("📚", R.string.subscription_icon_education),
    NEWS("📰", R.string.subscription_icon_news),
    HOME("🏠", R.string.subscription_icon_home),
    HEALTH("💊", R.string.subscription_icon_health),
    LOAN("💳", R.string.subscription_icon_loan),
    INSURANCE("🛡️", R.string.subscription_icon_insurance),
    // Hiçbiri seçilmezse bu kullanılır; listenin sonunda dursun.
    OTHER("🔁", R.string.subscription_icon_other),
    ;

    companion object {
        // Veritabanındaki yazıyı (ör. "FILM") seçeneğe çevirir. Tanınmayan ya da boş değer -> OTHER (çökme yok).
        fun fromStored(value: String?): SubscriptionIcon = entries.firstOrNull { it.name == value } ?: OTHER
    }
}
