/*
 * ScanErrorSheet.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Fiş okunamayınca formun üstünde alttan açılan hata sayfası (ModalBottomSheet): hatanın sebebi ve
 *   "Tekrar çek", "Elle gir", (sadece internet yokken) "Sonra oku" butonları.
 *   ŞİMDİLİK sade bir taslak (stub): hatanın bugünkü mesajı ve butonlar. HCI hata ekranı (Görev 7) bu
 *   dosyanın İÇİNİ yeniden yazacak; imza DEĞİŞMEYECEK.
 *
 * Ne işe yarar:
 *   Hata bir çıkmaz sokak olmasın: kullanıcıya hemen bir sonraki adımı sunar.
 *   onLater null değilse (MainActivity sadece NETWORK hatasında verir) "Sonra oku" butonu çizilir.
 *
 * Kullandığı dosyalar:
 *   - ui/scan/ReceiptScanState.kt -> ScanErrorKind (hangi mesaj, hangi butonlar)
 *   - res/values/strings.xml, strings_app.xml -> scan_error_* mesajları, scan_error_retake, scan_error_later, add_menu_manual
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt -> "add_expense" adresinde, tarama Error olunca formun üstünde gösterir
 */
package com.eren.smartexpense.ui.states

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.scan.ScanErrorKind

// @OptIn: ModalBottomSheet Material 3'te "deneysel" işaretli; bilerek kullandığımızı söylüyoruz.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanErrorSheet(
    kind: ScanErrorKind,
    onRetake: () -> Unit,
    onManual: () -> Unit,
    onLater: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    // Taslakta mesaj, bugünkü form hata yazısıyla aynı (strings.xml'deki scan_error_*).
    val message = when (kind) {
        ScanErrorKind.NO_API_KEY -> R.string.scan_error_no_key
        ScanErrorKind.INVALID_KEY -> R.string.scan_error_invalid_key
        ScanErrorKind.NETWORK -> R.string.scan_error_network
        ScanErrorKind.UNREADABLE -> R.string.scan_error_unreadable
    }
    // onDismissRequest: dışarıya dokunulunca ya da sayfa aşağı çekilince çağrılır.
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("⚠ " + stringResource(message))
            Button(onClick = onRetake, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.scan_error_retake))
            }
            OutlinedButton(onClick = onManual, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.add_menu_manual))
            }
            if (onLater != null) {
                TextButton(onClick = onLater, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.scan_error_later))
                }
            }
        }
    }
}
