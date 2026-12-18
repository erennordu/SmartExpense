/*
 * HomeUiState.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfanın ihtiyaç duyduğu her şeyi tek pakette (HomeUiState) toplar ve bu paketi harcama listesi ile
 *   ayarlardan hazırlayan düz fonksiyonları içerir:
 *     HomeUiState       -> ekrana giden paket: ay, toplam, geçen ayın toplamı, en çok değişenler, son 3 harcama,
 *                          bütçe, tutarlar gizli mi, bekleyen fiş var mı
 *     BudgetProgress    -> bütçe çubuğunun sayıları: yüzde, kalan, aşım, çubuk oranı
 *     budgetProgress    -> harcanan ve bütçeden BudgetProgress hesaplar (bütçe yoksa null)
 *     buildHomeUiState  -> harcama listesi + ayarlar + bugün -> HomeUiState
 *
 * Ne işe yarar:
 *   ViewModel ile ekran arasındaki "tepsi". Hesaplar (bu ayın toplamı, bütçenin yüzde kaçı...) ekranda değil
 *   burada, düz fonksiyonlarda yapılır; böylece telefon açmadan birim testiyle denenebilir
 *   (BudgetProgressTest) ve HomeScreen sadece hazır sayıyı çizer.
 *
 * Kullandığı dosyalar:
 *   - data/model/Expense.kt         -> listedeki her eleman bir Expense
 *   - data/settings/SettingsRepository.kt -> AppSettings (bütçe, gizli tutar, bekleyen fiş)
 *   - ui/summary/MonthlySummary.kt  -> buildMonthlySummary ve topChanges (aylık toplam, "en çok değişen")
 *
 * Bu dosyayı kullananlar:
 *   - ui/home/HomeViewModel.kt -> Room ve ayarlardan gelen her yeni değerde buildHomeUiState çağırır
 *   - ui/home/HomeRoute.kt     -> uiState'i dinler, HomeScreen'e verir
 *   - ui/home/HomeScreen.kt    -> paketi çizer; BudgetProgress ile bütçe çubuğunu çizer
 *   - test/.../ui/home/BudgetProgressTest.kt -> budgetProgress ve buildHomeUiState'i dener
 *   - androidTest/.../ui/home/HomeScreenTest.kt -> testlerde elle paket oluşturur
 */
package com.eren.smartexpense.ui.home

import com.eren.smartexpense.data.income.endOfMonthEstimate
import com.eren.smartexpense.data.income.incomeInMonth
import com.eren.smartexpense.data.income.PendingIncome
import com.eren.smartexpense.data.income.monthlyIncomeForBudget
import com.eren.smartexpense.data.income.pendingIncomes
import com.eren.smartexpense.data.income.upcomingPaymentsInKurus
import com.eren.smartexpense.data.income.upcomingRecurringInKurus
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.model.Income
import com.eren.smartexpense.data.model.RecurringIncome
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.settings.AppSettings
import com.eren.smartexpense.data.subscriptions.PendingPayment
import com.eren.smartexpense.data.subscriptions.pendingPayments
import com.eren.smartexpense.ui.budget.CategoryLimit
import com.eren.smartexpense.ui.budget.categoryLimits
import com.eren.smartexpense.ui.budget.limitToWarn
import com.eren.smartexpense.ui.budget.spendingByCategory
import com.eren.smartexpense.ui.summary.CategoryTotal
import com.eren.smartexpense.ui.summary.buildMonthlySummary
import com.eren.smartexpense.ui.summary.topChanges
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

