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
import com.eren.smartexpense.data.ask.ExpenseDraft

@Composable
fun AskRoute(
    // Cevabın dayandığı bir harcamaya (alt sayfadaki satır) dokunulunca MainActivity düzenleme formunu açar.
    // AskScreen'e olduğu gibi iletilir.
    onEditExpense: (Long) -> Unit,
    // Öneri kartında "Düzenle"ye basılınca: MainActivity harcama formunu bu taslakla dolu açar.
    onEditDraft: (ExpenseDraft) -> Unit = {},
) {
    // Sohbet telefon döndürülünce kalır (ViewModel); kaydedilmez.
    val askViewModel: AskViewModel = viewModel(factory = AskViewModel.Factory)
    // collectAsStateWithLifecycle: StateFlow'u Compose durumuna çevirir; ekran görünmezken dinlemeyi bırakır.
    val askState by askViewModel.uiState.collectAsStateWithLifecycle()
    AskScreen(
        uiState = askState,
        onAsk = askViewModel::ask,
        onEditExpense = onEditExpense,
        // ::confirmSuggestion: ViewModel'deki fonksiyonu çağırmadan "kendisi" olarak verir; ekran basılınca çağırır.
        onConfirmSuggestion = askViewModel::confirmSuggestion,
        onUndoSuggestion = askViewModel::undoSuggestion,
        // Düzenle: önce ViewModel kartı devreder (HandedOff) ve taslağı verir; taslak varsa form açılır.
        // ?.let: null ise (kart zaten kaydedilmiş/devredilmiş) hiçbir şey yapma.
        onEditSuggestion = { id -> askViewModel.editSuggestion(id)?.let(onEditDraft) },
        modifier = Modifier.fillMaxSize(),
    )
}
