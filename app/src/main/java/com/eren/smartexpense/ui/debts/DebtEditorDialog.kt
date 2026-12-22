/*
 * DebtEditorDialog.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Borç ekleme / düzenleme penceresi. Seçilen türe göre üç ayrı sade form gösterir:
 *     - Taksitli alışveriş: Ne aldın?, toplam fiyat, kaç taksit, kaç taksitini ödedin, ödeme günü
 *     - Kredi: kredinin adı, aylık taksit, kaç taksit kaldı, ödeme günü
 *     - Kart ekstresi: kartın adı, son ödeme günü (tutar yok)
 *   Altta canlı özet (yeşil kutu: "Ayda ₺2.000 ödeyeceksin. 9 taksit kaldı, son taksit Eylül 2027.") ve
 *   gerekiyorsa uyarı notu (sarı kutu). Geçersiz alanın altında kısa hata yazısı çıkar; "Kaydet" hata varken kapalıdır.
 *   Düzenlerken "Sil" de çıkar; silmeden önce onay sorulur.
 *   prefill verilirse form dolu açılır ama yine YENİ kayıttır ("ekle" başlığı, Sil yok): asistanın önerdiği taksit için.
 *
 * Ne işe yarar:
 *   Kullanıcı düşündüğü gibi girer (telefon için TOPLAM fiyat, kaç taksit, kaç tanesini ödedi); aylık tutarı
 *   ve kalan taksidi biz hesaplarız. Bu pencere yalnızca doldurulmuş bir Subscription'ı onSave ile yukarı verir
 *   (yeni ise id = 0); ekle mi güncelle mi kararını ViewModel verir.
 *
 * Kullandığı dosyalar:
 *   - data/subscriptions/DebtMath.kt   -> monthlyFromTotal, lastInstallmentMonth, validatePurchase/Loan/Card, DebtFieldError
 *   - data/subscriptions/SubscriptionCharging.kt -> initialLastChargedMonth (yeni satırda "bu ay ödendi mi" kuralı)
 *   - ui/util/Formatters.kt            -> parseAmountToKurus, formatAmountForInput, formatMonthYear
 *   - ui/components/AmountText.kt      -> maskedAmount (özet cümlesindeki tutarlar gizli tutar kuralına uyar)
 *   - data/model/PaymentKind, Subscription, SubscriptionIcon, Category
 *   - res/values/strings_debts.xml
 *
 * Bu dosyayı kullananlar:
 *   - ui/debts/DebtsScreen.kt -> tür seçilince ya da satıra dokununca
 *   - ui/ask/AskRoute.kt      -> sohbetteki taksit kartında "Düzenle"ye basılınca (prefill ile)
 *   - androidTest/.../ui/debts/DebtsScreenTest.kt
 */
package com.eren.smartexpense.ui.debts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.model.SubscriptionIcon
import com.eren.smartexpense.data.subscriptions.DebtFieldError
import com.eren.smartexpense.data.subscriptions.initialLastChargedMonth
import com.eren.smartexpense.data.subscriptions.lastInstallmentMonth
import com.eren.smartexpense.data.subscriptions.monthlyFromTotal
import com.eren.smartexpense.data.subscriptions.validateCard
import com.eren.smartexpense.data.subscriptions.validateLoan
import com.eren.smartexpense.data.subscriptions.validatePurchase
import com.eren.smartexpense.ui.components.maskedAmount
import com.eren.smartexpense.ui.payments.AskFirstSwitches
import com.eren.smartexpense.ui.theme.extraColors
import com.eren.smartexpense.ui.util.formatAmountForInput
import com.eren.smartexpense.ui.util.formatMonthYear
import com.eren.smartexpense.ui.util.parseAmountToKurus
import java.time.LocalDate

