/*
 * CameraIntroScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Kamera ilk kez açılmadan önce bir kez gösterilen tanıtım ekranı: neden kameraya ihtiyaç var,
 *   "Kamerayı aç", "Şimdi değil" ve kamerasız seçenekler ("Galeriden seç", "Elle gir").
 *   ŞİMDİLİK sade bir taslak (stub): başlık ve dört buton. HCI tanıtım ekranı (Görev 7) bu dosyanın İÇİNİ
 *   yeniden yazacak; imza DEĞİŞMEYECEK.
 *
 * Ne işe yarar:
 *   Kullanıcı kameranın neden açıldığını ve fotoğrafın ne için gönderildiğini önceden bilsin (güven).
 *   Butonlar sadece haber verir (callback); asıl iş (kamerayı açmak, ayarı kaydetmek, gezinmek) MainActivity'de.
 *
 * Kullandığı dosyalar:
 *   - res/values/strings.xml, strings_app.xml -> camera_intro_..., add_menu_gallery, add_menu_manual
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt -> "camera_intro" adresinde çizer ("Fotoğraf çek" seçilince, tanıtım daha görülmediyse)
 */
package com.eren.smartexpense.ui.states

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eren.smartexpense.R

@Composable
fun CameraIntroScreen(
    onOpenCamera: () -> Unit,
    onNotNow: () -> Unit,
    onPickGallery: () -> Unit,
    onManual: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Text(text = "📷", fontSize = 48.sp)
        Text(
            text = stringResource(R.string.camera_intro_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onOpenCamera, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.camera_intro_open))
        }
        OutlinedButton(onClick = onNotNow, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.camera_intro_not_now))
        }
        TextButton(onClick = onPickGallery) { Text(stringResource(R.string.add_menu_gallery)) }
        TextButton(onClick = onManual) { Text(stringResource(R.string.add_menu_manual)) }
    }
}
