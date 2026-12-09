/*
 * MainActivity.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulama simgesine dokunulduğunda Android'in ilk başlattığı yer burası.
 *   onCreate içinde temayı kuruyor ve beş adresi (ana sayfa, harcama ekleme formu, harcama
 *   düzenleme formu, aylık özet, soru sorma) NavHost ile birbirine bağlıyor. Hangi ekranın görüneceğine NavHost karar veriyor.
 *
 * Ne işe yarar:
 *   Uygulamanın giriş kapısı ve ekranların "trafik polisi". Kendisi bir şey hesaplamıyor,
 *   ekranlar da birbirini tanımıyor. "+"ya basılınca formu açmak, "Kaydet"e basılınca
 *   harcamayı ViewModel'e verip ana sayfaya dönmek gibi bağlantıları burada kuruyoruz.
 *
 * Kullandığı dosyalar:
 *   - ui/theme/Theme.kt                 -> SmartExpenseTheme (renkler, yazı tipleri)
 *   - ui/home/HomeScreen.kt             -> "home" adresindeki ekran (ana sayfa)
 *   - ui/addexpense/AddExpenseScreen.kt -> "add_expense" (boş form) ve "edit_expense/{expenseId}"
 *                                          (dolu form) adreslerindeki ekran
 *   - ui/summary/SummaryScreen.kt       -> "summary" adresindeki ekran (aylık özet, halka grafik)
 *   - ui/summary/SummaryViewModel.kt    -> viewModel(factory = SummaryViewModel.Factory) ile "summary" adresinin içinde istenir;
 *                                          uiState SummaryScreen'e gider, previousMonth / nextMonth ok butonlarına bağlanır
 *   - ui/ask/AskScreen.kt               -> "ask" adresindeki ekran (soru sorma sohbeti)
 *   - ui/ask/AskViewModel.kt            -> viewModel(factory = AskViewModel.Factory) ile "ask" adresinin içinde istenir;
 *                                          uiState AskScreen'e gider, ask(soru) yazı kutusundaki gönderme isteğini alır
 *   - ui/home/HomeViewModel.kt          -> viewModel(factory = HomeViewModel.Factory) ile istenir;
 *                                          uiState ana sayfaya gider, addExpense / updateExpense /
 *                                          deleteExpense formdan ve ana sayfadan gelen istekleri alır
 *   - ui/home/HomeUiState.kt            -> uiState'in tipi (liste + toplam)
 *   - ui/scan/ReceiptScanViewModel.kt   -> viewModel(factory = ReceiptScanViewModel.Factory) ile istenir;
 *                                          scan(uri) seçilen fotoğrafı okutur, reset() eski sonucu siler,
 *                                          state formu doldurur (AddExpenseScreen'e scanState olarak gider)
 *   - ui/scan/ReceiptScanState.kt       -> state'in tipi (Idle / Loading / Success / Error)
 *   - ui/util/Formatters.kt             -> setAppLocale: onCreate'te tutar/tarih biçim dilini,
 *                                          res/values(-en)/strings.xml'deki format_locale değerine eşitler
 *   - res/xml/file_paths.xml + AndroidManifest.xml (FileProvider) -> kameranın fotoğrafı yazacağı
 *                                          cache/receipts/receipt.jpg için güvenli content:// adresi
 *   - activity-compose kütüphanesi      -> galeri (PickVisualMedia) ve kamera (TakePicture) sonuç alıcıları, BackHandler
 *   - navigation-compose kütüphanesi    -> NavHost, composable, rememberNavController, navArgument
 *   - material-icons-core kütüphanesi   -> "+" butonundaki ve "Elle gir" ikonu (Icons.Default.Add / Edit)
 *   - res/drawable/ic_photo_camera.xml, ic_photo_library.xml -> menüdeki kamera ve galeri ikonları;
 *                                          ic_pie_chart.xml -> ana sayfa üst çubuğundaki "Aylık özet" butonu,
 *                                          ic_chat.xml -> yanındaki "Soru sor" butonu
 *                                          (büyük material-icons-extended yerine kendi vector drawable'larımız)
 *   - ui/language/LanguageDialog.kt + LanguageOption.kt -> ⋮ menüsündeki "Dil" satırının açtığı dil penceresi;
 *                                          seçilen seçeneğin tag'i AppCompatDelegate.setApplicationLocales'e verilir
 *   - appcompat kütüphanesi             -> AppCompatActivity (taban sınıf), AppCompatDelegate (dili değiştirir / okur)
 *   - material-icons-core               -> ayrıca ⋮ ikonu (Icons.Default.MoreVert)
 *   - res/values/strings.xml            -> home_add_expense_description ("+" butonunun ekran okuyucudaki adı),
 *                                          add_menu_camera / add_menu_gallery / add_menu_manual (menü yazıları),
 *                                          app_name (ana sayfa üst çubuğunun başlığı), summary_open_description (özet butonunun adı),
 *                                          ask_open_description (soru sor butonunun adı),
 *                                          home_more_options_description / language_menu_item (⋮ butonu ve "Dil" satırı)
 *
 * Bu dosyayı kullanan:
 *   - AndroidManifest.xml -> MainActivity'yi "uygulama açılınca bu çalışsın" diye tanıtıyor
 *
 * Veri yolu: Room (ExpenseDao.getAll) -> ExpenseRepository -> HomeViewModel (uiState) -> MainActivity
 *            -> HomeScreen
 * Dil:       üst çubuktaki ⋮ -> "Dil" -> LanguageDialog -> seçim -> AppCompatDelegate.setApplicationLocales -> Activity yeniden kurulur
 * Gezinme:   üst çubuktaki pasta ikonu -> navigate("summary") -> aylık özet; geri oku -> popBackStack() -> ana sayfa
 *            üst çubuktaki sohbet ikonu -> navigate("ask") -> soru sorma; geri oku -> popBackStack() -> ana sayfa
 *            "+" -> alttan 3 seçenekli menü açılır:
 *              "Elle gir"      -> scanViewModel.reset() -> navigate("add_expense") -> boş form
 *              "Galeriden seç" -> galeri açılır -> fotoğraf seçilince scanViewModel.scan(uri) -> navigate("add_expense")
 *              "Fotoğraf çek"  -> kamera açılır -> çekim onaylanınca scanViewModel.scan(uri) -> navigate("add_expense")
 *            Form açılır; tarama sürerken/bitince scanState'ten dolar (ReceiptScanViewModel -> AddExpenseScreen).
 * Olay yolu: form "Kaydet" -> onSave(expense) -> homeViewModel.addExpense() -> scanViewModel.reset() -> popBackStack() -> ana sayfa
 *            addExpense -> ExpenseRepository.addExpense -> ExpenseDao.insert (veritabanına yazılır)
 *            -> Room getAll() akışından yeni listeyi gönderir -> uiState değişir -> ana sayfa yeniden çizilir
 * Düzenleme: karta dokun -> navigate("edit_expense/5") -> NavHost id'yi (5) adresten okur -> uiState'teki
 *            listeden o harcamayı bulur -> AddExpenseScreen(expenseToEdit = harcama) dolu açılır
 *            -> "Kaydet" -> homeViewModel.updateExpense() -> popBackStack()
 *            updateExpense -> ExpenseRepository.updateExpense -> ExpenseDao.update -> Room yeni listeyi gönderir
 * Silme:     kartın çöp kutusu -> onay penceresi "Sil" -> onDeleteExpense(expense) -> homeViewModel.deleteExpense()
 *            -> ExpenseRepository.deleteExpense -> ExpenseDao.delete -> Room yeni listeyi gönderir -> kart kalkar
 */
