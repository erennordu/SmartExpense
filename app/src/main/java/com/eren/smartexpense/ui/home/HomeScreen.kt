/*
 * HomeScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   HCI tasarımının ana sayfasını (ekran 1) ve bu ay hiç harcama yokken boş durumunu (ekran 7) çizer:
 *     - üst satır: ay çipi, göz düğmesi (tutarları gizle), ☰ menü (sağdan açılan menü)
 *     - toplam kartı: "Bu ay harcadığın", büyük toplam, geçen aya göre çip, bütçe çubuğu
 *     - "En çok değişenler": geçen aya göre en çok değişen en fazla 3 kategori
 *     - "Son harcamalar": en yeni 3 harcama
 *     - bekleyen fiş varsa küçük bir kart
 *   Bütçe alanına dokunulunca bütçe penceresi (BudgetDialog) açılır.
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
 *   - TotalCard           -> toplam, geçen aya göre çip ve bütçe alanı
 *   - BudgetBar           -> çubuk + "Bütçe X · %N kullanıldı" + "Y kaldı / Z aştın"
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
 *   - TotalCard: ay toplamı ilk açılışta 0'dan gerçek değere ~600 ms'de "sayarak" çıkar; toplam değişince
 *     eski değerden yenisine kayar (Animatable + LaunchedEffect). Tutarlar gizliyken animasyon YOK.
 *   - BudgetBar: dolu kısım ilk açılışta 0'dan ~700 ms'de dolar, oran değişince kayar.
 *   Kullanıcı sistem ayarlarından "animasyonları kaldır" derse Compose bu süreleri otomatik sıfırlar; ek kod gerekmez.
 *
 * Bu dosyayı kullanan:
 *   - ui/home/HomeRoute.kt -> HomeScreen'i çizer, callback'leri MainActivity'ye ve HomeViewModel'e bağlar
 *   - androidTest/.../ui/home/HomeScreenTest.kt -> sahte HomeUiState ile ekranı dener
 */
package com.eren.smartexpense.ui.home

// Compose'un hazır parçaları: yerleşim (Column, Row, Box), Material bileşenleri ve ölçüler.
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.Icons
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
// Bizim dosyalarımız
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.model.Subscription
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
import kotlin.math.roundToLong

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

        if (!uiState.hasExpensesThisMonth) {
            // Boş durum (ekran 7): tek birincil eylem "İlk fişini tara", ikincil "Elle ekle".
            // weight(1f): üst satırdan ve karttan kalan bütün yüksekliği kaplar, içerik ortada durur.
            EmptyStateView(
                emoji = "🧾",
                title = stringResource(R.string.home_empty_title),
                message = stringResource(R.string.home_empty_message),
                primaryLabel = stringResource(R.string.home_empty_scan),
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
            TotalCard(uiState = uiState, onSaveBudget = onSaveBudget)

            // Bütçe kartının hemen altı: abonelik özeti ve yaklaşan ödemeler.
            HomeSubscriptionsCard(
                subscriptions = uiState.subscriptions,
                today = uiState.today,
                onSeeAll = onOpenSubscriptions,
                onAdd = { showSubscriptionDialog = true },
            )

            // Abonelikler kartının altı: kalan borç ve yaklaşan borç ödemeleri.
            HomeDebtsCard(
                debts = uiState.debts,
                today = uiState.today,
                amountsHidden = uiState.amountsHidden,
                onOpenDebts = onOpenDebts,
            )

            if (uiState.topChanges.isNotEmpty()) {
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
                Text(if (amountsHidden) "🙈" else "👁️")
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

// Toplam kartı: etiket, büyük toplam, geçen aya göre çip ve bütçe alanı.
@Composable
private fun TotalCard(uiState: HomeUiState, onSaveBudget: (Long?) -> Unit) {
    // Bütçe penceresi açık mı? rememberSaveable: telefon yan çevrilince pencere kapanmasın.
    var showBudgetDialog by rememberSaveable { mutableStateOf(false) }
    val progress = budgetProgress(uiState.totalInKurus, uiState.budgetInKurus)

    // Mockup'taki .hero: 20dp köşe, 1dp çerçeve, 16dp iç boşluk.
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.home_hero_label),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.extraColors.text2,
            )
            // Sayma animasyonu: Animatable, değeri zamanla değiştirebilen bir "kutu"dur (burada kuruş, Float).
            // remember: yeniden çizimlerde kutu korunsun. 0f ile başlar -> ilk açılışta 0'dan sayar.
            // LaunchedEffect(anahtar): anahtar (hedef toplam) değişince içindeki kod coroutine olarak yeniden
            // başlar; animateTo mevcut değerden yeni hedefe 600 ms'de kayar. Eskisi yarıda kalırsa iptal edilir.
            val hidden = LocalAmountsHidden.current
            val target = uiState.totalInKurus.toFloat()
            val animatedTotal = remember { Animatable(0f) }
            LaunchedEffect(target) {
                animatedTotal.animateTo(target, tween(durationMillis = 600, easing = FastOutSlowInEasing))
            }
            // Gizliyken ya da animasyon bitince tam gerçek değer (Float büyük sayılarda kuruşu bozabilir);
            // arada yuvarlanmış ara değer gösterilir.
            val shownTotal = if (hidden || animatedTotal.value == target) {
                uiState.totalInKurus
            } else {
                animatedTotal.value.roundToLong()
            }
            // Ekran okuyucu ara değeri değil gerçek toplamı okusun (gizliyken AmountText kendi açıklamasını ekler).
            val realTotalText = formatAmount(uiState.totalInKurus)
            AmountText(
                amountInKurus = shownTotal,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .padding(top = 2.dp, bottom = 6.dp)
                    .then(if (hidden) Modifier else Modifier.semantics { contentDescription = realTotalText }),
            )
            // "Geçen ay" adı: bir ay geri gidip numarasını (1..12) dizide arıyoruz. stringArrayResource:
            // strings_home.xml'deki 12 maddelik listeyi verir; Türkçede ek ay adına göre değiştiği için
            // ("Ekim'e", "Kasım'a") hazır yazılı. [monthValue - 1]: 1. ay dizinin 0. elemanı.
            val vsPreviousMonth = stringArrayResource(R.array.home_vs_previous_month)[
                uiState.month.minusMonths(1).monthValue - 1,
            ]
            ChangeChip(
                differenceInKurus = uiState.totalInKurus - uiState.previousTotalInKurus,
                percent = changePercent(uiState.totalInKurus, uiState.previousTotalInKurus),
                suffix = vsPreviousMonth,
            )

            if (progress == null) {
                // Bütçe yok: çubuk yerine "Bütçe belirle" düğmesi.
                TextButton(
                    onClick = { showBudgetDialog = true },
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Text(stringResource(R.string.home_budget_set))
                }
            } else {
                BudgetBar(
                    progress = progress,
                    budgetInKurus = uiState.budgetInKurus ?: 0L,
                    onClick = { showBudgetDialog = true },
                )
            }
        }
    }

    if (showBudgetDialog) {
        BudgetDialog(
            // Tutarlar gizliyken kutuyu mevcut bütçeyle doldurmuyoruz: yoksa göz düğmesi gizlemiş olsa da
            // bütçe pencerede okunurdu.
            initialText = if (progress != null && uiState.budgetInKurus != null && !uiState.amountsHidden) {
                formatAmountForInput(uiState.budgetInKurus)
            } else {
                ""
            },
            hasBudget = progress != null,
            onSave = { kurus ->
                onSaveBudget(kurus)
                showBudgetDialog = false
            },
            onDismiss = { showBudgetDialog = false },
        )
    }
}

