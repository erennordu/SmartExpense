/*
 * SampleData.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Elle yazılmış 6 tane örnek harcamayı bir listede tutar.
 *   Tarihler bugüne göre hesaplanır (bugün, dün, 2 gün önce...),
 *   yani uygulamayı hangi gün açarsan aç liste güncel görünür.
 *
 * Ne işe yarar:
 *   Uygulamanın kendisi artık gerçek verileri veritabanından (Room) alıyor.
 *   Bu sahte veriler sadece Android Studio'daki Preview (önizleme) için duruyor:
 *   Preview telefonda çalışmadığı için veritabanına ulaşamaz, gösterecek bir listeye ihtiyacı var.
 *
 * Kullandığı dosyalar:
 *   - data/model/Expense.kt  -> her harcama bir Expense
 *   - data/model/Category.kt -> harcamaların kategorileri
 *
 * Bu dosyayı kullananlar:
 *   - ui/home/HomeScreen.kt    -> sadece Preview (önizleme) için
 *   - ui/addexpense/AddExpenseScreen.kt -> sadece düzenleme modunun Preview'ı için
 */
package com.eren.smartexpense.data

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import java.time.LocalDate

/**
 * Geçici örnek veriler.
 * Veritabanını (Room) kurana kadar ekranları bu verilerle tasarlayacağız.
 *
 * object: Uygulamada tek bir kopyası olan sınıf. SampleData.expenses diye doğrudan kullanılır.
 */
object SampleData {

    // Uygulamanın açıldığı günün tarihi. Aşağıdaki tarihler buna göre hesaplanıyor.
    // private: sadece bu dosyanın içinden kullanılabilir, dışarıya kapalı.
    private val today: LocalDate = LocalDate.now()

    // Tutarlar kuruş cinsinden. 84_750 = 847,50 TL.
    // Sayıdaki alt çizgi sadece okumayı kolaylaştırıyor, 84750 ile aynı sayı.
    val expenses: List<Expense> = listOf( // listOd degisitirilemez bir liste olusturduk.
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
            date = today.minusDays(1), // minusDays(1) = bugünden 1 gün önce, yani dün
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
