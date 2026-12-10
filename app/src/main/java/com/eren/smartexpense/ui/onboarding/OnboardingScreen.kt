/*
 * OnboardingScreen.kt
 * ------------------------------------------------------------
 * Ne yapar: İlk açılış tanıtımı (4 sayfa, kaydırarak geçilir, "Atla" ve "Başla").
 * Kim çağırır: MainActivity.kt: tanıtım hiç görülmediyse uygulamanın yerine bunu çizer; menüdeki
 *   "Tanıtımı tekrar göster" de Routes.ONBOARDING ile açar. onFinish: tanıtım bitti (Atla ya da Başla).
 * Durum: TEMEL ADIMDA YER TUTUCU. İçini "Tanıtım" görevi dolduracak; imza sabittir.
 */
package com.eren.smartexpense.ui.onboarding

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Button(onClick = onFinish) { Text("TODO") }
    }
}
