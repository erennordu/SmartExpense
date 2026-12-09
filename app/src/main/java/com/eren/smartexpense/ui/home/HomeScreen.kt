/*
 * HomeScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfayı çizer: üstte selam, alt yazı ve toplam harcama; altında her harcama için bir kart
 *   (mağaza, kategori · tarih, tutar, çöp kutusu).
 *   Çöp kutusu "Harcama silinsin mi?" onay penceresini açar; "Sil" denirse onDeleteExpense ile
 *   dışarıya haber verir. Karta dokunulunca onExpenseClick ile haber verir (düzenleme formu için).
 *
 * Ne işe yarar:
 *   Kullanıcının uygulamayı açınca gördüğü ilk ekran (MVVM'deki "UI" katmanı). Sadece çizer:
 *   hesap yapmaz, silmez, gezinmez, verinin nereden geldiğini bilmez. Liste ve toplam HomeViewModel'de
 *   hazırlanıp HomeUiState paketi içinde HomeRoute üzerinden gelir.
 *   Bu sayede aynı ekranı sahte veriyle (Preview) de gerçek veriyle de kullanabiliyoruz.
 *
 * İçindeki parçalar:
 *   - HomeScreen          -> sayfanın tamamı (dışarıdan çağrılan bu)
 *   - DeleteExpenseDialog -> silme onay penceresi
 *   - HomeHeader          -> listenin en üstündeki başlık bölümü
 *   - ExpenseItem         -> tek bir harcama kartı (dokunulabilir, çöp kutusu ikonuyla)
 *   - HomeScreenPreview / HomeScreenEmptyPreview -> Android Studio önizlemeleri (dolu ve boş liste)
 *
 * Kullandığı dosyalar:
 *   - ui/home/HomeUiState.kt  -> ekrana gelen paket (liste + toplam)
 *   - data/model/Expense.kt   -> listedeki her eleman bir Expense
 *   - data/model/Category.kt  -> kartta kategori adı (expense.category.labelRes)
 *   - ui/util/Formatters.kt   -> formatAmount (para), formatDayMonth (tarih)
 *   - res/values/strings.xml  -> ekrandaki metinler (R.string.home_..., R.string.delete_dialog_...)
 *   - material-icons-core     -> çöp kutusu ikonu (Icons.Default.Delete)
 *   - ui/theme/Theme.kt       -> SmartExpenseTheme (sadece önizlemede)
 *   - data/SampleData.kt      -> örnek liste (sadece önizlemede)
 *
 * Bu dosyayı kullanan:
 *   - ui/home/HomeRoute.kt -> "home" adresinin giriş noktası; HomeScreen'i çiziyor,
 *                        onDeleteExpense'e homeViewModel.deleteExpense'i bağlıyor,
 *                        onExpenseClick'te onEditExpense(id) ile MainActivity'ye haber veriyor
 *                        (MainActivity düzenleme formunu "edit_expense/{id}" açıyor)
 *   - androidTest/.../ui/home/HomeScreenTest.kt -> "Henüz harcama yok" yazısının yükleme
 *                        sırasında görünmediğini test ediyor
 */
package com.eren.smartexpense.ui.home

// Compose'un hazır parçaları: yerleşim (Column, Row, LazyColumn), Material bileşenleri (Card, Text) ve ölçüler.
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
// Bizim dosyalarımız
import com.eren.smartexpense.R
import com.eren.smartexpense.data.SampleData
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.formatAmount
import com.eren.smartexpense.ui.util.formatDayMonth

/**
 * Ana sayfa: başlık + harcama listesi.
 *
 * @Composable: ekrana bir parça çizen fonksiyon. Değer döndürmez, ekranda ne görünmesi gerektiğini
 * anlatır. Veri değiştiğinde Compose bu fonksiyonu yeniden çalıştırır ve ekranı günceller.
 */
