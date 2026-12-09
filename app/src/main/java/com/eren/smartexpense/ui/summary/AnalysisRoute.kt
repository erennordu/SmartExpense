/*
 * AnalysisRoute.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "analysis" (Analiz) sekmesinin giriş noktası. ŞİMDİLİK bir taslak (stub): bugünkü aylık özet ekranını
 *   (SummaryScreen + SummaryViewModel) olduğu gibi çizer. HCI Analiz ekranı (Görev 4) bu dosyanın İÇİNİ
 *   yeniden yazacak; imza (parametresiz) DEĞİŞMEYECEK.
 *
 * Ne işe yarar:
 *   MainActivity ViewModel'i bilmesin, sadece AnalysisRoute() desin diye (Route / Screen ayrımı, bkz. HomeRoute).
 *
 * Kullandığı dosyalar:
 *   - ui/summary/SummaryViewModel.kt -> viewModel(factory = SummaryViewModel.Factory): seçili ayın özeti, ay okları
 *   - ui/summary/SummaryScreen.kt    -> asıl ekran
 *   - lifecycle-runtime-compose      -> dropUnlessResumed (geri okuna çift dokunma koruması)
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt -> NavHost'taki "analysis" adresinde çizer
 */
package com.eren.smartexpense.ui.summary

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun AnalysisRoute() {
    // ViewModel bu adresin İÇİNDE isteniyor: sekmeden çıkılınca kaydedilen durumla birlikte saklanır
    // (MainActivity sekme geçişinde saveState/restoreState kullanıyor).
    val summaryViewModel: SummaryViewModel = viewModel(factory = SummaryViewModel.Factory)
    val summaryState by summaryViewModel.uiState.collectAsStateWithLifecycle()
    // Geri oku: sekmelerde "geri" sistemin geri tuşuyla aynı iş (ana sayfaya döner). OnBackPressedDispatcher,
    // geri tuşunu dağıtan Android nesnesi; onBackPressed() "geri tuşuna basılmış gibi yap" demek.
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    SummaryScreen(
        uiState = summaryState,
        onPreviousMonth = summaryViewModel::previousMonth,
        onNextMonth = summaryViewModel::nextMonth,
        // dropUnlessResumed: ekran tam açık (RESUMED) değilse tıklamayı yok sayar. Geri oka çok hızlı iki kez
        // basılırsa ikincisi (ekran kapanırken) ana sayfayı da kapatıp uygulamadan çıkmasın.
        onBack = dropUnlessResumed { backDispatcher?.onBackPressed() },
        modifier = Modifier.fillMaxSize(),
    )
}
