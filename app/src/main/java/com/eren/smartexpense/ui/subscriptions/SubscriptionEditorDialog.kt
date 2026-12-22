/*
 * SubscriptionEditorDialog.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Abonelik ekleme / düzenleme penceresi: simge tablosu (simgeler), ad, aylık tutar, kategori çipleri ve
 *   ödeme günü (1-31). Taksit alanı yoktur; taksitli ödemeler Borçlarım sayfasındadır. "Kaydet" ad boş değilse, tutar > 0 ise ve gün 1..31 ise açılır. Düzenlerken "Sil" de çıkar;
 *   silmeden önce kısa bir onay sorulur ("geçmiş harcamalar silinmez").
 *   prefill verilirse form dolu açılır ama yine YENİ kayıttır ("ekle" başlığı, Sil yok): asistanın önerdiği abonelik için.
 *
 * Ne işe yarar:
 *   Kullanıcı aboneliği bir kez girer; nasıl kaydedileceğini (ekle mi güncelle mi) ViewModel belirler.
 *   Bu pencere yalnızca doldurulmuş bir Subscription'ı onSave ile yukarı verir (yeni ise id = 0).
 *
 * Kullandığı dosyalar:
 *   - ui/util/Formatters.kt            -> parseAmountToKurus, formatAmountForInput (formdaki tutar kuralı)
 *   - ui/addexpense/ExpenseFormParts.kt -> CategoryPicker (kategori çipleri, harcama formuyla aynı)
 *   - SubscriptionsScreen.kt           -> IconTile (ikon kutusu)
 *   - data/model/SubscriptionIcon.kt, Subscription.kt, Category.kt
 *   - res/values/strings_subscriptions_ui.xml
 *
 * Bu dosyayı kullananlar:
 *   - ui/subscriptions/SubscriptionsScreen.kt -> ekle ve satıra dokununca düzenle
 *   - ui/ask/AskRoute.kt -> sohbetteki abonelik kartında "Düzenle"ye basılınca (prefill ile)
 *   - androidTest/.../ui/subscriptions/SubscriptionsScreenTest.kt
 */
package com.eren.smartexpense.ui.subscriptions

import com.eren.smartexpense.ui.components.vector
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.model.SubscriptionIcon
import com.eren.smartexpense.ui.addexpense.CategoryPicker
import com.eren.smartexpense.ui.payments.AskFirstSwitches
import com.eren.smartexpense.ui.theme.extraColors
import com.eren.smartexpense.ui.util.formatAmountForInput
import com.eren.smartexpense.ui.util.parseAmountToKurus

