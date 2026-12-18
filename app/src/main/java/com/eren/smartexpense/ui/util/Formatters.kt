/*
 * Formatters.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Para ve tarih için dokuz küçük fonksiyon içerir:
 *     appLocale / setAppLocale -> (dil)          =>  İngilizce ya da Türkçe (MainActivity bildirdiyse o, yoksa telefon dili; başka dil gelirse Türkçe)
 *     formatAmount         -> 84750 (kuruş)      =>  "₺847,50"   (ekranda göstermek için)
 *     formatDayMonth       -> 2026-11-21 (tarih) =>  "21 Kasım"
 *     formatFullDate       -> 2026-12-03 (tarih) =>  "3 Aralık 2026" (formdaki tarih alanı için)
 *     parseAmountToKurus   -> "847,50" (yazı)    =>  84750       (geçersizse null; "1.250" = bin iki yüz elli)
 *     isAmountIncomplete   -> "50," (yazı)       =>  true        (yazılmaya devam ediyor, hata gösterme)
 *     formatAmountForInput -> 84750 (kuruş)      =>  "847,50" / "847.50" (düzenleme formundaki tutar kutusu için)
 *     formatMonthYear      -> 2026-12 (ay)       =>  "Aralık 2026" (aylık özet ekranının ay başlığı)
 *     formatDifference     -> 32000 / -8000 / 0  =>  "+₺320,00" / "−₺80,00" / "₺0,00" (geçen ayla fark)
 *
 * Ne işe yarar:
 *   UI katmanının yardımcısı. Para ve tarih yazımı her ekranda aynı görünsün diye tek bir yerde duruyor;
 *   biçimi değiştirmek istersek sadece bu dosyayı değiştirmemiz yeterli.
 *   Biçimler uygulamanın diline uyar (appLocale): Türkçede binlik ayırıcı nokta, kuruş virgül, ay adları Türkçe
 *   ("₺1.250,50", "Aralık"); İngilizcede binlik virgül, kuruş nokta, ay adları İngilizce ("₺1,250.50", "December").
 *   Dil çalışırken değişebildiği için biçimlendiriciler her çağrıda yeniden kuruluyor (tek val'da saklanmıyor).
 *   parseAmountToKurus / isAmountIncomplete dilden bağımsız (hem virgül hem nokta kabul eder); formatAmountForInput sadece ondalık işaretini dile göre seçer.
 *
 * Kullandığı dosyalar:
 *   - Sadece Java'nın hazır sınıfları (DecimalFormat, DateTimeFormatter, Locale, BigDecimal).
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
 *   - MainActivity.kt -> setAppLocale: onCreate'te, Android'in seçtiği metin diline (format_locale) göre biçim dilini bildirir
 *   - AppContainer.kt -> appLocale: fiş okuyucuya (ClaudeReceiptScanner) "uygulamanın dili" fonksiyonu olarak verilir
 *   - ui/expenses/ExpensesScreen.kt -> appLocale, formatDayMonth, formatFullDate: gün başlıkları
 *   - androidTest: AddExpenseScreenTest, AskScreenTest, SummaryScreenTest -> beklenen tutar/tarih yazısını bu fonksiyonlarla üretir
 *   - test/.../ui/util/FormattersTest.kt -> parseAmountToKurus, isAmountIncomplete ve formatAmountForInput ve formatFullDate'in
 *                                          birim testleri; ayrıca formatMonthYear, formatDifference ve appLocale (İngilizce dahil) testleri
 *
 * Not: Bu dosyada sınıf yok. Fonksiyonlar dosyanın en üst seviyesinde (top-level) duruyor,
 * o yüzden başka dosyalardan import edilip doğrudan formatAmount(...) diye çağrılabiliyor.
 */
package com.eren.smartexpense.ui.util

import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

// Locale: dil ve ülke kuralları. "tr-TR" = Türkçe/Türkiye: ondalık ayırıcı virgül, binlik nokta,
// ay adları Türkçe.
private val turkishLocale: Locale = Locale.forLanguageTag("tr-TR")

