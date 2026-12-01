/*
 * ExampleUnitTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   2 + 2'nin 4 olduğunu kontrol eden örnek bir test. Projeyle birlikte
 *   Android Studio tarafından hazır geldi, bizim kodumuzu henüz test etmiyor.
 *
 * Ne işe yarar:
 *   "Birim testi" (unit test) nasıl yazılır, onu gösteren bir kalıp.
 *   Bu testler telefonda değil, doğrudan bilgisayarında çalışır, o yüzden hızlıdır.
 *   Çalıştırmak için: ./gradlew test  (ya da sınıfın yanındaki yeşil ▶ simgesi)
 *
 * Kullandığı dosyalar:
 *   - Sadece JUnit kütüphanesi (app/build.gradle.kts'te testImplementation olarak ekli).
 *
 * İleride: formatAmount'un doğru yazıp yazmadığını, toplamın doğru hesaplanıp
 * hesaplanmadığını burada test edebiliriz.
 */
package com.eren.smartexpense

import org.junit.Test

import org.junit.Assert.*

class ExampleUnitTest {
    // @Test: "bu fonksiyon bir test, çalıştırılınca kontrol et" demek.
    @Test
    fun addition_isCorrect() {
        // assertEquals(beklenen, gerçek): ikisi aynı değilse test kırmızı (başarısız) olur.
        assertEquals(4, 2 + 2)
    }
}
