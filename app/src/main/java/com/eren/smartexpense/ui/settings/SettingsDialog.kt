/*
 * SettingsDialog.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ortada açılan "Ayarlar" penceresini çizer: iki tıklanabilir satır vardır. "Dil" satırında
 *   solda başlık, sağda o anki dil (ör. Türkçe); "Görünüm" satırında solda başlık, sağda o anki
 *   tema (ör. Koyu) yazar. Altta "Kapat" butonu var.
 *
 * Ne işe yarar:
 *   Dil ve tema ayarlarına tek bir kapıdan ulaştırır. Pencere stateless'tır: hiçbir şeyi
 *   değiştirmez. Satıra dokunulunca onOpenLanguage() / onOpenTheme() ile, Kapat'ta ya da dışarı
 *   dokunulunca onDismiss() ile dışarıya haber verir; asıl pencereleri (LanguageDialog,
 *   ThemeDialog) açmak MainActivity'nin işidir.
 *
 * Kullandığı dosyalar:
 *   - ui/language/LanguageOption.kt ve LanguageDialog.kt (labelRes) -> dil satırının değer yazısı
 *   - data/settings/ThemeMode.kt ve ui/settings/ThemeDialog.kt (labelRes) -> tema satırının değer yazısı
 *   - res/values/strings.xml (ve values-en) -> settings_dialog_title, settings_dialog_close, language_dialog_title, theme_dialog_title
 *   - material3 kütüphanesi -> AlertDialog, TextButton
 *
 * Bu dosyayı kullananlar:
 *   - (Task 3'te) MainActivity.kt -> ana sayfadaki dişliye basılınca bu pencereyi gösterir
 *   - androidTest/.../SettingsDialogTest.kt -> pencereyi cihazda dener
 *
 * Akış: dişli -> SettingsDialog -> "Dil" satırı -> onOpenLanguage -> LanguageDialog açılır
 *                               -> "Görünüm" satırı -> onOpenTheme -> ThemeDialog açılır
 */
package com.eren.smartexpense.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import com.eren.smartexpense.ui.language.LanguageOption
import com.eren.smartexpense.ui.language.labelRes

@Composable
fun SettingsDialog(
    currentLanguage: LanguageOption,
    currentTheme: ThemeMode,
    onOpenLanguage: () -> Unit,
    onOpenTheme: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_dialog_title)) },
        text = {
            Column {
                SettingsRow(
                    title = stringResource(R.string.language_dialog_title),
                    value = stringResource(currentLanguage.labelRes()),
                    onClick = onOpenLanguage,
                )
                SettingsRow(
                    title = stringResource(R.string.theme_dialog_title),
                    value = stringResource(currentTheme.labelRes()),
                    onClick = onOpenTheme,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_dialog_close))
            }
        },
    )
}

// Tek bir ayar satırı: solda başlık, sağda o anki seçim (soluk renkte). Bütün satır dokunulabilir.
@Composable
private fun SettingsRow(title: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick, role = Role.Button)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title)
        Text(
            text = value,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
