/*
 * EmphasizeAmountsTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   ui/ask/AnswerText.kt içindeki emphasizeAmounts fonksiyonunu dener:
 *     - cümledeki tutar parçası verilen stille boyanıyor mu (doğru başlangıç ve bitiş)
 *     - aynı parça iki yerde geçerse ikisi de boyanıyor mu
 *     - cümlede olmayan ya da boş parça hata vermeden yok sayılıyor mu
 *     - cümlenin yazısı değişmeden kalıyor mu
 *     - gizli tutar ("•••• ₺") de aynı yolla bulunup boyanabiliyor mu
 *
 * Ne işe yarar:
 *   Cevaptaki tutarların kalın görünmesini sağlayan parça Compose'dan ayrı, düz bir fonksiyon olduğu için
 *   telefon açmadan, bilgisayarda saniyeler içinde denenir (birim testi).
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/ask/AnswerText.kt -> test edilen emphasizeAmounts (aynı pakette, import gerekmiyor)
 *   - JUnit kütüphanesi -> @Test, assertEquals
 *
 * Bu dosyayı kullananlar:
 *   - Uygulama kullanmıyor. Sadece ./gradlew test çalıştırıyor.
 */
package com.eren.smartexpense.ui.ask

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Test

class EmphasizeAmountsTest {

    private val bold = SpanStyle(fontWeight = FontWeight.Bold)

    @Test
    fun `amount in sentence gets the style at the right range`() {
        val result = emphasizeAmounts("Aralık ayında ₺198,50 harcadın.", listOf("₺198,50" to bold))

        assertEquals(1, result.spanStyles.size)
        val span = result.spanStyles.single()
        assertEquals(bold, span.item)
        assertEquals("₺198,50", result.text.substring(span.start, span.end))
    }

    @Test
    fun `text itself stays unchanged`() {
        val sentence = "Aralık ayında ₺198,50 harcadın."
        assertEquals(sentence, emphasizeAmounts(sentence, listOf("₺198,50" to bold)).text)
    }

    @Test
    fun `same amount twice is styled in both places`() {
        val result = emphasizeAmounts("₺300,00 ve ₺300,00", listOf("₺300,00" to bold))

        assertEquals(2, result.spanStyles.size)
        assertEquals(listOf(0, 11), result.spanStyles.map { it.start })
    }

    @Test
    fun `missing or empty needle is ignored`() {
        val result = emphasizeAmounts("Harcama bulunamadı.", listOf("₺1,00" to bold, "" to bold))

        assertEquals(0, result.spanStyles.size)
    }

    @Test
    fun `hidden amount placeholder is styled like any amount`() {
        val result = emphasizeAmounts("Aralık ayında •••• ₺ harcadın.", listOf("•••• ₺" to bold))

        assertEquals(1, result.spanStyles.size)
        assertEquals("•••• ₺", result.text.substring(result.spanStyles[0].start, result.spanStyles[0].end))
    }
}
