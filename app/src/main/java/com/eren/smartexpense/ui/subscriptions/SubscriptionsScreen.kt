/*
 * SubscriptionsScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Abonelikler görünümünü çizer: üstte "Aylık toplam" kartı, altında abonelik satırları (simge, ad,
 *   "Her ayın N. günü", tutar) ve en sonda "+ Abonelik ekle" düğmesi. Hiç abonelik yoksa davet yazısı + aynı düğme.
 *   Satıra dokununca düzenleme penceresi (SubscriptionEditorDialog) açılır.
 *
 * Ne işe yarar:
 *   Kullanıcı her ay tekrar eden ödemelerini görür, ekler, düzenler, siler. Ekran durum tutmaz (stateless):
 *   liste dışarıdan gelir, "kaydet / sil" geri çağırmalarla (callback) dışarıya bildirilir. Sadece hangi pencerenin
 *   açık olduğu ekranın kendi küçük durumudur.
 *
 * Kullandığı dosyalar:
 *   - SubscriptionsViewModel.kt (SubscriptionsUiState)    -> çizilecek veri
 *   - SubscriptionEditorDialog.kt                         -> ekle / düzenle penceresi
 *   - ui/components/AmountText.kt                         -> tutar (gizli tutar kuralına uyar)
 *   - ui/states/StateViews.kt                             -> EmptyStateView (hiç abonelik yokken)
 *   - ui/theme/Theme.kt                                   -> extraColors.text2
 *   - data/model/SubscriptionIcon.kt                      -> simge emojisi
 *   - res/values/strings_subscriptions_ui.xml             -> metinler
 *
 * Bu dosyayı kullananlar:
 *   - ui/subscriptions/SubscriptionsRoute.kt -> durumu ve callback'leri verir
 *   - androidTest/.../ui/subscriptions/SubscriptionsScreenTest.kt
 */
package com.eren.smartexpense.ui.subscriptions

import com.eren.smartexpense.ui.components.vector
import androidx.compose.material3.Icon
import com.eren.smartexpense.ui.components.AppIcons
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.ui.components.AmountText
import com.eren.smartexpense.ui.components.FabContentBottomPadding
import com.eren.smartexpense.ui.states.EmptyStateView
import com.eren.smartexpense.ui.theme.extraColors

@Composable
fun SubscriptionsScreen(
    state: SubscriptionsUiState,
    onSave: (Subscription) -> Unit,
    onDelete: (Subscription) -> Unit,
    modifier: Modifier = Modifier,
    // Liste boşken yeni bir abonelik kaydedilince çağrılır (bildirim izni sorusu için).
    onFirstSubscriptionSaved: () -> Unit = {},
) {
    // Pencere durumu: dialogOpen açık mı, editing hangi abonelik (null = yeni ekleme).
    var dialogOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Subscription?>(null) }
    val openAdd = {
        editing = null
        dialogOpen = true
    }

    if (state.subscriptions.isEmpty()) {
        EmptyStateView(
            icon = AppIcons.Repeat,
            title = stringResource(R.string.subs_empty_title),
            message = stringResource(R.string.subs_empty_message),
            primaryLabel = stringResource(R.string.subs_add_button),
            onPrimary = openAdd,
            modifier = modifier,
        )
    } else {
        LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(bottom = FabContentBottomPadding),
        ) {
            item(key = "total") { TotalCard(state.monthlyTotalInKurus) }
            items(state.subscriptions, key = { it.id }) { subscription ->
                SubscriptionRow(subscription) {
                    editing = subscription
                    dialogOpen = true
                }
            }
            item(key = "add") {
                TextButton(
                    onClick = openAdd,
                    modifier = Modifier.padding(horizontal = 8.dp).testTag("subscription_add"),
                ) {
                    Text(stringResource(R.string.subs_add_button))
                }
            }
        }
    }

    if (dialogOpen) {
        SubscriptionEditorDialog(
            initial = editing,
            onSave = {
                dialogOpen = false
                if (it.id == 0L && state.subscriptions.isEmpty()) onFirstSubscriptionSaved()
                onSave(it)
            },
            onDelete = {
                dialogOpen = false
                onDelete(it)
            },
            onDismiss = { dialogOpen = false },
        )
    }
}

// "Aylık toplam" kartı: tüm aboneliklerin tutarlarının toplamı.
@Composable
private fun TotalCard(totalInKurus: Long) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.subs_total_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.extraColors.text2,
            )
            AmountText(
                amountInKurus = totalInKurus,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("subscriptions_total"),
            )
        }
    }
}

// Tek satır: ikon (yuvarlak köşeli renkli kare, kategori ikonlarıyla aynı tarz), ad + gün, sağda tutar.
@Composable
private fun SubscriptionRow(subscription: Subscription, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .testTag("subscription_row")
            .heightIn(min = 64.dp)
            .clickable(onClickLabel = stringResource(R.string.subs_dialog_title_edit), onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconTile(icon = subscription.icon.vector(), size = 44)
        Column(modifier = Modifier.weight(1f)) {
            Text(subscription.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(
                text = stringResource(R.string.subs_row_day, subscription.dayOfMonth),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.extraColors.text2,
            )
            // Taksitli abonelikte kalan taksit; bitmişse "Tamamlandı".
            subscription.remainingInstallments?.let { left ->
                Text(
                    text = if (subscription.isFinished) {
                        stringResource(R.string.subs_installments_finished)
                    } else {
                        pluralStringResource(R.plurals.subs_installments_left, left, left)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.extraColors.text2,
                )
            }
        }
        AmountText(
            amountInKurus = subscription.amountInKurus,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = if (subscription.isFinished) MaterialTheme.extraColors.text2 else Color.Unspecified,
        )
    }
}

// İkonu yuvarlak köşeli, hafif renkli bir karenin içinde gösterir (CategoryIcon'un abonelik karşılığı).
// selected: simge tablosunda seçili olan biraz koyu zemin alır.
@Composable
internal fun IconTile(icon: ImageVector, size: Int, modifier: Modifier = Modifier, selected: Boolean = false) {
    val color = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .size(size.dp)
            .background(color.copy(alpha = if (selected) 0.35f else 0.14f), RoundedCornerShape((size * 0.3f).dp))
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size((size * 0.55f).dp))
    }
}
