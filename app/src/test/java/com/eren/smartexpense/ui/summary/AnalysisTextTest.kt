/*
 * AnalysisTextTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Analiz ekranının yazı mantığını telefon olmadan dener:
 *     - analysisSummaryParts: kaç kategori arttı / azaldı, en büyük artış hangi kategoride, toplam fark
 *     - analysisSentenceKind / analysisCountsKind: ilk ay, aynı toplam, fazla, az ve yalnız azalış durumlarında
 *       hangi cümle şablonu seçilir
 *     - analysisMonthName: ay adının tam ve kısa hali, dile göre
 *     - strings_analysis.xml: Türkçe ay ekleri ("Ocak'ta", "Eylül'den" ...) ünlü uyumuna uygun mu,
 *       her dizide 12 ay var mı, İngilizce dosyada da 12'şer ay var mı
 *
 * Ne işe yarar:
 *   Türkçe ekler her ay için elle yazıldığı için bir yazım hatası kolay kaçar; bu test o listeyi
 *   dosyadan okuyup kontrol eder. Hesap fonksiyonları düz Kotlin olduğu için emülatör gerekmez.
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/summary/AnalysisText.kt   -> denenen fonksiyonlar
 *   - main/.../ui/summary/MonthlySummary.kt -> CategoryTotal / MonthlySummary (elle kurulan örnekler)
 *   - main/res/values/strings_analysis.xml, values-en/strings_analysis.xml -> ay ekleri dizileri
 *
 * Bu dosyayı kullananlar:
 *   - Uygulama kullanmıyor; ./gradlew test ile çalışır.
 */
package com.eren.smartexpense.ui.summary

import com.eren.smartexpense.data.model.Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import java.time.YearMonth
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

class AnalysisTextTest {

    private fun summary(vararg rows: CategoryTotal, previousTotal: Long = 0L) = MonthlySummary(
        month = YearMonth.of(2026, 12),
        totalInKurus = rows.sumOf { it.amountInKurus },
        categories = rows.toList(),
        previousTotalInKurus = previousTotal,
    )

    @Test
    fun `counts increased and decreased categories and finds the biggest increase`() {
        val parts = analysisSummaryParts(
            summary(
                CategoryTotal(Category.FOOD, 3_000, 50, previousAmountInKurus = 2_000), // +1000
                CategoryTotal(Category.GROCERY, 2_000, 33, previousAmountInKurus = 1_800), // +200
                CategoryTotal(Category.SHOPPING, 1_000, 17, previousAmountInKurus = 1_500), // -500
                CategoryTotal(Category.BILLS, 500, 0, previousAmountInKurus = 500), // aynı
                previousTotal = 5_800,
            ),
        )
        assertEquals(2, parts.increasedCount)
        assertEquals(1, parts.decreasedCount)
        assertEquals(Category.FOOD, parts.biggestIncrease)
        assertEquals(6_500L - 5_800L, parts.totalDifferenceInKurus)
    }

    @Test
    fun `only decreases give no biggest increase`() {
        val parts = analysisSummaryParts(
            summary(
                CategoryTotal(Category.FOOD, 500, 100, previousAmountInKurus = 2_000),
                CategoryTotal(Category.GROCERY, 0, 0, previousAmountInKurus = 300),
                previousTotal = 2_300,
            ),
        )
        assertEquals(0, parts.increasedCount)
        assertEquals(2, parts.decreasedCount)
        assertNull(parts.biggestIncrease)
        assertEquals(-1_800L, parts.totalDifferenceInKurus)
    }

    @Test
    fun `equal totals with no changes give zero counts`() {
        val parts = analysisSummaryParts(
            summary(CategoryTotal(Category.FOOD, 500, 100, previousAmountInKurus = 500), previousTotal = 500),
        )
        assertEquals(0, parts.increasedCount)
        assertEquals(0, parts.decreasedCount)
        assertNull(parts.biggestIncrease)
        assertEquals(0L, parts.totalDifferenceInKurus)
    }

    @Test
    fun `empty summary is all zero`() {
        val parts = analysisSummaryParts(summary())
        assertEquals(0, parts.increasedCount)
        assertEquals(0, parts.decreasedCount)
        assertNull(parts.biggestIncrease)
    }

    @Test
    fun `sentence kind covers first equal more and less`() {
        val row = CategoryTotal(Category.FOOD, 500, 100, previousAmountInKurus = 500)
        assertEquals(AnalysisSentenceKind.FIRST, analysisSentenceKind(summary(row, previousTotal = 0)))
        assertEquals(AnalysisSentenceKind.SAME, analysisSentenceKind(summary(row, previousTotal = 500)))
        assertEquals(AnalysisSentenceKind.MORE, analysisSentenceKind(summary(row, previousTotal = 400)))
        assertEquals(AnalysisSentenceKind.LESS, analysisSentenceKind(summary(row, previousTotal = 900)))
    }

