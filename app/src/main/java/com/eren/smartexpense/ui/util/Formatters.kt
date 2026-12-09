/*
 * Formatters.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Para ve tarih için sekiz küçük fonksiyon içerir:
 *     formatAmount         -> 84750 (kuruş)      =>  "₺847,50"   (ekranda göstermek için)
 *     formatDayMonth       -> 2026-11-21 (tarih) =>  "21 Kasım"
 *     formatFullDate       -> 2026-12-03 (tarih) =>  "3 Aralık 2026" (formdaki tarih alanı için)
 *     parseAmountToKurus   -> "847,50" (yazı)    =>  84750       (geçersizse null; "1.250" = bin iki yüz elli)
 *     isAmountIncomplete   -> "50," (yazı)       =>  true        (yazılmaya devam ediyor, hata gösterme)
 *     formatAmountForInput -> 84750 (kuruş)      =>  "847,50"    (düzenleme formundaki tutar kutusu için)
 *     formatMonthYear      -> 2026-12 (ay)       =>  "Aralık 2026" (aylık özet ekranının ay başlığı)
 *     formatDifference     -> 32000 / -8000 / 0  =>  "+₺320,00" / "−₺80,00" / "₺0,00" (geçen ayla fark)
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
 *   - ui/summary/SummaryScreen.kt -> formatAmount: toplam ve kategori tutarları; formatMonthYear: ay başlığı;
 *                                  formatDifference: geçen ayla fark yazısı
 *   - ui/addexpense/AddExpenseScreen.kt -> parseAmountToKurus: tutar kutusundaki yazıyı kuruşa çevirirken;
 *                                         isAmountIncomplete: yarım yazılmış tutarda hatayı gizlerken;
 *                                         formatAmountForInput: düzenlemede kutuyu eski tutarla doldururken;
 *                                         formatFullDate: tarih alanında seçili günü yazarken
 *   - ui/ask/AnswerText.kt -> formatAmount, formatDifference, formatMonthYear ve formatFullDate: cevap cümlesinde tutar ve tarihler
 *   - test/.../ui/util/FormattersTest.kt -> parseAmountToKurus, isAmountIncomplete ve formatAmountForInput ve formatFullDate'in
 *                                          birim testleri; ayrıca formatMonthYear ve formatDifference testleri
 *
 * Not: Bu dosyada sınıf yok. Fonksiyonlar dosyanın en üst seviyesinde (top-level) duruyor,
 * o yüzden başka dosyalardan import edilip doğrudan formatAmount(...) diye çağrılabiliyor.
 */
package com.eren.smartexpense.ui.util

import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

// Locale: dil ve ülke kuralları. "tr-TR" = Türkçe/Türkiye: ondalık ayırıcı virgül, binlik nokta,
// ay adları Türkçe.
private val turkishLocale: Locale = Locale.forLanguageTag("tr-TR")

// Para birimini Türkiye para birimi kurallarına göre yazar ("₺" işareti, binlik nokta, kuruş virgülü).
private val currencyFormat: NumberFormat = NumberFormat.getCurrencyInstance(turkishLocale)

// "d MMMM" kalıbı: d = gün (başına 0 koymadan), MMMM = ayın tam adı.
private val dayMonthFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM", turkishLocale)

// "d MMMM yyyy" kalıbı: yyyy = dört haneli yıl. Tarih seçici alanında yıl da görünsün diye.
private val fullDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", turkishLocale)

// "LLLL yyyy" kalıbı: LLLL = ayın tek başına yazılan adı (Aralık), yyyy = yıl.
// MMMM yerine LLLL: bazı dillerde ay adı cümle içinde ve tek başına farklı yazılır; başlıkta tek başına yazılanı isteriz.
private val monthYearFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("LLLL yyyy", turkishLocale)

// Kuruşu TL'ye çevirmek için 100'e bölüyoruz.
// 100 değil 100.0 yazmamızın sebebi: iki tam sayı bölünürse küsurat atılır (23425 / 100 = 234 olurdu).
/** 84750 kuruş -> "₺847,50" */
fun formatAmount(amountInKurus: Long): String = currencyFormat.format(amountInKurus / 100.0)

