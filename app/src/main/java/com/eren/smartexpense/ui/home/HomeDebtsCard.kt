/*
 * HomeDebtsCard.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfadaki "Borçlarım" kartını çizer (Abonelikler kartının hemen altında):
 *     - başlık satırı: "💳 Borçlarım" + "Tümü ›" (Borçlarım sayfasını açar)
 *     - özet: "Kalan borç ₺X · ayda ₺Y" (taksitli alışveriş + krediler; kart ekstresi tutarsızdır, toplama girmez)
 *     - "Yaklaşan ödemeler": en yakın en fazla 3 borç; satırda tür emojisi (🛍️ alışveriş, 🏦 kredi, 💳 kart),
 *       ad, alt yazı ("4/12 taksit", "9 taksit kaldı" ya da "Ekstre son ödeme"), tutar (kart ekstresinde YOK)
 *       ve altında etiket: Bugün / Yarın (uyarı rengi), 2-3 gün (sarımsı), daha uzaksa tarih (nötr)
 *     - hiç aktif borç yoksa: davet yazısı + "Borç ekle" düğmesi (Borçlarım sayfasına gider)
 *
 * Ne işe yarar:
 *   Kullanıcı ana sayfadan çıkmadan toplam borcunu ve yaklaşan ödemelerini görür. Kart "stateless" (durumsuz):
 *   ViewModel bilmez, kendisine verilen listeyi çizer; bu yüzden cihaz testinde (HomeDebtsCardTest) sahte
 *   verilerle denenebilir. Hesapları DebtMath ve upcomingPayments yapar, kart sadece çizer.
 *
 * Kullandığı dosyalar:
 *   - data/subscriptions/DebtMath.kt -> remainingDebtInKurus, monthlyDebtInKurus
 *   - data/subscriptions/UpcomingPayments.kt -> upcomingPayments: sıralı yaklaşan ödemeler
 *   - ui/subscriptions/SubscriptionsScreen.kt -> IconTile: liste ile aynı emoji kutusu
 *   - ui/components/AmountText.kt -> AmountText / maskedAmount / LocalAmountsHidden: tutar gizliyken "••••"
 *   - res/values/strings_home_debts.xml -> yazılar
 *
 * Bu dosyayı kullanan:
 *   - ui/home/HomeScreen.kt -> kartı Abonelikler kartının altına koyar; "Tümü" ve "Borç ekle" tıklamalarını
 *     HomeRoute'taki onOpenDebts'e bağlar
 */
package com.eren.smartexpense.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.subscriptions.UpcomingPayment
import com.eren.smartexpense.data.subscriptions.monthlyDebtInKurus
import com.eren.smartexpense.data.subscriptions.remainingDebtInKurus
import com.eren.smartexpense.data.subscriptions.upcomingPayments
import com.eren.smartexpense.ui.components.AmountText
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.components.maskedAmount
import com.eren.smartexpense.ui.subscriptions.IconTile
import com.eren.smartexpense.ui.theme.extraColors
import com.eren.smartexpense.ui.util.formatDayMonth
import java.time.LocalDate

