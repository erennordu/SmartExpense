/*
 * HomeIncomeConfirmCardTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "Maaşın yattı mı?" kartını (HomeIncomeConfirmSection / IncomeConfirmCard) sahte verilerle çizer ve kontrol eder:
 *     - soru ve tutar görünür; geçen ay için ay adı da yazılır
 *     - Evet / Henüz değil düğmeleri callback'lerini çağırır
 *     - "Farklı tutar" ve "Ek ödeme" pencereleri yazılan değerle callback'i çağırır
 *     - 3 bekleyen gelirde 2 kart + "+1 gelir daha bekliyor" görünür
 *     - göz (gizli tutar) açıkken gerçek tutar hiçbir yerde yazılmaz
 *     - bekleyen yokken hiçbir kart çizilmez
 *
 * Kullandığı dosyalar:
 *   - main/.../ui/home/HomeIncomeConfirmCard.kt -> test edilen bölüm
 *
 * Bu dosyayı kullanan: uygulama kullanmıyor; cihaz/emülatör testi (androidTest).
 */
package com.eren.smartexpense.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eren.smartexpense.R
import com.eren.smartexpense.data.income.PendingIncome
import com.eren.smartexpense.data.model.RecurringIncome
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.formatAmount
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class HomeIncomeConfirmCardTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val december = YearMonth.of(2026, 12)

    private fun pending(id: Long, name: String, kurus: Long, month: YearMonth = december) = PendingIncome(
        recurring = RecurringIncome(id = id, name = name, amountInKurus = kurus, dayOfMonth = 5),
        month = month,
        payday = LocalDate.of(month.year, month.monthValue, 5),
    )

    private val salary = pending(1, "Maaş", 3_200_000)

    private val confirmed = mutableListOf<Pair<Long, Long?>>()
    private var snoozed = 0L
    private val extras = mutableListOf<Triple<Long, String, Long>>()

    private fun show(list: List<PendingIncome>, hidden: Boolean = false) {
        rule.setContent {
            SmartExpenseTheme {
                HomeIncomeConfirmSection(
                    pending = list,
                    thisMonth = december,
                    amountsHidden = hidden,
                    onConfirm = { p, amount -> confirmed += p.recurring.id to amount },
                    onSnooze = { snoozed = it.recurring.id },
                    onAddExtra = { p, name, kurus -> extras += Triple(p.recurring.id, name, kurus) },
                )
            }
        }
    }

    @Test
    fun card_showsQuestionAndAmount() {
        show(listOf(salary))
        rule.onNodeWithText("💰 " + rule.activity.getString(R.string.income_confirm_question, "Maaşın")).assertIsDisplayed()
        rule.onNodeWithText(formatAmount(3_200_000)).assertIsDisplayed()
    }

    @Test
    fun card_previousMonth_mentionsMonthName() {
        show(listOf(pending(1, "Maaş", 3_200_000, YearMonth.of(2026, 11))))
        rule.onNodeWithText("Kasım maaşın yattı mı?", substring = true).assertIsDisplayed()
    }

    @Test
    fun yes_callsConfirmWithTemplateAmount() {
        show(listOf(salary))
        rule.onNodeWithTag("income_confirm_yes").performClick()
        assertEquals(listOf(1L to null), confirmed)
    }

    @Test
    fun snooze_callsSnooze() {
        show(listOf(salary))
        rule.onNodeWithTag("income_confirm_snooze").performClick()
        assertEquals(1L, snoozed)
    }

    @Test
    fun otherAmount_dialogPrefilled_savesTypedAmount() {
        show(listOf(salary))
        rule.onNodeWithTag("income_confirm_other").performClick()
        rule.onNodeWithTag("income_other_amount").performTextClearance()
        rule.onNodeWithTag("income_other_amount").performTextInput("29500")
        rule.onNodeWithTag("income_other_amount_save").performClick()
        assertEquals(listOf(1L to 2_950_000L), confirmed)
    }

    @Test
    fun extra_dialog_defaultNamePrim_savesNameAndAmount() {
        show(listOf(salary))
        rule.onNodeWithTag("income_confirm_extra").performClick()
        rule.onNodeWithTag("income_extra_amount").performTextInput("5000")
        rule.onNodeWithTag("income_extra_save").performClick()
        assertEquals(listOf(Triple(1L, "Prim", 500_000L)), extras)
        assertEquals(emptyList<Pair<Long, Long?>>(), confirmed) // ana gelir cevaplanmadı
    }

    @Test
    fun threePending_showsTwoCardsAndMoreLine() {
        show(listOf(salary, pending(2, "Kira geliri", 1_000_000), pending(3, "Burs", 500_000)))
        rule.onAllNodesWithTag("income_confirm_card").assertCountEquals(2)
        rule.onNodeWithText(rule.activity.getString(R.string.income_confirm_more, 1)).assertIsDisplayed()
    }

    @Test
    fun amountsHidden_realAmountNeverWritten() {
        show(listOf(salary), hidden = true)
        rule.onAllNodesWithText(formatAmount(3_200_000), substring = true).assertCountEquals(0)
        rule.onNodeWithTag("income_confirm_amount").assertIsDisplayed()
    }

    // Denetçi bulgusu: gizliyken "Farklı tutar" penceresi gerçek tutarla dolu açılmamalı.
    @Test
    fun amountsHidden_otherAmountDialogStartsEmpty() {
        show(listOf(salary), hidden = true)
        rule.onNodeWithTag("income_confirm_other").performClick()
        rule.onAllNodesWithText("32000,00", substring = true).assertCountEquals(0)
        rule.onNodeWithTag("income_other_amount_save").assertIsNotEnabled()
    }


    // Çift dokunuş: Kaydet'e art arda basılınca callback bir kez çalışır (pencere kapanmasa bile).
    @Test
    fun extraDialog_doubleTapSave_callsOnce() {
        var calls = 0
        rule.setContent {
            SmartExpenseTheme { com.eren.smartexpense.ui.income.IncomeExtraDialog(onSave = { _, _ -> calls++ }, onDismiss = {}) }
        }
        rule.onNodeWithTag("income_extra_amount").performTextInput("5000")
        rule.onNodeWithTag("income_extra_save").performClick()
        rule.onNodeWithTag("income_extra_save").performClick()
        assertEquals(1, calls)
    }

    @Test
    fun otherAmountDialog_doubleTapSave_callsOnce() {
        var calls = 0
        rule.setContent {
            SmartExpenseTheme {
                com.eren.smartexpense.ui.income.IncomeOtherAmountDialog(
                    initialKurus = 3_200_000, monthLabel = null, onSave = { calls++ }, onDismiss = {},
                )
            }
        }
        rule.onNodeWithTag("income_other_amount_save").performClick()
        rule.onNodeWithTag("income_other_amount_save").performClick()
        assertEquals(1, calls)
    }

    // Geçen ay için pencere başlığında ay adı yazar, "Bu ay" değil.
    @Test
    fun otherAmountDialog_previousMonth_titleUsesMonthName() {
        show(listOf(pending(1, "Maaş", 3_200_000, YearMonth.of(2026, 11))))
        rule.onNodeWithTag("income_confirm_other").performClick()
        rule.onNodeWithText("Kasım ayında kaç yattı?").assertIsDisplayed()
    }

    @Test
    fun noPending_drawsNoCard() {
        show(emptyList())
        rule.onAllNodesWithTag("income_confirm_card").assertCountEquals(0)
    }
}
