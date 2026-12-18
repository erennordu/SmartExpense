/*
 * SettingsRepository.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulamanın küçük ayarlarını telefonda kalıcı saklar ve okur:
 *     monthlyBudgetInKurus -> aylık bütçe (kuruş; null = bütçe belirlenmedi)
 *     amountsHidden        -> göz ikonu: tutarlar gizli mi
 *     cameraIntroSeen      -> kamera tanıtım ekranı bir kez gösterildi mi
 *     pendingReceiptUri    -> internet yokken "Sonra oku" denen fişin adresi (null = bekleyen fiş yok)
 *     themeMode            -> tema seçimi (ThemeMode: telefona uy / açık / koyu; varsayılan telefona uy)
 *     accentColor          -> vurgu rengi (AccentColor; varsayılan BLUE, bugünkü renk)
 *     remindersEnabled, reminderHour, reminderMinute, remindDaysBefore, remindOnDueDay
 *                          -> abonelik hatırlatmalarının ayarları (Bildirimler sayfası; hatırlatma işi okur)
 *     remindLatePayments, incomeNotices, budgetNotices, monthSummaryNotice
 *                          -> geciken ödeme, maaş, bütçe ve ay sonu bildirimleri açık mı
 *     onboardingSeen       -> ilk açılış tanıtımı görüldü mü
 *     homeTopRowExpanded, homeBottomRowExpanded -> ana sayfadaki iki satır açık mı (varsayılan açık)
 *   settings: bu değerlerin canlı akışı (Flow<AppSettings>); set... fonksiyonları tek tek değiştirir.
 *
 * Ne işe yarar:
 *   Harcamalar Room'da (tablo) duruyor; ama "tek bir değer" olan ayarlar için tablo fazla. Bunun için
 *   Jetpack DataStore Preferences kullanıyoruz: telefonda küçük bir dosyada anahtar-değer çiftleri
 *   ("amounts_hidden" -> true) saklayan kütüphane. Değerler uygulama kapanıp açılınca da kalır.
 *   ExpenseRepository gibi bu da Repository katmanı: ViewModel'ler ayarın nerede saklandığını bilmez.
 *
 * Kullandığı dosyalar:
 *   - DataStore Preferences kütüphanesi (gradle/libs.versions.toml -> androidx-datastore-preferences)
 *   - data/settings/ThemeMode.kt -> tema seçeneği; diskteki yazıyı themeModeFromStored ile okur
 *
 * Bu dosyayı kullananlar:
 *   - AppContainer.kt   -> uygulama için TEK bir SettingsRepository oluşturur (settingsRepository)
 *   - ui/home/HomeViewModel.kt -> settings akışını dinler (bütçe, tutar gizleme, bekleyen fiş kartı);
 *                                 setMonthlyBudget (bütçe penceresi) ve setAmountsHidden (göz ikonu) çağırır
 *   - MainViewModel.kt         -> settings akışını yayınlar; setCameraIntroSeen / setPendingReceipt /
 *                                 setThemeMode çağırır
 *   - MainActivity.kt          -> MainViewModel.settings üzerinden okur: amountsHidden (LocalAmountsHidden),
 *                                 cameraIntroSeen (tanıtım gösterilsin mi), pendingReceiptUri (bekleyen fişi oku),
 *                                 themeMode (darkTheme'i ve sistem çubuklarının stilini belirler)
 */
package com.eren.smartexpense.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.eren.smartexpense.data.model.Category
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

/**
 * Ayarların tek bir paketi. Varsayılanlar: bütçe yok, tutarlar görünür, tanıtım görülmedi, bekleyen fiş yok,
 * tema telefona uyar.
 */
data class AppSettings(
    val monthlyBudgetInKurus: Long? = null,
    val amountsHidden: Boolean = false,
    val cameraIntroSeen: Boolean = false,
    val pendingReceiptUri: String? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentColor: AccentColor = AccentColor.BLUE, // vurgu rengi (AccentColor.kt)
    val remindersEnabled: Boolean = true,            // abonelik hatırlatmaları açık mı
    val reminderHour: Int = 10,                      // hatırlatma saati (0-23)
    val reminderMinute: Int = 0,                     // hatırlatma dakikası (0-59)
    val remindDaysBefore: Int = 3,                   // ödemeden kaç gün önce (1, 2, 3, 5, 7)
    val remindOnDueDay: Boolean = true,              // ödeme günü de hatırlatılsın mı
    val remindLatePayments: Boolean = true, // geciken "Bana sor" ödemeleri tekrar sorulsun mu
    val incomeNotices: Boolean = true, // "Maaşın yattı mı?" bildirimi
    val budgetNotices: Boolean = true, // bütçe sınırı bildirimi
    val monthSummaryNotice: Boolean = false, // ay sonu özeti (isteyen açar)
    val onboardingSeen: Boolean = false,             // ilk açılış tanıtımı görüldü mü
    val homeTopRowExpanded: Boolean = true,          // ana sayfa üst satır (Gelir–Gider + Bütçe) açık mı
    val homeBottomRowExpanded: Boolean = true,       // ana sayfa alt satır (Borçlarım + Abonelikler) açık mı
    val categoryLimits: Map<Category, Long> = emptyMap(), // kategori sınırları (kuruş); haritada yoksa sınır yok
)

