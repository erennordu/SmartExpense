/*
 * DescribePeriodTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   describePeriod'un tarih aralığını doğru türe çevirdiğini telefon olmadan dener:
 *     - iki uç da boşsa AllTime, bir ayın 1'i ile son günü ise Month (artık yıl şubatı dahil),
 *       diğer her durumda Range.
 *
 * Ne işe yarar:
 *   Cevap cümlesindeki "Aralık 2026 ayında" ile "2 Aralık – 9 Aralık arasında" ayrımı bu kurala bağlı.
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/ask/AnswerText.kt -> describePeriod ve PeriodText
 *
 * Bu dosyayı kullananlar:
 *   - Uygulama kullanmıyor; ./gradlew test ile çalışır.
 */
package com.eren.smartexpense.ui.ask

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class DescribePeriodTest {

    @Test
    fun `both null is all time`() {
        assertEquals(PeriodText.AllTime, describePeriod(null, null))
    }

    @Test
    fun `whole month is Month`() {
        assertEquals(
            PeriodText.Month(YearMonth.of(2026, 12)),
            describePeriod(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)),
        )
    }

    @Test
    fun `leap year february is Month`() {
        assertEquals(
            PeriodText.Month(YearMonth.of(2028, 2)),
            describePeriod(LocalDate.of(2028, 2, 1), LocalDate.of(2028, 2, 29)),
        )
    }

    @Test
    fun `partial month is Range`() {
        val from = LocalDate.of(2026, 12, 1)
        val to = LocalDate.of(2026, 12, 9)
        assertEquals(PeriodText.Range(from, to), describePeriod(from, to))
    }

    @Test
    fun `only to set is Range`() {
        val to = LocalDate.of(2026, 12, 9)
        assertEquals(PeriodText.Range(null, to), describePeriod(null, to))
    }
}
