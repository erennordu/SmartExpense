/*
 * AppContainer.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulama boyunca TEK kopyası olması gereken nesneleri oluşturur ve saklar:
 *     database          -> ExpenseDatabase (telefondaki smart_expense.db dosyası)
 *     expenseRepository -> ExpenseRepository (veritabanının DAO'suyla kurulur)
 *     receiptScanner    -> GrokReceiptScanner (fişi okutur; deneme süresince Grok, sonra Claude)
 *     imageLoader       -> ImageLoader (fiş fotoğrafını küçültüp JPEG'e çevirir)
 *     questionParser    -> GrokQuestionParser (yazılan soruyu filtreli sorguya çevirtir; deneme süresince Grok, sonra Claude)
 *     settingsRepository -> SettingsRepository (bütçe, tutar gizleme gibi ayarlar; DataStore)
 *
 * Ne işe yarar:
 *   "Kim kimi oluşturuyor?" sorusunun cevabı tek yerde dursun diye. ViewModel'ler ihtiyaç
 *   duydukları Repository'yi buradan alır, kendileri veritabanı açmaz. Bu, elle yapılmış küçük
 *   bir bağımlılık enjeksiyonu (dependency injection) kutusu.
 *   Zincir: SmartExpenseApplication -> AppContainer -> ExpenseDatabase -> ExpenseDao -> ExpenseRepository
 *
 * Kullandığı dosyalar:
 *   - data/local/ExpenseDatabase.kt -> getDatabase(context) ile veritabanını açar, expenseDao() ile DAO'yu alır
 *   - data/ExpenseRepository.kt     -> DAO'yu vererek Repository'yi oluşturur
 *   - data/grok/GrokReceiptScanner.kt -> grokClient'ı ve uygulama dilini
 *                                     veren fonksiyonu vererek oluşturur
 *   - ui/util/Formatters.kt         -> appLocale(): uygulamanın metin dili (fiş okuyucuya fonksiyon olarak verilir)
 *   - data/receipt/ImageLoader.kt   -> Context'i vererek oluşturur
 *   - data/grok/GrokClient.kt, GrokQuestionParser.kt -> Grok anahtarını (BuildConfig.XAI_API_KEY) vererek oluşturur
 *   - data/settings/SettingsRepository.kt -> Context'i vererek oluşturur
 *
 * Bu dosyayı kullananlar:
 *   - SmartExpenseApplication.kt -> uygulama açılınca bir tane AppContainer oluşturur
 *   - ui/home/HomeViewModel.kt   -> Factory içinde application.container.expenseRepository'yi alır
 *   - ui/summary/SummaryViewModel.kt -> Factory içinde application.container.expenseRepository'yi alır
 *   - ui/scan/ReceiptScanViewModel.kt -> Factory içinde receiptScanner ve imageLoader'ı alır
 *   - ui/ask/AskViewModel.kt -> Factory içinde questionParser'ı ve expenseRepository.expenses akışını alır
 *   - MainViewModel.kt -> Factory içinde expenseRepository ve settingsRepository'yi alır
 */
package com.eren.smartexpense

import android.content.Context
import com.eren.smartexpense.data.ExpenseRepository
import com.eren.smartexpense.data.IncomeRepository
import com.eren.smartexpense.data.RoomIncomeRepository
import com.eren.smartexpense.data.RoomSubscriptionRepository
import com.eren.smartexpense.data.SubscriptionRepository
import com.eren.smartexpense.data.ask.QuestionParser
import com.eren.smartexpense.data.grok.GrokClient
import com.eren.smartexpense.data.grok.GrokQuestionParser
import com.eren.smartexpense.data.grok.GrokReceiptScanner
import com.eren.smartexpense.data.local.ExpenseDatabase
import com.eren.smartexpense.data.receipt.ImageLoader
import com.eren.smartexpense.data.receipt.ReceiptScanner
import com.eren.smartexpense.data.settings.SettingsRepository
import com.eren.smartexpense.ui.ask.ChatMemory
import com.eren.smartexpense.ui.util.appLocale
import java.io.File

