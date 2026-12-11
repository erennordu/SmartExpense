/*
 * HomeBudgetCard.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfanın sağ üst kutusu "🎯 Bütçe": bütçe varsa doluluk çubuğu, "Bütçe ₺X · %85 kullanıldı" ve
 *   "₺Y kaldı" / "₺Z aştın"; bütçe yoksa "Bütçe belirle". Dokununca bütçe penceresi (BudgetDialog) açılır.
 *
 * Ne işe yarar:
 *   Eski büyük toplam kartının bütçe kısmı; 2×2 ızgarada kendi kutusuna taşındı.
 *
 * Kullandığı dosyalar:
 *   - ui/home/HomeUiState.kt -> budgetProgress, BudgetProgress
 *   - ui/home/HomeScreen.kt  -> BudgetDialog (Ayarlar sayfası da kullanır)
 *   - ui/components/AmountText.kt -> maskedAmount, hiddenAmountDescription, spokenAs
 *
 * Bu dosyayı kullanan:
 *   - ui/home/HomeScreen.kt -> 2×2 ızgaranın sağ üst kutusu
 */
package com.eren.smartexpense.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.components.hiddenAmountDescription
import com.eren.smartexpense.ui.components.maskedAmount
import com.eren.smartexpense.ui.components.spokenAs
import com.eren.smartexpense.ui.theme.extraColors
import com.eren.smartexpense.ui.util.formatAmountForInput

@Composable
fun HomeBudgetCard(uiState: HomeUiState, onSaveBudget: (Long?) -> Unit, modifier: Modifier = Modifier) {
    // Bütçe penceresi açık mı? rememberSaveable: telefon yan çevrilince pencere kapanmasın.
    var showBudgetDialog by rememberSaveable { mutableStateOf(false) }
    val progress = budgetProgress(uiState.totalInKurus, uiState.budgetInKurus)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.testTag("home_budget_card"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                text = "🎯 " + stringResource(R.string.home_budget_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            if (progress == null) {
                TextButton(onClick = { showBudgetDialog = true }, modifier = Modifier.padding(top = 4.dp)) {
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
            // Tutarlar gizliyken kutuyu mevcut bütçeyle doldurmuyoruz: gizli tutar pencerede okunmasın.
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
            // Gizli tutar kuralı gelir için de geçerli: tutarlar gizliyse gelir ipucu gösterilmez.
            monthlyIncomeInKurus = if (uiState.amountsHidden) null else uiState.monthlyIncomeInKurus,
        )
    }
}

// Bütçe çubuğu ve altındaki iki yazı (dar kutuya sığsın diye alt alta). Bütün alan dokunulabilir.
@Composable
private fun BudgetBar(progress: BudgetProgress, budgetInKurus: Long, onClick: () -> Unit) {
    val up = MaterialTheme.extraColors.up
    // Aşıldıysa çubuk tam dolu ve kırmızı; değilse temanın ana rengi.
    val barColor = if (progress.isOver) up else MaterialTheme.colorScheme.primary
    // Çubuk doluluğu 0'dan hedef orana 700 ms'de kayar.
    val animatedFraction = remember { Animatable(0f) }
    LaunchedEffect(progress.fraction) {
        animatedFraction.animateTo(progress.fraction, tween(durationMillis = 700, easing = FastOutSlowInEasing))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(top = 10.dp, bottom = 4.dp),
    ) {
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
        val summaryText = stringResource(R.string.home_budget_summary, maskedAmount(budgetInKurus), progress.percentUsed)
        Text(
            text = summaryText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.extraColors.text2,
            modifier = Modifier.padding(top = 6.dp).spokenAs(hiddenAmountDescription(summaryText)),
        )
        // Aşıldıysa "Z aştın" (kırmızı); değilse "Y kaldı". Kalan hiç eksi yazılmaz.
        val sideText = if (progress.isOver) {
            stringResource(R.string.home_budget_over, maskedAmount(progress.overInKurus))
        } else {
            stringResource(R.string.home_budget_left, maskedAmount(progress.leftInKurus))
        }
        Text(
            text = sideText,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = if (progress.isOver) up else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 2.dp).spokenAs(hiddenAmountDescription(sideText)),
        )
    }
}
