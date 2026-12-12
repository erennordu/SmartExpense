/*
 * SummaryScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Analiz ekranını (HCI ekran 5) çizer. Yukarıdan aşağıya:
 *     - başlık satırı: "Analiz" ve sağda  ◀ Aralık ▶  ay gezgini (gelecek aya ok kapalı)
 *     - "Harcama dağılımı" halka grafiği (SpendingDonutCard.kt; dokununca kategori seçilir)
 *     - özet kartı: tek paragraf cümle ("Aralık'ta ₺15.300,00 harcadın, Kasım'dan ▲ ₺300,00 (%2) fazla.
 *       4 kategori arttı, 4 kategori azaldı. En büyük artış Yeme-İçme'de.")
 *     - "En çok değişen 4 kategori" başlığı, gösterge (■ Aralık, ▨ Kasım (taralı)) ve bir kart:
 *       her kategori için çıplak ikon, ad, ▲/▼ çipi ve iki yatay çubuk (bu ay dolu, geçen ay taralı) ve tutarları
 *     - "Tüm kategoriler (N) ›" düğmesi: basınca aynı çubuk biçiminde bütün kategoriler açılır
 *     - harcaması olmayan ayda grafik yerine "Bu ay harcama yok" iletisi
 *
 * Ne işe yarar:
 *   MVVM'deki "UI" katmanı. Sadece çizer; hesap yapmaz, ayı kendisi değiştirmez. Ne gösterileceği
 *   SummaryUiState'ten gelir; oklara basılınca onPreviousMonth / onNextMonth ile "basıldı" diye haber verir.
 *   Böylece aynı ekran sahte veriyle (testte) de gerçek veriyle de çalışır. Üst çubuk ya da geri oku yok:
 *   bu bir alt sekme, çerçeveyi (Scaffold, alt çubuk) MainActivity çiziyor.
 *
 * İçindeki parçalar:
 *   - SummaryScreen     -> ekranın tamamı (dışarıdan çağrılan bu)
 *   - TitleRow          -> "Analiz  ◀ Aralık ▶"
 *   - SummaryCard       -> paragraf kartı; summaryParagraph metni (kalın tutar, renkli fark) kurar
 *   - Legend            -> ■ / ▨ göstergesi
 *   - CategoryCompareCard / CategoryCompareBlock -> kategori satırları
 *   - (BarRow / CompareBar artık ui/components/ComparisonBars.kt içinde; Asistan ekranıyla ortak)
 *   - EmptyMonthMessage -> boş ay iletisi
 *
 * Kullandığı dosyalar:
 *   - ui/summary/SummaryViewModel.kt -> SummaryUiState (ekrana gelen paket)
 *   - ui/summary/MonthlySummary.kt   -> CategoryTotal / MonthlySummary, topChanges, changePercent
 *   - ui/summary/AnalysisText.kt     -> analysisSummaryParts, analysisMonthName, biggestIncreaseTextRes
 *   - ui/components/ComparisonBars.kt -> BarRow, CompareBar: dolu/taralı çubuk satırı (Asistan ekranıyla ortak)
 *   - ui/components/ChangeChip.kt    -> ▲/▼ çipi
 *   - ui/components/AmountText.kt    -> maskedAmount / LocalAmountsHidden: göz düğmesi cümle ve çubuk tutarlarını da gizler;
 *                                       hiddenAmountDescription + spokenAs: gizliyken özet paragrafını ekran okuyucu
 *                                       "Tutar gizli" diye okur
 *   - ui/theme/Type.kt               -> AmountTextStyle (tutarda eşit genişlikli rakamlar)
 *   - ui/components/CategoryVisuals.kt -> ikon() (başlıktaki çıplak ikon), categoryColor (dolu çubuk rengi)
 *   - ui/theme/Theme.kt              -> MaterialTheme.extraColors.up / down (fark rengi)
 *   - ui/util/Formatters.kt          -> appLocale (ay adlarının dili)
 *   - res/values/strings_analysis.xml -> analysis_... (Türkçe ay ekleri dahil); strings.xml -> summary_..._description
 *   - (ay üçgenleri bu dosyada ImageVector olarak çizilir)
 *
 * Bu dosyayı kullananlar:
 *   - ui/summary/AnalysisRoute.kt -> "analysis" sekmesinde çizer
 *   - androidTest/.../ui/summary/SummaryScreenTest.kt -> ekranı sahte paketlerle dener
 */
