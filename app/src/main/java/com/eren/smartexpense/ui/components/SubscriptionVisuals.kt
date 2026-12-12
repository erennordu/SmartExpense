/*
 * SubscriptionVisuals.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Abonelik simgesi seçeneklerini (data/model/SubscriptionIcon) ikonlara çevirir. Veri katmanı yalnız adı
 *   (ör. FILM) bilir; hangi resmin çizileceği burada, arayüz tarafında.
 *
 * Kullanan: ui/subscriptions (liste ve simge tablosu), ui/home/HomeSubscriptionsCard.kt
 */
package com.eren.smartexpense.ui.components

import androidx.compose.ui.graphics.vector.ImageVector
import com.eren.smartexpense.data.model.SubscriptionIcon

fun SubscriptionIcon.vector(): ImageVector = when (this) {
    SubscriptionIcon.FILM -> AppIcons.Film
    SubscriptionIcon.MUSIC -> AppIcons.Music
    SubscriptionIcon.GAME -> AppIcons.Game
    SubscriptionIcon.SPORT -> AppIcons.Sport
    SubscriptionIcon.PHONE -> AppIcons.Phone
    SubscriptionIcon.INTERNET -> AppIcons.Globe
    SubscriptionIcon.CLOUD -> AppIcons.Cloud
    SubscriptionIcon.EDUCATION -> AppIcons.School
    SubscriptionIcon.NEWS -> AppIcons.News
    SubscriptionIcon.HOME -> AppIcons.Home
    SubscriptionIcon.HEALTH -> AppIcons.Health
    SubscriptionIcon.LOAN -> AppIcons.Card
    SubscriptionIcon.INSURANCE -> AppIcons.Shield
    SubscriptionIcon.OTHER -> AppIcons.Repeat
}
