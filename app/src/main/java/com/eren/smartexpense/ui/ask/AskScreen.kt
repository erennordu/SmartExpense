/*
 * AskScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Asistan (soru sorma) ekranını çizer:
 *     - üstte "Asistan" başlığı ve altında "Rakamları kayıtlarından hesaplarım" satırı
 *       (geri oku yok: bu bir alt sekme, sistemin geri tuşu zaten çalışıyor)
 *     - ortada balonlar: kullanıcının soruları sağda (dolu primary zemin, onPrimary yazı), asistanın cevapları,
 *       "Düşünüyorum…" ve hata mesajları solda (surface zeminli, ince çerçeveli kart; hata yazısı kırmızı)
 *     - cevaptaki tutarlar kalın yazılır (AnswerText.kt); tutarlar göz ikonuyla gizlenebilir
 *     - henüz hiç mesaj yokken kısa bir ipucu ve TIKLANABİLİR örnek sorular (çip): çipe dokunmak
 *       o soruyu aynen gönderir (çip: dolgulu, ince çerçeveli yuvarlak dikdörtgen, AskChip)
 *     - cevaptan sonra, yazı kutusunun üstünde "Sonraki soru" etiketiyle aynı örnek sorular yine çip olarak durur
 *       (cevap beklerken ve klavye açıkken gizli)
 *     - dayanağı olan her cevabın içinde "📄 Dayandığı harcamalar (N) ›" satırı: dokununca alt sayfa (ModalBottomSheet)
 *       cevabın hesaplandığı harcamaları listeler; bir satıra dokunmak onEditExpense(id) ile düzenlemeyi açar
 *     - son cevabın dayanağı varsa "Sonraki soru" çiplerinin ilki "Bu nasıl hesaplandı?": soru göndermez, aynı alt sayfayı açar
 *     - karşılaştırma cevabında cümlenin altında iki çubuk (bu dönem dolu, karşılaştırılan taralı; Analiz ile aynı BarRow)
 *     - altta tek yuvarlak hap: yazı alanı ve içinde sağ uçta yuvarlak gönder butonu (yazı boşsa ya da cevap beklenirken
 *       gönder kapalı; klavyedeki "Gönder" tuşu da aynı işi yapar)
 *
 * Ne işe yarar:
 *   MVVM'deki "UI" katmanı. Sadece çizer; soruyu anlamaz, hesap yapmaz. Ne çizileceği AskUiState'ten gelir;
 *   gönderilince (yazıyla ya da çiple) onAsk(soru) ile sadece "bu soru soruldu" diye haber verir. Bu sayede
 *   aynı ekran sahte veriyle (testte) de gerçek veriyle de çalışır. Yazılmakta olan metin ekranda
 *   (rememberSaveable) durur; ViewModel'e gönderilmeden önce henüz kimseyi ilgilendirmiyor.
 *
 * İçindeki parçalar:
 *   - AskScreen         -> ekranın tamamı (dışarıdan çağrılan bu)
 *   - AssistantHeader   -> başlık + alt satır
 *   - EmptyHint         -> mesaj yokken gösterilen ipucu ve örnek soru çipleri
 *   - MessageBubble     -> tek bir balon (türe göre renk, hizalama ve içerik)
 *   - AskChip           -> tasarımdaki öneri çipi (EmptyHint ve SuggestionStrip kullanır)
 *   - SuggestionStrip   -> cevaptan sonra "Sonraki soru" çipleri (sığmayan alt satıra geçer; klavye açıkken gizli)
 *   - CompareBars       -> karşılaştırma cevabının altındaki iki çubuk
 *   - BasisRowButton    -> cevabın içindeki "Dayandığı harcamalar (N)" satırı
 *   - BasisSheet / BasisRow -> alt sayfa ve içindeki harcama satırları
 *   - ChatInput         -> alttaki yazı kutusu + gönder butonu
 *
 * Kullandığı dosyalar:
 *   - ui/ask/ChatMessage.kt -> AskUiState ve balon türleri
 *   - ui/ask/AnswerText.kt  -> answerText: cevap balonunun cümlesi (tutarlar maskedAmount'tan geçer)
 *   - ui/theme/Theme.kt     -> MaterialTheme.extraColors.text2
 *   - ui/components/AmountText.kt -> LocalAmountsHidden (gizliyken ekran okuyucu açıklaması), AmountText (alt sayfadaki tutarlar)
 *   - ui/components/ComparisonBars.kt -> BarRow, barAmountDescription: karşılaştırma çubukları (Analiz ile ortak)
 *   - ui/components/CategoryVisuals.kt -> CategoryIcon, categoryColor
 *   - data/ask/SpendingAnswer.kt  -> answer.basis: dayandığı harcamalar
 *   - res/values/strings.xml -> ask_... yazıları (örnek sorular, hatalar, placeholder)
 *   - res/values/strings_assistant.xml -> assistant_... yazıları (başlık, alt satır, "Sonraki soru")
 *   - material-icons-core    -> gönder ikonu (Icons.AutoMirrored.Filled.Send)
 *
 * Bu dosyayı kullananlar:
 *   - ui/ask/AskRoute.kt -> "ask" sekmesinde çizer; onAsk = askViewModel::ask
 *   - androidTest/.../ui/ask/AskScreenTest.kt -> ekranı sahte paketlerle dener
 */
