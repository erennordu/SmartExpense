/*
 * HomeRules.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfanın "göster / gösterme" kararlarını saf (düz) fonksiyonlarda toplar:
 *     isBudgetUrgent       -> bütçe aşıldı mı (Bütçe kutusunun adının yanındaki sarı nokta)
 *     hasUrgentPayment     -> bugün ya da yarın ödenecek borç/abonelik var mı (Borçlarım / Abonelikler noktası)
 *     shouldShowEndOfMonth -> "Ay sonu ~₺X" yalnız Kalan'dan farklıysa gösterilir
 *     shouldShowTopChanges -> "En çok değişenler" yalnız geçen ay harcama varsa gösterilir
 *     HOME_ROW_ANIMATION_MS -> açılıp kapanma animasyonlarının süresi (200 ms)
 *
 * Ne işe yarar:
 *   Kararlar ekranda değil burada olduğu için telefon açmadan birim testiyle denenir (HomeRulesTest).
 *
 * Kullandığı dosyalar:
 *   - ui/home/HomeUiState.kt -> budgetProgress
 *   - data/subscriptions/UpcomingPayments.kt -> upcomingPayments (daysLeft)
 *
 * Bu dosyayı kullanan:
 *   - HomeBudgetCard.kt, HomeDebtsCard.kt, HomeSubscriptionsCard.kt, HomeIncomeCard.kt, HomeScreen.kt
 */
package com.eren.smartexpense.ui.home

import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.subscriptions.upcomingPayments
import com.eren.smartexpense.ui.summary.CategoryTotal
import java.time.LocalDate

const val HOME_ROW_ANIMATION_MS = 200

// Bütçe yoksa (null) aciliyet de yok; aşılmışsa acil.
fun isBudgetUrgent(spentInKurus: Long, budgetInKurus: Long?): Boolean =
    budgetProgress(spentInKurus, budgetInKurus)?.isOver == true

// upcomingPayments biten taksitleri zaten ayıklar; daysLeft 0 = bugün, 1 = yarın.
fun hasUrgentPayment(items: List<Subscription>, today: LocalDate): Boolean =
    upcomingPayments(items, today).any { it.daysLeft <= 1 }

// Tahmin Kalan ile aynıysa aynı sayıyı iki kez yazmayız.
fun shouldShowEndOfMonth(leftInKurus: Long, estimateInKurus: Long): Boolean = leftInKurus != estimateInKurus

// Karşılaştıracak geçen ay yoksa yüzdeler anlamsız olur.
fun shouldShowTopChanges(topChanges: List<CategoryTotal>, previousTotalInKurus: Long): Boolean =
    topChanges.isNotEmpty() && previousTotalInKurus > 0L
