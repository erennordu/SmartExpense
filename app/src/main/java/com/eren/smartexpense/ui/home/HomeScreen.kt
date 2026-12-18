/*
 * HomeScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   HCI tasarımının ana sayfasını (ekran 1) ve bu ay hiç harcama yokken boş durumunu (ekran 7) çizer:
 *     - üst satır: ay çipi, göz düğmesi (tutarları gizle), ☰ menü (sağdan açılan menü)
 *     - iki satır: "Para durumu" (Gelir – Gider + Bütçe) ve "Düzenli ödemeler" (Borçlarım + Abonelikler);
 *       her satırın sağında TEK ▾/▴ oku; satır açılıp kapanır, durum ayarlarda hatırlanır (büyük yazı tipinde tek sütun)
 *     - "En çok değişenler": geçen aya göre en çok değişen en fazla 3 kategori (geçen ay harcama yoksa gizli)
 *     - "Son harcamalar": en yeni 3 harcama
 *     - bekleyen fiş varsa küçük bir kart
 *   Bütçe kutusuna dokunulunca Bütçe sayfası (ui/budget) açılır; Gelir – Gider kutusu Gelirlerim'i açar.
 *
 * Ne işe yarar:
 *   Kullanıcının uygulamayı açınca gördüğü ilk ekran: "Bu ay ne durumdayım?" sorusuna 3 saniyede cevap.
 *   Sadece çizer: hesap yapmaz, kaydetmez, gezinmez. Sayılar HomeUiState'te hazır gelir
 *   (HomeViewModel hazırlar), "şu oldu" haberleri callback'lerle HomeRoute'a gider.
 *   Bu "stateless" (durumsuz) yapı sayesinde ekran sahte veriyle test edilebilir (HomeScreenTest).
 *
 * İçindeki parçalar:
 *   - HomeScreen          -> sayfanın tamamı (dışarıdan çağrılan bu)
 *   - HomeTopRow          -> ay çipi + göz + ☰ menü
 *   - HomeGrid            -> iki satırı (her biri iki kutu; ok sağ kutunun köşesinde) dizer, büyük yazıda kutular alt alta; kutular HomeIncomeCard.kt,
 *                            HomeBudgetCard.kt, HomeDebtsCard.kt, HomeSubscriptionsCard.kt dosyalarında
 *   - BudgetDialog        -> bütçeyi yazma / kaldırma penceresi
 *   - SectionHeader       -> "En çok değişenler  Analiz ›" gibi başlık satırı
 *   - TopChangeRow        -> en çok değişen listesindeki bir satır
 *   - RecentExpenseRow    -> son harcamalar listesindeki bir satır (dokununca düzenleme)
 *   - PendingReceiptCard  -> "Okunmayı bekleyen 1 fiş · Şimdi oku"
 *   - HomeScreenPreview / HomeScreenEmptyPreview -> Android Studio önizlemeleri
 *
 * Kullandığı dosyalar:
 *   - ui/home/HomeUiState.kt         -> ekrana gelen paket, budgetProgress / BudgetProgress
 *   - ui/components/AmountText.kt    -> AmountText, maskedAmount (göz düğmesi bütün tutarları gizler);
 *                                      hiddenAmountDescription + spokenAs (gizliyken bütçe cümlelerinin ekran okuyucu metni)
 *   - ui/components/FabSpacing.kt    -> FabContentBottomPadding (içeriğin altı "Fiş tara" butonunun altında kalmasın)
 *   - ui/components/ChangeChip.kt    -> ▲/▼ çipi
 *   - ui/components/CategoryVisuals.kt -> CategoryIcon (kategori emojisi)
 *   - ui/states/StateViews.kt        -> EmptyStateView (boş durum)
 *   - ui/summary/MonthlySummary.kt   -> changePercent (kategori çipindeki yüzde)
 *   - ui/util/Formatters.kt          -> formatMonthYear, formatDayMonth, parseAmountToKurus, formatAmountForInput
 *   - ui/theme/Theme.kt              -> MaterialTheme.extraColors (artış kırmızısı), SmartExpenseTheme (önizleme)
 *   - res/values/strings_home.xml    -> ekrandaki metinler (R.string.home_...)
 *
 * Animasyonlar (küçük, "canlı" hissi verir):
 *   - Gelir – Gider kutusundaki "Giden" 0'dan sayarak çıkar (HomeIncomeCard.kt); bütçe çubuğu 0'dan dolar
 *     (HomeBudgetCard.kt).
 *   Kullanıcı sistem ayarlarından "animasyonları kaldır" derse Compose bu süreleri otomatik sıfırlar; ek kod gerekmez.
 *
 * Bu dosyayı kullanan:
 *   - ui/home/HomeRoute.kt -> HomeScreen'i çizer, callback'leri MainActivity'ye ve HomeViewModel'e bağlar
 *   - androidTest/.../ui/home/HomeScreenTest.kt -> sahte HomeUiState ile ekranı dener
 */
