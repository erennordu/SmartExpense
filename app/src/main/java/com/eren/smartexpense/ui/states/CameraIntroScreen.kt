/*
 * CameraIntroScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Kamera ilk kez açılmadan önce bir kez gösterilen tanıtım ekranı (HCI ekran 2). Yukarıdan aşağı:
 *   sol üstte kapat simgesi (Icons.Default.Close, = "Şimdi değil"); 📷 emojili büyük daire; başlık; üç fayda satırı (✅ kendiliğinden dolar,
 *   🔒 fotoğraf yalnızca fişi okumak için yapay zekâya gönderilir, ↩️ kamerayı istediğin zaman bırakabilirsin; önemli kelimeler kalın);
 *   "Kamerayı aç" ana butonu (içi ana renk); aynı boyutta "Şimdi değil" butonu (içi surface, çerçeveli); en altta "Kamerasız da devam edebilirsin"
 *   notu ve iki yazı butonu ("Galeriden seç", "Elle gir").
 *   Not: görünüm HCI tasarımındaki gibidir ama üç metin bilerek farklı: tasarımda "Kameraya izin ver",
 *   "İzni Ayarlar'dan kaldırabilirsin" ve "başka bir yerde paylaşılmaz" yazıyor. Uygulama kamera izni istemez
 *   (sistemin kamera uygulamasını açar) ve fotoğraf okunmak için Claude'a gönderilir; kullanıcıya yanlış bilgi
 *   vermemek için doğru olan metinleri kullanıyoruz.
 *
 * Ne işe yarar:
 *   Kullanıcı kameranın neden açıldığını ve fotoğrafın ne için kullanıldığını önceden bilsin (güven).
 *   İki ana buton aynı boyutta: reddetmek suçlanmıyor, kullanıcı kamerasız yollara da hemen ulaşıyor.
 *   Butonlar sadece haber verir (callback); asıl iş (kamerayı açmak, ayarı kaydetmek, gezinmek) MainActivity'de.
 *
 * Kullandığı dosyalar:
 *   - res/values/strings_states.xml -> camera_intro_benefit_..., camera_intro_open, camera_intro_alternatives, camera_intro_close_description
 *   - res/values/strings_app.xml    -> camera_intro_title, camera_intro_not_now
 *   - res/values/strings.xml        -> add_menu_gallery, add_menu_manual
 *   - ui/theme/Theme.kt             -> extraColors.text2 ve colorScheme renkleri
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt -> "camera_intro" adresinde çizer ("Fotoğraf çek" seçilince, tanıtım daha görülmediyse)
 *   - androidTest/.../ui/states/StatesTest.kt -> 4 eylemi ve ✕'i sınar
 */
package com.eren.smartexpense.ui.states

import com.eren.smartexpense.ui.components.AppIcons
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.theme.extraColors

@Composable
fun CameraIntroScreen(
    onOpenCamera: () -> Unit,
    onNotNow: () -> Unit,
    onPickGallery: () -> Unit,
    onManual: () -> Unit,
) {
    val closeDescription = stringResource(R.string.camera_intro_close_description)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Satırın en soluna ✕: Row içinde tek eleman olduğu için soldan başlar. Dokunma alanı IconButton'dan
        // (48dp) gelir; ekran okuyucu için contentDescription veriyoruz çünkü ✕ sadece bir semboldür.
        Row(modifier = Modifier.fillMaxWidth()) {
            IconButton(
                onClick = onNotNow,
                modifier = Modifier.semantics { contentDescription = closeDescription },
            ) {
                // Icons.Default.Close: Material'in hazır ✕ simgesi (vektör çizim); yazı karakteri yerine bunu kullanırız.
                Icon(imageVector = Icons.Default.Close, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
            }
        }
        Spacer(Modifier.height(24.dp))
        Surface(
            modifier = Modifier.size(96.dp), // tasarımda daire 96dp
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(AppIcons.Camera, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.camera_intro_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        BenefitRow(icon = AppIcons.Check, text = stringResource(R.string.camera_intro_benefit_auto))
        Spacer(Modifier.height(14.dp))
        BenefitRow(icon = AppIcons.Lock, text = stringResource(R.string.camera_intro_benefit_private))
        Spacer(Modifier.height(14.dp))
        BenefitRow(icon = AppIcons.Undo, text = stringResource(R.string.camera_intro_benefit_control))
        Spacer(Modifier.height(22.dp))
        // İki buton aynı yükseklikte ve genişlikte: "Şimdi değil" küçük ya da gizli bir seçenek gibi durmasın.
        Button(
            onClick = onOpenCamera,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Text(
                stringResource(R.string.camera_intro_open),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onNotNow,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(16.dp),
            // İçi surface rengiyle dolu (tasarım: açık temada beyaz, koyu temada bir ton açık gri).
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                // contentColor = onSurface: tasarımda bu butonun yazısı mavi değil, normal yazı renginde.
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Text(
                stringResource(R.string.camera_intro_not_now),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = stringResource(R.string.camera_intro_alternatives),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.extraColors.text2,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            TextButton(onClick = onPickGallery) {
                IconLabel(AppIcons.Gallery, stringResource(R.string.add_menu_gallery), MaterialTheme.typography.labelLarge)
            }
            TextButton(onClick = onManual) {
                IconLabel(AppIcons.Pencil, stringResource(R.string.add_menu_manual), MaterialTheme.typography.labelLarge)
            }
        }
    }
}

// Tek bir fayda satırı: solda ikon, sağda yazı. Satırlar aynı yapıda olduğu için ayrı küçük bir
// fonksiyona aldık (üç kez tekrar yazmak yerine). private: sadece bu dosyada kullanılır.
@Composable
private fun BenefitRow(icon: ImageVector, text: String) {
    // AnnotatedString: içinde parça parça farklı stil (burada kalın) taşıyabilen yazı.
    // fromHtml: strings dosyasındaki b etiketlerini gerçek kalın stile çevirir.
    // remember(text): metin değişmedikçe dönüşümü yeniden yapma.
    val styled = remember(text) { AnnotatedString.fromHtml(text) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            text = styled,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
    }
}