// context: Android'in "bağlam" nesnesi. Veritabanı dosyasının telefonda nereye yazılacağını bilmek için gerekli.
class AppContainer(context: Context) {

    // by lazy { ... }: süslü parantezin içi İLK KEZ database'e erişildiğinde çalışır, sonuç saklanır;
    // sonraki her erişimde aynı nesne verilir. Böylece veritabanı uygulama açılırken değil,
    // ilk ihtiyaç duyulduğunda açılır.
    private val database: ExpenseDatabase by lazy {
        ExpenseDatabase.getDatabase(context)
    }

    // Repository'ye veritabanının DAO'sunu veriyoruz. Bu da by lazy: ilk istendiğinde oluşur.
    val expenseRepository: ExpenseRepository by lazy {
        ExpenseRepository(database.expenseDao())
    }

    // Abonelikler deposu. Tip arayüz (SubscriptionRepository); gerçek sınıf Room ile çalışır.
    // Bütün veritabanını alır: harcama ekleme + abonelik güncelleme tek işlemde (transaction) yapılsın diye.
    val subscriptionRepository: SubscriptionRepository by lazy {
        RoomSubscriptionRepository(database)
    }

    // Gelirler deposu (Gelirlerim). Abonelik deposu gibi bütün veritabanını alır: gelir ekleme + şablon
    // güncelleme tek işlemde (transaction) yapılsın diye.
    val incomeRepository: IncomeRepository by lazy {
        RoomIncomeRepository(database)
    }

    // Asistan sohbetinin diskteki kopyası (AskViewModel yazar ve okur). noBackupFilesDir: uygulamanın kendi
    // klasörü, Android bunu Google Drive yedeğine koymaz.
    val chatMemory: ChatMemory by lazy {
        ChatMemory(File(context.noBackupFilesDir, "assistant_chat.bin"))
    }

    // Grok'a istek götüren tek "postacı": asistan da fiş okuma da bunu kullanır. Anahtar local.properties'ten derleme
    // sırasında gelir (XAI_API_KEY); boşsa istek göndermeden NoApiKey fırlatır.
    private val grokClient: GrokClient by lazy {
        GrokClient(BuildConfig.XAI_API_KEY)
    }

    // Dönüş tipi ReceiptScanner (sözleşme): kullanan taraf Claude'u bilmez, testte sahte okuyucu verilebilir.
    // ŞİMDİLİK GROK. Claude'a dönmek için içerideki satırı şununla değiştir:
    //     ClaudeReceiptScanner(BuildConfig.ANTHROPIC_API_KEY, languageLocale = { appLocale() })
    // { appLocale() }: okuyucu "uygulamanın dili ne?" diye her taramada bunu çağırır ("Kontrol et" notu o dilde yazılır).
    // appLocale ui/util'de; veri katmanı onu doğrudan tanımasın diye bağlantıyı burada (AppContainer'da) kuruyoruz.
    val receiptScanner: ReceiptScanner by lazy {
        GrokReceiptScanner(grokClient, languageLocale = { appLocale() })
    }

    // Fotoğrafı okumak için Context gerekiyor; ilk istendiğinde oluşur.
    val imageLoader: ImageLoader by lazy {
        ImageLoader(context)
    }

    // Soru sorma özelliğinin "anlama" adımı. Dönüş tipi QuestionParser (sözleşme): kullanan taraf arkada kimin olduğunu bilmez.
    // ŞİMDİLİK GROK: Claude'a geçmeden önce asistanı Grok ile deniyoruz. Claude'a dönmek için içerideki satırı şununla değiştir:
    //     ClaudeQuestionParser(BuildConfig.ANTHROPIC_API_KEY)
    // Anahtar (local.properties: XAI_API_KEY) boşsa parse NoApiKey fırlatır.
    val questionParser: QuestionParser by lazy {
        GrokQuestionParser(grokClient)
    }

    // Ayarlar deposu (DataStore). Diğerleri gibi by lazy: ilk istendiğinde bir kez oluşur, herkes aynısını alır.
    // (Ayar dosyasının kendisi SettingsRepository.kt'deki Context.settingsDataStore'da zaten tek kopya.)
    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(context)
    }
}