// package: dosyanın projedeki adresi. Başka dosyalar bu dosyadakilere bu adresle ulaşır.
package com.eren.smartexpense

// import: başka bir yerde yazılmış kodu bu dosyada kullanabilmek için çağırır.
// android.* ve androidx.* ile başlayanlar Google'ın hazır kodları,
// com.eren.smartexpense.* ile başlayanlar bizim kendi dosyalarımız.
import android.content.ActivityNotFoundException
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.eren.smartexpense.ui.addexpense.AddExpenseScreen
import com.eren.smartexpense.ui.ask.AskScreen
import com.eren.smartexpense.ui.ask.AskViewModel
import com.eren.smartexpense.ui.home.HomeScreen
import com.eren.smartexpense.ui.home.HomeViewModel
import com.eren.smartexpense.ui.language.LanguageDialog
import com.eren.smartexpense.ui.language.LanguageOption
import com.eren.smartexpense.ui.language.languageOptionFromTags
import com.eren.smartexpense.ui.scan.ReceiptScanViewModel
import com.eren.smartexpense.ui.summary.SummaryScreen
import com.eren.smartexpense.ui.summary.SummaryViewModel
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.setAppLocale
import java.io.File
import java.util.Locale

// Ekranların adresleri (route). Adresi her yerde elle "home" diye yazsaydık, bir yerde
// "Home" ya da "hom" gibi yanlış yazınca uygulama çalışırken çökerdi.
// Tek yerde sabit olarak tutunca yanlış yazarsak Android Studio daha derlerken kırmızı gösterir.
// object: tek kopyası olan sınıf (SampleData gibi). const val: derleme anında belli olan, değişmeyen değer.
// private: sadece bu dosyada kullanılabilir.
private object Routes {
    const val HOME = "home"               // ana sayfa
    const val ADD_EXPENSE = "add_expense" // harcama ekleme sayfası
    const val SUMMARY = "summary"         // aylık özet sayfası
    const val ASK = "ask"                 // soru sorma (sohbet) sayfası

