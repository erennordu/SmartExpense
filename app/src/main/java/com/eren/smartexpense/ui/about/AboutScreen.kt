/*
 * AboutScreen.kt
 * ------------------------------------------------------------
 * Ne yapar: Menü > Hakkında sayfası (sürüm, geliştirici, gizlilik, koşullar, geri bildirim, puanla, lisanslar).
 * Kim çağırır: MainActivity.kt (Routes.ABOUT). Lisanslar satırı onOpenLicenses ile Routes.LICENSES'e gider.
 * Durum: TEMEL ADIMDA YER TUTUCU. İçini "Hakkında" görevi dolduracak; imza sabittir.
 */
package com.eren.smartexpense.ui.about

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.components.SubPageScaffold

@Composable
fun AboutScreen(onBack: () -> Unit, onOpenLicenses: () -> Unit) {
    SubPageScaffold(title = stringResource(R.string.menu_about), onBack = onBack) { padding ->
        Text("TODO", modifier = Modifier.padding(padding))
    }
}
