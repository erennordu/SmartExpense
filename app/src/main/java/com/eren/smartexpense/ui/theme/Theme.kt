/*
 * Theme.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   SmartExpenseTheme adında bir "kap" tanımlar. İçine konan her ekran
 *   bu temanın renklerini ve yazı stillerini kullanır. Telefon koyu moddaysa
 *   koyu renkleri, değilse açık renkleri seçer.
 *
 * Ne işe yarar:
 *   Uygulamanın görünüşü tek bir yerden yönetiliyor. Ekranlarda renk yazmak
 *   yerine MaterialTheme.colorScheme.xxx diyoruz, doğru renk buradan geliyor.
 *   Koyu tema desteği de bu sayede kendiliğinden çalışıyor.
 *
 * Kullandığı dosyalar:
 *   - ui/theme/Color.kt -> Purple80, Purple40 gibi renkler
 *   - ui/theme/Type.kt  -> Typography (yazı stilleri)
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt       -> bütün uygulamayı SmartExpenseTheme { } içine alıyor
 *   - ui/home/HomeScreen.kt -> önizlemede (Preview) aynı temayı kullanıyor
 */
package com.eren.smartexpense.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

// Koyu mod için renk şeması. Koyu zeminde iyi okunsun diye açık tonlar (80'ler) seçilmiş.
// primary: ana renk (butonlar, vurgular), secondary/tertiary: yardımcı renkler.
private val DarkColorScheme = darkColorScheme(
    primary = Purple80,
    secondary = PurpleGrey80,
    tertiary = Pink80
)

// Açık mod için renk şeması. Açık zeminde iyi okunsun diye koyu tonlar (40'lar) seçilmiş.
private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40

    /* Other default colors to override
    background = Color(0xFFFFFBFE),
    surface = Color(0xFFFFFBFE),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = Color(0xFF1C1B1F),
    onSurface = Color(0xFF1C1B1F),
    */
)

@Composable
fun SmartExpenseTheme(
    // Telefon koyu modda mı? Varsayılan olarak telefonun ayarına bakıyor.
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    // dynamicColor: Android 12 ve üstünde renkleri kullanıcının duvar kâğıdından üretir.
    dynamicColor: Boolean = true,
    // content: temanın içine konan ekran. MainActivity'de { } içine yazdığımız şey buraya geliyor.
    content: @Composable () -> Unit
) {
    // when: birden fazla koşul arasından ilk doğru olanı seçer (if-else zincirinin kısa hali).
    val colorScheme = when {
        // 1) Dinamik renk açıksa ve telefon Android 12 (S) veya üstüyse -> duvar kâğıdı renkleri
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        // 2) Değilse, koyu moddaysa yukarıdaki koyu şema
        darkTheme -> DarkColorScheme
        // 3) Hiçbiri değilse açık şema
        else -> LightColorScheme
    }

    // Seçilen renkleri ve yazı stillerini içerideki her şeye uygular.
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
