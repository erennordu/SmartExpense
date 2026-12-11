/*
 * IncomeDao.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "incomes" ve "recurring_incomes" tablolarına erişim kapısı (DAO): listele, ekle, güncelle, sil.
 *
 * Ne işe yarar:
 *   SQL burada kalır; IncomeRepository sadece bu fonksiyonları çağırır. İki tablo da gelirle ilgili olduğu
 *   için tek DAO'da toplandı.
 *
 * Kullandığı dosyalar:
 *   - data/model/Income.kt, data/model/RecurringIncome.kt
 *
 * Bu dosyayı kullananlar:
 *   - data/local/ExpenseDatabase.kt -> incomeDao() ile verir
 *   - data/IncomeRepository.kt      -> RoomIncomeRepository bütün işini bununla yapar
 */
package com.eren.smartexpense.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.eren.smartexpense.data.model.Income
import com.eren.smartexpense.data.model.RecurringIncome
import kotlinx.coroutines.flow.Flow

@Dao
interface IncomeDao {

    // En yeni gelir üstte; aynı gündekilerde son eklenen üstte.
    @Query("SELECT * FROM incomes ORDER BY date DESC, id DESC")
    fun getIncomes(): Flow<List<Income>>

    @Query("SELECT * FROM recurring_incomes ORDER BY name COLLATE NOCASE")
    fun getRecurring(): Flow<List<RecurringIncome>>

    // Bir kez oku.
    @Query("SELECT * FROM recurring_incomes")
    suspend fun getRecurringOnce(): List<RecurringIncome>

    @Query("SELECT * FROM recurring_incomes WHERE id = :id")
    suspend fun getRecurringById(id: Long): RecurringIncome?

    // Bir şablondan belli bir ayda eklenmiş ASIL gelir satırının (ek ödeme değil: isExtra = 0) adını ve tutarını değiştirir.
    // Tutar yalnız satırda hâlâ ESKİ şablon tutarı yazıyorsa değişir: "Farklı tutar"la girilen gerçek tutar ezilmez.
    // monthPrefix "2026-12": tarih "2026-12-05" gibi yazıyla saklandığı için LIKE '2026-12%' o ayı seçer.
    @Query(
        "UPDATE incomes SET name = :name, " +
            "amountInKurus = CASE WHEN amountInKurus = :oldAmountInKurus THEN :amountInKurus ELSE amountInKurus END " +
            "WHERE recurringId = :recurringId AND isExtra = 0 AND date LIKE :monthPrefix || '%'",
    )
    suspend fun updateAddedInMonth(
        recurringId: Long,
        name: String,
        oldAmountInKurus: Long,
        amountInKurus: Long,
        monthPrefix: String,
    )

    // Bir şablondan belli bir ayda eklenmiş ASIL gelir satırını siler (ek ödemeler kalır; geçmiş aylara dokunmaz).
    @Query("DELETE FROM incomes WHERE recurringId = :recurringId AND isExtra = 0 AND date LIKE :monthPrefix || '%'")
    suspend fun deleteAddedInMonth(recurringId: Long, monthPrefix: String)

    @Insert
    suspend fun insertIncome(income: Income): Long

    @Update
    suspend fun updateIncome(income: Income)

    @Delete
    suspend fun deleteIncome(income: Income)

    @Insert
    suspend fun insertRecurring(recurring: RecurringIncome): Long

    @Update
    suspend fun updateRecurring(recurring: RecurringIncome)

    @Delete
    suspend fun deleteRecurring(recurring: RecurringIncome)

    @Query("DELETE FROM incomes")
    suspend fun deleteAllIncomes()

    @Query("DELETE FROM recurring_incomes")
    suspend fun deleteAllRecurring()
}
