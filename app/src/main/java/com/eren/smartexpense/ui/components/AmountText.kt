/*
 * AmountText.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Tutarları ekrana yazmanın ORTAK yolu:
 *     LocalAmountsHidden -> "tutarlar gizli mi?" bilgisini bütün ekranlara dağıtan CompositionLocal
 *     maskedAmount(...)  -> tutarın yazısı: görünürse "₺642,50", gizliyse "•••• ₺"
 *     AmountText(...)    -> maskedAmount'u eşit genişlikli rakamlarla (AmountTextStyle) yazan Text
 *
 * Ne işe yarar:
 *   Ana sayfadaki göz ikonu tutarları gizler (toplu taşımada telefona bakan biri görmesin). Her ekran
 *   tutarı bu dosya üzerinden yazdığı için tek bir ayar bütün ekranlardaki bütün tutarları gizler.
 *   Bir ekran tutarı doğrudan formatAmount ile yazarsa gizleme orada çalışmaz; bu yüzden kural:
 *   ekranda görünen her tutar AmountText ya da maskedAmount'tan geçer (cümle içindekiler de).
 *   Tek istisna harcama formu (AddExpenseScreen): düzenlemek için gerçek değer gerektiğinden tutar orada gizlenmez.
 *
 * Kullandığı dosyalar:
 *   - ui/util/Formatters.kt -> formatAmount (kuruşu "₺642,50" yazısına çevirir)
 *   - ui/theme/Type.kt      -> AmountTextStyle (eşit genişlikli rakamlar)
 *   - res/values/strings_app.xml -> amount_hidden ("•••• ₺"), amount_hidden_description
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt                 -> LocalAmountsHidden'ı ayarlardaki amountsHidden değeriyle sağlar (provide)
 *   - ui/components/ChangeChip.kt     -> çipteki tutar maskedAmount ile yazılır
 *   - ui/home/HomeScreen.kt           -> AmountText (ay toplamı, kategori ve son harcama satırları),
 *                                        maskedAmount (bütçe cümleleri)
 *   - ui/expenses/ExpensesScreen.kt   -> AmountText: listedeki satırın tutarı
 *   - ui/summary/SummaryScreen.kt     -> maskedAmount (özet cümlesi, çubuk yanındaki tutarlar), LocalAmountsHidden
 *   - ui/ask/AnswerText.kt            -> maskedAmount: asistan cevabındaki tutarlar
 *   - ui/ask/AskScreen.kt             -> LocalAmountsHidden: gizliyken ekran okuyucu açıklaması
 *   - androidTest: HomeScreenTest, ExpensesScreenTest, SummaryScreenTest, AskScreenTest -> gizli tutar testleri
 */
package com.eren.smartexpense.ui.components

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.eren.smartexpense.R
import com.eren.smartexpense.ui.theme.AmountTextStyle
import com.eren.smartexpense.ui.util.formatAmount
import com.eren.smartexpense.ui.util.formatAmountShort

// CompositionLocal: bir değeri ekran ağacına "havadan" dağıtır (bkz. Theme.kt'deki LocalExtraColors).
// MainActivity en üstte bir kez provide eder; en alttaki AmountText bile LocalAmountsHidden.current ile okur.
// Her ekrana "gizli mi?" parametresini tek tek geçirmek gerekmez.
// compositionLocalOf (static değil): bu değer kullanıcı göze dokununca DEĞİŞİR. compositionLocalOf, değeri
// okuyan yerleri tek tek takip eder; değişince sadece onları yeniden çizer.
// { false }: provide edilmemişse (ör. ekran testi) tutarlar görünür.
val LocalAmountsHidden: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

// Tutarın ekranda yazılacak hali. @Composable: LocalAmountsHidden'ı ve string kaynağını okuduğu için.
// Cümle içindeki tutarlar (ör. "Aralık'ta X harcadın") da bununla yazılmalı.
@Composable
fun maskedAmount(amountInKurus: Long): String =
    if (LocalAmountsHidden.current) stringResource(R.string.amount_hidden) else formatAmount(amountInKurus)

/**
 * Bir tutarı yazan Text. Parametreler Text'inkilerle aynı; fark:
 *   - yazı maskedAmount'tan gelir (gizliyse "•••• ₺")
 *   - stile AmountTextStyle eklenir: rakamlar eşit genişlikte, alt alta tutarlar hizalı
 *   - gizliyken ekran okuyucu noktaları değil "Tutar gizli" der
 * style: varsayılanı LocalTextStyle.current = çevredeki yazı stili (ör. bir Card'ın içindeki).
 * autoSize: verilirse tutar hep tek satırda kalır; dar yere sığmıyorsa yazı küçülür (ana sayfa kutuları).
 * color: Color.Unspecified = "renk verme, stilden/çevreden gelsin".
 */
@Composable
fun AmountText(
    amountInKurus: Long,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    autoSize: TextAutoSize? = null,
) {
    val hidden = LocalAmountsHidden.current
    val hiddenDescription = stringResource(R.string.amount_hidden_description)
    Text(
        text = maskedAmount(amountInKurus),
        // semantics: ekran okuyucuya (TalkBack) verilen bilgi. Sadece gizliyken açıklama ekliyoruz.
        modifier = if (hidden) modifier.semantics { contentDescription = hiddenDescription } else modifier,
        // merge: iki stili birleştirir; verilen stilin boyutu ve kalınlığı kalır, rakam ayarı eklenir.
        style = style.merge(AmountTextStyle),
        color = color,
        fontWeight = fontWeight,
        autoSize = autoSize,
        maxLines = if (autoSize != null) 1 else Int.MAX_VALUE,
    )
}

// Cümlenin içinde gizli tutar varsa ekran okuyucu ne desin? Tutarlar gizliyken metindeki "•••• ₺"
// parçalarını "Tutar gizli" açıklamasıyla değiştirip döndürür; gizli değilse null (= açıklama gerekmez,
// TalkBack görünen yazıyı okur). AskScreen'deki asistan cevabı da aynı yöntemi kullanıyor.
// Kullananlar: ChangeChip (bu paket), HomeScreen (bütçe cümleleri), SummaryScreen (özet paragrafı).
@Composable
fun hiddenAmountDescription(text: String): String? {
    if (!LocalAmountsHidden.current) return null
    return text.replace(stringResource(R.string.amount_hidden), stringResource(R.string.amount_hidden_description))
}

// Yukarıdaki açıklamayı bir Text'e takmak için: description null ise Modifier'a dokunmaz, değilse
// contentDescription olarak ekler. semantics (clearAndSetSemantics değil): görünen yazı da yerinde kalır,
// testler onu hâlâ bulabilir. Composable değil; sadece verilen değeri kullanır.
fun Modifier.spokenAs(description: String?): Modifier =
    if (description == null) this else semantics { contentDescription = description }

// maskedAmount'un kısa hali: "₺1.500,00" yerine "₺1.500" (kuruş varsa yazılır). Gizliyken "•••• ₺". Dar satırlar için.
@Composable
fun maskedAmountShort(amountInKurus: Long): String =
    if (LocalAmountsHidden.current) stringResource(R.string.amount_hidden) else formatAmountShort(amountInKurus)
