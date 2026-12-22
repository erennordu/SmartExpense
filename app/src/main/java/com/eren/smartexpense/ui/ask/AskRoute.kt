/*
 * AskRoute.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "ask" (Asistan) sekmesinin giriş noktası. ViewModel'i ister, durumunu (AskUiState) izler ve
 *   HCI Asistan ekranını (AskScreen) çizer; ekrandan gelen "bu soru soruldu" haberini ViewModel'in
 *   ask fonksiyonuna iletir. Taksit ya da abonelik kartında "Düzenle"ye basılınca Borçlarım ve Abonelikler
 *   sayfalarının kendi penceresini kartın bilgileriyle dolu açar.
 *
 * Ne işe yarar:
 *   MainActivity ViewModel'i bilmesin, sadece AskRoute() desin diye (Route / Screen ayrımı, bkz. HomeRoute).
 *   Sohbet, uygulama penceresine bağlı ViewModel'de durur: telefon döndürülünce, geri tuşunda ve sekme değişince kaybolmaz. Bu ekran artık bir alt sekme olduğundan
 *   geri oku yoktur; sistemin geri tuşu NavHost tarafından zaten ele alınır.
 *
 * Kullandığı dosyalar:
 *   - onEditExpense (parametre) -> MainActivity verir; "şu harcamayı düzenle" haberi (id ile)
 *   - ui/ask/AskViewModel.kt -> viewModel(factory = AskViewModel.Factory): sohbet durumu, ask(soru), kart düğmeleri;
 *                               pendingPayment (karttaki ödeme) ve saveEditedPayment (düzeltilmiş halini kaydet)
 *   - ui/ask/AskScreen.kt    -> asıl ekran (balonlar, öneri çipleri, yazı kutusu)
 *   - ui/debts/DebtEditorDialog.kt -> taksitli alışveriş kartının düzenleme penceresi
 *   - ui/subscriptions/SubscriptionEditorDialog.kt -> abonelik kartının düzenleme penceresi
 *   - ui/subscriptions/NotificationPermission.kt -> abonelik kaydedilince bildirim iznini bir kez sorar
 *   - lifecycle-runtime-compose -> collectAsStateWithLifecycle
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt -> NavHost'taki "ask" adresinde çizer; onEditExpense'i düzenleme formuna gitmeye bağlar
 */
package com.eren.smartexpense.ui.ask

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eren.smartexpense.data.ask.ExpenseDraft
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.ui.debts.DebtEditorDialog
import com.eren.smartexpense.ui.subscriptions.SubscriptionEditorDialog
import com.eren.smartexpense.ui.subscriptions.rememberAskNotificationPermissionOnce

@Composable
fun AskRoute(
    // Cevabın dayandığı bir harcamaya (alt sayfadaki satır) dokunulunca MainActivity düzenleme formunu açar.
    // AskScreen'e olduğu gibi iletilir.
    onEditExpense: (Long) -> Unit,
    // Öneri kartında "Düzenle"ye basılınca: MainActivity harcama formunu bu taslakla dolu açar.
    onEditDraft: (ExpenseDraft) -> Unit = {},
) {
    // viewModelStoreOwner: ViewModel'in "sahibi"; sahibi kapanınca ViewModel de silinir. Yazmasaydık sahibi bu sekme
    // olurdu ve geri tuşuyla sekmeden çıkınca sohbet kaybolurdu. Sahibi uygulama penceresi (Activity) yapıyoruz.
    val activity = LocalActivity.current as ComponentActivity
    val askViewModel: AskViewModel = viewModel(viewModelStoreOwner = activity, factory = AskViewModel.Factory)
    // collectAsStateWithLifecycle: StateFlow'u Compose durumuna çevirir; ekran görünmezken dinlemeyi bırakır.
    val askState by askViewModel.uiState.collectAsStateWithLifecycle()
    // Penceresi açık olan taksit/abonelik kartının numarası; null = pencere kapalı.
    // rememberSaveable: telefon döndürülünce de hatırlanır, pencere açık kalır.
    var editingPaymentId by rememberSaveable { mutableStateOf<Long?>(null) }
    val askNotificationPermission = rememberAskNotificationPermissionOnce()
    AskScreen(
        uiState = askState,
        onAsk = askViewModel::ask,
        onEditExpense = onEditExpense,
        onConfirmSuggestion = { id ->
            // Abonelik hatırlatmaları bildirimle gelir: Abonelikler sayfasındaki gibi izin bir kez sorulur.
            if (askViewModel.pendingPayment(id)?.kind == PaymentKind.SUBSCRIPTION) askNotificationPermission()
            askViewModel.confirmSuggestion(id)
        },
        // ::undoSuggestion: ViewModel'deki fonksiyonu çağırmadan "kendisi" olarak verir; ekran basılınca çağırır.
        onUndoSuggestion = askViewModel::undoSuggestion,
        onClear = askViewModel::clearChat,
        onSavedAnimationShown = askViewModel::savedAnimationShown,
        onEditSuggestion = { id ->
            if (askViewModel.pendingPayment(id) != null) {
                // Taksit/abonelik: pencere bu ekranın üstünde açılır; kart kaydedilene kadar Pending kalır.
                editingPaymentId = id
            } else {
                // Harcama: önce ViewModel kartı devreder (HandedOff) ve taslağı verir; taslak varsa form açılır.
                // ?.let: null ise (kart zaten kaydedilmiş/devredilmiş) hiçbir şey yapma.
                askViewModel.editSuggestion(id)?.let(onEditDraft)
            }
        },
        modifier = Modifier.fillMaxSize(),
    )

    // Kart artık Pending değilse pendingPayment null verir ve pencere çizilmez.
    editingPaymentId?.let { id ->
        askViewModel.pendingPayment(id)?.let { payment ->
            PaymentEditor(
                payment = payment,
                onSave = { edited ->
                    editingPaymentId = null
                    if (edited.kind == PaymentKind.SUBSCRIPTION) askNotificationPermission()
                    askViewModel.saveEditedPayment(id, edited)
                },
                // Vazgeçince yalnızca pencere kapanır; karttaki Kaydet / Düzenle durur.
                onDismiss = { editingPaymentId = null },
            )
        }
    }
}

// Karttaki ödemenin türüne uygun pencere. initial = null: yeni kayıt; prefill: alanlar karttaki bilgilerle dolu.
// onDelete boş: yeni kayıtta "Sil" düğmesi hiç çıkmaz.
@Composable
private fun PaymentEditor(payment: Subscription, onSave: (Subscription) -> Unit, onDismiss: () -> Unit) {
    if (payment.kind == PaymentKind.SUBSCRIPTION) {
        SubscriptionEditorDialog(initial = null, onSave = onSave, onDelete = {}, onDismiss = onDismiss, prefill = payment)
    } else {
        DebtEditorDialog(
            kind = payment.kind,
            initial = null,
            onSave = onSave,
            onDelete = {},
            onDismiss = onDismiss,
            prefill = payment,
        )
    }
}
