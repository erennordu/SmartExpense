/*
 * MainViewModel.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   MainActivity'nin (uygulama iskeleti: alt sekmeler, form, kamera akışı) ViewModel'i:
 *     expenses         -> bütün harcamaların canlı listesi (null = veritabanı henüz cevap vermedi);
 *                         düzenleme adresi harcamayı id'sine göre buradan bulur
 *     recentCategories -> son 5 harcamanın kategorileri, tekrarsız (forma "son kullanılanlar" olarak gider)
 *     settings         -> ayarlar (tutarları gizle, kamera tanıtımı görüldü mü, bekleyen fiş, tema seçimi);
 *                         null = ayar dosyası henüz okunmadı ("yükleniyor")
 *     addExpense       -> yeni harcamayı kaydeder, Room'un verdiği id'yi döndürür ("GERİ AL" için)
 *     updateExpense / deleteExpense / setCameraIntroSeen / setPendingReceipt / setThemeMode
 *                      -> ilgili depoya iletir (setThemeMode: tema seçimini kaydeder)
 *
 * Ne işe yarar:
 *   Eskiden MainActivity bu işler için HomeViewModel'i kullanıyordu. Artık ana sayfa kendi ekranının
 *   ViewModel'ini kendisi yönetiyor (HomeRoute); uygulama düzeyindeki işler (kaydet, düzenle, ayarlar)
 *   burada toplandı. ViewModel olduğu için telefon döndürülünce kaybolmaz; kaydetme işi de ekran
 *   kapansa bile yarıda kesilmez (viewModelScope).
 *
 * Kullandığı dosyalar:
 *   - data/ExpenseRepository.kt            -> harcama akışı, ekle / güncelle / sil
 *   - data/settings/SettingsRepository.kt  -> ayar akışı ve ayar değiştirme
 *   - data/SubscriptionRepository.kt       -> açılışta ödeme günü gelen abonelikleri harcamaya çevirir (chargeDue)
 *   - data/IncomeRepository.kt             -> gelir akışları (Ayarlar'daki bütçe penceresine aylık gelir)
 *   - SmartExpenseApplication.kt / AppContainer.kt -> Factory, iki depoyu buradan alır
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt -> viewModel(factory = MainViewModel.Factory) ile ister
 *   - test/.../RecentCategoriesTest.kt -> recentCategories fonksiyonunun birim testi
 */
package com.eren.smartexpense

import com.eren.smartexpense.data.export.CsvLabels
import android.content.ContentResolver
import android.net.Uri
import com.eren.smartexpense.data.export.writeExpensesCsv
import com.eren.smartexpense.data.settings.AccentColor
import com.eren.smartexpense.ui.ask.ChatMemory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.eren.smartexpense.data.ExpenseRepository
import com.eren.smartexpense.data.IncomeRepository
import com.eren.smartexpense.data.income.monthlyIncomeForBudget
import com.eren.smartexpense.data.SubscriptionRepository
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.settings.AppSettings
import com.eren.smartexpense.data.settings.SettingsRepository
import com.eren.smartexpense.data.settings.ThemeMode
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

// Son kullanılan kategoriler: listedeki ilk 5 harcama (liste en yeni üstte geldiği için "son 5"),
// kategorileri, tekrarsız. distinct(): aynı kategori ikinci kez geçerse atar, ilk görülme sırası kalır.
// Sınıfın dışında: Android'siz birim testiyle denenebilsin diye.
fun recentCategories(expensesNewestFirst: List<Expense>): List<Category> =
    expensesNewestFirst.take(5).map { it.category }.distinct()

