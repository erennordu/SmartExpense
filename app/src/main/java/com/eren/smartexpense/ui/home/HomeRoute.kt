/*
 * HomeRoute.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "home" (Ana sayfa) sekmesinin giriş noktası (route composable). MainActivity sadece bunu çağırır ve
 *   ekrandan çıkan istekleri (callback) alır: Analiz'e git, Harcamalar'a git, ayarları aç, harcamayı düzenle,
 *   fiş tara, elle ekle, bekleyen fişi oku.
 *   ŞİMDİLİK bir taslak (stub): içinde bugünkü HomeScreen çiziliyor; üstte başlık ve ayarlar (dişli) butonu,
 *   bekleyen fiş varsa "Bekleyen fişi şimdi oku" butonu var. HCI ana sayfası (Görev 2) bu dosyanın İÇİNİ
 *   yeniden yazacak; fonksiyonun imzası (adı ve parametreleri) DEĞİŞMEYECEK.
 *
 * Ne işe yarar:
 *   Route / Screen ayrımı: Route, ViewModel'i bulan ve veriyi toplayan "bağlantı" katmanı; Screen (HomeScreen)
 *   sadece kendisine verileni çizen katman. MainActivity ViewModel'i bilmek zorunda kalmaz, ekran testleri de
 *   ViewModel olmadan sahte veriyle Screen'i çizebilir.
 *
 * Kullandığı dosyalar:
 *   - ui/home/HomeViewModel.kt -> viewModel(factory = HomeViewModel.Factory): liste ve toplam (uiState), silme
 *   - ui/home/HomeScreen.kt    -> asıl ekran
 *   - SmartExpenseApplication.kt -> AppContainer.settingsRepository (bekleyen fiş var mı)
 *   - res/values/strings.xml, strings_app.xml -> app_name, settings_description, pending_receipt_read
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt -> NavHost'taki "home" adresinde HomeRoute'u çizer, callback'leri gezinmeye bağlar
 */
package com.eren.smartexpense.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eren.smartexpense.R
import com.eren.smartexpense.SmartExpenseApplication
import com.eren.smartexpense.data.settings.AppSettings

// Parametreler (hepsi "olunca MainActivity'ye haber ver" callback'leri):
//   onOpenAnalysis      -> "Analiz ›"           onOpenExpenses -> "Tümü ›"
//   onOpenSettings      -> dişli (dil penceresi)  onEditExpense  -> bir harcamaya dokunuldu (id'si ile)
//   onScanReceipt       -> "Fiş tara" (boş ekrandaki buton)   onAddManually -> "Elle ekle"
//   onReadPendingReceipt -> "Okunmayı bekleyen fiş · Şimdi oku"
// Taslakta onOpenAnalysis, onOpenExpenses, onScanReceipt ve onAddManually henüz bir butona bağlı değil
// (sekmeler ve "Fiş tara" butonu zaten MainActivity'de); Görev 2 bunları HCI ana sayfasına bağlayacak.
@Suppress("UNUSED_PARAMETER")
@Composable
fun HomeRoute(
    onOpenAnalysis: () -> Unit,
    onOpenExpenses: () -> Unit,
    onOpenSettings: () -> Unit,
    onEditExpense: (Long) -> Unit,
    onScanReceipt: () -> Unit,
    onAddManually: () -> Unit,
    onReadPendingReceipt: () -> Unit,
) {
    val homeViewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory)
    val uiState by homeViewModel.uiState.collectAsStateWithLifecycle()

    // Ayarları doğrudan depodan okuyoruz (taslak için yeterli). LocalContext.current.applicationContext:
    // çalışan uygulamanın Application nesnesi; içindeki container ayarlar deposunu verir.
    val context = LocalContext.current
    val settingsFlow = remember {
        (context.applicationContext as SmartExpenseApplication).container.settingsRepository.settings
    }
    val settings by settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())

    Column(modifier = Modifier.fillMaxSize()) {
        // Üst satır: solda uygulama adı, sağda ayarlar (dişli). Eski ⋮ menüsünün yerini alıyor.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            val settingsDescription = stringResource(R.string.settings_description)
            // IconButton: en az 48dp dokunma alanı olan buton. İkon yerine ⚙️ emojisi (HCI tasarımındaki gibi);
            // ekran okuyucu emojiyi değil "Ayarlar" adını okusun diye semantics ile ad veriyoruz.
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.semantics { contentDescription = settingsDescription },
            ) {
                Text("⚙️")
            }
        }
        if (settings.pendingReceiptUri != null) {
            TextButton(onClick = onReadPendingReceipt, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(stringResource(R.string.pending_receipt_read))
            }
        }
        HomeScreen(
            uiState = uiState,
            onExpenseClick = { expense -> onEditExpense(expense.id) },
            onDeleteExpense = { expense -> homeViewModel.deleteExpense(expense) },
            // weight(1f): üst satırdan kalan bütün yüksekliği HomeScreen kaplasın.
            modifier = Modifier.weight(1f),
        )
    }
}