    // Düzenleme adresi bir PARAMETRE taşıyor: hangi harcamanın düzenleneceği (id'si).
    // Web adreslerine benziyor: "edit_expense/5" -> 5 numaralı harcamayı düzenle.
    // {expenseId}: süslü parantez "buraya bir değer gelecek, adı expenseId" demek (yer tutucu).
    const val EXPENSE_ID = "expenseId"
    const val EDIT_EXPENSE = "edit_expense/{$EXPENSE_ID}" // sonuç: "edit_expense/{expenseId}"

    // Gidilecek gerçek adresi üretir: editExpense(5) -> "edit_expense/5".
    // Adresi elle birleştirmek yerine bu fonksiyonu kullanınca yazım hatası yapamayız.
    fun editExpense(id: Long) = "edit_expense/$id"
}

// ": AppCompatActivity()" -> MainActivity bir AppCompatActivity'dir (kalıtım).
// Ekranın açılması, kapanması, arka plana gitmesi gibi işleri hazır olarak oradan alıyoruz.
// Neden ComponentActivity değil de AppCompatActivity? AppCompatActivity, ComponentActivity'nin bir alt
// sınıfı (setContent ve enableEdgeToEdge aynen çalışıyor); üstüne uygulama içi dil değiştirmeyi
// (AppCompatDelegate.setApplicationLocales) destekliyor. Bunun bedeli: AppCompat bir tema ister,
// bu yüzden res/values/themes.xml'in parent'ı Theme.AppCompat.DayNight.NoActionBar oldu.
class MainActivity : AppCompatActivity() {

    // @OptIn: ModalBottomSheet ve TopAppBar Material 3'te "deneysel" işaretli. Bunu bilerek kullandığımızı söylüyoruz;
    // yoksa derleyici hata verir.
    @OptIn(ExperimentalMaterial3Api::class)

    // onCreate: ekran ilk oluşturulduğunda Android bu fonksiyonu kendisi çağırır.
    // override: üst sınıftaki (AppCompatActivity, o da bir ComponentActivity) aynı isimli fonksiyonu kendimize göre yeniden yazıyoruz.
    // savedInstanceState: ekran yeniden kurulursa eski durumdan kalan bilgiler. Şimdilik kullanmıyoruz.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState) // Önce üst sınıfın (AppCompatActivity) kendi hazırlığı çalışsın.
        // Tutar ve tarih biçimi, Android'in gerçekten seçtiği metin diline uysun diye: format_locale metni
        // values (Türkçe) ya da values-en (İngilizce) dosyasından gelir. Dil değişince Activity yeniden
        // kurulur ve bu satır tekrar çalışır.
        setAppLocale(Locale.forLanguageTag(getString(R.string.format_locale)))
        // Uygulamanın ekranın en üstünden en altına kadar uzanmasını sağlar (saat/pil çubuğunun arkası dahil).
        enableEdgeToEdge()
        // setContent: "Bu Activity'nin ekranında Compose ile şunları çiz" demek.
        setContent {
            // ViewModel NavHost'un DIŞINDA isteniyor: böylece üç adres de aynı ViewModel'i görüyor.
            // Formda "Kaydet" denince harcamanın ana sayfanın listesine düşmesi bu sayede.
            // factory: HomeViewModel bir Repository istiyor, viewModel() onu kendisi bulamaz.
            // HomeViewModel.Factory tarifi veriyor: "Repository'yi SmartExpenseApplication'daki AppContainer'dan al".
            val homeViewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory)
            // collectAsStateWithLifecycle: StateFlow'u Compose'un okuyabileceği bir duruma çevirir. uiState
            // her değiştiğinde onu okuyan ekranlar yeniden çizilir; uygulama arka plandayken dinleme durur.
            val uiState by homeViewModel.uiState.collectAsStateWithLifecycle()

