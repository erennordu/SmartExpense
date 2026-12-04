/*
 * ScannedReceipt.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Bir fişten okunan dört bilgiyi tek pakette taşır: mağaza, tutar (kuruş), tarih, kategori.
 *
 * Ne işe yarar:
 *   Claude fişi okuyunca cevabı JSON yazısı olarak gönderir. ReceiptParser o yazıyı çözüp bu
 *   pakete koyar; form da bu paketteki bilgilerle kutularını doldurur.
 *   Expense'ten farkı: buradaki HER alan boş (null) olabilir. Fiş buruşuk, soluk ya da yarım
 *   çekilmiş olabilir; Claude bulamadığı bilgiyi null bırakır, kullanıcı formda kendisi tamamlar.
 *
 * Kullandığı dosyalar:
 *   - data/model/Category.kt -> kategori tipi
 *
 * Bu dosyayı kullananlar:
 *   - data/receipt/ReceiptParser.kt -> JSON'dan bu paketi üretir
 *   - data/receipt/ClaudeReceiptScanner.kt -> scan'in sonucu olarak döndürür
 *   - ui/scan/ReceiptScanState.kt -> Success durumunda taşır (ViewModel yayınlar)
 *   - ui/addexpense/AddExpenseScreen.kt -> Success gelince formu bu bilgilerle doldurur
 */
package com.eren.smartexpense.data.receipt

import com.eren.smartexpense.data.model.Category
import java.time.LocalDate

// Tipin sonundaki ? : "bu alan null olabilir" demek (String? = ya bir yazı ya da hiçbir şey).
// data class: Kotlin eşitlik (==) fonksiyonunu kendisi yazar; testlerde iki paketi
// assertEquals ile karşılaştırabilmemiz bu sayede.
data class ScannedReceipt(
    val storeName: String?,    // ör. "Migros"
    val amountInKurus: Long?,  // ör. 24590 (= ₺245,90). Expense'teki gibi kuruş cinsinden.
    val date: LocalDate?,      // ör. 2026-12-03
    val category: Category?,   // ör. Category.GROCERY
)
