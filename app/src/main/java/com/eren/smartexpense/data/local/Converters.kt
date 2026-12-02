/*
 * Converters.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Room'un kendiliğinden saklayamadığı LocalDate (tarih) tipini yazıya,
 *   yazıyı da tekrar LocalDate'e çeviren iki küçük fonksiyon içerir:
 *     fromDate -> LocalDate(2026-12-02)  =>  "2026-12-02"   (veritabanına yazarken)
 *     toDate   -> "2026-12-02"           =>  LocalDate(2026-12-02)   (veritabanından okurken)
 *
 * Ne işe yarar:
 *   SQLite sadece sayı, ondalıklı sayı, yazı ve byte dizisi saklayabilir. Expense'teki
 *   date alanı LocalDate olduğu için Room "bunu nasıl saklayayım?" diye takılır.
 *   Bu dosya Room'a çeviriyi öğretir. Room kaydederken ve okurken bu fonksiyonları
 *   kendisi çağırır, biz hiçbir yerde elle çağırmayız.
 *
 * Kullandığı dosyalar:
 *   - Room kütüphanesi      -> @TypeConverter etiketi
 *   - java.time.LocalDate   -> tarih tipi
 *
 * Bu dosyayı kullanan:
 *   - (6d'de) data/local/ExpenseDatabase.kt -> @TypeConverters(Converters::class) ile Room'a tanıtılacak
 *   - test/.../data/local/ConvertersTest.kt  -> birim testleri
 *
 * Neden yazı ("2026-12-02") olarak saklıyoruz?
 *   Bu biçimde (ISO 8601, yıl-ay-gün) yazılar alfabetik sıralanınca tarih sırasına da
 *   girer: "2026-11-30" < "2026-12-01". Böylece veritabanında "tarihe göre sırala"
 *   doğru çalışır. Ayrıca veritabanına bakınca insan da okuyabilir.
 */
package com.eren.smartexpense.data.local

import androidx.room.TypeConverter
import java.time.LocalDate

// class: Room bu sınıftan kendisi bir nesne oluşturup fonksiyonlarını çağıracak.
class Converters {

    // @TypeConverter: "bu fonksiyon bir tip çevirici" diye Room'a (KSP'ye) haber verir.
    // Room bir LocalDate'i kaydetmesi gerektiğinde, parametresi LocalDate olan bu fonksiyonu bulur.
    // toString(): LocalDate zaten "2026-12-02" biçiminde yazılıyor.
    @TypeConverter
    fun fromDate(date: LocalDate): String = date.toString()

    // Ters yön: veritabanından gelen yazıyı tekrar LocalDate yapar.
    // LocalDate.parse: "2026-12-02" yazısını okuyup tarihe çevirir.
    @TypeConverter
    fun toDate(text: String): LocalDate = LocalDate.parse(text)
}
