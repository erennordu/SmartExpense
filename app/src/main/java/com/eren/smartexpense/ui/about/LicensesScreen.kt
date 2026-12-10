/*
 * LicensesScreen.kt
 * ------------------------------------------------------------
 * Ne yapar: Hakkında > Açık kaynak lisansları: kullanılan kütüphanelerin adı ve lisansı.
 * Kim çağırır: MainActivity.kt (Routes.LICENSES).
 * Durum: TEMEL ADIMDA YER TUTUCU. İçini "Hakkında" görevi dolduracak; imza sabittir.
 */
package com.eren.smartexpense.ui.about

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.eren.smartexpense.ui.components.SubPageScaffold

@Composable
fun LicensesScreen(onBack: () -> Unit) {
    SubPageScaffold(title = "Licenses", onBack = onBack) { padding ->
        Text("TODO", modifier = Modifier.padding(padding))
    }
}
