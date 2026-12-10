/*
 * ThemeModeStorageTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Tema seçiminin (ThemeMode) DataStore'a gerçekten yazılıp geri okunduğunu telefonda dener:
 *   setThemeMode(X) çağrılır, sonra settings akışından okunan themeMode'un X olduğu kontrol edilir.
 *
 * Ne işe yarar:
 *   ThemeModeTest (birim testi) sadece yazı <-> ThemeMode çevirisini dener; dosyaya yazma/okuma kısmını
 *   denemez. Bu test o boşluğu kapatır: anahtar adı ya da kaydetme kodu bozulursa burada kırmızı olur.
 *
 * Dikkat:
 *   Cihaz testleri uygulamanın KENDİ ayar dosyasını kullanır (emülatördeki gerçek ayarlar). Bu yüzden test
 *   başta mevcut tema seçimini okur ve finally bloğunda aynen geri yazar; kullanıcının seçimi bozulmaz.
 *
 * Kullandığı dosyalar:
 *   - data/settings/SettingsRepository.kt -> settings akışı ve setThemeMode
 *   - data/settings/ThemeMode.kt          -> SYSTEM / LIGHT / DARK
 *
 * Bu dosyayı kullananlar:
 *   - Yok; testi Android Studio ya da "adb shell am instrument" çalıştırır.
 */
package com.eren.smartexpense.data.settings

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ThemeModeStorageTest {

    // targetContext: test edilen uygulamanın (SmartExpense) bağlamı; ayar dosyası buna bağlı.
    private val repository = SettingsRepository(InstrumentationRegistry.getInstrumentation().targetContext)

    // runBlocking: suspend fonksiyonları (setThemeMode, first) testte sırayla çalıştırıp bitmesini bekler.
    @Test
    fun savedThemeMode_isReadBack() = runBlocking {
        // first(): akıştan ilk (güncel) değeri alır ve dinlemeyi bırakır.
        val original = repository.settings.first().themeMode
        try {
            for (mode in ThemeMode.entries) {
                repository.setThemeMode(mode)
                assertEquals(mode, repository.settings.first().themeMode)
            }
        } finally {
            // Test geçse de düşse de kullanıcının seçimini geri koy.
            repository.setThemeMode(original)
        }
    }
}
