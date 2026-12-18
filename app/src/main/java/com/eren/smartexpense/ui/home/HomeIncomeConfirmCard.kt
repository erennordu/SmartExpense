/*
 * HomeIncomeConfirmCard.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfanın en üstündeki "💰 Maaşın yattı mı?" kartını çizer. Günü gelmiş ama henüz cevaplanmamış her düzenli
 *   gelir için bir kart; en fazla 2 kart, fazlası "+N gelir daha bekliyor" yazısı olur.
 *     IncomeConfirmCard        -> tek kart: soru, tutar ve 4 düğme (Evet, yattı / Farklı tutar / Henüz değil /
 *                                 + Prim / ek ödeme ekle). Düğmeler sadece callback çağırır (durumsuz, testi kolay).
 *     HomeIncomeConfirmSection -> kartları alt alta dizer, açılıp kapanmayı 200 ms'lik yumuşak animasyonla yapar,
 *                                 "Farklı tutar" ve "Ek ödeme" pencerelerini açar, tutar gizleme (göz) durumunu uygular.
 *
 * Ne işe yarar:
 *   Maaş artık sessizce eklenmez; kullanıcı onaylayınca eklenir. Karar HomeViewModel -> IncomeRepository'ye gider
 *   (confirm / snooze / addExtra), kart durum akışından kendiliğinden kaybolur.
 *
 * Kullandığı dosyalar:
 *   - data/income/IncomeMath.kt (PendingIncome), ui/income/IncomeConfirmDialogs.kt (iki pencere)
 *   - ui/components/AmountText.kt (AmountText, LocalAmountsHidden, maskedAmount, spokenAs, hiddenAmountDescription)
 *   - ui/home/HomeRules.kt (turkishYourForm), res/values/strings_income_confirm.xml
 *
 * Bu dosyayı kullananlar:
 *   - ui/home/HomeScreen.kt (listenin en üstünde), androidTest/.../HomeIncomeConfirmCardTest.kt
 */
package com.eren.smartexpense.ui.home

import com.eren.smartexpense.ui.components.AppIcons
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.income.PendingIncome
import com.eren.smartexpense.ui.components.AmountText
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.income.IncomeExtraDialog
import com.eren.smartexpense.ui.income.IncomeOtherAmountDialog
import com.eren.smartexpense.ui.theme.extraColors
import com.eren.smartexpense.ui.util.appLocale
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

// Aynı anda en fazla kaç kart gösterilir; kalanı "+N gelir daha bekliyor" olur.
const val MAX_CONFIRM_CARDS = 2

// Kartın sorusu: "Maaşın yattı mı?" (bu ay) ya da "Kasım maaşın yattı mı?" (geçen ay).
// Türkçede ad "senin" ekiyle çekimlenir (Maaş -> Maaşın); İngilizcede ad olduğu gibi kullanılır.
@Composable
private fun confirmQuestion(pending: PendingIncome, thisMonth: YearMonth): String {
    val (textRes, args) = incomeQuestion(pending, thisMonth, appLocale())
    return stringResource(textRes, *args.toTypedArray())
}

// Cümlenin metin numarası ve boşluklarını dolduran yazılar. Kart ve bildirim (NoticeNotifications.kt) aynısını kullanır.
internal fun incomeQuestion(pending: PendingIncome, thisMonth: YearMonth, locale: Locale): Pair<Int, List<String>> {
    val name = pending.recurring.name.trim()
    val shown = if (locale.language == "tr") turkishYourForm(name) else name
    return if (pending.month == thisMonth) {
        R.string.income_confirm_question to listOf(shown)
    } else {
        val monthName = pending.month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
        R.string.income_confirm_question_previous to listOf(monthName, shown.lowercase(locale))
    }
}

