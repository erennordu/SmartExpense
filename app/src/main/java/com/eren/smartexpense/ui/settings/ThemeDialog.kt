/*
 * ThemeDialog.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ortada açılan "Görünüm" penceresini çizer: üç seçenek (Telefonun ayarı / Açık / Koyu) radyo
 *   düğmeli satırlar olarak alt alta durur, şu an seçili olan işaretlidir. Altta "İptal" butonu var.
 *
 * Ne işe yarar:
 *   Kullanıcıya uygulamanın açık/koyu temasını seçtirir. LanguageDialog gibi "aptal" (stateless)
 *   bir bileşendir: temayı kendisi değiştirmez, saklamaz. Hangisinin seçili olduğunu (current)
 *   dışarıdan alır, bir satıra dokunulunca onSelect(seçenek) ile, iptalde ya da dışarı dokunulunca
 *   onDismiss() ile dışarıya haber verir. Zaten seçili satıra dokunmak da onSelect'i o değerle çağırır.
 *
 * Kullandığı dosyalar:
 *   - data/settings/ThemeMode.kt   -> satırları üreten seçenek listesi (ThemeMode.entries)
 *   - res/values/strings.xml (ve values-en) -> theme_dialog_title, theme_option_..., language_dialog_cancel
 *   - material3 kütüphanesi        -> AlertDialog, RadioButton, TextButton
 *
 * Bu dosyayı kullananlar:
 *   - (Task 3'te) MainActivity.kt -> Ayarlar penceresindeki Görünüm satırına basılınca gösterir
 *   - androidTest/.../ThemeDialogTest.kt -> pencereyi cihazda dener
 *
 * Akış: MainActivity current'ı ayarlardan okur -> ThemeDialog(current, ...) çizilir
 *       -> kullanıcı satıra dokunur -> onSelect(seçenek) -> MainActivity temayı kaydeder.
 */
package com.eren.smartexpense.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.settings.ThemeMode

// Seçeneğin ekranda görünen adının string kaynağı. internal: SettingsDialog'un Görünüm satırı da kullanır.
@StringRes
// Not: LanguageOption.labelRes() ile aynı ada sahip ama alıcı (receiver) türü farklı (ThemeMode / LanguageOption);
// Kotlin hangisinin çağrıldığını alıcıya bakarak seçtiği için ikisi birlikte var olabilir.
internal fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.theme_option_system
    ThemeMode.LIGHT -> R.string.theme_option_light
    ThemeMode.DARK -> R.string.theme_option_dark
}

// current: şu an seçili tema. onSelect: bir satıra dokunulunca çağrılır.
// onDismiss: İptal ya da pencerenin dışına dokunulunca çağrılır.
@Composable
fun ThemeDialog(
    current: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.theme_dialog_title)) },
        text = {
            Column {
                for (option in ThemeMode.entries) {
                    // selectable + Role.RadioButton: bütün satır dokunulabilir olur ve ekran okuyucuya
                    // radyo düğmesi olarak anlatılır. RadioButton'un kendi onClick'i null: dokunmayı
                    // sadece satır işler, böylece iki kez tetiklenmez.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = option == current,
                                onClick = { onSelect(option) },
                                role = Role.RadioButton,
                            )
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = option == current, onClick = null)
                        Text(
                            text = stringResource(option.labelRes()),
                            modifier = Modifier.padding(start = 16.dp),
                        )
                    }
                }
            }
        },
        // confirmButton yuvası zorunlu; tek butonumuz "İptal" olduğu için onu buraya koyduk.
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.language_dialog_cancel))
            }
        },
    )
}
