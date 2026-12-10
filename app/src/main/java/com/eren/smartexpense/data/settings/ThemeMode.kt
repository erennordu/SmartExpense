/*
 * ThemeMode.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Kullanıcının seçebileceği üç tema seçeneğini tanımlar (Telefona uy / Açık / Koyu) ve iki küçük
 *   yardımcı fonksiyon verir:
 *     themeModeFromStored -> diskte saklanan yazıyı ("DARK" gibi) ThemeMode'a çevirir
 *     isDark              -> seçilen mod ve telefonun durumuna göre "şimdi koyu tema mı?" sorusunu cevaplar
 *
 * Ne işe yarar:
 *   Tema seçimi SettingsRepository'de yazı olarak saklanır (enum'un adı). Okurken kayıt bozuk, boş ya da
 *   eski bir değer olabilir; o zaman uygulama çökmesin diye SYSTEM'e (telefona uy) dönülür.
 *   İki fonksiyon da saf (Android'e bağlı değil), bu yüzden bilgisayarda hızlıca test edilebilir.
 *
 * Kullandığı dosyalar:
 *   - Yok (sadece Kotlin'in kendi özellikleri).
 *
 * Bu dosyayı kullananlar:
 *   - data/settings/SettingsRepository.kt -> AppSettings.themeMode alanı; kaydı themeModeFromStored ile okur,
 *                                            mode.name olarak yazar
 *   - MainViewModel.kt                    -> setThemeMode(mode) ile seçimi depoya iletir
 *   - MainActivity.kt                     -> isDark ile darkTheme'i hesaplar (tema ve sistem çubukları buna uyar)
 *   - ui/settings/ThemeDialog.kt, SettingsDialog.kt -> labelRes ile seçeneğin adını ekranda gösterir
 *   - test/.../ThemeModeTest.kt           -> iki fonksiyonu kontrol eder
 */
package com.eren.smartexpense.data.settings

// enum class: sınırlı sayıda, önceden bilinen değerlerden oluşan tip. Burada sadece üç tema seçeneği olabilir.
enum class ThemeMode {
    SYSTEM, // telefonun açık/koyu ayarını izle
    LIGHT,  // her zaman açık tema
    DARK,   // her zaman koyu tema
}

// entries: enum'daki bütün seçenekler. firstOrNull: adı eşleşen ilk seçeneği verir, yoksa null döner.
// "?:" (Elvis operatörü): soldaki null ise sağdaki değeri kullan. Yani null, boş, küçük harfli ("dark")
// ya da bilinmeyen ("BLUE") bir değer SYSTEM olur. Eşleşme büyük-küçük harfe duyarlıdır.
fun themeModeFromStored(value: String?): ThemeMode =
    ThemeMode.entries.firstOrNull { it.name == value } ?: ThemeMode.SYSTEM

// Extension function: "ThemeMode." ile başlaması, fonksiyonu ThemeMode'un kendi fonksiyonuymuş gibi
// çağırmamızı sağlar (mode.isDark(...)). "this" burada seçili moddur.
// when: çok yollu if. SYSTEM ise telefonun durumuna (systemIsDark) bakılır; LIGHT/DARK telefona bakmaz.
fun ThemeMode.isDark(systemIsDark: Boolean): Boolean = when (this) {
    ThemeMode.SYSTEM -> systemIsDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}
