/*
 * FormattersTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   ui/util/Formatters.kt içindeki fonksiyonları dener:
 *   - parseAmountToKurus: kullanıcının yazdığı tutarı ("50,25") kuruşa (5025) çevirir.
 *     Farklı girdiler verip sonucun beklediğimiz gibi olup olmadığını kontrol ederiz.
 *   - formatAmountForInput: kuruşu düzenleme formundaki kutu için yazıya çevirir ("45,90").
 *   - formatFullDate: tarihi yıl dahil Türkçe yazar ("3 Aralık 2026").
 *   - formatMonthYear: ayı Türkçe yazar ("Aralık 2026"; aylık özet başlığı için).
 *   - formatDifference: farkı işaretli yazar ("+₺320,00", "−₺80,00", "₺0,00"; geçen ayla karşılaştırma için).
 *   - İngilizce biçimler (formatAmount, formatMonthYear, formatFullDate, formatDifference) ve appLocale:
 *     uygulama dili İngilizceyken nokta/virgül ve ay adlarının doğru çıktığını, desteklenmeyen dilde Türkçeye
 *     dönüldüğünü kontrol eder.
 *
 * Ne işe yarar:
 *   Fonksiyonu her değiştirdiğimizde emülatörü açıp elle denemek yerine
 *   ./gradlew test ile bütün durumları birkaç saniyede deneriz (birim testi: bilgisayarda çalışır).
 *   Bir şey bozulursa kırılan testin adından hangi girdide bozulduğunu görürüz.
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/util/Formatters.kt -> test edilen fonksiyonlar (aynı pakette, import gerekmiyor)
 *   - JUnit kütüphanesi (app/build.gradle.kts'te testImplementation) -> @Test, assertEquals, assertNull
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor, telefona gitmiyor. Sadece ./gradlew test (ya da yeşil ▶) çalıştırıyor.
 */
package com.eren.smartexpense.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

class FormattersTest {

    // @Before / @After: her testten önce ve sonra çalışır. Formatlayıcılar artık telefonun diline bakıyor
    // (appLocale); testlerin hangi bilgisayarda çalıştığından etkilenmemesi için varsayılan dili Türkçeye
    // sabitleyip test bitince eski haline döndürüyoruz.
    private lateinit var originalLocale: Locale

