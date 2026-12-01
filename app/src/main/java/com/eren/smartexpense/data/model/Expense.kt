/*
 * Expense.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Bir harcamanın hangi bilgilerden oluştuğunu tarif eder: hangi
 *   mağazada, ne kadar, hangi gün ve hangi kategoride harcandı.
 *   İçinde hiçbir hesap ya da ekran kodu yok, sadece bir veri kalıbı.
 *
 * Ne işe yarar:
 *   Uygulamadaki her harcama bu kalıba uyar. Liste, toplam, kategori
 *   karşılaştırması, ileride Room veritabanı ve Claude'un fişten
 *   okuduğu bilgiler; hepsi Expense nesneleri üzerinden konuşur.
 *
 * Kullandığı dosyalar:
 *   - data/model/Category.kt  -> harcamanın kategorisi (Category tipi)
 *   - java.time.LocalDate     -> tarih tipi (Java'nın hazır sınıfı)
 *
 * Bu dosyayı kullananlar:
 *   - data/SampleData.kt      -> örnek harcamaları bu kalıpla oluşturur
 *   - ui/home/HomeScreen.kt   -> listeyi ve kartları çizerken okur
 *   - ui/home/HomeViewModel.kt -> harcama listesini tutar
 */
package com.eren.smartexpense.data.model

import java.time.LocalDate

/**
 * Tek bir harcama kaydı.
 *
 * data class: Sadece veri taşımak için kullanılan sınıf.
 * Kotlin bizim için equals, hashCode, toString ve copy fonksiyonlarını otomatik yazar.
 * Bir harcamanın sahip olduğu bilgileri tanımladık. Her bilginin bir adı ve bir türü var:
 * val a bir kez deger verilir bir daha degistirilemez.
 */
data class Expense(
    // Her harcamanın kendine ait numarası. İki harcamanın id'si aynı olmamalı,
    // çünkü HomeScreen'deki liste satırları birbirinden bu numarayla ayırt ediyor.
    val id: Long,

    // Mağaza ya da yerin adı: "Migros", "Starbucks" gibi.
    val storeName: String,

    val amountInKurus: Long, // 125,50 TL -> 12550. Para için ondalıklı sayı (Double) kullanmıyoruz.

    // Harcamanın yapıldığı gün. Saat bilgisi yok, sadece yıl-ay-gün.
    val date: LocalDate,

    // Market mi, ulaşım mı, fatura mı... Seçenekler Category.kt'de sabit.
    val category: Category,

    val note: String? = null, // ? = boş olabilir. Her harcamanın notu olmak zorunda değil.
)