// data class: sadece veri taşıyan sınıf. Kotlin eşitlik (==), toString ve copy gibi fonksiyonları
// kendisi yazar. Her alanın varsayılan değeri olduğu için HomeUiState() "yükleniyor" paketini verir.
data class HomeUiState(
    // Veritabanından ilk liste henüz gelmediyse true. Boş liste iki anlama gelebilir: "hiç harcama yok" ya da
    // "daha yükleniyor". Bu alan ikisini ayırır; ekran boş durumu sadece yükleme bitince gösterir.
    val isLoading: Boolean = true,
    val today: LocalDate = LocalDate.now(),          // "Bugün" / "Dün" yazmak için
    val month: YearMonth = YearMonth.now(),          // ekranda gösterilen ay (şimdilik hep içinde bulunulan ay)
    val totalInKurus: Long = 0,                      // bu ayın toplamı
    val previousTotalInKurus: Long = 0,              // geçen ayın toplamı
    val hasExpensesThisMonth: Boolean = false,       // false ise "Bu ay henüz harcama yok" boş durumu çizilir
    val topChanges: List<CategoryTotal> = emptyList(), // geçen aya göre en çok değişen en fazla 3 kategori
    val recentExpenses: List<Expense> = emptyList(), // "Son harcamalar": bugüne kadarki en yeni en fazla 3 harcama
    val budgetInKurus: Long? = null,                 // aylık bütçe; null = belirlenmemiş
    val amountsHidden: Boolean = false,              // göz düğmesinin durumu (tutarları gizleme MainActivity'de uygulanır)
    val hasPendingReceipt: Boolean = false,          // "Okunmayı bekleyen fiş" kartı gösterilsin mi
    val subscriptions: List<Subscription> = emptyList(), // "Abonelikler" kartı: yalnız kind == SUBSCRIPTION (biten de gelir; kart ayıklar)
    val debts: List<Subscription> = emptyList(),         // "Borçlarım" kartı: yalnız kind.isDebt (taksit, kredi, kart ekstresi)
    // --- "Gelir – Gider" kartı ---
    val incomeInKurus: Long = 0,                     // Gelen: bu ay eklenmiş gelirlerin toplamı
    val leftInKurus: Long = 0,                       // Kalan = Gelen − Giden (eksi olabilir)
    val endOfMonthEstimateInKurus: Long = 0,         // Ay sonu tahmini (eksi olabilir)
    val hasAnyIncome: Boolean = false,               // hiç gelir/düzenli gelir yoksa kart "Gelir ekle" der
    val monthlyIncomeInKurus: Long? = null,          // bütçe penceresindeki gelir ipucu; null = gelir yok (IncomeMath.kt)
    val pendingIncomes: List<PendingIncome> = emptyList(), // "Maaşın yattı mı?" kartında sorulacak gelirler (en üstte)
    val pendingPayments: List<PendingPayment> = emptyList(), // "Kira ödendi mi?" kartında sorulacak ödemeler
    val topRowExpanded: Boolean = true,              // üst satır (Gelir–Gider + Bütçe) açık mı (ayarlardan)
    val bottomRowExpanded: Boolean = true,           // alt satır (Borçlarım + Abonelikler) açık mı (ayarlardan)
    val limitWarning: CategoryLimit? = null,         // Bütçe kutusundaki uyarı: en sıkışık kategori; null = uyarı yok
)

// Bütçe çubuğunun sayıları.
//   percentUsed  : bütçenin yüzde kaçı harcandı (aşıldıysa 100'ü geçebilir: 111)
//   leftInKurus  : kalan tutar, hiçbir zaman eksi olmaz (aşıldıysa 0)
//   overInKurus  : aşılan tutar (aşılmadıysa 0)
//   fraction     : çubuğun doluluk oranı 0f..1f (aşıldıysa tam dolu: 1f)
data class BudgetProgress(
    val percentUsed: Int,
    val leftInKurus: Long,
    val overInKurus: Long,
    val fraction: Float,
) {
    // Bütçe aşıldı mı? Hesaplanan bir özellik: ayrı saklanmaz, böylece alanlarla çelişemez.
    val isOver: Boolean get() = overInKurus > 0L
}

