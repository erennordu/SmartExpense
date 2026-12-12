/*
 * AppBottomBar.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulamanın alt çubuğu: ekranın altında YÜZEN bir kapsül (60 dp yüksek, kenarlardan 12 dp içeride).
 *   Beş yuva: Ana sayfa · Harcamalar · [ortada yükselmiş tarama düğmesi] · Analiz · Asistan.
 *   - Seçili sekmenin arkasında bir "hap" durur; sekme değişince yay (spring) animasyonuyla yeni sekmeye kayar.
 *   - Yeni seçilen sekmenin ikonu küçük bir zıplama yapar (büyür, 3 dp yükselir, geri iner; ~350 ms).
 *   - Ortadaki yuvarlak düğme (⌜⌟ tarama çerçevesi simgesi) fiş ekleme menüsünü açar; basılınca 0.9'a küçülür.
 *
 * Kullandığı dosyalar:
 *   - ui/components/ScanFrameIcon.kt -> ortadaki düğmenin simgesi
 *   - res/values(-en)/strings_app.xml    -> scan_fab (düğmenin adı)
 *
 * Bu dosyayı kullanan:
 *   - MainActivity.kt -> Scaffold'un bottomBar yuvası (yalnız 4 sekme adresinde)
 *
 * Erişilebilirlik: her sekme Role.Tab + selected anlamı taşır ve TalkBack'e TAM adını (ör. "Harcamalar") okur;
 * çubukta yer kazanmak için görünen yazı kısa olabilir. Ortadaki düğme Role.Button.
 */
package com.eren.smartexpense.ui.components

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eren.smartexpense.R
import kotlin.math.PI
import kotlin.math.sin

// Çubuğun bir sekmesi. label: çubukta görünen (kısa olabilir). fullLabel: ekran okuyucunun okuduğu tam ad.
data class BottomBarTab(
    val route: String,
    val icon: ImageVector,
    @param:StringRes val labelRes: Int,
    @param:StringRes val fullLabelRes: Int = labelRes,
)

private val BarHeight = 60.dp
private val CenterSlotWidth = 76.dp
private val CenterButtonSize = 62.dp
private val CenterButtonRaise = CenterButtonSize / 2 // düğmenin yarısı kapsülün üstüne taşar
private val BarInset = 4.dp

// tabs: tam 4 sekme; ilk ikisi düğmenin soluna, son ikisi sağına. currentRoute: seçili sekmenin adresi.
// onSelect: sekmeye dokunulunca. onScan: ortadaki düğmeye dokunulunca.
@Composable
fun AppBottomBar(
    tabs: List<BottomBarTab>,
    currentRoute: String?,
    onSelect: (String) -> Unit,
    onScan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    require(tabs.size == 4) { "AppBottomBar tam 4 sekme ister" }
    // Çok büyük yazı ölçeğinde (ör. 2.0) ikon + yazı 60 dp'lik çubuğa sığmaz ve kesilir. Çubuğun içinde yazı
    // ölçeği en fazla 1.3'e sınırlanır; uygulamanın geri kalanı kullanıcının seçtiği ölçeği kullanmaya devam eder.
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(MaxBarFontScale)),
    ) {
        AppBottomBarContent(tabs, currentRoute, onSelect, onScan, modifier)
    }
}

private const val MaxBarFontScale = 1.3f

