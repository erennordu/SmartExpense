/*
 * Expense.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Bir harcamanın hangi bilgilerden oluştuğunu tarif eder: hangi mağazada, ne kadar,
 *   hangi gün, hangi kategoride, (varsa) hangi notla ve fişten mi okundu (fromReceipt). İçinde hesap ya da ekran kodu yok,
 *   sadece bir veri kalıbı. Room bu kalıbı veritabanında "expenses" tablosu olarak saklar.
 *
 * Ne işe yarar:
 *   Uygulamadaki her harcama bu kalıba uyar. Veritabanı (Room), Repository, ViewModel ve
 *   ekranlar birbirine harcamayı hep Expense nesnesi olarak verir. Claude'un fişten okuduğu bilgiler de
 *   formda kullanıcı onaylayınca bir Expense'e dönüşür (fromReceipt = true).
 *
 * Kullandığı dosyalar:
 *   - data/model/Category.kt -> harcamanın kategorisi (Category tipi)
 *   - java.time.LocalDate    -> tarih tipi (Java'nın hazır sınıfı)
 *   - Room kütüphanesi       -> @Entity, @PrimaryKey, @ColumnInfo etiketleri
 *
 * Bu dosyayı kullananlar:
 *   - data/local/ExpenseDatabase.kt     -> entities = [Expense::class] ile tabloyu Room'a tanıtır
 *   - data/local/ExpenseDao.kt          -> tabloya ekler, okur, siler, günceller
 *   - data/ExpenseRepository.kt         -> harcamaları DAO ile ViewModel arasında taşır
 *   - data/SampleData.kt                -> Preview (önizleme) için örnek harcamalar
 *   - ui/home/HomeUiState.kt            -> ana sayfanın durumunu (ay toplamı, son harcamalar) listeden kurar
 *   - ui/home/HomeViewModel.kt          -> Repository'den harcama listesini okur (yazmaz)
 *   - ui/expenses/ExpensesViewModel.kt  -> silme ve "GERİ AL" (restoreExpense) isteklerini Repository'ye iletir
 *   - MainViewModel.kt                  -> ekle / güncelle / sil isteklerini Repository'ye iletir
 *   - ui/summary/MonthlySummary.kt      -> aylık özeti hesaplarken tarih, tutar ve kategoriyi okur
 *   - ui/home/HomeScreen.kt             -> listeyi ve kartları çizer
 *   - ui/addexpense/AddExpenseScreen.kt -> formdan yeni Expense oluşturur ya da var olanı düzenler
 *   - MainActivity.kt                   -> düzenlenecek harcamayı id'sine göre listede bulur
 *   - androidTest/.../ExpenseDaoTest.kt -> DAO testlerinde örnek harcamalar
 *   - data/ask/SpendingAnswer.kt        -> sorgu filtrelerini harcamaların tarih, tutar, mağaza ve kategorisine uygular
 *   - data/local/ExpenseDatabase.kt     -> MIGRATION_1_2: fromReceipt sütununu eski veritabanına ekler
 *   - ui/addexpense/AddExpenseScreen.kt -> kaydederken fromReceipt'i hesaplar (tarama başarılı ya da zaten fiştendi)
 *   - ui/expenses/ExpensesScreen.kt     -> fromReceipt true ise satırda "✨ fişten" yazar
 *   - androidTest/.../MigrationTest.kt  -> eski (v1) satırın göçten sonra fromReceipt = false olduğunu dener
 */
package com.eren.smartexpense.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.io.Serializable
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

    // Bu harcama fiş fotoğrafından mı okundu (true) yoksa elle mi girildi (false)?
    // Harcamalar listesi buna bakıp satıra "✨ fişten" yazar.
    // Bu alan sonradan (veritabanı sürüm 2'de) eklendi. Eski satırlarda bu sütun yoktu;
    // MIGRATION_1_2 (ExpenseDatabase.kt) sütunu ekler ve eski satırlara 0 (= false) yazar.
    // @ColumnInfo(defaultValue = "0"): sütunun SQL'deki varsayılan değeri. Yeni kurulan veritabanında da
    // göçün eklediği sütunla AYNI tanım (DEFAULT 0) olsun diye; Room açılışta ikisini karşılaştırır.
    // Room Boolean'ı INTEGER olarak saklar: false = 0, true = 1.
    @ColumnInfo(defaultValue = "0")
    val fromReceipt: Boolean = false,
    // Bu harcama bir abonelikten otomatik eklendiyse o aboneliğin id'si; elle/fişle girildiyse null.
    // Listede 🔁 işaretini göstermek için kullanılır. Abonelik silinse de bu sayı kalır (harcama silinmez).
    val subscriptionId: Long? = null,
) : Serializable // bayta çevrilebilir: sohbet saklanırken gerekir (ui/ask/ChatSaver.kt)
