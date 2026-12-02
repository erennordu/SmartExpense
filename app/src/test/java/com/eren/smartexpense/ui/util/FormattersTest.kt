/*
 * FormattersTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   ui/util/Formatters.kt içindeki parseAmountToKurus fonksiyonuna farklı yazılar verip
 *   sonucun beklediğimiz gibi olup olmadığını kontrol eder.
 *
 * Ne işe yarar:
 *   Fonksiyonu her değiştirdiğimizde emülatörü açıp elle denemek yerine
 *   ./gradlew test ile bütün durumları birkaç saniyede deniyoruz.
 *   Bir şey bozulursa hangi testin kırıldığına bakıp hangi girdide bozulduğunu görüyoruz.
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/util/Formatters.kt -> test edilen fonksiyon. Aynı pakette olduğu için import gerekmiyor.
 *   - JUnit kütüphanesi (app/build.gradle.kts'te testImplementation olarak ekli) -> @Test, assertEquals, assertNull
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor, telefona gitmiyor. Sadece ./gradlew test (ya da yeşil ▶) çalıştırıyor.
 */
package com.eren.smartexpense.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormattersTest {

    // @Test: JUnit'e "bu fonksiyonu çalıştır ve kontrol et" der.
    // Ters tırnak (`...`) arasındaki ad boşluk içerebilir. Test kırılınca bu ad görünür, neyin bozulduğunu söyler.
    @Test
    fun `tam sayı kuruşa çevrilir`() {
        // assertEquals(beklenen, gerçek). L: fonksiyon Long döndürüyor, Int ile karşılaştırılırsa eşit çıkmaz.
        assertEquals(5000L, parseAmountToKurus("50"))
    }

    @Test
    fun `virgüllü tutar kuruşa çevrilir`() {
        assertEquals(5025L, parseAmountToKurus("50,25"))
    }

    @Test
    fun `harf yazılırsa null döner`() {
        // assertNull: sonuç null mı? Geçersiz girdilerde bunu bekliyoruz.
        assertNull(parseAmountToKurus("abc"))
    }

    @Test
    fun `noktalı tutar da çalışır`() {
        // Bazı klavyeler virgül yerine nokta veriyor, ikisi de aynı sonucu vermeli.
        assertEquals(5025L, parseAmountToKurus("50.25"))
    }

    @Test
    fun `sıfır ve eksi tutar null döner`() {
        // Bir testin içinde birden fazla assert olabilir. Biri bile tutmazsa test kırmızı olur.
        assertNull(parseAmountToKurus("0"))
        assertNull(parseAmountToKurus("-10"))
    }

    @Test
    fun `üçüncü basamak yukarı yuvarlanır`() {
        // 50,255 TL = 5025,5 kuruş. HALF_UP: yarım ve üstü yukarı -> 5026.
        assertEquals(5026L, parseAmountToKurus("50,255"))
    }

    @Test
    fun `yuvarlanınca sıfır kuruş olan tutar null döner`() {
        // 0,001 TL = 0,1 kuruş -> yuvarlanınca 0 kuruş. ₺0,00'lık harcama kaydedilmemeli.
        assertNull(parseAmountToKurus("0,001"))
    }

    @Test
    fun `çok büyük tutar null döner`() {
        // 10 basamaklı TL (1 milyar ve üstü) kabul edilmiyor. Eskiden Long taşıp saçma bir sayı çıkıyordu.
        assertNull(parseAmountToKurus("99999999999999999999"))
        assertNull(parseAmountToKurus("1000000000"))
    }

    @Test
    fun `bilimsel yazım ve işaret kabul edilmez`() {
        // "1e5" BigDecimal için 100000 demek; kullanıcı bunu tutar diye yazmaz.
        assertNull(parseAmountToKurus("1e5"))
        assertNull(parseAmountToKurus("+5"))
    }

    @Test
    fun `baştaki ve sondaki boşluk atılır`() {
        assertEquals(5000L, parseAmountToKurus(" 50 "))
    }

    @Test
    fun `kuruş form kutusu için yazıya çevrilir`() {
        assertEquals("45,90", formatAmountForInput(4_590))
        assertEquals("1250,50", formatAmountForInput(125_050)) // binlik noktası yok
        assertEquals("0,05", formatAmountForInput(5))
    }

    @Test
    fun `forma yazılan tutar geri okununca aynı kuruş çıkar`() {
        // Düzenleme formu: kuruş -> yazı -> (kullanıcı dokunmadan Kaydet) -> kuruş. Tutar değişmemeli.
        for (kurus in listOf(1L, 99L, 4_590L, 125_050L, 99_999_999_999L)) {
            assertEquals(kurus, parseAmountToKurus(formatAmountForInput(kurus)))
        }
    }
}