// debts: bütün borç satırları (biten de olabilir; burada ayıklanır). today: "kaç gün kaldı" hesabı için.
// amountsHidden: göz düğmesi; true ise tutarlar "••••" yazılır.
@Composable
fun HomeDebtsCard(
    debts: List<Subscription>,
    today: LocalDate,
    amountsHidden: Boolean,
    onOpenDebts: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Biten krediler ve taksitler ne toplama ne listeye girer.
    val active = debts.filterNot { it.isFinished }
    // CompositionLocalProvider: AmountText / maskedAmount "gizli mi?" bilgisini LocalAmountsHidden'dan okur.
    // Kart kendisine verilen parametreyi dağıtır; böylece testte de, uygulamada da aynı değer geçerli olur.
    CompositionLocalProvider(LocalAmountsHidden provides amountsHidden) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = modifier.fillMaxWidth().testTag("home_debts_card"),
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "💳 " + stringResource(R.string.home_debts_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    if (active.isNotEmpty()) {
                        TextButton(onClick = onOpenDebts, modifier = Modifier.testTag("home_debts_see_all")) {
                            Text(stringResource(R.string.home_debts_see_all))
                        }
                    }
                }
                if (active.isEmpty()) {
                    Text(
                        text = stringResource(R.string.home_debts_empty_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.extraColors.text2,
                    )
                    TextButton(onClick = onOpenDebts, modifier = Modifier.testTag("home_debts_add")) {
                        Text(stringResource(R.string.home_debts_add))
                    }
                } else {
                    val remaining = remainingDebtInKurus(active)
                    val monthly = monthlyDebtInKurus(active)
                    // Sadece kart ekstresi varsa toplanacak bir şey yok; "₺0 · ₺0" yazmayalım.
                    if (remaining > 0L || monthly > 0L) {
                        Text(
                            text = stringResource(R.string.home_debts_summary, maskedAmount(remaining), maskedAmount(monthly)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.extraColors.text2,
                        )
                    }
                    Text(
                        text = stringResource(R.string.home_debts_upcoming),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    // take(3): en yakın üç ödeme (liste zaten tarihe göre sıralı gelir).
                    upcomingPayments(active, today).take(3).forEach { DebtUpcomingRow(it) }
                }
            }
        }
    }
}

// Türe göre satırın emojisi.
private fun kindEmoji(kind: PaymentKind): String = when (kind) {
    PaymentKind.INSTALLMENT_PURCHASE -> "🛍️"
    PaymentKind.LOAN -> "🏦"
    PaymentKind.CARD_STATEMENT -> "💳"
    PaymentKind.SUBSCRIPTION -> "🔁" // bu kartta görünmez; when'in eksiksiz olması için
}

@Composable
private fun DebtUpcomingRow(payment: UpcomingPayment) {
    val debt = payment.subscription
    val remaining = debt.remainingInstallments
    val total = debt.totalInstallments
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 4.dp).testTag("home_debt_row"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconTile(emoji = kindEmoji(debt.kind), size = 40)
        Column(modifier = Modifier.weight(1f)) {
            Text(debt.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            // Alt yazı türe göre: kart -> "Ekstre son ödeme"; alışveriş -> "4/12 taksit"; kredi -> "9 taksit kaldı".
            // Sıradaki taksidin numarası = toplam - kalan + 1 (ör. 12 taksitin 9'u kaldıysa sırada 4. var).
            val subtitle: String? = when {
                debt.kind == PaymentKind.CARD_STATEMENT -> stringResource(R.string.home_debts_card_due)
                debt.kind == PaymentKind.INSTALLMENT_PURCHASE && total != null && remaining != null ->
                    stringResource(R.string.home_debts_installment_progress, (total - remaining + 1).coerceIn(1, total), total)
                remaining != null -> pluralStringResource(R.plurals.home_debts_installments_left, remaining, remaining)
                else -> null
            }
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.extraColors.text2)
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            // Kart ekstresinin tutarı belli değil (0); tutar yazmayız.
            if (debt.kind != PaymentKind.CARD_STATEMENT) {
                AmountText(
                    amountInKurus = debt.amountInKurus,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            DebtDueTag(payment)
        }
    }
}

// Küçük hap şeklinde etiket: bugün/yarın uyarı renginde, uzaksa nötr.
@Composable
private fun DebtDueTag(payment: UpcomingPayment) {
    val days = payment.daysLeft
    val text = when (days) {
        0 -> stringResource(R.string.home_debts_tag_today)
        1 -> stringResource(R.string.home_debts_tag_tomorrow)
        2, 3 -> stringResource(R.string.home_debts_tag_days, days)
        else -> formatDayMonth(payment.date)
    }
    val colors: Pair<Color, Color> = when (days) {
        0, 1 -> MaterialTheme.extraColors.warnContainer to MaterialTheme.extraColors.warn
        2, 3 -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = RoundedCornerShape(50), color = colors.first, modifier = Modifier.padding(top = 2.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = colors.second,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}
