/*
 * StateViews.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   EmptyStateView: "henüz veri yok" durumunun ortak ekranı (HCI ekran 7). Yukarıdan aşağı:
 *   emojiyi içeren büyük, açık mavi tonlu bir daire; kalın ortalanmış başlık; ikinci renkte (text2) açıklama;
 *   tam genişlikte 52dp yüksekliğinde dolu ana buton (ör. "📷 İlk fişini tara"); çerçeveli, içi yüzey (surface)
 *   renginde ikinci buton (ör. "✍️ Elle ekle") ve en altta isteğe bağlı küçük not (footer).
 *   Metinlerin hepsini çağıran ekran verir; bu bileşen hiçbir yazı bilmez, o yüzden Ana sayfa da
 *   Harcamalar da aynı bileşeni kendi metinleriyle kullanır.
 *
 * Ne işe yarar:
 *   Boş bir liste kullanıcıya "bir şey bozuk mu?" diye düşündürür. Boş durum ekranı ne olduğunu anlatır ve
 *   bir sonraki adımı (butonu) ortada büyük bir düğmeyle gösterir.
 *   secondaryLabel ve onSecondary ikisi de verilirse ikinci buton çizilir; footer null değilse not yazılır;
 *   footerLinkLabel ve onFooterLink ikisi de verilirse notun altında ortalanmış, ana renkte bir bağlantı çizilir
 *   (Ana sayfada "Nasıl çalışır?": kamera tanıtımını tekrar açar).
 *   topAligned = true ise içerik ortalanmaz, üstten 50dp boşlukla başlar (Ana sayfa: tasarım 7); false ise ortalanır.
 *   Renkler sadece MaterialTheme.colorScheme ve extraColors'tan gelir (açık/koyu tema kendiliğinden uyar).
 *
 * Kullandığı dosyalar:
 *   - ui/theme/Theme.kt -> extraColors.text2 (soluk yazı rengi) ve colorScheme renkleri
 *   - ui/components/FabSpacing.kt -> FabContentBottomPadding (alttaki "Fiş tara" butonu için boşluk)
 *   - Material 3 kütüphanesi -> Button, OutlinedButton, TextButton, Text, Surface
 *
 * Ayrıca bu pakette ortak yardımcı: IconLabel (ikon + yazı; ikon ekran okuyucudan gizlenir).
 *
 * Bu dosyayı kullananlar:
 *   - ui/expenses/ExpensesScreen.kt   -> EmptyStateView: hiç harcama yokken
 *   - ui/home/HomeScreen.kt           -> EmptyStateView: bu ay harcama yokken (metinleri ve "Nasıl çalışır?" bağlantısını kendisi verir)
 *   - ui/states/CameraIntroScreen.kt  -> IconLabel: "Galeriden seç" / "Elle gir" butonları
 *   - ui/states/ScanErrorSheet.kt     -> IconLabel: "Tekrar çek" / "Elle gir" / "Sonra oku" butonları
 *   - androidTest/.../ui/states/StatesTest.kt -> buton callback'lerini sınar
 */
package com.eren.smartexpense.ui.states

import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eren.smartexpense.ui.components.FabContentBottomPadding
import com.eren.smartexpense.ui.theme.extraColors

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    message: String,
    primaryLabel: String,
    primaryIcon: ImageVector? = null,
    secondaryIcon: ImageVector? = null,
    onPrimary: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    footer: String? = null,
    // Footer'ın altında ortalanmış küçük bağlantı (ör. "Nasıl çalışır?"). İkisi de verilirse çizilir.
    footerLinkLabel: String? = null,
    onFooterLink: (() -> Unit)? = null,
    // true: içerik dikeyde ortalanmaz, üstten (50dp boşlukla) başlar. Tasarım 7'de (Ana sayfa) daire ay çipinin
    // hemen altından başlıyor; false (varsayılan) eski davranış: içerik kalan alanın ortasında (Harcamalar).
    topAligned: Boolean = false,
    modifier: Modifier = Modifier,
) {
    // verticalScroll: küçük ekranda ya da büyük yazı boyutunda içerik sığmazsa kaydırılabilsin.
    // Alt boşluk FabContentBottomPadding: son buton ya da not (footer) alt çubuğa yapışmasın, arada küçük bir
    // nefes payı kalsın (bkz. ui/components/FabSpacing.kt).
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 26.dp, end = 26.dp, top = if (topAligned) 50.dp else 24.dp, bottom = FabContentBottomPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = if (topAligned) Arrangement.Top else Arrangement.Center,
    ) {
        // Büyük daire: Surface'e CircleShape verince içi primaryContainer renginde yuvarlak olur.
        Surface(
            modifier = Modifier.size(120.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            // Box + contentAlignment: tek çocuğu (ikonu) dairenin tam ortasına koyar.
            Box(contentAlignment = Alignment.Center) {
                // clearAndSetSemantics {}: süs ikon ekran okuyucuda ("TalkBack") okunmasın.
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(56.dp))
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.extraColors.text2,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        // height(52.dp): tasarımdaki buton yüksekliği; 48dp'lik dokunma hedefinden büyük, rahat basılır.
        Button(
            onClick = onPrimary,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            if (primaryIcon != null) {
                IconLabel(primaryIcon, primaryLabel, MaterialTheme.typography.titleMedium)
            } else {
                Text(primaryLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
        // İki değer de varsa: if içinde "!= null" kontrolünden sonra Kotlin onları null olmayan tip sayar.
        if (secondaryLabel != null && onSecondary != null) {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onSecondary,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp),
                // containerColor = surface: tasarımda çerçeveli butonun içi boş değil, kart rengiyle dolu
                // (açık temada beyaz, koyu temada bir ton açık gri).
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    // contentColor = onSurface: tasarımda bu butonun yazısı mavi değil, normal yazı renginde.
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                if (secondaryIcon != null) {
                    IconLabel(secondaryIcon, secondaryLabel, MaterialTheme.typography.titleMedium)
                } else {
                    Text(secondaryLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (footer != null) {
            Spacer(Modifier.height(24.dp))
            Text(
                text = footer,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.extraColors.text2,
                textAlign = TextAlign.Center,
            )
        }
        // Bağlantı: ana renkte (primary) düz yazı düğmesi. TextButton'un en az 48dp yüksekliği olması gerekir
        // (dokunma hedefi); heightIn(min = 48.dp) bunu açıkça garanti eder. Column ortalı olduğu için yazı da ortalanır.
        if (footerLinkLabel != null && onFooterLink != null) {
            // contentPadding dikey 0: yazı nottan hemen sonra gelir; dokunma yüksekliğini heightIn(48dp) korur.
            TextButton(
                onClick = onFooterLink,
                modifier = Modifier.heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            ) {
                // Tasarımda bağlantı kalın ve ana renkte (TextButton'un varsayılan yazı rengi primary).
                Text(footerLinkLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// İkon + yazı yan yana. İkon sadece süs olduğu için ekran okuyucudan gizlenir; buton etiketi (yazı) okunur kalır.
// internal: aynı modülün diğer ui/states dosyaları kullanır. Başında boşluk koymayız; araya Spacer gireriz.
@Composable
internal fun IconLabel(icon: ImageVector, label: String, style: TextStyle) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text = label, style = style, fontWeight = FontWeight.Bold)
    }
}
