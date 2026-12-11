/*
 * IncomeEditorDialog.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Gelir ekleme/düzenleme penceresi. Yeni gelirde üstte "Her ay | Tek seferlik" seçimi vardır:
 *     Her ay       -> ad, tutar, ayın kaçında + yeşil özet ("Her ayın 15. günü ₺32.000,00 eklenecek")
 *     Tek seferlik -> ad, tutar, tarih (takvimden seçilir)
 *   Düzenlemede tür değiştirilemez; "Sil" düğmesi (onaylı) görünür.
 *
 * Ne işe yarar:
 *   Yeni gelirde ad kutusunun üstünde hazır ad düğmeleri vardır (Maaş, Kira geliri... / Prim, Hediye...);
 *   dokununca ad dolar, kullanıcı yine istediğini yazabilir. Listeler res/values/strings_income.xml'de.
 *   Doğrulama burada: ad boş olamaz, tutar > 0, gün 1–31. Geçersizken "Kaydet" kapalıdır.
 *
 * Kullandığı dosyalar:
 *   - data/model/Income.kt, RecurringIncome.kt
 *   - ui/util/Formatters.kt (parseAmountToKurus, formatAmountForInput, formatFullDate)
 *   - ui/components/AmountText.kt (maskedAmount)
 *
 * Bu dosyayı kullananlar:
 *   - ui/income/IncomeScreen.kt
 */
package com.eren.smartexpense.ui.income

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Income
import com.eren.smartexpense.data.model.RecurringIncome
import com.eren.smartexpense.ui.components.maskedAmount
import com.eren.smartexpense.ui.theme.extraColors
import com.eren.smartexpense.ui.util.formatAmountForInput
import com.eren.smartexpense.ui.util.formatFullDate
import com.eren.smartexpense.ui.util.parseAmountToKurus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

// Takvim (DatePicker) tarihi UTC milisaniye olarak ister/verir; AddExpenseScreen'deki gibi iki yönde UTC.
private const val MILLIS_PER_DAY = 86_400_000L

