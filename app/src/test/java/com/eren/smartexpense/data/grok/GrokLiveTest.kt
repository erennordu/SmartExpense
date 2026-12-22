/*
 * GrokLiveTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Örnek cümleleri GERÇEK Grok'a gönderir; kaçını doğru anladığını ve cevapların ne kadar sürdüğünü yazar. LIVE_RECEIPTS=klasör verilirse
 *   o klasördeki .jpg fişleri de okutur. Ücretlidir!
 *   Bu yüzden normalde atlanır; yalnızca LIVE_AI=1 ortam değişkeni verilirse çalışır.
 *
 * Ne işe yarar:
 *   Talimatımızın Türkçe cümlelerde yeterli olup olmadığını ve bir cümlenin gerçekte kaça mal olduğunu gösterir.
 *   Cümleler uydurmadır, kullanıcının gerçek harcamaları gönderilmez.
 *
 * Kullandığı dosyalar:
 *   - main/.../data/grok/GrokQuestionParser.kt, GrokReceiptScanner.kt, GrokClient.kt -> denenen kod
 *   - main/.../data/ask/ExpenseDraft.kt, PaymentDraft.kt      -> doğru kayıt çıktığını, eksik bilgide kart çıkmadığını kontrol eder
 *
 * Bu dosyayı kullanan:
 *   - Uygulama kullanmıyor. LIVE_AI=1 ./gradlew testDebugUnitTest --tests '*GrokLiveTest' --rerun -i
 */
package com.eren.smartexpense.data.grok