package com.eren.smartexpense.ui.summary

import com.eren.smartexpense.ui.components.categoryInk
import com.eren.smartexpense.ui.components.AppIcons
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.components.BarRow
import com.eren.smartexpense.ui.components.icon
import com.eren.smartexpense.ui.components.CompareBar
import com.eren.smartexpense.ui.components.barAmountDescription
import com.eren.smartexpense.ui.components.ChangeChip
import com.eren.smartexpense.ui.components.categoryColor
import com.eren.smartexpense.ui.components.hiddenAmountDescription
import com.eren.smartexpense.ui.components.maskedAmount
import com.eren.smartexpense.ui.components.spokenAs
import com.eren.smartexpense.ui.theme.AmountTextStyle
import com.eren.smartexpense.ui.theme.extraColors
import com.eren.smartexpense.ui.util.appLocale
import java.time.YearMonth
import kotlin.math.absoluteValue
import kotlin.math.max

// Ekranda en çok değişen kaç kategori gösterilecek (HCI tasarımı: 4).
private const val TOP_CHANGES_COUNT = 4

@Composable
fun SummaryScreen(
    uiState: SummaryUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val summary = uiState.summary
    // rememberSaveable: "hepsini göster" seçimi telefon döndürülünce de kalır (remember dönmede kaybolurdu).
    // rememberSaveable(summary.month): anahtar ay değişince seçim sıfırlanır (başka aya geçince yine "en çok değişen 4").
    var showAll by rememberSaveable(summary.month) { mutableStateOf(false) }

    // Bütün içerik TEK bir LazyColumn: kısa ekranda (yatay telefon) alt kısma kaydırarak ulaşılır.
    // item { }: listeye tek bir parça ekler.
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        // contentPadding: listenin kendi iç boşluğu; son parça (düğme) alt çubuğa yapışmasın diye altta 16dp.
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            TitleRow(
                month = summary.month,
                canGoNext = uiState.canGoNext,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
            )
        }

        // Yükleniyorken "harcama yok" demiyoruz: veritabanı henüz cevap vermedi.
        if (!uiState.isLoading) {
            if (summary.categories.isEmpty()) {
                // İki ay da boşsa karşılaştıracak bir şey yok: grafik yok, sadece ileti.
                item { EmptyMonthMessage() }
            } else {
                // En çok değişenler boşsa (hiçbir kategori değişmemiş) doğrudan hepsini gösteriyoruz.
                val top = topChanges(summary, TOP_CHANGES_COUNT)
                val expanded = showAll || top.isEmpty()
                val shown = if (expanded) summary.categories else top
                // Ölçek TÜM kategoriler üzerinden bir kez hesaplanır: "Tüm kategoriler"e basınca çubuklar
                // zıplamasın (aynı değer iki görünümde aynı uzunlukta kalır).
                val maxValue = summary.categories
                    .maxOf { max(it.amountInKurus, it.previousAmountInKurus) }
                    .coerceAtLeast(1L)

                // Halka grafik: bu ay hiç harcama yoksa (sadece geçen ay varsa) kart kendini çizmez.
                if (summary.totalInKurus > 0) {
                    item { SpendingDonutCard(summary) }
                }
                item { SummaryCard(summary) }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (expanded) {
                                stringResource(R.string.analysis_all_title, summary.categories.size)
                            } else {
                                stringResource(R.string.analysis_top_title, top.size)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            // heading(): ekran okuyucuya "bu bir başlık" der; kullanıcı başlıktan başlığa atlayabilir.
                            modifier = Modifier.semantics { heading() },
                        )
                        Legend(summary.month)
                        CategoryCompareCard(shown, summary.month, maxValue)
                    }
                }
                // Düğme sadece göstermediğimiz kategori varsa çıkar. TextButton: sadece yazıdan oluşan düğme.
                if (top.isNotEmpty() && summary.categories.size > top.size) {
                    item {
                        TextButton(
                            onClick = { showAll = !showAll },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (showAll) {
                                    stringResource(R.string.analysis_show_less)
                                } else {
                                    stringResource(R.string.analysis_show_all, summary.categories.size)
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

// Ay gezgininin dolu üçgenleri. ImageVector: kodla tarif edilen vektör çizim; Icon bunu temanın rengine boyar.
// path { }: 24x24'lük tuvalde moveTo/lineTo ile üç köşeyi birleştirir, close() ile kapatır (içi dolu).
private fun triangleIcon(name: String, pointsLeft: Boolean): ImageVector =
    ImageVector.Builder(
        name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
    ).path(fill = SolidColor(Color.Black)) {
        if (pointsLeft) {
            moveTo(17f, 5f); lineTo(7f, 12f); lineTo(17f, 19f)
        } else {
            moveTo(7f, 5f); lineTo(17f, 12f); lineTo(7f, 19f)
        }
        close()
    }.build()

private val MonthTriangleLeft = triangleIcon("MonthTriangleLeft", pointsLeft = true)
private val MonthTriangleRight = triangleIcon("MonthTriangleRight", pointsLeft = false)

// "Analiz   ◀ Aralık ▶". Başka yıldaysak yılı da yazıyoruz ki "Aralık" hangi yıl belli olsun.
@Composable
private fun TitleRow(
    month: YearMonth,
    canGoNext: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
) {
    val locale = appLocale()
    val monthName = analysisMonthName(month, short = false, locale = locale)
    val label = if (month.year == YearMonth.now().year) monthName else "$monthName ${month.year}"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // weight(1f): kalan boşluğu başlık alır, ay gezgini sağa yaslanır.
        Text(
            text = stringResource(R.string.analysis_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        // Tasarımdaki dolu üçgenler ◀ ▶ (aşağıda elle çizilmiş dolu üçgen ikonlar; ince "<" okları değil).
        // IconButton 48dp dokunma alanını korur; ikon 32dp çizilir.
        IconButton(onClick = onPreviousMonth) {
            Icon(
                imageVector = MonthTriangleLeft,
                contentDescription = stringResource(R.string.summary_previous_month_description),
                modifier = Modifier.size(32.dp),
            )
        }
        Text(text = label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        // enabled = false: buton soluk görünür ve dokunulamaz (gelecek aya gidilmez).
        IconButton(onClick = onNextMonth, enabled = canGoNext) {
            Icon(
                imageVector = MonthTriangleRight,
                contentDescription = stringResource(R.string.summary_next_month_description),
                modifier = Modifier.size(32.dp),
            )
        }
    }
}

// Özet kartı: kenarlıklı, yüzey renkli kart içinde tek paragraf.
@Composable
private fun SummaryCard(summary: MonthlySummary) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        val paragraph = summaryParagraph(summary)
        Text(
            text = paragraph,
            style = MaterialTheme.typography.bodyLarge,
            // Tutarlar gizliyken ekran okuyucu "nokta nokta" demesin: "•••• ₺" yerine "Tutar gizli" okunur
            // (hiddenAmountDescription gizli değilken null verir; spokenAs o zaman hiçbir şey eklemez).
            modifier = Modifier
                .padding(16.dp)
                .spokenAs(hiddenAmountDescription(paragraph.text)),
        )
    }
}

// Özet paragrafını kurar. Cümleler string şablonlarından gelir (dile göre sıra ve ek değişir); tutarlar
// maskedAmount'tan geçer, yani göz düğmesiyle gizlenince cümledeki tutarlar da "•••• ₺" olur.
// AnnotatedString: parçalarına ayrı stil (kalın, renkli) verilebilen yazı. Kalın/renkli yapılacak yerleri
// biçimlenmiş metinde indexOf ile buluyoruz.
@Composable
private fun summaryParagraph(summary: MonthlySummary): AnnotatedString {
    val parts = analysisSummaryParts(summary)
    val resources = LocalContext.current.resources
    val monthIn = stringArrayResource(R.array.analysis_month_in)[summary.month.monthValue - 1]
    val monthFrom = stringArrayResource(R.array.analysis_month_from)[summary.month.minusMonths(1).monthValue - 1]
    val total = maskedAmount(summary.totalInKurus)
    val difference = parts.totalDifferenceInKurus
    val hasPrevious = summary.previousTotalInKurus > 0L

    // Fark parçası ("▲ ₺300,00 (%2)"): sadece geçen ay verisi varsa ve toplam değiştiyse.
    // takeIf { it > 0 }: yüzde yuvarlanınca 0 çıkarsa "%0" yazmayız; o zaman parantezsiz şablon kullanılır.
    val percent = changePercent(summary.totalInKurus, summary.previousTotalInKurus)?.takeIf { it > 0 }
    val percentText = percent?.let { stringResource(R.string.change_percent_template, it) }
    val differenceAmount = maskedAmount(difference.absoluteValue)
    val kind = analysisSentenceKind(summary)
    val differencePart = when {
        kind != AnalysisSentenceKind.MORE && kind != AnalysisSentenceKind.LESS -> null
        percentText != null -> stringResource(
            if (difference > 0) R.string.analysis_diff_up else R.string.analysis_diff_down,
            differenceAmount,
            percentText,
        )
        else -> stringResource(
            if (difference > 0) R.string.analysis_diff_up_amount else R.string.analysis_diff_down_amount,
            differenceAmount,
        )
    }

    // Hangi cümle seçileceği analysisSentenceKind'dan gelir (birim testli); burada sadece şablonu dolduruyoruz.
    val firstSentence = when (kind) {
        AnalysisSentenceKind.FIRST -> stringResource(R.string.analysis_summary_first, monthIn, total)
        AnalysisSentenceKind.SAME -> stringResource(R.string.analysis_summary_same, monthIn, total)
        AnalysisSentenceKind.MORE ->
            stringResource(R.string.analysis_summary_more, monthIn, total, monthFrom, differencePart.orEmpty())
        AnalysisSentenceKind.LESS ->
            stringResource(R.string.analysis_summary_less, monthIn, total, monthFrom, differencePart.orEmpty())
    }

    // Sayılar cümlesi: arttı ve azaldı ikisi de varsa "4 kategori arttı, 4 kategori azaldı."; tek biri varsa
    // sadece o; hiçbiri yoksa (ya da geçen ay verisi yoksa) hiç yazılmaz.
    val upText = resources.getQuantityString(R.plurals.analysis_count_up, parts.increasedCount, parts.increasedCount)
    val downText = resources.getQuantityString(R.plurals.analysis_count_down, parts.decreasedCount, parts.decreasedCount)
    val countsSentence = when (analysisCountsKind(summary, parts)) {
        AnalysisCountsKind.BOTH -> stringResource(R.string.analysis_counts_both, upText, downText)
        AnalysisCountsKind.UP_ONLY -> stringResource(R.string.analysis_counts_single, upText)
        AnalysisCountsKind.DOWN_ONLY -> stringResource(R.string.analysis_counts_single, downText)
        AnalysisCountsKind.NONE -> null
    }
    val biggestSentence = if (hasPrevious) parts.biggestIncrease?.let { stringResource(biggestIncreaseTextRes(it)) } else null

    val differenceColor = if (difference > 0) MaterialTheme.extraColors.up else MaterialTheme.extraColors.down
    return buildAnnotatedString {
        append(firstSentence)
        // Toplam tutar kalın.
        val totalStart = firstSentence.indexOf(total)
        if (totalStart >= 0) {
            addStyle(SpanStyle(fontWeight = FontWeight.Bold), totalStart, totalStart + total.length)
        }
        // Fark parçası kalın ve renkli (artış kırmızı, azalış yeşil).
        if (differencePart != null) {
            val differenceStart = firstSentence.indexOf(differencePart, startIndex = max(totalStart, 0) + total.length)
            if (differenceStart >= 0) {
                addStyle(
                    SpanStyle(fontWeight = FontWeight.Bold, color = differenceColor),
                    differenceStart,
                    differenceStart + differencePart.length,
                )
            }
        }
        if (countsSentence != null) {
            append(" ")
            val start = length
            append(countsSentence)
            addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, length)
        }
        if (biggestSentence != null) {
            append(" ")
            append(biggestSentence)
        }
    }
}

// Gösterge: "■ Aralık   ▨ Kasım (taralı)". Küçük örnek çubukları asıl çubuklarla aynı çizim kodunu kullanır.
@Composable
private fun Legend(month: YearMonth) {
    val locale = appLocale()
    val currentName = analysisMonthName(month, short = false, locale = locale)
    val previousName = analysisMonthName(month.minusMonths(1), short = false, locale = locale)
    Row(verticalAlignment = Alignment.CenterVertically) {
        CompareBar(
            // Tasarımdaki gibi göstergedeki dolu örnek ana renkle (primary: açıkta koyu mavi, karanlıkta açık mavi)
            // çizilir; asıl çubuklar kategori renginde ama burada anlatılan şey "dolu" olmasıdır.
            value = 1L, maxValue = 1L, color = MaterialTheme.colorScheme.primary, hatched = false,
            modifier = Modifier.size(width = 20.dp, height = 10.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(currentName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        CompareBar(
            value = 1L, maxValue = 1L, color = MaterialTheme.colorScheme.onSurfaceVariant, hatched = true,
            modifier = Modifier.size(width = 20.dp, height = 10.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.analysis_legend_hatched, previousName),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// Kategori kartı. Çubuklar, GÖSTERİLEN bütün değerlerin en büyüğüne göre ölçeklenir (iki ay ve bütün
// kategoriler aynı ölçekte) ve eksen 0'dan başlar: çubuk uzunlukları birbiriyle dürüstçe karşılaştırılır.
@Composable
private fun CategoryCompareCard(categories: List<CategoryTotal>, month: YearMonth, maxValue: Long) {
    val locale = appLocale()
    // Etiketler tam ay adıdır (Kasım / Ekim); ekran okuyucu açıklaması da aynı tam adı kullanır.
    val currentFull = analysisMonthName(month, short = false, locale = locale)
    val previousFull = analysisMonthName(month.minusMonths(1), short = false, locale = locale)
    // Etiket sütununun genişliği: iki tam ay adından UZUN olanın ölçülen genişliği + 14dp boşluk. TÜM satırlar
    // aynı genişliği kullanır, böylece bütün çubuklar (iki satır, bütün kategoriler) aynı x noktasından başlar.
    // rememberTextMeasurer: yazıyı çizmeden önce kaç piksel tutacağını ölçer.
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.bodySmall
    val density = LocalDensity.current
    val labelWidth = with(density) {
        val widest = maxOf(
            measurer.measure(currentFull, labelStyle).size.width,
            measurer.measure(previousFull, labelStyle).size.width,
        )
        widest.toDp() + 14.dp
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            categories.forEachIndexed { index, categoryTotal ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CategoryCompareBlock(categoryTotal, maxValue, labelWidth, currentFull, previousFull)
            }
        }
    }
}

// Tek kategori: üstte ikon + ad + çip, altında iki çubuk.
@Composable
private fun CategoryCompareBlock(
    categoryTotal: CategoryTotal,
    maxValue: Long,
    labelWidth: Dp,
    currentName: String,
    previousName: String,
) {
    Column(modifier = Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Tasarımdaki gibi çıplak ikon (renkli kare yok). Süs olduğu için ekran okuyucudan gizlenir;
            // yanındaki kategori adı zaten okunuyor.
            Icon(
                categoryTotal.category.icon(),
                contentDescription = null,
                tint = categoryInk(categoryTotal.category),
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(categoryTotal.category.labelRes),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            // Geçen ay 0 ise yüzde hesaplanamaz (changePercent null verir); çip sadece tutarı gösterir.
            ChangeChip(
                differenceInKurus = categoryTotal.differenceInKurus,
                // takeIf { it > 0 }: yüzde 0'a yuvarlanıyorsa "%0" göstermeyiz (çip sadece tutarı yazar).
                percent = changePercent(categoryTotal.amountInKurus, categoryTotal.previousAmountInKurus)
                    ?.takeIf { it > 0 },
            )
        }
        BarRow(
            label = currentName,
            description = stringResource(
                R.string.analysis_bar_current, currentName, barAmountDescription(categoryTotal.amountInKurus),
            ),
            value = categoryTotal.amountInKurus,
            maxValue = maxValue,
            color = categoryColor(categoryTotal.category),
            hatched = false,
            labelWidth = labelWidth,
        )
        BarRow(
            label = previousName,
            description = stringResource(
                R.string.analysis_bar_previous, previousName,
                barAmountDescription(categoryTotal.previousAmountInKurus),
            ),
            value = categoryTotal.previousAmountInKurus,
            maxValue = maxValue,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            hatched = true,
            labelWidth = labelWidth,
        )
    }
}

// Boş ay: grafik yok, ortalanmış ikon + iki satır yazı. (EmptyStateView'in butonu burada anlamsız olduğu için
// aynı görünümü butonsuz kuruyoruz.)
@Composable
private fun EmptyMonthMessage() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // clearAndSetSemantics { }: süs ikonsi ekran okuyucudan gizlenir (başlık zaten durumu söylüyor).
        Icon(AppIcons.Chart, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(56.dp))
        Text(
            text = stringResource(R.string.analysis_empty_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.analysis_empty_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