package com.eren.smartexpense.ui.home

// Compose'un hazır parçaları: yerleşim (Column, Row, Box), Material bileşenleri ve ölçüler.
import androidx.compose.foundation.layout.size
import com.eren.smartexpense.ui.components.AppIcons
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
// Bizim dosyalarımız
import com.eren.smartexpense.R
import com.eren.smartexpense.data.income.PendingIncome
import com.eren.smartexpense.data.income.suggestedBudgetInKurus
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.subscriptions.PendingPayment
import com.eren.smartexpense.ui.subscriptions.SubscriptionEditorDialog
import com.eren.smartexpense.ui.components.AmountText
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.components.CategoryIcon
import com.eren.smartexpense.ui.components.ChangeChip
import com.eren.smartexpense.ui.components.FabContentBottomPadding
import com.eren.smartexpense.ui.components.hiddenAmountDescription
import com.eren.smartexpense.ui.components.maskedAmount
import com.eren.smartexpense.ui.components.spokenAs
import com.eren.smartexpense.ui.states.EmptyStateView
import com.eren.smartexpense.ui.summary.CategoryTotal
import com.eren.smartexpense.ui.summary.changePercent
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.theme.extraColors
import com.eren.smartexpense.ui.util.formatAmount
import com.eren.smartexpense.ui.util.formatAmountForInput
import com.eren.smartexpense.ui.util.formatDayMonth
import com.eren.smartexpense.ui.util.formatMonthYear
import com.eren.smartexpense.ui.util.isAmountIncomplete
import com.eren.smartexpense.ui.util.parseAmountToKurus
import java.time.LocalDate
import java.time.YearMonth

