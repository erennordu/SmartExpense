/*
 * ReceiptScanState.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Fiş taramanın o an hangi aşamada olduğunu anlatan 4 durumu tanımlar:
 *   Idle (bekliyor), Loading (Claude okuyor), Success (okunan bilgiler hazır),
 *   Error (okunamadı, ekrana yazılacak mesajın numarasıyla).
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
 */
package com.eren.smartexpense.ui.scan

import androidx.annotation.StringRes
import com.eren.smartexpense.data.receipt.ScannedReceipt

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
    data class Error(@StringRes val messageRes: Int) : ReceiptScanState
}
