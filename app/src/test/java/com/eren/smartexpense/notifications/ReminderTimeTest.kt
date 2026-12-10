/*
 * ReminderTimeTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   minutesUntilNextReminder'ı dener: seçilen saate kaç dakika var? Saat bugün henüz gelmediyse bugüne, geçtiyse
 *   (ya da tam şu an ise) yarına göre hesaplanır.
 * Ne işe yarar:
 *   Hatırlatma işi WorkManager'a "şu kadar dakika sonra başla" diye verilir; bu hesap yanlışsa bildirim yanlış saatte gelir.
 * Kullandığı dosyalar:
 *   - notifications/SubscriptionReminderWorker.kt (minutesUntilNextReminder)
 * Bu dosyayı kullananlar:
 *   - Sadece ./gradlew test
 */
package com.eren.smartexpense.notifications

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class ReminderTimeTest {

    private fun at(hour: Int, minute: Int) = LocalDateTime.of(2026, 12, 12, hour, minute)

    @Test
    fun minutesUntil_laterToday() {
        assertEquals(60L, minutesUntilNextReminder(at(9, 0), 10, 0))
    }

    @Test
    fun minutesUntil_alreadyPassed() {
        // 10:30 -> ertesi gün 08:15: 21 saat 45 dakika = 1305
        assertEquals(1305L, minutesUntilNextReminder(at(10, 30), 8, 15))
    }

    @Test
    fun minutesUntil_exactlyNow() {
        // Tam şu an ise "geçti" sayılır, yarına kurulur: 24 saat = 1440
        assertEquals(1440L, minutesUntilNextReminder(at(10, 0), 10, 0))
    }
}
