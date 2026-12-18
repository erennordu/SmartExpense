/*
 * AppMenuDrawer.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfadaki ☰ simgesinin açtığı, ekranın SAĞINDAN kayarak gelen menü (çekmece / drawer).
 *   Üstte logo, "SmartExpense" ve sürüm; altında beş satır: Borçlarım, Ayarlar, Bildirimler, Hakkında, Tanıtımı tekrar göster.
 *
 * Neden sağdan: Material 3'ün hazır çekmecesi (ModalNavigationDrawer) yazının yönüne göre açılır: soldan sağa
 *   dillerde soldan. Simge sağ üstte olduğu için menünün sağdan gelmesi daha doğal. Hile: çekmeceyi
 *   "sağdan sola" (Rtl) yön içinde çiziyoruz, böylece sağdan açılıyor; içindekileri (menü yazıları ve
 *   uygulamanın kendisi) yeniden "soldan sağa"ya (Ltr) çeviriyoruz ki yazılar ve düzen bozulmasın.
 *   TR ve EN ikisi de soldan sağa yazıldığı için bu güvenli.
 *
 * Kim çağırır:
 *   - MainActivity.kt -> uygulamanın Scaffold'unu bunun içine koyar; satır seçilince ilgili sayfaya gider.
 *
 * gesturesEnabled = drawerState.isOpen: menü kapalıyken kenardan kaydırma ile açılmaz (ekranlardaki yatay
 *   kaydırmalarla, örneğin harcama satırını kaydırarak silmeyle karışmasın); açıkken kaydırarak kapatılabilir.
 */
package com.eren.smartexpense.ui.menu

import androidx.compose.material3.Icon
import com.eren.smartexpense.ui.components.AppIcons
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DrawerState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.BuildConfig
import com.eren.smartexpense.R

// Menünün satırları, yukarıdan aşağı sırasıyla. icon: AppIcons.kt'deki ikon.
enum class AppMenuItem(val icon: ImageVector, @param:StringRes val labelRes: Int) {
    PAYMENTS(AppIcons.Check, R.string.payments_title),
    DEBTS(AppIcons.Card, R.string.menu_debts),
    INCOME(AppIcons.Wallet, R.string.menu_income),
    SETTINGS(AppIcons.Sliders, R.string.menu_settings),
    NOTIFICATIONS(AppIcons.Bell, R.string.menu_notifications),
    ABOUT(AppIcons.Info, R.string.menu_about),
    ONBOARDING(AppIcons.Book, R.string.menu_onboarding),
}

const val APP_MENU_TAG = "app_menu"

@Composable
fun AppMenuDrawer(
    drawerState: DrawerState,
    onSelect: (AppMenuItem) -> Unit,
    content: @Composable () -> Unit,
) {
    // Menü açıkken geri tuşu menüyü kapatsın (yoksa ana sayfada uygulamadan çıkardı).
    // BackHandler sadece enabled = true iken geri tuşunu yakalar.
    val scope = rememberCoroutineScope()
    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = drawerState.isOpen,
            drawerContent = {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    // drawerShape: menü sağdan geldiği için yuvarlak köşeler iç kenarda (solda) olmalı.
                    ModalDrawerSheet(
                        modifier = Modifier.testTag(APP_MENU_TAG),
                        drawerShape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp),
                    ) {
                        MenuHeader()
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                        AppMenuItem.entries.forEach { item ->
                            NavigationDrawerItem(
                                label = { Text(stringResource(item.labelRes)) },
                                icon = { Icon(item.icon, contentDescription = null) },
                                selected = false,
                                onClick = { onSelect(item) },
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )
                        }
                    }
                }
            },
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                content()
            }
        }
    }
}

// Menünün başı: uygulama simgesi (logo), adı ve sürümü. Logo iki katmandan oluşuyor (zemin + ön plan),
// uygulama simgesiyle aynı çizimler; painterResource uyarlanabilir simgeyi (mipmap) doğrudan çizemediği için
// iki katmanı üst üste koyuyoruz.
@Composable
private fun MenuHeader() {
    Row(
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))) {
            Image(painterResource(R.drawable.ic_launcher_background), contentDescription = null)
            Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null)
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.menu_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
