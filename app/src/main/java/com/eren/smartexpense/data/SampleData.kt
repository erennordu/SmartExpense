/*
 * SampleData.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Elle yazılmış 6 tane örnek harcamayı bir listede tutar. Tarihler bugüne göre hesaplanır
 *   (bugün, dün, 2 gün önce...), yani hangi gün bakarsan bak liste güncel görünür.
 *
 * Ne işe yarar:
 *   Uygulama gerçek verileri veritabanından (Room) alır. Bu sahte veriler sadece Android
 *   Studio'daki Preview (önizleme) için var: Preview telefonda çalışmadığı için veritabanına
 *   ulaşamaz, gösterecek hazır bir listeye ihtiyacı var.
 *
 * Kullandığı dosyalar:
 *   - data/model/Expense.kt  -> her harcama bir Expense
 *   - data/model/Category.kt -> harcamaların kategorileri
 *
 * Bu dosyayı kullananlar:
 *   - ui/home/HomeScreen.kt             -> sadece Preview için (liste)
 *   - ui/addexpense/AddExpenseScreen.kt -> sadece düzenleme modunun Preview'ı için (ilk harcama)
 */
package com.eren.smartexpense.data

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import java.time.LocalDate

/**
 * Preview için örnek harcamalar.
 *
 * object: uygulamada tek bir kopyası olan sınıf. Nesne oluşturmadan SampleData.expenses diye
 * doğrudan kullanılır.
 */
object SampleData {

    // Bugünün tarihi. Aşağıdaki tarihler buna göre hesaplanıyor.
    // private: sadece bu dosyanın içinden kullanılabilir, dışarıya kapalı.
    private val today: LocalDate = LocalDate.now()

    // listOf: değiştirilemez (eleman eklenip çıkarılamayan) bir liste oluşturur.
    // Tutarlar kuruş cinsinden: 84_750 = 847,50 TL.
    // Sayıdaki alt çizgi sadece okumayı kolaylaştırır; 84_750 ile 84750 aynı sayıdır.
    // Gerçek uygulamada id'yi Room verir; burada veritabanı olmadığı için elle yazdık.
    val expenses: List<Expense> = listOf(
        Expense(
            id = 1,
            storeName = "Migros",
            amountInKurus = 84_750,
            date = today,
            category = Category.GROCERY,

        ),
        Expense(
            id = 2,
            storeName = "Starbucks",
            amountInKurus = 18_500,
            date = today.minusDays(1), // minusDays(1): bugünden 1 gün önce, yani dün
            category = Category.FOOD,
            note = "Arkadaşlarla kahve",
        ),
        Expense(
            id = 3,
            storeName = "İstanbulkart",
            amountInKurus = 50_000,
            date = today.minusDays(2),
            category = Category.TRANSPORT,
        ),
        Expense(
            id = 4,
            storeName = "Türk Telekom",
            amountInKurus = 39_990,
            date = today.minusDays(5),
            category = Category.BILLS,
        ),
        Expense(
            id = 5,
            storeName = "A101",
            amountInKurus = 23_425,
            date = today.minusDays(6),
            category = Category.GROCERY,
        ),
        Expense(
            id = 6,
            storeName = "Sinema",
            amountInKurus = 12_000,
            date = today.minusDays(7),
            category = Category.ENTERTAINMENT,

        ),
    )
}
