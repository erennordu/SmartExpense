/*
 * AddReceiptSheet.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Alt çubuğun ortadaki tarama düğmesine basılınca altından kayarak açılan menü: "Fotoğraf çek", "Galeriden seç",
 *   "Elle gir". (Eskiden MainActivity içindeydi; alt çubukla birlikte test edilebilsin diye buraya alındı.)
 *
 * Kullandığı dosyalar:
 *   - res/values(-en)/strings.xml -> add_menu_camera, add_menu_gallery, add_menu_manual
 *
 * Bu dosyayı kullanan:
 *   - MainActivity.kt (showAddSheet true iken çizer)
 */
package com.eren.smartexpense.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.eren.smartexpense.R

// ModalBottomSheet: ekranın altından kayarak açılan menü. Dışına dokunulunca ya da aşağı çekilince onDismiss çalışır.
// Seçeneklerden biri seçilince önce menü kapatılır (onDismiss), sonra iş yapılır.
// containerColor saydam: ListItem kendi arka planını çizmesin, menünün rengi görünsün.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddReceiptSheet(
    onDismiss: () -> Unit,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onManual: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        ListItem(
            headlineContent = { Text(stringResource(R.string.add_menu_camera)) },
            leadingContent = { Icon(painterResource(R.drawable.ic_photo_camera), contentDescription = null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clickable {
                onDismiss()
                onCamera() // tanıtım görülmediyse önce tanıtım
            },
        )
        ListItem(
            headlineContent = { Text(stringResource(R.string.add_menu_gallery)) },
            leadingContent = { Icon(painterResource(R.drawable.ic_photo_library), contentDescription = null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clickable {
                onDismiss()
                onGallery()
            },
        )
        ListItem(
            headlineContent = { Text(stringResource(R.string.add_menu_manual)) },
            leadingContent = { Icon(Icons.Default.Edit, contentDescription = null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clickable {
                onDismiss()
                onManual()
            },
        )
    }
}
