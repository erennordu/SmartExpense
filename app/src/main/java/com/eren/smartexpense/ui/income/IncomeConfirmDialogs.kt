/*
 * IncomeConfirmDialogs.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "Maaşın yattı mı?" akışının iki küçük penceresini çizer:
 *     IncomeOtherAmountDialog -> "Farklı tutar": o ay yatan gerçek tutarı sorar (ilk değer şablon tutarı).
 *     IncomeExtraDialog       -> "+ Prim / ek ödeme": ad (Prim, İkramiye, Mesai, Yol/yemek düğmeleriyle) ve tutar sorar.
 *
 * Ne işe yarar:
 *   Aynı iki pencere iki yerden açılır: ana sayfadaki onay kartı ve Gelirlerim'deki "+ Ek ödeme" düğmesi.
 *   Pencereler sadece sorar ve Kaydet'te sonucu verir; kaydetme işini (depo) çağıran taraf yapar.
 *
 * Kullandığı dosyalar:
 *   - ui/util/Formatters.kt (parseAmountToKurus, formatAmountForInput), res/values/strings_income_confirm.xml
 *
 * Bu dosyayı kullananlar:
 *   - ui/home/HomeIncomeConfirmCard.kt, ui/income/IncomeScreen.kt
 */
package com.eren.smartexpense.ui.income

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.theme.extraColors
import com.eren.smartexpense.ui.util.formatAmountForInput
import com.eren.smartexpense.ui.util.parseAmountToKurus

// "Farklı tutar": initialKurus şablon tutarı, kutu bununla dolu açılır. Kaydet sadece tutar > 0 iken açık.
// monthLabel: geçen ayın adı ("Kasım"); null = bu ay.
@Composable
fun IncomeOtherAmountDialog(initialKurus: Long, monthLabel: String?, onSave: (Long) -> Unit, onDismiss: () -> Unit) {
    // Çift dokunuş koruması: ilk Kaydet'ten sonra ikincisi yok sayılır (durum aynı karede hemen görünür).
    var submitted by remember { mutableStateOf(false) }
    // Tutarlar gizliyken (göz açık) maaş yazıyla ve ekran okuyucuyla ifşa olmasın: kutu boş başlar.
    val hidden = LocalAmountsHidden.current
    var amountText by rememberSaveable { mutableStateOf(if (hidden) "" else formatAmountForInput(initialKurus)) }
    val amount = parseAmountToKurus(amountText)
    val amountOk = amount != null && amount > 0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (monthLabel == null) stringResource(R.string.income_other_amount_title)
                else stringResource(R.string.income_other_amount_title_month, monthLabel),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.income_other_amount_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.extraColors.text2,
                )
                AmountField(amountText, { amountText = it }, amountText.isNotEmpty() && !amountOk, "income_other_amount")
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!submitted) {
                        amount?.let { submitted = true; onSave(it) }
                    }
                },
                enabled = amountOk,
                modifier = Modifier.testTag("income_other_amount_save"),
            ) { Text(stringResource(R.string.income_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.income_cancel)) } },
    )
}

// "+ Prim / ek ödeme": ad varsayılan "Prim" (düzenlenebilir), düğmelere dokununca ad dolar.
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IncomeExtraDialog(onSave: (name: String, amountInKurus: Long) -> Unit, onDismiss: () -> Unit) {
    var submitted by remember { mutableStateOf(false) } // çift dokunuş koruması
    val presets = stringArrayResource(R.array.income_presets_extra)
    var name by rememberSaveable { mutableStateOf(presets.first()) }
    var amountText by rememberSaveable { mutableStateOf("") }
    val amount = parseAmountToKurus(amountText)
    val amountOk = amount != null && amount > 0
    val nameOk = name.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.income_extra_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.income_extra_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.extraColors.text2,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    presets.forEach { preset ->
                        FilterChip(selected = name == preset, onClick = { name = preset }, label = { Text(preset) })
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.income_field_name)) },
                    singleLine = true,
                    isError = !nameOk,
                    modifier = Modifier.fillMaxWidth().testTag("income_extra_name"),
                )
                AmountField(amountText, { amountText = it }, amountText.isNotEmpty() && !amountOk, "income_extra_amount")
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!submitted) {
                        amount?.let { submitted = true; onSave(name.trim(), it) }
                    }
                },
                enabled = amountOk && nameOk,
                modifier = Modifier.testTag("income_extra_save"),
            ) { Text(stringResource(R.string.income_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.income_cancel)) } },
    )
}

@Composable
private fun AmountField(value: String, onChange: (String) -> Unit, isError: Boolean, tag: String) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(R.string.income_field_amount)) },
        singleLine = true,
        isError = isError,
        supportingText = if (isError) ({ Text(stringResource(R.string.income_error_amount)) }) else null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}
