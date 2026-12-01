/*
 * Category.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulamadaki harcama kategorilerinin tam listesini tutar
 *   (Market, Yeme-İçme, Ulaşım...). Her kategori, ekranda hangi
 *   adla görüneceğini strings.xml'deki bir satırdan alır.
 *
 * Ne işe yarar:
 *   Kategoriler serbest yazı olsaydı "Market", "market", "Markt" gibi
 *   farklı yazımlar birbirine karışırdı. Burada sabit bir liste olduğu
 *   için yanlış yazılan kategori daha derlenirken hata verir.
 *   Aylık özet ve "geçen aya göre" karşılaştırması da bu listeye göre gruplanacak.
 *
 * Kullandığı dosyalar:
 *   - res/values/strings.xml -> category_... adlı metinler (R.string.category_...)
 *
 * Bu dosyayı kullananlar:
 *   - data/model/Expense.kt  -> her harcamanın bir Category'si var
 *   - data/SampleData.kt     -> örnek harcamalara kategori verir
 *   - ui/home/HomeScreen.kt  -> kartta kategori adını gösterir
 *
 * Yeni kategori eklemek için: buraya bir satır, strings.xml'e bir satır.
 */
package com.eren.smartexpense.data.model

import androidx.annotation.StringRes
import com.eren.smartexpense.R // Bizim projemizin R'si. (android.R değil, ona dikkat.)

/**
 * Harcama kategorileri.
 *
 * enum class: Değerleri önceden belli, sabit bir liste.
 * Her kategori, ekranda görünecek adını strings.xml'den alır (labelRes).
 */
// labelRes: kategorinin adı değil, strings.xml'deki metnin numarası (id).
// Ad doğrudan yazılmıyor ki uygulama başka dile çevrilince kod değişmesin.
// @StringRes: "buraya sadece strings.xml'den bir id gelebilir" diye Android Studio'ya söyler,
// yanlış bir sayı verilirse uyarır.
// @param: etiketin nereye yapışacağını açıkça söylüyoruz: sadece parametreye.
//   "val labelRes" hem parametre hem alan (özellik) olduğu için Kotlin "hangisine?" diye uyarı veriyordu.
enum class Category(@param:StringRes val labelRes: Int) { // Degerli sabit onceden belli.
    GROCERY(R.string.category_grocery),
    FOOD(R.string.category_food),
    TRANSPORT(R.string.category_transport),
    BILLS(R.string.category_bills),
    SHOPPING(R.string.category_shopping),
    HEALTH(R.string.category_health),
    ENTERTAINMENT(R.string.category_entertainment),
    OTHER(R.string.category_other), // Hiçbirine uymayanlar için. Listenin sonunda kalsın.

}
