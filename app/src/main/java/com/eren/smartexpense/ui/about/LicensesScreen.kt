/*
 * LicensesScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Hakkında > Açık kaynak lisansları: uygulamanın kullandığı kütüphanelerin adı ve lisansı.
 *   Liste elle yazıldı (gradle/libs.versions.toml'daki kütüphane aileleri); lisanslar her kütüphanenin
 *   Maven POM dosyasından doğrulandı. Kütüphane eklenirse/çıkarsa bu liste de güncellenmeli.
 *
 * Kim çağırır: MainActivity.kt (Routes.LICENSES).
 * Ne çağırır: ui/components/SubPageScaffold.kt (üst çubuk + geri oku).
 */
package com.eren.smartexpense.ui.about

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.components.SubPageScaffold

// Kütüphane adları çeviri gerektirmez, bu yüzden koda yazıldı. Lisans adı ise strings'ten okunur.
private val libraries = listOf(
    "Jetpack Compose & Material 3 (AndroidX)",
    "Jetpack Navigation, Lifecycle, Activity (AndroidX)",
    "AndroidX Core, AppCompat, SplashScreen",
    "Room (AndroidX)",
    "DataStore (AndroidX)",
    "WorkManager (AndroidX)",
    "Anthropic Java SDK",
    "OkHttp",
    "Jackson",
    "Kotlin standard library",
)

@Composable
fun LicensesScreen(onBack: () -> Unit) {
    SubPageScaffold(title = stringResource(R.string.licenses_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.licenses_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            libraries.forEach { name ->
                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Text(name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = stringResource(R.string.license_apache2),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
