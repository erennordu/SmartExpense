/*
 * ExpenseDatabase.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulamanın veritabanı dosyasını ("smart_expense.db") tarif eder ve açar:
 *   içinde hangi tablolar var (Expense), hangi tip çeviricileri kullanılıyor (Converters),
 *   tablolara hangi DAO ile ulaşılıyor (expenseDao).
 *
 * Ne işe yarar:
 *   Room'un giriş kapısı. Room, @Database etiketini görünce bütün tabloları ve
 *   DAO'ları birlikte kontrol eder ve asıl kodu (ExpenseDatabase_Impl) üretir.
 *   Veritabanını açmak pahalı bir iş olduğu için uygulamada TEK bir kopya olmalı:
 *   getDatabase() bunu garanti ediyor.
 *
 * Kullandığı dosyalar:
 *   - data/model/Expense.kt      -> tablo (entities)
 *   - data/local/Converters.kt   -> LocalDate <-> yazı çevirici
 *   - data/local/ExpenseDao.kt   -> tabloya erişim
 *
 * Bu dosyayı kullananlar:
 *   - AppContainer.kt (SmartExpenseApplication içinde) -> getDatabase(context) ile açıyor
 *   - androidTest/.../ExpenseDaoTest.kt -> testte bellekte geçici bir kopyasını açıyor
 */
package com.eren.smartexpense.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.eren.smartexpense.data.model.Expense

// @Database:
//   entities = [Expense::class] -> bu veritabanında bir tablo var: Expense ("expenses").
//                                  İleride yeni tablo eklenirse bu listeye eklenir.
//   version = 1   -> tablo yapısının sürümü. Uygulama yayınlandıktan sonra tabloya sütun
//                    eklersek sürümü 2 yapıp "migration" (geçiş) yazmamız gerekecek.
//   exportSchema = false -> tablo yapısını ayrıca bir JSON dosyasına yazma. Yayından önce
//                    migration'ları test etmek için true yapılabilir; şimdilik gerek yok.
// @TypeConverters (sonu s'li): "bu veritabanında Converters sınıfındaki çeviricileri kullan".
//   Böylece Room Expense.date (LocalDate) alanını nasıl saklayacağını öğreniyor.
@Database(entities = [Expense::class], version = 1, exportSchema = false)
@TypeConverters(Converters::class)
// abstract class: bazı fonksiyonlarının gövdesi yok (expenseDao). Gövdeyi KSP yazıyor.
// : RoomDatabase() -> Room'un hazır veritabanı sınıfından kalıtım (MainActivity : ComponentActivity() gibi).
abstract class ExpenseDatabase : RoomDatabase() {

    // Tabloya ulaşmak için DAO'yu veren fonksiyon. İçini KSP yazıyor.
    abstract fun expenseDao(): ExpenseDao

    // companion object: sınıfın kendisine ait (nesne oluşturmadan çağrılabilen) kısım.
    // ExpenseDatabase.getDatabase(context) diye kullanılıyor.
    companion object {

        // Açılmış veritabanının tek kopyası. Başta null (henüz açılmadı).
        // @Volatile: birden fazla iş parçacığı (thread) aynı anda bakarsa hepsi güncel değeri görsün.
        @Volatile
        private var instance: ExpenseDatabase? = null

        // Varsa açık olanı ver, yoksa aç ve sakla. (viewModel() fonksiyonunun "varsa eskisini ver" mantığı gibi.)
        fun getDatabase(context: Context): ExpenseDatabase {
            // ?: -> instance null değilse onu döndür, null ise süslü parantezdekini çalıştır.
            // synchronized: iki yerden aynı anda çağrılırsa veritabanı iki kez açılmasın; sırayla girsinler.
            return instance ?: synchronized(this) {
                // İçeride bir kez daha bakıyoruz: biz kapıda beklerken önceki giren veritabanını
                // açmış olabilir. Açtıysa onu ver, ikinci bir tane açma.
                instance ?: Room.databaseBuilder(
                    context.applicationContext,   // uygulamanın kendisi (tek bir ekran değil), uygulama yaşadıkça yaşar
                    ExpenseDatabase::class.java,  // hangi veritabanı sınıfı
                    "smart_expense.db",           // telefondaki dosyanın adı
                )
                    .build()
                    .also { instance = it }       // also: oluşanı instance'a da koy, sonra döndür
            }
        }
    }
}
