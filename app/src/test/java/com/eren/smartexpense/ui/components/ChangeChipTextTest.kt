/*
 * ChangeChipTextTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   ui/components/ChangeChip.kt içindeki changeChipText fonksiyonunu dener: geçen aya göre artışta
 *   "▲ 810 ₺ · %33", azalışta "▼ 660 ₺", değişim yokken "= 0 ₺" yazısının doğru kurulduğunu kontrol eder.
 *
 * Ne işe yarar:
 *   Çipteki yazı Ana sayfa ve Analiz ekranlarında görünür. Yazıyı kuran kısım Compose'dan ayrı, düz bir
 *   fonksiyon olduğu için telefon açmadan, bilgisayarda saniyeler içinde denenebiliyor (birim testi).
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/components/ChangeChip.kt -> test edilen changeChipText (aynı pakette, import gerekmiyor)
 *   - JUnit kütüphanesi -> @Test, assertEquals
 *
 * Bu dosyayı kullananlar:
 *   - Uygulama kullanmıyor. Sadece ./gradlew test çalıştırıyor.
 */
package com.eren.smartexpense.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class ChangeChipTextTest {

    // Türkçe yüzde kalıbı: strings_app.xml'deki "%%%1$d". "%%" -> tek "%" karakteri, "%1$d" -> sayı.
    // Kotlin yazısında "$" özel olduğu için "\$" ile yazıyoruz.
    private val trPercent = "%%%1\$d"
    private val enPercent = "%1\$d%%"

    @Test
    fun `increase shows up arrow amount and percent`() {
        assertEquals("▲ 810 ₺ · %33", changeChipText(81000, 33, "810 ₺", trPercent))
    }

    @Test
    fun `decrease without percent shows only arrow and amount`() {
        assertEquals("▼ 660 ₺", changeChipText(-66000, null, "660 ₺", trPercent))
    }

    @Test
    fun `zero shows equals sign`() {
        assertEquals("= 0 ₺", changeChipText(0, null, "0 ₺", trPercent))
    }

    @Test
    fun `english percent template puts the sign after the number`() {
        assertEquals("▼ ₺660 · 25%", changeChipText(-66000, 25, "₺660", enPercent))
    }
}