/**
 * Ana sayfa. @Composable: ekrana bir parça çizen fonksiyon; veri değişince Compose onu yeniden çalıştırır.
 *
 * Callback'ler (hepsi "olunca haber ver"; ekran sonrasını bilmez):
 *   onOpenAnalysis "Analiz ›", onOpenExpenses "Tümü ›", onOpenMenu ☰ menü, onEditExpense son harcamaya dokunma
 *   (id ile), onScanReceipt / onAddManually boş durumdaki iki buton, onReadPendingReceipt "Şimdi oku",
 *   onHowItWorks boş durumdaki "Nasıl çalışır?" bağlantısı,
 *   onToggleAmountsHidden göz düğmesi, onSaveBudget bütçe penceresinde Kaydet (null = bütçeyi kaldır).
 */
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onOpenAnalysis: () -> Unit,
    onOpenExpenses: () -> Unit,
    onOpenMenu: () -> Unit,
    onEditExpense: (Long) -> Unit,
    onScanReceipt: () -> Unit,
    onAddManually: () -> Unit,
    onReadPendingReceipt: () -> Unit,
    onHowItWorks: () -> Unit,
    onToggleAmountsHidden: () -> Unit,
    onSaveBudget: (Long?) -> Unit,
    modifier: Modifier = Modifier,
    // Abonelikler kartı: "Tümü ›" (Harcamalar > Abonelikler görünümü) ve kart içindeki editörde Kaydet.
    onOpenSubscriptions: () -> Unit = {},
    // Borçlarım kartı: "Tümü ›" ve "Borç ekle" -> Borçlarım sayfası.
    onOpenDebts: () -> Unit = {},
    onSaveSubscription: (Subscription) -> Unit = {},
    // Gelir – Gider kutusu: dokununca Gelirlerim sayfası.
    onOpenIncome: () -> Unit = {},
    // Bütçe kutusu: dokununca Bütçe sayfası.
    onOpenBudget: () -> Unit = {},
    // Satır başlıklarındaki ok düğmeleri: durumu tersine çevir (HomeViewModel -> ayarlar, atomik).
    onToggleTopRow: () -> Unit = {},
    onToggleBottomRow: () -> Unit = {},
    // "Maaşın yattı mı?" kartı: Evet, yattı (tutar null) / Farklı tutar (yazılan tutar), Henüz değil, ek ödeme (ad, tutar).
    onConfirmIncome: (PendingIncome, Long?) -> Unit = { _, _ -> },
    onSnoozeIncome: (PendingIncome) -> Unit = {},
    onAddIncomeExtra: (PendingIncome, String, Long) -> Unit = { _, _, _ -> },
    // "Kira ödendi mi?" kartı: Ödedim (tutar null = kayıtlı tutar), Bu ay ödeme yok, Henüz değil, sayfayı aç.
    onPayPayment: (PendingPayment, Long?) -> Unit = { _, _ -> },
    onSkipPayment: (PendingPayment) -> Unit = {},
    onSnoozePayments: (List<PendingPayment>) -> Unit = {},
    onOpenPayments: () -> Unit = {},
) {
    // Ana sayfadaki "Abonelik ekle" penceresi açık mı? (Kartın kendisi durumsuz; pencereyi ekran tutar.)
    var showSubscriptionDialog by rememberSaveable { mutableStateOf(false) }
    // Göz düğmesi boş durumda da görünür: tutarları gizlemiş biri yeni, boş bir ayda gizlemeyi kaldırabilsin.
    val showEye = !uiState.isLoading

    Column(modifier = modifier.fillMaxSize()) {
        HomeTopRow(
            month = uiState.month,
            showEye = showEye,
            amountsHidden = uiState.amountsHidden,
            onToggleAmountsHidden = onToggleAmountsHidden,
            onOpenMenu = onOpenMenu,
        )

        // Yükleniyorsa sadece üst satır görünür. Veritabanı cevap verene kadar liste bir an boş gelir;
        // o anda boş durumu çizersek harcaması olan kullanıcı da yazının yanıp söndüğünü görürdü.
        if (uiState.isLoading) return@Column

        if (uiState.hasPendingReceipt) {
            PendingReceiptCard(onReadPendingReceipt = onReadPendingReceipt)
        }

        // Boş durumda da görünür: maaşı olup henüz harcaması olmayan biri de "yattı mı?" sorusunu görsün.
        if (!uiState.hasExpensesThisMonth) {
            IncomeConfirmSection(uiState, onConfirmIncome, onSnoozeIncome, onAddIncomeExtra, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            HomePaymentsSection(uiState.pendingPayments, uiState.month, onPayPayment, onSkipPayment, onSnoozePayments, onOpenPayments, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }

        if (!uiState.hasExpensesThisMonth) {
            // Boş durum (ekran 7): tek birincil eylem "İlk fişini tara", ikincil "Elle ekle".
            // weight(1f): üst satırdan ve karttan kalan bütün yüksekliği kaplar, içerik ortada durur.
            EmptyStateView(
                icon = AppIcons.Receipt,
                title = stringResource(R.string.home_empty_title),
                message = stringResource(R.string.home_empty_message),
                primaryLabel = stringResource(R.string.home_empty_scan),
                primaryIcon = AppIcons.Camera,
                secondaryIcon = AppIcons.Pencil,
                onPrimary = onScanReceipt,
                secondaryLabel = stringResource(R.string.home_empty_manual),
                onSecondary = onAddManually,
                footer = stringResource(R.string.home_empty_footer),
                // "Nasıl çalışır?": footer'ın altındaki bağlantı; kamera tanıtım ekranını yeniden açar (HomeRoute -> MainActivity).
                footerLinkLabel = stringResource(R.string.home_empty_how_it_works),
                onFooterLink = onHowItWorks,
                topAligned = true, // tasarım 7: içerik ay çipinin altından başlar, ortalanmaz
                modifier = Modifier.weight(1f),
            )
            return@Column
        }

        // verticalScroll: içerik ekrana sığmazsa (küçük telefon, büyük yazı boyutu) kaydırılabilir olsun.
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = FabContentBottomPadding),
            // Altta ortak FAB boşluğu (FabSpacing.kt): sağ alttaki "Fiş tara" butonu içeriğin üstünde yüzer;
            // boşluk olmasaydı en alttaki satır butonun altında kalırdı.
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // En üstte: günü gelmiş, cevaplanmamış gelirler için "Maaşın yattı mı?" kartları (yoksa yer kaplamaz).
            IncomeConfirmSection(uiState, onConfirmIncome, onSnoozeIncome, onAddIncomeExtra)
            // Günü gelmiş, "Bana sor" işaretli ödemeler (yoksa yer kaplamaz).
            HomePaymentsSection(uiState.pendingPayments, uiState.month, onPayPayment, onSkipPayment, onSnoozePayments, onOpenPayments)

            // İki satır: üstte Gelir – Gider + Bütçe, altta Borçlarım + Abonelikler (HomeGrid aşağıda).
            HomeGrid(
                topExpanded = uiState.topRowExpanded,
                bottomExpanded = uiState.bottomRowExpanded,
                onToggleTop = onToggleTopRow,
                onToggleBottom = onToggleBottomRow,
                first = { m ->
                    HomeIncomeCard(uiState = uiState, onOpenIncome = onOpenIncome, modifier = m, expanded = uiState.topRowExpanded)
                },
                second = { m, toggle ->
                    HomeBudgetCard(
                        uiState = uiState,
                        onSaveBudget = onSaveBudget,
                        onOpenBudget = onOpenBudget,
                        modifier = m,
                        expanded = uiState.topRowExpanded,
                        toggle = toggle,
                    )
                },
                third = { m ->
                    HomeDebtsCard(
                        debts = uiState.debts,
                        today = uiState.today,
                        amountsHidden = uiState.amountsHidden,
                        onOpenDebts = onOpenDebts,
                        modifier = m,
                        expanded = uiState.bottomRowExpanded,
                    )
                },
                fourth = { m, toggle ->
                    HomeSubscriptionsCard(
                        subscriptions = uiState.subscriptions,
                        today = uiState.today,
                        onSeeAll = onOpenSubscriptions,
                        onAdd = { showSubscriptionDialog = true },
                        modifier = m,
                        expanded = uiState.bottomRowExpanded,
                        toggle = toggle,
                    )
                },
            )

            // Geçen ay harcama yoksa yüzdeler anlamsız: bölüm hiç çizilmez (shouldShowTopChanges).
            if (shouldShowTopChanges(uiState.topChanges, uiState.previousTotalInKurus)) {
                SectionHeader(
                    title = stringResource(R.string.home_section_top_changes),
                    linkText = stringResource(R.string.home_link_analysis),
                    onLinkClick = onOpenAnalysis,
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                        uiState.topChanges.forEach { total -> TopChangeRow(total) }
                    }
                }
            }

            // Bugüne kadarki en yeni en fazla 3 harcama (liste boşsa bu bölüm yok). Satıra dokunmak düzenlemeyi açar.
            if (uiState.recentExpenses.isNotEmpty()) {
                SectionHeader(
                    title = stringResource(R.string.home_section_recent),
                    linkText = stringResource(R.string.home_link_all),
                    onLinkClick = onOpenExpenses,
                )
                uiState.recentExpenses.forEach { expense ->
                    RecentExpenseRow(
                        expense = expense,
                        today = uiState.today,
                        onClick = { onEditExpense(expense.id) },
                    )
                }
            }
        }
    }

    if (showSubscriptionDialog) {
        SubscriptionEditorDialog(
            initial = null,
            onSave = {
                showSubscriptionDialog = false
                onSaveSubscription(it)
            },
            onDelete = { showSubscriptionDialog = false },
            onDismiss = { showSubscriptionDialog = false },
        )
    }
}

