/*
 * AskScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Asistan (soru sorma) ekranını çizer:
 *     - üstte "Asistan ✨" başlığı ve altında "Rakamları kayıtlarından hesaplarım" satırı
 *       (geri oku yok: bu bir alt sekme, sistemin geri tuşu zaten çalışıyor)
 *     - ortada balonlar: kullanıcının soruları sağda (primaryContainer), asistanın cevapları, "Düşünüyorum…"
 *       ve hata mesajları solda (aiContainer, başında ✨ işareti; hata yazısı kırmızı)
 *     - cevaptaki tutarlar kalın yazılır (AnswerText.kt); tutarlar göz ikonuyla gizlenebilir
 *     - henüz hiç mesaj yokken kısa bir ipucu ve TIKLANABİLİR örnek sorular (çip): çipe dokunmak
 *       o soruyu aynen gönderir
 *     - cevaptan sonra, yazı kutusunun üstünde "Sonraki soru" etiketiyle aynı örnek sorular yine çip olarak durur
 *       (cevap beklerken ve klavye açıkken gizli)
 *     - altta yuvarlak köşeli yazı kutusu ve yuvarlak gönder butonu (yazı boşsa ya da cevap beklenirken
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
 *   - SuggestionStrip   -> cevaptan sonra "Sonraki soru" çipleri (sığmayan alt satıra geçer; klavye açıkken gizli)
 *   - ChatInput         -> alttaki yazı kutusu + gönder butonu
 *
 * Kullandığı dosyalar:
 *   - ui/ask/ChatMessage.kt -> AskUiState ve balon türleri
 *   - ui/ask/AnswerText.kt  -> answerText: cevap balonunun cümlesi (tutarlar maskedAmount'tan geçer)
 *   - ui/theme/Theme.kt     -> MaterialTheme.extraColors.ai / aiContainer / text2
 *   - ui/components/AmountText.kt -> LocalAmountsHidden (gizliyken ekran okuyucu açıklaması)
 *   - res/values/strings.xml -> ask_... yazıları (örnek sorular, hatalar, placeholder)
 *   - res/values/strings_assistant.xml -> assistant_... yazıları (başlık, alt satır, "Sonraki soru")
 *   - material-icons-core    -> gönder ikonu (Icons.AutoMirrored.Filled.Send)
 *
 * Bu dosyayı kullananlar:
 *   - ui/ask/AskRoute.kt -> "ask" sekmesinde çizer; onAsk = askViewModel::ask
 *   - androidTest/.../ui/ask/AskScreenTest.kt -> ekranı sahte paketlerle dener
 */
package com.eren.smartexpense.ui.ask

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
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
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.theme.extraColors

// ExperimentalLayoutApi: WindowInsets.isImeVisible (klavye açık mı) ve FlowRow foundation'da "deneysel"
// işaretli; bilerek kullandığımızı bildiriyoruz, yoksa derleyici hata verir.
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AskScreen(
    uiState: AskUiState,
    onAsk: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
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
                    items(uiState.messages) { message ->
                        MessageBubble(message)
                    }
                }
                // Cevap beklenirken ya da klavye açıkken öneri şeridi gizlenir (tıklanamaz olurdu / klavyeyle
                // birlikte liste çok kısalırdı).
                if (!uiState.isAsking && !isKeyboardVisible) {
                    SuggestionStrip(suggestions = suggestions, onSuggestion = ::sendSuggestion)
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
}

// Başlık: "Asistan ✨" ve altında asistanın ne yapabildiğini söyleyen satır (beklentiyi doğru kurar).
@Composable
private fun AssistantHeader() {
    Column(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.assistant_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                // heading(): ekran okuyucuya "bu bir başlık" der; kullanıcı başlıklar arasında atlayabilir.
                modifier = Modifier.semantics { heading() },
            )
            // ✨ süs olduğu için ekran okuyucu "Asistan" başlığını okuyup bunu atlasın.
            Text(
                text = "✨",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.extraColors.ai,
                // clearAndSetSemantics {}: bu düğümün anlamını siler; ekran okuyucu ✨ süsünü atlar.
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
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
                SuggestionChip(
                    onClick = { onSuggestion(question) },
                    enabled = enabled,
                    label = { Text(question) },
                )
            }
        }
    }
}

// Cevaptan sonra yazı kutusunun üstünde duran "Sonraki soru" şeridi. FlowRow: çipler yan yana dizilir,
// sığmayan alt satıra geçer (mockup'taki gibi).
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SuggestionStrip(suggestions: List<String>, onSuggestion: (String) -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(R.string.assistant_next_question),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.extraColors.text2,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (question in suggestions) {
                SuggestionChip(onClick = { onSuggestion(question) }, label = { Text(question) })
            }
        }
    }
}

// Tek balon. Soru sağda (primaryContainer), diğerleri solda (aiContainer + ✨) durur: satırın (Row)
// yatay dizilişi End ya da Start seçilir.
@Composable
private fun MessageBubble(message: ChatMessage) {
    val isQuestion = message is ChatMessage.Question
    val aiMarkerDescription = stringResource(R.string.assistant_ai_marker_description)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isQuestion) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isQuestion) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.extraColors.aiContainer
            },
            // widthIn(max): balon çok uzun yazıda bile ekranın karşı kenarına kadar uzamasın.
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            if (message is ChatMessage.Question) {
                Text(
                    text = message.text,
                    modifier = Modifier.padding(12.dp),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            } else {
                // Asistan balonu: solda ✨ işareti, yanında içerik. Soru dışındaki her balon yapay zekânın sesi.
                // semantics(mergeDescendants = true): ✨ ve içerik tek düğümde birleşir; ekran okuyucu balon başına
                // tek duraktan "Yapay zekâ cevabı, ..." diye okur.
                Row(
                    modifier = Modifier.padding(12.dp).semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "✨",
                        color = MaterialTheme.extraColors.ai,
                        modifier = Modifier.semantics { contentDescription = aiMarkerDescription },
                    )
                    AssistantBubbleContent(message)
                }
            }
        }
    }
}

// Asistan balonunun içeriği. when: balon türüne göre seçer. ChatMessage sealed olduğu için "else" yok;
// hepsini yazmak zorundayız (Question burada gelmez ama derleyici tüm türleri ister).
@Composable
private fun AssistantBubbleContent(message: ChatMessage) {
    when (message) {
        is ChatMessage.Question -> Text(text = message.text)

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
            Text(
                text = text,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = if (hidden) {
                    Modifier.semantics { contentDescription = text.text.replace(hiddenText, hiddenDescription) }
                } else {
                    Modifier
                },
            )
        }

        is ChatMessage.Error -> Text(
            text = stringResource(message.messageRes),
            color = MaterialTheme.colorScheme.error,
        )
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            placeholder = { Text(stringResource(R.string.ask_input_placeholder)) },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(28.dp),
            // KeyboardOptions: klavyenin görünümü. imeAction = Send: Enter tuşunun yerinde "Gönder" simgesi çıkar.
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            // KeyboardActions: o tuşa basılınca ne olacağı. onSend: butonla aynı gönderme işlemi.
            keyboardActions = KeyboardActions(onSend = { onSend() }),
        )
        // FilledIconButton: dolu (primary renkli) yuvarlak ikon butonu. enabled = false: buton soluk görünür ve dokunulmaz.
        FilledIconButton(onClick = onSend, enabled = canSend, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = stringResource(R.string.ask_send_description),
            )
        }
    }
}