package com.eren.smartexpense.ui.ask

import com.eren.smartexpense.ui.components.AppIcons
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.ask.SpendingAnswer
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.ui.components.AmountText
import com.eren.smartexpense.ui.components.BarRow
import com.eren.smartexpense.ui.components.CategoryIcon
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.components.barAmountDescription
import com.eren.smartexpense.ui.components.categoryColor
import com.eren.smartexpense.ui.theme.extraColors
import com.eren.smartexpense.ui.util.formatFullDate

// ExperimentalLayoutApi: WindowInsets.isImeVisible (klavye açık mı) ve FlowRow foundation'da "deneysel"
// işaretli; bilerek kullandığımızı bildiriyoruz, yoksa derleyici hata verir.
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AskScreen(
    uiState: AskUiState,
    onAsk: (String) -> Unit,
    modifier: Modifier = Modifier,
    // Dayandığı harcamalar listesinde bir satıra dokunulunca haber verir (AskRoute -> MainActivity düzenleme formunu açar).
    onEditExpense: (Long) -> Unit = {},
    // Harcama ekleme önerisi kartının düğmeleri. Karta numarasıyla haber verilir (birkaç kart olabilir).
    onConfirmSuggestion: (Long) -> Unit = {},
    onUndoSuggestion: (Long) -> Unit = {},
    // "Düzenle": formu bu taslakla dolu açmak için AskRoute -> MainActivity'ye iletilir.
    onEditSuggestion: (Long) -> Unit = {},
) {
    // Açık "Dayandığı harcamalar" alt sayfasının hangi mesaja ait olduğu (mesajın listedeki sırası); null = kapalı.
    // Harcama listesini değil sırayı saklıyoruz: Int rememberSaveable ile döndürmede kalır, liste kalmazdı.
    var basisMessageIndex by rememberSaveable { mutableStateOf<Int?>(null) }

    // Yazılmakta olan metin. rememberSaveable: telefon yan çevrilince (ekran yeniden kurulunca) metin silinmesin.
    var text by rememberSaveable { mutableStateOf("") }

    // LazyListState: listenin kaydırma durumu. Kodla istediğimiz satıra kaydırmak için elimizde tutuyoruz.
    val listState = rememberLazyListState()

    // isImeVisible: ekran klavyesi şu an açık mı. Klavye açılınca liste kısalır ve son balon klavyenin
    // arkasında kalabilir; bu değeri de anahtar yapıp klavye açılıp kapanınca yeniden kaydırıyoruz.
    val isKeyboardVisible = WindowInsets.isImeVisible

    // LaunchedEffect(anahtarlar): anahtarlardan biri değişince bloğu (coroutine olarak) çalıştırır. Mesaj listesi
    // değişince (yeni soru, "Düşünüyorum…" cevapla değişti) ya da klavye açılıp kapanınca son balona kaydır.
    // animateScrollToItem: oraya yumuşakça kaydırır.
    LaunchedEffect(uiState.messages, isKeyboardVisible) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    // Boş yazıyı ya da cevap beklerken yeni soruyu göndermeyiz. Gönder butonu ve klavyedeki "Gönder" tuşu
    // aynı fonksiyonu kullanır. Gönderilince yazı kutusu temizlenir.
    fun send() {
        val question = text.trim()
        if (question.isNotEmpty() && !uiState.isAsking) {
            onAsk(question)
            text = ""
        }
    }

    // Önerilen soruların metinleri. Metinler strings.xml'deki eski örnek sorulardır; çipe dokunmak o metni
    // AYNEN gönderir. Cevap beklerken gönderilmez (yoksa iki soru aynı anda çalışırdı).
    val suggestions = listOf(
        stringResource(R.string.ask_example_1),
        stringResource(R.string.ask_example_2),
        stringResource(R.string.ask_example_3),
    )
    fun sendSuggestion(question: String) {
        if (!uiState.isAsking) onAsk(question)
    }

    Scaffold(modifier = modifier) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                // consumeWindowInsets: "bu boşluğu zaten bıraktım" der; altındaki imePadding aynı alt boşluğu
                // (gezinme çubuğu) ikinci kez eklemesin.
                .consumeWindowInsets(innerPadding)
                // imePadding: ekran klavyesi açılınca altına klavye yüksekliği kadar boşluk koyar;
                // yazı kutusu klavyenin altında kalmaz.
                .imePadding(),
        ) {
            AssistantHeader()

            if (uiState.messages.isEmpty()) {
                // weight(1f): Column'da yazı kutusu dışında kalan bütün yüksekliği bu parça alır.
                EmptyHint(
                    suggestions = suggestions,
                    enabled = !uiState.isAsking,
                    onSuggestion = ::sendSuggestion,
                    modifier = Modifier.weight(1f),
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    // contentPadding: listenin İÇİNDE, ilk balonun üstüne ve son balonun altına 16dp boşluk
                    // (kenarlara da); kaydırırken balonlar bu boşlukla birlikte kayar. PaddingValues(16.dp): dört kenar.
                    contentPadding = PaddingValues(16.dp),
                    // spacedBy: balonlar arasına 8dp boşluk koyar. Arrangement: çocukların ana eksen
                    // (burada dikey) üzerindeki dizilişi.
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // itemsIndexed: items gibi, ayrıca her elemanın sırasını (index) da verir; hangi balonun
                    // alt sayfasını açacağımızı bu sıradan biliriz.
                    itemsIndexed(uiState.messages) { index, message ->
                        MessageBubble(
                            message,
                            onShowBasis = { basisMessageIndex = index },
                            onConfirmSuggestion = onConfirmSuggestion,
                            onUndoSuggestion = onUndoSuggestion,
                            onEditSuggestion = onEditSuggestion,
                        )
                    }
                }
                // Cevap beklenirken ya da klavye açıkken öneri şeridi gizlenir (tıklanamaz olurdu / klavyeyle
                // birlikte liste çok kısalırdı).
                if (!uiState.isAsking && !isKeyboardVisible) {
                    // Son mesaj dayanağı olan bir cevapsa şeridin ilk çipi "Bu nasıl hesaplandı?" olur.
                    // Bu çip Claude'a soru göndermez; son cevabın alt sayfasını açar.
                    val lastIndex = uiState.messages.lastIndex
                    val lastAnswer = uiState.messages.lastOrNull() as? ChatMessage.Answer
                    SuggestionStrip(
                        suggestions = suggestions,
                        onSuggestion = ::sendSuggestion,
                        onHowCalculated = if (lastAnswer != null && lastAnswer.answer.basis.isNotEmpty()) {
                            { basisMessageIndex = lastIndex }
                        } else {
                            null
                        },
                    )
                }
            }

            ChatInput(
                text = text,
                onTextChange = { text = it },
                canSend = text.isNotBlank() && !uiState.isAsking,
                onSend = ::send,
            )
        }
    }

    // Alt sayfa: açıksa ve o sıradaki mesaj hâlâ dayanağı olan bir cevapsa çizilir.
    val basis = (uiState.messages.getOrNull(basisMessageIndex ?: -1) as? ChatMessage.Answer)?.answer?.basis
    if (basis != null && basis.isNotEmpty()) {
        BasisSheet(
            basis = basis,
            onDismiss = { basisMessageIndex = null },
            onEdit = { id ->
                basisMessageIndex = null
                onEditExpense(id)
            },
        )
    }
}