@Composable
fun HomeScreen(
    uiState: HomeUiState,                // ekranın göstereceği her şey: liste + hazır toplam
    // Callback (geri çağırma): onay penceresinde "Sil"e basılınca çağrılır. Ekran harcamayı kendisi
    // silmez, "bunu sil" diye HomeRoute'a haber verir. AddExpenseScreen'deki onSave ile aynı fikir.
    onDeleteExpense: (Expense) -> Unit,
    // Bir karta dokunulunca çağrılır. Ekran formu kendisi açmaz; HomeRoute üzerinden MainActivity'deki NavHost açar.
    onExpenseClick: (Expense) -> Unit,
    modifier: Modifier = Modifier,       // çağıran yer boşluk/boyut verebilsin diye; verilmezse boş Modifier
) {
    // Onay penceresinin durumu: null -> pencere kapalı, bir id -> o harcama için pencere açık.
    // Neden Expense değil de id (Long?) tutuyoruz? rememberSaveable değeri Bundle'a koyar (telefon yan
    // çevrilince pencere kapanmasın diye). Bundle sayı ve yazı gibi basit tipleri saklayabilir, Expense'i saklayamaz.
    // Bu sadece ekranı ilgilendiren geçici bir durum, o yüzden ViewModel'de değil burada.
    var expenseIdToDelete by rememberSaveable { mutableStateOf<Long?>(null) }

    // id'den harcamanın kendisini bul. find: listede şartı sağlayan ilk elemanı verir, yoksa null.
    // (Harcama bu arada silinmişse null olur ve pencere kendiliğinden kapanır.)
    val expenseToDelete = uiState.expenses.find { it.id == expenseIdToDelete }

    // LazyColumn: kaydırılabilir liste. Sadece ekranda görünen satırları çizer.
    LazyColumn(
        // Küçük harfli modifier: HomeRoute'dan gelen boyut ayarını kullanmak için.
        // Büyük harfli Modifier yazsaydık o boşluk kaybolur, yazılar saatin altına girerdi.
        modifier = modifier.fillMaxWidth(),
        // Listenin kenarlardan boşluğu. Altta daha fazla (88dp = "+" butonu 56dp + kenar boşluğu 16dp
        // + 16dp): sağ alttaki "+" butonu listenin üstünde yüzüyor. Bu boşluk olmasaydı en alttaki
        // kartın çöp kutusu butonun altında kalır, basınca silme yerine ekleme formu açılırdı.
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), // satırlar arasında 8dp boşluk
    ) {
        // item { }: listeye TEK bir eleman ekler (burada başlık).
        item {
            HomeHeader(totalInKurus = uiState.totalInKurus)
        }

        // Hiç harcama yoksa bir yönlendirme yazısı göster; kullanıcı boş ekranı "bozuk mu?" sanmasın.
        // !uiState.isLoading şartı: uygulama açılırken veritabanı cevap verene kadar liste bir an boş
        // geliyor. O anda bu yazıyı gösterirsek harcaması olan kullanıcı bile yazının yanıp söndüğünü görür.
        // ! = "değil": "yüklenmiyorsa VE liste boşsa".
        if (!uiState.isLoading && uiState.expenses.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.home_empty_list), // "Henüz harcama yok..."
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // items(liste) { }: listedeki HER eleman için bir satır çizer.
        // key = { it.id }: her satırı id'siyle tanır. Liste değişince sadece değişen satır yeniden çizilir.
        items(uiState.expenses, key = { it.id }) { expense ->
            ExpenseItem(
                expense = expense,
                // Çöp kutusu hemen silmez, sadece onay penceresini bu harcama için açar.
                onDeleteClick = { expenseIdToDelete = expense.id },
                // Kartın geri kalanına dokunulunca dışarıya "bu harcama düzenlensin" de.
                onClick = { onExpenseClick(expense) },
            )
        }
    }

    // Onay penceresi: sadece silinecek bir harcama seçildiyse çizilir.
    // ?.let: expenseToDelete null değilse süslü parantezi çalıştırır, içeride ona "expense" diyoruz.
    expenseToDelete?.let { expense ->
        DeleteExpenseDialog(
            expense = expense,
            onConfirm = {
                onDeleteExpense(expense)   // dışarıya haber ver: "bunu sil" (HomeRoute -> HomeViewModel)
                expenseIdToDelete = null   // pencereyi kapat
            },
            onDismiss = { expenseIdToDelete = null }, // "Vazgeç" ya da pencerenin dışına dokunma: sadece kapat
        )
    }
}

// "Harcama silinsin mi?" penceresi. private: sadece bu dosyanın içinden kullanılabilir.
// AlertDialog: Material 3'ün hazır onay penceresi. Ekranın üstünde açılır, arkası kararır.
@Composable
private fun DeleteExpenseDialog(
    expense: Expense,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        // onDismissRequest: kullanıcı pencerenin dışına dokunursa ya da geri tuşuna basarsa.
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.delete_dialog_title)) },
        // stringResource'a ekstra değerler verince strings.xml'deki %1$s ve %2$s yerine konur:
        // "Kahve (₺75,50) kalıcı olarak silinecek."
        text = {
            Text(
                text = stringResource(
                    R.string.delete_dialog_message,
                    expense.storeName,
                    formatAmount(expense.amountInKurus),
                ),
            )
        },
        // TextButton: arka planı olmayan, sadece yazıdan oluşan buton. Pencerelerde böyle kullanılır.
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = stringResource(R.string.delete_dialog_confirm)) // "Sil"
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.delete_dialog_cancel)) // "Vazgeç"
            }
        },
    )
}

