/*
 * SmartExpenseApplication.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulamanın kendisini temsil eden sınıf. Android, uygulama başlarken herhangi bir ekrandan
 *   (MainActivity'den) ÖNCE bunun bir kopyasını oluşturur ve onCreate()'ini çağırır.
 *   Biz de onCreate içinde AppContainer'ı (veritabanı + Repository) kuruyoruz.
 *
 * Ne işe yarar:
 *   Activity'ler (ekranlar) telefon yan çevrilince bile yeniden oluşur, ama Application nesnesi
 *   uygulama kapanana kadar yaşar. Veritabanı gibi uygulama boyunca tek olması gereken şeyleri
 *   saklamak için doğru yer.
 *
 * Kullandığı dosyalar:
 *   - AppContainer.kt -> veritabanını ve Repository'yi tutan kutu
 *   - notifications/ReminderNotifications.kt ve SubscriptionReminderWorker.kt -> bildirim kanalı ve günlük hatırlatma planı
 *
 * Bu dosyayı kullananlar:
 *   - AndroidManifest.xml      -> android:name=".SmartExpenseApplication" ile Android'e tanıtılır.
 *                                 Bu satır olmazsa Android bu sınıfı hiç oluşturmaz!
 *   - ui/home/HomeViewModel.kt -> Factory içinde APPLICATION_KEY ile bu nesneye ulaşıp container'ı alır
 *   - ui/summary/SummaryViewModel.kt -> Factory içinde APPLICATION_KEY ile bu nesneye ulaşıp container'ı alır
 */
package com.eren.smartexpense

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.eren.smartexpense.notifications.createReminderChannel
import com.eren.smartexpense.notifications.scheduleDailyReminders

// : Application() -> Android'in hazır Application sınıfından kalıtım.
class SmartExpenseApplication : Application() {

    // lateinit var: "şimdi değer vermiyorum ama kullanmadan önce kesin vereceğim" demek.
    // Değer onCreate'te veriliyor, çünkü Application'ın context'i ancak o zaman hazır.
    // private set: dışarıdan okunabilir ama sadece bu sınıf değiştirebilir.
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // this: bu Application nesnesinin kendisi. Application da bir Context olduğu için verebiliyoruz.
        container = AppContainer(this)
        // Bildirim kanalını oluştur ve günlük hatırlatma işini kullanıcının kayıtlı saatiyle planla
        // (zaten planlıysa dokunmaz: replaceExisting = false -> KEEP).
        createReminderChannel(this)
        // Ayarlar DataStore'dan (disk) okunur; disk okuması ana iş parçacığını bekletmesin diye coroutine içinde.
        // CoroutineScope(SupervisorJob() + Dispatchers.Default): Application'ın ömrü boyunca yaşayan arka plan alanı;
        // SupervisorJob: bir iş hata verse diğerleri etkilenmesin.
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            // runCatching: ayar okunamazsa uygulama açılışta çökmesin; varsayılan saatle (10:00) planla.
            val settings = runCatching { container.settingsRepository.settings.first() }.getOrNull()
            scheduleDailyReminders(
                this@SmartExpenseApplication,
                settings?.reminderHour ?: 10,
                settings?.reminderMinute ?: 0,
                replaceExisting = false,
            )
        }
    }
}
