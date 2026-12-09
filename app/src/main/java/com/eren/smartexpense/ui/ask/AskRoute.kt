/*
 * AskRoute.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "ask" (Asistan) sekmesinin giriş noktası. ŞİMDİLİK bir taslak (stub): bugünkü soru sorma ekranını
 *   (AskScreen + AskViewModel) olduğu gibi çizer. HCI Asistan ekranı (Görev 5) bu dosyanın İÇİNİ yeniden
 *   yazacak; imza (parametresiz) DEĞİŞMEYECEK.
 *
 * Ne işe yarar:
 *   MainActivity ViewModel'i bilmesin, sadece AskRoute() desin diye (Route / Screen ayrımı, bkz. HomeRoute).
 *
 * Kullandığı dosyalar:
 *   - ui/ask/AskViewModel.kt -> viewModel(factory = AskViewModel.Factory): sohbet durumu, ask(soru)
 *   - ui/ask/AskScreen.kt    -> asıl ekran
 *   - lifecycle-runtime-compose -> dropUnlessResumed (geri okuna çift dokunma koruması)
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt -> NavHost'taki "ask" adresinde çizer
 */
package com.eren.smartexpense.ui.ask

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun AskRoute() {
    // Sohbet telefon döndürülünce kalır (ViewModel); kaydedilmez.
    val askViewModel: AskViewModel = viewModel(factory = AskViewModel.Factory)
    val askState by askViewModel.uiState.collectAsStateWithLifecycle()
    // Geri oku sistemin geri tuşuyla aynı işi yapar (bkz. AnalysisRoute).
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    AskScreen(
        uiState = askState,
        onAsk = askViewModel::ask,
        onBack = dropUnlessResumed { backDispatcher?.onBackPressed() },
        modifier = Modifier.fillMaxSize(),
    )
}