@Composable
private fun AppBottomBarContent(
    tabs: List<BottomBarTab>,
    currentRoute: String?,
    onSelect: (String) -> Unit,
    onScan: () -> Unit,
    modifier: Modifier,
) {
    // Dış kutu: kapsül + üstüne taşan düğmenin yeri. Taşan yarı üst boşlukta durur (dokunma alanı kutunun içinde kalsın).
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
            .height(BarHeight + CenterButtonRaise),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(BarHeight)
                .shadow(6.dp, RoundedCornerShape(50)),
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxSize(),
            ) {}
            val tabWidth = (maxWidth - CenterSlotWidth - BarInset * 2) / 4
            // Sekme i'nin sol kenarı: ilk ikisi baştan, son ikisi orta yuvanın sağından başlar.
            fun slotStart(i: Int) = BarInset + tabWidth * i + if (i >= 2) CenterSlotWidth else 0.dp

            val selectedIndex = tabs.indexOfFirst { it.route == currentRoute }
            // Hap: seçili sekmenin arkasında kayan yuvarlak. Konum ve genişlik ayrı ayrı yaylanır.
            if (selectedIndex >= 0) {
                val pillSpec = spring<Dp>(
                    dampingRatio = 0.6f,
                    stiffness = Spring.StiffnessMediumLow,
                )
                val pillX by animateDpAsState(slotStart(selectedIndex) + 4.dp, pillSpec, label = "pillX")
                val pillW by animateDpAsState(tabWidth - 8.dp, pillSpec, label = "pillW")
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        // Konum yalnızca yerleşim (layout) aşamasında okunur: kayarken bütün çubuk her karede yeniden
                        // oluşturulmaz (recomposition), sadece hap yer değiştirir.
                        .offset { IntOffset(pillX.roundToPx(), 0) }
                        .width(pillW.coerceAtLeast(0.dp))
                        .height(46.dp)
                        .clip(RoundedCornerShape(23.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                )
            }
            tabs.forEachIndexed { i, tab ->
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = slotStart(i))
                        .width(tabWidth)
                        .fillMaxSize(),
                ) {
                    BottomBarItem(tab = tab, selected = i == selectedIndex, onClick = { onSelect(tab.route) })
                }
            }
        }
        CenterScanButton(onClick = onScan, modifier = Modifier.align(Alignment.TopCenter))
    }
}

// Tek sekme: ikon + altında yazı. selectable: dokunma + "seçili" anlamı + Role.Tab bir arada.
@Composable
private fun BottomBarItem(tab: BottomBarTab, selected: Boolean, onClick: () -> Unit) {
    val fullLabel = stringResource(tab.fullLabelRes)
    val labelColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(250),
        label = "tabLabelColor",
    )
    val iconAlpha by animateFloatAsState(if (selected) 1f else 0.65f, tween(250), label = "tabIconAlpha")

    // Zıplama: ilerleme 0→1 giderken sin(pi*p) 0→1→0 çizer: ölçek 1→1.25→1, yukarı kayma 0→-3dp→0.
    // Açılışta (zaten seçili gelen sekme) zıplamaz: önceki durumla karşılaştırılır.
    val bounce = remember { Animatable(0f) }
    var wasSelected by remember { mutableStateOf(selected) }
    LaunchedEffect(selected) {
        if (selected && !wasSelected) {
            bounce.snapTo(0f)
            bounce.animateTo(1f, tween(350))
        } else if (!selected) {
            // Hızlı geçişte zıplama yarıda kesilebilir (sekme seçili olmaktan çıkınca bu etki iptal olur):
            // ikon büyümüş halde donmasın diye başa döndürülür.
            bounce.snapTo(0f)
        }
        wasSelected = selected
    }
    val lift = with(LocalDensity.current) { 3.dp.toPx() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(23.dp))
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
                interactionSource = remember { MutableInteractionSource() },
                indication = null, // geri bildirimi hap veriyor; dikdörtgen dalga (ripple) istemiyoruz
            )
            // TalkBack kısa yazı yerine tam adı okusun; içerideki Text/ikon'nin kendi anlamı silinir (aşağıda).
            .semantics { contentDescription = fullLabel },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp),
            modifier = Modifier.clearAndSetSemantics { },
        ) {
            Icon(
                imageVector = tab.icon,
                contentDescription = null,
                tint = labelColor,
                modifier = Modifier
                    .size(24.dp)
                    .alpha(iconAlpha)
                    .graphicsLayer {
                        val p = sin(PI.toFloat() * bounce.value)
                        scaleX = 1f + 0.25f * p
                        scaleY = 1f + 0.25f * p
                        translationY = -lift * p
                    },
            )
            Text(
                text = stringResource(tab.labelRes),
                style = MaterialTheme.typography.labelSmall,
                color = labelColor,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis, // sığmazsa harf ortadan kesilmesin, "…" ile bitsin
            )
        }
    }
}

// Ortadaki yükselmiş yuvarlak düğme: primary renkli daire + arka plan renginde 5 dp halka, tarama çerçevesi simgesi.
@Composable
private fun CenterScanButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.scan_fab)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, tween(100), label = "scanPress")
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        border = BorderStroke(5.dp, MaterialTheme.colorScheme.background),
        shadowElevation = 4.dp,
        modifier = modifier
            .size(CenterButtonSize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = ScanFrameIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}
