/*
 * SettingsScreen.kt
 * ------------------------------------------------------------
 * Ne yapar: Menü > Ayarlar sayfası. Beş başlık altında ayarları sıralar:
 *   Görünüm (tema, vurgu rengi), Dil, Para (aylık bütçe, tutarları gizle),
 *   Veri (CSV dışa aktar, tüm verileri sil), Diğer (tanıtımı tekrar göster).
 *
 * Kim çağırır: MainActivity.kt (Routes.SETTINGS adresi). Kendisi hiçbir şeyi kaydetmez (stateless):
 *   bir şey değişince on... fonksiyonlarıyla yukarı haber verir, MainActivity/ViewModel kaydeder,
 *   yeni ayarlar (settings) tekrar aşağı gelir ve ekran yeni haliyle çizilir.
 *
 * Ne çağırır:
 *   - ui/components/SubPageScaffold.kt -> üstte geri oku + başlık + "Dışa aktarıldı" bildirimi (snackbar) çerçevesi
 *   - ThemeDialog (ui/settings)        -> Tema satırına basınca açılan seçim penceresi
 *   - LanguageDialog (ui/language)     -> Dil satırına basınca açılan seçim penceresi
 *   - BudgetDialog (ui/home/HomeScreen.kt) -> Aylık bütçe satırına basınca açılan pencere (Ana sayfayla aynısı)
 *   - data/settings/AccentColor.kt     -> vurgu renklerinin listesi ve yuvarlak renkleri (swatch)
 *   - ui/util/Formatters.kt            -> bütçe tutarını yazıya çevirir
 *
 * Dışa aktarma akışı: "Dışa aktar" -> Android'in "dosyayı nereye kaydedelim?" ekranı açılır (CreateDocument)
 *   -> kullanıcı yer seçer -> bize dosya adresi (uri) gelir -> onExportCsv(uri) ile yukarı veririz
 *   (yazma işini MainViewModel -> data/export/CsvExport.kt yapar) -> "Dışa aktarıldı" bildirimi gösteririz.
 */
package com.eren.smartexpense.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.settings.AccentColor
import com.eren.smartexpense.data.settings.AppSettings
import com.eren.smartexpense.data.settings.ThemeMode
import com.eren.smartexpense.data.settings.swatch
import com.eren.smartexpense.ui.components.SubPageScaffold
import com.eren.smartexpense.ui.home.BudgetDialog
import com.eren.smartexpense.ui.language.LanguageDialog
import com.eren.smartexpense.ui.language.LanguageOption
import com.eren.smartexpense.ui.language.labelRes
import com.eren.smartexpense.ui.util.formatAmount
import com.eren.smartexpense.ui.util.formatAmountForInput
import java.time.LocalDate
import kotlinx.coroutines.launch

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
    onExportCsv: suspend (Uri) -> Boolean, // true = dosya yazıldı
    onDeleteAllData: () -> Unit,
    onShowOnboarding: () -> Unit,
    monthlyIncomeInKurus: Long? = null, // bütçe penceresindeki gelir ipucu (MainViewModel.monthlyIncomeInKurus)
) {
    // Hangi pencere açık? rememberSaveable: telefon yan çevrilince pencere kapanmasın (remember çevirmede sıfırlanır).
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }
    var showLanguageDialog by rememberSaveable { mutableStateOf(false) }
    var showBudgetDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }

    // SnackbarHostState: altta kısa süre görünen bildirimin (snackbar) kumandası. remember: yeniden çizimde kaybolmasın.
    val snackbarHostState = remember { SnackbarHostState() }
    // Snackbar göstermek "askıya alan" (suspend) bir iştir; Compose'da bunu bir coroutine içinde başlatırız.
    val scope = rememberCoroutineScope()
    // stringResource sadece @Composable içinde çağrılabilir; launch { } içinde olmaz. O yüzden önceden okuyoruz.
    val exportedMessage = stringResource(R.string.settings_exported)
    val exportFailedMessage = stringResource(R.string.settings_export_failed)

    // CreateDocument: Android'in "dosyayı kaydet" ekranını açar. Sonuç (seçilen adres) callback'e gelir;
    // kullanıcı vazgeçerse uri null olur.
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            // Önce yazmanın bitmesini bekle, sonra sonuca göre bildirim göster (başarısızsa yalan söylemesin).
            scope.launch {
                val ok = onExportCsv(uri)
                snackbarHostState.showSnackbar(if (ok) exportedMessage else exportFailedMessage)
            }
        }
    }

    SubPageScaffold(
        title = stringResource(R.string.menu_settings),
        onBack = onBack,
        snackbarHostState = snackbarHostState,
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // --- Görünüm ---
            SectionTitle(R.string.settings_section_appearance)
            SettingsCard {
                SettingsRow(
                    title = stringResource(R.string.settings_theme),
                    value = stringResource(settings.themeMode.labelRes()),
                    onClick = { showThemeDialog = true },
                )
                AccentPicker(selected = settings.accentColor, onPick = onPickAccent)
            }

            // --- Dil ---
            SectionTitle(R.string.settings_section_language)
            SettingsCard {
                SettingsRow(
                    title = stringResource(R.string.settings_language),
                    value = stringResource(currentLanguage.labelRes()),
                    onClick = { showLanguageDialog = true },
                )
            }

            // --- Para ---
            SectionTitle(R.string.settings_section_money)
            SettingsCard {
                val budget = settings.monthlyBudgetInKurus
                SettingsRow(
                    title = stringResource(R.string.settings_budget),
                    value = when {
                        budget == null -> stringResource(R.string.settings_budget_none)
                        // Tutarlar gizliyse bütçeyi de açık yazmıyoruz.
                        settings.amountsHidden -> stringResource(R.string.amount_hidden)
                        else -> formatAmount(budget)
                    },
                    onClick = { showBudgetDialog = true },
                )
                SwitchRow(
                    title = stringResource(R.string.settings_hide_amounts),
                    checked = settings.amountsHidden,
                    onCheckedChange = onSetAmountsHidden,
                )
            }

            // --- Veri ---
            SectionTitle(R.string.settings_section_data)
            SettingsCard {
                SettingsRow(
                    title = stringResource(R.string.settings_export),
                    value = stringResource(R.string.settings_export_hint),
                    // Önerilen dosya adı: smartexpense-2026-12-11.csv (LocalDate.toString() yyyy-MM-dd verir).
                    onClick = { exportLauncher.launch("smartexpense-${LocalDate.now()}.csv") },
                )
                SettingsRow(
                    title = stringResource(R.string.settings_delete_all),
                    value = null,
                    titleColor = MaterialTheme.colorScheme.error,
                    onClick = { showDeleteDialog = true },
                )
            }

            // --- Diğer ---
            SectionTitle(R.string.settings_section_other)
            SettingsCard {
                SettingsRow(
                    title = stringResource(R.string.settings_show_onboarding),
                    value = null,
                    onClick = onShowOnboarding,
                )
            }
        }
    }

    if (showThemeDialog) {
        ThemeDialog(
            current = settings.themeMode,
            onSelect = {
                onPickTheme(it)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false },
        )
    }
    if (showLanguageDialog) {
        LanguageDialog(
            current = currentLanguage,
            onSelect = {
                onPickLanguage(it)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false },
        )
    }
    if (showBudgetDialog) {
        val budget = settings.monthlyBudgetInKurus
        BudgetDialog(
            // Ana sayfadakiyle aynı kural: tutarlar gizliyken kutu mevcut bütçeyle doldurulmaz.
            initialText = if (budget != null && !settings.amountsHidden) formatAmountForInput(budget) else "",
            hasBudget = budget != null,
            onSave = {
                onSaveBudget(it)
                showBudgetDialog = false
            },
            onDismiss = { showBudgetDialog = false },
            // Tutarlar gizliyse gelir de gösterilmez (Ana sayfadaki kural).
            monthlyIncomeInKurus = if (settings.amountsHidden) null else monthlyIncomeInKurus,
        )
    }
    if (showDeleteDialog) {
        // Geri alınamaz bir işlem: onay penceresi şart. Silme düğmesi kırmızı (error rengi).
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.settings_delete_all_title)) },
            text = { Text(stringResource(R.string.settings_delete_all_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteAllData()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.settings_delete_all_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.settings_delete_all_cancel))
                }
            },
        )
    }
}

