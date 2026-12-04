/*
 * ImageLoaderTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   calculateInSampleSize fonksiyonunu dener: fotoğraf ne kadar büyükse o kadar küçültme katsayısı vermeli.
 *
 * Ne işe yarar:
 *   Büyük fotoğrafı Claude'a göndermeden önce küçültürken yanlış katsayı seçilmediğini kanıtlar
 *   (çok küçültürsek yazılar okunmaz, hiç küçültmezsek bellek ve internet boşa gider).
 *
 * Kullandığı dosyalar:
 *   - main/.../data/receipt/ImageLoader.kt -> test edilen calculateInSampleSize fonksiyonu
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor. Sadece ./gradlew test çalıştırıyor.
 */
package com.eren.smartexpense.data.receipt

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageLoaderTest {

    // Uzun kenar 1000 < 1568: küçültmeye gerek yok, katsayı 1.
    @Test
    fun `küçük resim küçültülmez`() = assertEquals(1, calculateInSampleSize(1000, 800))

    // 4000 / 2 = 2000 hâlâ 1568'den büyük, 4000 / 4 = 1000 olurdu (çok küçük): en fazla 2.
    @Test
    fun `12 MP fotoğraf 2 kat küçültülür`() = assertEquals(2, calculateInSampleSize(4000, 3000))

    // 8000 / 4 = 2000 >= 1568 ama 8000 / 8 = 1000 < 1568: 4.
    @Test
    fun `çok büyük fotoğraf 4 kat küçültülür`() = assertEquals(4, calculateInSampleSize(8000, 6000))
}
