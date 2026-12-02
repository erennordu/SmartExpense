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
 *   - Room kütüphanesi        -> @Entity, @PrimaryKey: bu sınıf veritabanında "expenses" tablosu olarak saklanıyor
 *
 * Bu dosyayı kullananlar:
 *   - data/local/ExpenseDatabase.kt -> entities = [Expense::class] ile tabloyu tanıtır
 *   - data/local/ExpenseDao.kt      -> tabloya ekler, tablodan okur
 *   - data/ExpenseRepository.kt     -> harcamaları ViewModel'e taşır
 *   - data/SampleData.kt            -> önizleme için örnek harcamalar
 *   - ui/home/HomeViewModel.kt      -> listeyi ve toplamı ekrana hazırlar
 *   - ui/home/HomeScreen.kt         -> listeyi ve kartları çizerken okur
 *   - ui/addexpense/AddExpenseScreen.kt -> formdan yeni Expense oluşturur
 */
package com.eren.smartexpense.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * Tek bir harcama kaydı.
 *
 * data class: Sadece veri taşımak için kullanılan sınıf.
 * Kotlin bizim için equals, hashCode, toString ve copy fonksiyonlarını otomatik yazar.
 * Bir harcamanın sahip olduğu bilgileri tanımladık. Her bilginin bir adı ve bir türü var:
 * val a bir kez deger verilir bir daha degistirilemez.
 */
// @Entity: Room'a "bu sınıf veritabanında bir tablo" der. Her alan bir sütun, her Expense bir satır olur.
// tableName: tablonun adı. Bir tabloda birçok harcama olduğu için çoğul.
@Entity(tableName = "expenses")
data class Expense(
    // Her harcamanın kendine ait numarası. İki harcamanın id'si aynı olmamalı,
    // çünkü HomeScreen'deki liste satırları birbirinden bu numarayla ayırt ediyor.
    // @PrimaryKey: tablodaki her satırın eşi olmayan kimliği ("3 numaralı harcamayı sil" diyebilmek için).
    // autoGenerate = true: id'yi Room verir. Yeni harcama id = 0 ile gelir, Room sıradaki numarayı koyar.
    // = 0: varsayılan değer, yeni harcama oluştururken id yazmak zorunda değiliz.
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    // Mağaza ya da yerin adı: "Migros", "Starbucks" gibi.
    val storeName: String,

    val amountInKurus: Long, // 125,50 TL -> 12550. Para için ondalıklı sayı (Double) kullanmıyoruz.

    // Harcamanın yapıldığı gün. Saat bilgisi yok, sadece yıl-ay-gün.
    // Room LocalDate'i kendiliğinden saklayamaz; data/local/Converters.kt onu "2026-12-02" yazısına çeviriyor.
    val date: LocalDate,

    // Market mi, ulaşım mı, fatura mı... Seçenekler Category.kt'de sabit.
    val category: Category,

    val note: String? = null, // ? = boş olabilir. Her harcamanın notu olmak zorunda değil.
)
