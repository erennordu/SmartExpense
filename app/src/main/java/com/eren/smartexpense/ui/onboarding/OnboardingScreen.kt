/*
 * OnboardingScreen.kt
 * ------------------------------------------------------------
 * Ne yapar: İlk açılış tanıtımı. 4 sayfa, yana kaydırarak geçilir. Her sayfada büyük ikon, başlık,
 *   tek cümle ve kendini tekrar eden küçük bir animasyonlu kart var. Sayfa 1-3'te sağ üstte "Atla",
 *   altta nokta göstergesi; son sayfada noktalar yerine tam genişlikte "Başla" düğmesi çıkar.
 *   Sayfa 3'te "Bildirimlere izin ver" düğmesi (Android 13+ için çalışma anı izni).
 * Kim çağırır: MainActivity.kt: tanıtım hiç görülmediyse uygulamanın yerine bunu çizer; menüdeki
 *   "Tanıtımı tekrar göster" de Routes.ONBOARDING ile açar. onFinish: tanıtım bitti (Atla ya da Başla).
 * Neyi çağırır:
 *   - notifications/ReminderNotifications.kt -> hasNotificationPermission (izin verilmiş mi?)
 *   - ui/theme/Theme.kt -> MaterialTheme.colorScheme ve extraColors (renkler; kullanıcının vurgu rengi buradan gelir)
 *   - res/values/strings_onboarding.xml (ve values-en) -> bütün yazılar
 */
package com.eren.smartexpense.ui.onboarding

import androidx.compose.material3.Icon
import com.eren.smartexpense.ui.components.AppIcons
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.saveable.rememberSaveable
import android.content.Intent
import android.content.ActivityNotFoundException
import android.Manifest
import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eren.smartexpense.R
import com.eren.smartexpense.notifications.hasNotificationPermission
import com.eren.smartexpense.ui.theme.extraColors

// Testlerin dile bağlı kalmadan düğmeleri ve sayfa başlıklarını bulması için sabit etiketler.
const val ONBOARDING_SKIP_TAG = "onboarding_skip"
const val ONBOARDING_START_TAG = "onboarding_start"
const val ONBOARDING_PAGER_TAG = "onboarding_pager"
const val ONBOARDING_PAGE_TITLE_TAG_PREFIX = "onboarding_title_" // sonuna sayfa numarası (0..3) eklenir

private const val PAGE_COUNT = 4
private const val LOOP_MILLIS = 2400

private class OnboardingPage(val icon: ImageVector, val titleRes: Int, val bodyRes: Int)

private val pages = listOf(
    OnboardingPage(AppIcons.Receipt, R.string.onboarding_page1_title, R.string.onboarding_page1_body),
    OnboardingPage(AppIcons.Chart, R.string.onboarding_page2_title, R.string.onboarding_page2_body),
    OnboardingPage(AppIcons.Bell, R.string.onboarding_page3_title, R.string.onboarding_page3_body),
    OnboardingPage(AppIcons.Sparkle, R.string.onboarding_page4_title, R.string.onboarding_page4_body),
)

@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    // rememberPagerState: şu anki sayfayı tutar. İçeride rememberSaveable kullandığı için telefon
    // döndürülünce (Activity yeniden kurulunca) sayfa kaybolmaz.
    val pagerState = rememberPagerState(pageCount = { PAGE_COUNT })
    val isLastPage = pagerState.currentPage == PAGE_COUNT - 1

    // safeDrawingPadding: durum çubuğu / çentik / klavye altına içerik girmesin diye kenar boşluğu bırakır.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
    ) {
        // Üst satır: "Atla" sağda. Son sayfada gizli ama yer tutar, sayfalar zıplamasın.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!isLastPage) {
                TextButton(onClick = onFinish, modifier = Modifier.testTag(ONBOARDING_SKIP_TAG)) {
                    Text(stringResource(R.string.onboarding_skip))
                }
            }
        }

        // HorizontalPager: sayfaları yan yana dizer, parmakla kaydırınca geçiş yapar.
        // Lambda her sayfa için page numarasıyla çağrılır; sadece görünen sayfalar kurulur.
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag(ONBOARDING_PAGER_TAG),
        ) { page ->
            OnboardingPageContent(page = page)
        }

        // Alt alan: son sayfada "Başla", diğerlerinde noktalar.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (isLastPage) {
                Button(
                    onClick = onFinish,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag(ONBOARDING_START_TAG),
                ) {
                    Text(stringResource(R.string.onboarding_start), fontWeight = FontWeight.SemiBold)
                }
            } else {
                DotIndicator(current = pagerState.currentPage, count = PAGE_COUNT)
            }
        }
    }
}

// Nokta göstergesi: aktif nokta daha geniş ve primary renkte.
@Composable
private fun DotIndicator(current: Int, count: Int) {
    val description = stringResource(R.string.onboarding_page_indicator, current + 1, count)
    Row(
        modifier = Modifier.semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            val active = index == current
            Box(
                modifier = Modifier
                    .height(8.dp)
                    .width(if (active) 24.dp else 8.dp)
                    .clip(CircleShape)
                    .background(
                        if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                    ),
            )
        }
    }
}

