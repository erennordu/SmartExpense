/*
 * Formatters.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Para ve tarih için dört küçük çeviri fonksiyonu içerir:
 *     formatAmount         -> 84750 (kuruş)      =>  "₺847,50"   (ekranda göstermek için)
 *     formatDayMonth       -> 2026-11-21 (tarih) =>  "21 Kasım"
 *     parseAmountToKurus   -> "847,50" (yazı)    =>  84750       (geçersizse null)
 *     formatAmountForInput -> 84750 (kuruş)      =>  "847,50"    (düzenleme formundaki tutar kutusu için)
 *
 * Ne işe yarar:
 *   UI katmanının yardımcısı. Para ve tarih yazımı her ekranda aynı görünsün diye tek bir yerde duruyor;
 *   biçimi değiştirmek istersek sadece bu dosyayı değiştirmemiz yeterli.
 *   Türkçe kurallar kullanılıyor: binlik ayırıcı nokta, kuruş ayırıcı virgül, ay adları Türkçe.
 *
 * Kullandığı dosyalar:
 *   - Sadece Java'nın hazır sınıfları (NumberFormat, DateTimeFormatter, Locale, BigDecimal).
 *     Projedeki başka bir dosyaya bağlı değil.
 *
 * Bu dosyayı kullanan:
 *   - ui/home/HomeScreen.kt -> formatAmount ve formatDayMonth: toplamı, kartların tutarını ve tarihini yazarken
 *   - ui/addexpense/AddExpenseScreen.kt -> parseAmountToKurus: tutar kutusundaki yazıyı kuruşa çevirirken;
 *                                         formatAmountForInput: düzenlemede kutuyu eski tutarla doldururken
 *   - test/.../ui/util/FormattersTest.kt -> parseAmountToKurus ve formatAmountForInput'un birim testleri
 *
 * Not: Bu dosyada sınıf yok. Fonksiyonlar dosyanın en üst seviyesinde (top-level) duruyor,
 * o yüzden başka dosyalardan import edilip doğrudan formatAmount(...) diye çağrılabiliyor.
 */
package com.eren.smartexpense.ui.util

import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// Locale: dil ve ülke kuralları. "tr-TR" = Türkçe/Türkiye: ondalık ayırıcı virgül, binlik nokta,
// ay adları Türkçe.
private val turkishLocale: Locale = Locale.forLanguageTag("tr-TR")

// Para birimini Türkiye para birimi kurallarına göre yazar ("₺" işareti, binlik nokta, kuruş virgülü).
private val currencyFormat: NumberFormat = NumberFormat.getCurrencyInstance(turkishLocale)

// "d MMMM" kalıbı: d = gün (başına 0 koymadan), MMMM = ayın tam adı.
private val dayMonthFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM", turkishLocale)

// Kuruşu TL'ye çevirmek için 100'e bölüyoruz.
// 100 değil 100.0 yazmamızın sebebi: iki tam sayı bölünürse küsurat atılır (23425 / 100 = 234 olurdu).
/** 84750 kuruş -> "₺847,50" */
fun formatAmount(amountInKurus: Long): String = currencyFormat.format(amountInKurus / 100.0)

/** 2026-11-21 -> "21 Kasım" */
fun formatDayMonth(date: LocalDate): String = date.format(dayMonthFormatter)

// Geçerli tutarın kalıbı (Regex = düzenli ifade, metnin "şekli" için bir kural):
//   \d{1,9}      -> 1 ile 9 arası rakam (TL kısmı; en fazla 999.999.999 TL, Long'a rahatça sığar)
//   ([.,]\d+)?   -> isteğe bağlı: bir virgül ya da nokta, ardından en az bir rakam (kuruş kısmı)
// Bu kalıba uymayanlar baştan reddedilir: "abc", "-10", "+5", "1e5", "1.250,50", 10+ basamaklı sayılar.
// Üç tırnakla yazılan metin ham yazıdır (raw string): içindeki ters bölüler olduğu gibi kalır,
// her birini iki kez yazmak gerekmez.
private val amountPattern = Regex("""\d{1,9}([.,]\d+)?""")

// formatAmount'ın tersi: kullanıcının yazdığı tutarı kuruşa çevirir.
// Long?: ya kuruş döner ya da null. null = "bu geçerli bir tutar değil" (boş, harf, 0, eksi, çok büyük).
// Çağıran yer null gelirse kaydetmeye izin vermemeli.
/** "50,25" -> 5025 kuruş. Geçerli bir tutar değilse null. */
fun parseAmountToKurus(text: String): Long? {
    // trim: baştaki ve sondaki boşlukları atar (" 50 " -> "50").
    val cleaned = text.trim()

    // matches: metnin TAMAMI kalıba uyuyor mu? Uymuyorsa hemen null dön (erken çıkış).
    if (!amountPattern.matches(cleaned)) return null

    // replace: Türkçede ondalık virgül, BigDecimal ise nokta bekliyor ("50,25" -> "50.25").
    // toBigDecimal: kesin ondalıklı sayı (Double'ın yuvarlama hataları yok). Kalıp kontrolünden geçtiği
    //   için yazı kesin bir sayı; toBigDecimalOrNull'a gerek yok.
    // movePointRight(2): virgülü 2 basamak sağa kaydırır, yani 100 ile çarpar (50.25 -> 5025).
    // setScale(0, HALF_UP): kuruşun küsuratı olmaz, en yakın tam sayıya yuvarla (5025.5 -> 5026).
    // toLong: Expense.amountInKurus Long olduğu için. En fazla 9 basamak TL olduğundan taşma olmaz.
    val kurus = cleaned.replace(',', '.').toBigDecimal()
        .movePointRight(2)
        .setScale(0, RoundingMode.HALF_UP)
        .toLong()

    // Sıfırı yuvarlamadan SONRA kontrol ediyoruz: "0,001" kalıba uyar ama 0 kuruşa yuvarlanır.
    return if (kurus > 0) kurus else null
}

// parseAmountToKurus'un tersi: düzenleme formunda tutar kutusunu doldurmak için.
// formatAmount'tan farkı: "₺" işareti ve binlik noktası YOK ("₺1.250,50" değil "1250,50").
// Çünkü kutudaki yazı tekrar parseAmountToKurus'tan geçecek ve o bu işaretleri kabul etmiyor.
/** 125050 kuruş -> "1250,50" */
fun formatAmountForInput(amountInKurus: Long): String =
    // movePointLeft(2): virgülü 2 basamak sola kaydırır, yani 100'e böler (125050 -> 1250.50).
    // toPlainString: "1250.50" yazısı (bilimsel yazım olmadan). replace: noktayı Türkçe virgüle çevirir.
    amountInKurus.toBigDecimal().movePointLeft(2).toPlainString().replace('.', ',')
