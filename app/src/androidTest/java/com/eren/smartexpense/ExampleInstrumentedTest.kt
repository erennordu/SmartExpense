/*
 * ExampleInstrumentedTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulamanın paket adının "com.eren.smartexpense" olduğunu kontrol eden
 *   örnek bir test. Projeyle birlikte Android Studio tarafından hazır geldi.
 *
 * Ne işe yarar:
 *   Telefonda ya da emülatörde çalışması gereken testlerin kalıbı.
 *   Ekrana dokunma, veritabanına yazma gibi gerçek Android'e ihtiyaç duyan
 *   şeyler bu klasörde (androidTest) test edilir. Birim testlerinden yavaştır.
 *
 * Kullandığı dosyalar:
 *   - AndroidX Test kütüphaneleri (app/build.gradle.kts'te androidTestImplementation olarak ekli).
 *
 * Fark: test/ klasöründeki testler bilgisayarda, androidTest/ klasöründekiler cihazda çalışır.
 */
package com.eren.smartexpense

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4

import org.junit.Test
import org.junit.runner.RunWith

import org.junit.Assert.*

// @RunWith(AndroidJUnit4::class): bu testi Android cihazında çalıştır.
@RunWith(AndroidJUnit4::class)
class ExampleInstrumentedTest {
    @Test
    fun useAppContext() {
        // Context of the app under test.
        // Context: uygulamanın kendisi hakkında bilgi (paket adı, kaynaklar...) veren nesne.
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.eren.smartexpense", appContext.packageName)
    }
}
