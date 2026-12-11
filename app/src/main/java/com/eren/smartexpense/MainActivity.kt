/*
 * MainActivity.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulama simgesine dokunulduğunda Android'in ilk başlattığı yer burası.
 *   onCreate içinde temayı kuruyor ve uygulamanın iskeletini çiziyor:
 *     - Scaffold: alt gezinme çubuğu (4 sekme: Ana sayfa, Harcamalar, Analiz, Asistan),
 *       "📷 Fiş tara" butonu (sadece Ana sayfa ve Harcamalar'da) ve snackbar (alttaki kısa bildirim)
 *     - NavHost: adresleri (route) birbirine bağlar. Sekmeler: home, expenses, analysis, ask.
 *       Diğerleri: add_expense (yeni harcama formu), edit_expense/{expenseId} (düzenleme formu),
 *       camera_intro (kamera ilk kez açılmadan önceki tanıtım)
 *     - "Fiş tara"nın açtığı 3 seçenekli alt menü (Fotoğraf çek / Galeriden seç / Elle gir), Ayarlar penceresi
 *       (Dil ve Görünüm pencerelerine açılan kapı),
 *       fiş okunamayınca formun üstünde açılan hata sayfası (ScanErrorSheet)
 *
 * Ne işe yarar:
 *   Uygulamanın giriş kapısı ve ekranların "trafik polisi". Kendisi bir şey hesaplamıyor, ekranlar da
 *   birbirini tanımıyor. Her ekran bir "Route" fonksiyonu (HomeRoute, ExpensesRoute...) ve sadece
 *   "şu oldu" diye haber veriyor (callback); nereye gidileceğine burada karar veriliyor.
 *   Uygulama geneli iki bilgi CompositionLocal ile bütün ekranlara dağıtılıyor:
 *     LocalAmountsHidden (tutarlar gizli mi) ve LocalAppSnackbar (ortak snackbar).
 *
 * Kullandığı dosyalar:
 *   - ui/theme/Theme.kt                 -> SmartExpenseTheme (HCI renkleri, yazı tipleri)
 *   - MainViewModel.kt                  -> viewModel(factory = MainViewModel.Factory): harcama listesi (düzenleme için),
 *                                          son kategoriler, ayarlar; ekle / güncelle / sil, kamera tanıtımı ve bekleyen fiş ayarı
 *   - ui/home/HomeRoute.kt              -> "home" adresindeki ekran (ana sayfa); boş durumdaki "Nasıl çalışır?" -> camera_intro
 *   - ui/expenses/ExpensesRoute.kt      -> "expenses" adresindeki ekran (harcama listesi); highlightedExpenseId ile yeni satırı vurgulatır
 *   - ui/summary/AnalysisRoute.kt       -> "analysis" adresindeki ekran (aylık analiz)
 *   - ui/ask/AskRoute.kt                -> "ask" adresindeki ekran (asistan, soru sorma); onEditExpense = düzenleme formu
 *   - ui/addexpense/ExpenseFormRoute.kt -> "add_expense" (boş ya da fişten dolan form) ve
 *                                          "edit_expense/{expenseId}" (dolu form) adreslerindeki ekran;
 *                                          ekleme formuna fişin fotoğrafını (receiptImageUri = scanViewModel.lastUri) verir
 *   - ui/states/CameraIntroScreen.kt    -> "camera_intro" adresindeki ekran
 *   - ui/states/ScanErrorSheet.kt       -> tarama Error olunca formun üstünde açılan alt sayfa (error.reason'ı da alır)
 *   - ui/scan/ReceiptScanViewModel.kt   -> viewModel(factory = ReceiptScanViewModel.Factory) ile istenir;
 *                                          scan(uri) seçilen fotoğrafı okutur, reset() eski sonucu siler,
 *                                          state formu doldurur, lastUri "Sonra oku"da saklanır
 *   - ui/scan/ReceiptScanState.kt       -> state'in tipi (Idle / Loading / Success / Error) ve ScanErrorKind
 *   - ui/components/AmountText.kt       -> LocalAmountsHidden (ayarlardaki amountsHidden ile sağlanır)
 *   - ui/components/AppSnackbar.kt      -> LocalAppSnackbar ve showUndo ("… kaydedildi · GERİ AL");
 *                                          sekme olmayan bir adrese ya da Asistan'a geçilince açık bildirim kapatılır
 *   - ui/util/Formatters.kt             -> setAppLocale: onCreate'te tutar/tarih biçim dilini,
 *                                          res/values(-en)/strings.xml'deki format_locale değerine eşitler
 *   - res/xml/file_paths.xml + AndroidManifest.xml (FileProvider) -> kameranın fotoğrafı yazacağı
 *                                          cache/receipts/receipt.jpg için güvenli content:// adresi
 *   - activity-compose kütüphanesi      -> galeri (PickVisualMedia) ve kamera (TakePicture) sonuç alıcıları, BackHandler
 *   - navigation-compose kütüphanesi    -> NavHost, composable, rememberNavController, navArgument, currentBackStackEntryAsState
 *   - material-icons-core kütüphanesi   -> menüdeki "Elle gir" ikonu (Icons.Default.Edit)
 *   - res/drawable/ic_photo_camera.xml, ic_photo_library.xml -> menüdeki kamera ve galeri ikonları
 *   - ui/menu/AppMenuDrawer.kt          -> ana sayfadaki ☰'nin açtığı, sağdan kayan menü (Ayarlar, Bildirimler, Hakkında, Tanıtım)
 *   - ui/settings/SettingsScreen.kt     -> Menü > Ayarlar sayfası (tema, vurgu rengi, dil, bütçe, dışa aktar, tümünü sil)
 *   - ui/notifications/NotificationSettingsScreen.kt -> Menü > Bildirimler (hatırlatma saati, kaç gün önce)
 *   - ui/about/AboutScreen.kt, LicensesScreen.kt -> Menü > Hakkında ve lisanslar
 *   - ui/onboarding/OnboardingScreen.kt -> ilk açılış tanıtımı (onboardingSeen false ise uygulamanın yerine çizilir)
 *   - data/settings/ThemeMode.kt        -> tema seçeneği; isDark(sistemKoyuMu) seçimi tek true/false'a çevirir (darkTheme)
 *   - ui/language/LanguageDialog.kt + LanguageOption.kt -> Ayarlar'daki Dil satırının açtığı dil penceresi;
 *                                          seçilen seçeneğin tag'i AppCompatDelegate.setApplicationLocales'e verilir
 *   - appcompat kütüphanesi             -> AppCompatActivity (taban sınıf), AppCompatDelegate (dili değiştirir / okur)
 *   - res/values/strings.xml            -> add_menu_camera / add_menu_gallery / add_menu_manual (menü yazıları),
 *                                          add_menu_camera_unavailable (kamera uygulaması yok uyarısı)
 *   - res/values/strings_app.xml        -> nav_home / nav_expenses / nav_analysis / nav_assistant (sekme adları),
 *                                          scan_fab ("Fiş tara"), snackbar_saved, snackbar_updated ("… güncellendi"),
 *                                          snackbar_undo ("GERİ AL")
 *
 * Bu dosyayı kullanan:
 *   - AndroidManifest.xml -> MainActivity'yi "uygulama açılınca bu çalışsın" diye tanıtıyor
 *
 * Gezinme:   alt çubuktaki sekme -> navigateToTab(adres): Ana sayfanın üstündeki her şey kapanır, seçilen sekme açılır
 *            (sekmenin eski durumu saklanıp geri getirilir). Sekmede geri tuşu -> Ana sayfa; Ana sayfada geri -> çıkış.
 * Fiş tara:  "📷 Fiş tara" -> alttan 3 seçenekli menü açılır:
 *              "Elle gir"      -> scanViewModel.reset() -> navigate("add_expense") -> boş form
 *              "Galeriden seç" -> galeri açılır -> fotoğraf seçilince scanViewModel.scan(uri) -> navigate("add_expense")
 *              "Fotoğraf çek"  -> tanıtım daha görülmediyse navigate("camera_intro"); "Kamerayı aç" ->
 *                                 ayara "görüldü" yazılır -> kamera açılır -> çekim onaylanınca scan(uri) -> navigate("add_expense")
 *            Form açılır; tarama sürerken/bitince scanState'ten dolar (ReceiptScanViewModel -> ExpenseFormRoute).
 *            Tarama Error olursa formun üstünde ScanErrorSheet: "Tekrar çek" -> kamera, "Elle gir" -> boş form,
 *            "Sonra oku" (sadece internet yokken) -> fişin adresi ayarlara yazılır, form kapanır; ana sayfadaki
 *            "Bekleyen fişi şimdi oku" aynı fotoğrafı tekrar okutur. Bekleyen fiş ayardan ancak o fişten okunan
 *            harcama KAYDEDİLİNCE silinir (shouldClearPendingReceipt); vazgeç / geri / hata durumunda kart geri gelir.
 * Nasıl çalışır?: Ana sayfa boşken "Nasıl çalışır?" -> navigate("camera_intro") (tanıtım görülmüş olsa bile);
 *            "Şimdi değil" / ✕ sadece geri döner, "Kamerayı aç" her zamanki gibi kamerayı açar.
 * Kaydetme:  form "Kaydet" -> onSave(expense) -> mainViewModel.addExpense (yeni id döner) -> scanViewModel.reset()
 *            -> popBackStack() (sekmeye dön) -> snackbar "Migros harcaması kaydedildi · GERİ AL"
 *            -> GERİ AL'a basılırsa aynı id'li harcama silinir.
 *            Bildirim açık kaldığı sürece highlightedExpenseId = yeni id (Harcamalar'da satır vurgulanır); bitince null.
 * Düzenleme: harcamaya dokun -> navigate("edit_expense/5") -> NavHost id'yi (5) adresten okur -> mainViewModel.expenses
 *            listesinden o harcamayı bulur -> ExpenseFormRoute(existing = harcama) dolu açılır
 *            -> "Kaydet" -> mainViewModel.updateExpense() -> popBackStack() -> snackbar "Migros güncellendi" (GERİ AL yok)
 * Menü:      ana sayfadaki ☰ -> onOpenMenu -> drawerState.open() -> menü satırı -> navigate(Routes.SETTINGS / ...)
 * Ayarlar:   SettingsScreen -> Tema (ThemeDialog) / Vurgu rengi / Dil (LanguageDialog) -> mainViewModel.set...
 * Dil:       LanguageDialog -> seçim -> AppCompatDelegate.setApplicationLocales -> Activity yeniden kurulur
 * Tema:      ThemeDialog -> seçim -> mainViewModel.setThemeMode -> DataStore'a yazılır -> settings akışı güncellenir
 *            -> darkTheme yeniden hesaplanır -> SmartExpenseTheme(darkTheme) ve sistem çubukları (DisposableEffect) buna uyar
 */
