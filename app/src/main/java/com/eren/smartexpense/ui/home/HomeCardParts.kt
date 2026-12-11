/*
 * HomeCardParts.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfadaki dört kutunun ortak parçaları:
 *     HomeCardShell     -> kutunun iskeleti: çerçeve, "emoji + ad" başlığı, acilse sarı nokta •, sağ üst köşede
 *                          (varsa) satır aç/kapa oku ve açıkken görünen ayrıntılar.
 *     HomeDetailsScope  -> ayrıntı satırlarına "kademeli" animasyon veren küçük yardımcı (staggerLine).
 *     HomeRowToggle     -> sağ kutunun köşesindeki ▾/▴ oku (satırın iki kutusunu birden açar/kapatır).
 *
 * Animasyon ("Kademeli"):
 *   Kapanırken: satırlar alttan başlayarak 45 ms arayla solda kayıp solar (200 ms), ~200 ms sonra kutu yüksekliği
 *               380 ms'de başlığa iner.
 *   Açılırken : önce yükseklik 380 ms'de büyür; ~180 ms sonra satırlar üstten başlayarak 55 ms arayla soldan gelir.
 *   Süreleri sistemdeki "animasyonları kaldır" ayarı kendiliğinden ölçekler; elle bypass edilmez.
 *
 * Kullandığı dosyalar:
 *   - ui/theme/Theme.kt    -> extraColors.warn (sarı nokta)
 *
 * Bu dosyayı kullanan:
 *   - HomeIncomeCard.kt, HomeBudgetCard.kt, HomeDebtsCard.kt, HomeSubscriptionsCard.kt (HomeCardShell, staggerLine)
 *   - HomeScreen.kt (HomeRowToggle)
 */
package com.eren.smartexpense.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.runtime.remember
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.theme.extraColors

// Kademeli animasyonun süreleri (ms). Tasarım onaylı değerler; değiştirmeden önce plana bak.
private const val HEIGHT_MS = 380
private const val LINE_MS = 200
private const val CLOSE_HEIGHT_DELAY_MS = 200
private const val CLOSE_STAGGER_MS = 45
private const val OPEN_LINES_DELAY_MS = 180
private const val OPEN_STAGGER_MS = 55
private const val ARROW_MS = 350

// Ayrıntı satırlarına animasyon veren kapsam. Kutu ayrıntıları bu kapsamın içinde yazılır; her doğrudan satır
// Modifier.staggerLine(index, count) alır (index üstten 0'dan başlar, count toplam satır sayısı).
class HomeDetailsScope internal constructor(
    private val visibility: AnimatedVisibilityScope,
    private val density: Density,
) {
    fun Modifier.staggerLine(index: Int, count: Int): Modifier {
        val offsetPx = with(density) { 10.dp.roundToPx() }
        // Kapanırken ALT satır önce gider: gecikme alttan sayılır.
        val closeDelay = CLOSE_STAGGER_MS * (count - 1 - index)
        val openDelay = OPEN_LINES_DELAY_MS + OPEN_STAGGER_MS * index
        return with(visibility) {
            this@staggerLine.animateEnterExit(
                enter = fadeIn(tween(LINE_MS, openDelay, FastOutSlowInEasing)) +
                    slideInHorizontally(tween(LINE_MS, openDelay, FastOutSlowInEasing)) { -offsetPx },
                exit = fadeOut(tween(LINE_MS, closeDelay, FastOutSlowInEasing)) +
                    slideOutHorizontally(tween(LINE_MS, closeDelay, FastOutSlowInEasing)) { -offsetPx },
                label = "homeLine",
            )
        }
    }
}

// tag: kutunun test etiketi ("home_budget_card"). title: "🎯 Bütçe". urgent: sarı nokta çizilsin mi.
// expanded: ayrıntılar görünsün mü. onClick: kutunun her yerine dokunma (açıkken de kapalıyken de kutunun sayfasını açar).
// toggle: sağ üst köşeye konan satır oku (HomeRowToggle); yalnız satırın sağ kutusu verir, solda null.
// details: açıkken görünen içerik; satırlarına staggerLine verilir.
@Composable
fun HomeCardShell(
    tag: String,
    title: String,
    urgent: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    toggle: (@Composable () -> Unit)? = null,
    details: @Composable HomeDetailsScope.() -> Unit,
) {
    val density = LocalDensity.current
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
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    // Ok varsa kutu en az 48 dp: okun dokunma alanı kutunun dışına taşmasın.
                    .then(if (toggle != null) Modifier.heightIn(min = 28.dp) else Modifier),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    // Başlık oka doğru uzayıp onun altında kalmasın.
                    modifier = Modifier.padding(end = if (toggle != null) 34.dp else 0.dp),
                ) {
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
                    enter = expandVertically(animationSpec = tween(HEIGHT_MS, easing = FastOutSlowInEasing)),
                    exit = shrinkVertically(
                        animationSpec = tween(HEIGHT_MS, CLOSE_HEIGHT_DELAY_MS, FastOutSlowInEasing),
                    ),
                ) {
                    val scope = remember(density) { HomeDetailsScope(this, density) }
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) { scope.details() }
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
        animationSpec = tween(ARROW_MS, easing = EaseInOut),
        label = "homeRowArrow",
    )
    // Satır kapalıyken çip biraz daha parlak: "burada açılacak bir şey var".
    val chipColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (expanded) 0.55f else 1f),
        animationSpec = tween(ARROW_MS, easing = EaseInOut),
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