/** 2026-11-21 -> "21 Kasım" */
fun formatDayMonth(date: LocalDate): String = date.format(dayMonthFormatter)

/** 2026-12-03 -> "3 Aralık 2026" */
fun formatFullDate(date: LocalDate): String = date.format(fullDateFormatter)

// YearMonth'u da (gün yok) aynı formatter ile yazabiliriz. Türkçe ay adları zaten büyük harfle başlar;
// yine de ilk harfi Türkçe kurallarıyla büyütüyoruz ki Java'nın sürümüne göre sonuç değişmesin
// (Türkçede "i" büyüyünce "İ" olur, bu yüzden turkishLocale veriyoruz).
/** 2026-12 -> "Aralık 2026" */
fun formatMonthYear(month: YearMonth): String =
    month.format(monthYearFormatter).replaceFirstChar { it.titlecase(turkishLocale) }

// Gerçek eksi işareti (U+2212). Klavyedeki tire (-) kısa çizgidir; eksi işareti "+" ile aynı
// genişlikte ve hizada durur, sayının önünde daha düzgün görünür.
// "\u2212": Kotlin'de Unicode karakter yazma şekli (\u + 4 haneli onaltılık kod). Ekranda "−" olarak görünür.
private const val MINUS_SIGN = "\u2212"

// Geçen ayla farkı işaretli yazar: pozitife "+", negatife eksi işareti koyar ve tutarı hep
// pozitif (mutlak değer) yazar; çünkü işareti kendimiz ekliyoruz. Sıfırda işaret yok: "değişmedi".
// when: sırayla koşullara bakar, ilk doğru olanı seçer.
/** 32000 -> "+₺320,00", -8000 -> "−₺80,00", 0 -> "₺0,00" */
fun formatDifference(differenceInKurus: Long): String = when {
    differenceInKurus > 0 -> "+" + formatAmount(differenceInKurus)
    differenceInKurus < 0 -> MINUS_SIGN + formatAmount(-differenceInKurus)
    else -> formatAmount(0)
}

// Tutarın iki kabul edilen şekli var (Regex = düzenli ifade, metnin "şekli" için bir kural).
// Üç tırnakla yazılan metin ham yazıdır (raw string): içindeki ters bölüler olduğu gibi kalır.
//
// 1) Düz tutar: "1250", "45,90", "12.5"
//   \d{1,9}      -> 1 ile 9 arası rakam (TL kısmı; en fazla 999.999.999 TL)
//   ([.,]\d+)?   -> isteğe bağlı: bir virgül ya da nokta, ardından en az bir rakam (kuruş kısmı)
private val amountPattern = Regex("""\d{1,9}([.,]\d+)?""")

// 2) Binlik noktalı tutar: "1.250", "12.345.678", "1.250,50"
//   [1-9]\d{0,2} -> ilk grup: 1-3 rakam, 0 ile başlamaz ("0.500" binlik değil, yarım lira)
//   (\.\d{3}){1,2} -> bir ya da iki kez "nokta + tam 3 rakam" (en fazla 999.999.999)
//   (,\d+)?      -> isteğe bağlı kuruş, sadece VİRGÜLLE
// "Akıllı kural" bu: noktadan sonra tam 3 rakam varsa Türkçedeki gibi binlik ayırıcı sayılır.
// 1-2 rakam varsa (ör. "12.5") nokta kuruş ayırıcıdır; klavyesinde virgül olmayanlar kuruş yazabilsin diye.
private val thousandsPattern = Regex("""[1-9]\d{0,2}(\.\d{3}){1,2}(,\d+)?""")

// Kaydedilebilecek en büyük tutar: 999.999.999,99 TL. Long'a rahatça sığar.
private const val MAX_AMOUNT_IN_KURUS = 99_999_999_999L