// package: dosyanın projedeki adresi. Başka dosyalar bu dosyadakilere bu adresle ulaşır.
package com.eren.smartexpense

// import: başka bir yerde yazılmış kodu bu dosyada kullanabilmek için çağırır.
// android.* ve androidx.* ile başlayanlar Google'ın hazır kodları,
// com.eren.smartexpense.* ile başlayanlar bizim kendi dosyalarımız.
import com.eren.smartexpense.data.export.CsvLabels
import com.eren.smartexpense.ui.settings.SettingsScreen
import com.eren.smartexpense.ui.onboarding.OnboardingScreen
import com.eren.smartexpense.ui.notifications.NotificationSettingsScreen
import com.eren.smartexpense.ui.menu.AppMenuItem
import com.eren.smartexpense.ui.menu.AppMenuDrawer
import com.eren.smartexpense.ui.about.LicensesScreen
import com.eren.smartexpense.ui.about.AboutScreen
import com.eren.smartexpense.ui.debts.DebtsRoute
import com.eren.smartexpense.ui.income.IncomeRoute
import com.eren.smartexpense.notifications.scheduleDailyReminders
import com.eren.smartexpense.data.settings.AppSettings
import com.eren.smartexpense.data.settings.AccentColor
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.eren.smartexpense.data.ask.ExpenseDraft
import com.eren.smartexpense.data.ask.toExpense
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.settings.ThemeMode
import com.eren.smartexpense.data.settings.isDark
import com.eren.smartexpense.ui.addexpense.ExpenseFormRoute
import com.eren.smartexpense.ui.ask.AskRoute
import com.eren.smartexpense.ui.components.LocalAmountsHidden
import com.eren.smartexpense.ui.components.LocalAppSnackbar
import com.eren.smartexpense.ui.components.showUndo
import com.eren.smartexpense.ui.expenses.ExpensesRoute
import com.eren.smartexpense.ui.expenses.ExpensesViewRequest
import com.eren.smartexpense.ui.home.HomeRoute
import com.eren.smartexpense.ui.language.languageOptionFromTags
import com.eren.smartexpense.ui.scan.ReceiptScanState
import com.eren.smartexpense.ui.scan.ReceiptScanViewModel
import com.eren.smartexpense.ui.scan.ScanErrorKind
import com.eren.smartexpense.ui.states.CameraIntroScreen
import com.eren.smartexpense.ui.states.ScanErrorSheet
import com.eren.smartexpense.ui.summary.AnalysisRoute
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.setAppLocale
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

// Ekranların adresleri (route). Adresi her yerde elle "home" diye yazsaydık, bir yerde
// "Home" ya da "hom" gibi yanlış yazınca uygulama çalışırken çökerdi.
// Tek yerde sabit olarak tutunca yanlış yazarsak Android Studio daha derlerken kırmızı gösterir.
// object: tek kopyası olan sınıf (SampleData gibi). const val: derleme anında belli olan, değişmeyen değer.
// private: sadece bu dosyada kullanılabilir.
private object Routes {
    // Alt çubuktaki 4 sekme
    const val HOME = "home"               // ana sayfa
    const val EXPENSES = "expenses"       // harcama listesi
    const val ANALYSIS = "analysis"       // aylık analiz (eskiden "summary": aylık özet)
    const val ASK = "ask"                 // asistan (soru sorma sohbeti)

    // Sekme olmayan adresler (alt çubuk bunlarda görünmez)
    const val ADD_EXPENSE = "add_expense"   // harcama ekleme formu
    const val CAMERA_INTRO = "camera_intro" // kamera tanıtımı (bir kez)

    // ☰ menüden açılan sayfalar (sağdan kayarak gelir, geri tuşuyla kapanır)
    const val DEBTS = "debts"                                 // Borçlarım (menünün ilk satırı)
    const val INCOME = "income"                               // Gelirlerim (Borçlarım'ın altında)
    const val SETTINGS = "settings"                           // Ayarlar
    const val NOTIFICATION_SETTINGS = "notification_settings" // Bildirim ayarları
    const val ABOUT = "about"                                 // Hakkında
    const val LICENSES = "licenses"                           // Hakkında > Açık kaynak lisansları
    const val ONBOARDING = "onboarding"                       // "Tanıtımı tekrar göster"

    // Düzenleme adresi bir PARAMETRE taşıyor: hangi harcamanın düzenleneceği (id'si).
    // Web adreslerine benziyor: "edit_expense/5" -> 5 numaralı harcamayı düzenle.
    // {expenseId}: süslü parantez "buraya bir değer gelecek, adı expenseId" demek (yer tutucu).
    const val EXPENSE_ID = "expenseId"
    const val EDIT_EXPENSE = "edit_expense/{$EXPENSE_ID}" // sonuç: "edit_expense/{expenseId}"

    // Gidilecek gerçek adresi üretir: editExpense(5) -> "edit_expense/5".
    // Adresi elle birleştirmek yerine bu fonksiyonu kullanınca yazım hatası yapamayız.
    fun editExpense(id: Long) = "edit_expense/$id"