class MainViewModel(
    private val expenseRepository: ExpenseRepository,
    private val settingsRepository: SettingsRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val incomeRepository: IncomeRepository,
    // Asistan sohbetinin diskteki kopyası; burada yalnızca "Tüm verileri sil" için gerekli.
    private val chatMemory: ChatMemory,
) : ViewModel() {

    // init: ViewModel oluşur oluşmaz (uygulama açılışında) bir kez çalışır.
    // Ödeme günü gelmiş abonelikleri bu ayın harcaması olarak ekler (aynı ay en fazla bir kez).
    init {
        viewModelScope.launch { subscriptionRepository.chargeDue(LocalDate.now()) }
        // Düzenli gelirler (maaş gibi) artık sessizce eklenmez: ana sayfadaki "yattı mı?" kartı sorar.
    }

    // Asistanın önerdiği, formda "Düzenle" ile açılacak harcama taslağı (yoksa null). Ekranlar arası taşınır:
    // asistan ekranı yazar, harcama formu okur ve form kapanınca temizlenir. ViewModel'de durduğu için
    // telefon döndürülünce kaybolmaz. MutableStateFlow: değiştirilebilir; dışarıya sadece-okunur hali açılır.
    private val _draftExpense = MutableStateFlow<Expense?>(null)
    val draftExpense: StateFlow<Expense?> = _draftExpense.asStateFlow()

    fun setDraftExpense(expense: Expense?) {
        _draftExpense.value = expense
    }

    // stateIn: akışı "her zaman bir şu anki değeri olan" StateFlow'a çevirir (HomeViewModel'deki gibi).
    // Başlangıç null: "henüz bilmiyoruz". Düzenleme formu liste gelmeden boş açılmasın diye ayırt ediyoruz.
    val expenses: StateFlow<List<Expense>?> = expenseRepository.expenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val recentCategories: StateFlow<List<Category>> = expenseRepository.expenses
        .map { recentCategories(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Eagerly: ViewModel oluşur oluşmaz ayarları okumaya başla. "Fotoğraf çek"e basılınca
    // cameraIntroSeen'in gerçek değeri hazır olsun (yoksa tanıtım bir kez fazladan görünebilirdi).
    // Başlangıç null: "ayarları henüz bilmiyoruz". Varsayılan ayarla (AppSettings()) başlasaydık, tutarları gizlemiş
    // bir kullanıcının tutarları açılışta bir an görünürdü. MainActivity null iken tutarları gizli sayar.
    val settings: StateFlow<AppSettings?> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // Ayarlar sayfasındaki bütçe penceresi için aylık gelir (null = gelir yok). Gelirler ya da düzenli gelirler
    // değişince combine yeniden hesaplar; kural data/income/IncomeMath.kt -> monthlyIncomeForBudget'ta.
    val monthlyIncomeInKurus: StateFlow<Long?> = combine(incomeRepository.incomes, incomeRepository.recurring) { incomes, recurring ->
        monthlyIncomeForBudget(recurring, incomes, YearMonth.now())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // suspend + async/await: kayıt işi viewModelScope'ta çalışır (ekran kapansa bile yarıda kalmaz),
    // çağıran ise sonucu (yeni id'yi) bekleyip alır. async: sonuç döndüren bir coroutine başlatır;
    // await(): o sonuç hazır olana kadar ekranı dondurmadan bekler.
    suspend fun addExpense(expense: Expense): Long =
        viewModelScope.async { expenseRepository.addExpense(expense) }.await()

    fun updateExpense(expense: Expense) {
        viewModelScope.launch { expenseRepository.updateExpense(expense) }
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch { expenseRepository.deleteExpense(expense) }
    }

    fun setCameraIntroSeen() {
        viewModelScope.launch { settingsRepository.setCameraIntroSeen() }
    }

    fun setPendingReceipt(uri: String?) {
        viewModelScope.launch { settingsRepository.setPendingReceipt(uri) }
    }

    // Tema penceresinde seçilen modu kaydeder; settings akışı yeni değeri yayınlayınca arayüz yenilenir.
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    // --- Menü > Ayarlar ve Bildirimler sayfalarının ayarları. Hepsi DataStore'a yazar; settings akışı
    // yeni değeri yayınlayınca tema, hatırlatma işi ve sayfalar kendiliğinden güncellenir.
    fun setAccentColor(accent: AccentColor) {
        viewModelScope.launch { settingsRepository.setAccentColor(accent) }
    }

    fun setMonthlyBudget(kurus: Long?) {
        viewModelScope.launch { settingsRepository.setMonthlyBudget(kurus) }
    }

    fun setAmountsHidden(hidden: Boolean) {
        viewModelScope.launch { settingsRepository.setAmountsHidden(hidden) }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setRemindersEnabled(enabled) }
    }

    fun setReminderTime(hour: Int, minute: Int) {
        viewModelScope.launch { settingsRepository.setReminderTime(hour, minute) }
    }

    fun setRemindDaysBefore(days: Int) {
        viewModelScope.launch { settingsRepository.setRemindDaysBefore(days) }
    }

    fun setRemindOnDueDay(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setRemindOnDueDay(enabled) }
    }

    fun setRemindLatePayments(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setRemindLatePayments(enabled) }
    }

    fun setIncomeNotices(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setIncomeNotices(enabled) }
    }

    fun setBudgetNotices(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setBudgetNotices(enabled) }
    }

    fun setMonthSummaryNotice(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setMonthSummaryNotice(enabled) }
    }

    fun setOnboardingSeen(seen: Boolean) {
        viewModelScope.launch { settingsRepository.setOnboardingSeen(seen) }
    }

    // Harcamaları kullanıcının seçtiği dosyaya (uri) CSV olarak yazar. Dosya işi Dispatchers.IO'da yapılır
    // (ekranı dondurmasın). first(): akıştaki şu anki listeyi bir kez alır. Yazma hatası (dosya silindi,
    // depolama dolu) uygulamayı çökertmesin diye yakalanır.
    // Sonuç: yazma başarılı mı. Ayarlar sayfası buna göre "Dışa aktarıldı" ya da "Dışa aktarılamadı" gösterir.
    // viewModelScope.async { }.await(): iş ViewModel'in alanında çalışır (sayfa kapansa bile yarıda kalmaz),
    // çağıran sonucu bekler (addExpense ile aynı kalıp).
    suspend fun exportCsv(resolver: ContentResolver, uri: Uri, labels: CsvLabels): Boolean =
        viewModelScope.async(Dispatchers.IO) {
            val expenses = expenseRepository.expenses.first()
            runCatching { writeExpensesCsv(resolver, uri, expenses, labels) }.isSuccess
        }.await()

    // Ayarlar > Tüm verileri sil (onaydan sonra): harcamalar, abonelikler, gelirler ve asistan sohbeti silinir, ayarlar kalır.
    fun deleteAllData() {
        viewModelScope.launch {
            incomeRepository.deleteAll()
            subscriptionRepository.deleteAll()
            expenseRepository.deleteAll()
            chatMemory.clear() // sohbette harcama tutarları var, o da silinmeli
        }
    }

    companion object {
        // HomeViewModel.Factory ile aynı kalıp: iki depoyu AppContainer'dan alıp ViewModel'i kurar.
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as SmartExpenseApplication
                MainViewModel(
                    expenseRepository = application.container.expenseRepository,
                    settingsRepository = application.container.settingsRepository,
                    subscriptionRepository = application.container.subscriptionRepository,
                    incomeRepository = application.container.incomeRepository,
                    chatMemory = application.container.chatMemory,
                )
            }
        }
    }
}
