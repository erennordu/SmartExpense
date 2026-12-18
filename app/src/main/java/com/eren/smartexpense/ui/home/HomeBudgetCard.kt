/*
 * HomeBudgetCard.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfanın üst satırındaki "🎯 Bütçe" kutusu: büyük "%20", altında doluluk çubuğu, en altta
 *   "₺799 kaldı" / "₺X aştın"; bütçe yoksa "Bütçe belirle" (BudgetDialog). Bir kategori sınıra yaklaştıysa
 *   ya da aştıysa tek satır uyarı. Kutuya dokununca Bütçe sayfası (ui/budget/BudgetScreen.kt) açılır.
 *   Bütçe aşılmışsa başlığın yanında sarı nokta • çıkar (isBudgetUrgent). Kapalıyken yalnız başlık kalır.
 *
 * Ne işe yarar:
 *   Eski büyük toplam kartının bütçe kısmı; ana sayfada kendi kutusu.
 *
 * Kullandığı dosyalar:
 *   - ui/home/HomeCardParts.kt -> HomeCardShell (iskelet, aç/kapa, sarı nokta)
 *   - ui/home/HomeRules.kt -> isBudgetUrgent
 *   - ui/budget/BudgetUiState.kt -> CategoryLimit, LimitStatus (kategori uyarısı)
 *   - ui/home/HomeUiState.kt -> budgetProgress, BudgetProgress
 *   - ui/home/HomeScreen.kt  -> BudgetDialog (Ayarlar sayfası da kullanır)
 *   - ui/components/AmountText.kt -> maskedAmount, hiddenAmountDescription, spokenAs
 *
 * Bu dosyayı kullanan:
 *   - ui/home/HomeScreen.kt -> üst satırın sağ kutusu
 */
package com.eren.smartexpense.ui.home

import com.eren.smartexpense.ui.components.AppIcons
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.budget.CategoryLimit
import com.eren.smartexpense.ui.budget.LimitStatus
import com.eren.smartexpense.ui.components.hiddenAmountDescription
import com.eren.smartexpense.ui.components.icon
import com.eren.smartexpense.ui.components.maskedAmount
import com.eren.smartexpense.ui.components.spokenAs
import com.eren.smartexpense.ui.theme.extraColors

@Composable
fun HomeBudgetCard(
    uiState: HomeUiState,
    onSaveBudget: (Long?) -> Unit,
    onOpenBudget: () -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean = true,
    toggle: (@Composable () -> Unit)? = null,
) {
    // Bütçe penceresi açık mı? rememberSaveable: telefon yan çevrilince pencere kapanmasın.
    var showBudgetDialog by rememberSaveable { mutableStateOf(false) }
    val progress = budgetProgress(uiState.totalInKurus, uiState.budgetInKurus)

    HomeCardShell(
        tag = "home_budget_card",
        icon = AppIcons.Target,
        title = stringResource(R.string.home_budget_title),
        // Toplam bütçe ya da bir kategori sınırı aşıldıysa sarı nokta (kutu kapalıyken de görünür).
        urgent = isBudgetUrgent(uiState.totalInKurus, uiState.budgetInKurus) || uiState.limitWarning?.status == LimitStatus.OVER,
        expanded = expanded,
        onClick = onOpenBudget,
        modifier = modifier,
        toggle = toggle,
    ) {
        if (progress == null) {
            TextButton(onClick = { showBudgetDialog = true }) {
                Text(stringResource(R.string.home_budget_set))
            }
        } else {
            // Çubuk tek parça olarak kayıp solar: yüzde + çubuk + yazı birlikte.
            BudgetBar(progress = progress)
        }
        uiState.limitWarning?.let { LimitWarningLine(it) }
    }

    // Bütçe yokken "Bütçe belirle": sayfaya gitmeden tutarı hemen yazdırır. Bütçe varken değişiklik Bütçe sayfasında yapılır.
    if (showBudgetDialog) {
        BudgetDialog(
            initialText = "",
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

// "Ulaşım sınırı aşıldı" (kırmızı) / "Yeme-İçme sınırına yaklaştın" (sarı). Kural: ui/budget/BudgetUiState.kt -> limitToWarn.
@Composable
private fun LimitWarningLine(limit: CategoryLimit) {
    val over = limit.status == LimitStatus.OVER
    val color = if (over) MaterialTheme.extraColors.up else MaterialTheme.extraColors.warn
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("home_limit_warning")) {
        Icon(limit.category.icon(), contentDescription = null, tint = color, modifier = Modifier.padding(end = 4.dp).size(15.dp))
        Text(
            text = stringResource(if (over) R.string.home_limit_over else R.string.home_limit_near, stringResource(limit.category.labelRes)),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
    }
}

// Büyük yüzde, çubuk ve "kaldı / aştın" yazısı (dar kutuya sığsın diye alt alta). Bütün alan dokunulabilir.
@Composable
private fun BudgetBar(progress: BudgetProgress, modifier: Modifier = Modifier) {
    val up = MaterialTheme.extraColors.up
    // Aşıldıysa çubuk tam dolu ve kırmızı; değilse temanın ana rengi.
    val barColor = if (progress.isOver) up else MaterialTheme.colorScheme.primary
    // Çubuk doluluğu 0'dan hedef orana 700 ms'de kayar.
    val animatedFraction = remember { Animatable(0f) }
    LaunchedEffect(progress.fraction) {
        animatedFraction.animateTo(progress.fraction, tween(durationMillis = 700, easing = FastOutSlowInEasing))
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
    ) {
        Text(
            text = stringResource(R.string.home_budget_percent, progress.percentUsed),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = if (progress.isOver) up else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("home_budget_percent"),
        )
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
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
            modifier = Modifier.padding(top = 6.dp).spokenAs(hiddenAmountDescription(sideText)),
        )
    }
}
