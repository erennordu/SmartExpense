/*
 * RecurringIncome.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Her ay gelen bir gelirin (maaş, kira geliri...) ŞABLONUNU tanımlar. Room bu sınıftan
 *   "recurring_incomes" tablosunu oluşturur.
 *
 * Ne işe yarar:
 *   Kullanıcı maaşını bir kez girer; uygulama her ay o gün gelince bunu "incomes" tablosuna o ayın geliri
 *   olarak EKLEMEZ; günü gelince ana sayfada "Maaşın yattı mı?" kartı çıkar, kullanıcı onaylayınca eklenir.
 *   lastAddedMonth "hangi aya kadar cevaplandı?" bilgisidir; snoozedUntil "Henüz değil" ertelemesidir.
 *
 * Kullandığı dosyalar:
 *   - (yok; sadece Room etiketleri)
 *
 * Bu dosyayı kullananlar:
 *   - data/local/IncomeDao.kt, data/IncomeRepository.kt, data/income/IncomeMath.kt, ui/income/...
 */
package com.eren.smartexpense.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(tableName = "recurring_incomes")
data class RecurringIncome(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    // Aylık tutar, kuruş cinsinden.
    val amountInKurus: Long,
    // Her ayın kaçında geldiği: 1..31. Ay o kadar çekmiyorsa ayın son günü sayılır.
    val dayOfMonth: Int,
    // En son hangi ay için gelir eklendi: "2026-12" biçiminde. Hiç eklenmediyse null.
    val lastAddedMonth: String? = null,
    // "Henüz değil" denince: bu tarihe kadar (o gün dahil DEĞİL) onay kartı gizlenir. Yarın = bugün + 1. Yoksa null.
    val snoozedUntil: LocalDate? = null,
)