import com.eren.smartexpense.BuildConfig
import com.eren.smartexpense.data.ask.DraftResult
import com.eren.smartexpense.data.ask.QueryType
import com.eren.smartexpense.data.ask.SpendingQuery
import com.eren.smartexpense.data.ask.buildExpenseDraft
import com.eren.smartexpense.data.ask.buildPayment
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.PaymentKind
import com.eren.smartexpense.data.receipt.ReceiptScanException
import com.fasterxml.jackson.databind.ObjectMapper
import java.io.File
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class GrokLiveTest {

    private val today = LocalDate.of(2026, 12, 16) // Çarşamba

    private fun day(d: Int, month: Int = 12) = LocalDate.of(2026, month, d)

    private fun draftOf(q: SpendingQuery) = (buildExpenseDraft(q, today) as? DraftResult.Ready)?.draft

    private fun added(kurus: Long, store: String, date: LocalDate = today, category: Category? = null): (SpendingQuery) -> Boolean = { q ->
        val d = draftOf(q)
        d != null && d.amountInKurus == kurus && d.date == date &&
            d.storeName.contains(store, ignoreCase = true) && (category == null || d.category == category)
    }

    // Taksitli alışveriş: söylenen tutardan hem toplam hem aylık doğru çıkmalı.
    private fun installment(name: String, totalKurus: Long, monthlyKurus: Long, count: Int): (SpendingQuery) -> Boolean = { q ->
        val p = buildPayment(q, today)
        p != null && p.kind == PaymentKind.INSTALLMENT_PURCHASE && p.name.contains(name, ignoreCase = true) &&
            p.totalPriceInKurus == totalKurus && p.amountInKurus == monthlyKurus && p.totalInstallments == count
    }

    // day null: cümlede gün söylenmedi, model de gün uydurmamalı.
    private fun subscription(name: String, kurus: Long, day: Int?): (SpendingQuery) -> Boolean = { q ->
        val p = buildPayment(q, today)
        p != null && p.kind == PaymentKind.SUBSCRIPTION && p.name.contains(name, ignoreCase = true) &&
            p.amountInKurus == kurus && q.dayOfMonth == day
    }

    // Taksit olduğu anlaşılmalı ama kart çıkmamalı: bilgi eksik ya da belirsiz.
    private val unclearInstallment: (SpendingQuery) -> Boolean = { q ->
        q.type == QueryType.ADD_INSTALLMENT && buildPayment(q, today) == null
    }

    private fun total(from: LocalDate?, to: LocalDate?, category: Category? = null, store: String? = null): (SpendingQuery) -> Boolean = { q ->
        q.type == QueryType.TOTAL && q.from == from && q.to == to && q.category == category &&
            (if (store == null) q.store == null else q.store.equals(store, ignoreCase = true))
    }

    private val cases: List<Pair<String, (SpendingQuery) -> Boolean>> = listOf(
        "Migros'a 250 TL ekle" to added(25000, "Migros", category = Category.GROCERY),
        "250 TL ekle" to { q -> q.type == QueryType.ADD_EXPENSE && draftOf(q) == null },
        "Dün Shell'den 1.200 lira benzin aldım, kaydet" to added(120000, "Shell", day(15), Category.TRANSPORT),
        "iki yüz elli lira Starbucks harcaması ekle" to added(25000, "Starbucks", category = Category.FOOD),
        "A101 89,90 ekle" to added(8990, "A101", category = Category.GROCERY),
        "pazartesi BİM'e 340 TL harcadım, ekle" to added(34000, "B", day(14), Category.GROCERY),
        "Eczaneye 175 lira verdim ekle" to added(17500, "Eczane", category = Category.HEALTH),
        "Netflix 229,99 TL kaydet" to added(22999, "Netflix"),
        "Bu ay markete ne kadar harcadım?" to total(day(1), day(16), Category.GROCERY),
        "Geçen ay toplam ne kadar harcadım?" to total(day(1, 11), day(30, 11)),
        "Migros'a toplam ne kadar verdim?" to total(null, null, store = "Migros"),
        "son 7 günde yemeğe kaç para gitti" to total(day(10), day(16), Category.FOOD),
        "bu yıl faturalara ne ödedim" to total(day(1, 1), day(16), Category.BILLS),
        "bu hafta ulasima ne harcadim" to total(day(14), day(16), Category.TRANSPORT),
        "dün ne kadar harcadım" to total(day(15), day(15)),
        "Geçen aya göre markete fazla mı harcadım?" to { q ->
            q.type == QueryType.COMPARE && q.category == Category.GROCERY && q.from == day(1) && q.to == day(16) &&
                q.compareFrom == day(1, 11) && q.compareTo == day(16, 11)
        },
        "Bu ay en çok hangi kategoriye harcadım?" to { q -> q.type == QueryType.TOP_CATEGORY && q.from == day(1) && q.to == day(16) },
        "Geçen hafta en pahalı harcamam neydi?" to { q -> q.type == QueryType.TOP_EXPENSE && q.from == day(7) && q.to == day(13) },
        "Bugün hava nasıl?" to { q -> q.type == QueryType.UNSUPPORTED },
        "Gelecek ay ne kadar harcarım?" to { q -> q.type == QueryType.UNSUPPORTED },
        // Taksit, abonelik ve "bin / k" yazımı. (Yukarıdaki "Netflix 229,99 TL kaydet" ise tek harcama kalmalı.)
        "2000 liralık 5 taksitli mobilya aldım" to installment("Mobilya", 200000, 40000, 5),
        "2000k lik 5 taksitli mobilya aldım" to unclearInstallment,
        "2k lık 4 taksitli masa aldım" to installment("Masa", 200000, 50000, 4),
        "telefonu 12 taksite aldım 24.000 TL" to installment("Telefon", 2400000, 200000, 12),
        "ayda 400 TL 5 taksit koltuk aldım" to installment("Koltuk", 200000, 40000, 5),
        "telefon aldım 12 taksit" to unclearInstallment,
        "Netflix aboneliğim var ayda 229,99" to subscription("Netflix", 22999, null),
        "Spotify aboneliği ekle 60 TL her ayın 5'i" to subscription("Spotify", 6000, 5),
        "Migros'a 2 bin TL ekle" to added(200000, "Migros", category = Category.GROCERY),
        "Bu ay taksitlere ne kadar ödedim?" to total(day(1), day(16), Category.LOAN),
        "telefon taksidini ödedim 500 TL" to added(50000, "Telefon", category = Category.LOAN),
        "yıllık 600 TL iCloud aboneliğim var" to { q -> buildPayment(q, today) == null && draftOf(q) == null },
        "bu ay Shell'e ne kadar gitti?" to total(day(1), day(16), store = "Shell"),
        "Starbucks'ta toplam kaç para harcamışım" to total(null, null, store = "Starbucks"),
        "Geçen haftaya göre yemeğe daha mı çok harcadım?" to { q ->
            q.type == QueryType.COMPARE && q.category == Category.FOOD && q.from == day(14) && q.to == day(16) &&
                q.compareFrom == day(7) && q.compareTo == day(9)
        },
        "geçen aya kıyasla ulaşım harcamam arttı mı" to { q ->
            q.type == QueryType.COMPARE && q.category == Category.TRANSPORT && q.from == day(1) && q.to == day(16) &&
                q.compareFrom == day(1, 11) && q.compareTo == day(16, 11)
        },
        "geçen ay bir önceki aya göre daha mı çok harcadım" to { q ->
            q.type == QueryType.COMPARE && q.from == day(1, 11) && q.to == day(30, 11) && q.compareFrom == day(1, 10) && q.compareTo == day(31, 10)
        },
        "geçen hafta markete ne verdim" to total(day(7), day(13), Category.GROCERY),
        "50.000 TL kredi çektim ekle" to { q -> q.type == QueryType.UNSUPPORTED },
    )

    // Cevaptaki ücreti toplar: cost_in_usd_ticks, 1 dolar = 10 milyar tick.
    private val ticks = AtomicLong()

    private fun liveClient() = GrokClient(
        BuildConfig.XAI_API_KEY,
        GrokClient.defaultHttp().newBuilder().addInterceptor { chain ->
            chain.proceed(chain.request()).also { response ->
                ticks.addAndGet(ObjectMapper().readTree(response.peekBody(1_000_000).string()).at("/usage/cost_in_usd_ticks").asLong(0))
            }
        }.build(),
    )

    private fun cost() = String.format(Locale.US, "%.5f", ticks.get() / 1e10) + " $"

    // Bir cümlenin sonucu. millis: isteğin gidip cevabın gelmesi kaç milisaniye sürdü.
    private class CaseResult(val sentence: String, val right: Boolean, val detail: String, val millis: Long)

    // LIVE_RECEIPTS=klasör: içindeki .jpg fişleri okutur ve ne okuduğunu yazar (doğruluğu insan kontrol eder).
    @Test
    fun `klasördeki fişler`() {
        assumeTrue("LIVE_AI=1 verilmedi, ücretli deneme atlandı", System.getenv("LIVE_AI") == "1")
        assumeTrue("XAI_API_KEY eklenmemiş", BuildConfig.XAI_API_KEY.isNotBlank())
        val folder = System.getenv("LIVE_RECEIPTS")
        assumeTrue("LIVE_RECEIPTS verilmedi", folder != null)
        val photos = File(folder!!).listFiles { file -> file.extension == "jpg" }!!.sortedBy { it.name }
        val scanner = GrokReceiptScanner(liveClient())
        runBlocking(Dispatchers.IO) {
            photos.map { photo -> async { photo.name to runCatching { scanner.scan(photo.readBytes()) } } }.awaitAll()
        }.forEach { (name, result) ->
            val error = result.exceptionOrNull()
            println("$name -> " + (result.getOrNull() ?: "$error ${(error as? ReceiptScanException.Unreadable)?.reason}"))
        }
        println("${photos.size} fiş, toplam ücret: ${cost()}")
    }

    @Test
    fun `gerçek cümleler`() {
        assumeTrue("LIVE_AI=1 verilmedi, ücretli deneme atlandı", System.getenv("LIVE_AI") == "1")
        assumeTrue("XAI_API_KEY eklenmemiş", BuildConfig.XAI_API_KEY.isNotBlank())

        val parser = GrokQuestionParser(liveClient()) { today }

        // Semaphore(4): aynı anda en fazla 4 istek gitsin; hem hızlı olur hem hız sınırına takılmaz.
        val gate = Semaphore(4)
        val results = runBlocking(Dispatchers.IO) {
            cases.map { (sentence, isRight) ->
                async {
                    gate.withPermit {
                        // Saat iznin İÇİNDE başlar: sıra bekleme süresi sayılmasın.
                        val start = System.nanoTime()
                        val outcome = runCatching { parser.parse(sentence) }
                        val millis = (System.nanoTime() - start) / 1_000_000
                        CaseResult(sentence, outcome.getOrNull()?.let(isRight) ?: false, outcome.fold({ it.toString() }, { it.toString() }), millis)
                    }
                }
            }.awaitAll()
        }
        results.forEach { println((if (it.right) "DOĞRU  " else "YANLIŞ ") + it.sentence + if (it.right) "" else "\n        -> ${it.detail}") }
        val score = results.count { it.right }
        println("SONUÇ: $score/${cases.size}, toplam ücret: ${cost()}")
        println("SÜRE: ortalama ${results.map { it.millis }.average().toLong()} ms, en yavaş ${results.maxOf { it.millis }} ms")
        // Yapay zekâ her seferinde aynı cevabı vermez; en fazla bir yanlışa izin var.
        assertTrue("Yalnızca $score/${cases.size} doğru", score >= cases.size - 1)
    }
}
