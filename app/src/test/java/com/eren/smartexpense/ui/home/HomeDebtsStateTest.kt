/*
 * HomeDebtsStateTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfa paketinin (buildHomeUiState) abonelikleri ve borçları ayırdığını dener:
 *     - subscriptions yalnız kind == SUBSCRIPTION, debts yalnız kind.isDebt satırlarını alır
 *     - Abonelikler sayfasının listesi (buildSubscriptionsUiState) borçları göstermez
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/home/HomeUiState.kt -> buildHomeUiState
 *   - main/.../ui/subscriptions/SubscriptionsViewModel.kt -> buildSubscriptionsUiState
 *
 * Bu dosyayı kullananlar: Uygulama kullanmıyor; ./gradlew test çalıştırır.
 */
package com.eren.smartexpense.ui.home

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.settings.AppSettings
import com.eren.smartexpense.ui.subscriptions.buildSubscriptionsUiState
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class HomeDebtsStateTest {

    private fun row(id: Long, kind: PaymentKind, amount: Long = 10000L) = Subscription(
        id = id, name = "r$id", amountInKurus = amount, category = Category.BILLS, dayOfMonth = 15, kind = kind,
        remainingInstallments = if (kind == PaymentKind.SUBSCRIPTION || kind == PaymentKind.CARD_STATEMENT) null else 3,
    )

    private val rows = listOf(
        row(1, PaymentKind.SUBSCRIPTION),
        row(2, PaymentKind.INSTALLMENT_PURCHASE),
        row(3, PaymentKind.LOAN),
        row(4, PaymentKind.CARD_STATEMENT, amount = 0),
    )

    @Test
    fun buildHomeUiState_splitsSubscriptionsAndDebts() {
        val state = buildHomeUiState(emptyList(), AppSettings(), LocalDate.of(2026, 12, 11), rows)
        assertEquals(listOf(1L), state.subscriptions.map { it.id })
        assertEquals(listOf(2L, 3L, 4L), state.debts.map { it.id })
    }

    @Test
    fun subscriptionsList_excludesDebts() {
        val state = buildSubscriptionsUiState(rows)
        assertEquals(listOf(1L), state.subscriptions.map { it.id })
        assertEquals(10000L, state.monthlyTotalInKurus)
    }
}
