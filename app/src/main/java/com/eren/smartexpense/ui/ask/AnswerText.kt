/*
 * AnswerText.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Hesaplanmış bir SpendingAnswer'ı ekranda gösterilecek cümleye çevirir:
 *     describePeriod   -> iki tarihten "hangi dönem" bilgisini çıkarır (bütün zamanlar / tam bir ay / aralık)
 *     periodText       -> dönemi cümle başı için yazıya çevirir ("Aralık 2026 ayında", "Şimdiye kadar", "2 Aralık 2026 – 9 Aralık 2026 arasında")
 *     answerText       -> cevabın türüne göre cümleyi kurar (toplam, karşılaştırma, en çok kategori, en pahalı harcama);
 *                         tutarlar KALIN yazılır, karşılaştırmadaki fark artışta kırmızı / azalışta yeşil olur
 *     barPeriodLabel   -> karşılaştırma çubuklarının etiketi (tam ay ise ay adı, değilse kısa aralık yazısı)
 *     emphasizeAmounts -> hazır cümlede verilen parçaları bulup kalın/renkli yapar (düz fonksiyon, birim testli)
 *
 * Ne işe yarar:
 *   AskScreen cevap balonuna ne yazacağını buradan alır. Cümlelerin kalıpları strings.xml'de durur
 *   (koda gömülmez); buradaki kod sadece boşlukları doldurur. Tutarlar Long kuruş olarak gelir ve
 *   maskedAmount ile yazıya çevrilir; böylece Ana sayfadaki göz ikonu cümlelerin içindeki tutarları da
 *   gizler ("•••• ₺"). describePeriod ve emphasizeAmounts düz fonksiyon olduğu için telefon olmadan
 *   birim testiyle denenir (DescribePeriodTest, EmphasizeAmountsTest).
 *
 * Kullandığı dosyalar:
 *   - data/ask/SpendingAnswer.kt  -> cevap türleri
 *   - data/ask/SpendingQuery.kt   -> cevabın içindeki filtreler (dönem, kategori, mağaza)
 *   - data/model/Category.kt      -> category.labelRes (kategori adı)
 *   - ui/components/AmountText.kt -> maskedAmount, LocalAmountsHidden (tutar gizleme)
 *   - ui/theme/Theme.kt           -> MaterialTheme.extraColors.up / down (fark rengi)
 *   - ui/util/Formatters.kt       -> formatDifference, formatMonthYear, formatFullDate
 *   - res/values/strings.xml      -> ask_answer_... ve ask_period_... kalıpları
 *
 * Bu dosyayı kullananlar:
 *   - ui/ask/AskScreen.kt -> cevap balonunun yazısı
 *   - test/.../ui/ask/DescribePeriodTest.kt   -> describePeriod'u dener
 *   - test/.../ui/ask/EmphasizeAmountsTest.kt -> emphasizeAmounts'u dener
 */
package com.eren.smartexpense.ui.ask

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.eren.smartexpense.R
import com.eren.smartexpense.data.ask.SpendingAnswer
import com.eren.smartexpense.data.ask.SpendingQuery
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.components.maskedAmount
import com.eren.smartexpense.ui.summary.analysisMonthName
import com.eren.smartexpense.ui.theme.extraColors
import com.eren.smartexpense.ui.util.appLocale
import com.eren.smartexpense.ui.util.formatDifference
import com.eren.smartexpense.ui.util.formatFullDate
import com.eren.smartexpense.ui.util.formatMonthYear
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

/** Sorunun hangi dönemi kapsadığı. sealed interface: üç tür var, "when" hepsini işlemek zorunda. */
sealed interface PeriodText {
    data object AllTime : PeriodText
    data class Month(val month: YearMonth) : PeriodText
    data class Range(val from: LocalDate?, val to: LocalDate?) : PeriodText
}

/**
 * İki uç da boşsa bütün zamanlar; from ayın 1'i, to da AYNI ayın son günüyse tam bir ay; diğer her durum aralık.
 * (Tek uçlu aralık da Range: "... tarihinden beri / ... tarihine kadar".)
 */
fun describePeriod(from: LocalDate?, to: LocalDate?): PeriodText {
    if (from == null && to == null) return PeriodText.AllTime
    if (from != null && to != null && from.dayOfMonth == 1) {
        val month = YearMonth.from(from)
        // atEndOfMonth(): o ayın son günü (şubat artık yılda 29 çıkar).
        if (month.atEndOfMonth() == to) return PeriodText.Month(month)
    }
    return PeriodText.Range(from, to)
}