// formatAmount'ın tersi: kullanıcının yazdığı tutarı kuruşa çevirir.
// Long?: ya kuruş döner ya da null. null = "bu geçerli bir tutar değil" (boş, harf, 0, eksi, çok büyük).
// Çağıran yer null gelirse kaydetmeye izin vermemeli.
/** "50,25" -> 5025, "1.250" -> 125000 kuruş. Geçerli bir tutar değilse null. */
fun parseAmountToKurus(text: String): Long? {
    // trim: baştaki ve sondaki boşlukları atar (" 50 " -> "50").
    val cleaned = text.trim()

    // BigDecimal'in anlayacağı hale getir: binlik noktalar atılır, kuruş virgülü noktaya döner.
    // when: sırayla koşullara bakar, ilk doğru olanın sonucunu verir. Binlik şekli ÖNCE kontrol
    //   ediliyor, çünkü "1.250" iki kalıba da uyar ve biz binlik anlamını istiyoruz.
    // matches: metnin TAMAMI kalıba uyuyor mu? Hiçbirine uymuyorsa null dön (erken çıkış).
    val normalized = when {
        thousandsPattern.matches(cleaned) -> cleaned.replace(".", "").replace(',', '.') // "1.250,50" -> "1250.50"
        amountPattern.matches(cleaned) -> cleaned.replace(',', '.')                     // "45,90" -> "45.90"
        else -> return null
    }

    // toBigDecimal: kesin ondalıklı sayı (Double'ın yuvarlama hataları yok).
    // movePointRight(2): virgülü 2 basamak sağa kaydırır, yani 100 ile çarpar (50.25 -> 5025).
    // setScale(0, HALF_UP): kuruşun küsuratı olmaz, en yakın tam sayıya yuvarla (5025.5 -> 5026).
    val kurus = normalized.toBigDecimal()
        .movePointRight(2)
        .setScale(0, RoundingMode.HALF_UP)
        .toLong()

    // Sınırları yuvarlamadan SONRA kontrol ediyoruz:
    //  - "0,001" kalıba uyar ama 0 kuruşa yuvarlanır -> reddedilmeli.
    //  - "999999999,995" kalıba uyar ama 1.000.000.000,00'a yuvarlanır -> sınır aşılır, reddedilmeli.
    //    (Eskiden kaydediliyordu ve düzenleme formu bu tutarı geçersiz sayıp açamıyordu.)
    return if (kurus in 1..MAX_AMOUNT_IN_KURUS) kurus else null
}

// Kullanıcının yazmayı henüz bitirmediği tutarlar: "50," "1.250," "1.250." "1.250.0".
// Bunlar geçerli tutar değil (parseAmountToKurus null verir) ama hata da sayılmamalı:
// kullanıcı bir sonraki rakamı yazacak. Form, kırmızı hatayı bu durumda göstermiyor.
//   \d{1,9}[.,]                 -> rakamlar + sonda ayırıcı ("50,", "12.")
//   [1-9]\d{0,2}(\.\d{3}){1,2}, -> binlik noktalı + sonda virgül ("1.250,")
//   [1-9]\d{0,2}\.\d{3}\.\d{0,2} -> ikinci binlik grubu yazılıyor ("1.250.", "1.250.00")
// | : "ya da" demek; üç şekilden biri yeterli.
private val incompleteAmountPattern =
    Regex("""\d{1,9}[.,]|[1-9]\d{0,2}(\.\d{3}){1,2},|[1-9]\d{0,2}\.\d{3}\.\d{0,2}""")

/** "50," -> true (yazılmaya devam ediyor), "abc" -> false. */
fun isAmountIncomplete(text: String): Boolean = incompleteAmountPattern.matches(text.trim())

// parseAmountToKurus'un tersi: düzenleme formunda tutar kutusunu doldurmak için.
// formatAmount'tan farkı: "₺" işareti ve binlik noktası YOK ("₺1.250,50" değil "1250,50").
// Çünkü kutudaki yazı tekrar parseAmountToKurus'tan geçecek ve o bu işaretleri kabul etmiyor.
/** 125050 kuruş -> "1250,50" */
fun formatAmountForInput(amountInKurus: Long): String =
    // movePointLeft(2): virgülü 2 basamak sola kaydırır, yani 100'e böler (125050 -> 1250.50).
    // toPlainString: "1250.50" yazısı (bilimsel yazım olmadan). replace: noktayı Türkçe virgüle çevirir.
    amountInKurus.toBigDecimal().movePointLeft(2).toPlainString().replace('.', ',')