// Onay kartlarını HomeUiState'ten besler; kartın kendisi HomeIncomeConfirmCard.kt'de.
@Composable
private fun IncomeConfirmSection(
    uiState: HomeUiState,
    onConfirm: (PendingIncome, Long?) -> Unit,
    onSnooze: (PendingIncome) -> Unit,
    onAddExtra: (PendingIncome, String, Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    HomeIncomeConfirmSection(
        pending = uiState.pendingIncomes,
        thisMonth = uiState.month,
        amountsHidden = uiState.amountsHidden,
        onConfirm = onConfirm,
        onSnooze = onSnooze,
        onAddExtra = onAddExtra,
        modifier = modifier,
    )
}

// İki satırlı düzen. Her satır iki kutudur (başlık satırı YOK); satırı açıp kapatan ▾ oku sağ kutunun sağ üst köşesindedir.
// Kutular Row(height(IntrinsicSize.Min)) içinde weight(1f).fillMaxHeight() ile eşit genişlik ve yükseklik alır; aralar 8 dp.
// Büyük yazı tipinde (sistem yazı ölçeği >= 1.3) yan yana kutular sığmaz: her satırın kutuları alt alta dizilir,
// ok yine ikinci kutuda (Bütçe / Abonelikler) kalır.
// first..fourth: kutuyu çizen fonksiyonlar; aldıkları Modifier boyutu söyler (yan yanayken weight, alt altayken tam genişlik).
// second ve fourth ayrıca ok düğmesini (toggle) alır ve kutunun köşesine koyar.
@Composable
private fun HomeGrid(
    topExpanded: Boolean,
    bottomExpanded: Boolean,
    onToggleTop: () -> Unit,
    onToggleBottom: () -> Unit,
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier, @Composable () -> Unit) -> Unit,
    third: @Composable (Modifier) -> Unit,
    fourth: @Composable (Modifier, @Composable () -> Unit) -> Unit,
) {
    val singleColumn = LocalDensity.current.fontScale >= 1.3f
    val topToggle: @Composable () -> Unit = {
        HomeRowToggle(
            expanded = topExpanded,
            onToggle = onToggleTop,
            tag = "home_top_row_toggle",
            description = stringResource(R.string.home_row_top_toggle_description),
        )
    }
    val bottomToggle: @Composable () -> Unit = {
        HomeRowToggle(
            expanded = bottomExpanded,
            onToggle = onToggleBottom,
            tag = "home_bottom_row_toggle",
            description = stringResource(R.string.home_row_bottom_toggle_description),
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            Triple(first, second, topToggle),
            Triple(third, fourth, bottomToggle),
        ).forEach { (left, right, toggle) ->
            if (singleColumn) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    left(Modifier.fillMaxWidth())
                    right(Modifier.fillMaxWidth(), toggle)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    left(Modifier.weight(1f).fillMaxHeight())
                    right(Modifier.weight(1f).fillMaxHeight(), toggle)
                }
            }
        }
    }
}

