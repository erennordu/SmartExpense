/*
 * ExpenseDao.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "expenses" tablosuna yapılabilecek işlemlerin listesi:
 *     getAll() -> bütün harcamaları en yeni üstte olacak şekilde getirir (canlı akış: Flow)
 *     insert() -> yeni bir harcama ekler
 *     insertOrIgnore() -> harcamayı id'siyle geri koyar; o id zaten varsa hiçbir şey yapmaz ("GERİ AL")
 *     delete() -> bir harcamayı siler (id'sine bakarak)
 *     update() -> bir harcamanın kayıtlı halini yeni değerlerle değiştirir (id'sine bakarak)
 *
 * Ne işe yarar:
 *   DAO = Data Access Object (veriye erişim nesnesi). Veritabanıyla konuşan tek yer burası.
 *   Biz sadece fonksiyonların ADINI ve ETİKETİNİ yazıyoruz; içlerini (SQLite ile konuşan asıl
 *   kodu) derleme sırasında KSP üretiyor. Üretilen sınıfın adı ExpenseDao_Impl.
 *
 * Kullandığı dosyalar:
 *   - data/model/Expense.kt -> tablonun her satırı bir Expense nesnesi
 *   - Room kütüphanesi      -> @Dao, @Query, @Insert, @Delete, @Update
 *
 * Bu dosyayı kullananlar:
 *   - data/local/ExpenseDatabase.kt     -> expenseDao() fonksiyonuyla bu DAO'yu verir
 *   - data/ExpenseRepository.kt         -> bütün okuma/yazma işlerini bu DAO üzerinden yapar
 *                                          (addExpense insert'i, restoreExpense insertOrIgnore'u kullanır)
 *   - androidTest/.../ExpenseDaoTest.kt -> emülatörde çalışan testler (insertOrIgnore'un ikinci kez yok sayması dahil)
 */
package com.eren.smartexpense.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.eren.smartexpense.data.model.Expense
import kotlinx.coroutines.flow.Flow

// @Dao: Room'a "bu bir DAO, içini sen yaz" der.
// interface: sadece fonksiyonların imzası var, gövdesi yok. Gövdeyi KSP üretiyor.
@Dao
interface ExpenseDao {

    // @Query: bu fonksiyon çağrılınca çalışacak SQL komutu.
    //   SELECT * FROM expenses      -> expenses tablosundaki bütün satırları, bütün sütunlarıyla getir
    //   ORDER BY date DESC, id DESC -> en yeni tarih üstte; aynı gün içinde en son eklenen üstte
    // Room bu SQL'i DERLERKEN kontrol eder: tablo ya da sütun adını yanlış yazarsak derleme hata verir.
    //
    // Flow<List<Expense>>: tek seferlik bir liste değil, CANLI bir akış (Flow).
    //   Tablo her değiştiğinde (ekleme, silme, güncelleme) Room bu sorguyu kendiliğinden yeniden
    //   çalıştırır ve yeni listeyi akıştan gönderir. Bu yüzden suspend değil: hemen bir Flow döner,
    //   veriler zamanla akar.
    @Query("SELECT * FROM expenses ORDER BY date DESC, id DESC")
    fun getAll(): Flow<List<Expense>>

    // @Insert: "bu nesneyi tabloya ekle". SQL'ini Room kendisi yazar.
    // suspend: diske yazmak zaman alabilir. suspend fonksiyon, ekranı dondurmadan beklemeyi sağlar ve
    //   sadece bir coroutine içinden çağrılabilir (ViewModel'de viewModelScope.launch ile).
    // Long dönüş: Room'un yeni satıra verdiği id (autoGenerate). ExpenseRepository.addExpense bunu döndürür
    // ("GERİ AL" denince silinecek satırı bilmek için). id 0 değilse Room o id'yi aynen kullanır;
    // o id tabloda zaten varsa hata fırlatır (bu yüzden geri koyma işi aşağıdaki insertOrIgnore ile yapılır).
    @Insert
    suspend fun insert(expense: Expense): Long

    // Silinen harcamayı ESKİ id'siyle geri koyar (ExpenseRepository.restoreExpense, "GERİ AL").
    // onConflict = OnConflictStrategy.IGNORE: aynı id'li satır zaten varsa (ör. GERİ AL iki kez işlendi)
    // hata fırlatma, sessizce yok say. Düz insert burada uygulamayı çökertirdi.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOrIgnore(expense: Expense)

    // @Delete: "bu harcamayı tablodan sil". Room satırı PRIMARY KEY'e (id) bakarak bulur:
    //   DELETE FROM expenses WHERE id = ?
    // Yani verdiğimiz Expense'in sadece id'si önemli; diğer alanlara bakılmaz.
    @Delete
    suspend fun delete(expense: Expense)

    // "Ödedim"i geri almak için: ödemenin eklediği harcamayı id'siyle siler (satır yoksa hiçbir şey olmaz).
    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteById(id: Long)

    // Ayarlar > Tüm verileri sil: tablodaki bütün harcamaları siler (tablo kalır, sadece satırlar gider).
    @Query("DELETE FROM expenses")
    suspend fun deleteAll()

    // @Update: "bu harcamanın kayıtlı halini verdiğim yeni değerlerle değiştir".
    // delete gibi satırı id'ye bakarak bulur, diğer bütün sütunları yeni değerlerle yazar:
    //   UPDATE expenses SET storeName = ?, amountInKurus = ?, date = ?, category = ?, note = ?, fromReceipt = ? WHERE id = ?
    // Bu yüzden verilen Expense'in id'si eskisiyle AYNI olmalı (id = 0 verilirse hiçbir satır bulunmaz,
    // hata da verilmez; sessizce hiçbir şey olmaz).
    @Update
    suspend fun update(expense: Expense)
}
