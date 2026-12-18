/*
 * BudgetScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Bütçe sayfasını çizer (ana sayfadaki Bütçe kutusuna dokununca açılır):
 *     BudgetRoute    -> ViewModel'i bağlar
 *     BudgetScreen   -> üstte toplam bütçe kartı, altında "Kategori sınırları" ve "Sınırı olmayanlar"
 *     TotalCard      -> "₺5.780 / ₺8.000", çubuk, kalan; dokununca BudgetDialog açılır
 *     LimitRow       -> sınırı olan kategori: çubuk + "₺150 kaldı" / "Sınıra yaklaştın" / "₺150 aştın"
 *     UnlimitedRow   -> sınırı olmayan kategori ve "Sınır koy +"
 *
 * Ne işe yarar:
 *   Kullanıcı bütçesinin hangi kategoride zorlandığını ay bitmeden görür. Screen durumsuzdur: sayıları hazır
 *   alır, o yüzden sahte veriyle test edilebilir (BudgetScreenTest).
 *
 * Kullandığı dosyalar:
 *   - ui/budget/BudgetViewModel.kt, BudgetUiState.kt -> veri ve kurallar
 *   - ui/budget/CategoryLimitSheet.kt -> kategoriye dokununca alttan açılan sınır penceresi
 *   - ui/home/HomeScreen.kt -> BudgetDialog (toplam bütçe; Ayarlar'dakiyle aynı pencere)
 *   - ui/components -> SubPageScaffold (başlık + geri), CategoryIcon / categoryColor, LocalAmountsHidden
 *
 * Bu dosyayı kullanan:
 *   - MainActivity.kt -> Routes.BUDGET
 */
package com.eren.smartexpense.ui.budget

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.ui.components.AppIcons
import com.eren.smartexpense.ui.components.CategoryIcon
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.components.SubPageScaffold
import com.eren.smartexpense.ui.subscriptions.rememberAskNotificationPermissionOnce
import com.eren.smartexpense.ui.components.categoryColor
import com.eren.smartexpense.ui.components.hiddenAmountDescription
import com.eren.smartexpense.ui.components.maskedAmountShort
import com.eren.smartexpense.ui.components.spokenAs
import com.eren.smartexpense.ui.home.BudgetDialog
import com.eren.smartexpense.ui.home.budgetProgress
import com.eren.smartexpense.ui.theme.AmountTextStyle
import com.eren.smartexpense.ui.theme.extraColors
import com.eren.smartexpense.ui.util.formatAmountForInput

