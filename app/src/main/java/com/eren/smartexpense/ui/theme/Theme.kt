/*
 * Theme.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   SmartExpenseTheme adında bir "kap" tanımlar. İçine konan her ekran bu temanın
 *   renklerini ve yazı stillerini kullanır. Renk şemasını şöyle seçer:
 *     - Android 12+ ise: telefonun duvar kâğıdından üretilen renkler (dynamic color)
 *     - Değilse: Color.kt'deki renklerden kurulan koyu ya da açık şema
 *   Telefon koyu moddaysa koyu, değilse açık renkler kullanılır.
 *   Bu dosya Android Studio şablonundan geldi; açıklamalar sonradan eklendi.
 *
 * Ne işe yarar:
 *   Uygulamanın görünüşü (UI katmanı) tek bir yerden yönetiliyor. Ekranlarda renk yazmak
 *   yerine MaterialTheme.colorScheme.xxx ve MaterialTheme.typography.xxx diyoruz;
 *   doğru renk ve yazı stili buradan geliyor. Koyu tema desteği de bu sayede kendiliğinden çalışıyor.
 *
 * Kullandığı dosyalar:
 *   - ui/theme/Color.kt -> Purple80, Purple40 gibi renkler
 *   - ui/theme/Type.kt  -> Typography (yazı stilleri)
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt                   -> bütün uygulamayı SmartExpenseTheme { } içine alıyor
 *   - ui/home/HomeScreen.kt             -> önizlemelerde (Preview) aynı temayı kullanıyor
 *   - ui/addexpense/AddExpenseScreen.kt -> önizlemelerde (Preview) aynı temayı kullanıyor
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

// Renk şeması (color scheme): Material 3'ün "hangi iş için hangi renk" tablosu.
// primary: ana renk (butonlar, vurgular), secondary/tertiary: yardımcı renkler.
// Burada yazmadığımız renkler (background, surface, onPrimary...) Material'ın varsayılanlarıyla gelir;
// istersek onları da buraya ekleyip değiştirebiliriz.
//
// Koyu mod için şema: koyu zeminde iyi okunsun diye açık tonlar (80'ler) seçilmiş.
private val DarkColorScheme = darkColorScheme(
    primary = Purple80,
    secondary = PurpleGrey80,
    tertiary = Pink80
)

// Açık mod için şema: açık zeminde iyi okunsun diye koyu tonlar (40'lar) seçilmiş.
private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40
)

@Composable
fun SmartExpenseTheme(
    // Telefon koyu modda mı? Varsayılan olarak telefonun ayarına bakıyor.
    darkTheme: Boolean = isSystemInDarkTheme(),
    // dynamicColor: Android 12 ve üstünde renkleri kullanıcının duvar kâğıdından üretir.
    // false yapılırsa her telefonda Color.kt'deki renkler kullanılır.
    dynamicColor: Boolean = true,
    // content: temanın içine konan ekran. MainActivity'de { } içine yazdığımız şey buraya geliyor.
    // @Composable () -> Unit: parametre almayan, ekrana bir şey çizen fonksiyon.
    content: @Composable () -> Unit
) {
    // when: birden fazla koşul arasından ilk doğru olanı seçer (if-else zincirinin kısa hali).
    val colorScheme = when {
        // 1) Dinamik renk açıksa ve telefon Android 12 (S) veya üstüyse -> duvar kâğıdı renkleri.
        //    Eski telefonlarda bu fonksiyonlar yok, o yüzden sürüm kontrolü şart.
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
