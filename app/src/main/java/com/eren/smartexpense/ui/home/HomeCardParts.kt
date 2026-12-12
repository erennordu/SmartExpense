/*
 * HomeCardParts.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfadaki dört kutunun ortak parçaları:
 *     HomeCardShell     -> kutunun iskeleti: çerçeve, "ikon + ad" başlığı, acilse sarı nokta •, sağ üst köşede
 *                          (varsa) satır aç/kapa oku ve açıkken görünen ayrıntılar.
 *     HomeRowToggle     -> sağ kutunun köşesindeki ▾/▴ oku (satırın iki kutusunu birden açar/kapatır).
 *
 * Animasyon ("Yaylanma", seçenek A):
 *   Kutunun yüksekliği bir yay (spring) gibi değişir: hedefini biraz geçip esneyerek yerine oturur. Bunu
 *   animateContentSize yapar: kutunun ölçüsü her değiştiğinde eski ölçüden yenisine yayla geçer.
 *   İçerik bir bütün olarak hareket eder: açılırken yukarıdan hafifçe aşağı kayıp büyüyerek belirir,
 *   kapanırken yukarı kayıp küçülerek solar. Ok da yaylanarak döner (180°'yi az geçip geri gelir).
 *   Neden yükseklik AnimatedVisibility'de değil de animateContentSize'da: kapanırken yay hedefi (0) geçip
 *   eksi yüksekliğe inerse uygulama çöker. animateContentSize'ın hedefi başlığın yüksekliği (0'dan büyük),
 *   o yüzden aşağı doğru esnemek güvenli.
 *   Süreleri sistemdeki "animasyonları kaldır" ayarı kendiliğinden ölçekler; elle bypass edilmez.
 *
 * Kullandığı dosyalar:
 *   - ui/theme/Theme.kt    -> extraColors.warn (sarı nokta)
 *
 * Bu dosyayı kullanan:
 *   - HomeIncomeCard.kt, HomeBudgetCard.kt, HomeDebtsCard.kt, HomeSubscriptionsCard.kt (HomeCardShell)
 *   - HomeScreen.kt (HomeRowToggle)
 */
package com.eren.smartexpense.ui.home

import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.theme.extraColors

// Yaylanma animasyonunun ayarları. Tasarım onaylı değerler (seçenek A).
// dampingRatio: 1'den küçükse yay hedefi geçip geri gelir (ne kadar küçükse o kadar esner).
// StiffnessMediumLow: yayın sertliği; orta-yumuşak, yaklaşık yarım saniyede oturur.
private const val CARD_DAMPING = 0.62f
private const val ARROW_DAMPING = 0.5f
private const val CONTENT_FADE_IN_MS = 220
private const val CONTENT_FADE_OUT_MS = 150
private const val ARROW_COLOR_MS = 350

// tag: kutunun test etiketi ("home_budget_card"). icon + title: başlığın ikonu ve adı ("Bütçe"). urgent: sarı nokta çizilsin mi.
// expanded: ayrıntılar görünsün mü. onClick: kutunun her yerine dokunma (açıkken de kapalıyken de kutunun sayfasını açar).
// toggle: sağ üst köşeye konan satır oku (HomeRowToggle); yalnız satırın sağ kutusu verir, solda null.
// details: açıkken görünen içerik.
@Composable
fun HomeCardShell(
    tag: String,
    icon: ImageVector,
    title: String,
    urgent: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    toggle: (@Composable () -> Unit)? = null,
    details: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val lift = with(density) { 8.dp.roundToPx() } // içeriğin yukarı/aşağı kayma payı
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .testTag(tag)
            // Bütün kutu tek bir düğme (açık ya da kapalı): başlığa dokunmak da sayfayı açar.
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Box {
            Column(
                modifier = Modifier
                    // Kutunun ölçüsü değişince (açılma/kapanma) yayla esneyerek yeni ölçüye geçer.
                    .animateContentSize(spring(dampingRatio = CARD_DAMPING, stiffness = Spring.StiffnessMediumLow))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    // Ok varsa kutu en az 48 dp: okun dokunma alanı kutunun dışına taşmasın.
                    .then(if (toggle != null) Modifier.heightIn(min = 28.dp) else Modifier),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    // Başlık oka doğru uzayıp onun altında kalmasın.
                    modifier = Modifier.padding(end = if (toggle != null) 34.dp else 0.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 6.dp).size(18.dp),
                    )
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
                    // Açılırken: yukarıdan kayıp hafifçe büyüyerek belirir. Kapanırken: yukarı kayıp küçülerek solar.
                    enter = fadeIn(tween(CONTENT_FADE_IN_MS)) +
                        slideInVertically(spring(dampingRatio = CARD_DAMPING, stiffness = Spring.StiffnessMediumLow)) { -lift } +
                        scaleIn(spring(dampingRatio = CARD_DAMPING, stiffness = Spring.StiffnessMediumLow), initialScale = 0.96f),
                    exit = fadeOut(tween(CONTENT_FADE_OUT_MS)) +
                        slideOutVertically(tween(CONTENT_FADE_OUT_MS)) { -lift } +
                        scaleOut(tween(CONTENT_FADE_OUT_MS), targetScale = 0.96f),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) { details() }
                }
            }
            if (toggle != null) {
                Box(modifier = Modifier.align(Alignment.TopEnd)) { toggle() }
            }
        }
    }
}

// Sağ kutunun sağ üst köşesindeki ok: küçük renkli çip, 48 dp dokunma alanı. Yalnız satırı açıp kapatır, sayfa açmaz
// (IconButton dokunmayı kendisi tüketir, kutunun clickable'ına geçmez).
// semantics (clearAndSetSemantics DEĞİL): dokunma eylemi (OnClick) kalsın ki TalkBack / Switch Access çalışsın.
@Composable
fun HomeRowToggle(expanded: Boolean, onToggle: () -> Unit, tag: String, description: String) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        // Yay: 180°'yi az geçip geri gelir.
        animationSpec = spring(dampingRatio = ARROW_DAMPING, stiffness = Spring.StiffnessMediumLow),
        label = "homeRowArrow",
    )
    // Satır kapalıyken çip biraz daha parlak: "burada açılacak bir şey var".
    val chipColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (expanded) 0.55f else 1f),
        animationSpec = tween(ARROW_COLOR_MS, easing = EaseInOut),
        label = "homeRowChip",
    )
    // stateDescription: TalkBack adın ardından satırın şu anki durumunu da okur ("… aç/kapat, Açık").
    val state = stringResource(if (expanded) R.string.home_row_state_open else R.string.home_row_state_closed)
    IconButton(
        onClick = onToggle,
        modifier = Modifier.testTag(tag).semantics {
            contentDescription = description
            stateDescription = state
        },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(28.dp).background(chipColor, RoundedCornerShape(8.dp)),
        ) {
            // Ok yazısı sade bir süs; adını yukarıdaki contentDescription veriyor.
            Text(
                "▾",
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.rotate(rotation).clearAndSetSemantics { },
            )
        }
    }
}
