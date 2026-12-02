/*
 * MainActivity.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulama simgesine dokunulduğunda Android'in ilk başlattığı yer burası.
 *   onCreate içinde temayı kuruyor ve üç adresi (ana sayfa, harcama ekleme formu,
 *   harcama düzenleme formu) NavHost ile birbirine bağlıyor. Hangi ekranın görüneceğine NavHost karar veriyor.
 *
 * Ne işe yarar:
 *   Uygulamanın giriş kapısı ve ekranların "trafik polisi". Kendisi bir şey hesaplamıyor,
 *   ekranlar da birbirini tanımıyor. "+"ya basılınca formu açmak, "Kaydet"e basılınca
 *   harcamayı ViewModel'e verip ana sayfaya dönmek gibi bağlantıları burada kuruyoruz.
 *
 * Kullandığı dosyalar:
 *   - ui/theme/Theme.kt                   -> SmartExpenseTheme (renkler, yazı tipleri)
 *   - ui/home/HomeScreen.kt               -> "home" adresindeki ekran (ana sayfa)
 *   - ui/addexpense/AddExpenseScreen.kt   -> "add_expense" (boş form) ve "edit_expense/{expenseId}" (dolu form) adreslerindeki ekran
 *   - ui/home/HomeViewModel.kt            -> viewModel(factory = HomeViewModel.Factory) ile istenir. uiState ana sayfaya gidiyor,
 *                                            formdan gelen harcama addExpense() ile ekleniyor,
 *                                            düzenleme formundan gelen updateExpense() ile güncelleniyor
 *   - navigation-compose kütüphanesi (app/build.gradle.kts'te ekli) -> NavHost, composable, rememberNavController
 *   - material-icons-core kütüphanesi -> "+" butonundaki ikon (Icons.Default.Add)
 *   - res/values/strings.xml -> home_add_expense_description ("+" butonunun ekran okuyucudaki adı)
 *
 * Bu dosyayı kullanan:
 *   - AndroidManifest.xml    -> MainActivity'yi "uygulama açılınca bu çalışsın" diye tanıtıyor
 *
 * Veri yolu: Room (ExpenseDao.getAll) -> ExpenseRepository -> HomeViewModel -> (uiState) -> MainActivity -> HomeScreen
 * Gezinme:   "+" -> navigate("add_expense") -> form açılır
 * Olay yolu: form "Kaydet" -> onSave(expense) -> homeViewModel.addExpense() -> popBackStack() -> ana sayfa
 *            addExpense -> ExpenseRepository.addExpense -> ExpenseDao.insert (veritabanına yazılır)
 *            -> Room getAll() akışından yeni listeyi gönderir -> uiState değişir -> ana sayfa yeniden çizilir
 * Düzenleme: karta dokun -> navigate("edit_expense/5") -> NavHost id'yi (5) adresten okur -> uiState'teki
 *            listeden o harcamayı bulur -> AddExpenseScreen(expenseToEdit = harcama) dolu açılır
 *            -> "Kaydet" -> homeViewModel.updateExpense() -> Repository -> ExpenseDao.update -> popBackStack()
 * Silme:     kart çöp kutusu -> onay penceresi "Sil" -> onDeleteExpense(expense) -> homeViewModel.deleteExpense()
 *            -> Repository -> ExpenseDao.delete -> Room yeni listeyi gönderir -> kart ekrandan kalkar
 */
package com.eren.smartexpense // Bu projenin adresidir.

// android.* ve androidx.* ile başlayanlar Google'ın hazır kodları,
// com.eren.smartexpense.* ile başlayanlar bizim kendi dosyalarımız.
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.eren.smartexpense.ui.addexpense.AddExpenseScreen
import com.eren.smartexpense.ui.home.HomeScreen
import com.eren.smartexpense.ui.home.HomeViewModel
import com.eren.smartexpense.ui.theme.SmartExpenseTheme  // Baska bir yerde yazilmis kodu bu dosyada kullanmak icin cagirir.

// Ekranların adresleri (route). Adresi her yerde elle "home" diye yazsaydık, bir yerde
// "Home" ya da "hom" gibi yanlış yazınca uygulama çalışırken çökerdi.
// Tek yerde sabit olarak tutunca yanlış yazarsak Android Studio daha derlerken kırmızı gösterir.
// object: tek kopyası olan sınıf (SampleData gibi). const val: derleme anında belli olan, değişmeyen değer.
// private: sadece bu dosyada kullanılıyor.
private object Routes {
    const val HOME = "home" //  uygulamanın ana sayfası
    const val ADD_EXPENSE = "add_expense" // uygulamanın harcama eklme sayfasu

    // Düzenleme adresi bir PARAMETRE taşıyor: hangi harcamanın düzenleneceği (id'si).
    // Web adreslerine benziyor: "edit_expense/5" -> 5 numaralı harcamayı düzenle.
    // {expenseId}: süslü parantez "buraya bir değer gelecek, adı expenseId" demek (yer tutucu).
    const val EXPENSE_ID = "expenseId"
    const val EDIT_EXPENSE = "edit_expense/{$EXPENSE_ID}" // sonuç: "edit_expense/{expenseId}"

    // Gidilecek gerçek adresi üretir: editExpense(5) -> "edit_expense/5".
    // Adresi elle birleştirmek yerine bu fonksiyonu kullanınca yazım hatası yapamayız.
    fun editExpense(id: Long) = "edit_expense/$id"
}

