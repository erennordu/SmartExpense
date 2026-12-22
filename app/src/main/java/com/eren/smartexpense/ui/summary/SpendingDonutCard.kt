/*
 * SpendingDonutCard.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Analiz ekranının en üstündeki "Harcama dağılımı" kartını çizer:
 *     - halka grafik (donut): her kategori bir renkli dilim, ortada ayın toplamı
 *     - altında liste: renk noktası, kategori adı, "%pay · tutar"
 *   Dokununca: bir dilime ya da listedeki satıra dokunulursa o dilim kalınlaşır, diğerleri soluklaşır,
 *   ortada kategorinin adı, tutarı ve payı yazar. Aynı yere tekrar dokununca seçim kalkar.
 *   Animasyon: ekran açılınca / ay değişince halka saat yönünde dolarak çizilir.
 *
 * Ne işe yarar:
 *   Paranın kategorilere nasıl dağıldığını tek bakışta gösterir. Ekstra kütüphane yok: Compose'un Canvas'ı
 *   (serbest çizim tuvali) ile kendimiz çiziyoruz; mevcut çubuklar (ComparisonBars.kt) da böyle çizildi.
 *
 * Akış (kim kimi çağırır):
 *   SummaryScreen -> SpendingDonutCard(summary)
 *     -> donutSlices(summary.categories)   (DonutMath.kt: açılar)
 *     -> Canvas içinde drawArc ile her dilim
 *     -> dokunmada touchAngle + sliceIndexAt (DonutMath.kt) -> selected değişir -> yeniden çizilir
 *
 * Kullandığı dosyalar:
 *   - ui/summary/DonutMath.kt          -> donutSlices, touchAngle, sliceIndexAt
 *   - ui/summary/MonthlySummary.kt     -> MonthlySummary, CategoryTotal (percent)
 *   - ui/components/CategoryVisuals.kt -> categoryColor (dilim rengi)
 *   - ui/components/AmountText.kt      -> maskedAmount (göz düğmesiyle gizlenince "•••• ₺")
 *   - ui/home/HomeCardParts.kt        -> shrinkToFit (ortadaki tutar sığmazsa yazıyı küçültür)
 *   - res/values(-en)/strings_donut.xml
 */
package com.eren.smartexpense.ui.summary

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.components.categoryColor
import com.eren.smartexpense.ui.components.maskedAmount
import com.eren.smartexpense.ui.home.shrinkToFit
import kotlin.math.min
import kotlin.math.sqrt

// Halkanın ölçüleri: dış kutu, normal ve seçili kalınlık.
private val DonutSize = 220.dp
private val RingWidth = 26.dp
private val SelectedRingWidth = 36.dp

// Ortadaki boşluk 148 dp'lik bir daire (220 - 2 x 36). Daire yukarı ve aşağı doğru daraldığı için üstteki ad
// daha dar, tam ortadaki tutar biraz daha geniş olabilir.
private val CenterTitleMaxWidth = 112.dp
private val CenterAmountMaxWidth = 132.dp

// Animasyon süreleri (milisaniye).
private const val GROW_MILLIS = 700
private const val SELECT_MILLIS = 300

// Seçili olmayan dilimlerin soluklaşınca kalan görünürlüğü (1 = tam görünür).
private const val DIMMED_ALPHA = 0.35f