// "Dayandığı harcamalar (N)" alt sayfası. ModalBottomSheet: ekranın altından yukarı çıkan, arkayı karartan
// sayfa (Material 3). Başlık + Harcamalar listesindeki gibi satırlar: ikon, mağaza, "kategori · tarih", sağda tutar.
// Satıra dokunmak sayfayı kapatır ve onEdit(id) ile o harcamanın düzenlemesini açtırır.
// LazyColumn: yüzlerce harcama olabilir; sadece görünenleri çizer. @OptIn: ModalBottomSheet "deneysel" işaretli.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BasisSheet(basis: List<Expense>, onDismiss: () -> Unit, onEdit: (Long) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            text = stringResource(R.string.assistant_basis_title, basis.size),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .semantics { heading() },
        )
        LazyColumn {
            items(basis, key = { it.id }) { expense ->
                BasisRow(expense, onClick = { onEdit(expense.id) })
            }
        }
    }
}

// Alt sayfadaki tek harcama satırı. Tutar AmountText ile çizilir: göz ikonuyla gizlenebilir ("•••• ₺",
// ekran okuyucu "Tutar gizli" der).
@Composable
private fun BasisRow(expense: Expense, onClick: () -> Unit) {
    val categoryName = stringResource(expense.category.labelRes)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClickLabel = stringResource(R.string.expenses_menu_edit), onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CategoryIcon(expense.category, size = 44.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(expense.storeName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(
                text = stringResource(R.string.assistant_basis_row_subtitle, categoryName, formatFullDate(expense.date)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.extraColors.text2,
            )
        }
        AmountText(
            amountInKurus = expense.amountInKurus,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}

// Başlık: "Asistan" ve altında asistanın ne yapabildiğini söyleyen satır (beklentiyi doğru kurar).
// Tasarımda başlıkta süs yok; yapay zekâ işareti sadece ekran okuyucu açıklamasında (MessageBubble) durur.
@Composable
private fun AssistantHeader() {
    Column(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)) {
        Text(
            text = stringResource(R.string.assistant_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            // heading(): ekran okuyucuya "bu bir başlık" der; kullanıcı başlıklar arasında atlayabilir.
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.assistant_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.extraColors.text2,
        )
    }
}

// Mesaj yokken ipucu: ne sorulabileceğini söyler ve örnek soruları dokunulabilir çip olarak gösterir.
// FlowRow: çocukları yan yana dizer, sığmayanı alt satıra atar.
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyHint(
    suggestions: List<String>,
    enabled: Boolean,
    onSuggestion: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Text(
            text = stringResource(R.string.ask_empty_hint),
            style = MaterialTheme.typography.bodyLarge,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (question in suggestions) {
                AskChip(text = question, onClick = { onSuggestion(question) }, enabled = enabled)
            }
        }
    }
}

// Cevaptan sonra yazı kutusunun üstünde duran "Sonraki soru" şeridi. FlowRow: çipler yan yana dizilir,
// sığmayan alt satıra geçer (mockup'taki gibi).
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SuggestionStrip(
    suggestions: List<String>,
    onSuggestion: (String) -> Unit,
    // null değilse ilk çip "Bu nasıl hesaplandı?" olur ve dokununca bu çağrılır (soru gönderilmez).
    onHowCalculated: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.assistant_next_question),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.extraColors.text2,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (onHowCalculated != null) {
                AskChip(text = stringResource(R.string.assistant_how_calculated), onClick = onHowCalculated)
            }
            for (question in suggestions) {
                AskChip(text = question, onClick = { onSuggestion(question) })
            }
        }
    }
}

