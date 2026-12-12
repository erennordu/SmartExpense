/*
 * HomeSubscriptionsCard.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfanın alt satırındaki "Abonelikler" kutusunu çizer:
 *     - başlık: "🔁 Abonelikler"; kutuya dokununca Harcamalar sekmesinde Abonelikler görünümü açılır
 *     - özet: "Ayda ₺X · N abonelik" (taksiti biten abonelikler sayılmaz)
 *     - en yakın TEK ödeme: simge + ad, tutar ve etiket: Bugün / Yarın (kırmızı), 2-3 gün (sarı), uzaksa tarih
 *     - hiç aktif abonelik yoksa: tek satır "🔁 Abonelik ekle +"
 *     - bugün/yarın ödenecek abonelik varsa başlığın yanında sarı nokta • (hasUrgentPayment); kapalıyken yalnız başlık
 *
 * Ne işe yarar:
 *   Kullanıcı ana sayfadan çıkmadan yaklaşan ödemelerini görür. Kart "stateless" (durumsuz): ViewModel
 *   bilmez, kendisine verilen listeyi çizer; bu yüzden cihaz testinde (HomeSubscriptionsCardTest) sahte
 *   verilerle denenebilir. Hesabı (hangi ödeme ne zaman) upcomingPayments yapar, kart sadece çizer.
 *
 * Kullandığı dosyalar:
 *   - ui/home/HomeCardParts.kt -> HomeCardShell; ui/home/HomeRules.kt -> hasUrgentPayment
 *   - data/subscriptions/UpcomingPayments.kt -> upcomingPayments: sıralı yaklaşan ödemeler
 *   - ui/components/AmountText.kt -> AmountText / maskedAmount: tutar gizliyken "••••"
 *   - res/values/strings_home_subscriptions.xml -> yazılar
 *
 * Bu dosyayı kullanan:
 *   - ui/home/HomeScreen.kt -> kutuyu alt satıra koyar; kutuya dokunmayı ve "Abonelik ekle"yi
 *     HomeRoute'a / editör penceresine bağlar
 */
package com.eren.smartexpense.ui.home

import com.eren.smartexpense.ui.components.vector
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import com.eren.smartexpense.ui.components.AppIcons
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Subscription
import com.eren.smartexpense.data.subscriptions.UpcomingPayment
import com.eren.smartexpense.data.subscriptions.upcomingPayments
import com.eren.smartexpense.ui.components.AmountText
import com.eren.smartexpense.ui.components.maskedAmount
import com.eren.smartexpense.ui.theme.extraColors
import com.eren.smartexpense.ui.util.formatDayMonth
import java.time.LocalDate

// subscriptions: bütün abonelikler (biten de olabilir; burada ayıklanır). today: "kaç gün kaldı" hesabı için.
// onSeeAll: kutuya dokunulunca (Abonelikler görünümü). onAdd: boşken "Abonelik ekle".
@Composable
fun HomeSubscriptionsCard(
    subscriptions: List<Subscription>,
    today: LocalDate,
    onSeeAll: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean = true,
    toggle: (@Composable () -> Unit)? = null,
) {
    // Taksiti bitenler ne toplama ne sayıya girer.
    val active = subscriptions.filterNot { it.isFinished }
    HomeCardShell(
        tag = "home_subscriptions_card",
        icon = AppIcons.Repeat,
        title = stringResource(R.string.home_subs_title),
        urgent = hasUrgentPayment(active, today),
        expanded = expanded,
        onClick = onSeeAll,
        modifier = modifier,
        toggle = toggle,
    ) {
        if (active.isEmpty()) {
            // Boşken tek satır: dokununca ekleme penceresi açılır.
            TextButton(onClick = onAdd, modifier = Modifier.testTag("home_subscriptions_add")) {
                Text(stringResource(R.string.home_subs_add))
            }
        } else {
            val upcoming = upcomingPayments(subscriptions, today).firstOrNull()
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(
                        R.string.home_subs_summary,
                        maskedAmount(active.sumOf { it.amountInKurus }),
                        active.size,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.extraColors.text2,
                )
                // firstOrNull: en yakın tek ödeme (liste zaten tarihe göre sıralı gelir).
                upcoming?.let { NextPaymentRow(it) }
            }
        }
    }
}

// En yakın ödeme, dar kutuya sığsın diye iki satır: "simge ad" ve altında "tutar + etiket".
@Composable
private fun NextPaymentRow(payment: UpcomingPayment, modifier: Modifier = Modifier) {
    val sub = payment.subscription
    Column(modifier = modifier.fillMaxWidth().padding(top = 4.dp).testTag("home_upcoming_row")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(sub.icon.vector(), contentDescription = null, modifier = Modifier.size(16.dp))
            Text(
                text = sub.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AmountText(
                amountInKurus = sub.amountInKurus,
                style = MaterialTheme.typography.bodyMedium,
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
