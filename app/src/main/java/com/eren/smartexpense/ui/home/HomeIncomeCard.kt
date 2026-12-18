/*
 * HomeIncomeCard.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfanın üst satırındaki "💰 Gelir – Gider" kutusu:
 *     büyük sayı Kalan (eksiyse kırmızı); altında küçük satır "+₺36.500  −₺201" (Gelen yeşil);
 *     "Ay sonu ~₺X" yalnız tahmin Kalan'dan farklıysa (shouldShowEndOfMonth).
 *   Hiç gelir girilmemişse Giden ve "Gelir ekle" bağlantısı. Kutuya dokununca Gelirlerim açılır.
 *   Kapalıyken yalnız "💰 Gelir – Gider" başlığı kalır (HomeCardShell).
 *
 * Ne işe yarar:
 *   Kullanıcı ayın neresinde olduğunu tek bakışta görür: ne geldi, ne gitti, ay sonunda ne kalacak.
 *   Durumsuzdur: sayıları HomeUiState'ten (buildHomeUiState) alır, sadece çizer.
 *
 * Kullandığı dosyalar:
 *   - ui/home/HomeCardParts.kt        -> HomeCardShell (iskelet, aç/kapa)
 *   - ui/home/HomeRules.kt            -> shouldShowEndOfMonth
 *   - ui/home/HomeUiState.kt          -> incomeInKurus, totalInKurus, leftInKurus, endOfMonthEstimateInKurus, hasAnyIncome
 *   - ui/components/AmountText.kt     -> AmountText / maskedAmount (göz düğmesi gizlerse "•••• ₺")
 *   - res/values/strings_home_income.xml
 *
 * Bu dosyayı kullanan:
 *   - ui/home/HomeScreen.kt -> üst satırın sol kutusu
 */
package com.eren.smartexpense.ui.home

import com.eren.smartexpense.ui.components.AppIcons
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.components.AmountText
import com.eren.smartexpense.ui.components.hiddenAmountDescription
import com.eren.smartexpense.ui.components.maskedAmount
import com.eren.smartexpense.ui.components.spokenAs
import com.eren.smartexpense.ui.theme.extraColors

// expanded: ayrıntılar açık mı. Kapalıyken kutuya dokunmak da Gelirlerim'i açar (onOpenIncome).
@Composable
fun HomeIncomeCard(
    uiState: HomeUiState,
    onOpenIncome: () -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean = true,
    toggle: (@Composable () -> Unit)? = null,
) {
    HomeCardShell(
        tag = "home_income_card",
        icon = AppIcons.Wallet,
        title = stringResource(R.string.home_income_title),
        urgent = false, // Gelir – Gider kutusunun sarı noktası yok
        expanded = expanded,
        onClick = onOpenIncome,
        modifier = modifier,
        toggle = toggle,
    ) {
        // Açıkken kutunun içi de dokunulabilir: Gelirlerim'e gider.
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (uiState.hasAnyIncome) {
                val showEstimate = shouldShowEndOfMonth(uiState.leftInKurus, uiState.endOfMonthEstimateInKurus)
                // Büyük sayı: Kalan. Eksiyse kırmızı (bu uygulamada "up" = kırmızı).
                val leftColor = if (uiState.leftInKurus < 0) MaterialTheme.extraColors.up else Color.Unspecified
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.home_income_left),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.extraColors.text2,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(end = 6.dp),
                    )
                    AmountText(
                        amountInKurus = uiState.leftInKurus,
                        // Etiketten kalan yerin tamamı tutarın; sağa yaslı, sığmazsa küçülür.
                        style = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.End),
                        autoSize = shrinkToFit(MaterialTheme.typography.titleLarge, min = 12.sp),
                        fontWeight = FontWeight.Bold,
                        color = leftColor,
                        modifier = Modifier.weight(1f).testTag("home_income_left"),
                    )
                }
                // Küçük satır: "+₺36.500  −₺201"; Gelen yeşil (bu kutuya özel tek yeşil).
                // FlowRow: iki tutar yan yana sığmazsa ikincisi bütün olarak alt satıra iner (eksi işareti tutardan kopmaz).
                val inText = "+" + maskedAmount(uiState.incomeInKurus)
                val outText = "−" + maskedAmount(uiState.totalInKurus)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("home_income_line"),
                ) {
                    // spokenAs: tutar gizliyken ekran okuyucu noktaları değil "Tutar gizli" der.
                    Text(
                        text = inText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.extraColors.down,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.spokenAs(hiddenAmountDescription(inText)),
                    )
                    Text(
                        text = outText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.extraColors.text2,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.spokenAs(hiddenAmountDescription(outText)),
                    )
                }
                if (showEstimate) {
                    Text(
                        text = stringResource(R.string.home_income_estimate, maskedAmount(uiState.endOfMonthEstimateInKurus)),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uiState.endOfMonthEstimateInKurus < 0) MaterialTheme.extraColors.up else MaterialTheme.extraColors.text2,
                        modifier = Modifier.testTag("home_income_estimate"),
                    )
                }
            } else {
                // Gelir yok: sadece Giden ve "Gelir ekle".
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.home_income_out),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.extraColors.text2,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(end = 6.dp),
                    )
                    AmountText(
                        amountInKurus = uiState.totalInKurus,
                        // Etiketten kalan yerin tamamı tutarın; sağa yaslı, sığmazsa küçülür.
                        style = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.End),
                        autoSize = shrinkToFit(MaterialTheme.typography.titleLarge, min = 12.sp),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f).testTag("home_income_out"),
                    )
                }
                TextButton(onClick = onOpenIncome, modifier = Modifier.testTag("home_income_add")) {
                    Text(stringResource(R.string.home_income_add))
                }
            }
        }
    }
}