            // Fiş tarama ViewModel'i de NavHost'un DIŞINDA: "+" menüsü (ana sayfa) taramayı başlatıyor,
            // form (başka adres) sonucu gösteriyor. İkisi aynı ViewModel'i görmeli.
            val scanViewModel: ReceiptScanViewModel = viewModel(factory = ReceiptScanViewModel.Factory)
            val scanState by scanViewModel.state.collectAsStateWithLifecycle()

            // Ekran geçmişini (back stack) tutan nesne: şu an hangi ekrandayız, geri tuşunda nereye dönülecek.
            // remember'lı versiyonu: Compose setContent'i tekrar çalıştırınca geçmiş sıfırlanmasın diye.
            val navController = rememberNavController()

            // "+" menüsü açık mı? rememberSaveable: ekran döndürülünce menü kapanmasın.
            var showAddSheet by rememberSaveable { mutableStateOf(false) }
            // Kamera fotoğrafı çekerken telefon bizim uygulamayı arka planda bırakır ve bellek azsa
            // Activity'yi öldürüp sonra yeniden kurabilir. Uri'yi yazı (String) olarak rememberSaveable'da
            // tutuyoruz ki dönüşte "fotoğrafı nereye çekmiştik?" bilgisi kaybolmasın (Uri doğrudan saklanamaz).
            var cameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
            val context = LocalContext.current

            // ⋮ menüsü açık mı, dil penceresi açık mı? rememberSaveable: ekran döndürülünce kaybolmasın.
            var showMoreMenu by rememberSaveable { mutableStateOf(false) }
            var showLanguageDialog by rememberSaveable { mutableStateOf(false) }

