/*
 * HomeCardParts.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfadaki dört kutunun ortak parçaları:
 *     HomeCardShell -> kutunun iskeleti: çerçeve, "emoji + ad" başlığı, acilse sarı nokta •, ve açıkken görünen
 *                      ayrıntılar. Kapalıyken yalnız başlık kalır ve kutuya dokunmak kutunun sayfasını açar.
 *                      Ayrıntılar AnimatedVisibility ile 200 ms'de yumuşakça açılır/kapanır.
 *     HomeRowHeader -> satırın solundaki küçük etiket ("Para durumu") ve sağdaki TEK ▾/▴ oku.
 *                      Ok, animateFloatAsState ile 180° döner; sadece açıp kapatır, sayfa açmaz.
 *
 * Ne işe yarar:
 *   Dört kutu aynı açılıp kapanma davranışını tekrar tekrar yazmasın diye tek yerde toplanır.
 *   Durumsuzdur: açık/kapalı bilgisi dışarıdan gelir (HomeUiState -> ayarlar), değişince callback çağrılır.
 *
 * Kullandığı dosyalar:
 *   - ui/home/HomeRules.kt -> HOME_ROW_ANIMATION_MS
 *   - ui/theme/Theme.kt    -> extraColors.warn (sarı nokta)
 *
 * Bu dosyayı kullanan:
 *   - HomeIncomeCard.kt, HomeBudgetCard.kt, HomeDebtsCard.kt, HomeSubscriptionsCard.kt (HomeCardShell)
 *   - HomeScreen.kt (HomeRowHeader)
 */
package com.eren.smartexpense.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.theme.extraColors

// Hem açılma hem kapanma için aynı yavaş-yavaş duran eğri; zıplama yok.
private fun <T> homeTween() = tween<T>(durationMillis = HOME_ROW_ANIMATION_MS, easing = FastOutSlowInEasing)

// tag: kutunun test etiketi ("home_budget_card"). title: "🎯 Bütçe". urgent: sarı nokta çizilsin mi.
// expanded: ayrıntılar görünsün mü. onClick: kutunun her yerine dokunma (açıkken de kapalıyken de kutunun sayfasını açar). details: açıkken görünen içerik.
@Composable
fun HomeCardShell(
    tag: String,
    title: String,
    urgent: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    details: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .testTag(tag)
            // Bütün kutu tek bir düğme (açık ya da kapalı): başlığa dokunmak da sayfayı açar.
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (urgent) {
                    val description = stringResource(R.string.home_urgent_description)
                    Text(
                        text = " •",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.extraColors.warn,
                        modifier = Modifier
                            .testTag(tag + "_urgent_dot")
                            .clearAndSetSemantics { contentDescription = description },
                    )
                }
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(animationSpec = homeTween()) + fadeIn(animationSpec = homeTween()),
                exit = shrinkVertically(animationSpec = homeTween()) + fadeOut(animationSpec = homeTween()),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    content = details,
                )
            }
        }
    }
}

// Satır başlığı: solda belirgin etiket, ortada ince çizgi, sağda ▾ oku. Açıkken ok ▴ gibi görünür (180° dönmüş ▾).
@Composable
fun HomeRowHeader(label: String, expanded: Boolean, onToggle: () -> Unit, tag: String) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = homeTween(),
        label = "homeRowArrow",
    )
    val description = stringResource(
        if (expanded) R.string.home_row_collapse_description else R.string.home_row_expand_description,
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        // İnce çizgi: etiketi oka bağlar, satırı bölüm başlığı gibi gösterir.
        HorizontalDivider(
            modifier = Modifier.weight(1f).padding(start = 10.dp),
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        // semantics (clearAndSetSemantics DEĞİL): dokunma eylemi (OnClick) kalsın ki TalkBack / Switch Access çalışsın.
        IconButton(
            onClick = onToggle,
            modifier = Modifier.testTag(tag).semantics { contentDescription = description },
        ) {
            // Ok yazısı sade bir süs; adını yukarıdaki contentDescription veriyor.
            Text(
                "▾",
                color = MaterialTheme.extraColors.text2,
                modifier = Modifier.rotate(rotation).clearAndSetSemantics { },
            )
        }
    }
}
