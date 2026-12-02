/*
 * ExpenseRepository.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Harcama verilerinin uygulamanın geri kalanına açılan TEK kapısı:
 *     expenses     -> bütün harcamaların canlı akışı (Flow)
 *     addExpense() -> yeni harcamayı kaydeder
 *     deleteExpense() -> harcamayı siler
 *     updateExpense() -> harcamanın kayıtlı halini yeni değerlerle değiştirir
 *   Şimdilik işi DAO'ya (veritabanına) iletmekten ibaret.
 *
 * Ne işe yarar:
 *   ViewModel "veri nereden geliyor?" bilmek zorunda kalmasın diye araya konmuş bir katman.
 *   Bugün veri sadece Room'dan geliyor. Yarın Claude API'den (fiş okuma) ya da bir
 *   sunucudan da gelebilir; o zaman sadece bu dosya değişir, ViewModel ve ekranlar değişmez.
 *   MVVM'deki "Repository" katmanı bu: UI -> ViewModel -> Repository -> veri kaynağı.
 *
 * Kullandığı dosyalar:
 *   - data/local/ExpenseDao.kt -> veritabanı işlemleri (constructor'dan geliyor)
 *   - data/model/Expense.kt    -> harcama tipi
 *
 * Bu dosyayı kullananlar:
 *   - AppContainer.kt          -> bir tane oluşturup saklıyor
 *   - ui/home/HomeViewModel.kt -> listeyi buradan dinliyor, yeni harcamayı buraya veriyor
 */
package com.eren.smartexpense.data

import com.eren.smartexpense.data.local.ExpenseDao
import com.eren.smartexpense.data.model.Expense
import kotlinx.coroutines.flow.Flow

// (private val dao: ExpenseDao): Repository kendi DAO'sunu kendisi oluşturmuyor, DIŞARIDAN alıyor.
// Buna "bağımlılık enjeksiyonu" (dependency injection) denir: ihtiyacın olanı sana versinler.
// Faydası: testte gerçek veritabanı yerine sahte bir DAO verebiliriz.
class ExpenseRepository(private val dao: ExpenseDao) {

    // Veritabanındaki harcamaların canlı akışı. Tabloya ekleme olunca yeni liste kendiliğinden akar.
    val expenses: Flow<List<Expense>> = dao.getAll()

    // suspend: içinde suspend olan dao.insert'i çağırdığı için kendisi de suspend olmak zorunda.
    suspend fun addExpense(expense: Expense) {
        dao.insert(expense)
    }

    // Harcamayı siler. addExpense'in ikizi: işi DAO'ya iletiyor.
    // suspend: içinde suspend olan dao.delete'i çağırdığı için kendisi de suspend olmak zorunda.
    suspend fun deleteExpense(expense: Expense) {
        dao.delete(expense)
    }

    // Harcamayı günceller (düzenleme formundan gelen yeni değerlerle). İşi DAO'ya iletiyor.
    // Verilen expense'in id'si eskisiyle aynı olmalı; Room satırı id'ye bakarak bulur.
    suspend fun updateExpense(expense: Expense) {
        dao.update(expense)
    }
}