// Uygulamanın o an konuştuğu dil: telefonun/uygulamanın dili İngilizceyse İngilizce, başka her durumda Türkçe.
// Neden Türkçeye dönüyoruz: metinlerimiz sadece iki dilde (values = Türkçe, values-en = İngilizce). Telefon
// Almanca olsa bile Android Türkçe metinleri gösterir; tarih ve tutarı da Türkçe yazarsak ikisi karışmaz.
// Locale.getDefault(): o anki varsayılan dil. Kullanıcı dili değiştirince bu değer değişir; bu yüzden
// biçimlendiricileri tek seferlik (val) saklamıyoruz, her çağrıda bu fonksiyona bakıyoruz.
//
// İki kaynak var, sırayla bakılır:
//  1) resourceLocale: MainActivity'nin Android'in GERÇEKTEN seçtiği metin dosyasına (values / values-en)
//     bakarak bildirdiği dil. Telefon dil listesi [Almanca, İngilizce] ise Android İngilizce metinleri
//     seçer ama Locale.getDefault() "de" der; tutar ve tarihin metinlerle aynı dilde çıkması için bu değer önceliklidir.
//  2) Henüz bildirilmediyse (birim testleri, Activity'siz Compose testleri) Locale.getDefault() bakılır.
// @Volatile: değer bir iş parçacığında yazılıp başkasında okunabilir; @Volatile yazılanın hemen görünmesini sağlar.
@Volatile
private var resourceLocale: Locale? = null

/** MainActivity.onCreate çağırır: biçimlendirme dilini, Android'in seçtiği metin diline eşitler. */
fun setAppLocale(locale: Locale) {
    resourceLocale = locale
}

// internal: sadece bu modülün (testlerin de) görebildiği fonksiyon. Testler bildirilen dili geri silebilsin diye.
internal fun resetAppLocale() {
    resourceLocale = null
}

fun appLocale(): Locale =
    resourceLocale
        ?: if (Locale.getDefault().language == "en") Locale.ENGLISH else turkishLocale

// "d MMMM" kalıbı: d = gün (başına 0 koymadan), MMMM = ayın tam adı.
private fun dayMonthFormatter(locale: Locale): DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM", locale)

// "d MMMM yyyy" kalıbı: yyyy = dört haneli yıl. Tarih seçici alanında yıl da görünsün diye.
private fun fullDateFormatter(locale: Locale): DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", locale)

// "LLLL yyyy" kalıbı: LLLL = ayın tek başına yazılan adı (Aralık), yyyy = yıl.
// MMMM yerine LLLL: bazı dillerde ay adı cümle içinde ve tek başına farklı yazılır; başlıkta tek başına yazılanı isteriz.
private fun monthYearFormatter(locale: Locale): DateTimeFormatter = DateTimeFormatter.ofPattern("LLLL yyyy", locale)

// Para biçimi: "₺" + binlik ayırıcı + iki kuruş hanesi. Kalıptaki "#,##0.00" sadece şekli anlatır;
// asıl ayırıcı karakterleri DecimalFormatSymbols dilden alır (tr: "1.250,50", en: "1,250.50").
// "₺" işaretini kalıba kendimiz yazıyoruz: İngilizce için ülkesiz Locale'de (Locale.ENGLISH) hazır para
// birimi biçimi "₺" yerine genel bir işaret (¤) verirdi. Böylece iki dilde de simge hep ₺ olur.
// Her çağrıda yeni DecimalFormat üretiyoruz (DecimalFormat birden çok iş parçacığından (thread) aynı anda kullanımda güvenli değildir ve
// dil çalışırken değişebilir, o yüzden tek bir val'da saklamıyoruz).
private fun currencyFormat(locale: Locale): DecimalFormat =
    DecimalFormat("₺#,##0.00", DecimalFormatSymbols.getInstance(locale))

// Kuruşu TL'ye çevirmek için 100'e bölüyoruz.
// 100 değil 100.0 yazmamızın sebebi: iki tam sayı bölünürse küsurat atılır (23425 / 100 = 234 olurdu).
// locale = appLocale(): varsayılan parametre. Çağıran bir şey vermezse o anki uygulama dili kullanılır;
// bu yüzden formatAmount(x) diye çağıran eski kodlar değişmeden derlenir. Testler dili elle verebilir.
/** 84750 kuruş -> "₺847,50" (Türkçe) / "₺847.50" (İngilizce) */
fun formatAmount(amountInKurus: Long, locale: Locale = appLocale()): String =
    currencyFormat(locale).format(amountInKurus / 100.0)

// Kuruşu olmayan tutarı kısaltır: "₺1.500,00" -> "₺1.500"; kuruş varsa dokunmaz ("₺125,50"). Dar satırlar için (Bütçe sayfası).
fun formatAmountShort(amountInKurus: Long, locale: Locale = appLocale()): String =
    formatAmount(amountInKurus, locale).removeSuffix(",00").removeSuffix(".00")

