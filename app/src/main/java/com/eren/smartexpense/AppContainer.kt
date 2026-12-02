/*
 * AppContainer.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulama boyunca TEK kopyası olması gereken nesneleri oluşturur ve saklar:
 *     database          -> ExpenseDatabase (telefondaki smart_expense.db dosyası)
 *     expenseRepository -> ExpenseRepository (veritabanının DAO'suyla)
 *
 * Ne işe yarar:
 *   "Kim kimi oluşturuyor?" sorusunun cevabı tek yerde dursun diye. ViewModel'ler
 *   ihtiyaç duydukları Repository'yi buradan alır, kendileri veritabanı açmaz.
 *   by lazy sayesinde veritabanı ilk ihtiyaç duyulduğunda açılır, uygulama açılırken değil.
 *
 * Kullandığı dosyalar:
 *   - data/local/ExpenseDatabase.kt -> getDatabase(context)
 *   - data/ExpenseRepository.kt
 *
 * Bu dosyayı kullananlar:
 *   - SmartExpenseApplication.kt -> uygulama açılınca bir tane AppContainer oluşturuyor
 *   - ui/home/HomeViewModel.kt   -> Factory içinde container.expenseRepository'yi alıyor
 */
package com.eren.smartexpense

import android.content.Context
import com.eren.smartexpense.data.ExpenseRepository
import com.eren.smartexpense.data.local.ExpenseDatabase

// context: veritabanı dosyasını telefonda nereye yazacağını bilmek için Android'in "bağlam" nesnesi.
class AppContainer(context: Context) {

    // by lazy { ... }: süslü parantezin içi İLK KEZ database'e erişildiğinde çalışır, sonuç saklanır.
    // Sonraki her erişimde aynı nesne verilir.
    private val database: ExpenseDatabase by lazy {
        ExpenseDatabase.getDatabase(context)
    }

    // Repository'ye veritabanının DAO'sunu veriyoruz (ExpenseRepository(dao) constructor'ı).
    val expenseRepository: ExpenseRepository by lazy {
        ExpenseRepository(database.expenseDao())
    }
}
