/*
 * AppContainer.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulama boyunca TEK kopyası olması gereken nesneleri oluşturur ve saklar:
 *     database          -> ExpenseDatabase (telefondaki smart_expense.db dosyası)
 *     expenseRepository -> ExpenseRepository (veritabanının DAO'suyla kurulur)
 *
 * Ne işe yarar:
 *   "Kim kimi oluşturuyor?" sorusunun cevabı tek yerde dursun diye. ViewModel'ler ihtiyaç
 *   duydukları Repository'yi buradan alır, kendileri veritabanı açmaz. Bu, elle yapılmış küçük
 *   bir bağımlılık enjeksiyonu (dependency injection) kutusu.
 *   Zincir: SmartExpenseApplication -> AppContainer -> ExpenseDatabase -> ExpenseDao -> ExpenseRepository
 *
 * Kullandığı dosyalar:
 *   - data/local/ExpenseDatabase.kt -> getDatabase(context) ile veritabanını açar, expenseDao() ile DAO'yu alır
 *   - data/ExpenseRepository.kt     -> DAO'yu vererek Repository'yi oluşturur
 *
 * Bu dosyayı kullananlar:
 *   - SmartExpenseApplication.kt -> uygulama açılınca bir tane AppContainer oluşturur
 *   - ui/home/HomeViewModel.kt   -> Factory içinde application.container.expenseRepository'yi alır
 */
package com.eren.smartexpense

import android.content.Context
import com.eren.smartexpense.data.ExpenseRepository
import com.eren.smartexpense.data.local.ExpenseDatabase

// context: Android'in "bağlam" nesnesi. Veritabanı dosyasının telefonda nereye yazılacağını bilmek için gerekli.
class AppContainer(context: Context) {

    // by lazy { ... }: süslü parantezin içi İLK KEZ database'e erişildiğinde çalışır, sonuç saklanır;
    // sonraki her erişimde aynı nesne verilir. Böylece veritabanı uygulama açılırken değil,
    // ilk ihtiyaç duyulduğunda açılır.
    private val database: ExpenseDatabase by lazy {
        ExpenseDatabase.getDatabase(context)
    }

    // Repository'ye veritabanının DAO'sunu veriyoruz. Bu da by lazy: ilk istendiğinde oluşur.
    val expenseRepository: ExpenseRepository by lazy {
        ExpenseRepository(database.expenseDao())
    }
}