/** 2026-11-21 -> "21 Kasım" / "21 November" */
fun formatDayMonth(date: LocalDate, locale: Locale = appLocale()): String =
    date.format(dayMonthFormatter(locale))

/** 2026-12-03 -> "3 Aralık 2026" / "3 December 2026" */
fun formatFullDate(date: LocalDate, locale: Locale = appLocale()): String =
    date.format(fullDateFormatter(locale))

// YearMonth'u da (gün yok) aynı formatter ile yazabiliriz. Ay adları zaten büyük harfle başlar;
// yine de ilk harfi dilin kurallarıyla büyütüyoruz ki Java'nın sürümüne göre sonuç değişmesin
// (Türkçede "i" büyüyünce "İ" olur, bu yüzden verilen locale'i titlecase'e de veriyoruz).
/** 2026-12 -> "Aralık 2026" / "December 2026" */
fun formatMonthYear(month: YearMonth, locale: Locale = appLocale()): String =
    month.format(monthYearFormatter(locale)).replaceFirstChar { it.titlecase(locale) }

// Gerçek eksi işareti (U+2212). Klavyedeki tire (-) kısa çizgidir; eksi işareti "+" ile aynı
// genişlikte ve hizada durur, sayının önünde daha düzgün görünür.
// "\u2212": Kotlin'de Unicode karakter yazma şekli (\u + 4 haneli onaltılık kod). Ekranda "−" olarak görünür.
private const val MINUS_SIGN = "\u2212"

// Geçen ayla farkı işaretli yazar: pozitife "+", negatife eksi işareti koyar ve tutarı hep
// pozitif (mutlak değer) yazar; çünkü işareti kendimiz ekliyoruz. Sıfırda işaret yok: "değişmedi".
// when: sırayla koşullara bakar, ilk doğru olanı seçer.
/** 32000 -> "+₺320,00", -8000 -> "−₺80,00", 0 -> "₺0,00" (İngilizcede "+₺320.00" gibi) */
fun formatDifference(differenceInKurus: Long, locale: Locale = appLocale()): String = when {
    differenceInKurus > 0 -> "+" + formatAmount(differenceInKurus, locale)
    differenceInKurus < 0 -> MINUS_SIGN + formatAmount(-differenceInKurus, locale)
    else -> formatAmount(0, locale)
}

// Tutarın iki kabul edilen şekli var (Regex = düzenli ifade, metnin "şekli" için bir kural).
// Üç tırnakla yazılan metin ham yazıdır (raw string): içindeki ters bölüler olduğu gibi kalır.
//
// 1) Düz tutar: "1250", "45,90", "12.5"
//   \d{1,9}      -> 1 ile 9 arası rakam (TL kısmı; en fazla 999.999.999 TL)
//   ([.,]\d{1,2})? -> isteğe bağlı: bir virgül ya da nokta, ardından 1 ya da 2 rakam (kuruş kısmı)
// Kuruştan sonra en fazla 2 rakam: 3 rakam sessizce yuvarlanırsa "1,250" (İngilizce yazanın bin iki yüz elli
// demesi) ₺1,25 olarak kaydedilirdi. Reddedince form mevcut hata mesajını gösteriyor.
private val amountPattern = Regex("""\d{1,9}([.,]\d{1,2})?""")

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

    // Sınır kontrolü: kuruş en az 1 ("0" ve "0,00" reddedilir) ve en fazla MAX_AMOUNT_IN_KURUS olmalı.
    // Kuruştan sonra en fazla 2 rakam kabul ettiğimiz için yuvarlama artık yarım kuruşa denk gelmez;
    // setScale sadece güvenlik için duruyor.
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
/** 125050 kuruş -> "1250,50" (Türkçe) / "1250.50" (İngilizce) */
fun formatAmountForInput(amountInKurus: Long, locale: Locale = appLocale()): String =
    // movePointLeft(2): virgülü 2 basamak sola kaydırır, yani 100'e böler (125050 -> 1250.50).
    // toPlainString: "1250.50" yazısı (bilimsel yazım olmadan).
    // İngilizcede nokta olduğu gibi kalır ("1250.50"); Türkçede virgüle çevrilir ("1250,50").
    amountInKurus.toBigDecimal().movePointLeft(2).toPlainString()
        .let { if (locale.language == "en") it else it.replace('.', ',') }