// Bütçe çubuğu ve altındaki iki yazı. Bütün alan dokunulabilir (bütçe penceresini açar).
@Composable
private fun BudgetBar(progress: BudgetProgress, budgetInKurus: Long, onClick: () -> Unit) {
    val up = MaterialTheme.extraColors.up
    // Aşıldıysa çubuk tam dolu ve kırmızı (extraColors.up); değilse temanın ana rengi.
    val barColor = if (progress.isOver) up else MaterialTheme.colorScheme.primary
    // Çubuk doluluğu animasyonu: 0'dan başlar, LaunchedEffect hedef oran değişince animateTo ile 700 ms'de
    // oraya kayar (ilk açılışta 0 -> değer). Sistem "animasyonları kaldır" ayarını Compose kendisi uygular.
    val animatedFraction = remember { Animatable(0f) }
    LaunchedEffect(progress.fraction) {
        animatedFraction.animateTo(progress.fraction, tween(durationMillis = 700, easing = FastOutSlowInEasing))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            // role = Button: ekran okuyucu bu alanı "düğme" diye tanıtsın.
            .clickable(role = Role.Button, onClick = onClick)
            .padding(top = 12.dp, bottom = 4.dp),
    ) {
        // Çubuk: dışta soluk zemin (track), içinde fraction kadar dolu renkli kutu.
        // fillMaxWidth(fraction): genişliğin o oranını kaplar. clip: köşeleri yuvarlar, taşan kısmı keser.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFraction.value)
                    .fillMaxHeight()
                    .background(barColor),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Bütçe cümleleri: tutarlar gizliyken ekran okuyucu "•••• ₺" yerine "Tutar gizli" okusun
            // (hiddenAmountDescription + spokenAs, AmountText.kt). Gizli değilse görünen yazı okunur.
            val summaryText =
                stringResource(R.string.home_budget_summary, maskedAmount(budgetInKurus), progress.percentUsed)
            Text(
                text = summaryText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.extraColors.text2,
                modifier = Modifier.weight(1f).spokenAs(hiddenAmountDescription(summaryText)),
            )
            // Aşıldıysa sağ taraf "Z aştın" (kırmızı); değilse "Y kaldı". Kalan hiç eksi yazılmaz.
            if (progress.isOver) {
                val overText = stringResource(R.string.home_budget_over, maskedAmount(progress.overInKurus))
                Text(
                    text = overText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = up,
                    modifier = Modifier.spokenAs(hiddenAmountDescription(overText)),
                )
            } else {
                val leftText = stringResource(R.string.home_budget_left, maskedAmount(progress.leftInKurus))
                Text(
                    text = leftText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.extraColors.text2,
                    modifier = Modifier.spokenAs(hiddenAmountDescription(leftText)),
                )
            }
        }
    }
}

// internal: Ayarlar sayfası da aynı pencereyi kullanır (aynı modül içinden erişilebilir).
// Bütçe penceresi: tutar kutusu, Kaydet, Vazgeç ve (bütçe varsa) "Bütçeyi kaldır".
@Composable
internal fun BudgetDialog(
    initialText: String,
    hasBudget: Boolean,
    onSave: (Long?) -> Unit,
    onDismiss: () -> Unit,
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
