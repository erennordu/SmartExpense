/*
 * Category.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulamadaki harcama kategorilerinin tam listesini tutar (Market, Yeme-İçme, Ulaşım...).
 *   Her kategori, ekranda hangi adla görüneceğini strings.xml'deki bir satırdan alır.
 *
 * Ne işe yarar:
 *   Kategoriler serbest yazı olsaydı "Market", "market", "Markt" gibi farklı yazımlar
 *   birbirine karışırdı. Burada sabit bir liste olduğu için yanlış yazılan kategori daha
 *   derlenirken hata verir. Aylık özet ve "geçen aya göre" karşılaştırması da bu listeye
 *   göre gruplanacak.
 *
 * Kullandığı dosyalar:
 *   - res/values/strings.xml -> category_... adlı metinler (R.string.category_...)
 *
 * Bu dosyayı kullananlar:
 *   - data/model/Expense.kt             -> her harcamanın bir Category'si var
 *   - data/SampleData.kt                -> örnek harcamalara kategori verir
 *   - ui/home/HomeScreen.kt             -> kartta kategori adını gösterir (expense.category.labelRes)
 *   - ui/addexpense/AddExpenseScreen.kt -> Category.entries ile her kategori için bir seçim çipi çizer
 *   - ui/summary/MonthlySummary.kt      -> harcamaları kategoriye göre gruplar
 *   - ui/summary/CategoryColors.kt      -> her kategoriye sabit bir renk verir
 *   - ui/summary/SummaryScreen.kt       -> listede kategori adını gösterir (labelRes)
 *   - androidTest/.../ExpenseDaoTest.kt -> test harcamalarına kategori verir
 *   - data/ask/SpendingQuery.kt         -> sorudaki kategori filtresinin tipi
 *   - data/ask/SpendingQueryParser.kt   -> Claude'un yazdığı kategori adını Category.entries ile tanır
 *   - data/ask/SpendingAnswer.kt        -> en çok harcanan kategoriyi bulur
 *
 * Yeni kategori eklemek için: buraya bir satır, strings.xml'e bir satır.
 * Dikkat: Room kategoriyi veritabanında sabitin ADIYLA ("GROCERY") saklar. Var olan bir sabitin
 * adını değiştirirsek eski kayıtlar okunamaz; yeni eklemek ise sorun çıkarmaz.
 */
package com.eren.smartexpense.data.model

import androidx.annotation.StringRes
import com.eren.smartexpense.R // Bizim projemizin R'si (android.R değil, ona dikkat).

/**
 * Harcama kategorileri.
 *
 * enum class: değerleri önceden belli, sabit bir liste. Category tipinde bir değişken
 * sadece aşağıdaki sabitlerden biri olabilir. Her sabitin bir değeri (labelRes) var.
 */
// labelRes: kategorinin adı değil, strings.xml'deki metnin numarası (id).
//   Ad koda yazılmıyor ki uygulama başka dile çevrilince kod değişmesin.
// @StringRes: "buraya sadece strings.xml'den bir id gelebilir" diye Android Studio'ya söyler;
//   yanlış bir sayı verilirse uyarır.
// @param: etiketin sadece parametreye yapışacağını açıkça söylüyoruz. "val labelRes" hem
//   parametre hem özellik olduğu için, bunu yazmazsak Kotlin "hangisine?" diye uyarı veriyor.
enum class Category(@param:StringRes val labelRes: Int) {
    GROCERY(R.string.category_grocery),
    FOOD(R.string.category_food),
    TRANSPORT(R.string.category_transport),
    BILLS(R.string.category_bills),
    SHOPPING(R.string.category_shopping),
    HEALTH(R.string.category_health),
    ENTERTAINMENT(R.string.category_entertainment),
    // Düzenli ödeme kategorileri (Yaklaşan ödemeler özelliği): OTHER hep son kalsın diye ondan önce.
    RENT(R.string.category_rent),
    LOAN(R.string.category_loan),
    INSURANCE(R.string.category_insurance),
    // Hiçbirine uymayanlar için. Çipler bu sırayla çizildiği için listenin sonunda kalsın.
    OTHER(R.string.category_other),

}
