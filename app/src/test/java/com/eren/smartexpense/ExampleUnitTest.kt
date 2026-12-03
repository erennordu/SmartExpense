/*
 * ExampleUnitTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   2 + 2'nin 4 olduğunu kontrol eden örnek test. Android Studio projeyi oluştururken
 *   hazır koydu; bizim kodumuzu test etmiyor.
 *
 * Ne işe yarar:
 *   Test altyapısının çalıştığını gösteren basit bir kontrol olarak duruyor. Bu test kırılırsa
 *   sorun kodumuzda değil, test kurulumundadır.
 *   Birim testi (unit test): telefonda değil, doğrudan bilgisayarda çalışan test. Android'e
 *   ihtiyaç duymadığı için çok hızlıdır. test/ klasöründeki bütün testler böyledir.
 *   Çalıştırmak için: ./gradlew test  (ya da sınıf adının yanındaki yeşil ▶)
 *
 * Kullandığı dosyalar:
 *   - JUnit kütüphanesi -> @Test, assertEquals (app/build.gradle.kts'te testImplementation)
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor; sadece ./gradlew test çalıştırıyor.
 *     Kendi kodumuzu test eden birim testleri: data/local/ConvertersTest.kt, ui/util/FormattersTest.kt
 */
package com.eren.smartexpense

import org.junit.Test

// Assert.*: Assert sınıfındaki bütün kontrol fonksiyonlarını (assertEquals vb.) içeri alır.
import org.junit.Assert.*

class ExampleUnitTest {
    // @Test: JUnit'e "bu fonksiyon bir test, çalıştır ve sonucu kontrol et" der.
    @Test
    fun addition_isCorrect() {
        // assertEquals(beklenen, gerçek): ikisi farklıysa test kırmızı (başarısız) olur.
        assertEquals(4, 2 + 2)
    }
}
