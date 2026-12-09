/*
 * LanguageOptionTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   ui/language/LanguageOption.kt içindeki languageOptionFromTags fonksiyonunu kontrol eder:
 *   Android'in verdiği dil etiketi yazısı ("tr-TR", "en,tr" gibi) doğru seçeneğe çevriliyor mu?
 *
 * Ne işe yarar:
 *   Dil penceresinde "şu an hangi seçenek seçili?" sorusunun cevabı bu çeviriye bağlı.
 *   Çeviri bozulursa pencere yanlış seçeneği işaretler. Bu birim testi bilgisayarda çalışır
 *   (emülatör gerekmez). Çalıştırmak için: ./gradlew test
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/language/LanguageOption.kt -> test edilen enum ve fonksiyon
 *
 * Bu dosyayı kullananlar:
 *   - Uygulama kullanmıyor; sadece ./gradlew test ve Android Studio çalıştırıyor.
 */
package com.eren.smartexpense.ui.language

import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageOptionTest {

    @Test
    fun empty_tags_mean_system() {
        assertEquals(LanguageOption.SYSTEM, languageOptionFromTags(""))
    }

    @Test
    fun tr_is_turkish() {
        assertEquals(LanguageOption.TURKISH, languageOptionFromTags("tr"))
    }

    @Test
    fun tr_TR_is_turkish() {
        assertEquals(LanguageOption.TURKISH, languageOptionFromTags("tr-TR"))
    }

    @Test
    fun en_US_is_english() {
        assertEquals(LanguageOption.ENGLISH, languageOptionFromTags("en-US"))
    }

    @Test
    fun unsupported_language_falls_back_to_system() {
        assertEquals(LanguageOption.SYSTEM, languageOptionFromTags("de"))
    }

    @Test
    fun first_tag_wins() {
        assertEquals(LanguageOption.ENGLISH, languageOptionFromTags("en,tr"))
    }
}
