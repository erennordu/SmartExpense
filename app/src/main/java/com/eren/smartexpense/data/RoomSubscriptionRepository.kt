/*
 * RoomSubscriptionRepository.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   SubscriptionRepository sözleşmesinin Room (SQLite) ile çalışan gerçek hali.
 *   add/update/delete doğrudan SubscriptionDao'ya gider. chargeDue: ödeme günü gelmiş her aboneliği
 *   harcama olarak ekler.
 *
 * Ne işe yarar:
 *   Ekran ve ViewModel sadece SubscriptionRepository arayüzünü bilir; veritabanı ayrıntısı burada saklı.
 *   Otomatik harcama mantığının (ne zaman, nasıl) yaşadığı yer burası.
 *
 * Kullandığı dosyalar:
 *   - data/SubscriptionRepository.kt               -> uyguladığı sözleşme
 *   - data/local/ExpenseDatabase.kt                -> withTransaction ve DAO'lar
 *   - data/local/SubscriptionDao.kt, ExpenseDao.kt -> tablolara erişim
 *   - data/subscriptions/SubscriptionCharging.kt   -> isDue, chargeDateIn, initialLastChargedMonth
 *
 * Bu dosyayı kullananlar:
 *   - AppContainer.kt -> subscriptionRepository olarak kurar
 *   - MainViewModel.kt (açılışta chargeDue), abonelik ekranları (arayüz tipi üzerinden)
 */
package com.eren.smartexpense.data

import androidx.room.withTransaction
import com.eren.smartexpense.data.local.ExpenseDatabase
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.subscriptions.chargeDateIn
import com.eren.smartexpense.data.subscriptions.initialLastChargedMonth
import com.eren.smartexpense.data.subscriptions.isDue
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth

class RoomSubscriptionRepository(private val database: ExpenseDatabase) : SubscriptionRepository {

    private val subscriptionDao = database.subscriptionDao()
    private val expenseDao = database.expenseDao()

    override val subscriptions: Flow<List<Subscription>> = subscriptionDao.getAll()

    // Başlangıç değeri: ödeme günü bu ay geçtiyse bu ay "eklendi" sayılır (geriye dönük harcama yok).
    override suspend fun add(subscription: Subscription, today: LocalDate): Long =
        subscriptionDao.insert(
            subscription.copy(lastChargedMonth = initialLastChargedMonth(subscription.dayOfMonth, today)),
        )

    override suspend fun update(subscription: Subscription) = subscriptionDao.update(subscription)

    // Geçmişte eklenen harcamalar silinmez (harcamadaki subscriptionId sadece bir sayı, bağ değil).
    override suspend fun delete(subscription: Subscription) = subscriptionDao.delete(subscription)

    override suspend fun deleteAll() = subscriptionDao.deleteAll()

    // Sadece İÇİNDE BULUNULAN ay işlenir: uygulama aylarca açılmadıysa kaçan eski aylar geriye dönük
    // eklenmez (telafi yok). Her abonelik için harcamanın eklenmesi ve "bu ay eklendi" işaretinin
    // yazılması TEK işlemde (transaction) yapılır: ya ikisi birden olur ya hiçbiri; yarıda kalırsa
    // aynı ay iki kez harcama yazılmaz.
    override suspend fun chargeDue(today: LocalDate) {
        val thisMonth = YearMonth.from(today)
        for (sub in subscriptionDao.getAllOnce()) {
            if (!isDue(sub, today)) continue
            database.withTransaction {
                expenseDao.insert(
                    Expense(
                        storeName = sub.name,
                        amountInKurus = sub.amountInKurus,
                        date = chargeDateIn(thisMonth, sub.dayOfMonth),
                        category = sub.category,
                        subscriptionId = sub.id,
                    ),
                )
                // Taksitliyse kalan taksit 1 azalır (aynı işlemde: harcama + işaret + sayaç birlikte yazılır).
                // Süresiz abonelikte remainingInstallments null kalır; ?.minus(1) null'a dokunmaz.
                subscriptionDao.update(
                    sub.copy(
                        lastChargedMonth = thisMonth.toString(),
                        remainingInstallments = sub.remainingInstallments?.minus(1),
                    ),
                )
            }
        }
    }
}
