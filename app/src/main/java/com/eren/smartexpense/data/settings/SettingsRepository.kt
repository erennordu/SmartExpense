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
 *   settings: bu beş değerin canlı akışı (Flow<AppSettings>); set... fonksiyonları tek tek değiştirir.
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
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
            )
        }

    // edit { }: dosyayı güvenle değiştirir (aynı anda iki yazma çakışmaz). suspend: diske yazmayı bekler,
    // ekranı dondurmaz. null verilince anahtar silinir: "bütçe yok".
    suspend fun setMonthlyBudget(kurus: Long?) {
        dataStore.edit { prefs ->
            if (kurus == null) prefs.remove(Keys.MONTHLY_BUDGET) else prefs[Keys.MONTHLY_BUDGET] = kurus
        }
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
}
