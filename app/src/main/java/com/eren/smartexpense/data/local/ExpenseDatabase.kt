/*
 * ExpenseDatabase.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulamanın veritabanı dosyasını ("smart_expense.db") tarif eder ve açar: içinde hangi
 *   tablolar var (Expense, Subscription), hangi tip çeviricileri kullanılıyor (Converters), tablolara hangi
 *   DAO ile ulaşılıyor (expenseDao, subscriptionDao). MIGRATION_1_2: sürüm 1'den 2'ye geçişte tabloya fromReceipt
 *   sütununu ekleyen göç (migration). MIGRATION_2_3: abonelikler tablosunu ve harcamalara subscriptionId sütununu ekler.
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
import com.eren.smartexpense.data.model.Income
import com.eren.smartexpense.data.model.RecurringIncome
import com.eren.smartexpense.data.model.Subscription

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

// MIGRATION_2_3: sürüm 2'den 3'e. İki değişiklik var (Room ikisini tek işlemde çalıştırır):
//   (a) expenses tablosuna subscriptionId sütunu: "bu harcama hangi abonelikten geldi". Boş (null) olabilir,
//       eski satırlarda null kalır; null'a izin veren sütunun DEFAULT'u gerekmez. Expense.subscriptionId (Long?) ile birebir.
//   (b) yeni subscriptions tablosu. CREATE TABLE satırı, Room'un Subscription sınıfından ürettiği SQL'in
//       birebir kopyası olmalı (sütun adı, tip, NOT NULL); Room göçten sonra tabloyu kontrol eder, farklıysa hata verir.
//       Yıkıcı "her şeyi sil" seçeneği yok: kullanıcının harcamaları korunur.
val MIGRATION_2_3: Migration = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE expenses ADD COLUMN subscriptionId INTEGER")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `subscriptions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `amountInKurus` INTEGER NOT NULL, `category` TEXT NOT NULL, " +
                "`dayOfMonth` INTEGER NOT NULL, `icon` TEXT NOT NULL, `lastChargedMonth` TEXT)",
        )
    }
}

// MIGRATION_3_4: sürüm 3'ten 4'e. subscriptions tablosuna remainingInstallments sütunu: "kaç taksit kaldı".
// Boş (null) olabilir: eski abonelikler süresiz sayılır, null kalır. Subscription.remainingInstallments (Int?)
// ile birebir; null'a izin veren sütunda NOT NULL / DEFAULT yok (Room'un ürettiği SQL de böyle).
val MIGRATION_3_4: Migration = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE subscriptions ADD COLUMN remainingInstallments INTEGER")
    }
}

// MIGRATION_4_5: sürüm 4'ten 5'e ("Borçlarım"). subscriptions tablosuna üç sütun:
//   kind (tür; NOT NULL + DEFAULT 'SUBSCRIPTION': eski satırlar abonelik kalır), totalInstallments ve
//   totalPriceInKurus (ikisi de null'a izin verir, sadece taksitli alışverişte dolu).
// Sonra UPDATE: eskiden "taksit" olarak girilmiş satırlar (remainingInstallments dolu) artık KREDİ (LOAN) sayılır;
// kategori ve simgeleri değişmez, her ay yine harcama olarak eklenmeye devam eder.
val MIGRATION_4_5: Migration = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE subscriptions ADD COLUMN kind TEXT NOT NULL DEFAULT 'SUBSCRIPTION'")
        db.execSQL("ALTER TABLE subscriptions ADD COLUMN totalInstallments INTEGER")
        db.execSQL("ALTER TABLE subscriptions ADD COLUMN totalPriceInKurus INTEGER")
        db.execSQL("UPDATE subscriptions SET kind = 'LOAN' WHERE remainingInstallments IS NOT NULL")
    }
}

// MIGRATION_5_6: sürüm 5'ten 6'ya ("Gelirlerim"). Sadece iki YENİ tablo oluşturur; mevcut tablolara ve verilere
// dokunmaz. CREATE TABLE satırları Room'un Income ve RecurringIncome sınıflarından ürettiği SQL'in birebir kopyası.
//   incomes           -> gerçekleşmiş gelirler (tek seferlik + her ay eklenenler)
//   recurring_incomes -> her ay gelen gelir şablonları (maaş gibi)
val MIGRATION_5_6: Migration = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `incomes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `amountInKurus` INTEGER NOT NULL, `date` TEXT NOT NULL, `recurringId` INTEGER)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `recurring_incomes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `amountInKurus` INTEGER NOT NULL, `dayOfMonth` INTEGER NOT NULL, " +
                "`lastAddedMonth` TEXT)",
        )
    }
}

// MIGRATION_6_7: sürüm 6'dan 7'ye ("Maaşın yattı mı?" kartı). İki sütun eklenir, veriler aynen kalır:
//   recurring_incomes.snoozedUntil -> "Henüz değil" ertelemesi (boş = ertelenmemiş)
//   incomes.isExtra                -> ek ödeme mi (varsayılan 0 = hayır; eski satırların hepsi asıl gelir)
val MIGRATION_6_7: Migration = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE recurring_incomes ADD COLUMN snoozedUntil TEXT")
        db.execSQL("ALTER TABLE incomes ADD COLUMN isExtra INTEGER NOT NULL DEFAULT 0")
        // Eski sürümde "bu ay eklendi" boşsa yeni kural bunu "hiç sorulmadı" sayıp olmayan geçen ayı sorardı:
        // boş olanları "geçen aya kadar cevaplandı" yaparız.
        db.execSQL(
            "UPDATE recurring_incomes SET lastAddedMonth = strftime('%Y-%m', 'now', 'localtime', 'start of month', '-1 month') " +
                "WHERE lastAddedMonth IS NULL",
        )
    }
}

// MIGRATION_7_8: sürüm 7'den 8'e ("Kira ödendi mi?" sorusu). subscriptions tablosuna beş sütun eklenir, veriler aynen
// kalır. askFirst = 0: eski ödemeler otomatik eklenmeye devam eder, kullanıcı isterse "Bana sor"u kendisi açar.
val MIGRATION_7_8: Migration = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE subscriptions ADD COLUMN askFirst INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE subscriptions ADD COLUMN amountVaries INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE subscriptions ADD COLUMN snoozedUntil TEXT")
        db.execSQL("ALTER TABLE subscriptions ADD COLUMN lastAnswer TEXT")
        db.execSQL("ALTER TABLE subscriptions ADD COLUMN lastExpenseId INTEGER")
    }
}

// @Database:
//   entities = [Expense::class, Subscription::class] -> bu veritabanındaki tablolar: Expense ("expenses")
//                  ve Subscription ("subscriptions").
//   version = 3 -> tablo yapısının sürümü. Sürüm 1'de fromReceipt sütunu yoktu; eklenince 2 oldu (MIGRATION_1_2).
//                  Abonelikler gelince 3 oldu (MIGRATION_2_3), taksit sütunu gelince 4 (MIGRATION_3_4),
//                  Borçlarım gelince 5 (MIGRATION_4_5), Gelirlerim gelince 6 (MIGRATION_5_6),
//                  gelir onay kartı gelince 7 (MIGRATION_6_7), ödeme soruları gelince 8 (MIGRATION_7_8).
//   exportSchema = false -> tablo yapısını ayrıca bir JSON dosyasına yazma. Yayından önce
//                  migration'ları test etmek için true yapılabilir; şimdilik gerek yok.
// @TypeConverters (sonu s'li): "bu veritabanında Converters sınıfındaki çeviricileri kullan".
//   Böylece Room, Expense.date (LocalDate) alanını nasıl saklayacağını öğrenir.
@Database(
    entities = [Expense::class, Subscription::class, Income::class, RecurringIncome::class],
    version = 8,
    exportSchema = false,
)
@TypeConverters(Converters::class)
// abstract class: bazı fonksiyonlarının gövdesi yok (expenseDao); gövdeyi KSP yazıyor.
// : RoomDatabase() -> Room'un hazır veritabanı sınıfından kalıtım (MainActivity : AppCompatActivity() gibi).
abstract class ExpenseDatabase : RoomDatabase() {

    // Tabloya ulaşmak için DAO'yu veren fonksiyon.
    abstract fun expenseDao(): ExpenseDao

    abstract fun subscriptionDao(): SubscriptionDao

    abstract fun incomeDao(): IncomeDao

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
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
                    .build()
                    .also { instance = it }       // also: oluşanı instance'a da koy, sonra döndür
            }
        }
    }
}
