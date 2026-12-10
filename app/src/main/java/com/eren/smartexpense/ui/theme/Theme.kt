/*
 * Theme.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   SmartExpenseTheme adında bir "kap" tanımlar. İçine konan her ekran bu temanın renklerini ve
 *   yazı stillerini kullanır. darkTheme true ise koyu, false ise açık HCI renkleri seçilir. MainActivity
 *   darkTheme'i kullanıcının seçiminden (Telefonun ayarı / Açık / Koyu) hesaplayıp verir.
 *   Ayrıca ExtraColors'u tanımlar: Material'ın renk şemasında karşılığı olmayan renk görevleri
 *   (ikinci yazı, artış/azalış, uyarı, yapay zekâ). Ekranlar bunlara MaterialTheme.extraColors ile ulaşır.
 *
 * Ne işe yarar:
 *   Uygulamanın görünüşü tek bir yerden yönetiliyor. Ekranlarda renk yazmak yerine
 *   MaterialTheme.colorScheme.xxx, MaterialTheme.extraColors.xxx ve MaterialTheme.typography.xxx diyoruz;
 *   doğru renk buradan geliyor. Koyu tema desteği de bu sayede kendiliğinden çalışıyor.
 *   Eskiden Android 12+ telefonlarda duvar kâğıdından renk üretiliyordu (dynamic color); HCI tasarımı
 *   sabit marka renkleri istediği için bu kaldırıldı: uygulama her telefonda aynı görünür.
 *
 * Kullandığı dosyalar:
 *   - ui/theme/Color.kt -> LightPrimary, DarkUp gibi renk jetonları
 *   - ui/theme/Type.kt  -> Typography (yazı stilleri)
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt                   -> bütün uygulamayı SmartExpenseTheme(darkTheme) { } içine alıyor
 *   - MaterialTheme.extraColors ile (text2 soluk yazı, up/down artış-azalış, warn uyarı, ai yapay zekâ renkleri):
 *       ui/components/ChangeChip.kt, ui/home/HomeScreen.kt, ui/expenses/ExpensesScreen.kt,
 *       ui/summary/SummaryScreen.kt, ui/ask/AskScreen.kt, ui/ask/AnswerText.kt,
 *       ui/addexpense/AddExpenseScreen.kt, ui/addexpense/ExpenseFormParts.kt,
 *       ui/states/StateViews.kt, ui/states/CameraIntroScreen.kt, ui/states/ScanErrorSheet.kt
 *   - ekranların önizlemeleri (Preview) ve androidTest'teki ekran testleri -> SmartExpenseTheme { } ile aynı temayı kullanıyor
 */
package com.eren.smartexpense.ui.theme

import com.eren.smartexpense.data.settings.AccentColor
import com.eren.smartexpense.data.settings.accentPalette
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Material'ın renk şemasında (ColorScheme) olmayan renk görevleri.
 *   text2                -> ikinci (soluk) yazı: açıklamalar, etiketler
 *   up / upContainer     -> harcama ARTTI: ▲ çipinin yazısı / zemini (kırmızı)
 *   down / downContainer -> harcama AZALDI: ▼ çipinin yazısı / zemini (yeşil)
 *   warn / warnContainer / warnBorder -> "⚠ Kontrol et" kartı: yazı / zemin / çerçeve (sarı)
 *   ai / aiContainer     -> yapay zekâ vurgusu (✨): yazı / zemin (mor)
 */
// @Immutable: Compose'a "bu nesnenin alanları hiç değişmez" sözü. Compose da bu sayede gereksiz
// yeniden çizimleri atlayabilir.
@Immutable
data class ExtraColors(
    val text2: Color,
    val up: Color,
    val upContainer: Color,
    val down: Color,
    val downContainer: Color,
    val warn: Color,
    val warnContainer: Color,
    val warnBorder: Color,
    val ai: Color,
    val aiContainer: Color,
)

private val LightExtraColors = ExtraColors(
    text2 = LightText2,
    up = LightUp,
    upContainer = LightUpContainer,
    down = LightDown,
    downContainer = LightDownContainer,
    warn = LightWarn,
    warnContainer = LightWarnContainer,
    warnBorder = LightWarnBorder,
    ai = LightAi,
    aiContainer = LightAiContainer,
)

private val DarkExtraColors = ExtraColors(
    text2 = DarkText2,
    up = DarkUp,
    upContainer = DarkUpContainer,
    down = DarkDown,
    downContainer = DarkDownContainer,
    warn = DarkWarn,
    warnContainer = DarkWarnContainer,
    warnBorder = DarkWarnBorder,
    ai = DarkAi,
    aiContainer = DarkAiContainer,
)

// CompositionLocal: bir değeri ekran ağacının içine "havadan" dağıtmanın yolu. Parametre olarak her
// fonksiyona tek tek geçirmek yerine, üstte bir kez "provide" edilir (CompositionLocalProvider),
// alttaki her Composable onu .current ile okur. MaterialTheme.colorScheme de aslında böyle çalışır.
// staticCompositionLocalOf: değeri neredeyse hiç değişmeyenler için (tema renkleri böyle); değişirse
// altındaki her şey baştan çizilir, ama okuyanları tek tek takip etmediği için daha ucuzdur.
// { LightExtraColors }: hiç provide edilmemişse (ör. temasız bir test) kullanılacak varsayılan değer.
private val LocalExtraColors = staticCompositionLocalOf { LightExtraColors }