// @Composable: stringResource kullandığı için sadece ekran çizimi sırasında çağrılabilir.
@Composable
private fun periodText(period: PeriodText): String = when (period) {
    PeriodText.AllTime -> stringResource(R.string.ask_period_all_time)
    is PeriodText.Month -> stringResource(R.string.ask_period_month, formatMonthYear(period.month))
    is PeriodText.Range -> when {
        // Smart cast: when'de from/to null değilse derleyici onları artık null olmayan tür sayar.
        period.from != null && period.to != null ->
            stringResource(R.string.ask_period_range, formatFullDate(period.from), formatFullDate(period.to))
        period.from != null -> stringResource(R.string.ask_period_since, formatFullDate(period.from))
        // Buraya iki uç da boş gelemez (o AllTime olurdu); to dolu kalır.
        else -> stringResource(R.string.ask_period_until, formatFullDate(period.to!!))
    }
}

// Karşılaştırılan dönemin kısa adı. Cümlenin ortasında "Karşılaştırılan dönem (...)" içinde durduğu için
// "... ayında" gibi eklerle değil, sade biçimde yazılır: "Kasım 2026", "tüm zamanlar", "2 Aralık 2026 – 9 Aralık 2026".
@Composable
private fun comparedPeriodText(period: PeriodText): String = when (period) {
    PeriodText.AllTime -> stringResource(R.string.ask_compare_period_all_time)
    is PeriodText.Month -> formatMonthYear(period.month)
    is PeriodText.Range -> when {
        period.from != null && period.to != null ->
            stringResource(R.string.ask_compare_period_range, formatFullDate(period.from), formatFullDate(period.to))
        period.from != null -> stringResource(R.string.ask_period_since, formatFullDate(period.from))
        else -> stringResource(R.string.ask_period_until, formatFullDate(period.to!!))
    }
}

// Çubuk etiketi (karşılaştırma cevabının altındaki iki çubuk): tam bir ay ise ay adı (Analiz ekranındaki gibi,
// "Kasım"), başka dönemde kısa aralık yazısı (comparedPeriodText: "2 Aralık 2026 – 9 Aralık 2026").
@Composable
fun barPeriodLabel(from: LocalDate?, to: LocalDate?): String {
    val period = describePeriod(from, to)
    return if (period is PeriodText.Month) {
        analysisMonthName(period.month, short = false, locale = appLocale())
    } else {
        comparedPeriodText(period)
    }
}

// Sorgunun asıl dönemi: from..to.
@Composable
private fun periodOf(query: SpendingQuery): String = periodText(describePeriod(query.from, query.to))

// "Neye harcadın" kısmı, filtreye göre dört biçimde: "toplam", "Market kategorisine", "Migros için",
// "Migros için Market kategorisine". Türkçede ek (için, -e) isme göre değiştiği için tek kalıba parantez
// koymak yerine her durum ayrı bir kalıptan gelir.
@Composable
private fun scopeOf(query: SpendingQuery): String {
    val category = query.category
    val store = query.store
    return when {
        store != null && category != null ->
            stringResource(R.string.ask_scope_store_category, store, stringResource(category.labelRes))
        store != null -> stringResource(R.string.ask_scope_store, store)
        category != null -> stringResource(R.string.ask_scope_category, stringResource(category.labelRes))
        else -> stringResource(R.string.ask_scope_total)
    }
}

// Fark yazısı (tutar kısmı): artışta "+", azalışta "−", farksızsa işaretsiz. Gizliyken tutar maskedAmount'tan
// gelir ("+•••• ₺"); gizli değilken eski formatDifference yazısı aynen kullanılır.
@Composable
private fun differenceAmountText(differenceInKurus: Long): String {
    if (!LocalAmountsHidden.current) return formatDifference(differenceInKurus)
    // abs: işareti kendimiz koyuyoruz, tutar hep pozitif gelsin. "−": gerçek eksi işareti (−).
    val sign = when {
        differenceInKurus > 0 -> "+"
        differenceInKurus < 0 -> "−"
        else -> ""
    }
    return sign + maskedAmount(abs(differenceInKurus))
}

// Fark yazısı: tutarın arkasına artışta ↑, azalışta ↓ eklenir (şablondan); farksızsa sade tutar.
@Composable
private fun differenceWithArrow(differenceInKurus: Long, amountText: String): String = when {
    differenceInKurus > 0 -> stringResource(R.string.ask_difference_up, amountText)
    differenceInKurus < 0 -> stringResource(R.string.ask_difference_down, amountText)
    else -> amountText
}

