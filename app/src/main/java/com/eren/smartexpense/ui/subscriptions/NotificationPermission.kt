/*
 * NotificationPermission.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   rememberAskNotificationPermissionOnce(): kullanıcı İLK aboneliğini kaydedince bildirim iznini (POST_NOTIFICATIONS)
 *   isteyen bir fonksiyon döndürür. İzin penceresi bir kez gösterilir; sorulduğu SharedPreferences'ta
 *   ("notification_permission_asked") saklanır, uygulama kapanıp açılsa da bir daha sorulmaz.
 *
 * Ne işe yarar:
 *   Android 13 (API 33) ve üstünde bildirim göstermek için kullanıcının izni gerekir. Yaklaşan ödeme
 *   hatırlatmaları bildirimle geldiği için izni, ihtiyaç doğduğu anda (ilk abonelik) soruyoruz.
 *   Android 12 ve altında izin gerekmez, fonksiyon hiçbir şey yapmaz.
 *
 * Kullandığı dosyalar:
 *   - Android: ActivityResultContracts.RequestPermission, SharedPreferences
 *
 * Bu dosyayı kullananlar:
 *   - ui/home/HomeRoute.kt -> ana sayfadaki "Abonelik ekle" kaydından sonra
 *   - ui/ask/AskRoute.kt -> asistandan abonelik kaydedilince
 *   - ui/subscriptions/SubscriptionsRoute.kt -> Abonelikler listesindeki kayıttan sonra
 */
package com.eren.smartexpense.ui.subscriptions

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

private const val PREFS_NAME = "smartexpense_prefs"
private const val KEY_ASKED = "notification_permission_asked"

// Döndürülen fonksiyonu "ilk abonelik kaydedildi" anında çağır.
@Composable
fun rememberAskNotificationPermissionOnce(): () -> Unit {
    val context = LocalContext.current
    // rememberLauncherForActivityResult: izin penceresini açan "kumanda"; sonucu (verildi/verilmedi) şimdilik umursamıyoruz.
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    return remember(context, launcher) {
        {
            if (Build.VERSION.SDK_INT >= 33) {
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                if (!prefs.getBoolean(KEY_ASKED, false)) {
                    // Önce "soruldu" diye işaretle: pencere açıkken uygulama kapansa bile ikinci kez sorulmaz.
                    prefs.edit().putBoolean(KEY_ASKED, true).apply()
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }
}