// preferencesDataStore(name = "settings"): telefonda "settings.preferences_pb" adlı dosyayı kullanan bir
// DataStore verir. "by" (delegation): değeri ilk istendiğinde oluşturup saklar; Context.settingsDataStore
// diye her yerden aynı tek kopyaya ulaşılır. AYNI dosya için iki DataStore açmak hata verir; bu yüzden
// dosyanın en üstünde (top-level), bir kez tanımlanıyor.
// "Context." ile başlaması: Context sınıfına dışarıdan eklenmiş bir alan (extension property).
private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(context: Context) {

    // applicationContext: ekranın değil uygulamanın bağlamı (ekran kapanınca bellekte asılı kalmasın).
    private val dataStore = context.applicationContext.settingsDataStore

    // Anahtarlar: dosyadaki her değerin adı ve tipi. Adı değiştirirsek eski kayıt okunamaz, o yüzden sabit.
    private object Keys {
        val MONTHLY_BUDGET = longPreferencesKey("monthly_budget_kurus")
        val AMOUNTS_HIDDEN = booleanPreferencesKey("amounts_hidden")
        val CAMERA_INTRO_SEEN = booleanPreferencesKey("camera_intro_seen")
        val PENDING_RECEIPT = stringPreferencesKey("pending_receipt_uri")
        val THEME_MODE = stringPreferencesKey("theme_mode") // enum'un adı yazı olarak saklanır ("DARK" gibi)
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val REMIND_DAYS_BEFORE = intPreferencesKey("remind_days_before")
        val REMIND_ON_DUE_DAY = booleanPreferencesKey("remind_on_due_day")
        val REMIND_LATE_PAYMENTS = booleanPreferencesKey("remind_late_payments")
        val INCOME_NOTICES = booleanPreferencesKey("income_notices")
        val BUDGET_NOTICES = booleanPreferencesKey("budget_notices")
        val MONTH_SUMMARY_NOTICE = booleanPreferencesKey("month_summary_notice")
        val ONBOARDING_SEEN = booleanPreferencesKey("onboarding_seen")
        val HOME_TOP_ROW_EXPANDED = booleanPreferencesKey("home_top_row_expanded")
        val HOME_BOTTOM_ROW_EXPANDED = booleanPreferencesKey("home_bottom_row_expanded")

        // Her kategorinin kendi anahtarı var: "category_limit_FOOD". Kategori adı değişirse eski sınır okunamaz.
        fun categoryLimit(category: Category) = longPreferencesKey("category_limit_" + category.name)
    }

    // dataStore.data: dosyadaki bütün değerlerin canlı akışı. Bir değer değişince yeni Preferences gelir.
    // catch: dosya okunamazsa (IOException) uygulama çökmesin, varsayılan ayarlarla devam etsin.
    //        Başka bir hata ise gerçek bir sorun; saklamadan yukarı fırlatıyoruz.
    // map: Preferences'tan (anahtar-değer kutusu) bizim AppSettings paketimize çevirir.
    //      prefs[anahtar] o anahtar hiç yazılmadıysa null döner; ?: ile varsayılanı veriyoruz.
    val settings: Flow<AppSettings> = dataStore.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { prefs ->
            AppSettings(
                monthlyBudgetInKurus = prefs[Keys.MONTHLY_BUDGET],
                amountsHidden = prefs[Keys.AMOUNTS_HIDDEN] ?: false,
                cameraIntroSeen = prefs[Keys.CAMERA_INTRO_SEEN] ?: false,
                pendingReceiptUri = prefs[Keys.PENDING_RECEIPT],
                // Kayıt yoksa (null) ya da bozuksa themeModeFromStored SYSTEM verir; çökme olmaz.
                themeMode = themeModeFromStored(prefs[Keys.THEME_MODE]),
                accentColor = accentFromStored(prefs[Keys.ACCENT_COLOR]),
                remindersEnabled = prefs[Keys.REMINDERS_ENABLED] ?: true,
                reminderHour = prefs[Keys.REMINDER_HOUR] ?: 10,
                reminderMinute = prefs[Keys.REMINDER_MINUTE] ?: 0,
                remindDaysBefore = prefs[Keys.REMIND_DAYS_BEFORE] ?: 3,
                remindOnDueDay = prefs[Keys.REMIND_ON_DUE_DAY] ?: true,
                remindLatePayments = prefs[Keys.REMIND_LATE_PAYMENTS] ?: true,
                incomeNotices = prefs[Keys.INCOME_NOTICES] ?: true,
                budgetNotices = prefs[Keys.BUDGET_NOTICES] ?: true,
                monthSummaryNotice = prefs[Keys.MONTH_SUMMARY_NOTICE] ?: false,
                onboardingSeen = prefs[Keys.ONBOARDING_SEEN] ?: false,
                homeTopRowExpanded = prefs[Keys.HOME_TOP_ROW_EXPANDED] ?: true,
                homeBottomRowExpanded = prefs[Keys.HOME_BOTTOM_ROW_EXPANDED] ?: true,
                // Bütün kategorilere bakılır; kaydı olmayan (null) haritaya girmez.
                categoryLimits = Category.entries
                    .mapNotNull { category -> prefs[Keys.categoryLimit(category)]?.let { category to it } }
                    .toMap(),
            )
        }

    // edit { }: dosyayı güvenle değiştirir (aynı anda iki yazma çakışmaz). suspend: diske yazmayı bekler,
    // ekranı dondurmaz. null verilince anahtar silinir: "bütçe yok".
    suspend fun setMonthlyBudget(kurus: Long?) {
        dataStore.edit { prefs ->
            if (kurus == null) prefs.remove(Keys.MONTHLY_BUDGET) else prefs[Keys.MONTHLY_BUDGET] = kurus
        }
    }

    // Bir kategorinin aylık sınırı; null = sınırı kaldır. Sınır her ay aynı kalır.
    suspend fun setCategoryLimit(category: Category, kurus: Long?) {
        val key = Keys.categoryLimit(category)
        dataStore.edit { prefs -> if (kurus == null) prefs.remove(key) else prefs[key] = kurus }
    }

    suspend fun setAmountsHidden(hidden: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.AMOUNTS_HIDDEN] = hidden }
    }

    // Tanıtım bir kez görülünce bir daha gösterilmez; geri almaya gerek yok, parametresi bu yüzden yok.
    suspend fun setCameraIntroSeen() {
        dataStore.edit { prefs -> prefs[Keys.CAMERA_INTRO_SEEN] = true }
    }

    // uri: "content://..." yazısı. null verilince bekleyen fiş silinir (okundu ya da vazgeçildi).
    suspend fun setPendingReceipt(uri: String?) {
        dataStore.edit { prefs ->
            if (uri == null) prefs.remove(Keys.PENDING_RECEIPT) else prefs[Keys.PENDING_RECEIPT] = uri
        }
    }

    // mode.name: enum'un adı ("LIGHT"); diskte yazı olarak durur, okurken themeModeFromStored geri çevirir.
    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs -> prefs[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentColor(accent: AccentColor) {
        dataStore.edit { prefs -> prefs[Keys.ACCENT_COLOR] = accent.name }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.REMINDERS_ENABLED] = enabled }
    }

    // Saat ve dakika tek edit içinde yazılır: okuyan taraf hiçbir zaman "yeni saat + eski dakika" görmez.
    suspend fun setReminderTime(hour: Int, minute: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.REMINDER_HOUR] = hour
            prefs[Keys.REMINDER_MINUTE] = minute
        }
    }

    suspend fun setRemindDaysBefore(days: Int) {
        dataStore.edit { prefs -> prefs[Keys.REMIND_DAYS_BEFORE] = days }
    }

    suspend fun setRemindOnDueDay(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.REMIND_ON_DUE_DAY] = enabled }
    }

    suspend fun setRemindLatePayments(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.REMIND_LATE_PAYMENTS] = enabled }
    }

    suspend fun setIncomeNotices(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.INCOME_NOTICES] = enabled }
    }

    suspend fun setBudgetNotices(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.BUDGET_NOTICES] = enabled }
    }

    suspend fun setMonthSummaryNotice(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.MONTH_SUMMARY_NOTICE] = enabled }
    }

    // "Tanıtımı tekrar göster" için false da yazılabilir; bu yüzden parametre alıyor.
    suspend fun setOnboardingSeen(seen: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.ONBOARDING_SEEN] = seen }
    }

    // Ana sayfadaki iki satırın açık/kapalı durumu (ok düğmesi); uygulama kapanınca da hatırlanır.
    suspend fun setHomeTopRowExpanded(expanded: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.HOME_TOP_ROW_EXPANDED] = expanded }
    }

    suspend fun setHomeBottomRowExpanded(expanded: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.HOME_BOTTOM_ROW_EXPANDED] = expanded }
    }

    // Ok düğmesi: değeri DataStore'un KENDİ içinde okuyup tersine çevirir (edit bloğu tek tek, sırayla çalışır);
    // iki hızlı dokunuş arasında eski değer okunup ikinci dokunuş kaybolmaz.
    suspend fun toggleHomeTopRowExpanded() {
        dataStore.edit { prefs -> prefs[Keys.HOME_TOP_ROW_EXPANDED] = !(prefs[Keys.HOME_TOP_ROW_EXPANDED] ?: true) }
    }

    suspend fun toggleHomeBottomRowExpanded() {
        dataStore.edit { prefs -> prefs[Keys.HOME_BOTTOM_ROW_EXPANDED] = !(prefs[Keys.HOME_BOTTOM_ROW_EXPANDED] ?: true) }
    }
}
