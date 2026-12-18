/*
 * ImageLoaderTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   calculateInSampleSize fonksiyonunu dener: fotoğraf ne kadar büyükse o kadar küçültme katsayısı vermeli.
 *   exifRotationDegrees'i dener: EXIF yön etiketi doğru dereceye çevrilmeli.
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

import android.media.ExifInterface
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

    // Telefon dik çekilen fotoğrafı yan kaydedip yönü EXIF etiketine yazar; etiket dereceye çevrilmeli.
    @Test
    fun `exif yönü dereceye çevrilir`() {
        assertEquals(90f, exifRotationDegrees(ExifInterface.ORIENTATION_ROTATE_90))
        assertEquals(180f, exifRotationDegrees(ExifInterface.ORIENTATION_ROTATE_180))
        assertEquals(270f, exifRotationDegrees(ExifInterface.ORIENTATION_ROTATE_270))
    }

    // Etiket "normal" ya da hiç yoksa fotoğraf döndürülmemeli.
    @Test
    fun `normal ya da bilinmeyen yön döndürülmez`() {
        assertEquals(0f, exifRotationDegrees(ExifInterface.ORIENTATION_NORMAL))
        assertEquals(0f, exifRotationDegrees(ExifInterface.ORIENTATION_UNDEFINED))
    }
}
