/*
 * SettingsScreen.kt
 * ------------------------------------------------------------
 * Ne yapar: Menü > Ayarlar sayfası (Görünüm, Dil, Para, Veri, Diğer başlıkları).
 * Kim çağırır: MainActivity.kt (Routes.SETTINGS adresi). Değişiklikleri on... fonksiyonlarıyla yukarı bildirir;
 *   kendisi hiçbir şeyi kaydetmez (stateless).
 * Durum: TEMEL ADIMDA YER TUTUCU. İçini "Ayarlar sayfası" görevi dolduracak; imza (parametreler) sabittir.
 */
package com.eren.smartexpense.ui.settings

import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.eren.smartexpense.R
import com.eren.smartexpense.data.settings.AccentColor
import com.eren.smartexpense.data.settings.AppSettings
import com.eren.smartexpense.data.settings.ThemeMode
import com.eren.smartexpense.ui.components.SubPageScaffold
import com.eren.smartexpense.ui.language.LanguageOption

@Composable
fun SettingsScreen(
    settings: AppSettings,
    currentLanguage: LanguageOption,
    onBack: () -> Unit,
    onPickTheme: (ThemeMode) -> Unit,
    onPickAccent: (AccentColor) -> Unit,
    onPickLanguage: (LanguageOption) -> Unit,
    onSaveBudget: (Long?) -> Unit,
    onSetAmountsHidden: (Boolean) -> Unit,
    onExportCsv: (Uri) -> Unit,
    onDeleteAllData: () -> Unit,
    onShowOnboarding: () -> Unit,
) {
    SubPageScaffold(title = stringResource(R.string.menu_settings), onBack = onBack) { padding ->
        Text("TODO", modifier = Modifier.padding(padding))
    }
}
