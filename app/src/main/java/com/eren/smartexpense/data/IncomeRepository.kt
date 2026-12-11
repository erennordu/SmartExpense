/*
 * IncomeRepository.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Gelirle ilgili her işin sözleşmesi (IncomeRepository arayüzü) ve onun Room ile çalışan hali
 *   (RoomIncomeRepository). Düzenli gelir artık sessizce eklenmez: confirm (onayla), snooze (ertele), addExtra (ek ödeme).
 *
 * Ne işe yarar:
 *   Ekranlar (ViewModel'ler) veritabanını bilmeden sadece arayüzle konuşur; testte sahte depo verilebilir.
 *   Abonelik deposundaki chargeDue'nun gelir tarafındaki ikizi burada.
 *
 * Kullandığı dosyalar:
 *   - data/local/ExpenseDatabase.kt, data/local/IncomeDao.kt -> tablolar ve withTransaction
 *   - data/subscriptions/SubscriptionCharging.kt             -> chargeDateIn
 *
 * Bu dosyayı kullananlar:
 *   - AppContainer.kt (incomeRepository), MainViewModel.kt (Tüm verileri sil),
 *     ui/income/..., ui/home/HomeViewModel.kt (onay kartı)
 */
package com.eren.smartexpense.data

import androidx.room.withTransaction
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

    // Şablonu ekler. Gelir SESSİZCE eklenmez: günü geldiyse ana sayfadaki "yattı mı?" kartı sorar.
    // Geçen ay "cevaplandı" yazılır ki yeni şablon için geçen ay da sorulmasın.
    suspend fun addRecurring(r: RecurringIncome, today: LocalDate)

    // Şablonun adını, tutarını ve gününü değiştirir. Bu ay zaten onaylandıysa bu ayın ASIL gelir satırı da düzeltilir
    // (yanlış yazılan maaş tutarı düzelsin; ek ödemeye ve geçmiş aylara dokunulmaz).
    suspend fun updateRecurring(r: RecurringIncome, today: LocalDate)

    // Şablonu siler. Geçmiş aylarda eklenmiş gelirler ve ek ödemeler KALIR; bu ayın otomatik eklenmiş asıl satırı
    // silinir (o satır listede ayrıca görünmediği için başka türlü silinemezdi).
    suspend fun deleteRecurring(r: RecurringIncome, today: LocalDate)

    // "Evet, yattı": o ayın gelirini (şablon tutarı ya da yazılan farklı tutar) gelir gününe ekler ve ayı cevaplandı
    // sayar. Tek işlem; aynı ay ikinci kez eklenmez.
    suspend fun confirm(recurringId: Long, month: YearMonth, amountInKurus: Long? = null)

    // "Henüz değil": kart yarına kadar gizlenir (snoozedUntil = bugün + 1).
    suspend fun snooze(recurringId: Long, today: LocalDate)

    // "+ Prim / ek ödeme": şablonla aynı recurringId'li, ayrı bir tek seferlik gelir satırı. Ana gelirin cevabını etkilemez.
    suspend fun addExtra(recurringId: Long, name: String, amountInKurus: Long, date: LocalDate)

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
    // Onaylanmış ASIL maaş satırı silinirse (yanlış "Evet, yattı" geri alınır) o ay yeniden "bekleyen" olur:
    // şablonun cevap işareti o aydan önceye çekilir. Ek ödeme ve tek seferlik gelir cevabı etkilemez.
    override suspend fun deleteOneTime(i: Income) {
        database.withTransaction {
            dao.deleteIncome(i)
            val id = i.recurringId
            if (id != null && !i.isExtra) {
                val r = dao.getRecurringById(id) ?: return@withTransaction
                val month = YearMonth.from(i.date)
                if (r.lastAddedMonth != null && r.lastAddedMonth >= month.toString()) {
                    dao.updateRecurring(r.copy(lastAddedMonth = month.minusMonths(1).toString()))
                }
            }
        }
    }

    override suspend fun addRecurring(r: RecurringIncome, today: LocalDate) {
        val previous = YearMonth.from(today).minusMonths(1).toString()
        dao.insertRecurring(r.copy(lastAddedMonth = previous, snoozedUntil = null))
    }

    // "Cevaplandı" (lastAddedMonth) ve erteleme bilgisi formdaki kopyadan DEĞİL veritabanındaki güncel satırdan alınır:
    // form açıkken kart onaylanmış olabilir; eski kopyayı yazarsak aynı ay ikinci kez sorulurdu.
    override suspend fun updateRecurring(r: RecurringIncome, today: LocalDate) {
        val thisMonth = YearMonth.from(today).toString()
        database.withTransaction {
            val current = dao.getRecurringById(r.id) ?: return@withTransaction
            dao.updateRecurring(r.copy(lastAddedMonth = current.lastAddedMonth, snoozedUntil = current.snoozedUntil))
            if (current.lastAddedMonth == thisMonth) {
                dao.updateAddedInMonth(r.id, r.name, current.amountInKurus, r.amountInKurus, thisMonth)
            }
        }
    }

    override suspend fun deleteRecurring(r: RecurringIncome, today: LocalDate) {
        database.withTransaction {
            dao.deleteAddedInMonth(r.id, YearMonth.from(today).toString())
            dao.deleteRecurring(r)
        }
    }

    // Tek işlem (transaction): şablonu o anki haliyle oku, cevaplandıysa çık, değilse gelir satırını ve "cevaplandı"
    // işaretini birlikte yaz; yarıda kalırsa hiçbiri yazılmaz, çift dokunuşta iki satır oluşmaz.
    override suspend fun confirm(recurringId: Long, month: YearMonth, amountInKurus: Long?) {
        database.withTransaction {
            val r = dao.getRecurringById(recurringId) ?: return@withTransaction
            if (r.lastAddedMonth != null && r.lastAddedMonth >= month.toString()) return@withTransaction
            dao.insertIncome(
                Income(
                    name = r.name,
                    amountInKurus = amountInKurus ?: r.amountInKurus,
                    date = chargeDateIn(month, r.dayOfMonth),
                    recurringId = r.id,
                ),
            )
            dao.updateRecurring(r.copy(lastAddedMonth = month.toString()))
        }
    }

    override suspend fun snooze(recurringId: Long, today: LocalDate) {
        database.withTransaction {
            val r = dao.getRecurringById(recurringId) ?: return@withTransaction
            dao.updateRecurring(r.copy(snoozedUntil = today.plusDays(1)))
        }
    }

    override suspend fun addExtra(recurringId: Long, name: String, amountInKurus: Long, date: LocalDate) {
        database.withTransaction {
            if (dao.getRecurringById(recurringId) == null) return@withTransaction
            dao.insertIncome(
                Income(name = name, amountInKurus = amountInKurus, date = date, recurringId = recurringId, isExtra = true),
            )
        }
    }

    override suspend fun deleteAll() {
        database.withTransaction {
            dao.deleteAllIncomes()
            dao.deleteAllRecurring()
        }
    }
}
