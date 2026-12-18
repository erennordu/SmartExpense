/*
 * ReceiptScanState.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Fiş taramanın o an hangi aşamada olduğunu anlatan 4 durumu tanımlar:
 *   Idle (bekliyor), Loading (Claude okuyor), Success (okunan bilgiler hazır),
 *   Error (okunamadı, ekrana yazılacak mesajın numarasıyla ve hatanın türüyle: ScanErrorKind).
 *   ScanErrorKind: hatanın 5 türü (anahtar yok, anahtar geçersiz, internet yok, hizmet kullanılamıyor, fiş okunamadı).
 *
 * Ne işe yarar:
 *   ViewModel durumu bu paketle ekrana bildirir; ekran sadece "hangi durumdayız?" diye bakıp
 *   ona göre çizer (dönen yuvarlak, formu doldurma, hata sayfası). Ekran hiçbir iş mantığı bilmez.
 *
 * Kullandığı dosyalar:
 *   - data/receipt/ScannedReceipt.kt -> Success'in taşıdığı okunmuş fiş bilgileri; UnreadableReason (Error'un nedeni)
 *
 * Bu dosyayı kullanan(lar):
 *   - ui/scan/ReceiptScanViewModel.kt -> durumu üretir ve state olarak yayınlar
 *   - MainActivity.kt -> viewModel'den toplayıp forma verir
 *   - ui/addexpense/ExpenseFormRoute.kt -> durumu forma iletir (düzenlemede hep Idle verir)
 *   - ui/addexpense/AddExpenseScreen.kt -> Loading'de "okunuyor" satırı, Success'te formu doldurur ve
 *                                          kaydederken fromReceipt'i hesaplar; Error'da kendisi bir şey çizmez
 *   - ui/states/ScanErrorSheet.kt -> ScanErrorKind'e göre başlık, sebep ve butonları seçer
 *                                    (hatayı bu alt sayfa gösterir; MainActivity, Error gelince onu formun üstünde açar)
 */
package com.eren.smartexpense.ui.scan

import androidx.annotation.StringRes
import com.eren.smartexpense.data.receipt.ScannedReceipt
import com.eren.smartexpense.data.receipt.UnreadableReason

// Hatanın türü. Mesaj numarası (messageRes) sadece bir yazıyı seçer; tür ise EKRANIN DAVRANIŞINI seçer:
// ör. NETWORK ve UNAVAILABLE'da "Sonra oku" butonu çıkar (fotoğraf iyi, sonra okunabilir), UNREADABLE'da ipuçları gösterilir.
// enum class: sabit, kapalı bir seçenek listesi (Category gibi).
enum class ScanErrorKind { NO_API_KEY, INVALID_KEY, NETWORK, UNAVAILABLE, UNREADABLE }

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
    // reason: sadece UNREADABLE'da, Claude fişin neden okunamadığını söylediyse dolu (yoksa null).
    // Hata sayfası (ScanErrorSheet) buna göre somut cümle ve ipuçları seçer.
    data class Error(
        @StringRes val messageRes: Int,
        val kind: ScanErrorKind,
        val reason: UnreadableReason? = null,
    ) : ReceiptScanState
}
