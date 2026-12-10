/*
 * AnalysisText.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Analiz ekranındaki özet paragrafının "ham maddesini" hazırlayan düz (Compose'suz) fonksiyonlar:
 *     AnalysisSummaryParts   -> paragrafın sayıları: kaç kategori arttı, kaç kategori azaldı,
 *                               en büyük artış hangi kategoride (yoksa null), toplam fark
 *     analysisSummaryParts   -> bir MonthlySummary'den bu paketi çıkarır
 *     analysisMonthName      -> ayın adı (tam: "Aralık", kısa: "Ara"), dile göre
 *     analysisSentenceKind / analysisCountsKind -> hangi cümle şablonunun seçileceği kararı (ilk cümle:
 *                               ilk ay / aynı / fazla / az; sayı cümlesi: ikisi / biri / hiç)
 *     biggestIncreaseTextRes ->"En büyük artış Yeme-İçme'de." cümlesinin kategoriye özel metin kaynağı
 *
 * Ne işe yarar:
 *   Hesap ekrandan ayrı durunca emülatörsüz birim testiyle denenebilir (AnalysisTextTest).
 *   Ekran (SummaryScreen) bu paketten cümleyi kurar; hesabı kendisi yapmaz.
 *
 * Kullandığı dosyalar:
 *   - ui/summary/MonthlySummary.kt  -> MonthlySummary / CategoryTotal (donmuş dosya, olduğu gibi kullanılır)
 *   - data/model/Category.kt        -> kategori enum'u
 *   - res/values/strings_analysis.xml -> analysis_biggest_... (kategoriye özel Türkçe ekler)
 *
 * Bu dosyayı kullananlar:
 *   - ui/summary/SummaryScreen.kt -> özet kartını ve ay adlarını çizerken
 *   - ui/ask/AnswerText.kt        -> analysisMonthName: karşılaştırma çubuğu etiketinde ay adı
 *   - test/.../ui/summary/AnalysisTextTest.kt -> birim testleri
 */
package com.eren.smartexpense.ui.summary

import androidx.annotation.StringRes
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * Özet paragrafının sayıları. biggestIncrease: farkı en büyük pozitif olan kategori (artan yoksa null).
 */
data class AnalysisSummaryParts(
    val increasedCount: Int,
    val decreasedCount: Int,
    val biggestIncrease: Category?,
    val totalDifferenceInKurus: Long,
)

// count { }: şartı sağlayan eleman sayısı. maxByOrNull: en büyük olanı verir, liste boşsa null
// (soru işaretli "OrNull" adı: boşsa hata vermez). Eşit farkta listedeki ilk (tutarı büyük olan) kazanır.
fun analysisSummaryParts(summary: MonthlySummary): AnalysisSummaryParts {
    val increased = summary.categories.filter { it.differenceInKurus > 0 }
    return AnalysisSummaryParts(
        increasedCount = increased.size,
        decreasedCount = summary.categories.count { it.differenceInKurus < 0 },
        biggestIncrease = increased.maxByOrNull { it.differenceInKurus }?.category,
        totalDifferenceInKurus = summary.totalDifferenceInKurus,
    )
}

// Ayın adı. TextStyle.FULL_STANDALONE: "Aralık" (cümle içinde değil, tek başına yazılan hal);
// SHORT_STANDALONE: "Ara". replaceFirstChar + titlecase(locale): ilk harf büyür; Türkçede "i" -> "İ" olsun diye
// dil (locale) verilir. Sistem sürümüne göre küçük/büyük harf değişmesin diye bunu kendimiz yapıyoruz.
fun analysisMonthName(month: YearMonth, short: Boolean, locale: Locale): String {
    val style = if (short) TextStyle.SHORT_STANDALONE else TextStyle.FULL_STANDALONE
    return month.month.getDisplayName(style, locale).replaceFirstChar { it.titlecase(locale) }
}

// Paragrafın ilk cümlesinin türü. Hangi cümle şablonunun seçileceği kararını ekrandan ayırdık ki birim testiyle
// denenebilsin. FIRST: geçen ay verisi yok; SAME: toplamlar eşit; MORE / LESS: bu ay fazla / az harcandı.
enum class AnalysisSentenceKind { FIRST, SAME, MORE, LESS }

fun analysisSentenceKind(summary: MonthlySummary): AnalysisSentenceKind = when {
    summary.previousTotalInKurus <= 0L -> AnalysisSentenceKind.FIRST
    summary.totalDifferenceInKurus == 0L -> AnalysisSentenceKind.SAME
    summary.totalDifferenceInKurus > 0L -> AnalysisSentenceKind.MORE
    else -> AnalysisSentenceKind.LESS
}

// "K kategori arttı, M kategori azaldı." cümlesinin hangi hali yazılacak: ikisi de, sadece biri ya da hiç.
// Geçen ay verisi yoksa sayı cümlesi anlamsız (her kategori "yeni"), o zaman NONE.
enum class AnalysisCountsKind { NONE, UP_ONLY, DOWN_ONLY, BOTH }

fun analysisCountsKind(summary: MonthlySummary, parts: AnalysisSummaryParts): AnalysisCountsKind = when {
    summary.previousTotalInKurus <= 0L -> AnalysisCountsKind.NONE
    parts.increasedCount > 0 && parts.decreasedCount > 0 -> AnalysisCountsKind.BOTH
    parts.increasedCount > 0 -> AnalysisCountsKind.UP_ONLY
    parts.decreasedCount > 0 -> AnalysisCountsKind.DOWN_ONLY
    else -> AnalysisCountsKind.NONE
}

// Türkçede ek, sözcüğün son ünlüsüne göre değişir (Market'te, Yeme-İçme'de, Alışveriş'te ...). Bunu koddan
// hesaplamak yerine her kategori için ayrı bir cümle yazıyoruz; when'de else yok, yeni kategori eklenirse
// derleyici burayı da yazmamızı ister. @StringRes: dönen sayının bir metin kaynağı numarası olduğunu belirtir.
@StringRes
fun biggestIncreaseTextRes(category: Category): Int = when (category) {
    Category.GROCERY -> R.string.analysis_biggest_grocery
    Category.FOOD -> R.string.analysis_biggest_food
    Category.TRANSPORT -> R.string.analysis_biggest_transport
    Category.BILLS -> R.string.analysis_biggest_bills
    Category.SHOPPING -> R.string.analysis_biggest_shopping
    Category.HEALTH -> R.string.analysis_biggest_health
    Category.ENTERTAINMENT -> R.string.analysis_biggest_entertainment
    Category.RENT -> R.string.analysis_biggest_rent
    Category.LOAN -> R.string.analysis_biggest_loan
    Category.INSURANCE -> R.string.analysis_biggest_insurance
    Category.OTHER -> R.string.analysis_biggest_other
}
