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
 *   - ui/ask/AskViewModel.kt -> viewModel(factory = AskViewModel.Factory): sohbet durumu, ask(soru)
 *   - ui/ask/AskScreen.kt    -> asıl ekran (balonlar, öneri çipleri, yazı kutusu)
 *   - lifecycle-runtime-compose -> collectAsStateWithLifecycle
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt -> NavHost'taki "ask" adresinde çizer
 */
package com.eren.smartexpense.ui.ask

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun AskRoute() {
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
