/*
 * LanguageDialog.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ortada açılan "Dil" penceresini çizer: üç seçenek (Telefonun dili / Türkçe / English) radyo
 *   düğmeli satırlar olarak alt alta durur, şu an seçili olan işaretlidir. Altta "İptal" butonu var.
 *
 * Ne işe yarar:
 *   Kullanıcıya uygulama dilini seçtirir. Pencere "aptal" (stateless) bir bileşendir: dili kendisi
 *   değiştirmez, saklamaz. Hangisinin seçili olduğunu (current) dışarıdan alır, bir satıra dokunulunca
 *   onSelect(seçenek) ile, iptalde ya da dışarı dokunulunca onDismiss() ile dışarıya haber verir.
 *   Asıl iş (AppCompatDelegate ile dili değiştirmek) MainActivity'de yapılır. Böylece bu pencere
 *   Activity olmadan, sadece Compose testiyle denenebilir.
 *
 * Kullandığı dosyalar:
 *   - ui/language/LanguageOption.kt -> satırları üreten seçenek listesi (LanguageOption.entries)
 *   - res/values/strings.xml (ve values-en) -> language_dialog_title, language_option_..., language_dialog_cancel
 *   - material3 kütüphanesi         -> AlertDialog, RadioButton, TextButton
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt                    -> Ayarlar penceresindeki Dil satırına basılınca (onOpenLanguage) bu pencereyi gösterir
 *   - ui/settings/SettingsDialog.kt      -> labelRes() ile seçili dilin adını Dil satırında gösterir
 *   - androidTest/.../LanguageDialogTest.kt -> pencereyi cihazda dener
 *
 * Akış: dişli -> Ayarlar penceresi -> "Dil" satırı -> MainActivity current'ı AppCompatDelegate'ten okur
 *       -> LanguageDialog(current, ...) çizilir
 *       -> kullanıcı satıra dokunur -> onSelect(seçenek) -> MainActivity dili değiştirir
 *       (Activity yeniden kurulur ve ekran yeni dille çizilir).
 */
package com.eren.smartexpense.ui.language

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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R

// Seçeneğin ekranda görünen adının string kaynağı. Dil adları (Türkçe, English) çevrilmez, her zaman
// kendi dillerinde yazılır; "Telefonun dili" ise arayüz diline göre çevrilir.
// internal: aynı modüldeki SettingsDialog'un Dil satırı da bu fonksiyonu kullanır.
@StringRes
internal fun LanguageOption.labelRes(): Int = when (this) {
    LanguageOption.SYSTEM -> R.string.language_option_system
    LanguageOption.TURKISH -> R.string.language_option_turkish
    LanguageOption.ENGLISH -> R.string.language_option_english
}

// @Composable: ekrana bir şey çizen fonksiyon. current: şu an seçili seçenek.
// onSelect: bir satıra dokunulunca çağrılır. onDismiss: İptal ya da pencerenin dışına dokunulunca çağrılır.
@Composable
fun LanguageDialog(
    current: LanguageOption,
    onSelect: (LanguageOption) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.language_dialog_title)) },
        text = {
            Column {
                for (option in LanguageOption.entries) {
                    // selectable + Role.RadioButton: bütün satır dokunulabilir olur ve ekran okuyucuya
                    // "radyo düğmesi, seçili/seçili değil" diye anlatılır. Satırdaki RadioButton'un kendi
                    // onClick'i null: dokunmayı sadece satır işler, böylece iki kez tetiklenmez.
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
        // AlertDialog'un confirmButton yuvası zorunlu; tek butonumuz "İptal" olduğu için onu buraya koyduk.
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.language_dialog_cancel))
            }
        },
    )
}