// kind: hangi tür formu. initial: null = yeni borç, doluysa düzenleme (alanlar dolu gelir).
// prefill: yeni borcun hazır bilgileri; yalnızca initial null iken kullanılır.
@Composable
fun DebtEditorDialog(
    kind: PaymentKind,
    initial: Subscription?,
    onSave: (Subscription) -> Unit,
    onDelete: (Subscription) -> Unit,
    onDismiss: () -> Unit,
    prefill: Subscription? = null,
) {
    val isPurchase = kind == PaymentKind.INSTALLMENT_PURCHASE
    val isLoan = kind == PaymentKind.LOAN
    val isCard = kind == PaymentKind.CARD_STATEMENT

    // Alanların ilk değeri buradan gelir: düzenlemede kayıtlı satır, yoksa hazır bilgi, o da yoksa null (boş form).
    // "Düzenleme mi, yeni mi?" sorusunu ise hep initial cevaplar.
    val source = initial ?: prefill

    // Alanları doldurma kuralları (spec "Forms"):
    //  - alışveriş: toplam fiyat = kayıtlı toplam (yoksa aylık x taksit), ödenen = toplam taksit - kalan
    //  - kredi: aylık tutar ve kalan taksit olduğu gibi
    val initialCount = source?.totalInstallments ?: source?.remainingInstallments
    val initialTotal = source?.let { it.totalPriceInKurus ?: (it.amountInKurus * (initialCount ?: 1)) }
    val initialPaid = if (source != null && initialCount != null) {
        initialCount - (source.remainingInstallments ?: initialCount)
    } else {
        null
    }

    // rememberSaveable: ekran dönünce yazılanlar kaybolmasın.
    var name by rememberSaveable { mutableStateOf(source?.name ?: "") }
    // amountText: alışverişte TOPLAM fiyat, kredide AYLIK taksit (aynı kutu, farklı anlam; ikisi de debt_amount).
    var amountText by rememberSaveable {
        mutableStateOf(
            when {
                source == null -> ""
                isPurchase -> formatAmountForInput(initialTotal ?: 0)
                else -> formatAmountForInput(source.amountInKurus)
            },
        )
    }
    var countText by rememberSaveable { mutableStateOf(if (isPurchase) initialCount?.toString() ?: "" else "") }
    var paidText by rememberSaveable { mutableStateOf(if (isPurchase) initialPaid?.toString() ?: "" else "") }
    var remainingText by rememberSaveable {
        mutableStateOf(if (isLoan) source?.remainingInstallments?.toString() ?: "" else "")
    }
    var dayText by rememberSaveable { mutableStateOf(source?.dayOfMonth?.toString() ?: "") }
    // Yeni kredi/borç ve kart ekstresi elle ödenir: soru açık başlar. Taksitli alışveriş karttan kendisi çekilir.
    var askFirst by rememberSaveable { mutableStateOf(source?.askFirst ?: !isPurchase) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }

    val today = LocalDate.now()
    val day = dayText.toIntOrNull()

    // Doğrulama: DebtMath'teki saf fonksiyonlar hangi alanların hatalı olduğunu söyler.
    val errors: Set<DebtFieldError> = when {
        isPurchase -> validatePurchase(name, amountText, countText, paidText, dayText, allowAllPaid = initial?.remainingInstallments == 0)
        isLoan -> validateLoan(name, amountText, remainingText, dayText, allowZeroRemaining = initial?.remainingInstallments == 0)
        else -> validateCard(name, dayText)
    }
    val canSave = errors.isEmpty()

    // Hesaplanan değerler (geçerliyse). Özet ve kaydetme bunları kullanır.
    val amountInKurus = parseAmountToKurus(amountText)
    val count = countText.toIntOrNull()
    val paid = paidText.toIntOrNull()
    val remainingInput = remainingText.toIntOrNull()
    val purchaseMonthly =
        if (isPurchase && amountInKurus != null && count != null && count >= 1) monthlyFromTotal(amountInKurus, count) else null
    val purchaseRemaining = if (isPurchase && count != null && paid != null) count - paid else null

    // Son taksit ayı: düzenlemede kayıtlı lastChargedMonth, yeni satırda "ödeme günü geçtiyse bu ay ödendi" kuralı.
    fun lastMonthLabel(remaining: Int?): String? {
        if (remaining == null || remaining < 1 || day == null || day !in 1..31) return null
        val probe = Subscription(
            name = "", amountInKurus = 0, category = Category.LOAN, dayOfMonth = day,
            lastChargedMonth = if (initial != null) initial.lastChargedMonth else initialLastChargedMonth(day, today),
            remainingInstallments = remaining,
        )
        return lastInstallmentMonth(probe, today)?.let { formatMonthYear(it) }
    }

    if (confirmingDelete && initial != null) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.debts_delete_confirm_title)) },
            text = { Text(stringResource(R.string.debts_delete_confirm_message)) },
            confirmButton = {
                TextButton(onClick = { onDelete(initial) }) { Text(stringResource(R.string.debts_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) { Text(stringResource(R.string.debts_cancel)) }
            },
        )
        return
    }

    val titleRes = when {
        isPurchase -> if (initial == null) R.string.debts_form_title_purchase_add else R.string.debts_form_title_purchase_edit
        isLoan -> if (initial == null) R.string.debts_form_title_loan_add else R.string.debts_form_title_loan_edit
        else -> if (initial == null) R.string.debts_form_title_card_add else R.string.debts_form_title_card_edit
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(titleRes)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // ---- Ad (her türde) ----
                DebtTextField(
                    value = name,
                    onValueChange = { name = it },
                    labelRes = when {
                        isPurchase -> R.string.debts_field_purchase_name
                        isLoan -> R.string.debts_field_loan_name
                        else -> R.string.debts_field_card_name
                    },
                    tag = "debt_name",
                    error = if (name.isNotEmpty() && name.isBlank()) R.string.debts_error_name else null,
                    keyboardType = KeyboardType.Text,
                )
                // ---- Tutar (alışveriş: toplam, kredi: aylık; kartta YOK) ----
                if (!isCard) {
                    DebtTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        labelRes = if (isPurchase) R.string.debts_field_total else R.string.debts_field_monthly,
                        tag = "debt_amount",
                        error = if (amountText.isNotEmpty() && DebtFieldError.AMOUNT in errors) R.string.debts_error_amount else null,
                        keyboardType = KeyboardType.Decimal,
                    )
                }
                // ---- Taksit sayısı ve ödenen (sadece alışveriş) ----
                if (isPurchase) {
                    DebtTextField(
                        value = countText,
                        onValueChange = { countText = it.filter { c -> c.isDigit() }.take(3) },
                        labelRes = R.string.debts_field_count,
                        tag = "debt_count",
                        error = if (countText.isNotEmpty() && DebtFieldError.INSTALLMENTS in errors) R.string.debts_error_count else null,
                        keyboardType = KeyboardType.Number,
                    )
                    DebtTextField(
                        value = paidText,
                        onValueChange = { paidText = it.filter { c -> c.isDigit() }.take(3) },
                        labelRes = R.string.debts_field_paid,
                        tag = "debt_paid",
                        error = if (paidText.isNotEmpty() && DebtFieldError.PAID in errors) R.string.debts_error_paid else null,
                        helperRes = R.string.debts_field_paid_helper,
                        keyboardType = KeyboardType.Number,
                    )
                }
                // ---- Kalan taksit (sadece kredi) ----
                if (isLoan) {
                    DebtTextField(
                        value = remainingText,
                        onValueChange = { remainingText = it.filter { c -> c.isDigit() }.take(3) },
                        labelRes = R.string.debts_field_remaining,
                        tag = "debt_remaining",
                        error = if (remainingText.isNotEmpty() && DebtFieldError.INSTALLMENTS in errors) R.string.debts_error_remaining else null,
                        helperRes = R.string.debts_field_remaining_helper,
                        keyboardType = KeyboardType.Number,
                    )
                }
                // ---- Gün (her türde) ----
                DebtTextField(
                    value = dayText,
                    // Sadece rakam, en fazla 2 hane; 1..31 dışı değer hata verir.
                    onValueChange = { dayText = it.filter { c -> c.isDigit() }.take(2) },
                    labelRes = if (isCard) R.string.debts_field_due_day else R.string.debts_field_payment_day,
                    tag = "debt_day",
                    error = if (dayText.isNotEmpty() && DebtFieldError.DAY in errors) R.string.debts_error_day else null,
                    keyboardType = KeyboardType.Number,
                )

                AskFirstSwitches(askFirst = askFirst, onAskFirstChange = { askFirst = it })

                // ---- Canlı özet (yeşil kutu) ----
                val summary: String? = when {
                    isPurchase && purchaseMonthly != null && purchaseRemaining != null && purchaseRemaining >= 1 ->
                        lastMonthLabel(purchaseRemaining)?.let { last ->
                            stringResource(
                                R.string.debts_summary_purchase,
                                maskedAmount(purchaseMonthly),
                                pluralStringResource(R.plurals.debts_installments_left, purchaseRemaining, purchaseRemaining),
                                last,
                            )
                        }
                    isLoan && amountInKurus != null && amountInKurus > 0 && remainingInput != null && remainingInput >= 1 ->
                        lastMonthLabel(remainingInput)?.let { last ->
                            stringResource(
                                R.string.debts_summary_loan,
                                maskedAmount(amountInKurus),
                                maskedAmount(amountInKurus * remainingInput),
                                last,
                            )
                        }
                    isCard && day != null && day in 1..31 -> stringResource(R.string.debts_summary_card, day)
                    else -> null
                }
                if (summary != null) {
                    InfoBox(
                        text = summary,
                        // Yeşil özet: bu uygulamada "down" yeşildir (harcama azaldı = iyi), "up" kırmızıdır.
                        background = MaterialTheme.extraColors.downContainer,
                        textColor = MaterialTheme.extraColors.down,
                        tag = "debt_summary",
                    )
                }
                // ---- Not (sarı kutu) ----
                if (isPurchase || isCard) {
                    InfoBox(
                        text = stringResource(if (isPurchase) R.string.debts_note_purchase else R.string.debts_note_card),
                        background = MaterialTheme.extraColors.warnContainer,
                        textColor = MaterialTheme.extraColors.warn,
                        tag = "debt_note",
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val dayValue = day ?: return@TextButton
                    val trimmed = name.trim()
                    // Düzenlemede kimlik, son eklenen ay, kategori ve simge korunur; yenide kategori LOAN, simge LOAN.
                    // Hazır bilgi (prefill) varsa kategori ve simge ondan gelir; id = 0: Room yeni numara versin.
                    val base = initial ?: prefill?.copy(id = 0) ?: Subscription(
                        name = "", amountInKurus = 0, category = Category.LOAN, dayOfMonth = 1, icon = SubscriptionIcon.LOAN,
                    )
                    val row = when {
                        isPurchase -> base.copy(
                            name = trimmed,
                            amountInKurus = purchaseMonthly ?: return@TextButton,
                            dayOfMonth = dayValue,
                            kind = PaymentKind.INSTALLMENT_PURCHASE,
                            totalInstallments = count ?: return@TextButton,
                            totalPriceInKurus = amountInKurus ?: return@TextButton,
                            remainingInstallments = purchaseRemaining ?: return@TextButton,
                        )
                        isLoan -> base.copy(
                            name = trimmed,
                            amountInKurus = amountInKurus ?: return@TextButton,
                            dayOfMonth = dayValue,
                            kind = PaymentKind.LOAN,
                            remainingInstallments = remainingInput ?: return@TextButton,
                        )
                        // Kart ekstresi: tutar 0, taksit yok, kategori BILLS (satırda gösterilmez, harcama da yazılmaz).
                        else -> (initial ?: base.copy(category = Category.BILLS)).copy(
                            name = trimmed,
                            amountInKurus = 0,
                            dayOfMonth = dayValue,
                            kind = PaymentKind.CARD_STATEMENT,
                            remainingInstallments = null,
                        )
                    }
                    onSave(row.copy(askFirst = askFirst))
                },
                enabled = canSave,
                modifier = Modifier.testTag("debt_save"),
            ) {
                Text(stringResource(R.string.debts_save))
            }
        },
        dismissButton = {
            Column {
                if (initial != null) {
                    TextButton(onClick = { confirmingDelete = true }, modifier = Modifier.testTag("debt_delete")) {
                        Text(stringResource(R.string.debts_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.debts_cancel)) }
            }
        },
    )
}

// Tek satırlık alan: etiket, varsa hata yazısı (hata varsa yardımcı yazının yerine geçer), test etiketi.
@Composable
private fun DebtTextField(
    value: String,
    onValueChange: (String) -> Unit,
    labelRes: Int,
    tag: String,
    error: Int?,
    keyboardType: KeyboardType,
    helperRes: Int? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(labelRes)) },
        singleLine = true,
        isError = error != null,
        supportingText = when {
            error != null -> ({ Text(stringResource(error)) })
            helperRes != null -> ({ Text(stringResource(helperRes)) })
            else -> null
        },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}

// Renkli yuvarlak köşeli bilgi kutusu (yeşil özet / sarı not).
@Composable
private fun InfoBox(text: String, background: androidx.compose.ui.graphics.Color, textColor: androidx.compose.ui.graphics.Color, tag: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = textColor,
        modifier = Modifier
            .fillMaxWidth()
            .background(background, RoundedCornerShape(12.dp))
            .padding(12.dp)
            .testTag(tag),
    )
}
