/*
 * ConvertersTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   data/local/Converters.kt içindeki tarih çeviricilerini kontrol eder:
 *   tarih -> yazı, yazı -> tarih ve "yazıya çevirip geri okuyunca aynı tarih mi?"
 *
 * Ne işe yarar:
 *   Room tarihi veritabanına "2026-12-02" gibi bir yazı olarak kaydeder, okurken tekrar
 *   LocalDate'e çevirir; bu çeviriyi Converters yapar. Çevirici bozulursa bütün tarihler
 *   yanlış okunur. Bu birim testi bilgisayarda çalışır (emülatör gerekmez), hatayı uygulamayı
 *   açmadan birkaç saniyede yakalar. Çalıştırmak için: ./gradlew test
 *
 * Kullandığı dosyalar:
 *   - main/.../data/local/Converters.kt -> test edilen sınıf (aynı pakette, import gerekmiyor)
 *   - JUnit kütüphanesi -> @Test, assertEquals
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor; sadece ./gradlew test (ya da yeşil ▶) çalıştırıyor.
 */
package com.eren.smartexpense.data.local

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ConvertersTest {

    // Uygulamada bu nesneyi Room kendisi oluşturur. Testte Room yok, o yüzden elle oluşturuyoruz.
    private val converters = Converters()

    // @Test: JUnit'e "bu fonksiyonu çalıştır ve kontrol et" der.
    // Ters tırnak (`...`) içindeki ad boşluk içerebilir; test kırılınca raporda bu cümle görünür.
    // assertEquals(beklenen, gerçek): ikisi farklıysa test kırmızı (başarısız) olur.
    @Test
    fun `tarih yıl-ay-gün yazısına çevrilir`() {
        assertEquals("2026-12-02", converters.fromDate(LocalDate.of(2026, 12, 2)))
    }

    @Test
    fun `yazı tekrar tarihe çevrilir`() {
        assertEquals(LocalDate.of(2026, 12, 2), converters.toDate("2026-12-02"))
    }

    @Test
    fun `gidip geri gelen tarih değişmez`() {
        // Veritabanına yazıp geri okumanın aynısı: önce yazıya, sonra tekrar tarihe.
        // 29 Şubat 2024: sadece artık yıllarda olan, hataya açık bir tarih.
        val original = LocalDate.of(2024, 2, 29)
        assertEquals(original, converters.toDate(converters.fromDate(original)))
    }
}
