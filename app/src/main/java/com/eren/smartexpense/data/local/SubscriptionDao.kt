/*
 * SubscriptionDao.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "subscriptions" tablosuna erişim kapısı (DAO = Data Access Object): listele, ekle, güncelle, sil.
 *   Gövdeleri Room (KSP) yazar; biz sadece ne istediğimizi söyleriz.
 *
 * Ne işe yarar:
 *   Repository SQL bilmesin diye SQL burada kalır. getAll canlı akış verir (tablo değişince yeni liste gelir);
 *   getAllOnce tek seferlik okur (otomatik ödeme kontrolü için).
 *
 * Kullandığı dosyalar:
 *   - data/model/Subscription.kt -> tablo
 *
 * Bu dosyayı kullananlar:
 *   - data/local/ExpenseDatabase.kt        -> subscriptionDao() ile verir
 *   - data/RoomSubscriptionRepository.kt   -> bütün işlerini bununla yapar
 */
package com.eren.smartexpense.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.eren.smartexpense.data.model.Subscription
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionDao {

    // COLLATE NOCASE: büyük/küçük harfi yok sayarak sırala ("netflix" ile "Netflix" yan yana).
    @Query("SELECT * FROM subscriptions ORDER BY name COLLATE NOCASE")
    fun getAll(): Flow<List<Subscription>>

    // suspend + Flow'suz: bir kez oku ve bitir.
    @Query("SELECT * FROM subscriptions")
    suspend fun getAllOnce(): List<Subscription>

    @Query("SELECT * FROM subscriptions WHERE id = :id")
    suspend fun getById(id: Long): Subscription?

    // Dönen Long: Room'un verdiği yeni id.
    @Insert
    suspend fun insert(subscription: Subscription): Long

    @Update
    suspend fun update(subscription: Subscription)

    @Delete
    suspend fun delete(subscription: Subscription)

    // Ayarlar > Tüm verileri sil: bütün abonelikleri siler.
    @Query("DELETE FROM subscriptions")
    suspend fun deleteAll()
}