    // Alt çubuğun ve "Fiş tara" menüsünün çalıştığı adresler. setOf: tekrarsız küme; "x in TABS" ile sorulur.
    val TABS = setOf(HOME, EXPENSES, ANALYSIS, ASK)
}

// Alt çubuğun 4 sekmesi. enum'un her sabiti bir sekme: adresi, ikonu (emoji, HCI tasarımındaki gibi) ve
// adının string kaynağı. entries: enum'un bütün sabitleri sırasıyla (alt çubuk bu sırayla çizilir).
private enum class Tab(val route: String, val emoji: String, @param:StringRes val labelRes: Int) {
    HOME(Routes.HOME, "🏠", R.string.nav_home),
    EXPENSES(Routes.EXPENSES, "🧾", R.string.nav_expenses),
    ANALYSIS(Routes.ANALYSIS, "📊", R.string.nav_analysis),
    ASK(Routes.ASK, "✨", R.string.nav_assistant),
}

// Sekmeye geçiş. NavigationBar ile birlikte kullanılan standart kalıp:
//   popUpTo(HOME) { saveState = true } -> Ana sayfanın üstündeki her şeyi kapat, ama kapananların durumunu sakla
//                                         (ör. Analiz'de seçili ay, Asistan'daki sohbet)
//   launchSingleTop = true             -> zaten o sekmedeysek ikinci bir kopyasını açma
//   restoreState = true                -> sekmeye geri dönülünce saklanan durumu geri getir
// Sonuç: geri tuşu her sekmeden Ana sayfaya döner; Ana sayfada geri tuşu uygulamadan çıkar.
private fun NavController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

// Şu an bir sekmede miyiz? Çift dokunma koruması için: forma ya da tanıtıma sadece bir sekmedeyken gidilir,
// böylece çok hızlı iki dokunuş aynı ekranı iki kez açmaz.
private fun NavController.isOnTab(): Boolean = currentDestination?.route in Routes.TABS

// Sadece hâlâ verilen adresteysek bir geri git. Bir butona çok hızlı iki kez basılırsa ikinci geri,
// alttaki sekmeyi de kapatıp uygulamadan çıkmasın.
private fun NavController.popIfOn(route: String) {
    if (currentDestination?.route == route) popBackStack()
}

// Kopya gerekir mi? Sadece adres bizim FileProvider'ımızın receipt.jpg dosyasıysa (kameranın her çekimde
// üzerine yazdığı dosya). lastPathSegment: adresin son parçası ("content://.../receipts/receipt.jpg" -> "receipt.jpg").
// Düz yazılarla çalıştığı için Android'siz birim testiyle denenebiliyor (PendingReceiptTest).
internal fun needsPendingCopy(uriAuthority: String?, lastPathSegment: String?, ourAuthority: String): Boolean =
    uriAuthority == ourAuthority && lastPathSegment == "receipt.jpg"

// Bekleyen fiş ayardan silinsin mi? Sadece şu üçü birden doğruysa:
//   readingPendingUri != null           -> ana sayfadaki "Bekleyen fişi şimdi oku" ile bir bekleyen fiş açıldı
//   lastScannedUri == readingPendingUri -> formdaki tarama gerçekten O fişin taramasıydı (araya başka fotoğraf girmedi)
//   scanSucceeded                       -> fiş okundu; kaydedilen harcama fişten geliyor
// Hata verip "Elle gir" ile boş forma geçildiyse fiş hâlâ okunmamıştır; silersek kullanıcı onu kaybeder.
// Düz yazılarla çalıştığı için birim testiyle denenebiliyor (PendingReceiptTest).
internal fun shouldClearPendingReceipt(
    readingPendingUri: String?,
    lastScannedUri: String?,
    scanSucceeded: Boolean,
): Boolean = readingPendingUri != null && lastScannedUri == readingPendingUri && scanSucceeded

// "Sonra oku" için fotoğrafın kalıcı bir adresini hazırlar ve yazı olarak döndürür.
// - Kameranın fotoğrafı her çekimde AYNI dosyaya (receipt.jpg) yazılıyor; sonraki çekim bekleyen fişi ezmesin
//   diye kopyasını pending_receipt.jpg olarak saklıyoruz (aynı receipts klasöründe, FileProvider onu da paylaşabilir).
//   Adres zaten pending_receipt.jpg ise (bekleyen fiş tekrar okunup yine başarısız olduysa) aynen döndürülür;
//   kopyalasaydık bekleyen fişin yerine kameranın en son çektiği başka fotoğraf geçerdi.
// - Galeriden gelen adresin okuma izni normalde uygulama kapanınca biter. takePersistableUriPermission bu izni
//   kalıcı yapmayı dener; galeri buna izin vermezse (SecurityException) adres yine saklanır, okunamazsa
//   tarama "fiş okunamadı" hatası verir (uygulama çökmez).
private fun preparePendingReceipt(context: Context, uri: Uri): String {
    val authority = "${context.packageName}.fileprovider"
    if (needsPendingCopy(uri.authority, uri.lastPathSegment, authority)) {
        val dir = File(context.cacheDir, "receipts")
        val source = File(dir, "receipt.jpg")
        val copy = File(dir, "pending_receipt.jpg")
        // copyTo(overwrite = true): dosyayı kopyalar, varsa eskisinin üzerine yazar.
        if (source.exists()) source.copyTo(copy, overwrite = true)
        return FileProvider.getUriForFile(context, authority, copy).toString()
    }
    // Bizim dosyamız (ör. zaten pending_receipt.jpg): izin gerekmez, adres aynen saklanır.
    if (uri.authority == authority) return uri.toString()
    try {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    } catch (e: SecurityException) {
        // İzin kalıcı yapılamadı; adresi yine de saklıyoruz (yukarıdaki açıklama).
    }
    return uri.toString()
}

// ": AppCompatActivity()" -> MainActivity bir AppCompatActivity'dir (kalıtım).
// Ekranın açılması, kapanması, arka plana gitmesi gibi işleri hazır olarak oradan alıyoruz.
// Neden ComponentActivity değil de AppCompatActivity? AppCompatActivity, ComponentActivity'nin bir alt
// sınıfı (setContent ve enableEdgeToEdge aynen çalışıyor); üstüne uygulama içi dil değiştirmeyi
// (AppCompatDelegate.setApplicationLocales) destekliyor. Bunun bedeli: AppCompat bir tema ister,
// bu yüzden res/values/themes.xml'in parent'ı Theme.AppCompat.DayNight.NoActionBar oldu.
class MainActivity : AppCompatActivity() {

    // @OptIn: ModalBottomSheet Material 3'te "deneysel" işaretli. Bunu bilerek kullandığımızı söylüyoruz;
    // yoksa derleyici hata verir.
    @OptIn(ExperimentalMaterial3Api::class)

