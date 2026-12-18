/*
 * ReceiptScanViewModel.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Seçilen fiş fotoğrafının Uri'sini alır; ImageLoader ile küçültülmüş JPEG'e çevirir, ReceiptScanner
 *   (Claude) ile okutur ve sonucu ReceiptScanState olarak yayınlar (Idle -> Loading -> Success/Error).
 *   scanErrorMessage: bir hatayı kullanıcıya gösterilecek Türkçe mesajın (string kaynağı) numarasına çevirir.
 *   scanErrorKind: bir hatayı türüne (ScanErrorKind) çevirir; hata alt sayfası (ScanErrorSheet) buna göre çizilir.
 *   lastUri: en son taranan fotoğrafın adresi ("Sonra oku" denince bu adres ayarlara kaydedilir).
 *
 * Ne işe yarar:
 *   Ekranlar ile tarayıcı arasındaki köprü (MVVM'deki ViewModel). Ekran sadece "şu fotoğrafı tara" der
 *   ve state'i dinler; yavaş işi (dosya okuma, internet) ve hata yönetimini burası üstlenir.
 *   Telefon yan çevrilince ViewModel silinmez, devam eden tarama kaybolmaz.
 *
 * Kullandığı dosyalar:
 *   - data/receipt/ReceiptScanner.kt     -> fotoğrafı okutan sözleşme + hata türleri
 *   - data/receipt/ImageLoader.kt        -> Uri'den JPEG baytlarını çıkarır
 *   - data/receipt/ScannedReceipt.kt     -> okunan bilgiler (Success içinde)
 *   - ui/scan/ReceiptScanState.kt        -> yayınlanan durumlar ve ScanErrorKind
 *   - SmartExpenseApplication.kt         -> Factory, scanner ve imageLoader'ı AppContainer'dan alıyor
 *   - res/values/strings.xml             -> hata mesajları (scan_error_*)
 *
 * Bu dosyayı kullanan(lar):
 *   - ui/scan/ScanErrorMessageTest.kt (test) -> scanErrorMessage'ı kontrol eder
 *   - MainActivity.kt -> viewModel(factory = ReceiptScanViewModel.Factory) ile alır; scan'i çağırır, state'i forma verir,
 *                        "Sonra oku"da lastUri'yi (MainViewModel üzerinden) bekleyen fiş olarak saklar; kaydederken
 *                        lastUri'ye bakıp okunan bekleyen fişi ayardan siler
 *   - ui/ask/AskViewModel.kt -> scanErrorMessage: geçersiz anahtar hatasının mesajını buradan alır
 */
package com.eren.smartexpense.ui.scan

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.eren.smartexpense.R
import com.eren.smartexpense.SmartExpenseApplication
import com.eren.smartexpense.data.receipt.ImageLoader
import com.eren.smartexpense.data.receipt.ReceiptScanException
import com.eren.smartexpense.data.receipt.ReceiptScanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Hata -> mesaj eşlemesi. Sınıfın dışında (top-level) tanımlı: ViewModel olmadan, Android olmadan
// test edilebilsin diye. Dönen Int bir strings.xml kaynağının numarasıdır (@StringRes).
@StringRes
fun scanErrorMessage(error: Throwable): Int =
    if (error is ReceiptScanException) {
        // when: "şuysa şunu yap" listesi. Burada error artık bir ReceiptScanException (sealed), ve
        // bu when'de "else" YOK: 4 türün hepsi yazılmak zorunda. İleride beşinci bir tür eklenir de
        // buraya yazılmazsa derleyici hata verir ("when must be exhaustive"); sessizce yanlış mesaj çıkmaz.
        when (error) {
            is ReceiptScanException.NoApiKey -> R.string.scan_error_no_key
            is ReceiptScanException.InvalidKey -> R.string.scan_error_invalid_key
            is ReceiptScanException.Network -> R.string.scan_error_network
            is ReceiptScanException.Unavailable -> R.string.scan_error_unavailable
            is ReceiptScanException.Unreadable -> R.string.scan_error_unreadable
        }
    } else {
        // Bizim türümüz olmayan beklenmeyen her hata (ör. resim açılamadı) için genel mesaj.
        R.string.scan_error_unreadable
    }

