/*
 * HomeUiState.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfanın o an göstereceği her şeyi tek pakette toplar: harcama listesi + toplam tutar
 *   + yükleniyor mu bilgisi.
 *
 * Ne işe yarar:
 *   ViewModel ile ekran arasındaki "tepsi". HomeViewModel paketi hazırlar, HomeScreen sadece okur.
 *   Ekran tek bir değeri dinlediği için liste ile toplam hiçbir zaman birbirinden farklı olamaz.
 *
 * Kullandığı dosyalar:
 *   - data/model/Expense.kt -> listedeki her eleman bir Expense
 *
 * Bu dosyayı kullananlar:
 *   - ui/home/HomeViewModel.kt -> Room'dan gelen her yeni listeden yeni bir paket üretir (uiState)
 *   - MainActivity.kt          -> uiState'i dinler, paketi HomeScreen'e verir, düzenlenecek harcamayı
 *                                 uiState.expenses içinden bulur
 *   - ui/home/HomeScreen.kt    -> paketi çizer; önizlemelerde (Preview) elle paket oluşturur
 *   - androidTest/.../ui/home/HomeScreenTest.kt -> testlerde elle paket oluşturur (isLoading true/false)
 */
package com.eren.smartexpense.ui.home

import com.eren.smartexpense.data.model.Expense

// data class: sadece veri taşıyan sınıf. Kotlin eşitlik (==), toString ve copy gibi
// fonksiyonları kendisi yazar. Her alanın varsayılan değeri olduğu için HomeUiState()
// boş bir paket verir (liste boş, toplam 0, yükleniyor).
data class HomeUiState(
    val expenses: List<Expense> = emptyList(), // ekranda gösterilecek harcamalar
    val totalInKurus: Long = 0,                // hepsinin toplamı, kuruş cinsinden (228665 = ₺2.286,65)
    // Veritabanından ilk liste henüz gelmediyse true. Neden gerekli? Boş liste iki farklı anlama
    // gelebiliyor: "hiç harcama yok" ya da "daha yükleniyor". Bu alan ikisini ayırıyor; ekran
    // "Henüz harcama yok" yazısını sadece yükleme bitince ve liste gerçekten boşsa gösteriyor.
    // Varsayılanı true: HomeUiState() = "yükleniyor" paketi (ViewModel'in initialValue'su).
    val isLoading: Boolean = true,
)