    // onCreate: ekran ilk oluşturulduğunda Android bu fonksiyonu kendisi çağırır.
    // override: üst sınıftaki (AppCompatActivity, o da bir ComponentActivity) aynı isimli fonksiyonu kendimize göre yeniden yazıyoruz.
    // savedInstanceState: ekran yeniden kurulursa eski durumdan kalan bilgiler. Şimdilik kullanmıyoruz.
    override fun onCreate(savedInstanceState: Bundle?) {
        // Açılış ekranı (splash screen): uygulama açılırken ortada logo gösteren ekran. installSplashScreen()
        // super.onCreate'ten ÖNCE çağrılmalı; çünkü açılış temasından (Theme.SmartExpense.Starting) normal
        // temaya geçişi o yapar.
        val splashScreen = installSplashScreen()
        // Aynı ViewModel'i Activity düzeyinde alıyoruz. setContent içindeki viewModel(factory = ...) da
        // Activity'nin aynı ViewModelStore'undan aldığı için AYNI nesneyi görür; yeni bir tane kurulmaz.
        val splashViewModel: MainViewModel by viewModels { MainViewModel.Factory }
        // setKeepOnScreenCondition: bu koşul true olduğu sürece açılış ekranı kapanmaz. settings null =
        // ayarlar (tema, tutar gizleme) henüz diskten okunmadı; okunana kadar logoda bekleyip yanlış
        // renkli bir ekran parlamasını önlüyoruz. (settings Eagerly başladığı için .value kendiliğinden dolar.)
        splashScreen.setKeepOnScreenCondition { splashViewModel.settings.value == null }
        super.onCreate(savedInstanceState) // Önce üst sınıfın (AppCompatActivity) kendi hazırlığı çalışsın.
        // Tutar ve tarih biçimi, Android'in gerçekten seçtiği metin diline uysun diye: format_locale metni
        // values (Türkçe) ya da values-en (İngilizce) dosyasından gelir. Dil değişince Activity yeniden
        // kurulur ve bu satır tekrar çalışır.
        setAppLocale(Locale.forLanguageTag(getString(R.string.format_locale)))
        // Uygulamanın ekranın en üstünden en altına kadar uzanmasını sağlar (saat/pil çubuğunun arkası dahil).
        enableEdgeToEdge()
        // setContent: "Bu Activity'nin ekranında Compose ile şunları çiz" demek.
        setContent {
            // Uygulama düzeyi ViewModel NavHost'un DIŞINDA isteniyor: bütün adresler aynı ViewModel'i görüyor.
            val mainViewModel: MainViewModel = viewModel(factory = MainViewModel.Factory)
            // collectAsStateWithLifecycle: StateFlow'u Compose'un okuyabileceği bir duruma çevirir. Değer
            // her değiştiğinde onu okuyan yerler yeniden çizilir; uygulama arka plandayken dinleme durur.
            val expenses by mainViewModel.expenses.collectAsStateWithLifecycle()
            val recentCategories by mainViewModel.recentCategories.collectAsStateWithLifecycle()
            val settings by mainViewModel.settings.collectAsStateWithLifecycle()

            // Koyu tema mı? Kullanıcının seçimine (Telefonun ayarı / Açık / Koyu) bakılır. Ayarlar henüz
            // okunmadıysa (null) SYSTEM sayılır, yani telefona uyulur. isSystemInDarkTheme(): telefon şu an
            // koyu modda mı? isDark(...) seçimi ve bu bilgiyi birleştirip tek true/false verir.
            val darkTheme = (settings?.themeMode ?: ThemeMode.SYSTEM).isDark(isSystemInDarkTheme())

            // DisposableEffect: "bu değer değişince şunu yap" bloğu (LaunchedEffect'in, temizlik adımı olan kardeşi).
            // Burada darkTheme her değiştiğinde sistem çubuklarının (saat/pil ve alt gezinme çubuğu) stilini
            // yeniden ayarlıyoruz. SystemBarStyle.auto(açıkRenk, koyuRenk) { koyuMu }: çubuğun ikon renklerini
            // arka plana göre seçer; koyu temada açık ikon, açık temada koyu ikon. Telefon açık, uygulama koyu
            // olduğunda (ya da tersi) enableEdgeToEdge'in kendi kararı yanlış olurdu; o yüzden seçimi biz veriyoruz.
            // Temizlenecek bir şey olmadığı için onDispose boş.
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    ) { darkTheme },
                    // Gezinme çubuğunda saydam yerine enableEdgeToEdge'in kendi varsayılan yarı saydam perdesi
                    // (scrim) kullanılıyor: Android 8-9'da (API 26-28) 3 düğmeli gezinmenin ikonları, arkadaki
                    // içerikle karışıp okunmaz olmasın diye bu perdeye ihtiyaç duyar. Android 10 ve üstü
                    // kontrastı kendisi sağladığı için orada bu renklerin etkisi yok.
                    navigationBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.argb(0xE6, 0xFF, 0xFF, 0xFF),
                        android.graphics.Color.argb(0x80, 0x1B, 0x1B, 0x1B),
                    ) { darkTheme },
                )
                onDispose {}
            }

            // Fiş tarama ViewModel'i de NavHost'un DIŞINDA: "Fiş tara" menüsü (sekme) taramayı başlatıyor,
            // form (başka adres) sonucu gösteriyor. İkisi aynı ViewModel'i görmeli.
            val scanViewModel: ReceiptScanViewModel = viewModel(factory = ReceiptScanViewModel.Factory)
            val scanState by scanViewModel.state.collectAsStateWithLifecycle()

            // Ekran geçmişini (back stack) tutan nesne: şu an hangi ekrandayız, geri tuşunda nereye dönülecek.
            // remember'lı versiyonu: Compose setContent'i tekrar çalıştırınca geçmiş sıfırlanmasın diye.
            val navController = rememberNavController()
            // currentBackStackEntryAsState: geçmişin en üstündeki kayıt, Compose durumu olarak. Adres değişince
            // yeniden çizim olur; alt çubuğun ve "Fiş tara" butonunun görünüp görünmeyeceği buna bakıyor.
            val currentEntry by navController.currentBackStackEntryAsState()
            val currentRoute = currentEntry?.destination?.route

            // Uygulamanın tek snackbar kumandası (bkz. ui/components/AppSnackbar.kt). remember: yeniden çizimde
            // aynı nesne kalsın. rememberCoroutineScope: snackbar'ı göstermek suspend bir iş; butonlardan
            // coroutine başlatmak için bu ekrana bağlı bir alan.
            val snackbarHostState = remember { SnackbarHostState() }
            // Ana sayfa şu an boş durumu mu gösteriyor? HomeRoute haber verir; yüzen "Fiş tara" butonu buna göre gizlenir.
            var homeShowsEmptyState by remember { mutableStateOf(false) }
            val scope = rememberCoroutineScope()
            // LocalResources: o anki dilin metinleri. Coroutine içinde metin okumak için (stringResource orada çalışmaz).
            val resources = LocalResources.current

            // "Fiş tara" menüsü açık mı? rememberSaveable: ekran döndürülünce menü kapanmasın.
            var showAddSheet by rememberSaveable { mutableStateOf(false) }
            // Kamera fotoğrafı çekerken telefon bizim uygulamayı arka planda bırakır ve bellek azsa
            // Activity'yi öldürüp sonra yeniden kurabilir. Uri'yi yazı (String) olarak rememberSaveable'da
            // tutuyoruz ki dönüşte "fotoğrafı nereye çekmiştik?" bilgisi kaybolmasın (Uri doğrudan saklanamaz).
            var cameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
            val context = LocalContext.current

            // Yeni kaydedilen harcamanın id'si (yoksa null): Harcamalar listesi bu satırı vurgular.
            // Kaydedince set edilir, "GERİ AL" bildirimi kapanınca (geri al ya da süre dolması) null olur.
            // Düzenleme (güncelleme) buraya hiç dokunmaz: sadece yeni eklemede vurgu var.
            var highlightedExpenseId by remember { mutableStateOf<Long?>(null) }

            // ☰ menünün (sağdan açılan çekmece) açık/kapalı durumu. open()/close() animasyonla açar/kapatır;
            // suspend oldukları için scope.launch içinde çağrılır.
            val drawerState = rememberDrawerState(DrawerValue.Closed)

            // Şu an okunan bekleyen fişin adresi (yoksa null). rememberSaveable + String: ekran döndürülünce ya da
            // kamera dönüşünde Activity yeniden kurulunca da hatırlansın (Uri doğrudan saklanamaz, yazısı saklanır).
            var readingPendingUri by rememberSaveable { mutableStateOf<String?>(null) }

            // Fotoğraf (galeri ya da kamera) hazır olunca ortak adım: önce taramayı başlat, sonra formu aç.
            // Sıra önemli: form açıldığında ViewModel zaten Loading durumunda olmalı.
            // Bir sekmede değilsek (ör. formdaki "Tekrar çek"ten dönüldüyse, form zaten açık) tekrar gezinmiyoruz.
            val startScanAndOpenForm: (Uri) -> Unit = { uri ->
                scanViewModel.scan(uri)
                if (navController.isOnTab()) navController.navigate(Routes.ADD_EXPENSE)
            }

            // Galeri: PickVisualMedia sistemin kendi fotoğraf seçicisini açar; izin gerektirmez.
            // Kullanıcı vazgeçerse uri null gelir, hiçbir şey yapmayız.
            val galleryLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.PickVisualMedia(),
            ) { uri: Uri? ->
                if (uri != null) startScanAndOpenForm(uri)
            }

            // Kamera: TakePicture, çekilen fotoğrafı bizim verdiğimiz adrese yazar ve çekim kaydedildiyse
            // true döner. CAMERA izni gerekmez: fotoğrafı kendi uygulamamız değil sistemin kamera uygulaması çeker.
            val cameraLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.TakePicture(),
            ) { saved: Boolean ->
                val uriString = cameraUriString
                if (saved && uriString != null) startScanAndOpenForm(Uri.parse(uriString))
            }

            // Kamerayı açar (tanıtım sorulmadan). Menüden (tanıtım görüldüyse), tanıtımdaki "Kamerayı aç"tan ve
            // hata sayfasındaki "Tekrar çek"ten çağrılır.
            val launchCamera: () -> Unit = {
                // Fotoğrafın yazılacağı dosya: cache/receipts/receipt.jpg.
                // Hep aynı ad: eski fiş fotoğrafları birikmesin, üzerine yazılsın.
                // mkdirs(): klasör yoksa oluşturur (ilk kullanımda yok).
                val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
                val file = File(dir, "receipt.jpg")
                // FileProvider.getUriForFile: dosya yolunu kamera uygulamasının yazabileceği
                // content:// adresine çevirir. authority, AndroidManifest'teki ile aynı olmalı.
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                cameraUriString = uri.toString()
                // Telefonda hiç kamera uygulaması yoksa launch() ActivityNotFoundException
                // fırlatır ve uygulama çökerdi (bazı tablet/emülatörlerde olur).
                // Çökmek yerine kullanıcıya kısa bir uyarı gösteriyoruz.
                try {
                    cameraLauncher.launch(uri)
                } catch (e: ActivityNotFoundException) {
                    Toast.makeText(context, R.string.add_menu_camera_unavailable, Toast.LENGTH_SHORT).show()
                }
            }

            // ImageOnly: galeride sadece fotoğraflar (video değil) görünsün.
            val openGallery: () -> Unit = {
                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }

            // "Fotoğraf çek": kamera tanıtımı daha görülmediyse önce tanıtım ekranına, görüldüyse doğrudan kameraya.
            val takePhoto: () -> Unit = {
                // settings null (ayarlar henüz okunmadı) ise "görülmedi" sayılır: en kötü ihtimalle tanıtım bir kez fazla görünür.
                if (settings?.cameraIntroSeen == true) {
                    launchCamera()
                } else if (navController.isOnTab()) {
                    navController.navigate(Routes.CAMERA_INTRO)
                }
            }

            // "Elle gir": önceki taramadan kalan sonuç forma dolmasın, boş form açılsın.
            val openManualForm: () -> Unit = {
                scanViewModel.reset()
                mainViewModel.setDraftExpense(null) // asistandan kalma taslak, boş formu doldurmasın
                if (navController.isOnTab()) navController.navigate(Routes.ADD_EXPENSE)
            }

            // Asistan kartındaki "Düzenle": taslağı bırakır, tarama sonucunu temizler ve harcama formunu dolu açar.
            // Form yeni harcama modunda açılır (düzenleme değil): Kaydet yeni bir harcama ekler.
            val openDraftForm: (ExpenseDraft) -> Unit = { draft ->
                scanViewModel.reset()
                mainViewModel.setDraftExpense(draft.toExpense())
                if (navController.isOnTab()) navController.navigate(Routes.ADD_EXPENSE)
            }

            // Bir harcamaya dokunulunca düzenleme formu (sadece bir sekmedeysek: çift dokunma koruması).
            val openEdit: (Long) -> Unit = { id ->
                if (navController.isOnTab()) navController.navigate(Routes.editExpense(id))
            }

            // Ana sayfadaki boş durumdaki "Nasıl çalışır?": kamera tanıtımını, daha önce görülmüş olsa bile yeniden açar.
            // Tanıtımda "Şimdi değil" / ✕ sadece geri döner; "Kamerayı aç" her zamanki gibi çalışır.
            val openHowItWorks: () -> Unit = {
                if (navController.isOnTab()) navController.navigate(Routes.CAMERA_INTRO)
            }

            // Ana sayfadaki "Bekleyen fişi şimdi oku": saklanan adresi tekrar okutur ama ayardan HENÜZ SİLMEZ.
            // Neden? Okuma yine başarısız olabilir (internet hâlâ yok) ya da kullanıcı formdan vazgeçip geri
            // dönebilir. Burada silseydik fiş kaybolurdu: ana sayfadaki kart bir daha çıkmaz, fotoğraf da unutulurdu.
            // Bunun yerine hangi fişi okuduğumuzu readingPendingUri'de hatırlıyoruz; ayardan silme işi formun
            // "Kaydet"inde, o fişten okunan harcama gerçekten kaydedilince yapılıyor (shouldClearPendingReceipt).
            val readPendingReceipt: () -> Unit = {
                val pending = settings?.pendingReceiptUri
                if (pending != null && navController.isOnTab()) {
                    readingPendingUri = pending
                    startScanAndOpenForm(Uri.parse(pending))
                }
            }

            // Yeni harcamayı kaydeder ve "… harcaması kaydedildi · GERİ AL" bildirimini gösterir.
            // scope.launch: bildirim açık kaldığı sürece beklemek gerekiyor (showUndo suspend); bu yüzden coroutine.
            val saveNewExpense: (Expense) -> Unit = { expense ->
                scope.launch {
                    // Yeni id'yi bekle: GERİ AL denirse silinecek satırı bilmek için.
                    val newId = mainViewModel.addExpense(expense)
                    highlightedExpenseId = newId // bildirim açık kaldığı sürece satır vurgulu
                    val undone = snackbarHostState.showUndo(
                        message = resources.getString(R.string.snackbar_saved, expense.storeName),
                        undoLabel = resources.getString(R.string.snackbar_undo),
                    )
                    // Room satırı id'ye bakarak siler; bu yüzden kaydedilen harcamanın id'siyle siliyoruz.
                    if (undone) mainViewModel.deleteExpense(expense.copy(id = newId))
                    // Bildirim bitti: vurguyu kaldır. Ama bu arada başka bir harcama kaydedilip vurgu ona geçtiyse
                    // (ikinci kayıt ilk bildirimi kapatır) onunkini silme; sadece hâlâ BİZİM satırımızsa temizle.
                    if (highlightedExpenseId == newId) highlightedExpenseId = null
                }
            }

            // Düzenlenen harcamayı kaydeder ve kısa bir "… güncellendi" bildirimi gösterir. GERİ AL yok: eski
            // değerler formda zaten görüldü, yanlışlık varsa harcama tekrar düzenlenebilir. showSnackbar suspend
            // olduğu için (bildirim kapanana kadar bekler) scope.launch içinde.
            val saveEditedExpense: (Expense) -> Unit = { expense ->
                mainViewModel.updateExpense(expense) // aynı id -> var olan satır güncellenir
                scope.launch {
                    snackbarHostState.showSnackbar(resources.getString(R.string.snackbar_updated, expense.storeName))
                }
            }

            // Açık bildirimi kapatma kuralı. LaunchedEffect(currentRoute): adres her değiştiğinde içindeki kodu bir kez
            // çalıştırır (anahtar aynı kaldıkça tekrar çalışmaz).
            //   - Sekme olmayan bir adres (form, kamera tanıtımı): "GERİ AL" şeridi formun alttaki butonlarının üstüne binmesin.
            //   - Asistan sekmesi: şerit, ekranın altındaki soru yazma kutusunu örtmesin.
            LaunchedEffect(currentRoute) {
                if (currentRoute != null && (currentRoute !in Routes.TABS || currentRoute == Routes.ASK)) {
                    snackbarHostState.currentSnackbarData?.dismiss()
                }
            }

            // Uygulamanın renklerini ve yazı tiplerini içindeki her şeye uygular.
            // accent: Ayarlar'da seçilen vurgu rengi; ayarlar henüz okunmadıysa bugünkü renk (BLUE).
            SmartExpenseTheme(darkTheme = darkTheme, accent = settings?.accentColor ?: AccentColor.BLUE) {
                // CompositionLocalProvider: içindeki her ekran bu iki değeri .current ile okuyabilir.
                //   LocalAmountsHidden -> ayarlardaki "tutarları gizle" (göz ikonu); değişince bütün tutarlar yeniden çizilir.
                //                         Ayarlar henüz okunmadıysa (null) GİZLİ sayılır: gizlemiş kullanıcının tutarları
                //                         açılışta bir an bile görünmesin.
                //   LocalAppSnackbar   -> ortak snackbar kumandası (burada kaydetme / güncelleme bildirimi;
                //                         Harcamalar ekranı da "… silindi · GERİ AL" için kullanıyor)
                CompositionLocalProvider(
                    LocalAmountsHidden provides (settings?.amountsHidden ?: true),
                    LocalAppSnackbar provides snackbarHostState,
                ) {
                    // Scaffold: ekranın iskeleti. Yuvaları (slot): bottomBar (alt çubuk), floatingActionButton
                    // (sağ alttaki yüzen buton), snackbarHost (bildirimin çizileceği yer) ve içerik.
                    // Tasarımda (ekran 4) bildirim alt çubuğun hemen üstünde, "Fiş tara" butonu da bildirimin ÜSTÜNDE durur
                    // (bildirim görünürken buton yukarı kayar, üst üste binmez). Scaffold'un kendi snackbarHost yuvası
                    // bildirimi butonun üstüne koyduğu için bildirimi alt çubuk yuvasına, gezinme çubuğunun üstüne koyuyoruz:
                    // Scaffold butonu her zaman bottomBar'ın üstüne yerleştirir, böylece buton bildirimle birlikte yukarı kalkar.
                    // Tek bir Scaffold bütün adreslerin dışında: alt çubuk ekran değişirken titreşmeden yerinde kalır.
                    // İlk açılış tanıtımı: hiç görülmediyse uygulamanın yerine tanıtım çizilir. Ayarlar okunana kadar
                    // (settings == null) açılış ekranı (splash) ekranda kaldığı için ana sayfa bir an görünüp kaybolmaz.
                    if (settings?.onboardingSeen == false) {
                        OnboardingScreen(onFinish = { mainViewModel.setOnboardingSeen(true) })
                        return@CompositionLocalProvider
                    }
                    // Menü seçimi: önce menüyü kapat, sonra sayfayı aç (sayfa sağdan kayarak gelir).
                    val onMenuSelect: (AppMenuItem) -> Unit = { item ->
                        scope.launch { drawerState.close() }
                        navController.navigate(
                            when (item) {
                                AppMenuItem.DEBTS -> Routes.DEBTS
                                AppMenuItem.INCOME -> Routes.INCOME
                                AppMenuItem.SETTINGS -> Routes.SETTINGS
                                AppMenuItem.NOTIFICATIONS -> Routes.NOTIFICATION_SETTINGS
                                AppMenuItem.ABOUT -> Routes.ABOUT
                                AppMenuItem.ONBOARDING -> Routes.ONBOARDING
                            },
                        ) { launchSingleTop = true }
                    }
                    AppMenuDrawer(drawerState = drawerState, onSelect = onMenuSelect) {
                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        bottomBar = {
                            Column {
                                // Bildirim yeri (görünür bildirim yoksa yer kaplamaz).
                                SnackbarHost(snackbarHostState)
                                // Alt çubuk sadece 4 sekmede; formda ve kamera tanıtımında gizli (tam ekran iş).
                                if (currentRoute in Routes.TABS) {
                                    AppNavigationBar(
                                        currentRoute = currentRoute,
                                        onSelect = { route -> navController.navigateToTab(route) },
                                    )
                                }
                            }
                        },
                        floatingActionButton = {
                            // Ana sayfa boş durumdayken (ekran 7) buton gizli: ortadaki "İlk fişini tara" aynı işi yapar.
                            if ((currentRoute == Routes.HOME && !homeShowsEmptyState) || currentRoute == Routes.EXPENSES) {
                                ScanReceiptButton(onClick = { showAddSheet = true })
                            }
                        },
                    ) { innerPadding ->
                        // innerPadding: saat/pil çubuğunun ve alt çubuğun kapladığı alan; Scaffold hesaplayıp veriyor.
                        // consumeWindowInsets: "bu boşluğu ben bıraktım" der; içerdeki ekranların kendi üst çubukları
                        // (TopAppBar) aynı saat/pil boşluğunu ikinci kez bırakmaz.
                        // NavHost: adres defteri. O an geçmişin en üstündeki adresin ekranını çizer.
                        // startDestination: uygulama açılınca ilk gösterilecek adres.
                        NavHost(
                            navController = navController,
                            startDestination = Routes.HOME,
                            modifier = Modifier
                                .padding(innerPadding)
                                .consumeWindowInsets(innerPadding),
                        ) {
                            // ---------- Sekme 1: ana sayfa ----------
                            composable(Routes.HOME) {
                                HomeRoute(
                                    onOpenAnalysis = { navController.navigateToTab(Routes.ANALYSIS) },
                                    onOpenExpenses = { navController.navigateToTab(Routes.EXPENSES) },
                                    onOpenMenu = { scope.launch { drawerState.open() } },
                                    onEditExpense = openEdit,
                                    onScanReceipt = takePhoto,
                                    onAddManually = openManualForm,
                                    onReadPendingReceipt = readPendingReceipt,
                                    onHowItWorks = openHowItWorks,
                                    onEmptyStateChange = { homeShowsEmptyState = it },
                                    onOpenSubscriptions = {
                                        ExpensesViewRequest.showSubscriptions = true
                                        navController.navigateToTab(Routes.EXPENSES)
                                    },
                                    // Ana sayfadaki Borçlarım kartı ("Tümü ›" / "Borç ekle") -> Borçlarım sayfası.
                                    onOpenDebts = { navController.navigate(Routes.DEBTS) },
                                    onOpenIncome = { navController.navigate(Routes.INCOME) { launchSingleTop = true } },
                                )
                            }

                            // ---------- Sekme 2: harcamalar ----------
                            composable(Routes.EXPENSES) {
                                ExpensesRoute(
                                    onEditExpense = openEdit,
                                    onScanReceipt = takePhoto,
                                    onAddManually = openManualForm,
                                    highlightedExpenseId = highlightedExpenseId,
                                )
                            }

                            // ---------- Sekme 3: analiz ----------
                            composable(Routes.ANALYSIS) { AnalysisRoute() }

                            // ---------- Sekme 4: asistan ----------
                            composable(Routes.ASK) { AskRoute(onEditExpense = openEdit, onEditDraft = openDraftForm) }

                            // ---------- Kamera tanıtımı (bir kez) ----------
                            composable(Routes.CAMERA_INTRO) {
                                CameraIntroScreen(
                                    onOpenCamera = {
                                        if (navController.currentDestination?.route == Routes.CAMERA_INTRO) {
                                            mainViewModel.setCameraIntroSeen() // bir daha gösterme
                                            navController.popBackStack()        // sekmeye dön
                                            launchCamera()                      // fotoğraf gelince form açılır
                                        }
                                    },
                                    onNotNow = { navController.popIfOn(Routes.CAMERA_INTRO) },
                                    onPickGallery = {
                                        if (navController.currentDestination?.route == Routes.CAMERA_INTRO) {
                                            navController.popBackStack()
                                            openGallery()
                                        }
                                    },
                                    onManual = {
                                        if (navController.currentDestination?.route == Routes.CAMERA_INTRO) {
                                            navController.popBackStack()
                                            openManualForm()
                                        }
                                    },
                                )
                            }

                            // ---------- Harcama ekleme formu ----------
                            composable(Routes.ADD_EXPENSE) {
                                // Asistanın "Düzenle" ile gönderdiği taslak (yoksa null). Formun GİRİŞİNDE, ViewModel'den
                                // doğrudan okunur ve remember ile sabitlenir: collectAsStateWithLifecycle'ın değeri form
                                // ilk çizilirken henüz eski (null) olabilir ve form boş açılırdı. Form kapanırken taslak
                                // temizlense de bu kopya kalır, çıkış animasyonunda boş form parlamaz.
                                val prefill = remember { mainViewModel.draftExpense.value }
                                // Formdan çıkış (geri tuşu ya da "Vazgeç"): tarama sonucunu da sil; yoksa bir sonraki
                                // "Elle gir"de eski fişin bilgileri görünürdü. DisposableEffect yerine BackHandler:
                                // ekran döndürülünce de "dispose" çalışır ve devam eden taramayı yanlışlıkla silerdi.
                                val closeForm: () -> Unit = {
                                    if (navController.currentDestination?.route == Routes.ADD_EXPENSE) {
                                        scanViewModel.reset()
                                        mainViewModel.setDraftExpense(null) // vazgeçildi: taslak kalmasın
                                        navController.popBackStack()
                                    }
                                }
                                BackHandler(onBack = closeForm)
                                ExpenseFormRoute(
                                    existing = null,
                                    // Asistandan geldiyse form taslakla dolu açılır (yeni harcama modunda); yoksa null = boş form.
                                    prefill = prefill,
                                    // Tarama durumu: Loading / Success / Error'a göre form kendini doldurur ya da uyarı gösterir.
                                    scanState = scanState,
                                    recentCategories = recentCategories,
                                    onSave = { expense ->
                                        // Sadece hâlâ formdaysak kaydet. "Kaydet"e çok hızlı iki kez basılırsa
                                        // aynı harcama iki kez eklenmesin, geri dönüş de iki kez yapılmasın.
                                        if (navController.currentDestination?.route == Routes.ADD_EXPENSE) {
                                            // Bu harcama bekleyen fişten okunduysa artık beklemiyor: ayardan sil
                                            // (ana sayfadaki kart kalkar). Vazgeç / geri / hata yolları buraya
                                            // uğramadığı için orada fiş saklı kalır (bkz. readPendingReceipt).
                                            if (shouldClearPendingReceipt(
                                                    readingPendingUri = readingPendingUri,
                                                    lastScannedUri = scanViewModel.lastUri?.toString(),
                                                    scanSucceeded = scanState is ReceiptScanState.Success,
                                                )
                                            ) {
                                                mainViewModel.setPendingReceipt(null)
                                                readingPendingUri = null
                                            }
                                            saveNewExpense(expense)      // kaydet + "GERİ AL" bildirimi
                                            scanViewModel.reset()        // tarama sonucu işini bitirdi, temizle
                                            mainViewModel.setDraftExpense(null) // taslak kullanıldı, temizle
                                            navController.popBackStack() // formu kapat, sekmeye dön
                                        }
                                    },
                                    onCancel = closeForm,
                                    // Fiş fotoğrafı (banner küçük resmi): tarama sürerken, bitince ve hata verince; Idle'da (elle ekleme) yok.
                                    receiptImageUri = if (scanState !is ReceiptScanState.Idle) scanViewModel.lastUri else null,
                                )

                                // Fiş okunamadıysa formun üstünde hata sayfası. "as?": tip uymuyorsa null verir.
                                val error = scanState as? ReceiptScanState.Error
                                if (error != null) {
                                    ScanErrorSheet(
                                        kind = error.kind,
                                        reason = error.reason, // neden (karanlık, bulanık...) ya da null
                                        // Kamera yeniden açılır; çekim gelince scan() -> Loading -> sayfa kendiliğinden kalkar.
                                        // Tanıtım ekranına gitmek yerine "görüldü" işaretliyoruz: kullanıcı "Tekrar çek"e basarak
                                        // kamerayı zaten bilerek seçti, tanıtıma gitmek de açık formu yarıda bırakırdı.
                                        // (Hata galeriden seçilen fotoğraftaysa kamera burada ilk kez açılıyor olabilir.)
                                        onRetake = {
                                            if (settings?.cameraIntroSeen != true) mainViewModel.setCameraIntroSeen()
                                            launchCamera()
                                        },
                                        // Sayfayı kapat, form boş kalsın (Idle).
                                        onManual = { scanViewModel.reset() },
                                        // "Sonra oku" sadece internet yokken: fotoğraf sonra okunabilir.
                                        onLater = if (error.kind == ScanErrorKind.NETWORK) {
                                            {
                                                val uri = scanViewModel.lastUri
                                                if (uri != null) {
                                                    mainViewModel.setPendingReceipt(preparePendingReceipt(context, uri))
                                                }
                                                closeForm()
                                            }
                                        } else {
                                            null
                                        },
                                        // Aşağı çekip kapatmak "Elle gir" ile aynı: boş form.
                                        onDismiss = { scanViewModel.reset() },
                                    )
                                }
                            }

                            // ---------- Harcama düzenleme formu ----------
                            composable(
                                route = Routes.EDIT_EXPENSE,
                                // arguments: adresteki {expenseId} parçasının TİPİ. Adres aslında bir yazı ("edit_expense/5");
                                // NavType.LongType diyerek "o parça bir Long sayıya çevrilsin" diyoruz (Expense.id Long).
                                arguments = listOf(navArgument(Routes.EXPENSE_ID) { type = NavType.LongType }),
                            ) { backStackEntry ->
                                // backStackEntry: ekran geçmişindeki bu adresin kaydı. Adresle gelen değerler arguments içinde.
                                // getLong: "expenseId" adındaki değeri Long olarak oku (5).
                                val expenseId = backStackEntry.arguments?.getLong(Routes.EXPENSE_ID)
                                // Harcamayı uygulamanın canlı listesinden (MainViewModel.expenses) id'ye göre buluyoruz.
                                val existing = expenses?.find { it.id == expenseId }
                                // Liste geldi ama harcama yok (ör. bu arada silindi): boş ekran göstermek yerine geri dön.
                                // LaunchedEffect: gezinme bir "yan etki"; çizim sırasında değil, çizimden sonra yapılmalı.
                                val missing = expenses != null && existing == null
                                LaunchedEffect(missing) {
                                    if (missing) navController.popIfOn(Routes.EDIT_EXPENSE)
                                }
                                // Liste henüz gelmediyse (uygulama yeni açıldıysa bir an null olabilir) formu çizme.
                                // Çizseydik form boş kutularla açılır, liste gelince de dolmazdı: rememberSaveable
                                // başlangıç değerini sadece ilk çizimde okur. Liste gelince form doğru değerlerle açılır.
                                if (existing != null) {
                                    ExpenseFormRoute(
                                        existing = existing, // formu bu harcamanın değerleriyle doldur
                                        scanState = ReceiptScanState.Idle, // düzenlemede fiş okuma yok
                                        recentCategories = recentCategories,
                                        onSave = { editedExpense ->
                                            // Çift dokunma koruması (ekleme formundaki gibi).
                                            if (navController.currentDestination?.route == Routes.EDIT_EXPENSE) {
                                                saveEditedExpense(editedExpense) // güncelle + "… güncellendi" bildirimi
                                                navController.popBackStack()     // sekmeye dön
                                            }
                                        },
                                        onCancel = { navController.popIfOn(Routes.EDIT_EXPENSE) },
                                    )
                                }
                            }

                            // ---------- ☰ menüden açılan sayfalar ----------
                            // Hepsi sağdan kayarak gelir (slideInHorizontally { it }: ekran genişliği kadar sağdan),
                            // geri dönünce sağa kayarak gider. Alt çubuk ve "Fiş tara" bu adreslerde görünmez.
                            composable(
                                Routes.SETTINGS,
                                enterTransition = { slideInHorizontally { it } },
                                popExitTransition = { slideOutHorizontally { it } },
                            ) {
                                val current = settings ?: AppSettings()
                                // Aylık gelir yalnız bu sayfada dinlenir (bütçe penceresinin gelir ipucu).
                                val monthlyIncome by mainViewModel.monthlyIncomeInKurus.collectAsStateWithLifecycle()
                                SettingsScreen(
                                    settings = current,
                                    currentLanguage = languageOptionFromTags(
                                        AppCompatDelegate.getApplicationLocales().toLanguageTags(),
                                    ),
                                    onBack = { navController.popIfOn(Routes.SETTINGS) },
                                    onPickTheme = { mode -> if (mode != current.themeMode) mainViewModel.setThemeMode(mode) },
                                    onPickAccent = mainViewModel::setAccentColor,
                                    onPickLanguage = { option ->
                                        // setApplicationLocales: uygulamanın dilini değiştirir ve Activity'yi yeniden kurar.
                                        // NavHost'un geçmişi saklandığı için kullanıcı yine Ayarlar sayfasına döner.
                                        // forLanguageTags(""): boş liste = telefonun dilini izle.
                                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(option.tag))
                                    },
                                    onSaveBudget = mainViewModel::setMonthlyBudget,
                                    onSetAmountsHidden = mainViewModel::setAmountsHidden,
                                    onExportCsv = { uri ->
                                        // CSV'nin dile bağlı parçaları uygulamanın o anki dilinden okunur.
                                        val labels = CsvLabels(
                                            header = resources.getStringArray(R.array.csv_header).toList(),
                                            yes = resources.getString(R.string.csv_yes),
                                            no = resources.getString(R.string.csv_no),
                                            separator = resources.getString(R.string.csv_separator),
                                            decimalMark = resources.getString(R.string.csv_decimal_mark).first(),
                                        )
                                        mainViewModel.exportCsv(context.contentResolver, uri, labels)
                                    },
                                    onDeleteAllData = mainViewModel::deleteAllData,
                                    onShowOnboarding = { navController.navigate(Routes.ONBOARDING) { launchSingleTop = true } },
                                    monthlyIncomeInKurus = monthlyIncome,
                                )
                            }
                            composable(
                                Routes.NOTIFICATION_SETTINGS,
                                enterTransition = { slideInHorizontally { it } },
                                popExitTransition = { slideOutHorizontally { it } },
                            ) {
                                NotificationSettingsScreen(
                                    settings = settings ?: AppSettings(),
                                    onBack = { navController.popIfOn(Routes.NOTIFICATION_SETTINGS) },
                                    onSetEnabled = mainViewModel::setRemindersEnabled,
                                    onSetTime = { hour, minute ->
                                        mainViewModel.setReminderTime(hour, minute)
                                        // Günlük hatırlatma işini yeni saate göre yeniden kur.
                                        scheduleDailyReminders(context, hour, minute, replaceExisting = true)
                                    },
                                    onSetDaysBefore = mainViewModel::setRemindDaysBefore,
                                    onSetOnDueDay = mainViewModel::setRemindOnDueDay,
                                )
                            }
                            composable(
                                Routes.DEBTS,
                                enterTransition = { slideInHorizontally { it } },
                                popExitTransition = { slideOutHorizontally { it } },
                            ) {
                                DebtsRoute(onBack = { navController.popIfOn(Routes.DEBTS) })
                            }
                            composable(
                                Routes.INCOME,
                                enterTransition = { slideInHorizontally { it } },
                                popExitTransition = { slideOutHorizontally { it } },
                            ) {
                                IncomeRoute(onBack = { navController.popIfOn(Routes.INCOME) })
                            }
                            composable(
                                Routes.ABOUT,
                                enterTransition = { slideInHorizontally { it } },
                                popExitTransition = { slideOutHorizontally { it } },
                            ) {
                                AboutScreen(
                                    onBack = { navController.popIfOn(Routes.ABOUT) },
                                    onOpenLicenses = { navController.navigate(Routes.LICENSES) { launchSingleTop = true } },
                                )
                            }
                            composable(
                                Routes.LICENSES,
                                enterTransition = { slideInHorizontally { it } },
                                popExitTransition = { slideOutHorizontally { it } },
                            ) {
                                LicensesScreen(onBack = { navController.popIfOn(Routes.LICENSES) })
                            }
                            composable(
                                Routes.ONBOARDING,
                                enterTransition = { slideInHorizontally { it } },
                                popExitTransition = { slideOutHorizontally { it } },
                            ) {
                                OnboardingScreen(onFinish = {
                                    mainViewModel.setOnboardingSeen(true)
                                    navController.popIfOn(Routes.ONBOARDING)
                                })
                            }
                        }

                        // ModalBottomSheet: ekranın altından kayarak açılan menü. Dışına dokunulunca
                        // ya da aşağı çekilince onDismissRequest çalışır. "Fiş tara" butonu açar.
                        if (showAddSheet) {
                            ModalBottomSheet(onDismissRequest = { showAddSheet = false }) {
                                // Seçeneklerden biri seçilince önce menüyü kapatıyoruz, sonra işi yapıyoruz.
                                // containerColor saydam: ListItem kendi arka planını çizmesin, menünün rengi görünsün.
                                ListItem(
                                    headlineContent = { Text(stringResource(R.string.add_menu_camera)) },
                                    leadingContent = { Icon(painterResource(R.drawable.ic_photo_camera), contentDescription = null) },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    modifier = Modifier.clickable {
                                        showAddSheet = false
                                        takePhoto() // tanıtım görülmediyse önce tanıtım
                                    },
                                )
                                ListItem(
                                    headlineContent = { Text(stringResource(R.string.add_menu_gallery)) },
                                    leadingContent = { Icon(painterResource(R.drawable.ic_photo_library), contentDescription = null) },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    modifier = Modifier.clickable {
                                        showAddSheet = false
                                        openGallery()
                                    },
                                )
                                ListItem(
                                    headlineContent = { Text(stringResource(R.string.add_menu_manual)) },
                                    leadingContent = { Icon(Icons.Default.Edit, contentDescription = null) },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    modifier = Modifier.clickable {
                                        showAddSheet = false
                                        openManualForm()
                                    },
                                )
                            }
                        }
                    }
                    } // AppMenuDrawer
                }
            }
        }
    }
}

