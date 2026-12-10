/*
 * ExpenseDaoTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   ExpenseDao'yu GERÇEK bir Room veritabanıyla dener:
 *     - eklenen harcama geri okununca aynı mı? (tarih çevirici dahil)
 *     - Room her harcamaya farklı id veriyor mu? (autoGenerate)
 *     - liste en yeni tarih üstte olacak şekilde mi geliyor? (ORDER BY date DESC)
 *     - silinen harcama listeden kalkıyor mu? (@Delete)
 *     - güncellenen harcama yeni satır eklemeden değişiyor mu? (@Update)
 *     - "GERİ AL" ile aynı harcama iki kez geri konunca çökmüyor mu? (insertOrIgnore)
 *
 * Ne işe yarar:
 *   Room, Android'in içindeki SQLite'ı kullanır. O yüzden bu test bilgisayarda değil,
 *   emülatörde/telefonda çalışan bir enstrümantasyon testidir (androidTest/ klasörü).
 *   Telefondaki asıl veritabanı dosyasına dokunmamak için her testte BELLEKTE (RAM) geçici
 *   bir veritabanı açılır, test bitince silinir. Böylece testler birbirini etkilemez.
 *
 * Kullandığı dosyalar:
 *   - main/.../data/local/ExpenseDatabase.kt -> bellekteki veritabanını kurmak, expenseDao() almak için
 *   - main/.../data/local/ExpenseDao.kt      -> test edilen insert, insertOrIgnore, getAll, delete, update
 *   - main/.../data/local/Converters.kt      -> dolaylı: ExpenseDatabase tarihleri bununla çeviriyor
 *   - main/.../data/model/Expense.kt, Category.kt -> test verisi oluşturmak için
 *   - AndroidX Test + JUnit + Coroutines kütüphaneleri
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor. Emülatör açıkken  ./gradlew connectedDebugAndroidTest
 *     (ya da Android Studio'da sınıf adının yanındaki yeşil ▶) çalıştırıyor.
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

// @RunWith(AndroidJUnit4::class): bu test sınıfını Android'in test çalıştırıcısıyla, cihazda çalıştır.
@RunWith(AndroidJUnit4::class)
class ExpenseDaoTest {

    // lateinit: "değeri şimdi değil, kullanmadan önce vereceğim" sözü. Değerler @Before'da veriliyor.
    private lateinit var database: ExpenseDatabase
    private lateinit var dao: ExpenseDao

    // @Before: HER testten önce çalışır. Böylece her test temiz, boş bir veritabanıyla başlar.
    @Before
    fun createDatabase() {
        // targetContext: test edilen uygulamanın Context'i. Room veritabanı kurmak için bunu ister.
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        // inMemoryDatabaseBuilder: dosyaya değil belleğe yazan veritabanı. Hızlıdır ve iz bırakmaz.
        database = Room.inMemoryDatabaseBuilder(context, ExpenseDatabase::class.java).build()
        dao = database.expenseDao()
    }

    // @After: HER testten sonra çalışır. Veritabanını kapatır, bellekteki veriler de silinir.
    @After
    fun closeDatabase() {
        database.close()
    }

    // runBlocking: bir coroutine başlatır ve içi bitene kadar testi bekletir. Böylece suspend
    // fonksiyonları (insert, delete, update) ve Flow'u testin içinde çağırabiliriz.
    // Uygulamada kullanılmaz (ekranı dondururdu); sadece testlerde kullanılır.
    // assertEquals(beklenen, gerçek): ikisi farklıysa test kırmızı (başarısız) olur.
    @Test
    fun eklenen_harcama_geri_okunur() = runBlocking {
        val expense = Expense(
            storeName = "Migros",
            amountInKurus = 12_550,
            date = LocalDate.of(2026, 12, 2),
            category = Category.GROCERY,
            note = "haftalık alışveriş",
        )

        // insert, Room'un verdiği yeni id'yi döndürür.
        val newId = dao.insert(expense)
        // getAll() canlı bir akış (Flow) döndürür. first(): akıştan İLK listeyi al ve dinlemeyi bırak.
        val all = dao.getAll().first()

        assertEquals(1, all.size)
        // copy: data class'ın hazır fonksiyonu. Nesnenin kopyasını, sadece verdiğimiz alanları
        // değiştirerek üretir. id'yi Room verdi; geri kalan her alan (tarih dahil) aynı olmalı.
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

        // Aynı nesneyi iki kez ekliyoruz; ikisinde de id = 0. Room yine de farklı numaralar vermeli.
        val firstId = dao.insert(expense)
        val secondId = dao.insert(expense)

        // assertNotEquals: iki değer FARKLI olmalı; aynıysa test kırılır.
        assertNotEquals(firstId, secondId)
        assertEquals(2, dao.getAll().first().size)
    }

    @Test
    fun liste_en_yeni_tarih_ustte_gelir() = runBlocking {
        // Bilerek karışık sırayla ekliyoruz; listenin eklenme sırasına değil tarihe göre gelmesi gerekir.
        dao.insert(Expense(storeName = "Eski", amountInKurus = 100, date = LocalDate.of(2026, 11, 30), category = Category.OTHER))
        dao.insert(Expense(storeName = "Yeni", amountInKurus = 200, date = LocalDate.of(2026, 12, 2), category = Category.OTHER))
        dao.insert(Expense(storeName = "Orta", amountInKurus = 300, date = LocalDate.of(2026, 12, 1), category = Category.OTHER))

        // map: listedeki her harcamadan sadece mağaza adını alıp yeni bir liste yapar.
        val names = dao.getAll().first().map { it.storeName }

        assertEquals(listOf("Yeni", "Orta", "Eski"), names)
    }

    @Test
    fun silinen_harcama_listeden_kalkar() = runBlocking {
        val kahveId = dao.insert(Expense(storeName = "Kahve", amountInKurus = 7_550, date = LocalDate.of(2026, 12, 2), category = Category.FOOD))
        dao.insert(Expense(storeName = "Otobus", amountInKurus = 2_000, date = LocalDate.of(2026, 12, 2), category = Category.TRANSPORT))

        // İki farklı first var: ilki Flow'un first()'ü (ilk listeyi al), ikincisi listenin
        // first { ... }'ı (koşula uyan ilk elemanı bul). Sonuç: id'si kahveId olan harcama.
        // @Delete satırı id'ye göre bulur; uygulamada da listeden gelen, id'si dolu Expense verilir.
        val kahve = dao.getAll().first().first { it.id == kahveId }
        dao.delete(kahve)

        val names = dao.getAll().first().map { it.storeName }
        assertEquals(listOf("Otobus"), names)
    }

    @Test
    fun guncellenen_harcamanin_yeni_degerleri_okunur() = runBlocking {
        val kahveId = dao.insert(Expense(storeName = "Kahve", amountInKurus = 7_550, date = LocalDate.of(2026, 12, 2), category = Category.FOOD))

        // copy ile sadece ad ve tutar değişiyor. id aynı kaldığı için @Update hangi satırı
        // güncelleyeceğini bilir (satırı id'ye göre bulur).
        val kahve = dao.getAll().first().first { it.id == kahveId }
        dao.update(kahve.copy(storeName = "Starbucks", amountInKurus = 9_000))

        val list = dao.getAll().first()
        assertEquals(1, list.size) // yeni satır EKLENMEDİ, var olan değişti
        assertEquals("Starbucks", list[0].storeName)
        assertEquals(9_000L, list[0].amountInKurus)
        assertEquals(kahveId, list[0].id) // id değişmedi
        assertEquals(Category.FOOD, list[0].category) // değiştirmediğimiz alan aynı kaldı
    }

    // "GERİ AL"a iki kez basılırsa (ya da iki bildirim aynı harcamayı geri koymaya çalışırsa) aynı id ikinci kez
    // eklenir. Düz insert bu durumda hata fırlatıp uygulamayı çökertirdi; insertOrIgnore ikinciyi yok sayar.
    @Test
    fun ayni_id_ikinci_kez_geri_konunca_cokmez() = runBlocking {
        val kahve = Expense(id = 42, storeName = "Kahve", amountInKurus = 7_550, date = LocalDate.of(2026, 12, 2), category = Category.FOOD)
        dao.insertOrIgnore(kahve)
        dao.insertOrIgnore(kahve.copy(storeName = "Baska")) // aynı id: yok sayılmalı

        val list = dao.getAll().first()
        assertEquals(1, list.size)
        assertEquals(kahve, list[0]) // ilk konan aynen duruyor
    }
}
