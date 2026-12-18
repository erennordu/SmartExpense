/*
 * NoticeRules.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Maaş, bütçe ve ay sonu bildirimlerinin kuralları (saf fonksiyonlar):
 *     incomeQuestionsToNotify -> bugün bildirimle sorulacak gelirler ("Maaşın yattı mı?")
 *     budgetAlerts            -> sınırına yaklaşan ya da sınırı aşan kategoriler ve toplam bütçe
 *     newBudgetAlerts         -> bunlardan daha önce haber verilmemiş olanlar
 *     monthSummaryToNotify    -> biten ayın özeti (ayda bir kez)
 *
 * Ne işe yarar:
 *   "Bildirim gitsin mi?" kararı Android'den bağımsız durur; NoticeRulesTest ile emülatörsüz denenir.
 *
 * Kullandığı dosyalar:
 *   - data/income/IncomeMath.kt   -> pendingIncomes (ana sayfa kartıyla AYNI kural)
 *   - ui/budget/BudgetUiState.kt  -> categoryLimits, spendingByCategory (Bütçe sayfasıyla AYNI kural)
 *
 * Bu dosyayı kullanan:
 *   - notifications/SubscriptionReminderWorker.kt -> günde bir kez sorar
 */
package com.eren.smartexpense.notifications

import com.eren.smartexpense.data.income.PendingIncome
import com.eren.smartexpense.data.income.pendingIncomes
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.model.RecurringIncome
import com.eren.smartexpense.ui.budget.LimitStatus
import com.eren.smartexpense.ui.budget.categoryLimits
import com.eren.smartexpense.ui.budget.limitStatus
import com.eren.smartexpense.ui.budget.spendingByCategory
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

// Ödemelerle aynı sıklık: gelir günü ve sonraki 7 gün her gün, sonra 7 günde bir.
// "Henüz değil" denen gelir pendingIncomes'ta yarına kadar zaten yoktur.
fun incomeQuestionsToNotify(recurring: List<RecurringIncome>, today: LocalDate): List<PendingIncome> =
    pendingIncomes(recurring, today).filter {
        val days = ChronoUnit.DAYS.between(it.payday, today)
        days <= 7 || days % 7 == 0L
    }

// category null = toplam aylık bütçe.
data class BudgetAlert(
    val category: Category?,
    val limitInKurus: Long,
    val spentInKurus: Long,
    val status: LimitStatus,
) {
    // Aşağı yuvarlanır: %99,6 iken "%100 doldu" denmesin.
    val percent: Int get() = (spentInKurus * 100 / limitInKurus).toInt()

    // Telefonda saklanan anahtar ve değer: "2026-12|150000|NEAR" = bu ay, bu sınır için yaklaştın dendi.
    val key: String get() = category?.name ?: "TOTAL"
    fun mark(month: YearMonth): String = "$month|$limitInKurus|${status.name}"
}

// Toplam bütçe başta, sonra en sıkışık kategoriden başlayarak.
fun budgetAlerts(
    expenses: List<Expense>,
    budgetInKurus: Long?,
    limits: Map<Category, Long>,
    month: YearMonth,
): List<BudgetAlert> {
    val spending = spendingByCategory(expenses, month)
    val spent = spending.values.sum()
    val total = budgetInKurus?.takeIf { it > 0L }?.let { BudgetAlert(null, it, spent, limitStatus(spent, it)) }
    val categories = categoryLimits(limits, spending).map { BudgetAlert(it.category, it.limitInKurus, it.spentInKurus, it.status) }
    return (listOfNotNull(total) + categories).filter { it.status != LimitStatus.OK }
}

// marks: daha önce verilen haberler. Aynı ay ve aynı sınır için "yaklaştın" ve "aştın" birer kez denir.
// "Aştın" dendikten sonra harcama silinip %90'a inerse "yaklaştın" diye geri dönülmez. Sınır değişirse baştan başlar.
fun newBudgetAlerts(alerts: List<BudgetAlert>, marks: Map<String, String>, month: YearMonth): List<BudgetAlert> =
    alerts.filter { alert ->
        val told = marks[alert.key]
        told != alert.mark(month) && told != alert.copy(status = LimitStatus.OVER).mark(month)
    }

data class MonthSummary(
    val month: YearMonth,
    val totalInKurus: Long,
    val differenceInKurus: Long?,   // bir önceki aya göre; eksi = az harcandı; null = önceki ay kayıt yok
    val topCategory: Category,
)

// Ayın son günü henüz harcama girilebilir; bu yüzden özet yeni ayın ilk 7 gününde (telefon kapalıysa birkaç gün geç) gider.
// lastSentMonth: özeti en son gönderilen ay ("2026-11"). Harcaması olmayan ayın özeti yoktur.
fun monthSummaryToNotify(expenses: List<Expense>, today: LocalDate, lastSentMonth: String?): MonthSummary? {
    val month = YearMonth.from(today).minusMonths(1)
    if (today.dayOfMonth > 7 || lastSentMonth == month.toString()) return null
    val spending = spendingByCategory(expenses, month)
    val top = spending.maxByOrNull { it.value } ?: return null
    val total = spending.values.sum()
    val before = spendingByCategory(expenses, month.minusMonths(1)).values.sum()
    return MonthSummary(month, total, if (before > 0L) total - before else null, top.key)
}
