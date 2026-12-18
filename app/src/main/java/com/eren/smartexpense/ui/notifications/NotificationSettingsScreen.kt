/*
 * NotificationSettingsScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Menü > Bildirimler sayfası. Üstte (bildirim izni yoksa) uyarı kartı, altında dört bölüm:
 *     Ödemeler       -> hatırlatmalar, geciken ödemeler, ödeme günü, kaç gün önce (1, 2, 3, 5, 7)
 *     Gelir ve bütçe -> maaş günü sorusu, bütçe uyarısı
 *     Özet           -> ay sonu özeti (kapalı gelir)
 *     Saat           -> hepsinin ortak saati (saat seçici penceresi)
 *   Ödeme hatırlatmaları kapalıyken o bölümün diğer satırları soluk ve dokunulamaz olur.
 *
 * Ne işe yarar:
 *   Kullanıcı hangi bildirimlerin, ne zaman ve ne kadar önceden geleceğini kendisi seçer.
 *   Bu dosya sadece ekranı çizer ve seçimi yukarıya bildirir (state hoisting: durum burada tutulmaz,
 *   ayarlar dışarıdan gelir, değişiklikler lambda'larla dışarıya gider).
 *
 * Kim çağırır:
 *   - MainActivity.kt (Routes.NOTIFICATION_SETTINGS). Lambda'lar MainViewModel'in setter'larına bağlıdır;
 *     saat değişince MainActivity ayrıca scheduleDailyReminders(..., replaceExisting = true) çağırır.
 *
 * Ne çağırır:
 *   - ui/components/SubPageScaffold.kt        -> üst çubuk + geri oku
 *   - ui/settings/SettingsScreen.kt           -> SectionTitle, SettingsCard (Ayarlar ile aynı görünüm)
 *   - notifications/ReminderNotifications.kt  -> hasNotificationPermission (izin var mı?)
 *   - res/values/strings_notification_settings.xml -> metinler
 */
package com.eren.smartexpense.ui.notifications

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.eren.smartexpense.R
import com.eren.smartexpense.data.settings.AppSettings
import com.eren.smartexpense.notifications.hasNotificationPermission
import com.eren.smartexpense.ui.components.SubPageScaffold
import com.eren.smartexpense.ui.settings.SectionTitle
import com.eren.smartexpense.ui.settings.SettingsCard
import java.util.Locale

// "Kaç gün önce" seçenekleri (sıra ekranda da böyle görünür).
private val DAYS_BEFORE_CHOICES = listOf(1, 2, 3, 5, 7)

