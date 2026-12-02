/*
 * AddExpenseScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Yeni harcama ekleme formunu çizer: başlık, "Mağaza" kutusu, "Tutar" kutusu
 *   ve kategori çipleri, en altta "Kaydet" butonu. Kullanıcının yazdıklarını ve seçtiği
 *   kategoriyi ekranın kendi küçük hafızasında (rememberSaveable + mutableStateOf) tutar.
 *   Telefon yan çevrilse de yazılanlar silinmez.
 *   "Kaydet"e basılınca bunlardan bir Expense yapıp onSave ile dışarıya verir.
 *   Mağaza boşsa ya da tutar geçersizse "Kaydet" basılamaz.
 *   Tutar kutusuna geçersiz bir şey yazılırsa kutu kırmızı olur ve altında açıklama çıkar.
 *   İki modu var:
 *     - Yeni harcama (expenseToEdit = null): kutular boş açılır, başlık "Harcama Ekle".
 *     - Düzenleme (expenseToEdit dolu): kutular o harcamanın değerleriyle dolu açılır,
 *       başlık "Harcamayı Düzenle". Kaydet'te aynı id'li bir kopya (copy) üretilir.
 *
 * Ne işe yarar:
 *   Kullanıcının harcamayı elle girebileceği ekran.
 *   Harcamayı kendisi kaydetmez, nereye gideceğini bilmez. Sadece onSave ile haber verir.
 *   Ana sayfadaki "+" butonu bu ekranı boş açar, bir harcama kartına dokunmak dolu açar.
 *   "Kaydet" ya da geri tuşu kapatır. Aynı formu iki iş için kullanıyoruz; iki ayrı ekran yazsaydık
 *   kutuların, çiplerin ve doğrulamanın hepsi iki kez yazılırdı.
 *
 * Kullandığı dosyalar:
 *   - data/model/Expense.kt  -> Kaydet'te oluşturulan harcama
 *   - data/model/Category.kt -> kategori listesi (entries) ve her birinin adı (labelRes)
 *   - ui/util/Formatters.kt  -> parseAmountToKurus ("50,25" -> 5025), formatAmountForInput (4590 -> "45,90")
 *   - res/values/strings.xml -> add_expense_..., edit_expense_title metinleri (kategori adları Category.kt üzerinden buradan)
 *   - ui/theme/Theme.kt      -> SmartExpenseTheme (sadece önizlemede)
 *   - data/SampleData.kt     -> düzenleme önizlemesindeki örnek harcama (sadece önizlemede)
 *
 * Bu dosyayı kullanan:
 *   - MainActivity.kt -> NavHost'taki "add_expense" adresinde çiziyor. onSave'e verdiği kod
 *                        harcamayı HomeViewModel'e verip (o da veritabanına kaydettiriyor) ana sayfaya geri dönüyor.
 *                     -> "edit_expense/{expenseId}" adresinde expenseToEdit ile dolu çiziyor; onSave'de
 *                        HomeViewModel.updateExpense çağrılıyor.
 */
package com.eren.smartexpense.ui.addexpense

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.SampleData
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.formatAmountForInput
import com.eren.smartexpense.ui.util.parseAmountToKurus
import java.time.LocalDate

