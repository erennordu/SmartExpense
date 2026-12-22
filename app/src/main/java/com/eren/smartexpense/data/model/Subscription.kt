/*
 * Subscription.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Bir aboneliğin (her ay tekrar eden ödeme: dizi platformu, müzik, spor salonu ...) veritabanındaki
 *   satırını tanımlar. Room bu sınıftan "subscriptions" tablosunu oluşturur.
 *
 * Ne işe yarar:
 *   Kullanıcı aboneliği bir kez girer; uygulama her ay ödeme günü gelince onu kendisi harcama olarak ekler.
 *   lastChargedMonth "bu ay zaten eklendi mi?" sorusunun cevabıdır: aynı ay iki kez eklenmesin diye.
 *
 * Kullandığı dosyalar:
 *   - data/model/Category.kt          -> eklenecek harcamanın kategorisi
 *   - data/model/SubscriptionIcon.kt  -> listede görünen simge
 *   - data/model/PaymentKind.kt       -> satırın türü (abonelik / taksitli alışveriş / kredi / kart ekstresi)
 *   - data/local/Converters.kt        -> Category / SubscriptionIcon gibi tipleri tabloya yazıya çevirerek saklar
 *
 * Bu dosyayı kullananlar:
 *   - data/local/... (DAO, veritabanı), data/SubscriptionRepository.kt, ui/subscriptions/...
 */
package com.eren.smartexpense.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.io.Serializable
import java.time.LocalDate

@Entity(tableName = "subscriptions")
data class Subscription(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    // Aboneliğin adı (ör. "Netflix"); harcama eklenince mağaza adı olarak bu yazılır.
    val name: String,
    // Aylık tutar, kuruş cinsinden (₺149,99 -> 14999). Para hep Long kuruş olarak tutuluyor (yuvarlama hatası olmasın).
    val amountInKurus: Long,
    val category: Category,
    // Her ayın kaçında ödendiği: 1..31. Ay o kadar çekmiyorsa (ör. 31 ve Nisan) ayın son günü sayılır.
    val dayOfMonth: Int,
    val icon: SubscriptionIcon = SubscriptionIcon.OTHER,
    // En son hangi ay için harcama eklendi: "2026-12" biçiminde (YearMonth.toString()). Hiç eklenmediyse null.
    val lastChargedMonth: String? = null,
    // Taksitse kaç taksit kaldığı (ör. 3); her otomatik harcamada 1 azalır. 0 = taksitler bitti ("Tamamlandı"):
    // artık harcama eklenmez, yaklaşanlarda ve aylık toplamda görünmez. null = süresiz (Netflix gibi).
    val remainingInstallments: Int? = null,
    // Satırın türü: abonelik, taksitli alışveriş, kredi ya da kart ekstresi. Eski satırlar SUBSCRIPTION sayılır.
    val kind: PaymentKind = PaymentKind.SUBSCRIPTION,
    // Sadece taksitli alışverişte: toplam taksit sayısı ("4/12" göstermek için).
    val totalInstallments: Int? = null,
    // Sadece taksitli alışverişte: girilen toplam fiyat (kuruş); düzenlerken aynen geri doldurmak için.
    val totalPriceInKurus: Long? = null,
    // --- "Bana sor" (kurallar: data/subscriptions/PaymentQuestions.kt) ---
    // true: ödeme günü harcama kendiliğinden eklenmez, "ödendi mi?" diye sorulur. Kira gibi elle ödenenler için.
    // @ColumnInfo(defaultValue): eski satırlar göçte 0 (hayır) alır, yani eskisi gibi otomatik kalır.
    @ColumnInfo(defaultValue = "0")
    val askFirst: Boolean = false,
    // true: tutar her ay değişir (elektrik, su); "Ödedim" yerine tutar sorulur, amountInKurus son ödenen tutardır.
    @ColumnInfo(defaultValue = "0")
    val amountVaries: Boolean = false,
    // "Henüz değil" denince yarının tarihi; o güne kadar sorulmaz.
    val snoozedUntil: LocalDate? = null,
    // lastChargedMonth ayına verilen cevap; null = otomatik eklendi ya da hiç sorulmadı.
    val lastAnswer: PaymentAnswer? = null,
    // O cevabın (ya da otomatik eklemenin) oluşturduğu harcama; "Geri al" bunu siler.
    val lastExpenseId: Long? = null,
) : Serializable { // bayta çevrilebilir: sohbet saklanırken gerekir (ui/ask/ChatSaver.kt)
    // Taksitleri bitmiş mi? (Süresizler hiç bitmez.)
    val isFinished: Boolean get() = remainingInstallments != null && remainingInstallments <= 0
}