// Tasarımdaki öneri çipi: surfaceVariant dolgulu, ince outlineVariant çerçeveli, 12dp yuvarlak köşeli, yarı kalın yazı.
// Material'ın SuggestionChip'i yalnız çerçeveli olduğu için kendimiz çiziyoruz. Surface(onClick = ...): dokunulabilir
// yüzey; enabled = false iken dokunulmaz (ekran okuyucuya da "kapalı" denir), görünüş de soluklaşır.
@Composable
private fun AskChip(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.5f),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

// Tek balon. Soru sağda: dolu ana renk (primary) zemin, onPrimary yazı, sağ alt köşe keskin (tasarımdaki gibi).
// Diğerleri (cevap, "Düşünüyorum…", hata) solda: surface zeminli, ince outlineVariant çerçeveli 24dp'lik kart.
// Satırın (Row) yatay dizilişi End ya da Start seçilir.
@Composable
private fun MessageBubble(
    message: ChatMessage,
    onShowBasis: () -> Unit,
    onConfirmSuggestion: (Long) -> Unit,
    onUndoSuggestion: (Long) -> Unit,
    onEditSuggestion: (Long) -> Unit,
) {
    val isQuestion = message is ChatMessage.Question
    val aiMarkerDescription = stringResource(R.string.assistant_ai_marker_description)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isQuestion) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = if (isQuestion) {
                RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 4.dp)
            } else {
                RoundedCornerShape(24.dp)
            },
            color = if (isQuestion) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            border = if (isQuestion) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            // widthIn(max = 320.dp): tasarımda balon ve cevap kartı ekranın yaklaşık 4/5 genişliğinde; daha uzun yazı alt satıra geçer.
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            if (message is ChatMessage.Question) {
                Text(
                    text = message.text,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                // Asistan kartı: içerik. Tasarımda ✨ görünmez; ama ekran okuyucu "Yapay zekâ cevabı" desin diye
                // 0 boyutlu, görünmeyen bir düğüme açıklama koyuyoruz. semantics(mergeDescendants = true):
                // o düğüm ve içerik tek duraktan okunur.
                Box(modifier = Modifier.padding(14.dp).semantics(mergeDescendants = true) {}) {
                    Spacer(Modifier.size(0.dp).semantics { contentDescription = aiMarkerDescription })
                    AssistantBubbleContent(message, onShowBasis, onConfirmSuggestion, onUndoSuggestion, onEditSuggestion)
                }
            }
        }
    }
}

