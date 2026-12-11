/*
 * IncomeRepository.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Gelirle ilgili her işin sözleşmesi (IncomeRepository arayüzü) ve onun Room ile çalışan hali
 *   (RoomIncomeRepository). addDue: günü gelmiş her düzenli geliri bu ayın geliri olarak bir kez ekler.
 *
 * Ne işe yarar:
 *   Ekranlar (ViewModel'ler) veritabanını bilmeden sadece arayüzle konuşur; testte sahte depo verilebilir.
 *   Abonelik deposundaki chargeDue'nun gelir tarafındaki ikizi burada.
 *
 * Kullandığı dosyalar:
 *   - data/local/ExpenseDatabase.kt, data/local/IncomeDao.kt -> tablolar ve withTransaction
 *   - data/income/IncomeMath.kt                              -> isIncomeDue
 *   - data/subscriptions/SubscriptionCharging.kt             -> chargeDateIn
 *
 * Bu dosyayı kullananlar:
 *   - AppContainer.kt (incomeRepository), MainViewModel.kt (açılışta addDue, Tüm verileri sil),
 *     notifications/SubscriptionReminderWorker.kt (günlük addDue), ui/income/..., ui/home/HomeViewModel.kt
 */
package com.eren.smartexpense.data

import androidx.room.withTransaction
import com.eren.smartexpense.data.income.isIncomeDue
import com.eren.smartexpense.data.local.ExpenseDatabase
import com.eren.smartexpense.data.model.Income
import com.eren.smartexpense.data.model.RecurringIncome
import com.eren.smartexpense.data.subscriptions.chargeDateIn
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth

interface IncomeRepository {
    // Bütün gerçekleşmiş gelirler (en yeni üstte), canlı akış.
    val incomes: Flow<List<Income>>

    // Her ay gelen gelir şablonları (ada göre), canlı akış.
    val recurring: Flow<List<RecurringIncome>>

    suspend fun addOneTime(i: Income)
    suspend fun updateOneTime(i: Income)
    suspend fun deleteOneTime(i: Income)

    // Şablonu ekler, sonra addDue(today): günü bu ay geçtiyse bu ayın geliri hemen eklenir.
    suspend fun addRecurring(r: RecurringIncome, today: LocalDate)

    // Şablonun adını, tutarını ve gününü değiştirir. Bu ay zaten eklendiyse bu ayın gelir satırı da düzeltilir
    // (yanlış yazılan maaş tutarı düzelsin); geçmiş aylar değişmez. Gün bu ay geçtiyse ve henüz eklenmediyse eklenir.
    suspend fun updateRecurring(r: RecurringIncome, today: LocalDate)

    // Şablonu siler. Geçmiş aylarda eklenmiş gelirler KALIR; bu ayın otomatik eklenmiş satırı silinir
    // (o satır listede ayrıca görünmediği için başka türlü silinemezdi).
    suspend fun deleteRecurring(r: RecurringIncome, today: LocalDate)

    // Günü gelmiş, bu ay henüz eklenmemiş her düzenli gelir için bir gelir satırı ekler.
    suspend fun addDue(today: LocalDate)

    // Ayarlar > Tüm verileri sil.
    suspend fun deleteAll()
}

class RoomIncomeRepository(private val database: ExpenseDatabase) : IncomeRepository {

    private val dao = database.incomeDao()

    override val incomes: Flow<List<Income>> = dao.getIncomes()
    override val recurring: Flow<List<RecurringIncome>> = dao.getRecurring()

    override suspend fun addOneTime(i: Income) {
        dao.insertIncome(i)
    }

    override suspend fun updateOneTime(i: Income) = dao.updateIncome(i)
    override suspend fun deleteOneTime(i: Income) = dao.deleteIncome(i)

    // Abonelikten farkı: gelir günü bu ay geçtiyse para zaten gelmiştir, o yüzden bu ay da eklenir.
    override suspend fun addRecurring(r: RecurringIncome, today: LocalDate) {
        dao.insertRecurring(r.copy(lastAddedMonth = null))
        addDue(today)
    }

    // "Bu ay eklendi mi" bilgisi (lastAddedMonth) formdaki kopyadan DEĞİL veritabanındaki güncel satırdan alınır:
    // form açıkken arka planda maaş eklenmiş olabilir; eski kopyayı yazarsak aynı ay ikinci kez eklenirdi.
    override suspend fun updateRecurring(r: RecurringIncome, today: LocalDate) {
        val thisMonth = YearMonth.from(today).toString()
        database.withTransaction {
            val current = dao.getRecurringById(r.id) ?: return@withTransaction
            dao.updateRecurring(r.copy(lastAddedMonth = current.lastAddedMonth))
            if (current.lastAddedMonth == thisMonth) {
                dao.updateAddedInMonth(r.id, r.name, r.amountInKurus, thisMonth)
            }
        }
        addDue(today)
    }
    override suspend fun deleteRecurring(r: RecurringIncome, today: LocalDate) {
        database.withTransaction {
            dao.deleteAddedInMonth(r.id, YearMonth.from(today).toString())
            dao.deleteRecurring(r)
        }
    }

    // Tek işlem (transaction): okuma, gelirlerin eklenmesi ve "bu ay eklendi" işaretleri birlikte yazılır;
    // yarıda kalırsa hiçbiri yazılmaz, aynı ay iki kez gelir eklenmez.
    override suspend fun addDue(today: LocalDate) {
        val thisMonth = YearMonth.from(today)
        database.withTransaction {
            for (r in dao.getRecurringOnce()) {
                if (!isIncomeDue(r, today)) continue
                dao.insertIncome(
                    Income(
                        name = r.name,
                        amountInKurus = r.amountInKurus,
                        date = chargeDateIn(thisMonth, r.dayOfMonth),
                        recurringId = r.id,
                    ),
                )
                dao.updateRecurring(r.copy(lastAddedMonth = thisMonth.toString()))
            }
        }
    }

    override suspend fun deleteAll() {
        database.withTransaction {
            dao.deleteAllIncomes()
            dao.deleteAllRecurring()
        }
    }
}