// ": ComponentActivity()" -> MainActivity bir ComponentActivity'dir (kalıtım).
// Ekranın açılması, kapanması, arka plana gitmesi gibi işleri hazır olarak oradan alıyoruz.
class MainActivity : ComponentActivity() {

    // onCreate: ekran ilk oluşturulduğunda Android bu fonksiyonu kendisi çağırır.
    // override: ComponentActivity'deki aynı isimli fonksiyonu kendimize göre yeniden yazıyoruz.
    // savedInstanceState: ekran yeniden kurulursa eski durumdan kalan bilgiler. Şimdilik kullanmıyoruz.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState) // Önce ComponentActivity'nin kendi hazırlığı çalışsın.
        enableEdgeToEdge() // Uygulamanin en usttunden en altina kadar uzamasini saglar.
        setContent { //Bu Activity’nin ekranında Compose ile şunları çiz” demek.
            // ViewModel NavHost'un DIŞINDA isteniyor: böylece iki ekran da aynı ViewModel'i görüyor.
            // Form "Kaydet" deyince ana sayfanın listesine eklenebilmesi bu sayede.
            // factory: HomeViewModel bir Repository istiyor, viewModel() onu kendisi bulamaz.
            // HomeViewModel.Factory tarifi veriyor: "Repository'yi SmartExpenseApplication'daki AppContainer'dan al".
            val homeViewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory)
            val uiState by homeViewModel.uiState.collectAsStateWithLifecycle()

            // Ekran geçmişini (back stack) tutan nesne: şu an hangi ekrandayız, geri tuşunda nereye dönülecek.
            // remember'lı versiyonu: Compose setContent'i tekrar çalıştırınca geçmiş sıfırlanmasın diye.
            val navController = rememberNavController()

            SmartExpenseTheme { // Uygulamain renkerii ve yazi tiplerini icindeki her seye uygular.
                // NavHost: adres defteri. O an geçmişin en üstündeki adresin ekranını çizer.
                // startDestination: uygulama açılınca ilk gösterilecek adres.
                NavHost(navController = navController, startDestination = Routes.HOME) {

                    // ---------- Adres 1: ana sayfa ----------
                    composable(Routes.HOME) {
                        // Scaffold: ekranın iskeleti. Her ekranın kendi iskeleti var, çünkü "+" butonu
                        // sadece ana sayfada olmalı, formda değil.
                        // innerPadding: saat/pil çubuğu ve alt gezinme çubuğunun kapladığı alan. Scaffold bunu hesaplayıp bize veriyor.
                        Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            // floatingActionButton: Scaffold'un sağ alt köşe yuvası. Buraya koyduğumuz buton
                            // listenin üstünde "yüzer", liste kaysa da yerinden oynamaz.
                            floatingActionButton = {
                                FloatingActionButton(
                                    onClick = {
                                        // Sadece hâlâ ana sayfadaysak git. Butona çok hızlı iki kez basılırsa
                                        // ikinci basışta zaten formdayız, form iki kez üst üste açılmasın.
                                        if (navController.currentDestination?.route == Routes.HOME) {
                                            navController.navigate(Routes.ADD_EXPENSE) // formu aç (geçmişe eklenir)
                                        }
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
                            // Modifier: Compose da bir bilesenin boyutunu, boslugunu, rengini, tiklama davranisini belirleyen bir aractir.
                            HomeScreen(
                                uiState = uiState, // Tepsinin tamamını ekrana veriyoruz.
                                // Bir karta dokunulunca o harcamanın id'siyle düzenleme adresine git.
                                // "+" butonundaki gibi: sadece hâlâ ana sayfadaysak (çift dokunmada form iki kez açılmasın).
                                onExpenseClick = { expense ->
                                    if (navController.currentDestination?.route == Routes.HOME) {
                                        navController.navigate(Routes.editExpense(expense.id))
                                    }
                                },
                                // Onay penceresinde "Sil" denince HomeScreen bu fonksiyonu harcamayla çağırır,
                                // biz de ViewModel'e iletiyoruz. (Form'daki onSave -> addExpense ile aynı fikir.)
                                onDeleteExpense = { expense -> homeViewModel.deleteExpense(expense) },
                                modifier = Modifier.padding(innerPadding), // Durum Cubugunun altinda kalmamasi gerek bosluk.
                            )
                        }
                    }

                    // ---------- Adres 2: harcama ekleme formu ----------
                    composable(Routes.ADD_EXPENSE) {
                        Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                            AddExpenseScreen(
                                // Form "Kaydet"e basılınca hazırladığı harcamayla burayı çağırıyor.
                                onSave = { expense ->
                                    // Sadece hâlâ formdaysak kaydet. "Kaydet"e çok hızlı iki kez basılırsa
                                    // aynı harcama iki kez eklenmesin, geri dönüş de iki kez yapılmasın.
                                    if (navController.currentDestination?.route == Routes.ADD_EXPENSE) {
                                        homeViewModel.addExpense(expense) // veritabanına kaydet (id'yi Room veriyor)
                                        navController.popBackStack()      // formu kapat, ana sayfaya dön
                                    }
                                },
                                modifier = Modifier.padding(innerPadding),
                            )
                        }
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
                        // zaten elimizde, oradan id'ye göre buluyoruz. Silme penceresindeki find ile aynı fikir.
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