// Asistan balonunun içeriği. when: balon türüne göre seçer. ChatMessage sealed olduğu için "else" yok;
// hepsini yazmak zorundayız (Question burada gelmez ama derleyici tüm türleri ister).
@Composable
private fun AssistantBubbleContent(
    message: ChatMessage,
    onShowBasis: () -> Unit,
    onConfirmSuggestion: (Long) -> Unit,
    onUndoSuggestion: (Long) -> Unit,
    onEditSuggestion: (Long) -> Unit,
) {
    when (message) {
        is ChatMessage.Question -> Text(text = message.text)

        is ChatMessage.ExpenseSuggestion -> ExpenseSuggestionCard(
            message = message,
            onConfirm = { onConfirmSuggestion(message.id) },
            onUndo = { onUndoSuggestion(message.id) },
            onEdit = { onEditSuggestion(message.id) },
        )

        ChatMessage.Thinking -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Belirsiz süreli küçük dönen halka: "çalışıyorum" göstergesi.
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Text(stringResource(R.string.ask_thinking), color = MaterialTheme.colorScheme.onSurface)
        }

        is ChatMessage.Answer -> {
            val text = answerText(message.answer)
            // Tutarlar gizliyken ekran okuyucu "nokta nokta" demesin: gizli tutar yazısını "Tutar gizli"
            // açıklamasıyla değiştirip contentDescription olarak veriyoruz. Görünen yazı aynı kalır.
            val hidden = LocalAmountsHidden.current
            val hiddenText = stringResource(R.string.amount_hidden)
            val hiddenDescription = stringResource(R.string.amount_hidden_description)
            val answer = message.answer
            // Column: cümle, (karşılaştırmada) iki çubuk, (dayanak varsa) "Dayandığı harcamalar" satırı alt alta.
            // Çubuk ve satır tam genişlik istediği için Column da fillMaxWidth; yalnız cümle olan cevapta gerek yok.
            val wide = answer is SpendingAnswer.Compare || answer.basis.isNotEmpty()
            Column(
                modifier = if (wide) Modifier.fillMaxWidth() else Modifier,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = text,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = if (hidden) {
                        Modifier.semantics { contentDescription = text.text.replace(hiddenText, hiddenDescription) }
                    } else {
                        Modifier
                    },
                )
                if (answer is SpendingAnswer.Compare) CompareBars(answer)
                if (answer.basis.isNotEmpty()) BasisRowButton(count = answer.basis.size, onClick = onShowBasis)
            }
        }

        is ChatMessage.Error -> Text(
            text = stringResource(message.messageRes),
            color = MaterialTheme.colorScheme.error,
        )
    }
}