    @Before
    fun pinTurkishLocale() {
        originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("tr-TR"))
    }

    @After
    fun restoreLocale() {
        Locale.setDefault(originalLocale)
        resetAppLocale() // Bir testin ayarladığı dil diğer testleri etkilemesin.
    }

    // @Test: JUnit'e "bu fonksiyonu çalıştır ve kontrol et" der.
    // Ters tırnak (`...`) içindeki ad boşluk içerebilir; test kırılınca raporda bu cümle görünür.
    @Test
    fun `tam sayı kuruşa çevrilir`() {
        // assertEquals(beklenen, gerçek): farklıysa test kırmızı (başarısız) olur.
        // 5000L: fonksiyon Long döndürüyor. L olmadan 5000 Int olurdu ve Long ile eşit sayılmazdı.
        assertEquals(5000L, parseAmountToKurus("50"))
    }

    @Test
    fun `virgüllü tutar kuruşa çevrilir`() {
        assertEquals(5025L, parseAmountToKurus("50,25"))
    }

    @Test
    fun `harf yazılırsa null döner`() {
        // assertNull: sonuç null mı? Geçersiz girdilerde fonksiyon null döndürmeli.
        assertNull(parseAmountToKurus("abc"))
    }

    @Test
    fun `noktalı tutar da çalışır`() {
        // Bazı klavyeler virgül yerine nokta veriyor; ikisi de aynı sonucu vermeli.
        assertEquals(5025L, parseAmountToKurus("50.25"))
    }

    @Test
    fun `sıfır ve eksi tutar null döner`() {
        // Bir testte birden fazla assert olabilir. Biri bile tutmazsa test kırmızı olur.
        assertNull(parseAmountToKurus("0"))
        assertNull(parseAmountToKurus("-10"))
    }

    @Test
    fun `üç ondalık basamaklı tutar reddedilir`() {
        // Eskiden 50,255 sessizce 5026 kuruşa yuvarlanırdı. Artık kuruştan sonra en fazla 2 rakam kabul edilir;
        // yoksa İngilizce yazan biri "1,250" (bin iki yüz elli) yazınca ₺1,25 kaydedilirdi.
        assertNull(parseAmountToKurus("50,255"))
        assertNull(parseAmountToKurus("1,250"))
    }

    @Test
    fun `binlik kuralına uyan nokta hâlâ binliktir`() {
        // "12.345" Türkçe binlik kalıbına uyar: 12 bin 345 lira. Değişmedi.
        assertEquals(1_234_500L, parseAmountToKurus("12.345"))
    }

    @Test
    fun `yuvarlanınca sıfır kuruş olan tutar null döner`() {
        // 0,001 TL = 0,1 kuruş. 3 ondalık basamak olduğu için zaten reddedilir; ₺0,00'lık harcama kaydedilmemeli.
        assertNull(parseAmountToKurus("0,001"))
    }

    @Test
    fun `çok büyük tutar null döner`() {
        // En fazla 9 basamaklı TL kabul edilir; 1 milyar (10 basamak) ve üstü null.
        // Bu sınır olmasaydı çok uzun bir sayı Long'a sığmaz (taşar), saçma bir tutar kaydedilirdi.
        assertNull(parseAmountToKurus("99999999999999999999"))
        assertNull(parseAmountToKurus("1000000000"))
    }

    @Test
    fun `bilimsel yazım ve işaret kabul edilmez`() {
        // "1e5" BigDecimal için 100000 demek; kullanıcı bunu tutar diye yazmaz. "+5" de reddedilir.
        assertNull(parseAmountToKurus("1e5"))
        assertNull(parseAmountToKurus("+5"))
    }

    @Test
    fun `baştaki ve sondaki boşluk atılır`() {
        assertEquals(5000L, parseAmountToKurus(" 50 "))
    }

    @Test
    fun `kuruş form kutusu için yazıya çevrilir`() {
        // 4_590: alt çizgi sadece okumayı kolaylaştırır, 4590 ile aynı sayıdır.
        assertEquals("45,90", formatAmountForInput(4_590))
        // Binlik noktası yok: kullanıcı kutudaki yazıyı düzenleyince parseAmountToKurus sorunsuz okusun.
        assertEquals("1250,50", formatAmountForInput(125_050))
        assertEquals("0,05", formatAmountForInput(5))
    }

    @Test
    fun `forma yazılan tutar geri okununca aynı kuruş çıkar`() {
        // Düzenleme formu: kuruş -> yazı -> (kullanıcı dokunmadan Kaydet) -> kuruş. Tutar değişmemeli.
        // for döngüsü listedeki her sayıyı tek tek dener.
        // En büyüğü (₺999.999.999,99) kabul edilen en yüksek tutar.
        for (kurus in listOf(1L, 99L, 4_590L, 125_050L, 99_999_999_999L)) {
            assertEquals(kurus, parseAmountToKurus(formatAmountForInput(kurus)))
        }
    }

    // "Akıllı kural": noktadan sonra tam 3 rakam (doğru gruplanmış) varsa nokta binlik ayırıcıdır.
    // Türkçede "1.250" bin iki yüz elli demek; eskiden ₺1,25 olarak kaydediliyordu.
    @Test
    fun `noktadan sonra 3 rakam binlik ayırıcı sayılır`() {
        assertEquals(125_000L, parseAmountToKurus("1.250"))
        assertEquals(1_234_567_800L, parseAmountToKurus("12.345.678"))
        assertEquals(125_050L, parseAmountToKurus("1.250,50")) // binlik nokta + kuruş virgülü
        assertEquals(99_999_999_999L, parseAmountToKurus("999.999.999,99"))
    }

    @Test
    fun `noktadan sonra 1-2 rakam kuruş sayılır`() {
        // Klavyesinde sadece nokta olanlar kuruş yazabilsin diye.
        assertEquals(1_250L, parseAmountToKurus("12.5"))
        assertEquals(125L, parseAmountToKurus("1.25"))
        // İlk grup 0 ile başlayınca binlik olamaz; üç ondalık basamak da kabul edilmediği için reddedilir.
        assertNull(parseAmountToKurus("0.500"))
    }

    @Test
    fun `hatalı gruplama ve sınır üstü binlik reddedilir`() {
        assertNull(parseAmountToKurus("1.000.000.000")) // 1 milyar: sınırın üstünde
        assertNull(parseAmountToKurus("12.34.567"))     // ortadaki grup 3 rakam değil
    }

    @Test
    fun `yuvarlanınca sınırı aşan tutar reddedilir`() {
        // Üç ondalık basamak artık hiç kabul edilmiyor; yuvarlanıp sınırı aşma yolu kapandı.
        assertNull(parseAmountToKurus("999999999,995"))
        assertNull(parseAmountToKurus("999999999,994"))
        assertEquals(99_999_999_999L, parseAmountToKurus("999999999,99"))
    }

    @Test
    fun `yarım yazılmış tutar tamamlanmamış sayılır`() {
        // Kullanıcı yazmaya devam ediyor: hata göstermenin zamanı değil.
        assertTrue(isAmountIncomplete("50,"))
        assertTrue(isAmountIncomplete("1.250,"))
        assertTrue(isAmountIncomplete("1.250."))
        assertTrue(isAmountIncomplete("1.250.0"))
        // Bunlar yarım değil: ya tamam ya da düpedüz geçersiz.
        assertFalse(isAmountIncomplete("abc"))
        assertFalse(isAmountIncomplete("50"))
        assertFalse(isAmountIncomplete("-5,"))
        assertFalse(isAmountIncomplete(""))
    }

    @Test
    fun `tarih yıl dahil Türkçe yazılır`() {
        // formatDayMonth yılı yazmaz; tarih seçici alanında yıl da görünmeli.
        assertEquals("3 Aralık 2026", formatFullDate(LocalDate.of(2026, 12, 3)))
    }

    @Test
    fun `month and year are written in Turkish with capital letter`() {
        assertEquals("Aralık 2026", formatMonthYear(YearMonth.of(2026, 12)))
        assertEquals("Ocak 2027", formatMonthYear(YearMonth.of(2027, 1)))
    }

    @Test
    fun `difference is written with sign`() {
        // Beklenen yazıyı formatAmount ile kuruyoruz: para biçimi görünmez boşluk karakteri içerebilir.
        assertEquals("+" + formatAmount(32_000), formatDifference(32_000))
        // Eksi işareti: U+2212 (gerçek eksi), tireyle (-) aynı karakter değil.
        assertEquals("−" + formatAmount(8_000), formatDifference(-8_000))
        assertEquals(formatAmount(0), formatDifference(0))
    }

    @Test
    fun `amount in English uses dot decimals and comma grouping`() {
        assertEquals("₺1,250.50", formatAmount(125_050, Locale.ENGLISH))
    }

    @Test
    fun `month name in English`() {
        assertEquals("December 2026", formatMonthYear(YearMonth.of(2026, 12), Locale.ENGLISH))
    }

    @Test
    fun `full date in English`() {
        assertEquals("3 December 2026", formatFullDate(LocalDate.of(2026, 12, 3), Locale.ENGLISH))
    }

    @Test
    fun `difference in English`() {
        assertEquals("−₺80.00", formatDifference(-8_000, Locale.ENGLISH))
    }

    @Test
    fun `appLocale falls back to Turkish for unsupported language`() {
        Locale.setDefault(Locale.forLanguageTag("de-DE"))
        assertEquals("tr", appLocale().language)
    }

    @Test
    fun `input amount uses dot in English and comma in Turkish`() {
        assertEquals("245.90", formatAmountForInput(24_590, Locale.ENGLISH))
        assertEquals("245,90", formatAmountForInput(24_590, Locale.forLanguageTag("tr-TR")))
    }

    @Test
    fun `input amount follows app locale by default`() {
        setAppLocale(Locale.ENGLISH)
        assertEquals("245.90", formatAmountForInput(24_590))
    }

    @Test
    fun `locale set from resources wins over device default`() {
        // Telefon dili Almanca ama Android İngilizce kaynakları seçti: biçim de İngilizce olmalı.
        Locale.setDefault(Locale.forLanguageTag("de-DE"))
        setAppLocale(Locale.ENGLISH)
        assertEquals("₺1,250.50", formatAmount(125_050))
        assertEquals("en", appLocale().language)
    }

    @Test
    fun `appLocale is English for English`() {
        Locale.setDefault(Locale.forLanguageTag("en-US"))
        assertEquals("en", appLocale().language)
    }
}
