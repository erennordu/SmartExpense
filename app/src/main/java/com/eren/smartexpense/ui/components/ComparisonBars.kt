/*
 * ComparisonBars.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   İki dönemi yan yana karşılaştıran yatay çubukların ortak çizimi:
 *     BarRow               -> bir satır: [etiket] [çubuk .......] [tutar]; ekran okuyucuya tek cümle okunur
 *     CompareBar           -> tek yatay çubuk (Canvas ile çizilir); dolu = "bu dönem", taralı = "karşılaştırılan dönem"
 *     barAmountDescription -> ekran okuyucunun okuyacağı tutar (gizliyken "Tutar gizli")
 *
 * Ne işe yarar:
 *   Çubuk satırı önce sadece Analiz ekranındaydı. Asistan ekranı da aynı çubukları cevap balonunun içinde
 *   göstereceği için kod buraya taşındı: iki ekranda çubuklar birebir aynı görünür ve davranır, aynı kod
 *   iki yerde kopyalanmaz. Tutarlar maskedAmount'tan geçtiği için göz ikonu burada da çalışır.
 *   Çubuk uzunlukları ortak ölçeğe (maxValue) göre çizilir; eksen 0'dan başlar, yani uzunluklar dürüsttür.
 *
 * Kullandığı dosyalar:
 *   - ui/components/AmountText.kt -> maskedAmount, LocalAmountsHidden (tutar gizleme)
 *   - ui/theme/Type.kt            -> AmountTextStyle (eşit genişlikli rakamlar)
 *   - res/values/strings.xml      -> amount_hidden_description
 *
 * Bu dosyayı kullananlar:
 *   - ui/summary/SummaryScreen.kt -> kategori çubukları ve gösterge (Legend)
 *   - ui/ask/AskScreen.kt         -> karşılaştırma cevabının altındaki iki çubuk
 */
package com.eren.smartexpense.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.theme.AmountTextStyle
import kotlin.math.max
import kotlin.math.min

// Ekran okuyucunun okuyacağı tutar: gizliyken "Tutar gizli" (nokta işaretlerini harf harf okumasın),
// değilse biçimli tutar.
@Composable
fun barAmountDescription(amountInKurus: Long): String =
    if (LocalAmountsHidden.current) stringResource(R.string.amount_hidden_description) else maskedAmount(amountInKurus)

// Bir çubuk satırı: [ay kısaltması] [çubuk .......] [tutar].
// clearAndSetSemantics: içindeki parçaların (kısa ad, tutar yazısı) kendi anlamlarını siler ve yerine tek bir
// açıklama koyar: ekran okuyucu "Kasım (geçen ay): ₺4.120,00" der (tam ay adı, hangi ay olduğu belli).
// Çubuk Canvas'ı zaten yazı içermiyor; tek cümleyle hem etiket hem değer okunur.
// widthIn(min = ...): yazı boyutu büyütülünce sütunlar genişleyebilir (sabit genişlik olsaydı yazı kesilirdi).
@Composable
fun BarRow(
    label: String,
    description: String,
    value: Long,
    maxValue: Long,
    color: Color,
    hatched: Boolean,
    // Etiket için üst genişlik: ay adları kısa olduğundan Analiz'de sınırsız (Unspecified); Asistan'da uzun
    // tarih aralığı etiketi çubuğu ezmesin diye sınır verilir ve etiket iki satıra kadar sarar.
    labelMaxWidth: Dp = Dp.Unspecified,
    // Verilirse etiket tam bu genişlikte olur (min/max yok): iki satır aynı sabit genişliği alırsa çubuk
    // izleri aynı uzunlukta olur ve iki çubuk ortak ölçekte dürüstçe karşılaştırılır (Asistan'da kullanılır).
    labelWidth: Dp = Dp.Unspecified,
) {
    Row(
        modifier = Modifier.clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (labelMaxWidth == Dp.Unspecified && labelWidth == Dp.Unspecified) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis,
            modifier = if (labelWidth != Dp.Unspecified) {
                Modifier.width(labelWidth)
            } else {
                Modifier.widthIn(min = 36.dp, max = labelMaxWidth)
            },
        )
        CompareBar(
            value = value, maxValue = maxValue, color = color, hatched = hatched,
            modifier = Modifier
                .weight(1f)
                .height(12.dp)
                .testTag("bar_track"),
        )
        Box(modifier = Modifier.widthIn(min = 88.dp), contentAlignment = Alignment.CenterEnd) {
            // maxLines = 1 + softWrap = false: tutar asla iki satıra bölünmez.
            Text(
                text = maskedAmount(value),
                style = MaterialTheme.typography.bodySmall.merge(AmountTextStyle),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

// Tek yatay çubuk. Canvas: üzerine serbestçe çizim yaptığımız boş tuval; içindeki kod DrawScope içinde çalışır
// (size = tuvalin boyutu). Çubuğun uzunluğu = tuval genişliği * değer / en büyük değer; eksen 0'dan başlar.
// Dolu çubuk: yuvarlak köşeli dikdörtgen. Taralı çubuk: aynı dikdörtgenin İÇİNE eğik çizgiler çizilir;
// çizgiler dikdörtgenin dışına taşmasın diye clipPath ile (kırpma yolu) dikdörtgen biçimine kırpılır,
// ardından ince bir çerçeve çizilir. Taramanın amacı: renk körü kullanıcı da iki ayı desenden ayırabilsin.
@Composable
fun CompareBar(
    value: Long,
    maxValue: Long,
    color: Color,
    hatched: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        if (value <= 0L) return@Canvas
        // Çok küçük değer görünmez olmasın: en az 2dp. min: tuvalden uzun olmasın.
        val barWidth = min(max(size.width * value / maxValue, 2.dp.toPx()), size.width)
        val corner = CornerRadius(4.dp.toPx())
        if (!hatched) {
            drawRoundRect(color = color, size = Size(barWidth, size.height), cornerRadius = corner)
        } else {
            val shape = Path().apply {
                addRoundRect(RoundRect(0f, 0f, barWidth, size.height, corner))
            }
            clipPath(shape) {
                // Her çizgi sol altta başlayıp yukarı sağa çıkar (yükseklik kadar yatay yol: 45 derece).
                var x = -size.height
                while (x < barWidth) {
                    drawLine(
                        // alpha 0,75: çizgiler çerçeveden biraz hafif olsun (mockup'taki gibi).
                        color = color.copy(alpha = 0.75f),
                        start = Offset(x, size.height),
                        end = Offset(x + size.height, 0f),
                        strokeWidth = 1.5.dp.toPx(),
                    )
                    x += 4.dp.toPx()
                }
            }
            // Stroke: içini boyamadan sadece kenar çizgisi. Çizgi yolun ORTASINA çizilir, yarısı dışa taşar.
            // Bu yüzden dikdörtgeni yarım kalınlık içeri çekiyoruz (topLeft + küçük size + küçük köşe yarıçapı)
            // ki çerçeve çubuğun sınırları içinde kalsın.
            val strokeWidth = 1.dp.toPx()
            val half = strokeWidth / 2
            drawRoundRect(
                color = color,
                topLeft = Offset(half, half),
                size = Size(max(barWidth - strokeWidth, 0f), size.height - strokeWidth),
                cornerRadius = CornerRadius(max(corner.x - half, 0f)),
                style = Stroke(width = strokeWidth),
            )
        }
    }
}