// Tek kart. Tutar ayrı satırda büyük yazılır (AmountText gizliyken "•••• ₺" ve "Tutar gizli" der).
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IncomeConfirmCard(
    pending: PendingIncome,
    thisMonth: YearMonth,
    onConfirm: () -> Unit,
    onOtherAmount: () -> Unit,
    onSnooze: () -> Unit,
    onExtra: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val question = confirmQuestion(pending, thisMonth)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.extraColors.warnContainer,
        border = BorderStroke(1.dp, MaterialTheme.extraColors.warnBorder),
        modifier = modifier.fillMaxWidth().testTag("income_confirm_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(AppIcons.Wallet, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(
                    text = question,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("income_confirm_question"),
                )
            }
            AmountText(
                amountInKurus = pending.recurring.amountInKurus,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("income_confirm_amount"),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                Button(onClick = onConfirm, modifier = Modifier.testTag("income_confirm_yes")) {
                    Text(stringResource(R.string.income_confirm_yes))
                }
                TextButton(onClick = onOtherAmount, modifier = Modifier.testTag("income_confirm_other")) {
                    Text(stringResource(R.string.income_confirm_other))
                }
                TextButton(onClick = onSnooze, modifier = Modifier.testTag("income_confirm_snooze")) {
                    Text(stringResource(R.string.income_confirm_snooze))
                }
            }
            TextButton(onClick = onExtra, modifier = Modifier.testTag("income_confirm_extra")) {
                Text(stringResource(R.string.income_confirm_extra))
            }
        }
    }
}

// Kartların bölümü. Bekleyen yoksa hiçbir şey çizmez (yer de kaplamaz).
// Çıkış animasyonu için son dolu liste hatırlanır (remember): liste boşalınca kart bir an daha çizilip söner.
@Composable
fun HomeIncomeConfirmSection(
    pending: List<PendingIncome>,
    thisMonth: YearMonth,
    amountsHidden: Boolean,
    onConfirm: (PendingIncome, Long?) -> Unit,
    onSnooze: (PendingIncome) -> Unit,
    onAddExtra: (PendingIncome, String, Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var lastShown by remember { mutableStateOf(pending) }
    if (pending.isNotEmpty()) lastShown = pending
    // Pencerelerin hangi gelir için açık olduğu: "id|ay" yazısı (rememberSaveable düz değer ister).
    var otherKey by rememberSaveable { mutableStateOf<String?>(null) }
    var extraKey by rememberSaveable { mutableStateOf<String?>(null) }
    fun keyOf(p: PendingIncome) = "${p.recurring.id}|${p.month}"

    CompositionLocalProvider(LocalAmountsHidden provides amountsHidden) {
        AnimatedVisibility(
            visible = pending.isNotEmpty(),
            enter = fadeIn(homeConfirmTween()) + expandVertically(homeConfirmTween()),
            exit = fadeOut(homeConfirmTween()) + shrinkVertically(homeConfirmTween()),
            modifier = modifier,
        ) {
            val shown = lastShown
            Column(
                modifier = Modifier.animateContentSize(homeConfirmTween()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                shown.take(MAX_CONFIRM_CARDS).forEach { p ->
                    IncomeConfirmCard(
                        pending = p,
                        thisMonth = thisMonth,
                        onConfirm = { onConfirm(p, null) },
                        onOtherAmount = { otherKey = keyOf(p) },
                        onSnooze = { onSnooze(p) },
                        onExtra = { extraKey = keyOf(p) },
                    )
                }
                val more = shown.size - MAX_CONFIRM_CARDS
                if (more > 0) {
                    Text(
                        text = stringResource(R.string.income_confirm_more, more),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.extraColors.text2,
                        modifier = Modifier.padding(horizontal = 4.dp).testTag("income_confirm_more"),
                    )
                }
            }
        }

        pending.firstOrNull { keyOf(it) == otherKey }?.let { p ->
            IncomeOtherAmountDialog(
                initialKurus = p.recurring.amountInKurus,
                monthLabel = if (p.month == thisMonth) null else p.month.month.getDisplayName(TextStyle.FULL_STANDALONE, appLocale()),
                onSave = { otherKey = null; onConfirm(p, it) },
                onDismiss = { otherKey = null },
            )
        }
        pending.firstOrNull { keyOf(it) == extraKey }?.let { p ->
            IncomeExtraDialog(
                onSave = { name, kurus -> extraKey = null; onAddExtra(p, name, kurus) },
                onDismiss = { extraKey = null },
            )
        }
    }
}

// Yumuşak, zıplamasız: 200 ms, yavaşlayarak durur.
private fun <T> homeConfirmTween() = tween<T>(durationMillis = HOME_ROW_ANIMATION_MS, easing = FastOutSlowInEasing)
