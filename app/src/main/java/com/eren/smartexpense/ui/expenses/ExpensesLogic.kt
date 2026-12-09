/*
 * ExpensesLogic.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Harcamalar ekranının SAF (ekransız) mantığı:
 *     groupByDay(...)      -> harcamaları güne göre gruplar (BUGÜN / DÜN / diğer günler), yeniden eskiye
 *     filterExpenses(...)  -> kategoriye ve arama yazısına (mağaza ya da not) göre süzer
 *   DayGroup ve DayLabel bu işlerin sonuç paketleridir.
 *
 * Ne işe yarar:
 *   Ekran çizmeyen fonksiyonlar bilgisayarda hızlıca birim testiyle denenebilir (ExpensesLogicTest).
 *   Ekran sadece sonucu çizer; "hangi harcama hangi günün altına girer" kararı burada verilir.
 *   Arama Türkçe harflere duyarlıdır: "MIGROS", "Migros" ve "MİGROS" aynı sonucu verir.
 *
 * Kullandığı dosyalar:
 *   - data/model/Expense.kt ve Category.kt -> gruplanan ve süzülen veriler
 *
 * Bu dosyayı kullananlar:
 *   - ui/expenses/ExpensesScreen.kt -> listeyi süzer, gruplar ve gün başlıklarını yazar
 *   - test/.../ui/expenses/ExpensesLogicTest.kt -> birim testleri
 */
package com.eren.smartexpense.ui.expenses

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import java.time.LocalDate
import java.util.Locale

// Günün başlığının türü: BUGÜN, DÜN ya da sıradan bir tarih. enum class: sabit seçenekler kümesi.
// Başlığın yazısı burada değil ekranda üretilir (yazılar strings dosyasında, dile göre değişir).
enum class DayLabel { TODAY, YESTERDAY, OTHER }

// data class: sadece veri taşıyan paket. Bir günün tarihi, başlık türü ve o günün harcamaları.
data class DayGroup(val date: LocalDate, val label: DayLabel, val items: List<Expense>)

// Harcamaları güne göre gruplar; en yeni gün en üstte. Günün içindeki sıra, gelen listedeki sırayla kalır.
// today parametre olarak verilir (LocalDate.now() burada çağrılmaz): test "bugün"ü kendisi belirleyebilsin.
fun groupByDay(expenses: List<Expense>, today: LocalDate): List<DayGroup> =
    expenses
        // groupBy: aynı tarihe sahip harcamaları bir araya toplar -> Map<LocalDate, List<Expense>>.
        .groupBy { it.date }
        // toSortedMap(reverseOrder()): tarihleri büyükten küçüğe (yeniden eskiye) sıralar.
        .toSortedMap(reverseOrder())
        .map { (date, items) ->
            val label = when (date) {
                today -> DayLabel.TODAY
                today.minusDays(1) -> DayLabel.YESTERDAY
                else -> DayLabel.OTHER
            }
            DayGroup(date, label, items)
        }

// Türkçe için küçük harf: normal lowercase "I" harfini "i" yapar, oysa Türkçede "I" -> "ı" olur.
private val turkishLocale: Locale = Locale.forLanguageTag("tr-TR")

// Aramada büyük/küçük harf ve ı/i farkını yok sayar: önce Türkçe kurallarla küçültür, sonra ı'yı i yapar.
// Böylece "MIGROS" (I), "MİGROS" (İ) ve "migros" hepsi "migros" olur.
private fun normalizeForSearch(text: String): String =
    text.lowercase(turkishLocale).replace('ı', 'i')

// category null ise kategoriye bakılmaz. query boşsa (boşluklar sayılmaz) arama yapılmaz.
// Arama yazısı mağaza adında YA DA notta geçiyorsa harcama kalır.
fun filterExpenses(expenses: List<Expense>, category: Category?, query: String): List<Expense> {
    val normalizedQuery = normalizeForSearch(query.trim())
    return expenses.filter { expense ->
        val categoryMatches = category == null || expense.category == category
        val queryMatches = normalizedQuery.isEmpty() ||
            normalizeForSearch(expense.storeName).contains(normalizedQuery) ||
            // note String? olabilir: ?.let null ise null döner; == true ile "null ise false" yaparız.
            (expense.note?.let { normalizeForSearch(it).contains(normalizedQuery) } == true)
        categoryMatches && queryMatches
    }
}
