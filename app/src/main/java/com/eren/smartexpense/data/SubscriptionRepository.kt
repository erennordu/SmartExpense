/*
 * SubscriptionRepository.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Aboneliklerle ilgili her işin "sözleşmesi" (interface): listeyi dinleme, ekleme, düzenleme, silme ve
 *   ödeme günü gelmiş abonelikleri harcama olarak ekleme (chargeDue).
 *
 * Ne işe yarar:
 *   Ekranlar (ViewModel'ler) veritabanını bilmeden sadece bu arayüzle konuşur. Asıl işi yapan sınıf
 *   (Room kullanan) ayrı dosyada; böylece ekranlar sahte bir repository ile de test edilebilir.
 *   interface: "bu fonksiyonlar olacak" der ama nasıl yapılacağını söylemez; bir sınıf bunu doldurur.
 *
 * Kullandığı dosyalar:
 *   - data/model/Subscription.kt
 *
 * Bu dosyayı kullananlar:
 *   - AppContainer.kt                 -> uygulama için tek bir SubscriptionRepository oluşturur
 *   - MainViewModel.kt                -> uygulama açılınca chargeDue(bugün) çağırır
 *   - ui/subscriptions/...ViewModel   -> liste, ekle/düzenle/sil
 */
package com.eren.smartexpense.data

import com.eren.smartexpense.data.model.Subscription
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface SubscriptionRepository {
    // Bütün abonelikler, canlı akış: biri eklenince/silinince yeni liste gelir. Sıra: ada göre.
    val subscriptions: Flow<List<Subscription>>

    // Yeni abonelik ekler, verilen id'yi döndürür. Ödeme günü bu ay zaten geçtiyse bu ay "eklendi" sayılır
    // (geriye dönük harcama yazılmaz; kullanıcı bu ayınkini zaten elle girmiş olabilir).
    suspend fun add(subscription: Subscription, today: LocalDate): Long

    suspend fun update(subscription: Subscription)

    // Aboneliği siler. Geçmişte eklenmiş harcamalar SİLİNMEZ.
    suspend fun delete(subscription: Subscription)

    // Ayarlar > Tüm verileri sil: bütün abonelikleri siler.
    suspend fun deleteAll()

    // Ödeme günü gelmiş ve bu ay henüz eklenmemiş her abonelik için bir harcama ekler (aynı ay en fazla bir kez).
    suspend fun chargeDue(today: LocalDate)
}
