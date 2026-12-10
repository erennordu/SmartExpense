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
        // Bildirim kanalını oluştur ve günlük hatırlatma işini planla (zaten planlıysa dokunmaz: KEEP).
        createReminderChannel(this)
        scheduleDailyReminders(this)
    }
}
