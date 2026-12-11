/*
 * ChatMessage.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Soru ekranındaki sohbetin "verisini" tarif eder:
 *     ChatMessage -> tek bir balonun türü (Question, Thinking, Answer, ExpenseSuggestion, Error)
 *     SuggestionStatus -> harcama öneri kartının aşaması (Pending, Saving, Saved, Undone, HandedOff)
 *     AskUiState  -> ekranın tek paketi: balonların listesi + şu an bir soru cevaplanıyor mu
 *
 * Ne işe yarar:
 *   AskViewModel bu paketi üretir, AskScreen sadece okuyup çizer. Her balon türü ayrı bir tip olduğu için
 *   ekran hangi balonu nasıl çizeceğini "when" ile seçer; unutulan tür derleme hatası verir.
 *   Cevap burada hazır cümle olarak DEĞİL, hesaplanmış SpendingAnswer olarak durur: cümleye çevirmek
 *   ekranın işi (strings.xml'den, telefonun diline göre). Hata da yazı değil, strings.xml kaynak numarası taşır.
 *
 * Kullandığı dosyalar:
 *   - data/ask/SpendingAnswer.kt -> Answer balonunun taşıdığı hesaplanmış cevap
 *
 * Bu dosyayı kullananlar:
 *   - ui/ask/AskViewModel.kt -> listeyi üretir ve günceller
 *   - ui/ask/AskScreen.kt    -> listeyi balon balon çizer
 *   - androidTest/.../ui/ask/AskScreenTest.kt -> ekranı elle kurulmuş paketlerle dener
 */
package com.eren.smartexpense.ui.ask

import androidx.annotation.StringRes
import com.eren.smartexpense.data.ask.ExpenseDraft
import com.eren.smartexpense.data.ask.SpendingAnswer

/**
 * Sohbetteki tek bir balon. sealed interface: olası türler bu dosyada kapalı bir listedir; ekranda
 * "when" ile hepsini işlediğimizi derleyici denetler. Yeni tür eklenip çizimi unutulursa derlenmez.
 */
sealed interface ChatMessage {
    // data class: bilgi taşıyan tür (== ile içerik karşılaştırılır). Kullanıcının yazdığı soru; sağda görünür.
    data class Question(val text: String) : ChatMessage

    // data object: bilgi taşımayan, tek örneği olan tür. "Düşünüyorum…" balonu; cevap gelince yerini alır.
    data object Thinking : ChatMessage

    // Hesaplanmış cevap. Cümleye çevirme AnswerText.kt'de yapılır.
    data class Answer(val answer: SpendingAnswer) : ChatMessage

    // Harcama ekleme önerisi: "Şunu kaydedeyim mi?" kartı. id: bu kartı sohbette bulmak için (aynı anda
    // birkaç kart olabilir). status: kartın hangi aşamada olduğu (aşağıda SuggestionStatus).
    data class ExpenseSuggestion(
        val id: Long,
        val draft: ExpenseDraft,
        val status: SuggestionStatus = SuggestionStatus.Pending,
    ) : ChatMessage

    // @StringRes: bu Int'in bir strings.xml kaynağının numarası olduğunu işaretler (rastgele sayı değil).
    data class Error(@StringRes val messageRes: Int) : ChatMessage
}

/**
 * Öneri kartının aşaması. Düğmeler buna göre değişir:
 *   Pending -> Kaydet / Düzenle    Saving -> kayıt sürüyor (tekrar basış yok sayılır)
 *   Saved   -> "Kaydedildi" + Geri al (expenseId: Geri al'ın hangi kaydı sileceği)
 *   Undone  -> "Geri alındı"
 *   HandedOff -> "Düzenle"ye basıldı, iş harcama formuna devredildi; kart düz yazıdır, düğmesi yok
 *                (yoksa formda kaydedip geri dönünce karttaki Kaydet aynı harcamayı ikinci kez yazardı)
 */
sealed interface SuggestionStatus {
    data object Pending : SuggestionStatus
    data object Saving : SuggestionStatus
    data class Saved(val expenseId: Long) : SuggestionStatus
    data object Undone : SuggestionStatus
    data object HandedOff : SuggestionStatus
}

/**
 * Ekranın tek paketi. messages: üstten alta sohbet sırası. isAsking: bir soru cevaplanırken true;
 * bu sırada gönder butonu kapanır, yeni soru sorulamaz.
 */
data class AskUiState(
    val messages: List<ChatMessage> = emptyList(),
    val isAsking: Boolean = false,
)
