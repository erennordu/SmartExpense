/*
 * AccentColor.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Kullanıcının seçtiği vurgu rengini (mor, mavi, yeşil, turuncu, pembe) ve her rengin açık/koyu
 *   temadaki dört tonunu tutar. Vurgu rengi: düğmeler, seçili sekme, "Fiş tara" düğmesi, ilerleme çubukları.
 *   Kategori renkleri (CategoryVisuals.kt) bundan etkilenmez.
 *
 * Kim çağırır:
 *   - SettingsRepository  -> kayıttan okurken accentFromStored, yazarken accent.name
 *   - ui/theme/Theme.kt   -> SmartExpenseTheme(accent) içinde accentPalette ile Material renklerini kurar
 *   - Ayarlar sayfası     -> seçici yuvarlakların rengi için swatch()
 *
 * Varsayılan BLUE: uygulamanın bugüne kadarki rengi (#2457D6). Her tonun yazı/zemin kontrastı en az 4.5:1
 * (AccentColorTest bunu kontrol eder), yani düğme üstündeki yazı her temada okunur.
 */
package com.eren.smartexpense.data.settings

import androidx.compose.ui.graphics.Color

// Sıra, Ayarlar'daki yuvarlakların soldan sağa sırasıdır.
enum class AccentColor { PURPLE, BLUE, GREEN, ORANGE, PINK }

// Kayıtta enum'un adı ("GREEN") yazı olarak durur. Kayıt yoksa ya da bozuksa BLUE (bugünkü renk).
fun accentFromStored(stored: String?): AccentColor =
    AccentColor.entries.firstOrNull { it.name == stored } ?: AccentColor.BLUE

// Bir vurgu renginin Material 3'teki dört görevi:
//   primary: düğme zemini · onPrimary: düğme yazısı · primaryContainer: seçili sekme/çip zemini
//   onPrimaryContainer: o zeminin üstündeki yazı ve simge
data class AccentPalette(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
)

// when: her renk ve tema için tonları verir. Koyu temada açık (pastel) tonlar, açık temada koyu tonlar
// kullanılır; böylece zeminle aradaki fark iki temada da yeterli kalır.
fun accentPalette(accent: AccentColor, dark: Boolean): AccentPalette = when (accent) {
    AccentColor.PURPLE -> if (dark) {
        AccentPalette(Color(0xFFC4B0FF), Color(0xFF23124A), Color(0xFF33284D), Color(0xFFC4B0FF))
    } else {
        AccentPalette(Color(0xFF6B3FC8), Color(0xFFFFFFFF), Color(0xFFEEE8FB), Color(0xFF6B3FC8))
    }
    AccentColor.BLUE -> if (dark) {
        AccentPalette(Color(0xFF9DB5FF), Color(0xFF0E1A3D), Color(0xFF26304D), Color(0xFF9DB5FF))
    } else {
        AccentPalette(Color(0xFF2457D6), Color(0xFFFFFFFF), Color(0xFFE3EAFB), Color(0xFF2457D6))
    }
    AccentColor.GREEN -> if (dark) {
        AccentPalette(Color(0xFF8FD8A8), Color(0xFF0B2E19), Color(0xFF1F3A2A), Color(0xFF8FD8A8))
    } else {
        AccentPalette(Color(0xFF1A6B3D), Color(0xFFFFFFFF), Color(0xFFE2F3E8), Color(0xFF1A6B3D))
    }
    AccentColor.ORANGE -> if (dark) {
        AccentPalette(Color(0xFFFFB784), Color(0xFF3D1A00), Color(0xFF45291A), Color(0xFFFFB784))
    } else {
        AccentPalette(Color(0xFFA84B0C), Color(0xFFFFFFFF), Color(0xFFFCEBDD), Color(0xFFA84B0C))
    }
    AccentColor.PINK -> if (dark) {
        AccentPalette(Color(0xFFFFA9CB), Color(0xFF47102B), Color(0xFF4A2236), Color(0xFFFFA9CB))
    } else {
        AccentPalette(Color(0xFFB0306A), Color(0xFFFFFFFF), Color(0xFFFBE4EE), Color(0xFFB0306A))
    }
}

// Ayarlar'daki seçici yuvarlağın rengi: açık temadaki ana ton (iki temada da tanınır bir renk).
fun AccentColor.swatch(): Color = accentPalette(this, dark = false).primary