// "Şunu kaydedeyim mi?" kartı. Üstte başlık, ortada harcamanın özeti (dayanak satırıyla aynı görünüm:
// kategori simgesi, mağaza, "kategori · tarih", tutar), altta kartın aşamasına göre düğmeler:
//   Pending -> Kaydet / Düzenle   Saving -> "Kaydediliyor…"   Saved -> "Kaydedildi" + Geri al   Undone -> "Geri alındı"
// Hiçbir şey burada kaydedilmez; ekran yalnızca "bastı" diye haber verir, işi ViewModel yapar.
@Composable
private fun ExpenseSuggestionCard(
    message: ChatMessage.ExpenseSuggestion,
    onConfirm: () -> Unit,
    onUndo: () -> Unit,
    onEdit: () -> Unit,
) {
    val draft = message.draft
    val categoryName = stringResource(draft.category.labelRes)
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.assistant_suggestion_title),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CategoryIcon(draft.category, size = 44.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(draft.storeName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    text = stringResource(R.string.assistant_basis_row_subtitle, categoryName, formatFullDate(draft.date)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.extraColors.text2,
                )
            }
            AmountText(
                amountInKurus = draft.amountInKurus,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
            )
        }
        when (message.status) {
            SuggestionStatus.Pending -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onConfirm, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.assistant_suggestion_save))
                }
                OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.assistant_suggestion_edit))
                }
            }

            SuggestionStatus.Saving -> Text(
                text = stringResource(R.string.assistant_suggestion_saving),
                color = MaterialTheme.extraColors.text2,
            )

            is SuggestionStatus.Saved -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.assistant_suggestion_saved),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                TextButton(onClick = onUndo) { Text(stringResource(R.string.assistant_suggestion_undo)) }
            }

            SuggestionStatus.Undone -> Text(
                text = stringResource(R.string.assistant_suggestion_undone),
                color = MaterialTheme.extraColors.text2,
            )

            // Düzenle'ye basıldı: iş forma devredildi. Düz yazı, düğme yok (kartın Kaydet'i ikinci kayıt yapardı).
            SuggestionStatus.HandedOff -> Text(
                text = stringResource(R.string.assistant_suggestion_handed_off),
                color = MaterialTheme.extraColors.text2,
            )
        }
    }
}