// Bölüm başlığı: küçük, ana renkte yazı. @StringRes yerine Int alıyoruz (R.string.xxx bir Int'tir).
@Composable
internal fun SectionTitle(titleRes: Int) {
    Text(
        text = stringResource(titleRes),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 12.dp),
    )
}

// Satırları saran yuvarlak köşeli, çerçeveli kart. content: içine konacak satırlar
// (ColumnScope.() -> Unit: içeride Column gibi alt alta yerleştirme yapılabilir).
@Composable
internal fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column { content() }
    }
}

// Dokunulabilir ayar satırı: solda başlık, sağda (varsa) şu anki değer.
@Composable
private fun SettingsRow(
    title: String,
    value: String?,
    onClick: () -> Unit,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // weight(1f): başlık kalan genişliği alır; uzun değer başlığı sıkıştırıp bozamaz.
        Text(text = title, color = titleColor, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (value != null) {
            Text(
                text = value,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
}

// Açma/kapama satırı. Bütün satır dokunulabilir; Switch'in kendi onCheckedChange'i null:
// dokunmayı yalnızca satır işler, böylece iki kez tetiklenmez (ThemeDialog'daki RadioButton ile aynı numara).
@Composable
private fun SwitchRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = null)
    }
}

// Vurgu rengi satırı: başlık + 5 yuvarlak. Seçili olanın çevresinde halka ve içinde ✓ var.
// Yuvarlakların ekran okuyucu adı renk adıdır (Mor, Mavi...).
@Composable
private fun AccentPicker(selected: AccentColor, onPick: (AccentColor) -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(text = stringResource(R.string.settings_accent), style = MaterialTheme.typography.bodyLarge)
        Row(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // AccentColor.entries: enum'daki renklerin tanımlandığı sırayla listesi.
            for (accent in AccentColor.entries) {
                val isSelected = accent == selected
                val name = stringResource(accent.nameRes())
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp) // 48dp: parmakla rahat dokunulabilen en küçük boyut
                        // Seçiliyse dışa doğru halka (border), değilse görünmez halka: boyut sabit kalsın.
                        .border(
                            width = 2.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                            shape = CircleShape,
                        )
                        .padding(4.dp)
                        .background(accent.swatch(), CircleShape)
                        // selectable: dokunulabilir + "seçili" bilgisini ekran okuyucuya verir.
                        .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onPick(accent) })
                        // contentDescription: ekran okuyucunun (ve testlerin) yuvarlağı bulduğu ad.
                        .semantics { contentDescription = name },
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null, // süs: anlam zaten üstteki kutuda
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

// Rengin görünen adının string kaynağı.
private fun AccentColor.nameRes(): Int = when (this) {
    AccentColor.PURPLE -> R.string.settings_accent_purple
    AccentColor.BLUE -> R.string.settings_accent_blue
    AccentColor.GREEN -> R.string.settings_accent_green
    AccentColor.ORANGE -> R.string.settings_accent_orange
    AccentColor.PINK -> R.string.settings_accent_pink
}
