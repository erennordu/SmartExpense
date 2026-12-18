/*
 * ImageLoaderRotationTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Yan kaydedilmiş bir fotoğrafın ImageLoader.loadJpeg'den dik çıktığını dener. Sol yarısı kırmızı, sağ yarısı mavi
 *   bir resim "90 derece döndür" etiketiyle kaydedilir; doğru döndürülürse kırmızı yarı ÜSTE gelmelidir.
 *
 * Ne işe yarar:
 *   Claude'a yan fiş gitmesini önler. Bitmap gerçek Android ister, bu yüzden test emülatörde çalışır.
 *
 * Kullandığı dosyalar:
 *   - main/.../data/receipt/ImageLoader.kt -> test edilen loadJpeg
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor; cihaz testi olarak çalıştırılır. Veritabanına dokunmaz, yalnızca geçici bir dosya yazar.
 */
package com.eren.smartexpense.data.receipt

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImageLoaderRotationTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = File(context.cacheDir, "rotation_test.jpg")

    @After
    fun deleteFile() {
        file.delete()
    }

    private fun load(orientation: Int): Bitmap {
        val source = Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(source)
        canvas.drawColor(Color.BLUE)
        canvas.drawRect(0f, 0f, 200f, 200f, Paint().apply { color = Color.RED })
        file.outputStream().use { source.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        ExifInterface(file.path).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
            saveAttributes()
        }
        val bytes = ImageLoader(context).loadJpeg(Uri.fromFile(file))
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    @Test
    fun sidewaysPhoto_comesOutUpright() {
        val result = load(ExifInterface.ORIENTATION_ROTATE_90)
        assertEquals(200, result.width)
        assertEquals(400, result.height)
        val top = result.getPixel(100, 50)
        val bottom = result.getPixel(100, 350)
        assertTrue(Color.red(top) > 200 && Color.blue(top) < 60)
        assertTrue(Color.blue(bottom) > 200 && Color.red(bottom) < 60)
    }

    @Test
    fun normalPhoto_isNotRotated() {
        val result = load(ExifInterface.ORIENTATION_NORMAL)
        assertEquals(400, result.width)
        assertEquals(200, result.height)
    }
}
