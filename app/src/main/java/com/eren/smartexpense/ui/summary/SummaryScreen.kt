/*
 * SummaryScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Aylık özet ekranını çizer:
 *     - üstte "Özet" başlıklı çubuk ve geri oku
 *     - ay satırı:  <  Aralık 2026  >   (oklarla ay değiştirme; gelecek aya ok kapalı)
 *     - "Toplam: ₺2.000,00"
 *     - harcama varsa: kategorilere göre halka grafik + altında her kategori için satır
 *       (renkli nokta, kategori adı, tutar, yüzde). Yoksa "Bu ay harcama yok".
 *
 * Ne işe yarar:
 *   MVVM'deki "UI" katmanı. Sadece çizer; hesap yapmaz, gezinmez, ayı kendisi değiştirmez.
 *   Ne gösterileceği SummaryUiState'ten gelir; oklara basılınca onPreviousMonth / onNextMonth ile
 *   sadece "basıldı" diye haber verir. Bu sayede aynı ekran sahte veriyle (testte, Preview'da)
 *   da gerçek veriyle de çalışır.
 *
 * İçindeki parçalar:
 *   - SummaryScreen -> ekranın tamamı (dışarıdan çağrılan bu)
 *   - MonthSelector -> "<  Aralık 2026  >" satırı
 *   - DonutChart    -> Canvas ile çizilen halka grafik
 *   - CategoryRow   -> listedeki tek satır
 *
 * Kullandığı dosyalar:
 *   - ui/summary/SummaryViewModel.kt -> SummaryUiState (ekrana gelen paket)
 *   - ui/summary/MonthlySummary.kt   -> CategoryTotal / MonthlySummary tipleri
 *   - ui/summary/CategoryColors.kt   -> categoryColor: dilim ve nokta renkleri
 *   - data/model/Category.kt         -> category.labelRes (kategori adı)
 *   - ui/util/Formatters.kt          -> formatAmount (para), formatMonthYear (ay başlığı)
 *   - res/values/strings.xml         -> summary_... yazıları
 *   - material-icons-core            -> geri ve ok ikonları (Icons.AutoMirrored.Filled...)
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt -> "summary" adresinde çizer; onBack = popBackStack
 *   - androidTest/.../ui/summary/SummaryScreenTest.kt -> ekranı sahte paketlerle dener
 */
package com.eren.smartexpense.ui.summary

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.util.formatAmount
import com.eren.smartexpense.ui.util.formatMonthYear
import java.time.YearMonth

// @OptIn(ExperimentalMaterial3Api::class): TopAppBar Material 3'te "deneysel" işaretli.
// Bunu bilerek kullandığımızı söylüyoruz; yoksa derleyici hata verir.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SummaryScreen(
    uiState: SummaryUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val summary = uiState.summary

    // Scaffold: ekran iskeleti. topBar yuvasına üst çubuk koyuyoruz.
    Scaffold(
        modifier = modifier,
        topBar = {
            // TopAppBar: üstteki başlık çubuğu. title = çubuğun solundaki başlık yazısı, navigationIcon = başlığın önündeki geri butonu.
            TopAppBar(
                title = { Text(stringResource(R.string.summary_title)) },
                navigationIcon = {
                    // IconButton: dokunulabilir ikon. AutoMirrored: sağdan sola yazılan dillerde ok kendiliğinden döner.
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.summary_back_description),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        // Scaffold'un verdiği boşluk: içerik üst çubuğun altında kalmasın.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MonthSelector(
                month = summary.month,
                canGoNext = uiState.canGoNext,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
            )
            Text(
                text = stringResource(R.string.summary_total, formatAmount(summary.totalInKurus)),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(vertical = 8.dp),
            )

            // Yükleniyorken "harcama yok" demiyoruz (HomeScreen'deki aynı kural): veritabanı henüz cevap vermedi.
            if (!uiState.isLoading) {
                if (summary.categories.isEmpty()) {
                    Text(
                        text = stringResource(R.string.summary_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(top = 32.dp),
                    )
                } else {
                    DonutChart(
                        categories = summary.categories,
                        modifier = Modifier
                            .padding(vertical = 16.dp)
                            .size(200.dp),
                    )
                    LazyColumn(modifier = Modifier.fillMaxWidth()) {
                        items(summary.categories, key = { it.category }) { categoryTotal ->
                            CategoryRow(categoryTotal)
                        }
                    }
                }
            }
        }
    }
}

// "<  Aralık 2026  >" satırı. Row: içindekileri yan yana dizer.
@Composable
private fun MonthSelector(
    month: YearMonth,
    canGoNext: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween, // oklar iki uca, ay adı ortaya
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPreviousMonth) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.summary_previous_month_description),
            )
        }
        Text(text = formatMonthYear(month), style = MaterialTheme.typography.titleMedium)
        // enabled = false: buton soluk görünür ve dokunulamaz (gelecek aya gidilmez).
        IconButton(onClick = onNextMonth, enabled = canGoNext) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(R.string.summary_next_month_description),
            )
        }
    }
}

// Halka grafik. Canvas: üzerine serbestçe çizim yapabildiğimiz boş tuval; içindeki kod DrawScope
// içinde çalışır (size = tuvalin boyutu, drawArc gibi çizim fonksiyonları orada).
@Composable
private fun DonutChart(categories: List<CategoryTotal>, modifier: Modifier = Modifier) {
    val chartDescription = stringResource(R.string.summary_chart_description)
    // Canvas yazı içermiyor; TalkBack'e ne olduğunu semantics ile söylüyoruz.
    Canvas(modifier = modifier.semantics { contentDescription = chartDescription }) {
        val strokeWidth = 32.dp.toPx() // dp -> piksel (ekran yoğunluğuna göre)
        // Çizgi kalınlığı çemberin ORTASINDAN ölçülür; yarısı dışa taşar. Kenardan kesilmesin diye
        // kare alanı strokeWidth/2 içeri çekiyoruz.
        val inset = strokeWidth / 2
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(inset, inset)

        val total = categories.sumOf { it.amountInKurus }.toFloat()
        // -90f: açı 0 derece "saat 3" yönündedir; grafiği saat 12'den başlatmak için 90 derece geri alıyoruz.
        var startAngle = -90f
        categories.forEach { categoryTotal ->
            // Dilimin açısı = 360 derecenin kategori payı kadarı.
            val sweep = 360f * categoryTotal.amountInKurus / total
            // drawArc: yay çizer. useCenter = false: pasta dilimi değil sadece yay (halka için).
            // Stroke(width): boyamak yerine çizgi olarak çiz; kalın çizgi halka görünümünü verir.
            drawArc(
                color = categoryColor(categoryTotal.category),
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth),
            )
            startAngle += sweep
        }
    }
}

// Listedeki tek satır: [renkli nokta] Kategori adı ........ ₺1.500,00  %75
@Composable
private fun CategoryRow(categoryTotal: CategoryTotal) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Renkli nokta: boş bir Box'ı daire kırpıp (CircleShape) kategori rengiyle boyuyoruz.
        Box(
            modifier = Modifier
                .size(12.dp)
                .background(categoryColor(categoryTotal.category), CircleShape),
        )
        Spacer(Modifier.width(12.dp))
        // weight(1f): kalan boşluğun hepsini ada ver; tutar ve yüzde sağa yaslanır.
        Text(
            text = stringResource(categoryTotal.category.labelRes),
            modifier = Modifier.weight(1f),
        )
        Text(text = formatAmount(categoryTotal.amountInKurus))
        Spacer(Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.summary_percent, categoryTotal.percent),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
