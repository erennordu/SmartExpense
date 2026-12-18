/*
 * MigrationTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Telefonda sürüm 1 (fromReceipt sütunu YOK) bir veritabanı dosyasını elle, düz SQL ile kurar,
 *   içine bir harcama yazar, sonra dosyayı Room ile MIGRATION_1_2 vererek açar ve harcamanın
 *   bütün alanlarının aynen durduğunu, yeni fromReceipt alanının da false geldiğini kontrol eder.
 *
 * Ne işe yarar:
 *   Kullanıcının telefonundaki gerçek veri sürüm 1 dosyasında. Uygulama güncellenince bu dosya göçle
 *   (migration) sürüm 2'ye çevrilir. Göç yanlış yazılırsa ya uygulama açılışta çöker ya da harcamalar
 *   kaybolur. Bu test bunu emülatörde, gerçek SQLite ile dener.
 *   Neden dosya elle kuruluyor: Room'un hazır göç test aracı (MigrationTestHelper) dışa aktarılmış şema
 *   dosyası ister; projede exportSchema = false. Bu yüzden sürüm 1 tablosunu Room'un o zaman ürettiği
 *   SQL'in birebir kopyasıyla kendimiz kuruyoruz.
 *
 * Kullandığı dosyalar:
 *   - main/.../data/local/ExpenseDatabase.kt -> açılan veritabanı ve MIGRATION_1_2
 *   - main/.../data/local/ExpenseDao.kt      -> göçten sonra satırları okumak için getAll()
 *   - main/.../data/model/Expense.kt, Category.kt -> beklenen değerler
 *   - android.database.sqlite (Android'in kendi SQLite'ı) -> sürüm 1 dosyasını Room olmadan kurmak için
 *
 * Bu dosyayı kullananlar:
 *   - Uygulama kullanmıyor. Sadece ./gradlew connectedDebugAndroidTest (emülatörde) çalıştırıyor.
 */
