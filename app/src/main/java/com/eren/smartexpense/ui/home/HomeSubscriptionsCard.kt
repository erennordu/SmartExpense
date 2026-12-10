/*
 * HomeSubscriptionsCard.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfadaki "Abonelikler" kartını çizer (bütçe kartının hemen altında):
 *     - başlık satırı: "Abonelikler" + "Tümü ›" (Harcamalar sekmesinde Abonelikler görünümünü açar)
 *     - özet: "Ayda ₺X · N abonelik" (taksiti biten abonelikler sayılmaz)
 *     - "Yaklaşan ödemeler": en yakın en fazla 3 ödeme; her satırda simge, ad, (varsa) "N taksit kaldı",
 *       tutar ve altında etiket: Bugün / Yarın (kırmızı), 2-3 gün (sarı), daha uzaksa tarih (nötr)
 *     - hiç aktif abonelik yoksa: davet yazısı + "Abonelik ekle" düğmesi
 *
 * Ne işe yarar:
 *   Kullanıcı ana sayfadan çıkmadan yaklaşan ödemelerini görür. Kart "stateless" (durumsuz): ViewModel
 *   bilmez, kendisine verilen listeyi çizer; bu yüzden cihaz testinde (HomeSubscriptionsCardTest) sahte
 *   verilerle denenebilir. Hesabı (hangi ödeme ne zaman) upcomingPayments yapar, kart sadece çizer.
 *
 * Kullandığı dosyalar:
 *   - data/subscriptions/UpcomingPayments.kt -> upcomingPayments: sıralı yaklaşan ödemeler
 *   - ui/subscriptions/SubscriptionsScreen.kt -> IconTile: liste ile aynı emoji kutusu
 *   - ui/components/AmountText.kt -> AmountText / maskedAmount: tutar gizliyken "••••"
 *   - res/values/strings_home_subscriptions.xml -> yazılar
 *
 * Bu dosyayı kullanan:
 *   - ui/home/HomeScreen.kt -> kartı TotalCard'ın altına koyar; "Tümü" ve "Abonelik ekle" tıklamalarını
 *     HomeRoute'a / editör penceresine bağlar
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.subscriptions.UpcomingPayment
import com.eren.smartexpense.data.subscriptions.upcomingPayments
import com.eren.smartexpense.ui.components.AmountText
import com.eren.smartexpense.ui.components.maskedAmount
import com.eren.smartexpense.ui.subscriptions.IconTile
import com.eren.smartexpense.ui.theme.extraColors
import com.eren.smartexpense.ui.util.formatDayMonth
import java.time.LocalDate

// subscriptions: bütün abonelikler (biten de olabilir; burada ayıklanır). today: "kaç gün kaldı" hesabı için.
@Composable
fun HomeSubscriptionsCard(
    subscriptions: List<Subscription>,
    today: LocalDate,
    onSeeAll: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Taksiti bitenler ne toplama ne sayıya girer.
    val active = subscriptions.filterNot { it.isFinished }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth().testTag("home_subscriptions_card"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "🔁 " + stringResource(R.string.home_subs_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (active.isNotEmpty()) {
                    TextButton(onClick = onSeeAll) { Text(stringResource(R.string.home_subs_see_all)) }
                }
            }
            if (active.isEmpty()) {
                Text(
                    text = stringResource(R.string.home_subs_empty_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.extraColors.text2,
                )
                TextButton(onClick = onAdd, modifier = Modifier.testTag("home_subscriptions_add")) {
                    Text(stringResource(R.string.home_subs_add))
                }
            } else {
                Text(
                    text = stringResource(
                        R.string.home_subs_summary,
                        maskedAmount(active.sumOf { it.amountInKurus }),
                        active.size,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.extraColors.text2,
                )
                Text(
                    text = stringResource(R.string.home_subs_upcoming),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp),
                )
                // take(3): en yakın üç ödeme (liste zaten tarihe göre sıralı gelir).
                upcomingPayments(subscriptions, today).take(3).forEach { UpcomingRow(it) }
            }
        }
    }
}

@Composable
private fun UpcomingRow(payment: UpcomingPayment) {
    val sub = payment.subscription
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 4.dp).testTag("home_upcoming_row"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconTile(emoji = sub.icon.emoji, size = 40)
        Column(modifier = Modifier.weight(1f)) {
            Text(sub.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            sub.remainingInstallments?.let { left ->
                Text(
                    text = pluralStringResource(R.plurals.subs_installments_left, left, left),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.extraColors.text2,
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            AmountText(
                amountInKurus = sub.amountInKurus,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
            )
            DueTag(payment)
        }
    }
}

// Küçük hap şeklinde etiket: yakınlığa göre renk değişir.
@Composable
private fun DueTag(payment: UpcomingPayment) {
    val days = payment.daysLeft
    val text = when (days) {
        0 -> stringResource(R.string.home_subs_tag_today)
        1 -> stringResource(R.string.home_subs_tag_tomorrow)
        2, 3 -> stringResource(R.string.home_subs_tag_days, days)
        else -> formatDayMonth(payment.date)
    }
    val colors: Pair<Color, Color> = when (days) {
        0, 1 -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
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
