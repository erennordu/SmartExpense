/*
 * ChangeChip.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Geçen aya göre değişimi gösteren küçük renkli etiket (çip):
 *     artış  -> "▲ ₺810,00 · %33" kırmızı zeminde
 *     azalış -> "▼ ₺660,00 · %25" yeşil zeminde
 *     aynı   -> "= ₺0,00" gri zeminde
 *   changeChipText: çipin yazısını kuran düz (Compose'suz) fonksiyon; ChangeChip: çipi çizen Composable.
 *
 * Ne işe yarar:
 *   Ana sayfa ve Analiz aynı çipi kullanır, böylece değişim her yerde aynı dille anlatılır.
 *   Renk tek başına yetmez (WCAG; renk körü kullanıcı kırmızıyı yeşilden ayıramayabilir): ok işareti (▲/▼)
 *   ve yazı da aynı bilgiyi taşır. Yazıyı kuran kısım ayrı bir fonksiyon olduğu için birim testiyle
 *   (ChangeChipTextTest) telefon açmadan denenebiliyor.
 *
 * Kullandığı dosyalar:
 *   - ui/components/AmountText.kt -> maskedAmount: tutar kısmı (gizliyse "•••• ₺");
 *                                    hiddenAmountDescription + spokenAs: gizliyken ekran okuyucu açıklaması
 *   - ui/theme/Theme.kt           -> MaterialTheme.extraColors (up/upContainer, down/downContainer)
 *   - res/values/strings_app.xml  -> change_percent_template ("%33" / "33%")
 *
 * Bu dosyayı kullananlar:
 *   - test/.../ui/components/ChangeChipTextTest.kt -> changeChipText'in birim testleri
 *   - ui/home/HomeScreen.kt       -> ay toplamının altındaki "geçen aya göre" çipi
 *   - ui/summary/SummaryScreen.kt -> kategori satırlarındaki çipler
 *   - (yüzde değeri ui/summary/MonthlySummary.kt'deki changePercent'ten gelir)
 */
package com.eren.smartexpense.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.theme.AmountTextStyle
import com.eren.smartexpense.ui.theme.extraColors
import java.util.Locale
import kotlin.math.absoluteValue

/**
 * Çipin yazısı. Örnekler: (81000, 33, "₺810,00", "%%%1$d") -> "▲ ₺810,00 · %33";
 * (-66000, null, "₺660,00", ...) -> "▼ ₺660,00"; (0, null, "₺0,00", ...) -> "= ₺0,00".
 * formattedAmount: farkın İŞARETSİZ, hazır yazılmış hali (işareti ok veriyor).
 * percent null ise (geçen ay 0) " · %" kısmı hiç yazılmaz.
 * percentTemplate: dile göre yüzde kalıbı (strings_app.xml'deki change_percent_template).
 */
fun changeChipText(
    differenceInKurus: Long,
    percent: Int?,
    formattedAmount: String,
    percentTemplate: String,
): String {
    val arrow = when {
        differenceInKurus > 0 -> "▲"
        differenceInKurus < 0 -> "▼"
        else -> "="
    }
    // String.format(Locale.ROOT, ...): kalıptaki %1$d yerine sayıyı koyar. Locale.ROOT: rakamlar her
    // telefonda 0-9 olsun (bazı dillerde başka rakam karakterleri çıkabilirdi).
    val percentPart = if (percent != null) {
        " · " + String.format(Locale.ROOT, percentTemplate, percent)
    } else {
        ""
    }
    return "$arrow $formattedAmount$percentPart"
}

/**
 * Değişim çipi. differenceInKurus: bu ay - geçen ay (artı = arttı). percent: changePercent'in sonucu.
 * suffix: çipin sonuna eklenen açıklama, ör. "Ekim'e göre" (null = yok).
 * Tutarlar gizliyse tutar kısmı "•••• ₺" olur; yüzde görünmeye devam eder (tutarı ele vermez).
 * Gizliyken ekran okuyucu noktaları değil "Tutar gizli" der (hiddenAmountDescription + spokenAs, AmountText.kt).
 */
@Composable
fun ChangeChip(
    differenceInKurus: Long,
    percent: Int?,
    modifier: Modifier = Modifier,
    suffix: String? = null,
) {
    val colors = MaterialTheme.extraColors
    // Renk çifti (yazı, zemin). Pair: iki değeri birlikte taşıyan hazır sınıf; "val (a, b) =" ile açılır.
    val (textColor, containerColor) = when {
        differenceInKurus > 0 -> colors.up to colors.upContainer
        differenceInKurus < 0 -> colors.down to colors.downContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceVariant
    }
    val text = changeChipText(
        differenceInKurus = differenceInKurus,
        percent = percent,
        formattedAmount = maskedAmount(differenceInKurus.absoluteValue),
        percentTemplate = stringResource(R.string.change_percent_template),
    )
    // suffix varsa araya bir boşluk koyup ekliyoruz: "▲ ₺300,00 · %2 Ekim'e göre".
    val fullText = if (suffix != null) "$text $suffix" else text
    Text(
        text = fullText,
        // Mockup'taki .badge: 8dp yuvarlak köşe, 8dp yan / 3dp üst-alt boşluk, 12sp kalın yazı.
        modifier = modifier
            .spokenAs(hiddenAmountDescription(fullText))
            .background(containerColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        color = textColor,
        style = MaterialTheme.typography.labelMedium.merge(AmountTextStyle),
        fontWeight = FontWeight.Bold,
    )
}
