/*
 * AboutScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Menü > Hakkında sayfası: logo, ad, sürüm, geliştirici ve satırlar (gizlilik politikası, kullanım koşulları,
 *   geri bildirim, puanla, açık kaynak lisansları). Dış bağlantılar başka uygulamada (tarayıcı, e-posta,
 *   Play Store) açılır; açacak uygulama yoksa çökmek yerine kısa bir bildirim (snackbar) gösterilir.
 *
 * Kim çağırır: MainActivity.kt (Routes.ABOUT). Lisanslar satırı onOpenLicenses ile Routes.LICENSES'e gider.
 * Ne çağırır: ui/components/SubPageScaffold.kt (iskelet), LegalLinks.kt (adresler), BuildConfig (sürüm).
 *
 * Kavram: Intent = Android'e "şunu yapabilen bir uygulama aç" demenin yolu. ACTION_VIEW bir adresi açar,
 * ACTION_SENDTO + mailto: e-posta yazma ekranını açar. Açacak uygulama yoksa ActivityNotFoundException atılır.
 */
package com.eren.smartexpense.ui.about

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.BuildConfig
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.components.SubPageScaffold
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun AboutScreen(onBack: () -> Unit, onOpenLicenses: () -> Unit) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val noAppMessage = stringResource(R.string.about_no_app_found)
    val feedbackSubject = stringResource(R.string.about_feedback_subject, BuildConfig.VERSION_NAME)
    val languageTag = currentLanguageTag()

    // Intent'i başlatır; açacak uygulama yoksa false döner (çökmez).
    fun launchSafely(intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        false
    }

    fun showNoApp() {
        scope.launch { snackbarHostState.showSnackbar(noAppMessage) }
    }

    fun openUrl(url: String) {
        if (!launchSafely(Intent(Intent.ACTION_VIEW, Uri.parse(url)))) showNoApp()
    }

    SubPageScaffold(
        title = stringResource(R.string.menu_about),
        onBack = onBack,
        snackbarHostState = snackbarHostState,
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(24.dp))
            // Logo: uygulama simgesinin iki katmanı üst üste (AppMenuDrawer.kt'deki MenuHeader ile aynı yöntem).
            Box(modifier = Modifier.size(88.dp).clip(RoundedCornerShape(24.dp))) {
                Image(painterResource(R.drawable.ic_launcher_background), contentDescription = null)
                Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.about_developer),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))

            AboutRow(stringResource(R.string.about_privacy), "↗") { openUrl(privacyUrl(languageTag)) }
            AboutRow(stringResource(R.string.about_terms), "↗") { openUrl(termsUrl(languageTag)) }
            AboutRow(stringResource(R.string.about_feedback), "") {
                val intent = Intent(Intent.ACTION_SENDTO).apply {
                    // mailto: sadece e-posta uygulamalarını eşleştirir; konu adrese eklenir.
                    data = Uri.parse("mailto:$CONTACT_EMAIL?subject=${Uri.encode(feedbackSubject)}")
                }
                if (!launchSafely(intent)) showNoApp()
            }
            AboutRow(stringResource(R.string.about_rate), "") {
                val market = Intent(Intent.ACTION_VIEW, Uri.parse(playStoreUri(context.packageName)))
                // Play Store yüklü değilse web adresine düş.
                if (!launchSafely(market)) openUrl(playStoreWebUrl(context.packageName))
            }
            AboutRow(stringResource(R.string.about_licenses), "›", onClick = onOpenLicenses)
        }
    }
}

// Uygulama içinde seçilen dilin etiketi (ör. "tr"); seçilmemişse telefonun dili.
private fun currentLanguageTag(): String {
    val tags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
    return tags.ifEmpty { Locale.getDefault().language }
}

@Composable
private fun AboutRow(label: String, trailing: String, onClick: () -> Unit) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(trailing, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        HorizontalDivider(modifier = Modifier.padding(horizontal = 24.dp))
    }
}
