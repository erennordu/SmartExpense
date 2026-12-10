/*
 * SubPageScaffold.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Menüden açılan sayfaların (Ayarlar, Bildirimler, Hakkında, Lisanslar) ortak iskeleti: üstte geri oku ve
 *   başlık, altında kaydırılabilir içerik. Her sayfa aynı görünsün ve geri oku hep aynı yerde olsun diye tek yerde.
 *
 * Kim çağırır:
 *   - ui/settings/SettingsScreen.kt, ui/notifications/NotificationSettingsScreen.kt,
 *     ui/about/AboutScreen.kt, ui/about/LicensesScreen.kt
 *
 * snackbarHostState: sayfa kendi kısa bildirimini gösterecekse (ör. "Dışa aktarıldı") verilir; yoksa null.
 */
package com.eren.smartexpense.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.eren.smartexpense.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubPageScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.subpage_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        snackbarHost = { if (snackbarHostState != null) SnackbarHost(snackbarHostState) },
        content = content,
    )
}
