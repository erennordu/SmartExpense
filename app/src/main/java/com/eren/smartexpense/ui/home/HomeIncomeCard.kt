/*
 * HomeIncomeCard.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfanın sol üst kutusu "💰 Gelir – Gider":
 *     Gelen (yeşil) · Giden (bu ayın harcama toplamı, 0'dan sayarak çıkar) · Kalan (eksiyse kırmızı) · "Ay sonu ~₺X"
 *   Hiç gelir girilmemişse sadece Giden ve "Gelir ekle" bağlantısı. Kutuya dokununca Gelirlerim açılır.
 *
 * Ne işe yarar:
 *   Kullanıcı ayın neresinde olduğunu tek bakışta görür: ne geldi, ne gitti, ay sonunda ne kalacak.
 *   Durumsuzdur: sayıları HomeUiState'ten (buildHomeUiState) alır, sadece çizer.
 *
 * Kullandığı dosyalar:
 *   - ui/home/HomeUiState.kt          -> incomeInKurus, totalInKurus, leftInKurus, endOfMonthEstimateInKurus, hasAnyIncome
 *   - ui/components/AmountText.kt     -> AmountText / maskedAmount (göz düğmesi gizlerse "•••• ₺")
 *   - res/values/strings_home_income.xml
 *
 * Bu dosyayı kullanan:
 *   - ui/home/HomeScreen.kt -> 2×2 ızgaranın sol üst kutusu
 */
package com.eren.smartexpense.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.components.AmountText
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.components.maskedAmount
import com.eren.smartexpense.ui.theme.extraColors
import kotlin.math.roundToLong

@Composable
fun HomeIncomeCard(uiState: HomeUiState, onOpenIncome: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .testTag("home_income_card")
            .clickable(role = Role.Button, onClick = onOpenIncome),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "💰 " + stringResource(R.string.home_income_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            if (uiState.hasAnyIncome) {
                AmountLine(R.string.home_income_in, uiState.incomeInKurus, MaterialTheme.extraColors.down, "home_income_in")
            }
            SpentLine(uiState.totalInKurus)
            if (uiState.hasAnyIncome) {
                // Kalan eksiyse kırmızı (bu uygulamada "up" = kırmızı), değilse normal yazı rengi.
                val leftColor = if (uiState.leftInKurus < 0) MaterialTheme.extraColors.up else Color.Unspecified
                AmountLine(R.string.home_income_left, uiState.leftInKurus, leftColor, "home_income_left", big = true)
                Text(
                    text = stringResource(R.string.home_income_estimate, maskedAmount(uiState.endOfMonthEstimateInKurus)),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (uiState.endOfMonthEstimateInKurus < 0) MaterialTheme.extraColors.up else MaterialTheme.extraColors.text2,
                    modifier = Modifier.testTag("home_income_estimate"),
                )
            } else {
                TextButton(onClick = onOpenIncome, modifier = Modifier.testTag("home_income_add")) {
                    Text(stringResource(R.string.home_income_add))
                }
            }
        }
    }
}

// Bir satır: solda etiket ("Gelen"), sağda tutar.
@Composable
private fun AmountLine(labelRes: Int, amountInKurus: Long, color: Color, tag: String, big: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.extraColors.text2,
            modifier = Modifier.weight(1f),
        )
        AmountText(
            amountInKurus = amountInKurus,
            style = if (big) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.testTag(tag),
        )
    }
}

// "Giden": bu ayın harcama toplamı. İlk açılışta 0'dan gerçek değere ~600 ms'de sayarak çıkar
// (eski toplam kartındaki animasyonun aynısı). Gizliyken ya da animasyon bitince tam gerçek değer yazılır.
@Composable
private fun SpentLine(totalInKurus: Long) {
    val hidden = LocalAmountsHidden.current
    val target = totalInKurus.toFloat()
    val animated = remember { Animatable(0f) }
    LaunchedEffect(target) {
        animated.animateTo(target, tween(durationMillis = 600, easing = FastOutSlowInEasing))
    }
    val shown = if (hidden || animated.value == target) totalInKurus else animated.value.roundToLong()
    AmountLine(R.string.home_income_out, shown, Color.Unspecified, "home_income_out")
}
