/*
 * AddExpenseScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Harcama formunu çizer: başlık, "Mağaza", "Tutar" ve "Tarih" kutuları, kategori çipleri, "Kaydet" butonu.
 *   Aynı form iki modda çalışır:
 *     - Yeni harcama (expenseToEdit = null): kutular boş açılır, başlık "Harcama Ekle".
 *     - Düzenleme (expenseToEdit dolu): kutular o harcamanın değerleriyle dolu açılır,
 *       başlık "Harcamayı Düzenle". Kaydet'te aynı id'li bir kopya (copy) üretilir.
 *   "Tarih" kutusuna dokununca takvim penceresi (DatePickerDialog) açılır; seçilen gün kaydedilir.
 *   Fiş okuma durumunu (scanState) gösterir: okunurken "Fiş okunuyor…" yazısı ve dönen çember,
 *   hata olursa kırmızı mesaj, başarılı olursa fişten okunan değerlerle kutuları BİR KEZ doldurur
 *   (okunurken kullanıcı mağaza ya da tutar yazdıysa onları ezmez; sonra düzeltirse de ezmez; telefon döndürülünce de geri doldurmaz).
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
 *   - ui/util/Formatters.kt  -> parseAmountToKurus ("50,25" -> 5025), formatAmountForInput (4590 -> "45,90"),
 *                               formatFullDate (tarih kutusundaki yazı)
 *   - ui/scan/ReceiptScanState.kt -> fiş okuma durumu (Idle/Loading/Success/Error); scanState parametresi
 *   - data/receipt/ScannedReceipt.kt -> Success içindeki fişten okunan değerler (boş olanlar atlanır)
 *   - res/values/strings.xml -> add_expense_..., edit_expense_title, date_picker_..., scan_... metinleri; kategori adları da
 *                               (Category.kt'deki labelRes üzerinden) buradan gelir
 *   - ui/theme/Theme.kt      -> SmartExpenseTheme (sadece önizlemede)
 *   - data/SampleData.kt     -> düzenleme önizlemesindeki örnek harcama (sadece önizlemede)
 *
 * Bu dosyayı kullanan:
 *   - ui/addexpense/ExpenseFormRoute.kt -> formu çizer; onSave'de gelen harcamaya fromReceipt'i yazıp
 *                        MainActivity'ye verir. MainActivity:
 *                     -> "add_expense" adresinde: MainViewModel.addExpense ile kaydeder, sekmeye döner,
 *                        "… kaydedildi · GERİ AL" bildirimini gösterir. ReceiptScanViewModel'in canlı
 *                        scanState'i de forma gelir.
 *                     -> "edit_expense/{expenseId}" adresinde: expenseToEdit ile dolu çizilir; onSave'de
 *                        MainViewModel.updateExpense çağrılır ve sekmeye geri dönülür (scanState Idle).
 */
package com.eren.smartexpense.ui.addexpense

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.SampleData
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.receipt.ScannedReceipt
import com.eren.smartexpense.ui.scan.ReceiptScanState
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.util.formatAmountForInput
import com.eren.smartexpense.ui.util.formatFullDate
import com.eren.smartexpense.ui.util.isAmountIncomplete
import com.eren.smartexpense.ui.util.parseAmountToKurus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

// Takvim penceresi (DatePicker) tarihi "UTC milisaniye" olarak ister/verir; biz LocalDate kullanıyoruz.
// Bir günde 86_400_000 milisaniye var (24 saat x 60 dk x 60 sn x 1000). Saat dilimi karışmasın diye
// iki yönde de UTC kullanıyoruz; yoksa gece yarısına yakın saat dilimlerinde seçilen gün bir kayabilir.
private const val MILLIS_PER_DAY = 86_400_000L

/** 2026-12-03 -> o günün UTC gece yarısı (milisaniye). */
private fun LocalDate.toUtcMillis(): Long = toEpochDay() * MILLIS_PER_DAY

/** UTC milisaniye -> LocalDate (takvimden seçilen günü geri çevirir). */
private fun utcMillisToLocalDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