// initial: null = yeni abonelik, doluysa düzenleme. onSave'e verilen abonelikte yeni ise id = 0.
// prefill: yeni aboneliğin hazır bilgileri; yalnızca initial null iken kullanılır.
@OptIn(ExperimentalLayoutApi::class) // FlowRow henüz "deneysel" işaretli; bilerek kullanıyoruz.
@Composable
fun SubscriptionEditorDialog(
    initial: Subscription?,
    onSave: (Subscription) -> Unit,
    onDelete: (Subscription) -> Unit,
    onDismiss: () -> Unit,
    prefill: Subscription? = null,
) {
    // Alanların ilk değeri buradan gelir: düzenlemede kayıtlı satır, yoksa hazır bilgi, o da yoksa null (boş form).
    // "Düzenleme mi, yeni mi?" sorusunu ise hep initial cevaplar.
    val source = initial ?: prefill
    // rememberSaveable: ekran döndürülünce yazılanlar kaybolmasın. Enum'lar adıyla (String) saklanır.
    var iconName by rememberSaveable { mutableStateOf((source?.icon ?: SubscriptionIcon.OTHER).name) }
    var name by rememberSaveable { mutableStateOf(source?.name ?: "") }
    var amountText by rememberSaveable { mutableStateOf(source?.let { formatAmountForInput(it.amountInKurus) } ?: "") }
    var categoryName by rememberSaveable { mutableStateOf((source?.category ?: Category.BILLS).name) }
    var dayText by rememberSaveable { mutableStateOf(source?.dayOfMonth?.toString() ?: "") }
    var askFirst by rememberSaveable { mutableStateOf(source?.askFirst ?: false) }
    // Kullanıcı anahtara kendisi dokunduysa kategori değişince onun seçimi ezilmez.
    var askTouched by rememberSaveable { mutableStateOf(initial != null) }
    var amountVaries by rememberSaveable { mutableStateOf(source?.amountVaries ?: false) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }

    val icon = SubscriptionIcon.fromStored(iconName)
    val category = runCatching { Category.valueOf(categoryName) }.getOrDefault(Category.OTHER)
    val amountInKurus = parseAmountToKurus(amountText)
    val day = dayText.toIntOrNull()
    // Kaydet yalnızca üç koşul birden doğruyken açık. (Taksit alanı yok: taksitler artık Borçlarım sayfasında.)
    val canSave = name.isNotBlank() && amountInKurus != null && day != null && day in 1..31

    if (confirmingDelete && initial != null) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.subs_delete_confirm_title)) },
            text = { Text(stringResource(R.string.subs_delete_confirm_message)) },
            confirmButton = {
                TextButton(onClick = { onDelete(initial) }) { Text(stringResource(R.string.subs_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) { Text(stringResource(R.string.subs_cancel)) }
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (initial == null) R.string.subs_dialog_title_add else R.string.subs_dialog_title_edit,
                ),
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    stringResource(R.string.subs_field_icon),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.extraColors.text2,
                )
                // Simge tablosu: simgeler, sığdığı kadar satıra dizilir. Seçili olan koyu zeminli.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SubscriptionIcon.entries.forEach { option ->
                        val label = stringResource(option.labelRes)
                        IconTile(
                            icon = option.vector(),
                            size = 44,
                            selected = option == icon,
                            modifier = Modifier
                                // Üstteki clearAndSetSemantics emojiyi gizler; tıklanabilir kutuya ad veriyoruz.
                                .semantics(mergeDescendants = true) {
                                    contentDescription = label
                                    role = Role.RadioButton
                                    selected = option == icon
                                }
                                .testTag("subscription_icon_${option.name}")
                                .clickable { iconName = option.name },
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.subs_field_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("subscription_name"),
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(stringResource(R.string.subs_field_amount)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("subscription_amount"),
                )
                CategoryPicker(
                    selected = category,
                    suggested = null,
                    recent = emptyList(),
                    categoryUncertain = false,
                    categoryNote = null,
                    onSelect = {
                        categoryName = it.name
                        // Kira ve fatura genelde elle ödenir: "Bana sor" önerilir.
                        if (!askTouched) askFirst = it == Category.RENT || it == Category.BILLS
                    },
                )
                OutlinedTextField(
                    value = dayText,
                    // Sadece rakam, en fazla 2 hane: "1".."31" dışı değerler Kaydet'i kapalı tutar.
                    onValueChange = { text -> dayText = text.filter { it.isDigit() }.take(2) },
                    label = { Text(stringResource(R.string.subs_field_day)) },
                    singleLine = true,
                    isError = dayText.isNotEmpty() && day !in 1..31,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("subscription_day"),
                )
                AskFirstSwitches(
                    askFirst = askFirst,
                    onAskFirstChange = { askFirst = it; askTouched = true },
                    amountVaries = amountVaries,
                    onAmountVariesChange = { amountVaries = it },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        // prefill'de id = 0: hazır bilgiyle açılsa da yeni kayıttır, numarayı Room verir.
                        (initial ?: prefill?.copy(id = 0) ?: Subscription(name = "", amountInKurus = 0, category = category, dayOfMonth = 1))
                            .copy(
                                name = name.trim(),
                                amountInKurus = amountInKurus ?: return@TextButton,
                                category = category,
                                dayOfMonth = day ?: return@TextButton,
                                icon = icon,
                                askFirst = askFirst,
                                amountVaries = askFirst && amountVaries,
                                // remainingInstallments'a dokunmuyoruz: copy() eski değeri korur
                                // (düzenlemede initial'ınki, hazır bilgide prefill'inki, boş açılan yenide null).
                            ),
                    )
                },
                enabled = canSave,
                modifier = Modifier.testTag("subscription_save"),
            ) {
                Text(stringResource(R.string.subs_save))
            }
        },
        dismissButton = {
            Column {
                if (initial != null) {
                    TextButton(onClick = { confirmingDelete = true }, modifier = Modifier.testTag("subscription_delete")) {
                        Text(stringResource(R.string.subs_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.subs_cancel)) }
            }
        },
    )
}
