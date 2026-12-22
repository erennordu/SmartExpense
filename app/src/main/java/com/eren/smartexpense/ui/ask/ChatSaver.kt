/*
 * ChatSaver.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Sohbetteki balonları baytlara çevirir (encodeChat) ve baytlardan geri okur (decodeChat).
 *
 * Ne işe yarar:
 *   Sohbet yalnızca hafızada dursaydı uygulama kapanınca silinirdi (bazı telefonlar pil için uygulamayı ana ekrana
 *   dönülür dönülmez kapatır). ChatMemory her değişiklikte sohbeti uygulamanın kendi klasöründeki küçük bir dosyaya
 *   yazar; uygulama nasıl kapanırsa kapansın açılınca geri gelir. Kullanıcı "Temizle"ye ya da Ayarlar > "Tüm verileri
 *   sil"e basınca dosya da silinir. Dosya telefondan çıkmaz: başka uygulama okuyamaz, buluta yedeklenmez.
 *
 * Kullandığı dosyalar:
 *   - ui/ask/ChatMessage.kt -> çevrilen balon türleri
 *   - java.io (hazır)       -> Serializable işaretli nesneyi bayta çeviren ObjectOutputStream / ObjectInputStream
 *
 * Bu dosyayı kullananlar:
 *   - ui/ask/AskViewModel.kt -> her değişiklikte encodeChat, ilk açılışta decodeChat
 *   - AppContainer.kt        -> tek ChatMemory'yi tutar (dosyanın yerini de o söyler)
 *   - MainViewModel.kt       -> Tüm verileri sil: clear()
 *   - test/.../ui/ask/ChatSaverTest.kt
 */
package com.eren.smartexpense.ui.ask

import com.eren.smartexpense.R
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

// Dosya durmadan büyümesin; sığmazsa en eski mesajlar atılır.
internal const val MAX_CHAT_BYTES = 200_000

// Sohbetin diskteki kopyası. Tek örneği AppContainer'dadır. file = null: yalnızca hafızada tutar (testler için).
class ChatMemory(private val file: File? = null) {
    private val _cleared = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    // "Sohbet silindi" haberi: Ayarlar'dan silinince açık duran AskViewModel de ekrandaki sohbeti boşaltsın.
    val cleared: SharedFlow<Unit> = _cleared.asSharedFlow()

    // runCatching: disk dolu ya da dosya okunamazsa uygulama çökmesin; en kötü ihtimalle sohbet hatırlanmaz.
    var bytes: ByteArray? = runCatching { file?.takeIf { it.exists() }?.readBytes() }.getOrNull()
        set(value) {
            field = value
            val target = file ?: return
            runCatching {
                if (value == null) {
                    target.delete()
                } else {
                    // Önce geçici dosyaya yazıp sonra adını değiştiriyoruz: yazarken uygulama kapanırsa eski kayıt bozulmaz.
                    val temp = File(target.path + ".tmp")
                    temp.writeBytes(value)
                    temp.renameTo(target)
                }
            }
        }

    fun clear() {
        bytes = null
        _cleared.tryEmit(Unit)
    }
}

internal fun encodeChat(messages: List<ChatMessage>): ByteArray {
    var kept = messages
    var bytes = toBytes(kept)
    // Sığmıyorsa en eski yarıyı at, tekrar dene.
    while (bytes.size > MAX_CHAT_BYTES && kept.isNotEmpty()) {
        kept = kept.drop((kept.size + 1) / 2)
        bytes = toBytes(kept)
    }
    return bytes
}

internal fun decodeChat(bytes: ByteArray?): List<ChatMessage> {
    if (bytes == null) return emptyList()
    // runCatching: uygulama güncellenip balon türleri değiştiyse eski kayıt okunamaz; çökmek yerine boş sohbetle başla.
    val messages = runCatching {
        ObjectInputStream(ByteArrayInputStream(bytes)).use { it.readObject() as List<*> }.map { it as ChatMessage }
    }.getOrDefault(emptyList())
    return messages.mapNotNull { message ->
        when {
            // Cevap beklerken kapandıysa cevap artık gelmez. Error'daki metin numarası da sürümler arasında değişebilir.
            message is ChatMessage.Thinking || message is ChatMessage.Error -> ChatMessage.Error(R.string.ask_error_unavailable)
            // Kaydedildi mi bilmiyoruz; düğmeli geri getirirsek aynı kayıt iki kez yazılabilir.
            message is ChatMessage.Suggestion && message.status == SuggestionStatus.Saving -> null
            else -> message
        }
    }
}

// ArrayList: hazır ve Serializable bir liste; Kotlin'in ara listelerinin hepsi öyle değildir.
private fun toBytes(messages: List<ChatMessage>): ByteArray =
    ByteArrayOutputStream().also { out -> ObjectOutputStream(out).use { it.writeObject(ArrayList(messages)) } }.toByteArray()
