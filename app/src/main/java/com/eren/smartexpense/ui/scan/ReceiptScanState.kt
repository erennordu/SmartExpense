/*
 * ReceiptScanState.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Fiş taramanın o an hangi aşamada olduğunu anlatan 4 durumu tanımlar:
 *   Idle (bekliyor), Loading (Claude okuyor), Success (okunan bilgiler hazır),
 *   Error (okunamadı, ekrana yazılacak mesajın numarasıyla ve hatanın türüyle: ScanErrorKind).
 *   ScanErrorKind: hatanın 4 türü (anahtar yok, anahtar geçersiz, internet yok, fiş okunamadı).
 *
 * Ne işe yarar:
 *   ViewModel durumu bu paketle ekrana bildirir; ekran sadece "hangi durumdayız?" diye bakıp
 *   ona göre çizer (dönen yuvarlak, hata yazısı, formu doldurma). Ekran hiçbir iş mantığı bilmez.
 *
 * Kullandığı dosyalar:
 *   - data/receipt/ScannedReceipt.kt -> Success'in taşıdığı okunmuş fiş bilgileri
 *
 * Bu dosyayı kullanan(lar):
 *   - ui/scan/ReceiptScanViewModel.kt -> durumu üretir ve state olarak yayınlar
 *   - MainActivity.kt -> viewModel'den toplayıp forma verir
 *   - ui/addexpense/AddExpenseScreen.kt -> durumu çizer (yuvarlak, hata yazısı, formu doldurma)
 *   - ui/addexpense/ExpenseFormRoute.kt -> Success ise kaydedilen harcamaya fromReceipt = true yazar
 *   - ui/states/ScanErrorSheet.kt -> ScanErrorKind'e göre başlık, sebep ve butonları seçer
 *                                    (MainActivity, Error gelince bu alt sayfayı formun üstünde açar)
 */
package com.eren.smartexpense.ui.scan

import androidx.annotation.StringRes
import com.eren.smartexpense.data.receipt.ScannedReceipt

// Hatanın türü. Mesaj numarası (messageRes) sadece bir yazıyı seçer; tür ise EKRANIN DAVRANIŞINI seçer:
// ör. sadece NETWORK'te "Sonra oku" butonu çıkar (internet gelince okunabilir), UNREADABLE'da ipuçları gösterilir.
// enum class: sabit, kapalı bir seçenek listesi (Category gibi).
enum class ScanErrorKind { NO_API_KEY, INVALID_KEY, NETWORK, UNREADABLE }

// sealed interface: olası durumların listesi KAPALI; alt türler sadece bu dosyada yazılabilir.
// Ekranda "when" ile her durumu ele alırken birini unutursak derleyici uyarır.
sealed interface ReceiptScanState {

    // data object: veri taşımayan tek bir örnek (singleton). Henüz bir şey yapılmadı.
    data object Idle : ReceiptScanState

    // Fotoğraf okunuyor / Claude cevap veriyor; ekran "Fiş okunuyor…" gösterir.
    data object Loading : ReceiptScanState

    // data class: veri taşıyan durum. Okunan bilgiler receipt içinde (bazı alanları boş olabilir).
    data class Success(val receipt: ScannedReceipt) : ReceiptScanState

    // @StringRes: "bu Int bir strings.xml kaynağının numarasıdır" diye derleyiciye/lint'e söyler.
    // Metni değil numarayı tutuyoruz; böylece ViewModel Context'e ihtiyaç duymaz ve dil değişince
    // ekran doğru dilde yazıyı kendisi getirir.
    // kind: hatanın türü (yukarıdaki ScanErrorKind).
    data class Error(@StringRes val messageRes: Int, val kind: ScanErrorKind) : ReceiptScanState
}
