/*
 * AddExpenseScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Harcama formunu çizer: başlık, "Mağaza" ve "Tutar" kutuları, kategori çipleri, "Kaydet" butonu.
 *   Aynı form iki modda çalışır:
 *     - Yeni harcama (expenseToEdit = null): kutular boş açılır, başlık "Harcama Ekle".
 *     - Düzenleme (expenseToEdit dolu): kutular o harcamanın değerleriyle dolu açılır,
 *       başlık "Harcamayı Düzenle". Kaydet'te aynı id'li bir kopya (copy) üretilir.
 *   Yazılanları ekranın kendi hafızasında (rememberSaveable) tutar; telefon yan çevrilince silinmez.
 *   Mağaza boşsa ya da tutar geçersizse "Kaydet" basılamaz. Geçersiz tutarda kutu kırmızı olur
 *   ve altında açıklama çıkar.
 *
 * Ne işe yarar:
 *   MVVM'deki UI katmanı: kullanıcının harcamayı elle girdiği ekran. Harcamayı kendisi kaydetmez,
 *   nereye gideceğini de bilmez; hazırladığı Expense'i onSave callback'i (geri çağırma) ile dışarı verir.
 *   Ana sayfadaki "+" butonu formu boş açar, bir harcama kartına dokunmak dolu açar.
 *   "Kaydet" ya da geri tuşu formu kapatır.
 *   Neden tek form? İki ayrı ekran yazsaydık kutular, çipler ve doğrulama iki kez yazılırdı.
 *
 * Kullandığı dosyalar:
 *   - data/model/Expense.kt  -> Kaydet'te oluşturulan (ya da kopyalanan) harcama
 *   - data/model/Category.kt -> kategori listesi (entries) ve her birinin adı (labelRes)
 *   - ui/util/Formatters.kt  -> parseAmountToKurus ("50,25" -> 5025), formatAmountForInput (4590 -> "45,90")
 *   - res/values/strings.xml -> add_expense_... ve edit_expense_title metinleri; kategori adları da
 *                               (Category.kt'deki labelRes üzerinden) buradan gelir
 *   - ui/theme/Theme.kt      -> SmartExpenseTheme (sadece önizlemede)
 *   - data/SampleData.kt     -> düzenleme önizlemesindeki örnek harcama (sadece önizlemede)
 *
 * Bu dosyayı kullanan:
 *   - MainActivity.kt -> "add_expense" adresinde formu boş çizer. onSave'de harcamayı
 *                        HomeViewModel.addExpense'e verir (o da Repository üzerinden Room'a kaydettirir)
 *                        ve ana sayfaya geri döner.
 *                     -> "edit_expense/{expenseId}" adresinde expenseToEdit ile dolu çizer. onSave'de
 *                        HomeViewModel.updateExpense çağrılır ve ana sayfaya geri dönülür.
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
import com.eren.smartexpense.ui.util.isAmountIncomplete
import com.eren.smartexpense.ui.util.parseAmountToKurus
import java.time.LocalDate

@Composable
fun AddExpenseScreen(
    // onSave: "Kaydet"e basılınca hazırlanan harcamayla çağrılan callback (geri çağırma).
    // (Expense) -> Unit: bir Expense alan, bir şey döndürmeyen fonksiyon tipi.
    // Ne yapılacağına bu ekranı çağıran yer karar verir (uygulamada ViewModel'e iletir,
    // Preview'da hiçbir şey yapmaz).
    onSave: (Expense) -> Unit,
    modifier: Modifier = Modifier,
    // Düzenlenecek harcama. null -> "yeni harcama" modu, dolu -> "düzenleme" modu.
    // Expense?: soru işareti "null olabilir" demek.
    // = null: varsayılan değer. "+" ile açarken bu parametreyi hiç yazmamıza gerek kalmaz.
    expenseToEdit: Expense? = null,
) {
    // Ekranın kendi hafızası: kullanıcı her harf yazdığında bu değişkenler güncellenir.
    // mutableStateOf(...): değeri değişince Compose'a "yeniden çiz" diye haber veren bir kutu.
    // rememberSaveable { }: Compose bu fonksiyonu her değişiklikte baştan çalıştırır. Değer hatırlanmasa
    //   kutu her seferinde ilk değerine döner, yazdığın harf anında silinirdi.
    //   Düz remember da hatırlar ama telefon yan çevrilince ekran baştan kurulduğu için unutur.
    //   rememberSaveable değeri Android'in saklama kutusuna (Bundle) da koyar, döndürmeden sonra geri alır.
    //   Bundle'a sadece basit şeyler girer: String, sayı, Boolean, enum (Category gibi)...
    // by: .value yazmadan kullanmak için (getValue ve setValue import'ları bunun için).
    // var: değeri değişecek, o yüzden val değil.
    //
    // Başlangıç değerleri: düzenlemedeysek eski harcamanınkiler, değilsek boş.
    // ?.  -> güvenli çağrı: "expenseToEdit null değilse alanına bak, null ise sonuç da null olsun"
    // ?:  -> Elvis operatörü: "soldaki null ise sağdakini kullan"
    // ÖNEMLİ: rememberSaveable başlangıç değerini SADECE ilk çizimde hesaplar. Sonra kutu kendi değerini
    // tutar. (Her seferinde hesaplasaydı her harfte eski değere geri dönerdi.)
    var storeName by rememberSaveable { mutableStateOf(expenseToEdit?.storeName ?: "") }
    // Tutar kutuda yazı olarak durur ("50,25" gibi), çünkü yazılırken yarım haldedir ("50," gibi).
    // Düzenlemede kuruşu kutuya yazılacak hale çeviriyoruz: 4590 -> "45,90" (Formatters.kt).
    // let: "null değilse süslü parantezdekini bu değerle (it) çalıştır".
    var amountText by rememberSaveable {
        mutableStateOf(expenseToEdit?.let { formatAmountForInput(it.amountInKurus) } ?: "")
    }
    // Seçili kategori. Yeni harcamada "Diğer" seçili gelir; kullanıcı hiç seçmezse de harcama kategorisiz kalmaz.
    var selectedCategory by rememberSaveable { mutableStateOf(expenseToEdit?.category ?: Category.OTHER) }

    // Yazıyı kuruşa çeviriyoruz (Formatters.kt); geçersizse null.
    // Her harfte Compose bu fonksiyonu yeniden çalıştırdığı için bu değer hep güncel.
    val amountInKurus = parseAmountToKurus(amountText)

    // Hata sadece bir şey yazılmışsa ve geçerli bir tutar değilse gösterilir.
    // Boş kutuda göstermiyoruz: kullanıcı daha yazmadan form kırmızı açılmasın.
    // Yarım yazılmış tutarda da göstermiyoruz ("50," gibi; Formatters.kt -> isAmountIncomplete):
    // kullanıcı bir sonraki rakamı yazmak üzere, her virgülde kutunun kızarması rahatsız eder.
    // "Kaydet" yine kapalı kalır, çünkü amountInKurus o an null.
    val showAmountError = amountText.isNotBlank() && amountInKurus == null && !isAmountIncomplete(amountText)

    Column(
        modifier = modifier
            .fillMaxSize()
            // verticalScroll: içerik ekrana sığmazsa (ör. telefon yan çevrilince) yukarı-aşağı kaydırılabilsin.
            // Yoksa "Kaydet" butonu ekranın altında kalıp hiç görünmez.
            // rememberScrollState: ne kadar kaydırıldığını hatırlayan durum.
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp), // öğeler arasında 16dp boşluk
    ) {
        Text(
            // if bir değer üretebilir: düzenlemedeysek "Harcamayı Düzenle", değilsek "Harcama Ekle".
            text = stringResource(
                if (expenseToEdit != null) R.string.edit_expense_title else R.string.add_expense_title,
            ),
            style = MaterialTheme.typography.headlineMedium,
        )

        // OutlinedTextField: çerçeveli yazı kutusu. Kutu yazıyı kendisi tutmaz, ne göstereceğini biz söyleriz.
        // value: kutuda görünen yazı.
        // onValueChange: kullanıcı bir harf yazınca/silince yeni yazıyla (it) çağrılır.
        //   Biz de onu storeName'e koyarız -> storeName değişir -> Compose kutuyu yeni yazıyla çizer.
        OutlinedTextField(
            value = storeName,
            onValueChange = { storeName = it },
            label = { Text(stringResource(R.string.add_expense_store_label)) }, // kutunun üstündeki küçük etiket
            singleLine = true, // tek satır: Enter alt satıra geçirmez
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
            // forEach: listedeki her kategori için süslü parantezin içini bir kez çalıştırır.
            Category.entries.forEach { category ->
                // FilterChip: seçilebilir küçük etiket. Seçiliyse içi dolu görünür.
                FilterChip(
                    // Bu çip seçili kategori mi? (== karşılaştırır, sonuç true/false)
                    selected = category == selectedCategory,
                    // Basılınca seçim bu kategori olur -> Compose bütün çipleri yeniden çizer,
                    // eski seçili çip kendiliğinden boşalır.
                    onClick = { selectedCategory = category },
                    // Kategorinin adı: Category.kt'deki labelRes -> strings.xml ("Market" gibi).
                    label = { Text(stringResource(category.labelRes)) },
                )
            }
        }

        Button(
            onClick = {
                // amountInKurus'un tipi Long? ama Expense düz Long istiyor.
                // if içinde Kotlin "burada null olamaz" diye anlar ve Long kabul eder (smart cast).
                if (amountInKurus != null) {
                    // İki durum var:
                    //  - Düzenleme: eski harcamanın KOPYASI (copy), sadece formdaki 3 alan değiştirilerek.
                    //    id, tarih ve not eskisinden aynen gelir. id aynı olduğu için Room hangi satırı
                    //    güncelleyeceğini bilir (@Update). Tarih de değişmez: dünkü harcama düne ait kalır.
                    //  - Yeni (expenseToEdit null, ?: sağ tarafı çalışır): sıfırdan bir Expense oluşturulur.
                    val expense = expenseToEdit?.copy(
                        storeName = storeName.trim(),
                        amountInKurus = amountInKurus,
                        category = selectedCategory,
                    ) ?: Expense(
                        // 0 = henüz numarası yok; Room kaydederken sıradaki numarayı verir (autoGenerate).
                        id = 0,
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

// @Preview: Android Studio'nun Split/Design görünümünde formu emülatörsüz gösterir.
// Önizlemede kutulara yazamazsın; denemek için Preview'daki "Interactive Mode" ya da emülatör gerekir.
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