// Karşılaştırma cevabının cümlesinin altındaki iki çubuk (Analiz ekranındakiyle aynı BarRow): üstte bu dönem
// (dolu), altta karşılaştırılan dönem (taralı). İkisi aynı ölçekte (büyük tutar = tam genişlik) çizilir.
// Dolu çubuğun rengi: sorguda kategori varsa o kategorinin rengi, yoksa ana renk. Taralı çubuk Analiz'deki gibi gri.
@Composable
private fun CompareBars(answer: SpendingAnswer.Compare) {
    val query = answer.query
    val currentLabel = barPeriodLabel(query.from, query.to)
    val previousLabel = barPeriodLabel(query.compareFrom, query.compareTo)
    val maxValue = maxOf(answer.amountInKurus, answer.compareAmountInKurus, 1L)
    // Etiket sütununun genişliği: iki etiketten UZUN olanın ölçülen genişliği + 12dp boşluk (tasarımdaki gibi
    // çubuk etiketin hemen ardından başlar). İki satır aynı genişliği alır, böylece çubuklar aynı noktadan başlar
    // ve ortak ölçekte kalır. rememberTextMeasurer: yazıyı çizmeden önce kaç piksel tutacağını ölçer.
    // En fazla 96dp: uzun tarih aralığı etiketi çubuğu ezmesin, iki satıra sarsın.
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.bodySmall
    val density = LocalDensity.current
    val labelWidth = with(density) {
        val widest = maxOf(
            measurer.measure(currentLabel, labelStyle).size.width,
            measurer.measure(previousLabel, labelStyle).size.width,
        )
        (widest.toDp() + 12.dp).coerceIn(36.dp, 96.dp)
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BarRow(
            label = currentLabel,
            description = stringResource(
                R.string.assistant_bar_description, currentLabel, barAmountDescription(answer.amountInKurus),
            ),
            value = answer.amountInKurus,
            maxValue = maxValue,
            color = query.category?.let { categoryColor(it) } ?: MaterialTheme.colorScheme.primary,
            hatched = false,
            labelWidth = labelWidth,
        )
        BarRow(
            label = previousLabel,
            description = stringResource(
                R.string.assistant_bar_description, previousLabel, barAmountDescription(answer.compareAmountInKurus),
            ),
            value = answer.compareAmountInKurus,
            maxValue = maxValue,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            hatched = true,
            labelWidth = labelWidth,
        )
    }
}

// Cevabın içindeki "📄 Dayandığı harcamalar (N)  ›" satırı: surfaceVariant zeminli, tam genişlikte, yuvarlak köşeli.
// Surface(onClick = ...): dokunulabilir yüzey; en az 48dp yüksek. Emoji ve › süs olduğu için ekran okuyucudan gizlenir.
@Composable
private fun BasisRowButton(count: Int, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(AppIcons.Document, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                text = stringResource(R.string.assistant_basis_title, count),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text("›", style = MaterialTheme.typography.titleLarge, modifier = Modifier.clearAndSetSemantics {})
        }
    }
}

// Alttaki yazı kutusu ve gönder butonu. Metni kendisi tutmaz (state hoisting): metin AskScreen'de durur.
// 48dp'lik yuvarlak gönder butonu: parmakla rahat basılır; ekranda başka düğme olmadığı için üst üste binme yok.
@Composable
private fun ChatInput(
    text: String,
    onTextChange: (String) -> Unit,
    canSend: Boolean,
    onSend: () -> Unit,
) {
    // Tek yuvarlak hap: yazı alanı ve gönder butonu aynı çerçevenin içinde (trailingIcon = alanın sağ ucu).
    OutlinedTextField(
        value = text,
        onValueChange = onTextChange,
        placeholder = { Text(stringResource(R.string.assistant_input_placeholder)) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = CircleShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        // KeyboardOptions: klavyenin görünümü. imeAction = Send: Enter tuşunun yerinde "Gönder" simgesi çıkar.
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
        // KeyboardActions: o tuşa basılınca ne olacağı. onSend: butonla aynı gönderme işlemi.
        keyboardActions = KeyboardActions(onSend = { onSend() }),
        trailingIcon = {
            // Tasarımda gönder butonu yazı boşken de ana renkli. Kapalıyken (enabled = false) dokunulmaz ama
            // renkleri açıkla aynı verilir (disabledContainerColor / disabledContentColor).
            FilledIconButton(
                onClick = onSend,
                enabled = canSend,
                modifier = Modifier.padding(end = 4.dp).size(48.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    disabledContainerColor = MaterialTheme.colorScheme.primary,
                    disabledContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = stringResource(R.string.ask_send_description),
                )
            }
        },
    )
}
