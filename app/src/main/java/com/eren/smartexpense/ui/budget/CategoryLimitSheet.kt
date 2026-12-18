/*
 * CategoryLimitSheet.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Bir kategorinin aylık sınırını yazdığın, alttan açılan pencere: tutar kutusu, geçen aya göre üç öneri,
 *   Kaydet ve (sınır varsa) "Sınırı kaldır".
 *
 * Ne işe yarar:
 *   Kullanıcı "ne kadar yazmalıyım?" diye düşünmesin: geçen ay ne harcadığını görür, öneriye dokunup kaydeder.
 *
 * Kullandığı dosyalar:
 *   - ui/budget/BudgetUiState.kt -> suggestedLimits
 *   - ui/util/Formatters.kt -> parseAmountToKurus ("2.000" -> 200000 kuruş), formatAmountForInput, formatAmountShort
 *
 * Bu dosyayı kullanan:
 *   - ui/budget/BudgetScreen.kt -> satıra dokununca açar; onSave(null) = sınırı kaldır
 */
package com.eren.smartexpense.ui.budget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.ui.components.CategoryIcon
import com.eren.smartexpense.ui.theme.extraColors
import com.eren.smartexpense.ui.util.formatAmountForInput
import com.eren.smartexpense.ui.util.formatAmountShort
import com.eren.smartexpense.ui.util.isAmountIncomplete
import com.eren.smartexpense.ui.util.parseAmountToKurus

// currentLimitInKurus: şu anki sınır, null = yok. previousInKurus: geçen ay bu kategoride harcanan.
// amountsHidden: tutarlar gizliyse kutu boş açılır, geçen ay ve öneriler yazılmaz (gizli tutar sızmasın).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryLimitSheet(
    category: Category,
    currentLimitInKurus: Long?,
    previousInKurus: Long,
    amountsHidden: Boolean,
    onSave: (Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // skipPartiallyExpanded: yarım açılma durağı olmasın, Kaydet hemen görünsün.
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        CategoryLimitForm(category, currentLimitInKurus, previousInKurus, amountsHidden, onSave)
    }
}

@Composable
private fun CategoryLimitForm(
    category: Category,
    currentLimitInKurus: Long?,
    previousInKurus: Long,
    amountsHidden: Boolean,
    onSave: (Long?) -> Unit,
) {
    var text by rememberSaveable {
        mutableStateOf(if (currentLimitInKurus != null && !amountsHidden) formatAmountForInput(currentLimitInKurus) else "")
    }
    // takeIf { it > 0 }: 0 bir sınır değildir (yüzde hesaplanamaz); kaldırmak için ayrı düğme var.
    val parsed = parseAmountToKurus(text)?.takeIf { it > 0L }
    val showError = text.isNotBlank() && parsed == null && !isAmountIncomplete(text)
    val suggestions = if (amountsHidden) emptyList() else suggestedLimits(previousInKurus)

    Column(
        // verticalScroll: klavye açıkken ya da yazı büyükken Kaydet'e kaydırarak ulaşılabilsin.
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryIcon(category, size = 44.dp)
            Column(modifier = Modifier.padding(start = 12.dp)) {
                Text(
                    text = stringResource(R.string.budget_limit_title, stringResource(category.labelRes)),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.budget_limit_every_month),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.extraColors.text2,
                )
            }
        }
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text(stringResource(R.string.budget_limit_label)) },
            singleLine = true,
            isError = showError,
            supportingText = if (showError) {
                { Text(stringResource(R.string.home_budget_dialog_error)) }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().testTag("budget_limit_input"),
        )
        if (suggestions.isNotEmpty()) {
            Text(
                text = stringResource(R.string.budget_limit_last_month, formatAmountShort(previousInKurus)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.extraColors.text2,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                suggestions.forEach { amount ->
                    FilterChip(
                        selected = parsed == amount,
                        onClick = { text = formatAmountForInput(amount) },
                        label = { Text(formatAmountShort(amount)) },
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (currentLimitInKurus != null) {
                TextButton(onClick = { onSave(null) }) {
                    Text(stringResource(R.string.budget_limit_remove), color = MaterialTheme.extraColors.up)
                }
            }
            Spacer(Modifier.weight(1f))
            Button(onClick = { onSave(parsed) }, enabled = parsed != null) {
                Text(stringResource(R.string.home_budget_dialog_save))
            }
        }
    }
}
