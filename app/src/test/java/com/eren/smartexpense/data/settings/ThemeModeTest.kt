/*
 * ThemeModeTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   data/settings/ThemeMode.kt içindeki iki şeyi kontrol eder:
 *     themeModeFromStored -> kayıtlı yazıyı ("DARK" gibi) ThemeMode'a çeviriyor mu?
 *     isDark              -> seçilen mod ve telefonun durumuna göre "koyu mu?" sorusuna doğru cevap veriyor mu?
 *
 * Ne işe yarar:
 *   Kayıtta bozuk, boş ya da eski bir değer olsa bile uygulamanın çökmeden SYSTEM'e dönmesini garanti eder.
 *   Bu birim testi bilgisayarda çalışır (emülatör gerekmez). Çalıştırmak için: ./gradlew test
 *
 * Kullandığı dosyalar:
 *   - main/.../data/settings/ThemeMode.kt -> test edilen enum ve fonksiyonlar
 *
 * Bu dosyayı kullananlar:
 *   - Uygulama kullanmıyor; sadece ./gradlew test ve Android Studio çalıştırıyor.
 */
package com.eren.smartexpense.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModeTest {

    @Test
    fun stored_LIGHT_is_light() {
        assertEquals(ThemeMode.LIGHT, themeModeFromStored("LIGHT"))
    }

    @Test
    fun stored_DARK_is_dark() {
        assertEquals(ThemeMode.DARK, themeModeFromStored("DARK"))
    }

    @Test
    fun stored_SYSTEM_is_system() {
        assertEquals(ThemeMode.SYSTEM, themeModeFromStored("SYSTEM"))
    }

    @Test
    fun null_means_system() {
        assertEquals(ThemeMode.SYSTEM, themeModeFromStored(null))
    }

    @Test
    fun empty_means_system() {
        assertEquals(ThemeMode.SYSTEM, themeModeFromStored(""))
    }

    @Test
    fun lowercase_does_not_match_and_falls_back_to_system() {
        assertEquals(ThemeMode.SYSTEM, themeModeFromStored("dark"))
    }

    @Test
    fun unknown_value_falls_back_to_system() {
        assertEquals(ThemeMode.SYSTEM, themeModeFromStored("BLUE"))
    }

    @Test
    fun system_follows_the_phone() {
        assertTrue(ThemeMode.SYSTEM.isDark(true))
        assertFalse(ThemeMode.SYSTEM.isDark(false))
    }

    @Test
    fun light_is_never_dark() {
        assertFalse(ThemeMode.LIGHT.isDark(true))
    }

    @Test
    fun dark_is_always_dark() {
        assertTrue(ThemeMode.DARK.isDark(false))
    }
}
