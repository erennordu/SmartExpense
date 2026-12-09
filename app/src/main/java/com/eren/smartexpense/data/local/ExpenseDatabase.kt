/*
 * ExpenseDatabase.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulamanın veritabanı dosyasını ("smart_expense.db") tarif eder ve açar: içinde hangi
 *   tablolar var (Expense), hangi tip çeviricileri kullanılıyor (Converters), tablolara hangi
 *   DAO ile ulaşılıyor (expenseDao). MIGRATION_1_2: sürüm 1'den 2'ye geçişte tabloya fromReceipt
 *   sütununu ekleyen göç (migration).
 *
 * Ne işe yarar:
 *   Room'un giriş kapısı. Room, @Database etiketini görünce bütün tabloları ve DAO'ları birlikte
 *   kontrol eder ve asıl kodu (ExpenseDatabase_Impl) üretir. Veritabanını açmak pahalı bir iş
 *   olduğu için uygulamada TEK bir kopya olmalı: getDatabase() bunu garanti ediyor.
 *
 * Kullandığı dosyalar:
 *   - data/model/Expense.kt    -> tablo (entities)
 *   - data/local/Converters.kt -> LocalDate <-> yazı çevirici
 *   - data/local/ExpenseDao.kt -> tabloya erişim
 *
 * Bu dosyayı kullananlar:
 *   - AppContainer.kt                   -> getDatabase(context) ile açar, DAO'yu Repository'ye verir
 *   - androidTest/.../ExpenseDaoTest.kt -> testte bellekte geçici bir kopyasını açar
 *   - androidTest/.../MigrationTest.kt  -> sürüm 1 bir dosyayı MIGRATION_1_2 ile açıp satırların kaldığını dener
 */
package com.eren.smartexpense.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.eren.smartexpense.data.model.Expense

// Göç (migration): veritabanının YAPISI değiştiğinde (ör. yeni sütun) telefondaki eski dosyayı yeni yapıya
// çeviren adım. Uygulama güncellenince kullanıcının eski verisi silinmesin diye gerekli.
// Room açılışta dosyanın sürümüne bakar (1) ve @Database'deki sürümle (2) karşılaştırır; farklıysa
// 1'den 2'ye giden göçü bulup çalıştırır. Göç yoksa uygulama çöker (yıkıcı "her şeyi sil" seçeneğini
// bilerek kullanmıyoruz: kullanıcının harcamaları kaybolurdu).
// Migration(1, 2): "1'den 2'ye" göç. object : Migration(...) { } -> Migration'dan türeyen tek kopyalık nesne.
val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // ALTER TABLE ... ADD COLUMN: var olan tabloya yeni sütun ekler; eski satırlar yerinde kalır.
        // INTEGER NOT NULL DEFAULT 0: sütun boş olamaz, eski satırların hepsine 0 (= false, "elle girildi") yazılır.
        // Tanım, Expense.fromReceipt'in (@ColumnInfo(defaultValue = "0")) Room'daki karşılığıyla birebir aynı olmalı;
        // Room göçten sonra tabloyu kontrol eder, farklıysa hata verir.
        db.execSQL("ALTER TABLE expenses ADD COLUMN fromReceipt INTEGER NOT NULL DEFAULT 0")
    }
}

// @Database:
//   entities = [Expense::class] -> bu veritabanındaki tablolar. Şimdilik bir tane: Expense ("expenses").
//   version = 2 -> tablo yapısının sürümü. Sürüm 1'de fromReceipt sütunu yoktu; eklenince 2 oldu ve
//                  eski dosyalar için MIGRATION_1_2 yazıldı (yukarıda).
//   exportSchema = false -> tablo yapısını ayrıca bir JSON dosyasına yazma. Yayından önce
//                  migration'ları test etmek için true yapılabilir; şimdilik gerek yok.
// @TypeConverters (sonu s'li): "bu veritabanında Converters sınıfındaki çeviricileri kullan".
//   Böylece Room, Expense.date (LocalDate) alanını nasıl saklayacağını öğrenir.
@Database(entities = [Expense::class], version = 2, exportSchema = false)
@TypeConverters(Converters::class)
// abstract class: bazı fonksiyonlarının gövdesi yok (expenseDao); gövdeyi KSP yazıyor.
// : RoomDatabase() -> Room'un hazır veritabanı sınıfından kalıtım (MainActivity : AppCompatActivity() gibi).
abstract class ExpenseDatabase : RoomDatabase() {

    // Tabloya ulaşmak için DAO'yu veren fonksiyon.
    abstract fun expenseDao(): ExpenseDao

    // companion object: sınıfın kendisine ait, nesne oluşturmadan çağrılabilen kısım.
    // Bu sayede ExpenseDatabase.getDatabase(context) diye çağrılabiliyor.
    companion object {

        // Açılmış veritabanının tek kopyası. Başta null (henüz açılmadı).
        // @Volatile: birden fazla iş parçacığı (thread) aynı anda bakarsa hepsi güncel değeri görsün.
        @Volatile
        private var instance: ExpenseDatabase? = null

        // Açık bir veritabanı varsa onu verir, yoksa açar, saklar ve verir.
        fun getDatabase(context: Context): ExpenseDatabase {
            // ?: (Elvis): solundaki null değilse onu döndürür, null ise sağındakini çalıştırır.
            // synchronized: iki yerden aynı anda çağrılırsa veritabanı iki kez açılmasın; sırayla girsinler.
            return instance ?: synchronized(this) {
                // İçeride bir kez daha bakıyoruz: biz kapıda beklerken önceki giren veritabanını
                // açmış olabilir. Açtıysa onu ver, ikinci bir tane açma.
                instance ?: Room.databaseBuilder(
                    // applicationContext: tek bir ekranın değil, uygulamanın bağlamı. Uygulama yaşadıkça
                    // yaşar; bir ekranın context'ini saklasaydık ekran kapanınca bellekte asılı kalırdı.
                    context.applicationContext,
                    ExpenseDatabase::class.java,  // hangi veritabanı sınıfı
                    "smart_expense.db",           // telefondaki dosyanın adı
                )
                    // addMigrations: eski sürümdeki dosyayı açarken kullanılacak göçler.
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }       // also: oluşanı instance'a da koy, sonra döndür
            }
        }
    }
}