// @OptIn: DatePicker şimdilik "deneysel" işaretli; "bunu bilerek kullanıyorum" diyoruz.
@OptIn(ExperimentalMaterial3Api::class)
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
    // Fiş okumanın durumu (ReceiptScanViewModel verir). Varsayılan Idle: fiş okuma yok, form eskisi gibi.
    // Varsayılan değeri (= Idle) olduğu için çağıran bu parametreyi yazmak zorunda değil (düzenleme ekranı yazmaz).
    scanState: ReceiptScanState = ReceiptScanState.Idle,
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

    // Tarih: LocalDate Bundle'a girmediği için (rememberSaveable sadece basit şeyleri saklar) tarihi
    // "gün numarası" (Long) olarak tutuyoruz: toEpochDay() 1970-01-01'den bu yana geçen gün sayısıdır.
    // mutableLongStateOf: Long'a özel mutableStateOf (kutulamadan daha verimli).
    var dateEpochDay by rememberSaveable {
        mutableLongStateOf((expenseToEdit?.date ?: LocalDate.now()).toEpochDay())
    }
    // Takvim penceresi açık mı? Yan çevirince pencere kapanıp kalmasın diye saveable.
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    // Fiş sonucu forma uygulandı mı? Aşağıdaki LaunchedEffect'e bak.
    var scanApplied by rememberSaveable { mutableStateOf(false) }

    // LaunchedEffect(scanState): scanState her değiştiğinde (ve ilk çizimde) süslü parantezi bir kez çalıştırır.
    // Fiş okunup Success gelince kutuları dolduruyoruz. Sadece fişte bulunan (null olmayan) alanlar yazılır,
    // gerisi olduğu gibi kalır; mağaza ve tutar da kullanıcı yazmadıysa (kutu boşsa) doldurulur.
    // scanApplied neden var? Telefon yan çevrilince ekran baştan kurulur ve bu blok Success ile TEKRAR çalışır.
    // Bayrak olmasa kullanıcının düzelttiği mağaza adı fişteki eski adla ezilirdi. Bayrak da rememberSaveable
    // olduğu için döndürmeden sağ çıkar.
    LaunchedEffect(scanState) {
        if (scanState is ReceiptScanState.Success && !scanApplied) {
            val receipt: ScannedReceipt = scanState.receipt
            // Mağaza ve tutar sadece kutu hâlâ BOŞSA yazılır: kullanıcı "Fiş okunuyor…" sürerken kendisi
            // bir şey yazmış olabilir, onu fişle ezmeyelim. (Tarih ve kategori her zaman bir değerle
            // başladığı için "boş" diye bir durumları yok; onlar fişten gelen değerle değişir.)
            if (storeName.isBlank()) receipt.storeName?.let { storeName = it }
            if (amountText.isBlank()) receipt.amountInKurus?.let { amountText = formatAmountForInput(it) }
            receipt.date?.let { dateEpochDay = it.toEpochDay() }
            receipt.category?.let { selectedCategory = it }
            scanApplied = true
        }
    }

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

        // Fiş okuma durumu. when: scanState'in türüne göre biri çalışır.
        // Idle ve Success'te gösterilecek bir şey yok (Success'te zaten kutular doluyor).
        when (scanState) {
            ReceiptScanState.Loading -> Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
                Text(stringResource(R.string.scan_loading)) // "Fiş okunuyor…"
            }
            is ReceiptScanState.Error -> Text(
                text = stringResource(scanState.messageRes),
                color = MaterialTheme.colorScheme.error,
            )
            ReceiptScanState.Idle, is ReceiptScanState.Success -> Unit
        }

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

        // Tarih kutusu. readOnly: klavye açılmaz, yazı elle değiştirilmez; sadece seçilen gün görünür.
        // Sorun: salt okunur kutu dokunmaları güvenilir şekilde iletmiyor. Çözüm: kutunun üstüne,
        // kutuyla aynı boyda (matchParentSize) görünmez bir Box koyup dokunmayı onun yakalamasını sağlıyoruz.
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = formatFullDate(LocalDate.ofEpochDay(dateEpochDay)),
                onValueChange = { },
                readOnly = true,
                label = { Text(stringResource(R.string.add_expense_date_label)) }, // "Tarih"
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable { showDatePicker = true },
            )
        }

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
                    //    id ve not eskisinden aynen gelir. id aynı olduğu için Room hangi satırı
                    //    güncelleyeceğini bilir (@Update). Tarih artık formdan geliyor: değiştirilmediyse
                    //    eski tarihle aynıdır (dateEpochDay eski tarihle başlamıştı).
                    //  - Yeni (expenseToEdit null, ?: sağ tarafı çalışır): sıfırdan bir Expense oluşturulur.
                    val expense = expenseToEdit?.copy(
                        storeName = storeName.trim(),
                        amountInKurus = amountInKurus,
                        date = LocalDate.ofEpochDay(dateEpochDay),
                        category = selectedCategory,
                    ) ?: Expense(
                        // 0 = henüz numarası yok; Room kaydederken sıradaki numarayı verir (autoGenerate).
                        id = 0,
                        storeName = storeName.trim(), // baştaki/sondaki boşluklar kaydedilmesin
                        amountInKurus = amountInKurus,
                        date = LocalDate.ofEpochDay(dateEpochDay), // formdaki tarih (varsayılan bugün)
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

    // Takvim penceresi. showDatePicker true iken çizilir; false olunca hiç çizilmez.
    // rememberDatePickerState burada (if içinde) olduğu için pencere her açıldığında seçili günle baştan kurulur.
    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.ofEpochDay(dateEpochDay).toUtcMillis(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false }, // dışına dokunma / geri tuşu
            confirmButton = {
                TextButton(
                    onClick = {
                        // selectedDateMillis null olabilir (hiçbir gün seçili değilse); o zaman tarih değişmez.
                        datePickerState.selectedDateMillis?.let {
                            dateEpochDay = utcMillisToLocalDate(it).toEpochDay()
                        }
                        showDatePicker = false
                    },
                ) { Text(stringResource(R.string.date_picker_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.date_picker_cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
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

// Fiş okunurken görünen hali: başlığın altında dönen çember ve "Fiş okunuyor…".
@Preview(showBackground = true)
@Composable
private fun AddExpenseScreenLoadingPreview() {
    SmartExpenseTheme {
        AddExpenseScreen(onSave = { }, scanState = ReceiptScanState.Loading)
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
