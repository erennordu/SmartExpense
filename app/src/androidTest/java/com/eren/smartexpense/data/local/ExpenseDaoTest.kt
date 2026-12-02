/*
 * ExpenseDaoTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   ExpenseDao'yu GERÇEK bir Room veritabanıyla dener:
 *     - eklenen harcama geri okununca aynı mı? (tarih çevirici dahil)
 *     - Room her harcamaya farklı id veriyor mu? (autoGenerate)
 *     - liste en yeni tarih üstte olacak şekilde mi geliyor? (ORDER BY)
 *     - silinen harcama listeden kalkıyor mu? (@Delete)
 *
 * Ne işe yarar:
 *   Room Android'in SQLite'ını kullandığı için bu test bilgisayarda değil, emülatörde/telefonda
 *   çalışır (androidTest klasörü). Telefondaki asıl veritabanı dosyasına dokunmamak için
 *   her testte BELLEKTE (RAM) geçici bir veritabanı açılır, test bitince silinir.
 *
 * Kullandığı dosyalar:
 *   - main/.../data/local/ExpenseDatabase.kt, ExpenseDao.kt, Converters.kt
 *   - main/.../data/model/Expense.kt, Category.kt
 *   - AndroidX Test + JUnit kütüphaneleri
 *
 * Çalıştırma: emülatör açıkken  ./gradlew connectedDebugAndroidTest
 *   (ya da Android Studio'da sınıf adının yanındaki yeşil oka bas)
 */
package com.eren.smartexpense.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class ExpenseDaoTest {

    // lateinit: değerleri her testten önce @Before'da veriliyor.
    private lateinit var database: ExpenseDatabase
    private lateinit var dao: ExpenseDao

    // @Before: HER testten önce çalışır. Her test temiz, boş bir veritabanıyla başlasın.
    @Before
    fun createDatabase() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        // inMemoryDatabaseBuilder: dosyaya değil belleğe yazan veritabanı. Hızlı ve iz bırakmaz.
        database = Room.inMemoryDatabaseBuilder(context, ExpenseDatabase::class.java).build()
        dao = database.expenseDao()
    }

    // @After: HER testten sonra çalışır. Veritabanını kapat (bellekteki veriler silinir).
    @After
    fun closeDatabase() {
        database.close()
    }

    // runBlocking: suspend fonksiyonları (insert) ve Flow'u (first) testin içinde çağırabilmek için
    // bir coroutine başlatır ve bitene kadar bekler. Uygulamada değil, sadece testlerde kullanılır.
    @Test
    fun eklenen_harcama_geri_okunur() = runBlocking {
        val expense = Expense(
            storeName = "Migros",
            amountInKurus = 12_550,
            date = LocalDate.of(2026, 12, 2),
            category = Category.GROCERY,
            note = "haftalık alışveriş",
        )

        val newId = dao.insert(expense)
        // first(): canlı akıştan İLK listeyi al ve dinlemeyi bırak.
        val all = dao.getAll().first()

        assertEquals(1, all.size)
        // Room id'yi verdi; geri kalan her alan (tarih dahil) eklediğimizin aynısı olmalı.
        assertEquals(expense.copy(id = newId), all[0])
    }

    @Test
    fun her_harcamaya_farkli_id_verilir() = runBlocking {
        val expense = Expense(
            storeName = "Kahve",
            amountInKurus = 7_550,
            date = LocalDate.of(2026, 12, 2),
            category = Category.FOOD,
        )

        // İkisi de id = 0 ile geliyor, Room farklı numaralar vermeli.
        val firstId = dao.insert(expense)
        val secondId = dao.insert(expense)

        assertNotEquals(firstId, secondId)
        assertEquals(2, dao.getAll().first().size)
    }

    @Test
    fun liste_en_yeni_tarih_ustte_gelir() = runBlocking {
        dao.insert(Expense(storeName = "Eski", amountInKurus = 100, date = LocalDate.of(2026, 11, 30), category = Category.OTHER))
        dao.insert(Expense(storeName = "Yeni", amountInKurus = 200, date = LocalDate.of(2026, 12, 2), category = Category.OTHER))
        dao.insert(Expense(storeName = "Orta", amountInKurus = 300, date = LocalDate.of(2026, 12, 1), category = Category.OTHER))

        // map: her harcamadan sadece mağaza adını al -> ["Yeni", "Orta", "Eski"]
        val names = dao.getAll().first().map { it.storeName }

        assertEquals(listOf("Yeni", "Orta", "Eski"), names)
    }

    @Test
    fun silinen_harcama_listeden_kalkar() = runBlocking {
        val kahveId = dao.insert(Expense(storeName = "Kahve", amountInKurus = 7_550, date = LocalDate.of(2026, 12, 2), category = Category.FOOD))
        dao.insert(Expense(storeName = "Otobus", amountInKurus = 2_000, date = LocalDate.of(2026, 12, 2), category = Category.TRANSPORT))

        // Silmek için Room'a id'si doğru olan bir Expense vermek yeterli.
        // Uygulamada listeden gelen Expense'i vereceğiz; onun id'si zaten dolu.
        val kahve = dao.getAll().first().first { it.id == kahveId }
        dao.delete(kahve)

        val names = dao.getAll().first().map { it.storeName }
        assertEquals(listOf("Otobus"), names) // sadece Otobus kaldı
    }

    @Test
    fun guncellenen_harcamanin_yeni_degerleri_okunur() = runBlocking {
        val kahveId = dao.insert(Expense(storeName = "Kahve", amountInKurus = 7_550, date = LocalDate.of(2026, 12, 2), category = Category.FOOD))

        // copy: data class'ın hazır fonksiyonu. Aynı nesnenin kopyasını, sadece verdiğimiz alanları
        // değiştirerek üretir. id aynı kaldığı için Room hangi satırı güncelleyeceğini bilir.
        val kahve = dao.getAll().first().first { it.id == kahveId }
        dao.update(kahve.copy(storeName = "Starbucks", amountInKurus = 9_000))

        val list = dao.getAll().first()
        assertEquals(1, list.size) // yeni satır EKLENMEDİ, var olan değişti
        assertEquals("Starbucks", list[0].storeName)
        assertEquals(9_000L, list[0].amountInKurus)
        assertEquals(kahveId, list[0].id) // id değişmedi
        assertEquals(Category.FOOD, list[0].category) // değiştirmediğimiz alan aynı kaldı
    }
}
