/*
 * ExampleInstrumentedTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulamanın paket adının "com.eren.smartexpense" olduğunu kontrol eden örnek test.
 *   Android Studio projeyi oluştururken hazır koydu.
 *
 * Ne işe yarar:
 *   Cihaz testlerinin çalıştığını gösteren basit bir kontrol olarak duruyor.
 *   Enstrümantasyon testi (instrumented test): emülatörde ya da telefonda, gerçek Android üzerinde
 *   çalışan test. Context, veritabanı (Room), ekran gibi Android'e ihtiyaç duyan şeyler burada
 *   (androidTest/) test edilir. Uygulamayı cihaza yüklediği için birim testinden yavaştır.
 *   Fark: test/ klasöründeki testler bilgisayarda, androidTest/ klasöründekiler cihazda çalışır.
 *   Çalıştırmak için: emülatör açıkken ./gradlew connectedDebugAndroidTest
 *
 * Kullandığı dosyalar:
 *   - AndroidX Test + JUnit kütüphaneleri (app/build.gradle.kts'te androidTestImplementation)
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor; sadece cihaz testi komutu çalıştırıyor.
 *     Kendi kodumuzu test eden cihaz testi: data/local/ExpenseDaoTest.kt
 */
package com.eren.smartexpense

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4

import org.junit.Test
import org.junit.runner.RunWith

import org.junit.Assert.*

// @RunWith(AndroidJUnit4::class): bu test sınıfını Android'in test çalıştırıcısıyla, cihazda çalıştır.
@RunWith(AndroidJUnit4::class)
class ExampleInstrumentedTest {
    @Test
    fun useAppContext() {
        // Context: uygulamanın kendisi hakkında bilgi (paket adı, kaynaklar...) veren nesne.
        // targetContext: test edilen uygulamanın (SmartExpense) Context'i.
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.eren.smartexpense", appContext.packageName)
    }
}