// Material şeması. Mockup'taki her CSS rengini Material'ın bir görevine eşliyoruz:
//   background = --bg, surface = --sf, surfaceVariant = --sv, onSurface = --tx, onSurfaceVariant = --tx2
//   outline = --ol, primary = --p, onPrimary = --onp, primaryContainer = --pc, error = --up
// surfaceContainer* : Material 3 bileşenlerinin zeminleri (alt sayfa, pencere, menü) bunlardan gelir;
//   kart zemini (--sf) olsun diye surface'e eşitledik. En yükseği (Highest) --sv: dolu kutular için.
// secondaryContainer: NavigationBar'ın seçili sekme "hap"ı varsayılan olarak bu rengi kullanır -> --pc.
// inverseSurface / inverseOnSurface / inversePrimary: Snackbar'ın zemini / yazısı / "GERİ AL" rengi
//   (mockup'taki .snack: açık temada koyu, koyu temada açık bir şerit).
private val LightColors = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightPrimary,
    secondary = LightPrimary,
    onSecondary = LightOnPrimary,
    secondaryContainer = LightPrimaryContainer,
    onSecondaryContainer = LightText,
    tertiary = LightAi,
    tertiaryContainer = LightAiContainer,
    onTertiaryContainer = LightText,
    background = LightBackground,
    onBackground = LightText,
    surface = LightSurface,
    onSurface = LightText,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightText2,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurface,
    surfaceContainerHighest = LightSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutline,
    error = LightUp,
    onError = LightOnPrimary,
    errorContainer = LightUpContainer,
    onErrorContainer = LightUp,
    inverseSurface = Color(0xFF2B2D33),
    inverseOnSurface = Color(0xFFF1F2F5),
    inversePrimary = Color(0xFFA8C0FF),
)

private val DarkColors = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkPrimary,
    secondary = DarkPrimary,
    onSecondary = DarkOnPrimary,
    secondaryContainer = DarkPrimaryContainer,
    onSecondaryContainer = DarkText,
    tertiary = DarkAi,
    tertiaryContainer = DarkAiContainer,
    onTertiaryContainer = DarkText,
    background = DarkBackground,
    onBackground = DarkText,
    surface = DarkSurface,
    onSurface = DarkText,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkText2,
    surfaceContainerLowest = DarkSurface,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurface,
    surfaceContainerHighest = DarkSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
    error = DarkUp,
    onError = DarkOnPrimary,
    errorContainer = DarkUpContainer,
    onErrorContainer = DarkUp,
    inverseSurface = DarkText,
    inverseOnSurface = LightText,
    inversePrimary = LightPrimary,
)

/**
 * Ekranların ek renklere ulaşma yolu: MaterialTheme.extraColors.up gibi.
 * Bu bir "extension property": MaterialTheme'e dışarıdan eklenmiş bir alan. MaterialTheme'in kodunu
 * değiştirmeden ona yeni bir şey eklemiş gibi kullanabiliyoruz.
 * @Composable: değeri CompositionLocal'dan (.current) okuduğu için sadece Composable içinde okunabilir.
 * @ReadOnlyComposable: "sadece okuyor, ekrana bir şey çizmiyor" demek; Compose bunu daha ucuz çalıştırır.
 */
val MaterialTheme.extraColors: ExtraColors
    @Composable
    @ReadOnlyComposable
    get() = LocalExtraColors.current

@Composable
fun SmartExpenseTheme(
    // Telefon koyu modda mı? Varsayılan olarak telefonun ayarına bakıyor.
    darkTheme: Boolean = isSystemInDarkTheme(),
    // accent: kullanıcının seçtiği vurgu rengi (Ayarlar > Görünüm). Varsayılan BLUE = bugünkü renk.
    accent: AccentColor = AccentColor.BLUE,
    // content: temanın içine konan ekran. MainActivity'de { } içine yazdığımız şey buraya geliyor.
    // @Composable () -> Unit: parametre almayan, ekrana bir şey çizen fonksiyon.
    content: @Composable () -> Unit,
) {
    // if bir ifade (değer üretir): koyu moddaysa koyu renkler, değilse açık renkler.
    // copy: hazır şemanın sadece vurgu rengiyle ilgili görevlerini değiştirip geri kalanını aynen tutar.
    // secondary/secondaryContainer da değişir: alt sekmedeki seçili "hap" bu rengi kullanıyor.
    val base = if (darkTheme) DarkColors else LightColors
    val palette = accentPalette(accent, darkTheme)
    val colorScheme = base.copy(
        primary = palette.primary,
        onPrimary = palette.onPrimary,
        primaryContainer = palette.primaryContainer,
        onPrimaryContainer = palette.onPrimaryContainer,
        secondary = palette.primary,
        onSecondary = palette.onPrimary,
        secondaryContainer = palette.primaryContainer,
    )
    val extraColors = if (darkTheme) DarkExtraColors else LightExtraColors

    // CompositionLocalProvider: içindeki her şey LocalExtraColors.current dediğinde extraColors'u alır.
    CompositionLocalProvider(LocalExtraColors provides extraColors) {
        // Seçilen renkleri ve yazı stillerini içerideki her şeye uygular.
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content,
        )
    }
}
