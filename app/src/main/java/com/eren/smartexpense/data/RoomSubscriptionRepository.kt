/*
 * RoomSubscriptionRepository.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   SubscriptionRepository sözleşmesinin Room (SQLite) ile çalışan gerçek hali.
 *   add/update/delete doğrudan SubscriptionDao'ya gider. chargeDue: ödeme günü gelmiş her aboneliği
 *   harcama olarak ekler. markPaid / skipMonth / snoozePayment / undoAnswer: "ödendi mi?" cevapları
 *   (kurallar data/subscriptions/PaymentQuestions.kt'de).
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
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.subscriptions.afterPaid
import com.eren.smartexpense.data.subscriptions.afterSkipped
import com.eren.smartexpense.data.subscriptions.afterUndo
import com.eren.smartexpense.data.subscriptions.canAnswer
import com.eren.smartexpense.data.subscriptions.startMonthForAsking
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
            subscription.copy(
                lastChargedMonth = if (subscription.askFirst) {
                    startMonthForAsking(subscription, today)
                } else {
                    initialLastChargedMonth(subscription.dayOfMonth, today)
                },
            ),
        )

    // "Bana sor" bu düzenlemede yeni açıldıysa eski aylar sorulmasın diye başlangıç ayı işaretlenir.
    override suspend fun update(subscription: Subscription) = database.withTransaction {
        val wasAsking = subscriptionDao.getById(subscription.id)?.askFirst == true
        val turnedOn = subscription.askFirst && !wasAsking
        subscriptionDao.update(
            if (turnedOn) {
                subscription.copy(lastChargedMonth = startMonthForAsking(subscription, LocalDate.now()))
            } else {
                subscription
            },
        )
    }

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
                val expenseId = expenseDao.insert(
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
                        lastAnswer = null,
                        lastExpenseId = expenseId,
                    ),
                )
            }
        }
    }

    // Okuma, kontrol ve yazma TEK işlemde: kart ve bildirim aynı anda "Ödedim" dese bile harcama bir kez eklenir.
    override suspend fun markPaid(id: Long, month: YearMonth, amountInKurus: Long?, today: LocalDate): Boolean =
        database.withTransaction {
            val sub = subscriptionDao.getById(id)
            if (sub == null || !canAnswer(sub, month, today)) return@withTransaction false
            val amount = amountInKurus ?: sub.amountInKurus
            // Kart ekstresi harcama değildir: içindeki alışverişler zaten tek tek girildi, iki kez sayılmasın.
            val expenseId = if (sub.kind == PaymentKind.CARD_STATEMENT) {
                null
            } else {
                expenseDao.insert(
                    Expense(storeName = sub.name, amountInKurus = amount, date = today, category = sub.category, subscriptionId = sub.id),
                )
            }
            subscriptionDao.update(afterPaid(sub, month, expenseId, amount))
            true
        }

    override suspend fun skipMonth(id: Long, month: YearMonth, today: LocalDate): Boolean = database.withTransaction {
        val sub = subscriptionDao.getById(id)
        if (sub == null || !canAnswer(sub, month, today)) return@withTransaction false
        subscriptionDao.update(afterSkipped(sub, month))
        true
    }

    override suspend fun snoozePayment(id: Long, today: LocalDate) = database.withTransaction {
        subscriptionDao.getById(id)?.let { subscriptionDao.update(it.copy(snoozedUntil = today.plusDays(1))) } ?: Unit
    }

    // Yalnızca o ayın cevabı hâlâ son cevapsa geri alınır (ikinci dokunuş ya da eski bir "Geri al" etkisizdir).
    override suspend fun undoAnswer(id: Long, month: YearMonth) = database.withTransaction {
        val sub = subscriptionDao.getById(id)
        if (sub == null || sub.lastAnswer == null || sub.lastChargedMonth != month.toString()) return@withTransaction
        sub.lastExpenseId?.let { expenseDao.deleteById(it) }
        subscriptionDao.update(afterUndo(sub, month))
    }
}