// Listenin en üstündeki bölüm: selam, alt yazı, "Toplam Harcama" ve tutarı, "Son harcamalar" başlığı.
@Composable
private fun HomeHeader(totalInKurus: Long) {
    // Column: içindekileri alt alta dizer.
    Column(modifier = Modifier.padding(bottom = 8.dp)) {
        // Metinler koda gömülmüyor, stringResource ile strings.xml'den okunuyor (çoklu dil için).
        Text(
            text = stringResource(R.string.home_greeting), // "Merhaba!"
            style = MaterialTheme.typography.headlineMedium, // büyük başlık boyutu (temadan)
        )
        Text(
            text = stringResource(R.string.home_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant, // biraz soluk yazı rengi, açık/koyu temaya göre değişir
        )
        Text(
            text = stringResource(R.string.home_total_label), // "Toplam Harcama"
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 16.dp), // alt yazıyla arasına boşluk
        )
        Text(
            text = formatAmount(totalInKurus), // kuruş -> para yazısı: 228665 -> "₺2.286,65"
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = stringResource(R.string.home_recent_expenses), // "Son harcamalar"
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 24.dp),
        )
    }
}

/** Tek bir harcama satırı: solda mağaza + kategori/tarih, sağda tutar ve çöp kutusu. Karta dokunmak = düzenle. */
@Composable
fun ExpenseItem(
    expense: Expense,
    // İki callback de sadece haber verir; kart sonra ne olacağını bilmez.
    onDeleteClick: () -> Unit, // çöp kutusuna basılınca
    onClick: () -> Unit,       // kartın kendisine dokunulunca (düzenleme için)
    modifier: Modifier = Modifier,
) {
    // Card: hafif gölgeli, köşeleri yuvarlak bir kutu.
    // onClick verilince Card dokunulabilir olur: basınca dalga efekti (ripple) çıkar.
    // Çöp kutusu kartın İÇİNDE ama kendi onClick'i var. Ona basınca sadece çöp kutusu çalışır,
    // kartın onClick'i çalışmaz: dokunmayı en içteki dokunulabilir öğe yakalar.
    Card(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        // Row: içindekileri yan yana dizer. Solda bilgiler, sağda tutar ve çöp kutusu.
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically, // hepsini dikeyde ortala
        ) {
            // weight(1f): Row'daki boş alanın tamamını bu Column'a ver; tutar ve çöp kutusu sağa itilir.
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = expense.storeName,
                    style = MaterialTheme.typography.titleMedium,
                )
                // ${ } içindeki kodun sonucu metnin içine yerleşir. Örnek çıktı: "Market · 21 Kasım"
                Text(
                    text = "${stringResource(expense.category.labelRes)} · ${formatDayMonth(expense.date)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = formatAmount(expense.amountInKurus),
                style = MaterialTheme.typography.titleMedium,
            )
            // IconButton: dokunulabilir, yuvarlak bir ikon butonu (48dp dokunma alanı, parmakla rahat basılır).
            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Default.Delete, // Material'ın hazır çöp kutusu ikonu (material-icons-core)
                    // Ekran okuyucu (TalkBack) bu butonu "Harcamayı sil" diye okur.
                    contentDescription = stringResource(R.string.home_delete_expense_description),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant, // soluk renk: dikkat çekmesin, tutar öne çıksın
                )
            }
        }
    }
}

// Android Studio'nun sağdaki Split/Design görünümünde ekranı gösterir.
// Uygulamanın kendisinde çalışmaz, sadece tasarlarken bakmak için.
// showBackground = true: arkasına beyaz zemin koyar.
@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    SmartExpenseTheme {
        HomeScreen(
            uiState = HomeUiState(
                expenses = SampleData.expenses,
                totalInKurus = 228_665,
                isLoading = false,
            ),
            onDeleteExpense = {}, // önizlemede silme yok: boş fonksiyon
            onExpenseClick = {},  // önizlemede düzenleme yok
        )
    }
}

// İkinci önizleme: veritabanı boşken ekran nasıl görünüyor?
@Preview(showBackground = true)
@Composable
private fun HomeScreenEmptyPreview() {
    SmartExpenseTheme {
        // isLoading = false: yükleme bitmiş ve liste gerçekten boş -> "Henüz harcama yok" yazısı görünür.
        HomeScreen(uiState = HomeUiState(isLoading = false), onDeleteExpense = {}, onExpenseClick = {})
    }
}
