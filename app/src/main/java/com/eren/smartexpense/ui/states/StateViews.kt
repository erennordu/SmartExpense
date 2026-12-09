/*
 * StateViews.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   EmptyStateView: "henüz veri yok" durumunun ortak ekranı. Ortada büyük bir emoji, başlık, açıklama,
 *   ana buton (ör. "📷 İlk fişini tara"), isteğe bağlı ikinci buton (ör. "✍️ Elle ekle") ve en altta
 *   isteğe bağlı küçük bir not (footer).
 *   ŞİMDİLİK sade bir taslak (stub). HCI boş durum ekranı (Görev 7) bu dosyanın İÇİNİ yeniden yazacak;
 *   imza DEĞİŞMEYECEK.
 *
 * Ne işe yarar:
 *   Boş bir liste kullanıcıya "bir şey bozuk mu?" diye düşündürür. Boş durum ekranı ne olduğunu anlatır ve
 *   bir sonraki adımı (butonu) gösterir. Ana sayfa ve Harcamalar aynı bileşeni kullanır.
 *   secondaryLabel ve onSecondary ikisi de verilirse ikinci buton çizilir; footer null değilse not yazılır.
 *
 * Kullandığı dosyalar:
 *   - Material 3 kütüphanesi -> Button, OutlinedButton, Text
 *
 * Bu dosyayı kullananlar:
 *   - ui/expenses/ExpensesRoute.kt -> hiç harcama yokken
 *   - ui/home (Ana sayfa)          -> bu ay harcama yokken kullanacak (Görev 2)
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun EmptyStateView(
    emoji: String,
    title: String,
    message: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    footer: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Text(text = emoji, fontSize = 48.sp)
        Text(text = title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onPrimary, modifier = Modifier.fillMaxWidth()) {
            Text(primaryLabel)
        }
        // İki değer de varsa: if içinde "!= null" kontrolünden sonra Kotlin onları null olmayan tip sayar.
        if (secondaryLabel != null && onSecondary != null) {
            OutlinedButton(onClick = onSecondary, modifier = Modifier.fillMaxWidth()) {
                Text(secondaryLabel)
            }
        }
        if (footer != null) {
            Text(
                text = footer,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