package com.eren.smartexpense.data.local

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.model.Income
import com.eren.smartexpense.data.model.RecurringIncome
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.model.SubscriptionIcon
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    // Gerçek uygulamanın dosyasıyla (smart_expense.db) karışmasın diye ayrı bir ad.
    private val dbName = "migration-test.db"

    // Her testten önce ve sonra test dosyasını sil: önceki çalıştırmadan kalan dosya sonucu bozmasın.
    @Before
    @After
    fun deleteFile() {
        context.deleteDatabase(dbName)
    }

    @Test
    fun migrate1to2_keepsRows() = runBlocking {
        // 1) Sürüm 1 dosyasını Room OLMADAN kur. CREATE TABLE satırı, Room'un sürüm 1 için ürettiği
        //    koddan (ExpenseDatabase_Impl) birebir kopyalandı: fromReceipt sütunu yok.
        //    room_master_table ve kimlik özeti (identity hash) de Room'un yazdığı gibi: gerçek telefondaki dosya da böyle.
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        val v1 = SQLiteDatabase.openOrCreateDatabase(file, null)
        v1.execSQL(
            "CREATE TABLE IF NOT EXISTS `expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`storeName` TEXT NOT NULL, `amountInKurus` INTEGER NOT NULL, `date` TEXT NOT NULL, " +
                "`category` TEXT NOT NULL, `note` TEXT)",
        )
        v1.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        v1.execSQL(
            "INSERT OR REPLACE INTO room_master_table (id,identity_hash) " +
                "VALUES(42, '4b690a033051b7bf8eea01876e7e91ea')",
        )
        // Kullanıcının emülatördeki gerçek kaydına benzeyen bir satır (tarih yazı olarak, kategori enum adıyla).
        v1.execSQL(
            "INSERT INTO expenses (id, storeName, amountInKurus, date, category, note) " +
                "VALUES (7, 'Migros', 12550, '2026-12-02', 'FOOD', 'Kahve')",
        )
        // version: SQLite dosyasının içindeki sürüm numarası (user_version). Room göç gerekip gerekmediğine buna bakar.
        v1.version = 1
        v1.close()

        // 2) Aynı dosyayı Room ile, göçü vererek aç. Yıkıcı (her şeyi silen) seçenek YOK:
        //    göç çalışmazsa test hata verir. Veritabanı artık sürüm 4: sürüm 1 dosyası 1->2->3->4 zinciriyle açılır
        //    (uygulama da AppContainer'da ikisini birlikte veriyor).
        val database = Room.databaseBuilder(context, ExpenseDatabase::class.java, dbName)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
            .build()
        try {
            val rows = database.expenseDao().getAll().first()

            // 3) Satır aynen duruyor, yeni alan false.
            assertEquals(1, rows.size)
            val expected = Expense(
                id = 7,
                storeName = "Migros",
                amountInKurus = 12550,
                date = LocalDate.of(2026, 12, 2),
                category = Category.FOOD,
                note = "Kahve",
                fromReceipt = false,
            )
            assertEquals(expected, rows.single())
            assertFalse(rows.single().fromReceipt)
        } finally {
            database.close()
        }
    }

    // Sürüm 2 dosyası (fromReceipt var; subscriptionId ve subscriptions tablosu yok) -> MIGRATION_2_3 ile açılır.
    @Test
    fun migrate2to3_keepsRowsAndAddsSubscriptions() = runBlocking {
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        val v2 = SQLiteDatabase.openOrCreateDatabase(file, null)
        v2.execSQL(
            "CREATE TABLE IF NOT EXISTS `expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`storeName` TEXT NOT NULL, `amountInKurus` INTEGER NOT NULL, `date` TEXT NOT NULL, " +
                "`category` TEXT NOT NULL, `note` TEXT, `fromReceipt` INTEGER NOT NULL DEFAULT 0)",
        )
        v2.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        v2.execSQL(
            "INSERT INTO expenses (id, storeName, amountInKurus, date, category, note, fromReceipt) " +
                "VALUES (7, 'Migros', 12550, '2026-12-02', 'FOOD', 'Kahve', 1)",
        )
        v2.version = 2
        v2.close()

        val database = Room.databaseBuilder(context, ExpenseDatabase::class.java, dbName)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
            .build()
        try {
            // Eski satır aynen duruyor; yeni subscriptionId null.
            val row = database.expenseDao().getAll().first().single()
            val expected = Expense(
                id = 7,
                storeName = "Migros",
                amountInKurus = 12550,
                date = LocalDate.of(2026, 12, 2),
                category = Category.FOOD,
                note = "Kahve",
                fromReceipt = true,
            )
            assertEquals(expected, row)
            assertNull(row.subscriptionId)

            // Yeni tablo çalışıyor: ekle ve oku.
            val dao = database.subscriptionDao()
            dao.insert(
                Subscription(
                    name = "Netflix",
                    amountInKurus = 14999,
                    category = Category.FOOD,
                    dayOfMonth = 15,
                    icon = SubscriptionIcon.FILM,
                ),
            )
            val subs = dao.getAllOnce()
            assertEquals(1, subs.size)
            assertEquals(SubscriptionIcon.FILM, subs.single().icon)
        } finally {
            database.close()
        }
    }

    // Sürüm 3 dosyası (subscriptions var, remainingInstallments YOK) -> MIGRATION_3_4 ile açılır.
    // Eski abonelik satırı aynen durur; yeni sütun null (= süresiz) gelir.
    @Test
    fun migrate3to4_addsRemainingInstallments() = runBlocking {
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        val v3 = SQLiteDatabase.openOrCreateDatabase(file, null)
        v3.execSQL(
            "CREATE TABLE IF NOT EXISTS `expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`storeName` TEXT NOT NULL, `amountInKurus` INTEGER NOT NULL, `date` TEXT NOT NULL, " +
                "`category` TEXT NOT NULL, `note` TEXT, `fromReceipt` INTEGER NOT NULL DEFAULT 0, " +
                "`subscriptionId` INTEGER)",
        )
        v3.execSQL(
            "CREATE TABLE IF NOT EXISTS `subscriptions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `amountInKurus` INTEGER NOT NULL, `category` TEXT NOT NULL, " +
                "`dayOfMonth` INTEGER NOT NULL, `icon` TEXT NOT NULL, `lastChargedMonth` TEXT)",
        )
        v3.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        v3.execSQL(
            "INSERT INTO subscriptions (id, name, amountInKurus, category, dayOfMonth, icon, lastChargedMonth) " +
                "VALUES (3, 'Netflix', 14999, 'FOOD', 15, 'FILM', '2026-12')",
        )
        v3.version = 3
        v3.close()

        val database = Room.databaseBuilder(context, ExpenseDatabase::class.java, dbName)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
            .build()
        try {
            val sub = database.subscriptionDao().getAllOnce().single()
            assertEquals("Netflix", sub.name)
            assertEquals(14999L, sub.amountInKurus)
            assertEquals("2026-12", sub.lastChargedMonth)
            assertNull(sub.remainingInstallments)

            // Yeni sütun yazılıp okunabiliyor.
            database.subscriptionDao().update(sub.copy(remainingInstallments = 5))
            assertEquals(5, database.subscriptionDao().getAllOnce().single().remainingInstallments)
        } finally {
            database.close()
        }
    }

    // Sürüm 4 dosyası (remainingInstallments var; kind / totalInstallments / totalPriceInKurus YOK) -> MIGRATION_4_5.
    // Eskiden "taksit" girilmiş satır (kalan 3, kategori BILLS) KREDİ olur, kategorisi aynen kalır;
    // taksitsiz satır ABONELİK kalır.
    @Test
    fun migrate4to5_legacyInstallmentBecomesLoan() = runBlocking {
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        val v4 = SQLiteDatabase.openOrCreateDatabase(file, null)
        v4.execSQL(
            "CREATE TABLE IF NOT EXISTS `expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`storeName` TEXT NOT NULL, `amountInKurus` INTEGER NOT NULL, `date` TEXT NOT NULL, " +
                "`category` TEXT NOT NULL, `note` TEXT, `fromReceipt` INTEGER NOT NULL DEFAULT 0, " +
                "`subscriptionId` INTEGER)",
        )
        v4.execSQL(
            "CREATE TABLE IF NOT EXISTS `subscriptions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `amountInKurus` INTEGER NOT NULL, `category` TEXT NOT NULL, " +
                "`dayOfMonth` INTEGER NOT NULL, `icon` TEXT NOT NULL, `lastChargedMonth` TEXT, " +
                "`remainingInstallments` INTEGER)",
        )
        v4.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        v4.execSQL(
            "INSERT INTO subscriptions (id, name, amountInKurus, category, dayOfMonth, icon, lastChargedMonth, remainingInstallments) " +
                "VALUES (1, 'Telefon taksidi', 250000, 'BILLS', 10, 'PHONE', '2026-12', 3)",
        )
        v4.execSQL(
            "INSERT INTO subscriptions (id, name, amountInKurus, category, dayOfMonth, icon, lastChargedMonth, remainingInstallments) " +
                "VALUES (2, 'Netflix', 14999, 'FOOD', 15, 'FILM', '2026-12', NULL)",
        )
        v4.version = 4
        v4.close()

        val database = Room.databaseBuilder(context, ExpenseDatabase::class.java, dbName)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
            .build()
        try {
            val subs = database.subscriptionDao().getAllOnce().associateBy { it.id }
            assertEquals(2, subs.size)

            val loan = subs.getValue(1)
            assertEquals(PaymentKind.LOAN, loan.kind)
            assertEquals(Category.BILLS, loan.category)
            assertEquals(SubscriptionIcon.PHONE, loan.icon)
            assertEquals(3, loan.remainingInstallments)
            assertNull(loan.totalInstallments)
            assertNull(loan.totalPriceInKurus)

            val netflix = subs.getValue(2)
            assertEquals(PaymentKind.SUBSCRIPTION, netflix.kind)
            assertEquals(Category.FOOD, netflix.category)
        } finally {
            database.close()
        }
    }

    // Sürüm 5 dosyası (gelir tabloları YOK) -> MIGRATION_5_6. Eski satırlar aynen kalır, iki yeni tablo çalışır.
    @Test
    fun migrate5to6_createsIncomeTables() = runBlocking {
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        val v5 = SQLiteDatabase.openOrCreateDatabase(file, null)
        v5.execSQL(
            "CREATE TABLE IF NOT EXISTS `expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`storeName` TEXT NOT NULL, `amountInKurus` INTEGER NOT NULL, `date` TEXT NOT NULL, " +
                "`category` TEXT NOT NULL, `note` TEXT, `fromReceipt` INTEGER NOT NULL DEFAULT 0, " +
                "`subscriptionId` INTEGER)",
        )
        v5.execSQL(
            "CREATE TABLE IF NOT EXISTS `subscriptions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `amountInKurus` INTEGER NOT NULL, `category` TEXT NOT NULL, " +
                "`dayOfMonth` INTEGER NOT NULL, `icon` TEXT NOT NULL, `lastChargedMonth` TEXT, " +
                "`remainingInstallments` INTEGER, `kind` TEXT NOT NULL DEFAULT 'SUBSCRIPTION', " +
                "`totalInstallments` INTEGER, `totalPriceInKurus` INTEGER)",
        )
        v5.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        v5.execSQL(
            "INSERT INTO expenses (id, storeName, amountInKurus, date, category, note, fromReceipt, subscriptionId) " +
                "VALUES (7, 'Migros', 12550, '2026-12-02', 'FOOD', NULL, 0, NULL)",
        )
        v5.version = 5
        v5.close()

        val database = Room.databaseBuilder(context, ExpenseDatabase::class.java, dbName)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
            .build()
        try {
            assertEquals(12550L, database.expenseDao().getAll().first().single().amountInKurus)

            val dao = database.incomeDao()
            dao.insertIncome(Income(name = "Maaş", amountInKurus = 3_500_000, date = LocalDate.of(2026, 12, 1)))
            dao.insertRecurring(RecurringIncome(name = "Maaş", amountInKurus = 3_500_000, dayOfMonth = 1))
            assertEquals(3_500_000L, dao.getIncomes().first().single().amountInKurus)
            assertNull(dao.getIncomes().first().single().recurringId)
            assertEquals(1, dao.getRecurringOnce().single().dayOfMonth)
        } finally {
            database.close()
        }
    }

    // Sürüm 6 dosyası (snoozedUntil ve isExtra YOK) -> MIGRATION_6_7. Eski satırlar kalır, yeni sütunlar boş/0 gelir.
    @Test
    fun migrate6to7_addsSnoozeAndExtraColumns() = runBlocking {
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        val v6 = SQLiteDatabase.openOrCreateDatabase(file, null)
        v6.execSQL(
            "CREATE TABLE IF NOT EXISTS `expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`storeName` TEXT NOT NULL, `amountInKurus` INTEGER NOT NULL, `date` TEXT NOT NULL, " +
                "`category` TEXT NOT NULL, `note` TEXT, `fromReceipt` INTEGER NOT NULL DEFAULT 0, " +
                "`subscriptionId` INTEGER)",
        )
        v6.execSQL(
            "CREATE TABLE IF NOT EXISTS `subscriptions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `amountInKurus` INTEGER NOT NULL, `category` TEXT NOT NULL, " +
                "`dayOfMonth` INTEGER NOT NULL, `icon` TEXT NOT NULL, `lastChargedMonth` TEXT, " +
                "`remainingInstallments` INTEGER, `kind` TEXT NOT NULL DEFAULT 'SUBSCRIPTION', " +
                "`totalInstallments` INTEGER, `totalPriceInKurus` INTEGER)",
        )
        v6.execSQL(
            "CREATE TABLE IF NOT EXISTS `incomes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `amountInKurus` INTEGER NOT NULL, `date` TEXT NOT NULL, `recurringId` INTEGER)",
        )
        v6.execSQL(
            "CREATE TABLE IF NOT EXISTS `recurring_incomes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `amountInKurus` INTEGER NOT NULL, `dayOfMonth` INTEGER NOT NULL, " +
                "`lastAddedMonth` TEXT)",
        )
        v6.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        v6.execSQL("INSERT INTO incomes (id, name, amountInKurus, date, recurringId) VALUES (1, 'Maaş', 3500000, '2026-12-01', 5)")
        v6.execSQL("INSERT INTO recurring_incomes (id, name, amountInKurus, dayOfMonth, lastAddedMonth) VALUES (5, 'Maaş', 3500000, 1, '2026-12')")
        // lastAddedMonth boş eski şablon: göçten sonra "geçen aya kadar cevaplandı" olmalı (olmayan ay sorulmasın).
        v6.execSQL("INSERT INTO recurring_incomes (id, name, amountInKurus, dayOfMonth, lastAddedMonth) VALUES (6, 'Kira', 1000000, 20, NULL)")
        v6.execSQL(
            "INSERT INTO subscriptions (id, name, amountInKurus, category, dayOfMonth, icon, lastChargedMonth) " +
                "VALUES (1, 'Netflix', 14999, 'ENTERTAINMENT', 7, 'OTHER', '2026-12')",
        )
        v6.version = 6
        v6.close()

        val database = Room.databaseBuilder(context, ExpenseDatabase::class.java, dbName)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
            .build()
        try {
            val dao = database.incomeDao()
            val income = dao.getIncomes().first().single()
            assertEquals(3_500_000L, income.amountInKurus)
            assertEquals(false, income.isExtra)
            val template = dao.getRecurringById(5)!!
            assertEquals("2026-12", template.lastAddedMonth)
            assertNull(template.snoozedUntil)
            val lastMonth = java.time.YearMonth.now().minusMonths(1).toString()
            assertEquals(lastMonth, dao.getRecurringById(6)!!.lastAddedMonth)
            // Yeni sütunlar yazılıp okunabiliyor mu?
            dao.updateRecurring(template.copy(snoozedUntil = LocalDate.of(2026, 12, 13)))
            assertEquals(LocalDate.of(2026, 12, 13), dao.getRecurringById(5)!!.snoozedUntil)
            // 7 -> 8: eski abonelik otomatik kalır (askFirst = false), yeni alanlar boştur.
            val netflix = database.subscriptionDao().getAllOnce().single()
            assertEquals(14999L, netflix.amountInKurus)
            assertEquals(false, netflix.askFirst)
            assertEquals(false, netflix.amountVaries)
            assertNull(netflix.snoozedUntil)
            assertNull(netflix.lastAnswer)
            assertNull(netflix.lastExpenseId)
        } finally {
            database.close()
        }
    }
}