// Alt gezinme çubuğu (NavigationBar): Material 3'ün alt sekme çubuğu. Her NavigationBarItem bir sekme:
// ikon + ad. selected = şu anki sekme mi (seçili olanın ikonunun arkasına renkli bir "hap" çizilir).
// HCI tasarımı: zemin kart rengi (surface), üstünde ince bir çizgi; seçili sekmenin adı koyu ve kalın.
@Composable
private fun AppNavigationBar(currentRoute: String?, onSelect: (String) -> Unit) {
    Column {
        // Çubuğun üstündeki ince ayırıcı çizgi (mockup: border-top 1px --ol).
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            // entries: Tab enum'unun bütün sekmeleri, yazıldıkları sırayla.
            Tab.entries.forEach { tab ->
                val selected = currentRoute == tab.route
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelect(tab.route) },
                    // Emoji süs: ekran okuyucu sadece sekmenin adını okusun (clearAndSetSemantics).
                    icon = { Text(tab.emoji, fontSize = 18.sp, modifier = Modifier.clearAndSetSemantics { }) },
                    label = {
                        Text(
                            text = stringResource(tab.labelRes),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            }
        }
    }
}

// "📷 Fiş tara": yazılı, geniş yüzen buton (ExtendedFloatingActionButton). Sağ altta, başparmağın kolay
// eriştiği yerde ve yazılı olduğu için ne yaptığı ilk bakışta anlaşılır (sadece ikonlu "+" yerine).
@Composable
private fun ScanReceiptButton(onClick: () -> Unit) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        icon = { Text("📷", modifier = Modifier.clearAndSetSemantics { }) },
        text = { Text(stringResource(R.string.scan_fab), fontWeight = FontWeight.Bold) },
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    )
}
