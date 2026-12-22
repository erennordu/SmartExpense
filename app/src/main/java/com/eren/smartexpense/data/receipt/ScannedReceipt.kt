/*
 * ScannedReceipt.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Bir fişten okunan dört bilgiyi tek pakette taşır: mağaza, tutar (kuruş), tarih, kategori.
 *   Ayrıca Claude'un "bu alandan emin değilim" dediği alanları (uncertainFields) ve kısa nedenini
 *   (uncertaintyNote) taşır. Buna "güven seviyesi" (confidence) diyoruz.
 *
 * Ne işe yarar:
 *   Claude fişi okuyunca cevabı JSON yazısı olarak gönderir. ReceiptParser o yazıyı çözüp bu
 *   pakete koyar; form da bu paketteki bilgilerle kutularını doldurur.
 *   Güven fikri: yüzde vermek yerine iki seviye var. Bir alan uncertainFields içinde ise "⚠ Kontrol et"
 *   (sarı kart), değilse "✓ Emin". Form bunu fişi okuduktan sonra kullanıcıya gösterir; böylece
 *   kullanıcı kör kör güvenmez, sadece şüpheli alanlara bakar.
 *   UnreadableReason: fiş hiç okunamadıysa nedeni (karanlık, bulanık, kırpık, fiş değil); hata sayfası kullanır.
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
 *   - UnreadableReason (okunamama nedeni) şunlarda kullanılır: ReceiptScanner.kt, ui/scan/ReceiptScanState.kt,
 *     ui/scan/ReceiptScanViewModel.kt, ui/states/ScanErrorSheet.kt, ClaudeReceiptScanner.kt, ReceiptParser.kt
 *   - ui/addexpense/AddExpenseScreen.kt -> Success gelince formu bu bilgilerle doldurur, sarı/Emin etiketlerini çizer
 */
package com.eren.smartexpense.data.receipt

import com.eren.smartexpense.data.model.Category
import java.time.LocalDate

// Güven bildirilebilen alanlar. JSON'daki adları (storeName, total, date, category) ReceiptParser
// bu sabitlere çevirir. enum class: sabit, kapalı bir seçenek listesi (Category gibi).
enum class ReceiptField { STORE, TOTAL, DATE, CATEGORY }

// Fiş okunamadığında Claude'un bildirdiği ANA neden. Hata sayfası (ScanErrorSheet) bu nedene göre
// "fotoğraf karanlık" ya da "bulanık" gibi somut bir cümle ve ipuçları gösterir.
// DARK: çok karanlık, BLURRY: bulanık, CROPPED: fişin bir kısmı kadraj dışında, NOT_A_RECEIPT: fotoğrafta fiş yok.
enum class UnreadableReason { DARK, BLURRY, CROPPED, NOT_A_RECEIPT }

// Tipin sonundaki ? : "bu alan null olabilir" demek (String? = ya bir yazı ya da hiçbir şey).
// data class: Kotlin eşitlik (==) fonksiyonunu kendisi yazar; testlerde iki paketi
// assertEquals ile karşılaştırabilmemiz bu sayede.
data class ScannedReceipt(
    val storeName: String?,    // ör. "Migros"
    val amountInKurus: Long?,  // ör. 24590 (= ₺245,90). Expense'teki gibi kuruş cinsinden.
    val date: LocalDate?,      // ör. 2026-12-03
    val category: Category?,   // ör. Category.GROCERY
    // Claude'un tahmin ettiği ya da yazısı net okunmayan alanlar. Boş küme = hepsinden emin.
    // = emptySet(): varsayılan değer; eski çağrılar (ve testler) bu iki alanı yazmak zorunda kalmaz.
    val uncertainFields: Set<ReceiptField> = emptySet(),
    // Claude'un tek cümlelik Türkçe nedeni (ör. "Fişteki tarih bulanık, ayı tahmin ettim."). Yoksa null.
    val uncertaintyNote: String? = null,
    // Fiş okunamadıysa Claude'un söylediği ana neden; okunduysa ya da neden bilinmiyorsa null.
    // Varsayılan null: eski çağrılar ve testler bu alanı yazmak zorunda kalmaz.
    val unreadableReason: UnreadableReason? = null,
    // Tarih çok eski mi (60 günden fazla)? Bunu yapay zekâ değil KOD söyler (ReceiptParser.kt): yapay zekâ yılı yanlış
    // okuyup "eminim" diyebiliyor. true ise DATE, uncertainFields içinde de olur ve form tarih kartını sarı yapar.
    val dateLooksOld: Boolean = false,
)
