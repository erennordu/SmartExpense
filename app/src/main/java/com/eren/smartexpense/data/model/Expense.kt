/*
 * Expense.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Bir harcamanın hangi bilgilerden oluştuğunu tarif eder: hangi mağazada, ne kadar,
 *   hangi gün, hangi kategoride ve (varsa) hangi notla. İçinde hesap ya da ekran kodu yok,
 *   sadece bir veri kalıbı. Room bu kalıbı veritabanında "expenses" tablosu olarak saklar.
 *
 * Ne işe yarar:
 *   Uygulamadaki her harcama bu kalıba uyar. Veritabanı (Room), Repository, ViewModel ve
 *   ekranlar birbirine harcamayı hep Expense nesnesi olarak verir. İleride Claude'un fişten
 *   okuduğu bilgiler de bir Expense'e dönüşecek.
 *
 * Kullandığı dosyalar:
 *   - data/model/Category.kt -> harcamanın kategorisi (Category tipi)
 *   - java.time.LocalDate    -> tarih tipi (Java'nın hazır sınıfı)
 *   - Room kütüphanesi       -> @Entity, @PrimaryKey etiketleri
 *
 * Bu dosyayı kullananlar:
 *   - data/local/ExpenseDatabase.kt     -> entities = [Expense::class] ile tabloyu Room'a tanıtır
 *   - data/local/ExpenseDao.kt          -> tabloya ekler, okur, siler, günceller
 *   - data/ExpenseRepository.kt         -> harcamaları DAO ile ViewModel arasında taşır
 *   - data/SampleData.kt                -> Preview (önizleme) için örnek harcamalar
 *   - ui/home/HomeUiState.kt            -> ekranda gösterilecek harcama listesi
 *   - ui/home/HomeViewModel.kt          -> ekle / sil / güncelle isteklerini Repository'ye iletir
 *   - ui/summary/MonthlySummary.kt      -> aylık özeti hesaplarken tarih, tutar ve kategoriyi okur
 *   - ui/home/HomeScreen.kt             -> listeyi ve kartları çizer
 *   - ui/addexpense/AddExpenseScreen.kt -> formdan yeni Expense oluşturur ya da var olanı düzenler
 *   - MainActivity.kt                   -> düzenlenecek harcamayı id'sine göre listede bulur
 *   - androidTest/.../ExpenseDaoTest.kt -> DAO testlerinde örnek harcamalar
 *   - data/ask/SpendingAnswer.kt        -> sorgu filtrelerini harcamaların tarih, tutar, mağaza ve kategorisine uygular
 */
package com.eren.smartexpense.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * Tek bir harcama kaydı.
 *
 * data class: sadece veri taşımak için yazılan sınıf. Kotlin equals, hashCode, toString ve
 * copy fonksiyonlarını bizim için otomatik yazar (copy: "aynısını, şu alanı değiştirerek ver").
 * Her alan "val ad: Tür" biçiminde. val: bir kez değer verilir, sonra değiştirilemez.
 * Bir harcamayı değiştirmek istersek copy ile yeni bir Expense oluştururuz.
 */
// @Entity: Room'a "bu sınıf veritabanında bir tablo" der. Her alan bir sütun, her Expense bir satır olur.
// tableName: tablonun adı. İçinde birçok harcama olduğu için çoğul ("expenses").
@Entity(tableName = "expenses")
data class Expense(
    // @PrimaryKey: her satırın eşi olmayan kimliği. Room silme ve güncellemede satırı bununla bulur;
    // HomeScreen'deki liste de satırları bu numarayla birbirinden ayırt eder.
    // autoGenerate = true: numarayı Room verir. "= 0" varsayılan değer: yeni harcamayı id yazmadan
    // oluştururuz, Room id = 0 görünce sıradaki numarayı koyar.
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    // Mağaza ya da yerin adı: "Migros", "Starbucks" gibi.
    val storeName: String,

    // Tutar kuruş cinsinden tam sayı: 125,50 TL -> 12550.
    // Neden Double değil? Ondalıklı sayılar bazı değerleri tam saklayamaz (0.1 + 0.2 = 0.30000000000000004);
    // para hesabında bu küçük hatalar birikir. Kuruşla tam sayı tutunca hiç hata olmaz.
    val amountInKurus: Long,

    // Harcamanın yapıldığı gün (yıl-ay-gün, saat yok).
    // Room LocalDate'i kendiliğinden saklayamaz; data/local/Converters.kt onu "2026-12-02" yazısına çevirir.
    val date: LocalDate,

    // Market mi, ulaşım mı, fatura mı... Seçenekler Category.kt'de sabit.
    val category: Category,

    // String?: soru işareti "boş (null) olabilir" demek. Her harcamanın notu olmak zorunda değil.
    val note: String? = null,
)
