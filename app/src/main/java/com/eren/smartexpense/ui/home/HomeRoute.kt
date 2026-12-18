/*
 * HomeRoute.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "home" (Ana sayfa) sekmesinin giriş noktası (route composable). MainActivity sadece bunu çağırır ve
 *   ekrandan çıkan istekleri (callback) alır: Analiz'e git, Harcamalar'a git, ayarları aç, harcamayı düzenle,
 *   fiş tara, elle ekle, bekleyen fişi oku, "Nasıl çalışır?".
 *   HomeViewModel'i bulur, uiState'ini dinler ve HomeScreen'e verir; bütçe kaydetme ve göz düğmesi isteklerini
 *   ViewModel'e iletir; ekran öne gelince (ON_RESUME) bugünün tarihini yeniletir. Gezinme isteklerini ise olduğu gibi MainActivity'ye yollar.
 *
 * Ne işe yarar:
 *   Route / Screen ayrımı: Route, ViewModel'i bulan ve veriyi toplayan "bağlantı" katmanı; Screen (HomeScreen)
 *   sadece kendisine verileni çizen katman. MainActivity ViewModel'i bilmek zorunda kalmaz, ekran testleri de
 *   ViewModel olmadan sahte veriyle Screen'i çizebilir.
 *   Fonksiyonun imzası (adı ve parametreleri) MainActivity ile sözleşmedir; değişmemeli.
 *
 * Kullandığı dosyalar:
 *   - ui/home/HomeViewModel.kt -> viewModel(factory = HomeViewModel.Factory): uiState, setBudget, toggleAmountsHidden
 *   - ui/home/HomeScreen.kt    -> asıl ekran
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt -> NavHost'taki "home" adresinde HomeRoute'u çizer, callback'leri gezinmeye bağlar
 */
package com.eren.smartexpense.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eren.smartexpense.ui.payments.PaymentsViewModel
import com.eren.smartexpense.ui.payments.rememberPaymentActions
import com.eren.smartexpense.ui.subscriptions.rememberAskNotificationPermissionOnce

// Parametreler (hepsi "olunca MainActivity'ye haber ver" callback'leri):
//   onOpenAnalysis      -> "Analiz ›"           onOpenExpenses -> "Tümü ›"
//   onOpenMenu      -> ☰ (sağdan açılan menü)  onEditExpense  -> son harcamaya dokunuldu (id'si ile)
//   onScanReceipt       -> "İlk fişini tara" (boş durum)   onAddManually -> "Elle ekle"
//   onReadPendingReceipt -> "Okunmayı bekleyen fiş · Şimdi oku"
//   onHowItWorks        -> boş durumdaki "Nasıl çalışır?" bağlantısı (MainActivity kamera tanıtımını açar)
@Composable
fun HomeRoute(
    onOpenAnalysis: () -> Unit,
    onOpenExpenses: () -> Unit,
    onOpenMenu: () -> Unit,
    onEditExpense: (Long) -> Unit,
    onScanReceipt: () -> Unit,
    onAddManually: () -> Unit,
    onReadPendingReceipt: () -> Unit,
    onHowItWorks: () -> Unit,
    // Boş durumun (ekran 7) görünüp görünmediğini dışarıya bildirir. Eskiden yüzen "Fiş tara" butonunu gizlemek
    // için kullanılıyordu; o buton alt çubuğun ortasına taşındı, şu an bu bilgiyi kullanan yok (varsayılan: hiçbir şey yapma).
    onEmptyStateChange: (Boolean) -> Unit = {},
    // "Abonelikler > Tümü ›": Harcamalar sekmesini Abonelikler görünümüyle açar.
    onOpenSubscriptions: () -> Unit = {},
    // "Borçlarım > Tümü ›" ve "Borç ekle": Borçlarım sayfasını açar.
    onOpenDebts: () -> Unit = {},
    // "Gelir – Gider" kutusu ve içindeki "Gelir ekle": Gelirlerim sayfasını açar.
    onOpenIncome: () -> Unit = {},
    // Bütçe kutusu: Bütçe sayfasını (toplam + kategori sınırları) açar.
    onOpenBudget: () -> Unit = {},
    // Ödeme kartındaki "Bu ayın ödemeleri ›".
    onOpenPayments: () -> Unit = {},
) {
    // viewModel(factory = ...): ViewModel yoksa Factory'nin tarifiyle kurar, varsa (yan çevirme) eskisini verir.
    val homeViewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory)
    // collectAsStateWithLifecycle: StateFlow'u Compose durumuna çevirir; ekran görünmezken dinlemeyi bırakır.
    // Ödeme cevapları "Bu ayın ödemeleri" sayfasıyla aynı ViewModel sınıfından geçer (Ödedim, GERİ AL ...).
    val paymentsViewModel: PaymentsViewModel = viewModel(factory = PaymentsViewModel.Factory)
    val paymentActions = rememberPaymentActions(paymentsViewModel)
    val uiState by homeViewModel.uiState.collectAsStateWithLifecycle()

    // LifecycleEventEffect: ekran her öne geldiğinde (ON_RESUME) bloğu çalıştırır. Telefon gece yarısını
    // geçip uygulama arka plandan dönünce ay ve "Bugün/Dün" yazıları yenilensin diye bugünü yeniden okutuyoruz.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { homeViewModel.refreshToday() }

    // Boş durum: yükleme bitti ve bu ay hiç harcama yok (HomeScreen'deki koşulun aynısı).
    val showsEmptyState = !uiState.isLoading && !uiState.hasExpensesThisMonth
    // LaunchedEffect(anahtar): anahtar değişince bloğu yeniden çalıştırır; böylece sadece durum değişince haber veririz.
    LaunchedEffect(showsEmptyState) { onEmptyStateChange(showsEmptyState) }

    // İlk abonelik kaydedilince bildirim izni bir kez sorulur (NotificationPermission.kt).
    val askNotificationPermission = rememberAskNotificationPermissionOnce()

    HomeScreen(
        uiState = uiState,
        onOpenAnalysis = onOpenAnalysis,
        onOpenExpenses = onOpenExpenses,
        onOpenMenu = onOpenMenu,
        onEditExpense = onEditExpense,
        onScanReceipt = onScanReceipt,
        onAddManually = onAddManually,
        onReadPendingReceipt = onReadPendingReceipt,
        onHowItWorks = onHowItWorks,
        onToggleAmountsHidden = homeViewModel::toggleAmountsHidden,
        onSaveBudget = homeViewModel::setBudget,
        onOpenSubscriptions = onOpenSubscriptions,
        onOpenDebts = onOpenDebts,
        onOpenIncome = onOpenIncome,
        onOpenBudget = onOpenBudget,
        onOpenPayments = onOpenPayments,
        onPayPayment = paymentActions.pay,
        onSkipPayment = paymentActions.skip,
        onSnoozePayments = paymentsViewModel::snooze,
        onToggleTopRow = homeViewModel::toggleTopRow,
        onToggleBottomRow = homeViewModel::toggleBottomRow,
        onConfirmIncome = { p, amount -> homeViewModel.confirmIncome(p.recurring.id, p.month, amount) },
        onSnoozeIncome = { p -> homeViewModel.snoozeIncome(p.recurring.id) },
        onAddIncomeExtra = { p, name, kurus -> homeViewModel.addIncomeExtra(p.recurring.id, name, kurus, p.payday) },
        onSaveSubscription = { subscription ->
            val wasEmpty = uiState.subscriptions.isEmpty()
            homeViewModel.addSubscription(subscription)
            if (wasEmpty) askNotificationPermission()
        },
    )
}
