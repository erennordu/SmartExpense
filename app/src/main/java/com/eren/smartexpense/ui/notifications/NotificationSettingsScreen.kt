/*
 * NotificationSettingsScreen.kt
 * ------------------------------------------------------------
 * Ne yapar: Menü > Bildirimler sayfası (hatırlatmalar açık/kapalı, saat, kaç gün önce, ödeme günü).
 * Kim çağırır: MainActivity.kt (Routes.NOTIFICATION_SETTINGS). Saat değişince MainActivity hatırlatma işini
 *   yeni saate göre yeniden kurar (scheduleDailyReminders(..., replaceExisting = true)).
 * Durum: TEMEL ADIMDA YER TUTUCU. İçini "Bildirim ayarları" görevi dolduracak; imza sabittir.
 */
package com.eren.smartexpense.ui.notifications

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.eren.smartexpense.R
import com.eren.smartexpense.data.settings.AppSettings
import com.eren.smartexpense.ui.components.SubPageScaffold

@Composable
fun NotificationSettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onSetEnabled: (Boolean) -> Unit,
    onSetTime: (hour: Int, minute: Int) -> Unit,
    onSetDaysBefore: (Int) -> Unit,
    onSetOnDueDay: (Boolean) -> Unit,
) {
    SubPageScaffold(title = stringResource(R.string.menu_notifications), onBack = onBack) { padding ->
        Text("TODO", modifier = Modifier.padding(padding))
    }
}