// BudgetProgress? (soru işaretli): sonuç null olabilir. Bütçe yoksa (null) ya da 0 ise yüzde hesaplanamaz
// (sıfıra bölme olurdu); ekran bu durumda çubuk yerine "Bütçe belirle" düğmesini gösterir.
fun budgetProgress(spentInKurus: Long, budgetInKurus: Long?): BudgetProgress? {
    // "budgetInKurus == null || budgetInKurus <= 0": erken çıkış. Bundan sonra Kotlin bütçeyi null olmayan sayar.
    if (budgetInKurus == null || budgetInKurus <= 0L) return null
    val over = (spentInKurus - budgetInKurus).coerceAtLeast(0L)
    val left = (budgetInKurus - spentInKurus).coerceAtLeast(0L)
    // 100.0 ile çarpınca hesap Double'a geçer; roundToInt en yakın tam sayıya yuvarlar (85.0 -> 85).
    val percent = (spentInKurus * 100.0 / budgetInKurus).roundToInt()
    // coerceIn(0f, 1f): değeri bu aralığa sıkıştırır; aşım olsa da çubuk taşmaz.
    val fraction = (spentInKurus.toFloat() / budgetInKurus.toFloat()).coerceIn(0f, 1f)
    return BudgetProgress(percent, left, over, fraction)
}

// Harcama listesi + ayarlar + bugünün tarihi -> ekrana giden paket. Bugünü dışarıdan almamızın sebebi testler:
// "bugün" sabit verilince sonuç hep aynı çıkar.
fun buildHomeUiState(
    expenses: List<Expense>,
    settings: AppSettings,
    today: LocalDate,
    subscriptions: List<Subscription> = emptyList(),
    incomes: List<Income> = emptyList(),
    recurringIncomes: List<RecurringIncome> = emptyList(),
): HomeUiState {
    val month = YearMonth.from(today)
    val summary = buildMonthlySummary(expenses, month)
    // Gelir – Gider: Gelen bu ayın gelirleri, Giden bu ayın harcama toplamı. Tahmin = Kalan + henüz eklenmemiş
    // düzenli gelirler − bu ay henüz düşmemiş abonelik/taksit/kredi (IncomeMath.kt).
    val income = incomeInMonth(incomes, month)
    val left = income - summary.totalInKurus
    return HomeUiState(
        isLoading = false,
        today = today,
        month = month,
        totalInKurus = summary.totalInKurus,
        previousTotalInKurus = summary.previousTotalInKurus,
        // any: listede şartı sağlayan en az bir eleman var mı?
        hasExpensesThisMonth = expenses.any { YearMonth.from(it.date) == month },
        topChanges = topChanges(summary, 3),
        // filter: bugünden sonraki (gelecek tarihli) harcamalar "son" sayılmaz. sortedWith + compareByDescending:
        // önce tarihe, aynı günse id'ye göre yeniden eskiye (sonradan eklenen daha "son" sayılır). take(3): ilk 3.
        recentExpenses = expenses
            .filter { !it.date.isAfter(today) }
            .sortedWith(compareByDescending<Expense> { it.date }.thenByDescending { it.id })
            .take(3),
        budgetInKurus = settings.monthlyBudgetInKurus,
        amountsHidden = settings.amountsHidden,
        hasPendingReceipt = settings.pendingReceiptUri != null,
        // Aynı tablodaki satırları türüne göre ikiye ayırırız: abonelikler bir kartta, borçlar öbüründe.
        subscriptions = subscriptions.filter { it.kind == PaymentKind.SUBSCRIPTION },
        debts = subscriptions.filter { it.kind.isDebt },
        incomeInKurus = income,
        leftInKurus = left,
        endOfMonthEstimateInKurus = endOfMonthEstimate(
            leftInKurus = left,
            upcomingIncome = upcomingRecurringInKurus(recurringIncomes, today),
            upcomingPayments = upcomingPaymentsInKurus(subscriptions, today),
        ),
        hasAnyIncome = incomes.isNotEmpty() || recurringIncomes.isNotEmpty(),
        monthlyIncomeInKurus = monthlyIncomeForBudget(recurringIncomes, incomes, month),
        pendingIncomes = pendingIncomes(recurringIncomes, today),
        pendingPayments = pendingPayments(subscriptions, today),
        topRowExpanded = settings.homeTopRowExpanded,
        bottomRowExpanded = settings.homeBottomRowExpanded,
        limitWarning = limitToWarn(categoryLimits(settings.categoryLimits, spendingByCategory(expenses, month))),
    )
}
