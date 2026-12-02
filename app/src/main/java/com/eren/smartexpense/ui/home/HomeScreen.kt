/*
 * HomeScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Ana sayfanın görüntüsünü çizer. Üstte selam, alt yazı ve toplam harcama;
 *   altında her harcama için bir kart (mağaza, kategori · tarih, tutar).
 *
 * Ne işe yarar:
 *   Kullanıcının uygulamayı açınca gördüğü ilk ekran. Bu dosya sadece çizer:
 *   verinin nereden geldiğini bilmez, kendisine verilen listeyi gösterir.
 *   Bu sayede aynı ekranı sahte veriyle (Preview) de gerçek veriyle de kullanabiliyoruz.
 *
 * İçindeki parçalar:
 *   - HomeScreen         -> sayfanın tamamı (dışarıdan çağrılan bu)
 *   - HomeHeader         -> listenin en üstündeki başlık bölümü (sadece bu dosyada kullanılıyor)
 *   - ExpenseItem        -> tek bir harcama kartı
 *   - HomeScreenPreview / HomeScreenEmptyPreview -> Android Studio'daki önizlemeler (dolu ve boş liste), uygulamada görünmez
 *
 * Kullandığı dosyalar:
 *   - data/model/Expense.kt   -> listedeki her eleman bir Expense
 *   - ui/util/Formatters.kt   -> formatAmount (para), formatDayMonth (tarih)
 *   - res/values/strings.xml  -> ekrandaki metinler (R.string.home_...)
 *   - ui/theme/Theme.kt       -> SmartExpenseTheme (sadece önizlemede)
 *   - data/SampleData.kt      -> örnek liste (sadece önizlemede)
 *
 * Bu dosyayı kullanan:
 *   - MainActivity.kt -> NavHost'taki "home" adresinde HomeScreen'i ekrana koyuyor
 *
 * Not: Bu dosya hiçbir hesap yapmaz. Liste veritabanından (Room) gelir; liste ve toplam HomeViewModel'de hazırlanıp
 * HomeUiState paketi (uiState) içinde MainActivity üzerinden buraya gelir.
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
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
 * @Composable: Composable bir fonksiyon değer döndürmez. Ekranda ne görünmesi gerektiğini anlatır.
 * Veri değiştiğinde Compose bu fonksiyonu yeniden çalıştırır ve ekranı günceller.
 */
@Composable
fun HomeScreen(
    uiState: HomeUiState,                // Ekranın göstereceği her şey: liste + hazır toplam (ViewModel'den).
    modifier: Modifier = Modifier,       // Çağıran yer dışarıdan boşluk/boyut verebilsin diye. Verilmezse boş Modifier.
) {
    // Burada artık hesap yok. Toplamı HomeViewModel hesaplayıp uiState.totalInKurus içinde hazır gönderiyor.

    // LazyColumn: Kaydırılabilir liste. Sadece ekranda görünen satırları çizer.
    LazyColumn(
        // Küçük harfli modifier: MainActivity'den gelen padding'i kullanmak için.
        // Büyük harfli Modifier yazsaydık o boşluk kaybolur, yazılar saatin altına girerdi.
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp), // listenin tamamının kenarlardan boşluğu
        verticalArrangement = Arrangement.spacedBy(8.dp), // satırlar arasında 8dp boşluk
    ) {
        // item { }: Listeye TEK bir eleman ekler (burada başlık).
        item {
            HomeHeader(totalInKurus = uiState.totalInKurus)
        }

        // Veritabanı boşsa (uygulama ilk kez açıldı) liste yerine bir yönlendirme yazısı göster.
        // Böylece kullanıcı boş bir ekranla karşılaşıp "bozuk mu?" diye düşünmez.
        if (uiState.expenses.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.home_empty_list), // "Henüz harcama yok..."
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // items(liste) { }: Listedeki HER eleman için bir satır çizer.
        // key = { it.id }: her satırı id'siyle tanır. Liste değişince sadece değişen satır yeniden çizilir.
        items(uiState.expenses, key = { it.id }) { expense ->
            ExpenseItem(expense = expense)
        }
    }
}

// Listenin en üstündeki bölüm: selam, alt yazı, "Toplam Harcama" ve tutarı, "Son harcamalar" başlığı.
// private: sadece bu dosyanın içinden kullanılabilir.
@Composable
private fun HomeHeader(totalInKurus: Long) {
    // Column: içindekileri alt alta dizer.
    Column(modifier = Modifier.padding(bottom = 8.dp)) {
        // Metinler koda yazılmıyor, strings.xml'den geliyor (stringResource).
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
            text = formatAmount(totalInKurus), // 228665 -> "₺2.286,65"
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = stringResource(R.string.home_recent_expenses), // "Son harcamalar"
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 24.dp),
        )
    }
}

/** Tek bir harcama satırı: solda mağaza + kategori/tarih, sağda tutar. */
@Composable
fun ExpenseItem(
    expense: Expense,
    modifier: Modifier = Modifier,
) {
    // Card: hafif gölgeli, köşeleri yuvarlak bir kutu.
    Card(modifier = modifier.fillMaxWidth()) {
        // Row: içindekileri yan yana dizer. Solda bilgiler, sağda tutar.
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically, // tutarı dikeyde ortala
        ) {
            // weight(1f): Row'daki boş alanın tamamını bu Column'a ver, tutarı sağa it.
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
            )
        )
    }
}

// İkinci önizleme: veritabanı boşken ekran nasıl görünüyor?
@Preview(showBackground = true)
@Composable
private fun HomeScreenEmptyPreview() {
    SmartExpenseTheme {
        HomeScreen(uiState = HomeUiState()) // boş paket: liste yok, toplam 0
    }
}
