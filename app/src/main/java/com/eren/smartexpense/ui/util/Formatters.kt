/*
 * Formatters.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ham değerleri insanın okuyacağı metne çeviren iki küçük fonksiyon,
 *   bir de kullanıcının yazdığı tutarı kuruşa çeviren bir fonksiyon içerir:
 *     formatAmount       -> 84750 (kuruş)      =>  "₺847,50"
 *     formatDayMonth     -> 2026-11-21 (tarih) =>  "21 Kasım"
 *     parseAmountToKurus -> "847,50" (yazı)    =>  84750 (geçersizse null)
 *
 * Ne işe yarar:
 *   Para ve tarih yazımı her ekranda aynı görünsün diye tek bir yerde duruyor.
 *   Biçimi değiştirmek istersek sadece bu dosyayı değiştirmemiz yeterli.
 *   Türkçe kurallar kullanılıyor: binlik ayırıcı nokta, kuruş ayırıcı virgül, ay adları Türkçe.
 *
 * Kullandığı dosyalar:
 *   - Sadece Java'nın hazır sınıfları (NumberFormat, DateTimeFormatter, Locale, BigDecimal).
 *     Projedeki başka bir dosyaya bağlı değil.
 *
 * Bu dosyayı kullanan:
 *   - ui/home/HomeScreen.kt -> toplamı ve her kartın tutarını/tarihini yazarken
 *   - ui/addexpense/AddExpenseScreen.kt -> parseAmountToKurus, tutar kutusundaki yazıyı kuruşa çevirirken
 *   - test/.../ui/util/FormattersTest.kt -> parseAmountToKurus'un birim testleri
 *
 * Not: Bu dosyada sınıf yok. Fonksiyonlar dosyanın en üst seviyesinde duruyor,
 * o yüzden başka dosyalardan doğrudan formatAmount(...) diye çağrılabiliyor.
 */
package com.eren.smartexpense.ui.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// Türkçe biçimlendirme kuralları: ondalık ayırıcı virgül, binlik ayırıcı nokta, ay adları Türkçe.
private val turkishLocale: Locale = Locale.forLanguageTag("tr-TR")

private val currencyFormat: NumberFormat = NumberFormat.getCurrencyInstance(turkishLocale)
// Para Birimi Turkiye para birimi kurallarina gore yazar.

// "d MMMM" kalıbı: d = gün (başına 0 koymadan), MMMM = ayın tam adı.
private val dayMonthFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM", turkishLocale)

// Kuruşu TL'ye çevirmek için 100'e bölüyoruz.
// 100 değil 100.0 yazmamızın sebebi: iki tam sayı bölünürse küsurat atılır (23425 / 100 = 234 olurdu).
/** 84750 kuruş -> "₺847,50" */
fun formatAmount(amountInKurus: Long): String = currencyFormat.format(amountInKurus / 100.0)

/** 2026-11-21 -> "21 Kasım" */
fun formatDayMonth(date: LocalDate): String = date.format(dayMonthFormatter)

// formatAmount'ın tersi: kullanıcının yazdığı tutarı kuruşa çevirir.
// Long?: ya kuruş döner ya da null. null = "bu geçerli bir tutar değil" (boş, harf, 0 ya da eksi).
// Çağıran yer null gelirse kaydetmeye izin vermemeli.
/** "50,25" -> 5025 kuruş. Geçerli bir tutar değilse null. */
fun parseAmountToKurus(text: String): Long? {
    // trim: baştaki ve sondaki boşlukları atar (" 50 " -> "50").
    // replace: Türkçede ondalık virgül, BigDecimal ise nokta bekliyor ("50,25" -> "50.25").
    // toBigDecimalOrNull: yazıyı kesin ondalıklı sayıya çevirir, sayı değilse çökmez, null verir.
    // ?: return null: null geldiyse fonksiyon burada biter (erken çıkış).
    val amount = text.trim().replace(',', '.').toBigDecimalOrNull() ?: return null

    // Harcama 0 ya da eksi olamaz.
    if (amount <= BigDecimal.ZERO) return null

    // movePointRight(2): virgülü 2 basamak sağa kaydırır, yani 100 ile çarpar (50.25 -> 5025).
    // setScale(0, HALF_UP): kuruşun küsuratı olmaz, en yakın tam sayıya yuvarla (5025.5 -> 5026).
    // toLong: Expense.amountInKurus Long olduğu için.
    return amount.movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong()
}
