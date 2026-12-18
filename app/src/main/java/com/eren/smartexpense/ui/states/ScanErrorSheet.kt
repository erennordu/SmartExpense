/*
 * ScanErrorSheet.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Fiş okunamayınca formun üstünde alttan açılan hata sayfası (ModalBottomSheet, HCI ekran 8). İçinde:
 *   sarı (warnContainer) 40dp kare içinde renkli ⚠️ emojisi + hata türüne göre başlık ve sebep (teknik dil yok);
 *   sadece UNREADABLE'da 3 satırlık 💡 ipucu kartı; "📷 Tekrar çek" ana butonu; altında yan yana çerçeveli
 *   "✍️ Elle gir" ve (sadece onLater doluysa, yani internet yokken) "🕘 Sonra oku".
 *
 * Ne işe yarar:
 *   Hata bir çıkmaz sokak olmasın: kullanıcıya ne olduğunu, neden olduğunu ve ne yapabileceğini söyler.
 *   Renk tek başına anlam taşımasın diye sarıya ⚠ simgesi ve başlık eşlik eder.
 *   Butonlar sadece haber verir (callback); kamerayı açmak, formu açmak, sırayı kaydetmek MainActivity'de.
 *
 * Kullandığı dosyalar:
 *   - ui/scan/ReceiptScanState.kt -> ScanErrorKind (hangi başlık/sebep, ipuçları var mı)
 *   - data/receipt/ScannedReceipt.kt -> UnreadableReason (reason parametresinin tipi)
 *   - res/values/strings_states.xml -> scan_error_title_..., scan_error_reason_..., scan_error_tip_...
 *   - res/values/strings_app.xml, strings.xml -> scan_error_retake, scan_error_later, add_menu_manual
 *   - ui/theme/Theme.kt -> extraColors.warnContainer, text2
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt -> "add_expense" adresinde, tarama Error olunca formun üstünde gösterir
 *   - androidTest/.../ui/states/StatesTest.kt -> Sonra oku ve ipuçlarının doğru hatada çıktığını sınar
 */
package com.eren.smartexpense.ui.states

import androidx.compose.material3.Icon
import com.eren.smartexpense.ui.components.AppIcons
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.receipt.UnreadableReason
import com.eren.smartexpense.ui.scan.ScanErrorKind
import com.eren.smartexpense.ui.theme.extraColors

