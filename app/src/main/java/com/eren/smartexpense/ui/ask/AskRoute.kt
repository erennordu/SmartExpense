/*
 * AskRoute.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "ask" (Asistan) sekmesinin giriş noktası. ViewModel'i ister, durumunu (AskUiState) izler ve
 *   HCI Asistan ekranını (AskScreen) çizer; ekrandan gelen "bu soru soruldu" haberini ViewModel'in
 *   ask fonksiyonuna iletir.
 *
 * Ne işe yarar:
 *   MainActivity ViewModel'i bilmesin, sadece AskRoute() desin diye (Route / Screen ayrımı, bkz. HomeRoute).
 *   Sohbet ViewModel'de durduğu için telefon döndürülünce kaybolmaz. Bu ekran artık bir alt sekme olduğundan
 *   geri oku yoktur; sistemin geri tuşu NavHost tarafından zaten ele alınır.
 *
 * Kullandığı dosyalar:
 *   - onEditExpense (parametre) -> MainActivity verir; "şu harcamayı düzenle" haberi (id ile)
 *   - ui/ask/AskViewModel.kt -> viewModel(factory = AskViewModel.Factory): sohbet durumu, ask(soru)
 *   - ui/ask/AskScreen.kt    -> asıl ekran (balonlar, öneri çipleri, yazı kutusu)
 *   - lifecycle-runtime-compose -> collectAsStateWithLifecycle
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt -> NavHost'taki "ask" adresinde çizer; onEditExpense'i düzenleme formuna gitmeye bağlar
 */
package com.eren.smartexpense.ui.ask

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun AskRoute(
    // Cevabın dayandığı bir harcamaya dokunulunca MainActivity düzenleme formunu açar. Burada imzaya bağlandı;
    // AskScreen'e iletmek ve kullanmak Asistan ekranının kendi görevinde, şimdilik kullanılmıyor.
    onEditExpense: (Long) -> Unit,
) {
    // Sohbet telefon döndürülünce kalır (ViewModel); kaydedilmez.
    val askViewModel: AskViewModel = viewModel(factory = AskViewModel.Factory)
    // collectAsStateWithLifecycle: StateFlow'u Compose durumuna çevirir; ekran görünmezken dinlemeyi bırakır.
    val askState by askViewModel.uiState.collectAsStateWithLifecycle()
    AskScreen(
        uiState = askState,
        onAsk = askViewModel::ask,
        modifier = Modifier.fillMaxSize(),
    )
}
