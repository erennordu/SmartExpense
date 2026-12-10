/*
 * AnalysisRoute.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "analysis" (Analiz) sekmesinin giriş noktası: ViewModel'i ister, durumunu dinler ve Analiz ekranını
 *   (SummaryScreen) çizer. İmza (parametresiz) sabittir.
 *
 * Ne işe yarar:
 *   MainActivity ViewModel'i bilmesin, sadece AnalysisRoute() desin diye (Route / Screen ayrımı, bkz. HomeRoute).
 *
 * Kullandığı dosyalar:
 *   - ui/summary/SummaryViewModel.kt -> viewModel(factory = SummaryViewModel.Factory): seçili ayın özeti, ay okları
 *   - ui/summary/SummaryScreen.kt    -> asıl ekran
 *   - lifecycle-runtime-compose      -> collectAsStateWithLifecycle (akışı ekran görünürken dinler)
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt -> NavHost'taki "analysis" adresinde çizer
 */
package com.eren.smartexpense.ui.summary

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun AnalysisRoute() {
    // ViewModel bu adresin İÇİNDE isteniyor: sekmeden çıkılınca kaydedilen durumla birlikte saklanır
    // (MainActivity sekme geçişinde saveState/restoreState kullanıyor).
    val summaryViewModel: SummaryViewModel = viewModel(factory = SummaryViewModel.Factory)
    val summaryState by summaryViewModel.uiState.collectAsStateWithLifecycle()
    SummaryScreen(
        uiState = summaryState,
        onPreviousMonth = summaryViewModel::previousMonth,
        onNextMonth = summaryViewModel::nextMonth,
        modifier = Modifier.fillMaxSize(),
    )
}
