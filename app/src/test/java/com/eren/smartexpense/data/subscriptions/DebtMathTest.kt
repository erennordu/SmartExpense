package com.eren.smartexpense.data.subscriptions

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class DebtMathTest {

    private fun row(
        kind: PaymentKind,
        amount: Long,
        remaining: Int?,
        day: Int = 15,
        last: String? = null,
    ) = Subscription(
        name = "x",
        amountInKurus = amount,
        category = Category.LOAN,
        dayOfMonth = day,
        lastChargedMonth = last,
        remainingInstallments = remaining,
        kind = kind,
    )

    private val rows = listOf(
        row(PaymentKind.LOAN, 325000, 9),
        row(PaymentKind.INSTALLMENT_PURCHASE, 200000, 9),
        row(PaymentKind.LOAN, 100000, 0),
        row(PaymentKind.SUBSCRIPTION, 14999, null),
        row(PaymentKind.CARD_STATEMENT, 0, null),
    )

    @Test
    fun monthlyFromTotal_roundsHalfUp() {
        assertEquals(33333L, monthlyFromTotal(100000, 3))
        assertEquals(50001L, monthlyFromTotal(100001, 2))
        assertEquals(200000L, monthlyFromTotal(2400000, 12))
    }

    @Test
    fun remainingDebt_sumsOnlyUnfinishedDebts() {
        assertEquals(4725000L, remainingDebtInKurus(rows))
    }

    @Test
    fun monthlyDebt_sumsOnlyUnfinishedDebts() {
        assertEquals(525000L, monthlyDebtInKurus(rows))
    }

    @Test
    fun lastInstallmentMonth_dayNotPassed() {
        val sub = row(PaymentKind.LOAN, 1000, 9, day = 15)
        assertEquals(YearMonth.of(2027, 8), lastInstallmentMonth(sub, LocalDate.of(2026, 12, 11)))
    }

    @Test
    fun lastInstallmentMonth_alreadyChargedThisMonth() {
        val sub = row(PaymentKind.LOAN, 1000, 9, day = 15, last = "2026-12")
        assertEquals(YearMonth.of(2027, 9), lastInstallmentMonth(sub, LocalDate.of(2026, 12, 11)))
    }

    @Test
    fun lastInstallmentMonth_nullWhenNoRemaining() {
        assertNull(lastInstallmentMonth(row(PaymentKind.LOAN, 1, 0), LocalDate.of(2026, 12, 11)))
        assertNull(lastInstallmentMonth(row(PaymentKind.SUBSCRIPTION, 1, null), LocalDate.of(2026, 12, 11)))
    }

    @Test
    fun validatePurchase_paidMustBeLessThanCount() {
        val errors = validatePurchase("TV", "1000,00", "12", "12", "15")
        assertTrue(DebtFieldError.PAID in errors)
    }

    @Test
    fun validatePurchase_valid() {
        assertTrue(validatePurchase("TV", "1000,00", "12", "0", "15").isEmpty())
    }

    // Taksitleri bitmiş bir alışverişi düzenlerken "ödenen = toplam" kabul edilmeli (yoksa adı bile değiştirilemez).
    @Test
    fun validatePurchase_finishedEdit_allowsAllPaid() {
        assertTrue(validatePurchase("TV", "1000,00", "12", "12", "15", allowAllPaid = true).isEmpty())
        assertTrue(DebtFieldError.PAID in validatePurchase("TV", "1000,00", "12", "12", "15"))
    }

    // Toplam, taksit sayısından küçükse (0,01 TL / 3) aylık taksit 0 kuruş olurdu: ₺0'lık harcamalar eklenmesin.
    @Test
    fun validatePurchase_monthlyWouldBeZero_isAmountError() {
        assertTrue(DebtFieldError.AMOUNT in validatePurchase("TV", "0,01", "3", "0", "15"))
    }

    @Test
    fun validateLoan_zeroAmount() {
        assertTrue(DebtFieldError.AMOUNT in validateLoan("Kredi", "0", "9", "15"))
    }

    @Test
    fun validateLoan_zeroRemainingOnlyWhenAllowed() {
        assertTrue(DebtFieldError.INSTALLMENTS in validateLoan("Kredi", "100", "0", "15"))
        assertTrue(validateLoan("Kredi", "100", "0", "15", allowZeroRemaining = true).isEmpty())
    }

    @Test
    fun validateCard_day32() {
        assertTrue(DebtFieldError.DAY in validateCard("Kart", "32"))
    }

    @Test
    fun validateCard_blankName() {
        assertTrue(DebtFieldError.NAME in validateCard(" ", "10"))
    }
}
