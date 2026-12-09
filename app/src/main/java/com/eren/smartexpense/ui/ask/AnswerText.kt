/*
 * AnswerText.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Hesaplanmış bir SpendingAnswer'ı ekranda gösterilecek Türkçe cümleye çevirir:
 *     describePeriod -> iki tarihten "hangi dönem" bilgisini çıkarır (bütün zamanlar / tam bir ay / aralık)
 *     periodText     -> dönemi cümle başı için yazıya çevirir ("Aralık 2026 ayında", "Şimdiye kadar", "2 Aralık 2026 – 9 Aralık 2026 arasında")
 *     answerText     -> cevabın türüne göre cümleyi kurar (toplam, karşılaştırma, en çok kategori, en pahalı harcama)
 *
 * Ne işe yarar:
 *   AskScreen cevap balonuna ne yazacağını buradan alır. Cümlelerin kalıpları strings.xml'de durur
 *   (koda gömülmez); buradaki kod sadece boşlukları doldurur. Tutarlar Long kuruş olarak gelir ve
 *   formatAmount / formatDifference ile yazıya çevrilir. describePeriod düz bir fonksiyon olduğu için
 *   telefon olmadan birim testiyle denenir (DescribePeriodTest).
 *
 * Kullandığı dosyalar:
 *   - data/ask/SpendingAnswer.kt -> cevap türleri
 *   - data/ask/SpendingQuery.kt  -> cevabın içindeki filtreler (dönem, kategori, mağaza)
 *   - data/model/Category.kt     -> category.labelRes (kategori adı)
 *   - ui/util/Formatters.kt      -> formatAmount, formatDifference, formatMonthYear, formatFullDate
 *   - res/values/strings.xml     -> ask_answer_... ve ask_period_... kalıpları
 *
 * Bu dosyayı kullananlar:
 *   - ui/ask/AskScreen.kt -> cevap balonunun yazısı
 *   - test/.../ui/ask/DescribePeriodTest.kt -> describePeriod'u dener
 */
package com.eren.smartexpense.ui.ask

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.eren.smartexpense.R
import com.eren.smartexpense.data.ask.SpendingAnswer
import com.eren.smartexpense.data.ask.SpendingQuery
import com.eren.smartexpense.ui.util.formatAmount
import com.eren.smartexpense.ui.util.formatDifference
import com.eren.smartexpense.ui.util.formatFullDate
import com.eren.smartexpense.ui.util.formatMonthYear
import java.time.LocalDate
import java.time.YearMonth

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

// Fark yazısı: artışta ↑, azalışta ↓, farksızsa işaretsiz.
@Composable
private fun differenceWithArrow(differenceInKurus: Long): String {
    val text = formatDifference(differenceInKurus)
    return when {
        differenceInKurus > 0 -> stringResource(R.string.ask_difference_up, text)
        differenceInKurus < 0 -> stringResource(R.string.ask_difference_down, text)
        else -> text
    }
}

/** Cevap balonundaki cümle. Para hesabı answerQuery'de yapıldı; burada sadece yazıya dökülür. */
@Composable
fun answerText(answer: SpendingAnswer): String = when (answer) {
    is SpendingAnswer.Total -> stringResource(
        R.string.ask_answer_total,
        periodOf(answer.query),
        scopeOf(answer.query),
        formatAmount(answer.amountInKurus),
        pluralStringResource(R.plurals.ask_expense_count, answer.count, answer.count),
    )

    is SpendingAnswer.Compare -> stringResource(
        R.string.ask_answer_compare,
        periodOf(answer.query),
        scopeOf(answer.query),
        formatAmount(answer.amountInKurus),
        comparedPeriodText(describePeriod(answer.query.compareFrom, answer.query.compareTo)),
        formatAmount(answer.compareAmountInKurus),
        differenceWithArrow(answer.differenceInKurus),
    )

    is SpendingAnswer.TopCategory ->
        if (answer.category == null) {
            stringResource(R.string.ask_answer_none, periodOf(answer.query))
        } else if (answer.query.store != null) {
            // Mağaza filtresi varsa cümlede de geçmeli; yoksa cevap sanki bütün harcamalar içinmiş gibi okunur.
            stringResource(
                R.string.ask_answer_top_category_store,
                periodOf(answer.query),
                answer.query.store,
                stringResource(answer.category.labelRes),
                formatAmount(answer.amountInKurus),
            )
        } else {
            stringResource(
                R.string.ask_answer_top_category,
                periodOf(answer.query),
                stringResource(answer.category.labelRes),
                formatAmount(answer.amountInKurus),
            )
        }

    is SpendingAnswer.TopExpense ->
        if (answer.expense == null) {
            stringResource(R.string.ask_answer_none, periodOf(answer.query))
        } else {
            stringResource(
                R.string.ask_answer_top_expense,
                periodOf(answer.query),
                answer.expense.storeName,
                formatAmount(answer.expense.amountInKurus),
                formatFullDate(answer.expense.date),
            )
        }

    SpendingAnswer.Unsupported -> stringResource(R.string.ask_answer_unsupported)
}
