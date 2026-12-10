/*
 * ExpenseRepository.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Harcama verilerinin uygulamanın geri kalanına açılan TEK kapısı:
 *     expenses        -> bütün harcamaların canlı akışı (Flow)
 *     addExpense()    -> yeni harcamayı kaydeder ve Room'un verdiği id'yi döndürür
 *     restoreExpense() -> silinen harcamayı AYNI id ile geri koyar ("GERİ AL")
 *     deleteExpense() -> harcamayı siler
 *     updateExpense() -> harcamanın kayıtlı halini yeni değerlerle değiştirir
 *   Şimdilik her iş, aynı adlı DAO fonksiyonuna iletilmekten ibaret.
 *
 * Ne işe yarar:
 *   ViewModel "veri nereden geliyor?" bilmek zorunda kalmasın diye araya konmuş bir katman.
 *   Bugün veri sadece Room'dan geliyor. Yarın Claude API'den (fiş okuma) ya da bir sunucudan da
 *   gelebilir; o zaman sadece bu dosya değişir, ViewModel ve ekranlar değişmez.
 *   MVVM'deki "Repository" katmanı bu: UI -> ViewModel -> Repository -> veri kaynağı (Room).
 *
 * Kullandığı dosyalar:
 *   - data/local/ExpenseDao.kt -> veritabanı işlemleri (constructor'dan gelir)
 *   - data/model/Expense.kt    -> harcama tipi
 *
 * Bu dosyayı kullananlar:
 *   - AppContainer.kt                  -> uygulama için bir tane oluşturup saklar
 *   - ui/home/HomeViewModel.kt         -> sadece okur: expenses akışını dinleyip ana sayfanın durumunu kurar
 *   - ui/expenses/ExpensesViewModel.kt -> expenses akışını dinler; deleteExpense ile siler,
 *                                         "GERİ AL"da restoreExpense ile aynı id'yle geri koyar
 *   - MainViewModel.kt                 -> expenses (düzenlenecek harcamayı bulmak için); addExpense (yeni id'yi
 *                                         "GERİ AL" için döndürür), updateExpense, deleteExpense (kaydetmeyi geri al)
 *   - ui/summary/SummaryViewModel.kt   -> expenses akışını dinler; seçili ayın özetini çıkarır
 *   - ui/ask/AskViewModel.kt           -> soru sorulduğunda expenses akışından güncel listeyi okur
 */
package com.eren.smartexpense.data

import com.eren.smartexpense.data.local.ExpenseDao
import com.eren.smartexpense.data.model.Expense
import kotlinx.coroutines.flow.Flow

// (private val dao: ExpenseDao): Repository DAO'yu kendisi oluşturmuyor, DIŞARIDAN (AppContainer'dan) alıyor.
// Buna "bağımlılık enjeksiyonu" (dependency injection) denir: ihtiyacın olanı sana versinler.
// Faydası: testte gerçek veritabanı yerine sahte bir DAO verebiliriz.
class ExpenseRepository(private val dao: ExpenseDao) {

    // Veritabanındaki harcamaların canlı akışı. Tablo değişince yeni liste kendiliğinden akar.
    val expenses: Flow<List<Expense>> = dao.getAll()

    // suspend: içinde suspend olan dao.insert'i çağırdığı için kendisi de suspend olmak zorunda.
    // Aşağıdaki fonksiyonlar için de aynı sebep geçerli.
    // Long dönüş: Room'un yeni satıra verdiği id. Kaydettikten sonra "GERİ AL" denirse hangi satırın
    // silineceğini bu id'den biliriz (yeni harcama id = 0 ile gelir, gerçek id'yi Room verir).
    suspend fun addExpense(expense: Expense): Long = dao.insert(expense)

    // Silinmiş bir harcamayı ESKİ id'siyle geri koyar ("GERİ AL"). Geri gelen harcama tarihiyle, id'siyle ve
    // fromReceipt'iyle silinmeden önceki halinin aynısı olur. insertOrIgnore: aynı harcama iki kez geri konmaya
    // çalışılırsa (çift GERİ AL) ikincisi yok sayılır, uygulama çökmez.
    suspend fun restoreExpense(expense: Expense) {
        dao.insertOrIgnore(expense)
    }

    suspend fun deleteExpense(expense: Expense) {
        dao.delete(expense)
    }

    // Ayarlar > Tüm verileri sil. Geri alınamaz; onay penceresinden sonra çağrılır.
    suspend fun deleteAll() {
        dao.deleteAll()
    }

    // Düzenleme formundan gelen yeni değerlerle günceller.
    // Verilen expense'in id'si eskisiyle aynı olmalı; Room satırı id'ye bakarak bulur.
    suspend fun updateExpense(expense: Expense) {
        dao.update(expense)
    }
}