// @OptIn: ModalBottomSheet Material 3'te "deneysel" işaretli; bilerek kullandığımızı söylüyoruz.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanErrorSheet(
    kind: ScanErrorKind,
    // Fişin neden okunamadığı (karanlık, bulanık...); null = bilinmiyor. MainActivity error.reason'ı buraya verir;
    // başlığın altındaki cümle ve 3 ipucu nedene göre seçilir (null: genel cümle + tasarımdaki üç ipucu).
    reason: UnreadableReason? = null,
    onRetake: () -> Unit,
    onManual: () -> Unit,
    onLater: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    // when ifadesi bir değer döndürür; her türün başlığı ve sebebi (kaynak numaraları) burada seçilir.
    // Kaynak numarasını (Int) tutuyoruz, yazıyı stringResource ile çizim sırasında alıyoruz ki dil değişince uysun.
    val titleRes = when (kind) {
        ScanErrorKind.UNREADABLE -> R.string.scan_error_title_unreadable
        ScanErrorKind.NETWORK -> R.string.scan_error_title_network
        ScanErrorKind.UNAVAILABLE -> R.string.scan_error_title_unavailable
        ScanErrorKind.NO_API_KEY -> R.string.scan_error_title_no_key
        ScanErrorKind.INVALID_KEY -> R.string.scan_error_title_invalid_key
    }
    val reasonRes = when (kind) {
        // UNREADABLE: Claude'un bildirdiği neden varsa somut cümle, yoksa eski genel cümle.
        ScanErrorKind.UNREADABLE -> when (reason) {
            UnreadableReason.DARK -> R.string.scan_error_reason_dark
            UnreadableReason.BLURRY -> R.string.scan_error_reason_blurry
            UnreadableReason.CROPPED -> R.string.scan_error_reason_cropped
            UnreadableReason.NOT_A_RECEIPT -> R.string.scan_error_reason_not_receipt
            null -> R.string.scan_error_reason_unreadable
        }
        ScanErrorKind.NETWORK -> R.string.scan_error_reason_network
        ScanErrorKind.UNAVAILABLE -> R.string.scan_error_reason_unavailable
        ScanErrorKind.NO_API_KEY -> R.string.scan_error_reason_no_key
        ScanErrorKind.INVALID_KEY -> R.string.scan_error_reason_invalid_key
    }
    // onDismissRequest: dışarıya dokunulunca ya da sayfa aşağı çekilince çağrılır.
    // skipPartiallyExpanded = true: sayfa yarım açılıp durmaz, hemen tam boyuna açılır (UNREADABLE sayfası uzun).
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        // verticalScroll: yatay ekranda ya da büyük yazı boyutunda içerik sığmazsa kaydırılabilsin.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(40.dp), // tasarımda uyarı kutusu 40dp
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.extraColors.warnContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(AppIcons.Warning, contentDescription = null, tint = MaterialTheme.extraColors.warn, modifier = Modifier.size(24.dp))
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(titleRes),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(reasonRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.extraColors.text2,
                    )
                }
            }
            // İpuçları sadece "fiş okunamadı" için anlamlı; öbür hatalarda (internet, anahtar) fotoğrafla ilgisi yok.
            if (kind == ScanErrorKind.UNREADABLE) {
                Spacer(Modifier.height(20.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        tipsFor(reason).forEach { TipRow(stringResource(it)) }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onRetake,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                IconLabel(AppIcons.Camera, stringResource(R.string.scan_error_retake), MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(12.dp))
            // İki çerçeveli buton yan yana, weight(1f) ile eşit genişlikte. "Sonra oku" yoksa "Elle gir" tek başına
            // tüm satırı kaplar.
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // İçi surface ile dolu çerçeveli butonlar (tasarım: açık temada beyaz kutu).
                val outlinedColors = ButtonDefaults.outlinedButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    // contentColor = onSurface: tasarımda bu butonun yazısı mavi değil, normal yazı renginde.
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
                OutlinedButton(
                    onClick = onManual,
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = outlinedColors,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    IconLabel(AppIcons.Pencil, stringResource(R.string.add_menu_manual), MaterialTheme.typography.titleMedium)
                }
                if (onLater != null) {
                    OutlinedButton(
                        onClick = onLater,
                        modifier = Modifier.weight(1f).height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = outlinedColors,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        IconLabel(AppIcons.Clock, stringResource(R.string.scan_error_later), MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

// Nedene göre 3 ipucunun kaynak numaraları. null (neden bilinmiyor) ve DARK: tasarımdaki üç ipucu.
private fun tipsFor(reason: UnreadableReason?): List<Int> = when (reason) {
    null, UnreadableReason.DARK -> listOf(
        R.string.scan_error_tip_light, R.string.scan_error_tip_flat, R.string.scan_error_tip_frame,
    )
    UnreadableReason.BLURRY -> listOf(
        R.string.scan_error_tip_steady, R.string.scan_error_tip_closer, R.string.scan_error_tip_light,
    )
    UnreadableReason.CROPPED -> listOf(
        R.string.scan_error_tip_frame, R.string.scan_error_tip_edges, R.string.scan_error_tip_all_lines,
    )
    UnreadableReason.NOT_A_RECEIPT -> listOf(
        R.string.scan_error_tip_point_receipt, R.string.scan_error_tip_flat, R.string.scan_error_tip_manual,
    )
}

// Tek ipucu satırı: solda 💡, sağda yazı. İkisi ayrı Text; böylece testte yazı tam eşleşmeyle bulunur.
@Composable
private fun TipRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(AppIcons.Bulb, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text = text, style = MaterialTheme.typography.bodyMedium)
    }
}