            // Fotoğraf (galeri ya da kamera) hazır olunca ortak adım: önce taramayı başlat, sonra formu aç.
            // Sıra önemli: form açıldığında ViewModel zaten Loading durumunda olmalı.
            // Ana sayfada değilsek (çift dokunma / geç gelen sonuç) tekrar gezinmiyoruz.
            val startScanAndOpenForm: (Uri) -> Unit = { uri ->
                scanViewModel.scan(uri)
                if (navController.currentDestination?.route == Routes.HOME) {
                    navController.navigate(Routes.ADD_EXPENSE)
                }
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

            // Uygulamanın renklerini ve yazı tiplerini içindeki her şeye uygular.
            SmartExpenseTheme {
                // NavHost: adres defteri. O an geçmişin en üstündeki adresin ekranını çizer.
                // startDestination: uygulama açılınca ilk gösterilecek adres.
                NavHost(navController = navController, startDestination = Routes.HOME) {

                    // ---------- Adres 1: ana sayfa ----------
                    composable(Routes.HOME) {
                        // Scaffold: ekranın iskeleti. Her adresin kendi iskeleti var, çünkü "+" butonu
                        // sadece ana sayfada olmalı, formda değil.
                        // innerPadding: saat/pil çubuğunun, üstteki TopAppBar'ın ve alt gezinme çubuğunun kapladığı alan.
                        // Scaffold bunu hesaplayıp bize veriyor.
                        Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            // topBar: Scaffold'un üst yuvası. TopAppBar'ın solunda uygulama adı,
                            // sağındaki "actions" yuvasında ikon butonlar durur.
                            // (TopAppBar da "deneysel" işaretli; onCreate'in başındaki @OptIn bunu da kapsıyor.)
                            topBar = {
                                TopAppBar(
                                    title = { Text(stringResource(R.string.app_name)) },
                                    actions = {
                                        // Soru sorma ekranına gider; aynı çift dokunma koruması (sadece hâlâ ana sayfadaysak gez).
                                        IconButton(
                                            onClick = {
                                                if (navController.currentDestination?.route == Routes.HOME) {
                                                    navController.navigate(Routes.ASK)
                                                }
                                            },
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_chat),
                                                contentDescription = stringResource(R.string.ask_open_description),
                                            )
                                        }
                                        // IconButton: dokunulabilir ikon. Özet ekranına gider.
                                        // Çift dokunma koruması: sadece hâlâ ana sayfadaysak gez.
                                        IconButton(
                                            onClick = {
                                                if (navController.currentDestination?.route == Routes.HOME) {
                                                    navController.navigate(Routes.SUMMARY)
                                                }
                                            },
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_pie_chart),
                                                contentDescription = stringResource(R.string.summary_open_description),
                                            )
                                        }
                                        // ⋮ (üç nokta) butonu ve açtığı menü. DropdownMenu, bağlı olduğu öğenin
                                        // (burada Box'ın) hemen altında açılır; bu yüzden buton ve menü aynı Box içinde.
                                        Box {
                                            IconButton(onClick = { showMoreMenu = true }) {
                                                Icon(
                                                    imageVector = Icons.Default.MoreVert,
                                                    contentDescription = stringResource(R.string.home_more_options_description),
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = showMoreMenu,
                                                onDismissRequest = { showMoreMenu = false },
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text(stringResource(R.string.language_menu_item)) },
                                                    onClick = {
                                                        showMoreMenu = false
                                                        showLanguageDialog = true
                                                    },
                                                )
                                            }
                                        }
                                    },
                                )
                            },
                            // floatingActionButton: Scaffold'un sağ alt köşe yuvası. Buraya koyduğumuz buton
                            // listenin üstünde "yüzer", liste kaysa da yerinden oynamaz.
                            floatingActionButton = {
                                FloatingActionButton(
                                    onClick = {
                                        // Artık doğrudan forma gitmiyoruz: önce 3 seçenekli menüyü açıyoruz.
                                        showAddSheet = true
                                    },
                                ) {
                                    // Butonun içi: Material'ın hazır "+" ikonu (material-icons-core kütüphanesi).
                                    // contentDescription: ikon ekranda yazı içermiyor. Görme engelli biri
                                    // ekran okuyucu (TalkBack) kullanıyorsa butonu bu sözle duyar: "Harcama ekle".
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = stringResource(R.string.home_add_expense_description),
                                    )
                                }
                            },
                        ) { innerPadding ->
                            HomeScreen(
                                uiState = uiState, // paketin (HomeUiState) tamamını ekrana veriyoruz
                                // Bir karta dokunulunca o harcamanın id'siyle düzenleme adresine git.
                                // "+" butonundaki gibi: sadece hâlâ ana sayfadaysak (çift dokunmada form iki kez açılmasın).
                                onExpenseClick = { expense ->
                                    if (navController.currentDestination?.route == Routes.HOME) {
                                        navController.navigate(Routes.editExpense(expense.id))
                                    }
                                },
                                // Onay penceresinde "Sil" denince HomeScreen bu fonksiyonu harcamayla çağırır,
                                // biz de ViewModel'e iletiyoruz. (Formdaki onSave -> addExpense ile aynı fikir.)
                                onDeleteExpense = { expense -> homeViewModel.deleteExpense(expense) },
                                // Modifier: Compose'da bir bileşenin boyutunu, boşluğunu, rengini ve tıklama
                                // davranışını belirleyen araç. Burada innerPadding kadar boşluk veriyoruz ki
                                // içerik durum çubuğunun (saat/pil) altında kalmasın.
                                modifier = Modifier.padding(innerPadding),
                            )

                            // Dil penceresi. Seçili olan, AppCompat'in o an kayıtlı uygulama dilinden okunur:
                            // getApplicationLocales() dil listesini verir (boşsa "telefonun dilini izle"),
                            // toLanguageTags() onu "tr-TR" gibi yazıya çevirir, languageOptionFromTags seçeneğe.
                            if (showLanguageDialog) {
                                val currentLanguage = languageOptionFromTags(
                                    AppCompatDelegate.getApplicationLocales().toLanguageTags(),
                                )
                                LanguageDialog(
                                    current = currentLanguage,
                                    onSelect = { option ->
                                        showLanguageDialog = false
                                        // Zaten seçili olana dokunulduysa hiçbir şey değiştirme.
                                        if (option != currentLanguage) {
                                            // setApplicationLocales: uygulamanın dilini değiştirir ve Activity'yi
                                            // yeniden kurar (ekran yeni dille baştan çizilir; bu beklenen davranış).
                                            // LocaleListCompat.forLanguageTags(""): boş liste = telefonun dilini izle.
                                            AppCompatDelegate.setApplicationLocales(
                                                LocaleListCompat.forLanguageTags(option.tag),
                                            )
                                        }
                                    },
                                    onDismiss = { showLanguageDialog = false },
                                )
                            }

                            // ModalBottomSheet: ekranın altından kayarak açılan menü. Dışına dokunulunca
                            // ya da aşağı çekilince onDismissRequest çalışır. Sadece ana sayfa adresinde
                            // çizilir, böylece form açıkken menü görünmez.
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
                                            // Fotoğrafın yazılacağı dosya: cache/receipts/receipt.jpg.
                                            // Hep aynı ad: eski fiş fotoğrafları birikmesin, üzerine yazılsın.
                                            // mkdirs(): klasör yoksa oluşturur (ilk kullanımda yok).
                                            val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
                                            val file = File(dir, "receipt.jpg")
                                            // FileProvider.getUriForFile: dosya yolunu kamera uygulamasının yazabileceği
                                            // content:// adresine çevirir. authority, AndroidManifest'teki ile aynı olmalı.
                                            val uri = FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                file,
                                            )
                                            cameraUriString = uri.toString()
                                            // Telefonda hiç kamera uygulaması yoksa launch() ActivityNotFoundException
                                            // fırlatır ve uygulama çökerdi (bazı tablet/emülatörlerde olur).
                                            // Çökmek yerine kullanıcıya kısa bir uyarı gösteriyoruz.
                                            try {
                                                cameraLauncher.launch(uri)
                                            } catch (e: ActivityNotFoundException) {
                                                Toast.makeText(
                                                    context,
                                                    R.string.add_menu_camera_unavailable,
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                        },
                                    )
                                    ListItem(
                                        headlineContent = { Text(stringResource(R.string.add_menu_gallery)) },
                                        leadingContent = { Icon(painterResource(R.drawable.ic_photo_library), contentDescription = null) },
                                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                        modifier = Modifier.clickable {
                                            showAddSheet = false
                                            // ImageOnly: galeride sadece fotoğraflar (video değil) görünsün.
                                            galleryLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                            )
                                        },
                                    )
                                    ListItem(
                                        headlineContent = { Text(stringResource(R.string.add_menu_manual)) },
                                        leadingContent = { Icon(Icons.Default.Edit, contentDescription = null) },
                                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                        modifier = Modifier.clickable {
                                            showAddSheet = false
                                            // Önceki taramadan kalan sonuç forma dolmasın: boş form istiyoruz.
                                            scanViewModel.reset()
                                            // Çift dokunma koruması (eski "+" butonundaki gibi).
                                            if (navController.currentDestination?.route == Routes.HOME) {
                                                navController.navigate(Routes.ADD_EXPENSE)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // ---------- Adres 2: harcama ekleme formu ----------
                    composable(Routes.ADD_EXPENSE) {
                        // Geri tuşuyla formdan çıkılırsa tarama sonucunu da sil; yoksa bir sonraki
                        // "Elle gir"de eski fişin bilgileri görünürdü. DisposableEffect yerine BackHandler:
                        // ekran döndürülünce de "dispose" çalışır ve devam eden taramayı yanlışlıkla silerdi.
                        BackHandler {
                            scanViewModel.reset()
                            navController.popBackStack()
                        }
                        Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                            AddExpenseScreen(
                                // Tarama durumu: Loading / Success / Error'a göre form kendini doldurur ya da uyarı gösterir.
                                scanState = scanState,
                                // Form "Kaydet"e basılınca hazırladığı harcamayla burayı çağırıyor.
                                onSave = { expense ->
                                    // Sadece hâlâ formdaysak kaydet. "Kaydet"e çok hızlı iki kez basılırsa
                                    // aynı harcama iki kez eklenmesin, geri dönüş de iki kez yapılmasın.
                                    if (navController.currentDestination?.route == Routes.ADD_EXPENSE) {
                                        homeViewModel.addExpense(expense) // veritabanına kaydet (id'yi Room veriyor)
                                        scanViewModel.reset()             // tarama sonucu işini bitirdi, temizle
                                        navController.popBackStack()      // formu kapat, ana sayfaya dön
                                    }
                                },
                                modifier = Modifier.padding(innerPadding),
                            )
                        }
                    }

                    // ---------- Adres 4: aylık özet ----------
                    composable(Routes.SUMMARY) {
                        // ViewModel bu adresin İÇİNDE isteniyor: özet ekranı kapanınca (geri) ViewModel de silinir,
                        // tekrar açınca yine bu aydan başlar. Ana sayfanın ViewModel'i ise NavHost'un dışında yaşıyor.
                        val summaryViewModel: SummaryViewModel = viewModel(factory = SummaryViewModel.Factory)
                        val summaryState by summaryViewModel.uiState.collectAsStateWithLifecycle()
                        SummaryScreen(
                            uiState = summaryState,
                            onPreviousMonth = summaryViewModel::previousMonth,
                            onNextMonth = summaryViewModel::nextMonth,
                            // Sadece hâlâ özet ekranındaysak geri dön. Geri oka çok hızlı iki kez basılırsa
                            // ikinci pop ana sayfayı da kapatır ve boş ekran kalırdı.
                            onBack = {
                                if (navController.currentDestination?.route == Routes.SUMMARY) {
                                    navController.popBackStack()
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    // ---------- Adres 5: soru sorma ----------
                    composable(Routes.ASK) {
                        // SummaryViewModel gibi bu adresin İÇİNDE isteniyor: sohbet telefon döndürülünce kalır,
                        // ekrandan çıkılınca (geri) ViewModel ile birlikte silinir; sohbet kaydedilmez.
                        val askViewModel: AskViewModel = viewModel(factory = AskViewModel.Factory)
                        val askState by askViewModel.uiState.collectAsStateWithLifecycle()
                        AskScreen(
                            uiState = askState,
                            onAsk = askViewModel::ask,
                            // Çift dokunma koruması: sadece hâlâ soru ekranındaysak geri dön.
                            onBack = {
                                if (navController.currentDestination?.route == Routes.ASK) {
                                    navController.popBackStack()
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    // ---------- Adres 3: harcama düzenleme formu ----------
                    composable(
                        route = Routes.EDIT_EXPENSE,
                        // arguments: adresteki {expenseId} parçasının TİPİ. Adres aslında bir yazı ("edit_expense/5");
                        // NavType.LongType diyerek "o parça bir Long sayıya çevrilsin" diyoruz (Expense.id Long).
                        arguments = listOf(navArgument(Routes.EXPENSE_ID) { type = NavType.LongType }),
                    ) { backStackEntry ->
                        // backStackEntry: ekran geçmişindeki bu adresin kaydı. Adresle gelen değerler arguments içinde.
                        // getLong: "expenseId" adındaki değeri Long olarak oku (5).
                        val expenseId = backStackEntry.arguments?.getLong(Routes.EXPENSE_ID)

                        // Harcamanın kendisini veritabanına tekrar sormuyoruz: ana sayfanın listesi (uiState)
                        // zaten elimizde, oradan id'ye göre buluyoruz. HomeScreen'deki silme penceresiyle aynı fikir.
                        val expense = uiState.expenses.find { it.id == expenseId }

                        Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                            // Liste henüz gelmediyse (uygulama yeni açıldıysa bir an boş olabilir) formu çizme.
                            // Çizseydik form boş kutularla açılır, liste gelince de dolmazdı: rememberSaveable
                            // başlangıç değerini sadece ilk çizimde okur. Liste gelince form doğru değerlerle açılır.
                            if (expense != null) {
                                AddExpenseScreen(
                                    expenseToEdit = expense, // formu bu harcamanın değerleriyle doldur
                                    onSave = { editedExpense ->
                                        // Çift dokunma koruması (ekleme formundaki gibi).
                                        if (navController.currentDestination?.route == Routes.EDIT_EXPENSE) {
                                            homeViewModel.updateExpense(editedExpense) // aynı id -> var olan satır güncellenir
                                            navController.popBackStack()                // ana sayfaya dön
                                        }
                                    },
                                    modifier = Modifier.padding(innerPadding),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
