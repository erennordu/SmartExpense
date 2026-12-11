/*
 * Income.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Gerçekleşmiş bir gelirin (maaş yattı, bir şey sattım...) veritabanındaki satırını tanımlar.
 *   Room bu sınıftan "incomes" tablosunu oluşturur.
 *
 * Ne işe yarar:
 *   "Bu ay ne kadar para girdi?" sorusu bu tablodan toplanır. Tek seferlik gelirler kullanıcı tarafından,
 *   her ay gelen gelirler (RecurringIncome) ise günü gelince uygulama tarafından buraya eklenir.
 *   Eklenen her ay ayrı satır olduğu için şablonun tutarını değiştirmek geçmiş ayları bozmaz.
 *
 * Kullandığı dosyalar:
 *   - data/local/Converters.kt -> date (LocalDate) alanını yazı olarak saklar
 *
 * Bu dosyayı kullananlar:
 *   - data/local/IncomeDao.kt, data/IncomeRepository.kt, data/income/IncomeMath.kt, ui/income/..., ui/home/...
 */
package com.eren.smartexpense.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(tableName = "incomes")
data class Income(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    // Gelirin adı (ör. "Maaş", "Ek iş").
    val name: String,
    // Tutar, kuruş cinsinden (₺32.000,00 -> 3_200_000).
    val amountInKurus: Long,
    // Gelirin geldiği gün.
    val date: LocalDate,
    // Her ay gelen bir şablondan eklendiyse o şablonun id'si; elle girilen tek seferlik gelirde null.
    // Sadece bir sayı, bağ (foreign key) değil: şablon silinse de bu satır kalır.
    val recurringId: Long? = null,
    // true: maaşın yanına eklenen ek ödeme (prim, mesai...). recurringId'si aynıdır ama şablonun asıl satırı DEĞİLDİR;
    // bu yüzden şablon düzenlenince/silinince asıl satırla karışmaz, Gelirlerim'de tek seferlik gibi görünür.
    @ColumnInfo(defaultValue = "0")
    val isExtra: Boolean = false,
)