// Hata -> tür eşlemesi. scanErrorMessage ile aynı kalıp ve aynı kural: bizim türümüz olmayan her hata
// "okunamadı" sayılır (UNREADABLE).
fun scanErrorKind(error: Throwable): ScanErrorKind =
    if (error is ReceiptScanException) {
        when (error) {
            is ReceiptScanException.NoApiKey -> ScanErrorKind.NO_API_KEY
            is ReceiptScanException.InvalidKey -> ScanErrorKind.INVALID_KEY
            is ReceiptScanException.Network -> ScanErrorKind.NETWORK
            is ReceiptScanException.Unavailable -> ScanErrorKind.UNAVAILABLE
            is ReceiptScanException.Unreadable -> ScanErrorKind.UNREADABLE
        }
    } else {
        ScanErrorKind.UNREADABLE
    }

class ReceiptScanViewModel(
    private val scanner: ReceiptScanner,
    private val imageLoader: ImageLoader,
) : ViewModel() {

    // _state: sadece bu sınıfın değiştirebildiği (Mutable) durum kutusu. Başlangıçta Idle.
    private val _state = MutableStateFlow<ReceiptScanState>(ReceiptScanState.Idle)

    // state: ekrana açılan sadece-okunur hali. Ekran dinler ama değiştiremez.
    val state: StateFlow<ReceiptScanState> = _state.asStateFlow()

    // Çalışan tarama işi. Elimizde tutuyoruz ki gerektiğinde iptal edebilelim.
    // Neden gerekli: kullanıcı fotoğraf seçip (iş ~5 sn sürer) geri dönüp "Elle gir"e basarsa,
    // eski iş sonradan bitip boş formu eski fişin bilgileriyle doldurmasın. Aynı şekilde art arda
    // iki tarama başlarsa yavaş kalan ilki ikincinin sonucunu ezmesin.
    private var scanJob: Job? = null

    // En son taranmaya başlanan fotoğrafın adresi. "private set": dışarıdan okunur, sadece bu sınıf değiştirir.
    // İnternet yokken "Sonra oku" denirse MainActivity bu adresi ayarlara kaydeder, sonra tekrar okutur.
    // ViewModel'de durduğu için telefon döndürülünce kaybolmaz.
    var lastUri: Uri? = null
        private set

    // Fotoğrafı okutmaya başlar. Sonuç state'e yazılır; fonksiyon hemen döner.
    fun scan(uri: Uri) {
        // Loading'i coroutine başlamadan, burada ayarlıyoruz: ekran bir sonraki karede
        // "okunuyor" görsün, arada Idle görünüp titremesin.
        _state.value = ReceiptScanState.Loading
        lastUri = uri

        // Önceki iş hâlâ sürüyorsa iptal et; sadece en yeni tarama sonuç yazabilsin.
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            try {
                // withContext(Dispatchers.IO): loadJpeg dosya okur, resmi çözer (yavaş ve bloklayıcı).
                // Ana iş parçacığında yapılırsa ekran donar; bu yüzden arka plan (IO) havuzuna alıyoruz.
                val jpeg = withContext(Dispatchers.IO) { imageLoader.loadJpeg(uri) }
                // scanner.scan suspend: internet isteğini kendi içinde bekler, ekranı dondurmaz.
                val receipt = scanner.scan(jpeg)
                _state.value = ReceiptScanState.Success(receipt)
            } catch (e: CancellationException) {
                // İptal (ör. ViewModel silindi) bir "hata" değil, coroutine'in normal durma yolu.
                // Yutarsak iptal sistemi bozulur; bu yüzden aynen yukarı fırlatıyoruz.
                throw e
            } catch (e: Exception) {
                // reason: sadece Unreadable'da dolu olabilir ("as?": tip uymuyorsa null verir). Hata sayfası
                // bu nedene göre "fotoğraf karanlık" gibi somut bir cümle gösterir.
                val reason = (e as? ReceiptScanException.Unreadable)?.reason
                _state.value = ReceiptScanState.Error(scanErrorMessage(e), scanErrorKind(e), reason)
            }
        }
    }

    // Durumu başa alır (Idle). Hata mesajı kapatılınca ya da tarama sonucu kullanılınca çağrılır.
    fun reset() {
        // Önce çalışan taramayı iptal et, yoksa sonradan bitip Idle'ın üstüne Success yazar.
        scanJob?.cancel()
        _state.value = ReceiptScanState.Idle
    }

    companion object {
        // HomeViewModel.Factory ile aynı kalıp: viewModel() parametreli ViewModel'i kendisi kuramaz,
        // tarifi burada veriyoruz. Gerekenleri AppContainer'dan alıyoruz.
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as SmartExpenseApplication
                ReceiptScanViewModel(
                    scanner = application.container.receiptScanner,
                    imageLoader = application.container.imageLoader,
                )
            }
        }
    }
}