@Composable
fun SpendingDonutCard(summary: MonthlySummary, modifier: Modifier = Modifier) {
    // remember(categories): kategoriler değişmedikçe açıları yeniden hesaplamıyoruz.
    val slices = remember(summary.categories) { donutSlices(summary.categories) }
    if (slices.isEmpty()) return

    // Seçili dilimin sırası; -1 = hiçbiri. rememberSaveable(summary.month): telefon dönünce kalır,
    // başka aya geçince sıfırlanır.
    var selected by rememberSaveable(summary.month) { mutableIntStateOf(-1) }
    fun toggle(index: Int) { selected = if (selected == index) -1 else index }

    // Büyüme animasyonu: 0 -> 1. Halkanın ne kadarının çizileceğini belirler. Ay değişince baştan başlar.
    val grow = remember(summary.month) { Animatable(0f) }
    LaunchedEffect(summary.month) {
        grow.animateTo(1f, tween(GROW_MILLIS, easing = FastOutSlowInEasing))
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.analysis_donut_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            Box(
                modifier = Modifier.align(Alignment.CenterHorizontally).size(DonutSize),
                contentAlignment = Alignment.Center,
            ) {
                DonutRing(
                    slices = slices,
                    selected = selected,
                    growFraction = grow.value,
                    onSliceTap = ::toggle,
                )
                CenterLabel(summary, slices, selected)
            }
            // Liste: her kategori bir satır. Küçük dilimlere parmakla isabet etmek zor; satırlar kolay yol
            // ve ekran okuyucunun dolaştığı yer.
            Column {
                slices.forEachIndexed { index, slice ->
                    val percent = summary.categories.first { it.category == slice.category }.percent
                    LegendRow(
                        slice = slice,
                        percent = percent,
                        isSelected = selected == index,
                        onClick = { toggle(index) },
                    )
                }
            }
        }
    }
}

// Halkanın kendisi. Canvas: üzerine kodla çizdiğimiz boş bir alan (DrawScope içinde drawArc, drawCircle ...).
@Composable
private fun DonutRing(
    slices: List<DonutSlice>,
    selected: Int,
    growFraction: Float,
    onSliceTap: (Int) -> Unit,
) {
    // Her dilim için kalınlık ve görünürlük animasyonu. animateFloatAsState: hedef değer değişince eski
    // değerden yenisine yumuşakça geçen bir sayı verir; her karede Canvas yeniden çizilir.
    val widths = slices.indices.map { i ->
        animateFloatAsState(
            targetValue = if (selected == i) SelectedRingWidth.value else RingWidth.value,
            animationSpec = tween(SELECT_MILLIS),
            label = "donutWidth$i",
        ).value
    }
    val alphas = slices.indices.map { i ->
        animateFloatAsState(
            targetValue = if (selected == -1 || selected == i) 1f else DIMMED_ALPHA,
            animationSpec = tween(SELECT_MILLIS),
            label = "donutAlpha$i",
        ).value
    }

    Canvas(
        modifier = Modifier
            .size(DonutSize)
            // Ekran okuyucu halkayı atlar: aynı bilgi ve seçim listedeki satırlarda var.
            .clearAndSetSemantics { }
            // pointerInput: ham dokunmaları dinler. detectTapGestures: "bir kez dokundu" olayını yakalar.
            // slices anahtarı: dilimler değişince dinleyici yeni listeyle yeniden kurulur.
            .pointerInput(slices) {
                detectTapGestures { tap ->
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val dx = tap.x - center.x
                    val dy = tap.y - center.y
                    val distance = sqrt(dx * dx + dy * dy)
                    val ringCenterRadius = (min(size.width, size.height) - SelectedRingWidth.toPx()) / 2f
                    // Sadece halkanın üstüne (biraz pay bırakarak) dokunulduysa say; ortadaki boşluk sayılmaz.
                    val halfBand = SelectedRingWidth.toPx() / 2f + 8.dp.toPx()
                    if (distance in (ringCenterRadius - halfBand)..(ringCenterRadius + halfBand)) {
                        val index = sliceIndexAt(slices, touchAngle(dx, dy))
                        if (index >= 0) onSliceTap(index)
                    }
                }
            },
    ) {
        // Halkanın orta çizgisinin yarıçapı: en kalın hâli de kutuya sığsın diye seçili kalınlığa göre.
        val radius = (size.minDimension - SelectedRingWidth.toPx()) / 2f
        val topLeft = Offset(center.x - radius, center.y - radius)
        val arcSize = Size(radius * 2, radius * 2)
        // Dilimler arasında ince boşluk (derece). Tek dilimde boşluk yok: tam halka.
        val gap = if (slices.size > 1) 1.2f else 0f
        // Büyüme animasyonu: şu ana kadar çizilmesi gereken açı (0..360).
        val drawnUntil = DONUT_START_ANGLE + 360f * growFraction

        slices.forEachIndexed { i, slice ->
            val start = slice.startAngle
            if (start >= drawnUntil) return@forEachIndexed
            val visibleSweep = (min(start + slice.sweepAngle, drawnUntil) - start - gap).coerceAtLeast(0f)
            drawArc(
                color = categoryColor(slice.category).copy(alpha = alphas[i]),
                startAngle = start + gap / 2f,
                sweepAngle = visibleSweep,
                // useCenter = false: pasta dilimi değil, sadece yay (halka parçası).
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = widths[i].dp.toPx()),
            )
        }
    }
}

