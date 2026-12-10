/*
 * ImageLoader.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   İki şey içerir:
 *     - calculateInSampleSize: "fotoğrafı kaç kat küçülterek açayım?" sorusunun cevabını hesaplar
 *     - ImageLoader: seçilen/çekilen fotoğrafı (Uri) okur, uzun kenarı en fazla 1568 piksele indirir
 *       ve JPEG bayt dizisi (ByteArray) olarak verir
 *
 * Ne işe yarar:
 *   Telefon kamerası 12 megapiksel gibi dev fotoğraflar çeker. Bunları olduğu gibi açarsak bellek
 *   dolar (uygulama çöker), olduğu gibi gönderirsek internet ve süre boşa gider. 1568 piksel bir
 *   maliyet/hız tercihidir: küçük resim daha az token (= daha ucuz) demektir, daha hızlı yüklenir ve
 *   fiş yazısını okumaya yeter. Bu model daha büyüklerini de okuyabilir; küçük yazılı fişler yanlış
 *   okunursa MAX_EDGE'i artırmak denenebilir.
 *
 * Kullandığı dosyalar:
 *   - Android'in BitmapFactory ve ContentResolver sınıfları -> fotoğrafı açmak için
 *
 * Bu dosyayı kullananlar:
 *   - ui/addexpense/ExpenseFormParts.kt -> calculateInSampleSize: banner küçük resmini küçülterek açar
 *   - AppContainer.kt -> tek bir ImageLoader oluşturup saklar
 *   - ui/scan/ReceiptScanViewModel.kt -> loadJpeg ile fotoğrafı ClaudeReceiptScanner.scan'e vermeden önce hazırlar
 *   - test/.../data/receipt/ImageLoaderTest.kt -> calculateInSampleSize'ı dener
 */
package com.eren.smartexpense.data.receipt

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream

// Gönderdiğimiz en uzun kenar (piksel). Maliyet ve hız için seçtik; gerekirse artırılabilir.
private const val MAX_EDGE = 1568

// inSampleSize: BitmapFactory'ye "fotoğrafı N kat küçülterek aç" demenin yolu. Sadece 2'nin kuvvetleri
// (1, 2, 4, 8...) anlamlıdır. Burada uzun kenar HÂLÂ maxEdge'den büyük ya da eşit kalacak en büyük
// katsayıyı seçiyoruz: böylece fotoğraf gereğinden fazla küçülüp yazılar bulanıklaşmıyor.
// Kesin boyuta ince ayarı ImageLoader aşağıda ayrıca yapıyor.
fun calculateInSampleSize(width: Int, height: Int, maxEdge: Int = MAX_EDGE): Int {
    val longEdge = maxOf(width, height)
    var sampleSize = 1
    // "Bir kat daha küçültsem de uzun kenar maxEdge'in altına düşmez" olduğu sürece katsayıyı ikiye katla.
    while (longEdge / (sampleSize * 2) >= maxEdge) {
        sampleSize *= 2
    }
    return sampleSize
}

// context: fotoğrafı Uri'den okumak için ContentResolver gerekiyor, o da Context'ten geliyor.
class ImageLoader(private val context: Context) {

    // Uri: fotoğrafın "adresi" (galeriden ya da kameradan gelir). Sonuç: gönderilmeye hazır JPEG baytları.
    // Bu fonksiyon dosya okuduğu için ağırdır; çağıran taraf onu arka plan iş parçacığında çalıştırmalı.
    fun loadJpeg(uri: Uri): ByteArray {
        val resolver = context.contentResolver

        // 1. aşama: sadece boyutları oku. inJustDecodeBounds = true -> piksel verisini belleğe ALMA,
        // yalnızca genişlik ve yükseklik doldurulsun. Dev fotoğrafı boşuna açmamak için.
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOptions) }
        require(boundsOptions.outWidth > 0 && boundsOptions.outHeight > 0) { "Fotoğraf okunamadı" }

        // 2. aşama: hesaplanan katsayıyla küçülterek asıl açılış.
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(boundsOptions.outWidth, boundsOptions.outHeight)
        }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOptions) }
            ?: throw IllegalArgumentException("Fotoğraf açılamadı")

        // 3. aşama: katsayı 2'nin kuvveti olduğu için uzun kenar hâlâ 1568'den biraz büyük olabilir.
        // Oranı bozmadan tam 1568'e indir.
        val longEdge = maxOf(decoded.width, decoded.height)
        val scaled = if (longEdge > MAX_EDGE) {
            val ratio = MAX_EDGE.toFloat() / longEdge
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * ratio).toInt().coerceAtLeast(1),
                (decoded.height * ratio).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            decoded
        }

        // 4. aşama: JPEG'e sıkıştır (85 = iyi kalite, makul boyut) ve baytları ver.
        val output = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, output)
        // Belleği hemen geri ver; ikisi aynı nesne olabilir, o yüzden kontrol ediyoruz.
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
        return output.toByteArray()
    }
}