@Composable
private fun OnboardingPageContent(page: Int) {
    val data = pages[page]
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Büyük ikon, primaryContainer renkli bir daire içinde.
        Box(
            modifier = Modifier
                .size(136.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(data.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(80.dp))
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = stringResource(data.titleRes),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag(ONBOARDING_PAGE_TITLE_TAG_PREFIX + page),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(data.bodyRes),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.extraColors.text2,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        MiniCard(page = page)
        if (page == 2) {
            Spacer(Modifier.height(20.dp))
            NotificationPermissionButton()
        }
    }
}

// Telefonun "animasyon ölçeği" 0 ise (geliştirici seçeneği / erişilebilirlik) animasyon istemiyor demektir.
private fun animationsDisabled(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

// Küçük animasyonlu kart. progress 0..1 arası döner; her sayfa progress'e göre kendi sahnesini çizer.
@Composable
private fun MiniCard(page: Int) {
    val context = LocalContext.current
    val reduced = remember { animationsDisabled(context) }
    // rememberInfiniteTransition: sonsuza kadar tekrar eden animasyon kurar. Restart: bitince başa sarar.
    val transition = rememberInfiniteTransition(label = "onboarding_loop")
    val looping by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(LOOP_MILLIS, easing = LinearEasing), RepeatMode.Restart),
        label = "onboarding_progress",
    )
    // Azaltılmış hareket: animasyon yok, hep bitmiş hali göster.
    val progress = if (reduced) 1f else looping

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (page) {
                0 -> ReceiptScene(progress)
                1 -> BarsScene(progress)
                2 -> ReminderScene(progress)
                else -> ChatScene(progress)
            }
        }
    }
}

// Bir değerin [start, start+0.25] aralığında 0'dan 1'e çıkmasını sağlar (sırayla beliren satırlar için).
private fun step(progress: Float, start: Float): Float = ((progress - start) / 0.25f).coerceIn(0f, 1f)

@Composable
private fun ReceiptScene(progress: Float) {
    val labels = listOf(
        stringResource(R.string.onboarding_card_store),
        stringResource(R.string.onboarding_card_amount),
        stringResource(R.string.onboarding_card_date),
    )
    labels.forEachIndexed { i, label ->
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .fillMaxWidth()
                .alpha(step(progress, 0.1f + i * 0.25f)),
        )
    }
}

@Composable
private fun BarsScene(progress: Float) {
    val bars = listOf(
        stringResource(R.string.onboarding_card_food) to 0.8f,
        stringResource(R.string.onboarding_card_transport) to 0.5f,
        stringResource(R.string.onboarding_card_market) to 0.65f,
    )
    bars.forEachIndexed { i, (label, target) ->
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.extraColors.text2)
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outlineVariant),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth((target * step(progress, i * 0.15f)).coerceAtLeast(0.02f))
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}

@Composable
private fun ReminderScene(progress: Float) {
    val visible = step(progress, 0.1f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = ((1f - visible) * 48).dp)
            .alpha(visible),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.onboarding_card_reminder), style = MaterialTheme.typography.bodyLarge)
        Text(
            stringResource(R.string.onboarding_card_reminder_amount),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

// ColumnScope: Modifier.align(...) sadece Column'un içinde yazılabilir; o yüzden bu fonksiyon ColumnScope'un uzantısı.
@Composable
private fun ColumnScope.ChatScene(progress: Float) {
    Text(
        text = stringResource(R.string.onboarding_card_question),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier
            .align(Alignment.End)
            .alpha(step(progress, 0.05f))
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primary)
            .padding(10.dp),
    )
    Text(
        text = stringResource(R.string.onboarding_card_answer),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .alpha(step(progress, 0.45f))
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.extraColors.aiContainer)
            .padding(10.dp),
    )
}

@Composable
private fun NotificationPermissionButton() {
    val context = LocalContext.current
    // İzin durumu bir State: değişince düğme kendiliğinden "açık" haline döner.
    var granted by remember { mutableStateOf(hasNotificationPermission(context)) }

    // rememberLauncherForActivityResult: sistemin izin penceresini açar, sonucu callback'e verir.
    // Sonuç gelince durumu yeniden okuruz (kullanıcı reddetmiş de olabilir).
    // denied: kullanıcı izin penceresinde reddetti. Android iki redden sonra pencereyi bir daha göstermez;
    // o yüzden reddedildikten sonraki dokunuş telefonun bu uygulamaya ait bildirim ayarlarını açar.
    var denied by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = hasNotificationPermission(context)
        denied = !granted
    }

    if (granted) {
        OutlinedButton(onClick = {}, enabled = false) {
            Text(stringResource(R.string.onboarding_notifications_on))
        }
    } else {
        OutlinedButton(onClick = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !denied) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                // İzin penceresi gösterilemiyorsa (reddedildi ya da Android 12 ve öncesinde bildirimler kapalı)
                // telefonun bildirim ayarını aç. ActivityNotFoundException: o ekran yoksa çökme.
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                try {
                    context.startActivity(intent)
                } catch (_: ActivityNotFoundException) {
                }
            }
        }) {
            Text(stringResource(R.string.onboarding_allow_notifications))
        }
    }
}
