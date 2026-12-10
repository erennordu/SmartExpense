/*
 * Converters.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Room'un kendiliğinden saklayamadığı LocalDate (tarih) tipi için iki küçük çevirici:
 *     fromDate -> LocalDate(2026-12-02)  =>  "2026-12-02"           (veritabanına yazarken)
 *     toDate   -> "2026-12-02"           =>  LocalDate(2026-12-02)  (veritabanından okurken)
 *
 * Ne işe yarar:
 *   SQLite sadece sayı, ondalıklı sayı, yazı ve byte dizisi saklayabilir. Expense'teki date
 *   alanı LocalDate olduğu için Room "bunu nasıl saklayayım?" diye takılır. Bu dosya Room'a
 *   çeviriyi öğretir. Room kaydederken ve okurken bu fonksiyonları kendisi çağırır; biz hiçbir
 *   yerde elle çağırmayız.
 *
 * Kullandığı dosyalar:
 *   - Room kütüphanesi    -> @TypeConverter etiketi
 *   - java.time.LocalDate -> tarih tipi
 *
 * Bu dosyayı kullananlar:
 *   - data/local/ExpenseDatabase.kt         -> @TypeConverters(Converters::class) ile Room'a tanıtır
 *   - test/.../data/local/ConvertersTest.kt -> birim testleri
 *
 * Neden yazı ("2026-12-02") olarak saklıyoruz?
 *   Bu biçimde (ISO 8601, yıl-ay-gün) yazılar alfabetik sıralanınca tarih sırasına da girer:
 *   "2026-11-30" < "2026-12-01". Böylece ExpenseDao'daki "ORDER BY date" doğru çalışır.
 *   Ayrıca veritabanına bakan bir insan da tarihi okuyabilir.
 */
package com.eren.smartexpense.data.local

import androidx.room.TypeConverter
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.SubscriptionIcon
import java.time.LocalDate

// Room bu sınıftan kendisi bir nesne oluşturup fonksiyonlarını çağırır.
class Converters {

    // @TypeConverter: "bu fonksiyon bir tip çevirici" diye Room'a (KSP'ye) haber verir.
    // Room bir LocalDate kaydetmesi gerektiğinde, parametresi LocalDate olan bu fonksiyonu bulur.
    // toString(): LocalDate zaten "2026-12-02" biçiminde yazılıyor.
    @TypeConverter
    fun fromDate(date: LocalDate): String = date.toString()

    // Ters yön: LocalDate.parse veritabanından gelen "2026-12-02" yazısını tekrar tarihe çevirir.
    @TypeConverter
    fun toDate(text: String): LocalDate = LocalDate.parse(text)

    // Abonelik simgesi: enum'un adını ("FILM") yazı olarak saklar.
    // Okurken fromStored kullanılır: tanınmayan değer çökmez, OTHER olur.
    @TypeConverter
    fun fromIcon(icon: SubscriptionIcon): String = icon.name

    @TypeConverter
    fun toIcon(text: String): SubscriptionIcon = SubscriptionIcon.fromStored(text)

    // Ödeme türü: enum'un adını ("LOAN") yazı olarak saklar; tanınmayan değer SUBSCRIPTION olur.
    @TypeConverter
    fun fromKind(kind: PaymentKind): String = kind.name

    @TypeConverter
    fun toKind(text: String): PaymentKind = PaymentKind.fromStored(text)
}
