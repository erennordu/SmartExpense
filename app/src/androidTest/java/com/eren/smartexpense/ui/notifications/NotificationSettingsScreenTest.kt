/*
 * NotificationSettingsScreenTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Bildirimler sayfasındaki anahtarların doğru ayarı değiştirdiğini ve ödeme hatırlatmaları kapalıyken sadece
 *   ödeme satırlarının kilitlendiğini dener.
 *
 * Kullandığı dosyalar: ui/notifications/NotificationSettingsScreen.kt
 * Bu dosyayı kullanan: uygulama kullanmıyor; cihaz/emülatör testi (androidTest).
 */
package com.eren.smartexpense.ui.notifications

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import com.eren.smartexpense.R
import com.eren.smartexpense.data.settings.AppSettings
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NotificationSettingsScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val changes = mutableListOf<Pair<String, Boolean>>()

    private fun show(settings: AppSettings) = rule.setContent {
        SmartExpenseTheme {
            NotificationSettingsScreen(
                settings = settings,
                onBack = {},
                onSetEnabled = { changes += "payments" to it },
                onSetTime = { _, _ -> },
                onSetDaysBefore = {},
                onSetOnDueDay = { changes += "dueDay" to it },
                onSetRemindLatePayments = { changes += "late" to it },
                onSetIncomeNotices = { changes += "income" to it },
                onSetBudgetNotices = { changes += "budget" to it },
                onSetMonthSummaryNotice = { changes += "summary" to it },
            )
        }
    }

    private fun row(id: Int) = rule.onNodeWithText(context.getString(id)).performScrollTo()

    @Test
    fun eachSwitchChangesItsOwnSetting() {
        show(AppSettings())
        row(R.string.notif_late_title).performClick()
        row(R.string.notif_income_title).performClick()
        row(R.string.notif_budget_title).performClick()
        row(R.string.notif_summary_title).performClick()
        // Ay sonu özeti kapalı geldiği için dokununca açılır, diğerleri kapanır.
        assertEquals(listOf("late" to false, "income" to false, "budget" to false, "summary" to true), changes)
    }

    @Test
    fun paymentsOff_locksOnlyPaymentRows() {
        show(AppSettings(remindersEnabled = false))
        row(R.string.notif_late_title).assertIsNotEnabled()
        row(R.string.notif_income_title).assertIsEnabled()
        row(R.string.notif_time_title).assertIsEnabled()
    }
}
