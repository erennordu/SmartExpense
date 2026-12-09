/*
 * AskScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Soru sorma (sohbet) ekranını çizer:
 *     - üstte "Soru sor" başlıklı çubuk ve geri oku
 *     - ortada balonlar: kullanıcının soruları sağda (primaryContainer), cevaplar ve hatalar solda
 *       (surfaceVariant; hata yazısı kırmızı), cevap beklerken küçük dönen halka + "Düşünüyorum…"
 *     - henüz hiç mesaj yokken 3 örnek soruyla kısa bir ipucu
 *     - altta yazı kutusu ve gönder butonu (yazı boşsa ya da cevap beklenirken gönder kapalı;
 *       klavyedeki "Gönder" tuşu da aynı işi yapar)
 *
 * Ne işe yarar:
 *   MVVM'deki "UI" katmanı. Sadece çizer; soruyu anlamaz, hesap yapmaz. Ne çizileceği AskUiState'ten gelir;
 *   gönderilince onAsk(soru) ile sadece "bu soru soruldu" diye haber verir. Bu sayede aynı ekran sahte
 *   veriyle (testte) de gerçek veriyle de çalışır. Yazılmakta olan metin ekranda (rememberSaveable) durur;
 *   ViewModel'e gönderilmeden önce henüz kimseyi ilgilendirmiyor.
 *
 * İçindeki parçalar:
 *   - AskScreen   -> ekranın tamamı (dışarıdan çağrılan bu)
 *   - EmptyHint   -> mesaj yokken gösterilen ipucu ve örnek sorular
 *   - MessageBubble -> tek bir balon (türe göre renk, hizalama ve içerik)
 *   - ChatInput   -> alttaki yazı kutusu + gönder butonu
 *
 * Kullandığı dosyalar:
 *   - ui/ask/ChatMessage.kt -> AskUiState ve balon türleri
 *   - ui/ask/AnswerText.kt  -> answerText: cevap balonunun cümlesi
 *   - res/values/strings.xml -> ask_... yazıları
 *   - material-icons-core    -> geri oku ve gönder ikonu (Icons.AutoMirrored.Filled...)
 *
 * Bu dosyayı kullananlar:
 *   - ui/ask/AskRoute.kt -> "ask" sekmesinde çizer; onAsk = askViewModel::ask, onBack = sistemin geri tuşu (ana sayfaya döner)
 *   - androidTest/.../ui/ask/AskScreenTest.kt -> ekranı sahte paketlerle dener
 */
package com.eren.smartexpense.ui.ask

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R

// @OptIn(ExperimentalMaterial3Api::class): TopAppBar Material 3'te "deneysel" işaretli.
// Bunu bilerek kullandığımızı söylüyoruz; yoksa derleyici hata verir.
// ExperimentalLayoutApi: WindowInsets.isImeVisible (klavye açık mı) foundation'da "deneysel" işaretli;
// aynı şekilde bilerek kullandığımızı bildiriyoruz.
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AskScreen(
    uiState: AskUiState,
    onAsk: (String) -> Unit,
    onBack: () -> Unit,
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

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.ask_title)) },
                navigationIcon = {
                    // AutoMirrored: sağdan sola yazılan dillerde ok kendiliğinden döner.
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.ask_back_description),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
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
            if (uiState.messages.isEmpty()) {
                // weight(1f): Column'da yazı kutusu dışında kalan bütün yüksekliği bu parça alır.
                EmptyHint(modifier = Modifier.weight(1f))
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

// Mesaj yokken ipucu: ne sorulabileceğini 3 örnekle gösterir.
@Composable
private fun EmptyHint(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.ask_empty_hint),
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.size(12.dp))
        Text(stringResource(R.string.ask_example_1), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.size(8.dp))
        Text(stringResource(R.string.ask_example_2), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.size(8.dp))
        Text(stringResource(R.string.ask_example_3), style = MaterialTheme.typography.bodyMedium)
    }
}

// Tek balon. Soru sağda, diğerleri solda durur: satırın (Row) yatay dizilişi End ya da Start seçilir.
@Composable
private fun MessageBubble(message: ChatMessage) {
    val isQuestion = message is ChatMessage.Question
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isQuestion) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isQuestion) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            // widthIn(max): balon çok uzun yazıda bile ekranın karşı kenarına kadar uzamasın.
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            // when: balon türüne göre içeriği seçer. ChatMessage sealed olduğu için "else" yok; hepsini yazmak zorundayız.
            when (message) {
                is ChatMessage.Question -> Text(
                    text = message.text,
                    modifier = Modifier.padding(12.dp),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )

                ChatMessage.Thinking -> Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Belirsiz süreli küçük dönen halka: "çalışıyorum" göstergesi.
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(stringResource(R.string.ask_thinking))
                }

                is ChatMessage.Answer -> Text(
                    text = answerText(message.answer),
                    modifier = Modifier.padding(12.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                is ChatMessage.Error -> Text(
                    text = stringResource(message.messageRes),
                    modifier = Modifier.padding(12.dp),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

// Alttaki yazı kutusu ve gönder butonu. Metni kendisi tutmaz (state hoisting): metin AskScreen'de durur.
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
            // KeyboardOptions: klavyenin görünümü. imeAction = Send: Enter tuşunun yerinde "Gönder" simgesi çıkar.
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            // KeyboardActions: o tuşa basılınca ne olacağı. onSend: butonla aynı gönderme işlemi.
            keyboardActions = KeyboardActions(onSend = { onSend() }),
        )
        // enabled = false: buton soluk görünür ve dokunulmaz.
        IconButton(onClick = onSend, enabled = canSend) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = stringResource(R.string.ask_send_description),
            )
        }
    }
}
