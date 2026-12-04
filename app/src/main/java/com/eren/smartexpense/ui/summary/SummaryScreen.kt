/*
 * SummaryScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Aylık özet ekranını çizer:
 *     - üstte "Özet" başlıklı çubuk ve geri oku
 *     - ay satırı:  <  Aralık 2026  >   (oklarla ay değiştirme; gelecek aya ok kapalı)
 *     - "Toplam: ₺2.000,00" ve altında "Geçen aya göre +₺320,00 ↑" (iki ayın ikisi de boşsa yok)
 *     - bu ay harcama varsa kategorilere göre halka grafik; yoksa halka yerine "Bu ay harcama yok"
 *     - altında her kategori için satır: renkli nokta, kategori adı, tutar, yüzde ve geçen aya göre
 *       fark ("+₺500,00 ↑", "−₺80,00 ↓" ya da yeni kategoriyse "Yeni"). Geçen ay harcaması olup bu ay
 *       olmayan kategoriler de ₺0,00 ve düşüşle listelenir. İki ay da boşsa sadece "Bu ay harcama yok".
 *
 * Ne işe yarar:
 *   MVVM'deki "UI" katmanı. Bütün içerik tek bir kaydırılabilir listede (LazyColumn): yatay ekranda ya da
 *   büyük yazı boyutunda da kategori satırlarına kaydırarak ulaşılır. Sadece çizer; hesap yapmaz, gezinmez, ayı kendisi değiştirmez.
 *   Ne gösterileceği SummaryUiState'ten gelir; oklara basılınca onPreviousMonth / onNextMonth ile
 *   sadece "basıldı" diye haber verir. Bu sayede aynı ekran sahte veriyle (testte, Preview'da)
 *   da gerçek veriyle de çalışır.
 *
 * İçindeki parçalar:
 *   - SummaryScreen -> ekranın tamamı (dışarıdan çağrılan bu)
 *   - MonthSelector -> "<  Aralık 2026  >" satırı
 *   - DonutChart    -> Canvas ile çizilen halka grafik
 *   - CategoryRow   -> listedeki tek satır
 *   - differenceText / differenceColor -> farkın yazısı ("+₺500,00 ↑") ve rengi (artış kırmızı, azalış yeşil)
 *
 * Kullandığı dosyalar:
 *   - ui/summary/SummaryViewModel.kt -> SummaryUiState (ekrana gelen paket)
 *   - ui/summary/MonthlySummary.kt   -> CategoryTotal / MonthlySummary tipleri
 *   - ui/summary/CategoryColors.kt   -> categoryColor: dilim ve nokta renkleri
 *   - data/model/Category.kt         -> category.labelRes (kategori adı)
 *   - ui/theme/Color.kt              -> SavingsGreenLight / SavingsGreenDark: "harcama azaldı" yeşili
 *   - ui/util/Formatters.kt          -> formatAmount (para), formatMonthYear (ay başlığı),
 *                                       formatDifference (işaretli fark)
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
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.theme.SavingsGreenDark
import com.eren.smartexpense.ui.theme.SavingsGreenLight
import com.eren.smartexpense.ui.util.formatDifference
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
        // Bütün içerik TEK bir LazyColumn: ay satırı, toplam, grafik ve kategori satırları birlikte kayar.
        // Üstteki parçalar ayrı, kaydırılmayan bir Column'da olsaydı, yatay ekranda ya da büyük yazı
        // boyutunda alanın tamamını onlar kaplar, liste ise sıfır yükseklik alıp görünmez olurdu.
        // item { }: listeye tek bir parça ekler. items(liste): listedeki her eleman için bir parça ekler.
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                MonthSelector(
                    month = summary.month,
                    canGoNext = uiState.canGoNext,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                )
            }
            item {
                Text(
                    text = stringResource(R.string.summary_total, formatAmount(summary.totalInKurus)),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            // Yükleniyorken "harcama yok" demiyoruz (HomeScreen'deki aynı kural): veritabanı henüz cevap vermedi.
            if (!uiState.isLoading) {
                // İki ay da boşsa karşılaştıracak bir şey yok: sadece "Bu ay harcama yok".
                // (Boş olmayan bir ay varsa liste de dolu olur; bu yüzden categories.isEmpty() bunu anlatıyor.)
                if (summary.categories.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.summary_empty),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(top = 32.dp),
                        )
                    }
                } else {
                    // "Geçen aya göre ..." satırı: toplamın hemen altında, farkın rengiyle.
                    // item { } bir @Composable kapsamı olduğu için differenceText / differenceColor burada çağrılabilir.
                    item {
                        val totalDifference = summary.totalDifferenceInKurus
                        Text(
                            text = stringResource(
                                R.string.summary_compare,
                                differenceText(totalDifference),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = differenceColor(totalDifference),
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    item {
                        if (summary.totalInKurus > 0) {
                            DonutChart(
                                categories = summary.categories,
                                modifier = Modifier
                                    .padding(vertical = 16.dp)
                                    .size(200.dp),
                            )
                        } else {
                            // Bu ay harcama yok ama geçen ay var: halka çizilecek dilim yok, onun yerine yazı.
                            // Liste (geçen ay harcanan kategoriler, ₺0,00 ve düşüşle) yine de altta görünür.
                            Text(
                                text = stringResource(R.string.summary_empty),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(vertical = 16.dp),
                            )
                        }
                    }
                    items(summary.categories, key = { it.category }) { categoryTotal ->
                        CategoryRow(categoryTotal)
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

        // Dilim çizmek için sadece bu ay harcaması olan kategoriler: listede sadece geçen ay harcanmış
        // (tutarı 0) kategoriler de olabilir, onlara 0 derecelik dilim çizmenin anlamı yok.
        val slices = categories.filter { it.amountInKurus > 0 }
        val total = slices.sumOf { it.amountInKurus }.toFloat()
        // -90f: açı 0 derece "saat 3" yönündedir; grafiği saat 12'den başlatmak için 90 derece geri alıyoruz.
        var startAngle = -90f
        slices.forEach { categoryTotal ->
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

// Listedeki tek satır:
//   [renkli nokta] Kategori adı ........ ₺1.500,00  %75
//                                        +₺500,00 ↑      (yeni kategoriyse "Yeni")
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
        // Column: sağ tarafta iki satır üst üste; horizontalAlignment = End ile ikisi de sağa hizalı.
        Column(horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = formatAmount(categoryTotal.amountInKurus))
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.summary_percent, categoryTotal.percent),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            // Yeni kategoride "yüzde kaç arttı" anlamsız (geçen ay 0); "Yeni" yazıp nötr renk kullanıyoruz.
            if (categoryTotal.isNew) {
                Text(
                    text = stringResource(R.string.summary_new),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = differenceText(categoryTotal.differenceInKurus),
                    style = MaterialTheme.typography.bodySmall,
                    color = differenceColor(categoryTotal.differenceInKurus),
                )
            }
        }
    }
}

// Farkın yazısı: artışta "+₺500,00 ↑", azalışta "−₺80,00 ↓", değişmediyse oksuz "₺0,00".
// Oklar ve biçim strings.xml'de (summary_difference_up / _down); koda yazı gömmüyoruz.
// @Composable: stringResource çağırdığı için bu da bir Composable (Compose'un içinden çağrılmalı).
@Composable
private fun differenceText(differenceInKurus: Long): String {
    val formatted = formatDifference(differenceInKurus)
    return when {
        differenceInKurus > 0 -> stringResource(R.string.summary_difference_up, formatted)
        differenceInKurus < 0 -> stringResource(R.string.summary_difference_down, formatted)
        else -> formatted
    }
}

// Farkın rengi: harcama artışı kötü haber (kırmızı = error), azalışı iyi haber (yeşil), değişmeme nötr.
// isSystemInDarkTheme(): telefon şu an koyu temada mı? Yeşilin iki tonu var (Color.kt): koyu zeminde
// açık yeşil, açık zeminde koyu yeşil okunur; hangisini kullanacağımızı buna bakarak seçiyoruz.
@Composable
private fun differenceColor(differenceInKurus: Long): Color = when {
    differenceInKurus > 0 -> MaterialTheme.colorScheme.error
    differenceInKurus < 0 -> if (isSystemInDarkTheme()) SavingsGreenDark else SavingsGreenLight
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}