@Composable
fun AddExpenseScreen(
    // Callback: "Kaydet"e basılınca hazırlanan harcamayla çağrılan fonksiyon.
    // (Expense) -> Unit: bir Expense alır, hiçbir şey döndürmez.
    // Form harcamanın nereye gideceğini bilmez. Ne yapılacağına bu ekranı çağıran yer karar verir
    // (uygulamada ViewModel'e ekler, Preview'da hiçbir şey yapmaz).
    onSave: (Expense) -> Unit,
    modifier: Modifier = Modifier,
    // Düzenlenecek harcama. null ise form "yeni harcama" modunda (boş açılır),
    // doluysa "düzenleme" modunda (kutular bu harcamanın değerleriyle dolu açılır).
    // = null: varsayılan değer. "+" ile açarken bu parametreyi hiç yazmamıza gerek yok.
    // Expense?: soru işareti "null olabilir" demek.
    expenseToEdit: Expense? = null,
) {
    // Ekranın kendi hafızası. Kullanıcı her harf yazdığında bu değişkenler güncelleniyor.
    // mutableStateOf(""): değişince Compose'a haber veren bir kutu, başta boş yazı.
    // rememberSaveable { }: Compose bu fonksiyonu tekrar tekrar çalıştırır. Hatırlamasa
    //   her seferinde kutu baştan "" olurdu ve yazdığın harf anında silinirdi.
    //   Düz remember da bunu yapar ama telefon yan çevrilince ekran baştan kurulduğu için unutur.
    //   rememberSaveable değeri Android'in ekran-döndürme kasasına (Bundle) da koyar,
    //   ekran yeniden kurulunca oradan geri alır. Yani form döndürmede silinmez.
    //   Kasaya sadece basit şeyler girer: String, sayı, Boolean, enum (Category gibi)...
    // by: .value yazmadan kullanmak için (getValue ve setValue import'ları bunun için).
    // var: değeri değişecek, o yüzden val değil.
    //
    // Başlangıç değerleri: düzenlemedeysek eski harcamanın değerleri, değilsek boş.
    // ?.  -> "expenseToEdit null değilse alanına bak, null ise sonuç da null olsun" (güvenli çağrı)
    // ?:  -> "soldaki null ise sağdakini kullan" (Elvis operatörü)
    // Bu değerler SADECE ilk çizimde kullanılır. Sonra kullanıcı yazdıkça kutu kendi değerini tutar,
    // rememberSaveable baştaki değeri bir daha hesaplamaz. (Yoksa her harfte eski değere geri dönerdi.)
    var storeName by rememberSaveable { mutableStateOf(expenseToEdit?.storeName ?: "") }
    // Tutar kutuda yazı olarak duruyor ("50,25" gibi), çünkü yazılırken yarım haldedir ("50," gibi).
    // Düzenlemede kuruşu kutuya yazılacak hale çeviriyoruz: 4590 -> "45,90" (Formatters.kt).
    // let: "null değilse süslü parantezdekini bununla çalıştır".
    var amountText by rememberSaveable {
        mutableStateOf(expenseToEdit?.let { formatAmountForInput(it.amountInKurus) } ?: "")
    }
    // Seçili kategori. Yeni harcamada "Diğer" seçili, kullanıcı hiç seçmezse harcama boşta kalmasın diye.
    var selectedCategory by rememberSaveable { mutableStateOf(expenseToEdit?.category ?: Category.OTHER) }

    // Yazıyı kuruşa çeviriyoruz (Formatters.kt). Geçersizse null.
    // Her harf yazıldığında Compose bu fonksiyonu yeniden çalıştırdığı için bu değer de hep güncel.
    val amountInKurus = parseAmountToKurus(amountText)

    // Hata sadece bir şey yazılmışsa ve geçerli bir tutar değilse gösterilir.
    // Boş kutuda hata göstermiyoruz: kullanıcı daha yazmadan form kırmızı açılmasın.
    val showAmountError = amountText.isNotBlank() && amountInKurus == null

    Column(
        modifier = modifier
            .fillMaxSize()
            // verticalScroll: içerik ekrana sığmazsa (ör. telefon yan çevrilince) yukarı-aşağı kaydırılabilsin.
            // Yoksa "Kaydet" butonu ekranın altında kalıp hiç görünmüyordu.
            // rememberScrollState: ne kadar kaydırıldığını hatırlayan durum (kaydırınca ekran yeniden çizilir).
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp), // kutular arasında 16dp boşluk
    ) {
        Text(
            // if bir değer üretebilir: düzenlemedeysek "Harcamayı Düzenle", değilsek "Harcama Ekle".
            text = stringResource(
                if (expenseToEdit != null) R.string.edit_expense_title else R.string.add_expense_title,
            ),
            style = MaterialTheme.typography.headlineMedium,
        )

        // OutlinedTextField: çerçeveli yazı kutusu.
        // value: kutuda ne yazacağı. Kutu kendi içinde yazı tutmaz, ne göstereceğini biz söylüyoruz.
        // onValueChange: kullanıcı bir harf yazınca/silince yeni yazıyla (it) çağrılıyor.
        //   Biz de onu storeName'e koyuyoruz -> storeName değişti -> Compose kutuyu yeni yazıyla çiziyor.
        OutlinedTextField(
            value = storeName,
            onValueChange = { storeName = it },
            label = { Text(stringResource(R.string.add_expense_store_label)) }, // kutunun üstündeki küçük etiket
            singleLine = true, // Enter'a basınca alt satıra geçmesin
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text(stringResource(R.string.add_expense_amount_label)) },
            singleLine = true,
            // KeyboardType.Decimal: bu kutuya dokununca harfli klavye yerine rakam klavyesi açılsın.
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            // isError: true ise çerçeve, etiket ve imleç temanın hata rengine (kırmızı) döner.
            isError = showAmountError,
            // supportingText: kutunun altındaki küçük yazı yuvası. Hata yoksa içi boş kalır.
            // Boş olsa da yer tutar, böylece hata çıkınca altındaki çipler ve buton aşağı zıplamaz.
            supportingText = {
                if (showAmountError) {
                    Text(stringResource(R.string.add_expense_amount_error)) // "Geçerli bir tutar gir (ör. 125,50)"
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            text = stringResource(R.string.add_expense_category_label), // "Kategori"
            style = MaterialTheme.typography.titleMedium,
        )
        // FlowRow: Row gibi yan yana dizer ama satır dolunca kalanları alt satıra indirir.
        // 8 çip tek satıra sığmadığı için normal Row yerine bunu kullanıyoruz.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { // çipler arasında yatay boşluk
            // Category.entries: enum'daki bütün kategoriler. Category.kt'ye yeni kategori eklenirse
            // burada kendiliğinden görünür, bu dosyaya dokunmak gerekmez.
            // forEach: listedeki her kategori için süslü parantezin içini bir kez çalıştırır (8 kez).
            Category.entries.forEach { category ->
                // FilterChip: seçilebilir küçük etiket. Seçiliyse içi dolu olur.
                FilterChip(
                    // Bu çip seçili olan kategori mi? (== karşılaştırır, sonuç true/false)
                    selected = category == selectedCategory,
                    // Basılınca seçimi bu kategori yap -> Compose bütün çipleri yeniden çizer,
                    // eski seçili çip kendiliğinden boşalır.
                    onClick = { selectedCategory = category },
                    // Kategorinin adı Category.kt'deki labelRes ile strings.xml'den geliyor ("Market" gibi).
                    label = { Text(stringResource(category.labelRes)) },
                )
            }
        }

        Button(
            onClick = {
                // amountInKurus'un tipi Long? ama Expense düz Long istiyor.
                // if içinde Kotlin "burada null olamaz" diye anlıyor ve Long kabul ediyor (smart cast).
                if (amountInKurus != null) {
                    // İki durum var:
                    //  - Düzenleme: eski harcamanın KOPYASINI (copy) sadece formdaki 3 alanı değiştirerek yapıyoruz.
                    //    id, tarih ve not eskisinden aynen geliyor. id aynı olduğu için Room hangi satırı
                    //    güncelleyeceğini biliyor (@Update). Tarih de değişmiyor: dünkü harcama düne ait kalıyor.
                    //  - Yeni: sıfırdan bir Expense oluşturuyoruz.
                    val expense = expenseToEdit?.copy(
                        storeName = storeName.trim(),
                        amountInKurus = amountInKurus,
                        category = selectedCategory,
                    ) ?: Expense(
                        id = 0, // yeni harcama: 0 bırakıyoruz, veritabanına kaydedilirken Room sıradaki numarayı veriyor (autoGenerate)
                        storeName = storeName.trim(), // baştaki/sondaki boşluklar kaydedilmesin
                        amountInKurus = amountInKurus,
                        date = LocalDate.now(), // şimdilik hep bugün
                        category = selectedCategory,
                    )
                    onSave(expense)
                }
            },
            // enabled = false iken buton soluk görünür ve basılamaz.
            // isNotBlank: boş ya da sadece boşluk değil. &&: iki koşul da doğru olmalı.
            enabled = storeName.isNotBlank() && amountInKurus != null,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.add_expense_save)) // "Kaydet"
        }
    }
}

// Android Studio'da Split/Design görünümünde formu gösterir.
// Önizlemede kutulara yazamazsın; yazmayı denemek için Preview'daki "Interactive Mode" düğmesi ya da emülatör gerekir.
@Preview(showBackground = true)
@Composable
private fun AddExpenseScreenPreview() {
    SmartExpenseTheme {
        AddExpenseScreen(onSave = { }) // Önizlemede Kaydet'e basılınca hiçbir şey olmasın
    }
}

// Düzenleme modunun önizlemesi: kutular SampleData'daki ilk harcamayla dolu görünür.
@Preview(showBackground = true)
@Composable
private fun EditExpenseScreenPreview() {
    SmartExpenseTheme {
        AddExpenseScreen(onSave = { }, expenseToEdit = SampleData.expenses.first())
    }
}