// Üst satır: solda ay çipi, sağda göz ve ☰ menü. Ay çipi şimdilik sadece gösterir (dokununca bir şey olmaz).
@Composable
private fun HomeTopRow(
    month: YearMonth,
    showEye: Boolean,
    amountsHidden: Boolean,
    onToggleAmountsHidden: () -> Unit,
    onOpenMenu: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Mockup'taki .chip: 36dp yüksek, 10dp köşe, 1dp çerçeve, 13sp kalın yazı.
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.height(36.dp),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                Text(
                    text = formatMonthYear(month),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface, // tasarımda ay yazısı parlak (onSurface), sönük değil
                )
            }
        }
        // Spacer(weight(1f)): kalan boşluğu doldurur, sonraki iki düğmeyi sağa iter.
        Spacer(modifier = Modifier.weight(1f))
        if (showEye) {
            // clearAndSetSemantics: içerideki emojinin adını (TalkBack "göz" derdi) siler, yerine bizim
            // açıklamamızı koyar. Gizliyse düğmenin işi "göster", görünürken "gizle". stateDescription:
            // durumu ayrıca söyler ("Tutarlar gizli" / "Tutarlar görünür"); role: bu bir düğme.
            val eyeDescription = stringResource(
                if (amountsHidden) R.string.home_show_amounts_description else R.string.home_hide_amounts_description,
            )
            val eyeState = stringResource(
                if (amountsHidden) R.string.home_amounts_state_hidden else R.string.home_amounts_state_visible,
            )
            IconButton(
                onClick = onToggleAmountsHidden,
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = eyeDescription
                    stateDescription = eyeState
                    role = Role.Button
                },
            ) {
                Icon(if (amountsHidden) AppIcons.EyeOff else AppIcons.Eye, contentDescription = null)
            }
        }
        val menuDescription = stringResource(R.string.menu_description)
        // IconButton: en az 48dp dokunma alanı olan buton.
        IconButton(
            onClick = onOpenMenu,
            modifier = Modifier.clearAndSetSemantics {
                contentDescription = menuDescription
                role = Role.Button
            },
        ) {
            // ☰ (üç çizgi): menü simgesi. Dokununca sağdan menü kayarak açılır (MainActivity'deki çekmece).
            Icon(imageVector = Icons.Filled.Menu, contentDescription = null)
        }
    }
}