@Composable
fun NotificationSettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onSetEnabled: (Boolean) -> Unit,
    onSetTime: (hour: Int, minute: Int) -> Unit,
    onSetDaysBefore: (Int) -> Unit,
    onSetOnDueDay: (Boolean) -> Unit,
    onSetRemindLatePayments: (Boolean) -> Unit,
    onSetIncomeNotices: (Boolean) -> Unit,
    onSetBudgetNotices: (Boolean) -> Unit,
    onSetMonthSummaryNotice: (Boolean) -> Unit,
) {
    val context = LocalContext.current

    // İzin durumu: remember + mutableStateOf = değişince ekran yeniden çizilen bir değer.
    // Kullanıcı ayarlardan izni verip geri dönünce ON_RESUME olur ve değeri tekrar okuruz (kart kaybolur).
    var hasPermission by remember { mutableStateOf(hasNotificationPermission(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasPermission = hasNotificationPermission(context)
    }

    // Pencerelerin açık/kapalı durumu. rememberSaveable gerekmez: pencere dönünce kapanması sorun değil.
    var showTimeDialog by remember { mutableStateOf(false) }
    var showDaysDialog by remember { mutableStateOf(false) }

    // Ödeme kartındaki diğer satırlar ödeme hatırlatmaları kapalıyken devre dışı.
    val rowsEnabled = settings.remindersEnabled
    val anyEnabled = with(settings) { remindersEnabled || incomeNotices || budgetNotices || monthSummaryNotice }

    SubPageScaffold(title = stringResource(R.string.menu_notifications), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!hasPermission) {
                PermissionWarningCard(onClick = { openAppNotificationSettings(context) })
            }

            SectionTitle(R.string.notif_section_payments)
            SettingsCard {
                SwitchRow(
                    title = stringResource(R.string.notif_reminders_title),
                    subtitle = stringResource(R.string.notif_reminders_subtitle),
                    checked = settings.remindersEnabled,
                    enabled = true,
                    onCheckedChange = onSetEnabled,
                )
                SwitchRow(
                    title = stringResource(R.string.notif_late_title),
                    subtitle = stringResource(R.string.notif_late_subtitle),
                    checked = settings.remindLatePayments,
                    enabled = rowsEnabled,
                    onCheckedChange = onSetRemindLatePayments,
                )
                SwitchRow(
                    title = stringResource(R.string.notif_due_day_title),
                    subtitle = stringResource(R.string.notif_due_day_subtitle),
                    checked = settings.remindOnDueDay,
                    enabled = rowsEnabled,
                    onCheckedChange = onSetOnDueDay,
                )
                ValueRow(
                    title = stringResource(R.string.notif_days_title),
                    value = pluralStringResource(R.plurals.notif_days_value, settings.remindDaysBefore, settings.remindDaysBefore),
                    enabled = rowsEnabled,
                    onClick = { showDaysDialog = true },
                )
            }

            SectionTitle(R.string.notif_section_money)
            SettingsCard {
                SwitchRow(
                    title = stringResource(R.string.notif_income_title),
                    subtitle = stringResource(R.string.notif_income_subtitle),
                    checked = settings.incomeNotices,
                    enabled = true,
                    onCheckedChange = onSetIncomeNotices,
                )
                SwitchRow(
                    title = stringResource(R.string.notif_budget_title),
                    subtitle = stringResource(R.string.notif_budget_subtitle),
                    checked = settings.budgetNotices,
                    enabled = true,
                    onCheckedChange = onSetBudgetNotices,
                )
            }

            SectionTitle(R.string.notif_section_summary)
            SettingsCard {
                SwitchRow(
                    title = stringResource(R.string.notif_summary_title),
                    subtitle = stringResource(R.string.notif_summary_subtitle),
                    checked = settings.monthSummaryNotice,
                    enabled = true,
                    onCheckedChange = onSetMonthSummaryNotice,
                )
            }

            // Saat bütün bildirimlerin ortak saati; bu yüzden ödeme kartının içinde değil.
            SectionTitle(R.string.notif_section_time)
            SettingsCard {
                ValueRow(
                    title = stringResource(R.string.notif_time_title),
                    value = String.format(Locale.ROOT, "%02d:%02d", settings.reminderHour, settings.reminderMinute),
                    enabled = anyEnabled,
                    onClick = { showTimeDialog = true },
                )
            }
        }
    }

    if (showTimeDialog) {
        ReminderTimeDialog(
            initialHour = settings.reminderHour,
            initialMinute = settings.reminderMinute,
            onConfirm = { hour, minute ->
                showTimeDialog = false
                onSetTime(hour, minute)
            },
            onDismiss = { showTimeDialog = false },
        )
    }
    if (showDaysDialog) {
        DaysBeforeDialog(
            selected = settings.remindDaysBefore,
            onSelect = { days ->
                showDaysDialog = false
                onSetDaysBefore(days)
            },
            onDismiss = { showDaysDialog = false },
        )
    }
}

// Sistemin bu uygulamaya ait "Bildirimler" ayar sayfasını açar. Intent: Android'e "şu ekranı aç" diye verilen niyet.
private fun openAppNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    // Bazı telefonlarda bu ekran olmayabilir: uygulama çökmesin, hiçbir şey yapmasın.
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
    }
}

@Composable
private fun PermissionWarningCard(onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.notif_permission_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.notif_permission_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

// Tüm satıra dokununca anahtar da değişsin diye clickable satırın kendisinde; Switch'in kendi tıklaması null.
@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.4f)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

// Solda başlık, sağda seçili değer olan dokunulabilir satır.
@Composable
private fun ValueRow(title: String, value: String, enabled: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.4f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
    }
}

// TimePicker: Material3'ün saat seçici bileşeni; is24Hour = true ile 24 saatlik biçim.
// @OptIn: bu bileşen henüz "deneysel" işaretli; kullandığımızı bilerek kabul ediyoruz.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimeDialog(
    initialHour: Int,
    initialMinute: Int,
    onConfirm: (hour: Int, minute: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberTimePickerState(initialHour = initialHour, initialMinute = initialMinute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notif_time_dialog_title)) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour, state.minute) }) {
                Text(stringResource(R.string.notif_dialog_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.notif_dialog_cancel)) }
        },
    )
}

// Radyo düğmeli satırlar: birine dokunmak seçer ve pencereyi kapatır.
@Composable
private fun DaysBeforeDialog(selected: Int, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notif_days_dialog_title)) },
        text = {
            Column {
                for (days in DAYS_BEFORE_CHOICES) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(days) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = days == selected, onClick = null)
                        Text(
                            text = pluralStringResource(R.plurals.notif_days_value, days, days),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.notif_dialog_cancel)) }
        },
    )
}