/**
 * Hazır cümlede, verilen parçaların (needle) her geçtiği yeri verilen stille boyar; gerisi düz kalır.
 * AnnotatedString: parçalarına ayrı stil (kalın, renk) verilebilen yazı. buildAnnotatedString: onu kuran blok.
 * Boş parça atlanır, cümlede bulunmayan parça sessizce yok sayılır. Cümlenin kendisi değişmez (sadece stil
 * eklenir), bu yüzden ekran okuyucu ve testler aynı metni görür.
 */
fun emphasizeAmounts(text: String, emphasized: List<Pair<String, SpanStyle>>): AnnotatedString =
    buildAnnotatedString {
        append(text)
        for ((needle, style) in emphasized) {
            if (needle.isEmpty()) continue
            var start = text.indexOf(needle)
            while (start >= 0) {
                addStyle(style, start, start + needle.length)
                start = text.indexOf(needle, start + needle.length)
            }
        }
    }

/** Cevap balonundaki cümle. Para hesabı answerQuery'de yapıldı; burada sadece yazıya dökülür ve tutarlar öne çıkarılır. */
@Composable
fun answerText(answer: SpendingAnswer): AnnotatedString {
    // SpanStyle: yazının bir parçasına verilen görünüm. Tutarlar kalın.
    val bold = SpanStyle(fontWeight = FontWeight.Bold)
    return when (answer) {
        is SpendingAnswer.Total -> {
            val amount = maskedAmount(answer.amountInKurus)
            emphasizeAmounts(
                stringResource(
                    R.string.ask_answer_total,
                    periodOf(answer.query),
                    scopeOf(answer.query),
                    amount,
                    pluralStringResource(R.plurals.ask_expense_count, answer.count, answer.count),
                ),
                listOf(amount to bold),
            )
        }

        is SpendingAnswer.Compare -> {
            val amount = maskedAmount(answer.amountInKurus)
            val compareAmount = maskedAmount(answer.compareAmountInKurus)
            val difference = differenceWithArrow(
                answer.differenceInKurus,
                differenceAmountText(answer.differenceInKurus),
            )
            // Harcama arttıysa kırmızı (up), azaldıysa yeşil (down); eşitse sadece kalın.
            val differenceStyle = when {
                answer.differenceInKurus > 0 -> bold.copy(color = MaterialTheme.extraColors.up)
                answer.differenceInKurus < 0 -> bold.copy(color = MaterialTheme.extraColors.down)
                else -> bold
            }
            emphasizeAmounts(
                stringResource(
                    R.string.ask_answer_compare,
                    periodOf(answer.query),
                    scopeOf(answer.query),
                    amount,
                    comparedPeriodText(describePeriod(answer.query.compareFrom, answer.query.compareTo)),
                    compareAmount,
                    difference,
                ),
                // Fark en sona yazılır: aynı tutar parçası farkın içinde de geçerse fark rengi kazanır.
                listOf(amount to bold, compareAmount to bold, difference to differenceStyle),
            )
        }

        is SpendingAnswer.TopCategory ->
            if (answer.category == null) {
                AnnotatedString(stringResource(R.string.ask_answer_none, periodOf(answer.query)))
            } else {
                val amount = maskedAmount(answer.amountInKurus)
                val text = if (answer.query.store != null) {
                    // Mağaza filtresi varsa cümlede de geçmeli; yoksa cevap sanki bütün harcamalar içinmiş gibi okunur.
                    stringResource(
                        R.string.ask_answer_top_category_store,
                        periodOf(answer.query),
                        answer.query.store,
                        stringResource(answer.category.labelRes),
                        amount,
                    )
                } else {
                    stringResource(
                        R.string.ask_answer_top_category,
                        periodOf(answer.query),
                        stringResource(answer.category.labelRes),
                        amount,
                    )
                }
                emphasizeAmounts(text, listOf(amount to bold))
            }

        is SpendingAnswer.TopExpense ->
            if (answer.expense == null) {
                AnnotatedString(stringResource(R.string.ask_answer_none, periodOf(answer.query)))
            } else {
                val amount = maskedAmount(answer.expense.amountInKurus)
                emphasizeAmounts(
                    stringResource(
                        R.string.ask_answer_top_expense,
                        periodOf(answer.query),
                        answer.expense.storeName,
                        amount,
                        formatFullDate(answer.expense.date),
                    ),
                    listOf(amount to bold),
                )
            }

        SpendingAnswer.Unsupported -> AnnotatedString(stringResource(R.string.ask_answer_unsupported))
    }
}