@Composable
fun BudgetRoute(onBack: () -> Unit) {
    val viewModel: BudgetViewModel = viewModel(factory = BudgetViewModel.Factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Sınır uyarısı bildirimi gidebilsin diye izin bir kez sorulur (daha önce sorulduysa bir şey yapmaz).
    val askNotificationPermission = rememberAskNotificationPermissionOnce()
    BudgetScreen(
        state = state,
        onSaveBudget = { kurus ->
            viewModel.setBudget(kurus)
            if (kurus != null) askNotificationPermission()
        },
        onSaveLimit = { category, kurus ->
            viewModel.setLimit(category, kurus)
            if (kurus != null) askNotificationPermission()
        },
        onBack = onBack,
    )
}

// state null: veriler henüz gelmedi, sadece başlık görünür.
@Composable
fun BudgetScreen(
    state: BudgetUiState?,
    onSaveBudget: (Long?) -> Unit,
    onSaveLimit: (Category, Long?) -> Unit,
    onBack: () -> Unit,
) {
    var showBudgetDialog by rememberSaveable { mutableStateOf(false) }
    // Sınır penceresi hangi kategori için açık? null = kapalı.
    var editing by rememberSaveable { mutableStateOf<Category?>(null) }
    val hidden = LocalAmountsHidden.current

    SubPageScaffold(title = stringResource(R.string.budget_title), onBack = onBack) { padding ->
        if (state == null) return@SubPageScaffold
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).testTag("budget_list"),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item { TotalCard(state, onClick = { showBudgetDialog = true }) }
            if (state.limits.isNotEmpty()) {
                item { SectionLabel(stringResource(R.string.budget_section_limits)) }
                if (state.limitsExceedBudget) {
                    item {
                        Text(
                            text = stringResource(R.string.budget_limits_exceed, maskedAmountShort(state.limitSumInKurus)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.extraColors.warn,
                            modifier = Modifier.padding(horizontal = 16.dp).testTag("budget_limits_exceed"),
                        )
                    }
                }
                // key: sıralama değişince satırlar karışmasın, aynı kategori aynı satır sayılsın.
                items(state.limits, key = { it.category.name }) { LimitRow(it, onClick = { editing = it.category }) }
            }
            item {
                SectionLabel(
                    stringResource(if (state.limits.isEmpty()) R.string.budget_section_start else R.string.budget_section_unlimited),
                )
            }
            items(state.unlimited, key = { it.category.name }) { UnlimitedRow(it, onClick = { editing = it.category }) }
        }
    }

    if (state == null) return
    if (showBudgetDialog) {
        val budget = state.budgetInKurus
        BudgetDialog(
            // Tutarlar gizliyken kutu boş açılır: gizli tutar pencerede okunmasın.
            initialText = if (budget != null && !hidden) formatAmountForInput(budget) else "",
            hasBudget = budget != null,
            onSave = {
                onSaveBudget(it)
                showBudgetDialog = false
            },
            onDismiss = { showBudgetDialog = false },
            monthlyIncomeInKurus = if (hidden) null else state.monthlyIncomeInKurus,
        )
    }
    editing?.let { category ->
        CategoryLimitSheet(
            category = category,
            currentLimitInKurus = state.limits.firstOrNull { it.category == category }?.limitInKurus,
            previousInKurus = state.previousSpending[category] ?: 0L,
            amountsHidden = hidden,
            onSave = {
                onSaveLimit(category, it)
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.extraColors.text2,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
    )
}

@Composable
private fun TotalCard(state: BudgetUiState, onClick: () -> Unit) {
    val progress = budgetProgress(state.totalInKurus, state.budgetInKurus)
    val up = MaterialTheme.extraColors.up
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("budget_total_card"),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.budget_total_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.extraColors.text2,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    AppIcons.Pencil,
                    contentDescription = stringResource(R.string.budget_edit_total),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            SpentOfLimit(state.totalInKurus, state.budgetInKurus, MaterialTheme.typography.headlineSmall, MaterialTheme.typography.titleMedium)
            if (progress == null) {
                Text(
                    text = stringResource(R.string.home_budget_set),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                ProgressBar(progress.fraction, if (progress.isOver) up else MaterialTheme.colorScheme.primary)
                ProgressCaption(
                    text = if (progress.isOver) {
                        stringResource(R.string.home_budget_over, maskedAmountShort(progress.overInKurus))
                    } else {
                        stringResource(R.string.home_budget_left, maskedAmountShort(progress.leftInKurus))
                    },
                    percent = progress.percentUsed,
                    color = if (progress.isOver) up else MaterialTheme.colorScheme.onSurface,
                    bold = true,
                )
            }
        }
    }
}

@Composable
private fun LimitRow(limit: CategoryLimit, onClick: () -> Unit) {
    val progress = limit.progress
    // Durum hem renkle hem yazıyla anlatılır: renkleri ayırt edemeyen kullanıcı yazıdan anlar.
    val (barColor, textColor) = when (limit.status) {
        LimitStatus.OVER -> MaterialTheme.extraColors.up to MaterialTheme.extraColors.up
        LimitStatus.NEAR -> MaterialTheme.extraColors.warn to MaterialTheme.extraColors.warn
        LimitStatus.OK -> categoryColor(limit.category) to MaterialTheme.extraColors.text2
    }
    val caption = when (limit.status) {
        LimitStatus.OVER -> stringResource(R.string.home_budget_over, maskedAmountShort(progress.overInKurus))
        LimitStatus.NEAR -> stringResource(R.string.budget_near_limit, maskedAmountShort(progress.leftInKurus))
        LimitStatus.OK -> stringResource(R.string.home_budget_left, maskedAmountShort(progress.leftInKurus))
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("budget_limit_${limit.category.name}")
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        CategoryIcon(limit.category, size = 40.dp)
        Column(modifier = Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(limit.category.labelRes),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                SpentOfLimit(limit.spentInKurus, limit.limitInKurus, MaterialTheme.typography.bodyMedium)
            }
            ProgressBar(progress.fraction, barColor)
            ProgressCaption(caption, progress.percentUsed, textColor, bold = limit.status != LimitStatus.OK)
        }
    }
}

@Composable
private fun UnlimitedRow(item: UnlimitedCategory, onClick: () -> Unit) {
    val subtitle = if (item.spentInKurus > 0) {
        stringResource(R.string.budget_spent_this_month, maskedAmountShort(item.spentInKurus))
    } else {
        stringResource(R.string.budget_nothing_spent)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("budget_unlimited_${item.category.name}")
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        CategoryIcon(item.category, size = 40.dp)
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(stringResource(item.category.labelRes), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.extraColors.text2,
                modifier = Modifier.spokenAs(hiddenAmountDescription(subtitle)),
            )
        }
        Text(
            text = stringResource(R.string.budget_add_limit),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

// "₺1.650 / ₺1.500": harcanan kalın, sınır soluk. limit null ise yalnız harcanan yazılır.
@Composable
private fun SpentOfLimit(spentInKurus: Long, limitInKurus: Long?, style: TextStyle, limitStyle: TextStyle = style) {
    val spent = maskedAmountShort(spentInKurus)
    val limit = if (limitInKurus != null) " / " + maskedAmountShort(limitInKurus) else ""
    val limitSpan = SpanStyle(color = MaterialTheme.extraColors.text2, fontSize = limitStyle.fontSize)
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(spent) }
            withStyle(limitSpan) { append(limit) }
        },
        style = style.merge(AmountTextStyle),
        modifier = Modifier.spokenAs(hiddenAmountDescription(spent + limit)),
    )
}

@Composable
private fun ProgressBar(fraction: Float, color: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Box(modifier = Modifier.fillMaxWidth(fraction).fillMaxHeight().background(color))
    }
}

@Composable
private fun ProgressCaption(text: String, percent: Int, color: Color, bold: Boolean) {
    Row {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.SemiBold else null,
            color = color,
            modifier = Modifier.weight(1f).spokenAs(hiddenAmountDescription(text)),
        )
        Text(
            text = stringResource(R.string.home_budget_percent, percent),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.extraColors.text2,
        )
    }
}
