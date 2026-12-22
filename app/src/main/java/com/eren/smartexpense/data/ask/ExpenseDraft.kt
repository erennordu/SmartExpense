/*
 * ExpenseDraft.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Asistana "dün Migros'a 250 TL ekle" denince Claude'un verdiği sorguyu KAYDA HAZIR bir taslağa çevirir:
 *     ExpenseDraft      -> öneri kartında gösterilecek ve kaydedilecek harcama bilgileri
 *     DraftResult       -> sonuç: Ready (taslak hazır) ya da NeedsDetails (eksik ya da saçma, kart çıkmasın)
 *     buildExpenseDraft -> doğrulama kurallarını uygulayan fonksiyon
 *     toExpense         -> taslağı veritabanına yazılacak Expense'e çevirir
 *
 * Ne işe yarar:
 *   Claude yanılabilir: tutarı unutur, yarını bugün sanar. Bu dosya "Claude yorumlar, kontrolü kod yapar"
 *   kuralının kendisi: tutar yoksa, mağaza boşsa ya da tarih gelecekteyse kart hiç çıkmaz, kullanıcıya
 *   "tutarı yazar mısın?" denir. Taslak hazırsa AskViewModel onu hemen kaydeder; kartta "Geri al" çıkar.
 *
 * Kullandığı dosyalar:
 *   - data/ask/SpendingQuery.kt -> Claude'un sorgusu (ADD_EXPENSE türü ve tutar, not, netleştirme alanları)
 *   - data/model/Category.kt    -> taslağın kategorisi
 *   - data/model/Expense.kt     -> toExpense'in ürettiği kayıt tipi
 *
 * Bu dosyayı kullananlar:
 *   - ui/ask/AskViewModel.kt   -> ADD_EXPENSE gelince buildExpenseDraft'ı çağırır, Ready ise öneri balonu ekler
 *   - ui/ask/ChatMessage.kt    -> öneri balonu ExpenseDraft taşır
 *   - ui/ask/AskScreen.kt      -> kartta taslağın alanlarını gösterir
 *   - test/.../data/ask/ExpenseDraftTest.kt -> birim testleri
 */
package com.eren.smartexpense.data.ask

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import java.io.Serializable
import java.time.LocalDate

/**
 * Kaydedilmeye hazır harcama önerisi. data class: yalnızca veri taşır, == ile içerik karşılaştırılır.
 * Expense'ten farkı: id yok (henüz kaydedilmedi) ve fromReceipt gibi alanlar yok.
 */
data class ExpenseDraft(
    val storeName: String,
    val amountInKurus: Long,
    val date: LocalDate,
    val category: Category,
    val note: String?,
) : Serializable // bayta çevrilebilir: sohbet saklanırken gerekir (ui/ask/ChatSaver.kt)

/**
 * Doğrulamanın sonucu. sealed interface: yalnızca bu iki tür var, "when" ile ikisini de işlemek zorundayız.
 */
sealed interface DraftResult {
    data class Ready(val draft: ExpenseDraft) : DraftResult

    // data object: bilgi taşımayan, tek örnekli tür. "Eksik ya da geçersiz; kullanıcıya soralım."
    data object NeedsDetails : DraftResult
}

/**
 * Sorguyu doğrular. Kurallar:
 *   - tür ADD_EXPENSE olmalı, needsClarification false olmalı;
 *   - tutar dolu (parser zaten > 0 olanı verir) ve mağaza boş olmamalı;
 *   - tarih: belirtilmediyse bugün; bugünden SONRA olamaz (yarın, gelecek ay reddedilir);
 *   - kategori belirtilmediyse OTHER.
 */
fun buildExpenseDraft(query: SpendingQuery, today: LocalDate): DraftResult {
    if (query.type != QueryType.ADD_EXPENSE || query.needsClarification) return DraftResult.NeedsDetails

    // ?: return ... -> soldaki null ise fonksiyondan hemen çık.
    val amount = query.amountInKurus ?: return DraftResult.NeedsDetails
    val store = query.store?.trim()?.takeIf { it.isNotEmpty() } ?: return DraftResult.NeedsDetails

    val date = query.from ?: today
    // isAfter: "bundan sonra mı?". Bugünün kendisi serbest.
    if (date.isAfter(today)) return DraftResult.NeedsDetails

    return DraftResult.Ready(
        ExpenseDraft(
            storeName = store,
            amountInKurus = amount,
            date = date,
            category = query.category ?: Category.OTHER,
            note = query.note,
        )
    )
}

/** Taslağı veritabanına yazılacak Expense'e çevirir. id = 0: Room kaydederken numarayı kendisi verir. */
fun ExpenseDraft.toExpense(): Expense = Expense(
    storeName = storeName,
    amountInKurus = amountInKurus,
    date = date,
    category = category,
    note = note,
    fromReceipt = false,
    subscriptionId = null,
)