    @Test
    fun `counts kind for equal totals is none`() {
        val s = summary(CategoryTotal(Category.FOOD, 500, 100, previousAmountInKurus = 500), previousTotal = 500)
        assertEquals(AnalysisCountsKind.NONE, analysisCountsKind(s, analysisSummaryParts(s)))
    }

    @Test
    fun `counts kind for only decreases is down only and for no previous data is none`() {
        val down = summary(
            CategoryTotal(Category.FOOD, 500, 100, previousAmountInKurus = 2_000),
            previousTotal = 2_000,
        )
        assertEquals(AnalysisCountsKind.DOWN_ONLY, analysisCountsKind(down, analysisSummaryParts(down)))
        val first = summary(CategoryTotal(Category.FOOD, 500, 100, previousAmountInKurus = 0), previousTotal = 0)
        assertEquals(AnalysisCountsKind.NONE, analysisCountsKind(first, analysisSummaryParts(first)))
        val both = summary(
            CategoryTotal(Category.FOOD, 500, 50, previousAmountInKurus = 100),
            CategoryTotal(Category.GROCERY, 100, 50, previousAmountInKurus = 400),
            previousTotal = 500,
        )
        assertEquals(AnalysisCountsKind.BOTH, analysisCountsKind(both, analysisSummaryParts(both)))
        val up = summary(CategoryTotal(Category.FOOD, 500, 100, previousAmountInKurus = 100), previousTotal = 100)
        assertEquals(AnalysisCountsKind.UP_ONLY, analysisCountsKind(up, analysisSummaryParts(up)))
    }

    @Test
    fun `month names are full or short and capitalised by the locale`() {
        val december = YearMonth.of(2026, 12)
        val turkish = Locale.forLanguageTag("tr-TR")
        assertEquals("Aralık", analysisMonthName(december, short = false, locale = turkish))
        assertEquals("Ara", analysisMonthName(december, short = true, locale = turkish))
        assertEquals("Ocak", analysisMonthName(YearMonth.of(2026, 1), short = false, locale = turkish))
        assertEquals("December", analysisMonthName(december, short = false, locale = Locale.ENGLISH))
        assertEquals("Dec", analysisMonthName(december, short = true, locale = Locale.ENGLISH))
    }

    // Dizileri doğrudan XML dosyasından okuyoruz: birim testinin çalışma klasörü app/ modülüdür.
    // replace: Android kaynak dosyasında kesme işareti \' diye yazılır; çalışma anında ters bölü kalkar.
    // Biz dosyayı ham okuduğumuz için onu kendimiz kaldırıyoruz.
    private fun readArray(path: String, name: String): List<String> {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(path))
        val arrays = document.getElementsByTagName("string-array")
        for (i in 0 until arrays.length) {
            val array = arrays.item(i) as Element
            if (array.getAttribute("name") == name) {
                val items = array.getElementsByTagName("item")
                return (0 until items.length).map { items.item(it).textContent.replace("\\'", "'") }
            }
        }
        error("$name dizisi $path içinde yok")
    }

    @Test
    fun `turkish locative forms follow vowel harmony for all 12 months`() {
        val forms = readArray("src/main/res/values/strings_analysis.xml", "analysis_month_in")
        assertEquals(
            listOf(
                "Ocak'ta", "Şubat'ta", "Mart'ta", "Nisan'da", "Mayıs'ta", "Haziran'da",
                "Temmuz'da", "Ağustos'ta", "Eylül'de", "Ekim'de", "Kasım'da", "Aralık'ta",
            ),
            forms,
        )
    }

    @Test
    fun `turkish ablative forms follow vowel harmony for all 12 months`() {
        val forms = readArray("src/main/res/values/strings_analysis.xml", "analysis_month_from")
        assertEquals(
            listOf(
                "Ocak'tan", "Şubat'tan", "Mart'tan", "Nisan'dan", "Mayıs'tan", "Haziran'dan",
                "Temmuz'dan", "Ağustos'tan", "Eylül'den", "Ekim'den", "Kasım'dan", "Aralık'tan",
            ),
            forms,
        )
    }

    @Test
    fun `english arrays also have 12 entries`() {
        assertEquals(12, readArray("src/main/res/values-en/strings_analysis.xml", "analysis_month_in").size)
        assertEquals(12, readArray("src/main/res/values-en/strings_analysis.xml", "analysis_month_from").size)
    }
}