// internal: Ayarlar sayfası da aynı pencereyi kullanır (aynı modül içinden erişilebilir).
// Bütçe penceresi: tutar kutusu, Kaydet, Vazgeç ve (bütçe varsa) "Bütçeyi kaldır".
// monthlyIncomeInKurus: aylık gelir (data/income/IncomeMath.kt -> monthlyIncomeForBudget). Doluysa pencere
// "Aylık gelirin", "%80'i" çipi ve gerekirse "gelirinden fazla" uyarısını da gösterir; null ise eskisi gibidir.
@Composable
internal fun BudgetDialog(
    initialText: String,
    hasBudget: Boolean,
    onSave: (Long?) -> Unit,
    onDismiss: () -> Unit,
    monthlyIncomeInKurus: Long? = null,
) {
    // Kutudaki yazı sadece bu pencereyi ilgilendiren geçici durum; rememberSaveable ile yan çevirmede kalır.
    var text by rememberSaveable { mutableStateOf(initialText) }
    // parseAmountToKurus: "18.000" -> 1800000 kuruş; geçerli tutar değilse null.
    val parsed = parseAmountToKurus(text)
    // Hata: bir şey yazılmış, geçerli değil ve yazmaya devam ediliyor da değil ("50," henüz hata sayılmaz).
    val showError = text.isNotBlank() && parsed == null && !isAmountIncomplete(text)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.home_budget_dialog_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.home_budget_dialog_label)) },
                    singleLine = true,
                    isError = showError,
                    supportingText = if (showError) {
                        { Text(stringResource(R.string.home_budget_dialog_error)) }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                // Gelir bilinmiyorsa (null) bu blok hiç çizilmez: pencere eskisiyle aynı kalır.
                if (monthlyIncomeInKurus != null) {
                    Text(
                        text = stringResource(R.string.home_budget_dialog_income, formatAmount(monthlyIncomeInKurus)),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    val suggested = suggestedBudgetInKurus(monthlyIncomeInKurus)
                    // AssistChip: Material 3'ün küçük, dokunulabilir hap biçimli düğmesi. Dokununca kutuya
                    // önerilen tutar yazılır (formatAmountForInput: 2_800_000 -> "28000").
                    AssistChip(
                        onClick = { text = formatAmountForInput(suggested) },
                        label = { Text(stringResource(R.string.home_budget_dialog_suggest, formatAmount(suggested))) },
                    )
                    // Uyarı sadece bilgi verir; Kaydet yine basılabilir.
                    if (parsed != null && parsed > monthlyIncomeInKurus) {
                        Text(
                            text = stringResource(R.string.home_budget_dialog_over_income),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.extraColors.up,
                        )
                    }
                }
            }
        },
        confirmButton = {
            // enabled = parsed != null: geçerli tutar yokken Kaydet basılamaz.
            TextButton(onClick = { onSave(parsed) }, enabled = parsed != null) {
                Text(stringResource(R.string.home_budget_dialog_save))
            }
        },
        dismissButton = {
            Row {
                if (hasBudget) {
                    // null = bütçeyi kaldır.
                    TextButton(onClick = { onSave(null) }) {
                        Text(stringResource(R.string.home_budget_dialog_remove))
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.home_budget_dialog_cancel))
                }
            }
        },
    )
}