// initialRecurring / initialOneTime: ikisi de null = yeni gelir; biri doluysa o türde düzenleme.
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IncomeEditorDialog(
    initialRecurring: RecurringIncome?,
    initialOneTime: Income?,
    onSaveRecurring: (RecurringIncome) -> Unit,
    onSaveOneTime: (Income) -> Unit,
    onDeleteRecurring: (RecurringIncome) -> Unit,
    onDeleteOneTime: (Income) -> Unit,
    onDismiss: () -> Unit,
) {
    val isEdit = initialRecurring != null || initialOneTime != null
    // Yeni gelirde varsayılan "Her ay" (maaş en sık girilen gelir).
    var isRecurring by rememberSaveable { mutableStateOf(initialOneTime == null) }
    var name by rememberSaveable { mutableStateOf(initialRecurring?.name ?: initialOneTime?.name ?: "") }
    var amountText by rememberSaveable {
        mutableStateOf(
            (initialRecurring?.amountInKurus ?: initialOneTime?.amountInKurus)?.let { formatAmountForInput(it) } ?: "",
        )
    }
    var dayText by rememberSaveable { mutableStateOf(initialRecurring?.dayOfMonth?.toString() ?: "") }
    var dateEpochDay by rememberSaveable {
        mutableLongStateOf((initialOneTime?.date ?: LocalDate.now()).toEpochDay())
    }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }

    val amount = parseAmountToKurus(amountText)
    val day = dayText.toIntOrNull()
    val nameOk = name.isNotBlank()
    val amountOk = amount != null && amount > 0
    val dayOk = day != null && day in 1..31
    val canSave = nameOk && amountOk && (!isRecurring || dayOk)

    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.income_delete_confirm_title)) },
            text = { Text(stringResource(R.string.income_delete_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        initialRecurring?.let(onDeleteRecurring)
                        initialOneTime?.let(onDeleteOneTime)
                    },
                    modifier = Modifier.testTag("income_delete_confirm"),
                ) { Text(stringResource(R.string.income_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) { Text(stringResource(R.string.income_cancel)) }
            },
        )
        return
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = dateEpochDay * MILLIS_PER_DAY)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        dateEpochDay = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                    }
                    showDatePicker = false
                }) { Text(stringResource(R.string.income_date_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.income_cancel)) }
            },
        ) {
            DatePicker(state = pickerState)
        }
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (isEdit) R.string.income_form_title_edit else R.string.income_form_title_add)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // ---- Tür seçimi (sadece yeni gelirde) ----
                if (!isEdit) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = isRecurring,
                            onClick = { isRecurring = true },
                            label = { Text(stringResource(R.string.income_type_recurring)) },
                            modifier = Modifier.testTag("income_type_recurring"),
                        )
                        FilterChip(
                            selected = !isRecurring,
                            onClick = { isRecurring = false },
                            label = { Text(stringResource(R.string.income_type_one_time)) },
                            modifier = Modifier.testTag("income_type_one_time"),
                        )
                    }
                }
                // ---- Hazır adlar (sadece yeni gelirde): dokununca ad kutusu dolar, istenirse elle değiştirilir ----
                if (!isEdit) {
                    val presets = stringArrayResource(
                        if (isRecurring) R.array.income_presets_recurring else R.array.income_presets_one_time,
                    )
                    // FlowRow: sığmayan düğmeleri alt satıra saran sıra.
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        presets.forEach { preset ->
                            FilterChip(
                                selected = name == preset,
                                onClick = { name = preset },
                                label = { Text(preset) },
                            )
                        }
                    }
                }
                IncomeTextField(
                    value = name,
                    onValueChange = { name = it },
                    labelRes = R.string.income_field_name,
                    tag = "income_name",
                    error = if (name.isNotEmpty() && !nameOk) R.string.income_error_name else null,
                    keyboardType = KeyboardType.Text,
                )
                IncomeTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    labelRes = R.string.income_field_amount,
                    tag = "income_amount",
                    error = if (amountText.isNotEmpty() && !amountOk) R.string.income_error_amount else null,
                    keyboardType = KeyboardType.Decimal,
                )
                if (isRecurring) {
                    IncomeTextField(
                        value = dayText,
                        onValueChange = { dayText = it.filter { c -> c.isDigit() }.take(2) },
                        labelRes = R.string.income_field_day,
                        tag = "income_day",
                        error = if (dayText.isNotEmpty() && !dayOk) R.string.income_error_day else null,
                        keyboardType = KeyboardType.Number,
                    )
                    if (amountOk && dayOk) {
                        Text(
                            text = stringResource(R.string.income_summary_recurring, day!!, maskedAmount(amount!!)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.extraColors.down,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.extraColors.downContainer, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                                .testTag("income_summary"),
                        )
                    }
                } else {
                    // Tarih: dokununca takvim açılır.
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            stringResource(R.string.income_field_date),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.extraColors.text2,
                        )
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            modifier = Modifier.fillMaxWidth().testTag("income_date"),
                        ) {
                            Text(formatFullDate(LocalDate.ofEpochDay(dateEpochDay)))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val kurus = amount ?: return@TextButton
                    val trimmed = name.trim()
                    if (isRecurring) {
                        val dayValue = day ?: return@TextButton
                        // Düzenlemede id ve lastAddedMonth korunur (copy), yenide id = 0.
                        val base = initialRecurring ?: RecurringIncome(name = "", amountInKurus = 0, dayOfMonth = 1)
                        onSaveRecurring(base.copy(name = trimmed, amountInKurus = kurus, dayOfMonth = dayValue))
                    } else {
                        val base = initialOneTime ?: Income(name = "", amountInKurus = 0, date = LocalDate.now())
                        onSaveOneTime(
                            base.copy(name = trimmed, amountInKurus = kurus, date = LocalDate.ofEpochDay(dateEpochDay)),
                        )
                    }
                },
                enabled = canSave,
                modifier = Modifier.testTag("income_save"),
            ) {
                Text(stringResource(R.string.income_save))
            }
        },
        dismissButton = {
            Column {
                if (isEdit) {
                    TextButton(onClick = { confirmingDelete = true }, modifier = Modifier.testTag("income_delete")) {
                        Text(stringResource(R.string.income_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.income_cancel)) }
            }
        },
    )
}

// Tek satırlık alan: etiket, varsa hata yazısı, test etiketi (DebtEditorDialog'daki DebtTextField'in ikizi).
@Composable
private fun IncomeTextField(
    value: String,
    onValueChange: (String) -> Unit,
    labelRes: Int,
    tag: String,
    error: Int?,
    keyboardType: KeyboardType,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(labelRes)) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(stringResource(it)) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}