// Halkanın ortasındaki yazılar: seçim yokken "Toplam" + ayın toplamı; seçiliyse kategori adı, tutarı, payı.
@Composable
private fun CenterLabel(summary: MonthlySummary, slices: List<DonutSlice>, selected: Int) {
    val slice = slices.getOrNull(selected)
    val title = slice?.let { stringResource(it.category.labelRes) } ?: stringResource(R.string.analysis_donut_total)
    val amount = maskedAmount(slice?.amountInKurus ?: summary.totalInKurus)
    val percent = slice?.let { s -> summary.categories.first { it.category == s.category }.percent }

    // Halka sabit boyda olduğu için telefonun "büyük yazı" ayarı burada en fazla normal boya (1f) kadar uygulanır.
    // Aynı ad ve tutar alttaki listede büyük yazıyla zaten okunuyor.
    val density = LocalDensity.current
    val centerDensity = Density(density.density, density.fontScale.coerceAtMost(1f))
    // CompositionLocalProvider: içindeki yazılara dışarıdakinden farklı bir ayar (burada yazı ölçeği) verir.
    CompositionLocalProvider(LocalDensity provides centerDensity) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // widthIn(max): en fazla bu kadar genişle. Sığmayan ad alt satıra geçer, iki satır ortalanır.
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = CenterTitleMaxWidth).testTag(DONUT_CENTER_TITLE_TAG),
            )
            Text(
                text = amount,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                // Tutar bölünmez: tek satırda kalır, sığmazsa yazısı küçülür (shrinkToFit, HomeCardParts.kt).
                maxLines = 1,
                autoSize = shrinkToFit(MaterialTheme.typography.titleLarge),
                modifier = Modifier.widthIn(max = CenterAmountMaxWidth),
            )
            if (percent != null) {
                Text(
                    text = stringResource(R.string.analysis_donut_share, percent),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// Listedeki bir satır. Seçiliyse arka planı hafif renklenir (animasyonla).
@Composable
private fun LegendRow(slice: DonutSlice, percent: Int, isSelected: Boolean, onClick: () -> Unit) {
    val name = stringResource(slice.category.labelRes)
    val amount = maskedAmount(slice.amountInKurus)
    val background by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else Color.Transparent,
        animationSpec = tween(SELECT_MILLIS),
        label = "legendBackground",
    )
    val description = stringResource(R.string.analysis_donut_row_description, name, percent, amount)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(background, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            // Satırın tamamı tek bir şey olarak okunur: "Market, yüzde 36, ₺4.200,00".
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                this.selected = isSelected
            }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).background(categoryColor(slice.category), CircleShape))
        Spacer(Modifier.width(10.dp))
        Text(text = name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            text = stringResource(R.string.analysis_donut_row_value, percent, amount),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// Testin ortadaki başlığı bulması için etiket.
const val DONUT_CENTER_TITLE_TAG = "donut_center_title"