// Bölüm başlığı: solda kalın başlık, sağda bağlantı. TextButton en az 48dp dokunma alanı verir.
@Composable
private fun SectionHeader(title: String, linkText: String, onLinkClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onLinkClick) {
            Text(linkText, fontWeight = FontWeight.SemiBold)
        }
    }
}

// "En çok değişenler" satırı: kategori simgesi, ad ve bu ayın tutarı, sağda ▲/▼ çipi.
@Composable
private fun TopChangeRow(total: CategoryTotal) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CategoryIcon(category = total.category, size = 40.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(total.category.labelRes),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            AmountText(
                amountInKurus = total.amountInKurus,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.extraColors.text2,
            )
        }
        ChangeChip(
            differenceInKurus = total.differenceInKurus,
            percent = changePercent(total.amountInKurus, total.previousAmountInKurus),
        )
    }
}

// Son harcamalar satırı: simge, mağaza, "Kategori · Bugün" ve sağda tutar. Dokununca düzenleme açılır.
@Composable
private fun RecentExpenseRow(expense: Expense, today: LocalDate, onClick: () -> Unit) {
    // Tarih: bugünse "Bugün", dünse "Dün", değilse "21 Kasım".
    val dateText = when (expense.date) {
        today -> stringResource(R.string.home_date_today)
        today.minusDays(1) -> stringResource(R.string.home_date_yesterday)
        else -> formatDayMonth(expense.date)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CategoryIcon(category = expense.category, size = 40.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = expense.storeName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.home_expense_subtitle, stringResource(expense.category.labelRes), dateText),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.extraColors.text2,
            )
        }
        AmountText(
            amountInKurus = expense.amountInKurus,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

// Bekleyen fiş kartı: "Sonra oku" denen fotoğraf varsa ana sayfanın üstünde küçük bir hatırlatma.
@Composable
private fun PendingReceiptCard(onReadPendingReceipt: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(AppIcons.Camera, contentDescription = null, modifier = Modifier.padding(end = 10.dp).size(20.dp))
            Text(
                text = stringResource(R.string.home_pending_receipt_text),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onReadPendingReceipt) {
                Text(stringResource(R.string.home_pending_receipt_action), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// Android Studio'nun Split/Design görünümünde ekranı gösterir; uygulamada çalışmaz.
@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    SmartExpenseTheme {
        HomeScreen(
            uiState = HomeUiState(
                isLoading = false,
                month = YearMonth.of(2026, 12),
                today = LocalDate.of(2026, 12, 9),
                totalInKurus = 15_300_00,
                previousTotalInKurus = 15_000_00,
                hasExpensesThisMonth = true,
                topChanges = listOf(CategoryTotal(Category.FOOD, 3_260_00, 21, 2_450_00)),
                recentExpenses = listOf(Expense(
                    id = 1,
                    storeName = "Migros",
                    amountInKurus = 642_50,
                    date = LocalDate.of(2026, 12, 9),
                    category = Category.GROCERY,
                )),
                budgetInKurus = 18_000_00,
            ),
            onOpenAnalysis = {}, onOpenExpenses = {}, onOpenMenu = {}, onEditExpense = {},
            onScanReceipt = {}, onAddManually = {}, onReadPendingReceipt = {}, onHowItWorks = {},
            onToggleAmountsHidden = {}, onSaveBudget = {},
        )
    }
}

// İkinci önizleme: bu ay hiç harcama yokken boş durum.
@Preview(showBackground = true)
@Composable
private fun HomeScreenEmptyPreview() {
    SmartExpenseTheme {
        HomeScreen(
            uiState = HomeUiState(isLoading = false),
            onOpenAnalysis = {}, onOpenExpenses = {}, onOpenMenu = {}, onEditExpense = {},
            onScanReceipt = {}, onAddManually = {}, onReadPendingReceipt = {}, onHowItWorks = {},
            onToggleAmountsHidden = {}, onSaveBudget = {},
        )
    }
}
