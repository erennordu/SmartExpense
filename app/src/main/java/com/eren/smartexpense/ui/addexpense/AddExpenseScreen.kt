/*
 * AddExpenseScreen.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   HCI "Fişi kontrol et" ekranı: harcama formunun asıl gövdesi. Aynı form üç modda çalışır:
 *     - Fişten okuma (scanState Loading/Success): başlık "Fişi kontrol et", üstte yapay zekâ bannerı,
 *       alanlarda "✓ Emin" / "⚠ Kontrol et" etiketleri, altta "Yapay zekâ hata yapabilir" uyarısı.
 *     - Elle ekleme (expenseToEdit = null, tarama yok): başlık "Harcama ekle", etiket ve banner yok.
 *     - Düzenleme (expenseToEdit dolu): başlık "Harcamayı düzenle", kutular o harcamanın değeriyle dolu.
 *   Kullanıcı bir alanı düzeltince o alanın güven etiketi kalkar (editedMask).
 *   Klavye açılınca içerik klavyenin üstüne çıkar (imePadding).
 *   Alanlar kart olarak çizilir: Tutar (büyük, eşit genişlikli rakam), Mağaza, Tarih (dokununca takvim açılır) ve Not.
 *   Altta kategori çipleri (önerilen önde, sonra son kullanılanlar, sonra "Diğer ▾") ve sabit alt çubuk
 *   ("Vazgeç" ve "✓ Kaydet").
 *   Fişten gelen değerleri kutulara BİR KEZ doldurur (okunurken kullanıcı bir şey yazdıysa onu ezmez; sonra
 *   düzeltirse de ezmez; telefon döndürülünce de geri doldurmaz).
 *   Yazılanları rememberSaveable ile tutar; telefon yan çevrilince silinmez.
 *   Mağaza boşsa ya da tutar geçersizse "Kaydet" basılamaz; geçersiz tutarda kartın altında kırmızı açıklama çıkar.
 *
 * Güven (confidence) fikri:
 *   Claude her alan için "emin miyim?" bilgisi de verir (ScannedReceipt.uncertainFields). Emin olmadığı ya da
 *   hiç okuyamadığı alanın kartı sarı olur ve "⚠ Kontrol et" yazar; nedeni (uncertaintyNote) değerin altında çıkar.
 *   Diğerlerinde yeşil "✓ Emin" görünür. Etiketler SADECE fiş okunduğunda (Success) çıkar; elle girişte
 *   yapay zekâ olmadığı için yoktur.
 *
 * Ne işe yarar:
 *   MVVM'deki UI katmanı: kullanıcının harcamayı kontrol edip düzelttiği ekran. Harcamayı kendisi kaydetmez,
 *   nereye gideceğini de bilmez; hazırladığı Expense'i onSave callback'i (geri çağırma) ile dışarı verir.
 *   Hata (Error) durumunda burada bir mesaj çizmez: MainActivity formun üstüne ScanErrorSheet açar.
 *   Form boş ve kullanılabilir kalır.
 *
 * Kullandığı dosyalar:
 *   - ui/addexpense/ExpenseFormParts.kt -> ScanBanner, FieldCard, CategoryPicker, FormBottomBar (küçük çizim parçaları)
 *   - data/model/Expense.kt  -> Kaydet'te oluşturulan (ya da kopyalanan) harcama
 *   - data/model/Category.kt -> kategori tipi
 *   - ui/util/Formatters.kt  -> parseAmountToKurus ("50,25" -> 5025), formatAmountForInput (4590 -> "45,90"),
 *                               formatFullDate (tarih kartındaki yazı)
 *   - ui/scan/ReceiptScanState.kt -> fiş okuma durumu (Idle/Loading/Success/Error); scanState parametresi
 *   - data/receipt/ScannedReceipt.kt -> Success içindeki değerler ve güven bilgisi (uncertainFields, uncertaintyNote)
 *   - ui/theme/Type.kt, Theme.kt -> AmountTextStyle (eşit genişlikli rakamlar), SmartExpenseTheme
 *   - res/values/strings.xml + strings_form.xml -> metinler
 *   - data/SampleData.kt     -> düzenleme önizlemesindeki örnek harcama (sadece önizlemede)
 *
 * Bu dosyayı kullanan:
 *   - ui/addexpense/ExpenseFormRoute.kt -> formu çizer ve onSave'deki harcamayı MainActivity'ye iletir.
 *     MainActivity: "add_expense" adresinde MainViewModel.addExpense ile kaydeder, sekmeye döner, "… kaydedildi ·
 *     GERİ AL" bildirimini gösterir; ReceiptScanViewModel'in scanState'i forma gelir.
 *     "edit_expense/{expenseId}" adresinde expenseToEdit dolu çizilir, MainViewModel.updateExpense çağrılır.
 *   - test/androidTest: AddExpenseScreenTest.kt
 */
package com.eren.smartexpense.ui.addexpense

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.SampleData
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.data.receipt.ReceiptField
import com.eren.smartexpense.data.receipt.ScannedReceipt
import com.eren.smartexpense.ui.scan.ReceiptScanState
import com.eren.smartexpense.ui.theme.AmountTextStyle
import com.eren.smartexpense.ui.theme.SmartExpenseTheme
import com.eren.smartexpense.ui.theme.extraColors
import com.eren.smartexpense.ui.util.formatAmountForInput
import com.eren.smartexpense.ui.util.formatFullDate
import com.eren.smartexpense.ui.util.isAmountIncomplete
import com.eren.smartexpense.ui.util.parseAmountToKurus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

// Test etiketleri (testTag): testler yazı kutularını bunlarla bulur; çünkü kartların başlığı kutunun
// DIŞINDA ayrı bir Text olduğu için "başlık yazısıyla kutuyu bulma" yolu artık çalışmaz.
internal const val TAG_STORE_FIELD = "form_store_field"
internal const val TAG_AMOUNT_FIELD = "form_amount_field"
internal const val TAG_NOTE_FIELD = "form_note_field"
// Her alan kartının etiketi: testler "Emin" / "Kontrol et" yazısının hangi kartta olduğunu bununla ayırt eder.
internal const val TAG_AMOUNT_CARD = "form_amount_card"
internal const val TAG_STORE_CARD = "form_store_card"
internal const val TAG_DATE_CARD = "form_date_card"
internal const val TAG_CATEGORY_CARD = "form_category_card"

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
    expenseToEdit: Expense? = null,
    // Asistanın önerdiği harcama taslağı ("Düzenle" düğmesi). Yalnızca kutuların BAŞLANGIÇ değerlerini doldurur;
    // düzenleme modu AÇMAZ: başlık "Harcama ekle" kalır ve Kaydet yeni bir harcama ekler (id 0'ı güncelleme sanmaz).
    prefill: Expense? = null,
    // Fiş okumanın durumu (ReceiptScanViewModel verir). Varsayılan Idle: fiş okuma yok, form elle giriş gibi.
    scanState: ReceiptScanState = ReceiptScanState.Idle,
    // Son kullanılan kategoriler (en yeni önde). Çiplerde önerilenden sonra gösterilir. Varsayılan boş liste.
    recentCategories: List<Category> = emptyList(),
    // "Vazgeç" ve üstteki geri okuna basılınca çağrılır. Varsayılan: hiçbir şey yapma (testler/önizleme için).
    onCancel: () -> Unit = {},
    // Okunan fişin fotoğrafının adresi (yoksa null). MainActivity -> ExpenseFormRoute -> buraya kadar bağlandı;
    // fişi kontrol et bannerındaki küçük resim bu adresten çizilir.
    receiptImageUri: Uri? = null,
    // Resmi açan fonksiyon. Varsayılan: gerçek açıcı (arka planda, küçültülmüş). Testte hazır Bitmap verilebilir.
    loadReceiptBitmap: (suspend (Uri) -> Bitmap?)? = null,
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
    // initial: kutuların başlangıç değerlerini veren harcama: düzenlenen, yoksa asistanın taslağı, yoksa null (boş form).
    val initial = expenseToEdit ?: prefill
    var storeName by rememberSaveable { mutableStateOf(initial?.storeName ?: "") }
    // Tutar kutuda yazı olarak durur ("50,25" gibi), çünkü yazılırken yarım haldedir ("50," gibi).
    // Düzenlemede kuruşu kutuya yazılacak hale çeviriyoruz: 4590 -> "45,90" (Formatters.kt).
    var amountText by rememberSaveable {
        mutableStateOf(initial?.let { formatAmountForInput(it.amountInKurus) } ?: "")
    }
    // Not (isteğe bağlı). Düzenlemede eski not gelir; boş bırakılırsa kaydederken null olur.
    var noteText by rememberSaveable { mutableStateOf(initial?.note ?: "") }
    // Seçili kategori. Yeni harcamada "Diğer" seçili gelir; kullanıcı hiç seçmezse de harcama kategorisiz kalmaz.
    var selectedCategory by rememberSaveable { mutableStateOf(initial?.category ?: Category.OTHER) }

    // Tarih: LocalDate Bundle'a girmediği için (rememberSaveable sadece basit şeyleri saklar) tarihi
    // "gün numarası" (Long) olarak tutuyoruz: toEpochDay() 1970-01-01'den bu yana geçen gün sayısıdır.
    var dateEpochDay by rememberSaveable {
        mutableLongStateOf((initial?.date ?: LocalDate.now()).toEpochDay())
    }
    // Takvim penceresi açık mı? Yan çevirince pencere kapanıp kalmasın diye saveable.
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    // Kullanıcının kendisi değiştirdiği alanlar. Bir alanı düzeltince "⚠ Kontrol et" artık anlamsız (kullanıcı
    // zaten baktı), etiket kalkar. Küme yerine bit maskesi (Int): her alan bir bit (1 shl sıra numarası).
    // Neden? rememberSaveable basit tipleri saklar; Set<ReceiptField> Bundle'a girmez, Int girer.
    // or: iki sayının bitlerini birleştirir (bit ekler); and: bit var mı diye bakar.
    var editedMask by rememberSaveable { mutableIntStateOf(0) }
    fun markEdited(field: ReceiptField) { editedMask = editedMask or (1 shl field.ordinal) }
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
    val amountInKurus = parseAmountToKurus(amountText)

    // Hata sadece bir şey yazılmışsa ve geçerli bir tutar değilse gösterilir.
    // Boş kutuda göstermiyoruz: kullanıcı daha yazmadan form kırmızı açılmasın.
    // Yarım yazılmış tutarda da göstermiyoruz ("50," gibi; Formatters.kt -> isAmountIncomplete).
    // "Kaydet" yine kapalı kalır, çünkü amountInKurus o an null.
    val showAmountError = amountText.isNotBlank() && amountInKurus == null && !isAmountIncomplete(amountText)

    // --- Hangi mod? ---
    // Düzenlemede tarama durumu forma karışmasın: expenseToEdit doluysa scanState'i yok sayıyoruz.
    val effectiveScan = if (expenseToEdit != null) ReceiptScanState.Idle else scanState
    // as?: "bu türse onu ver, değilse null". Success ise receipt dolu, değilse null.
    val receipt: ScannedReceipt? = (effectiveScan as? ReceiptScanState.Success)?.receipt
    // Tarama sürüyor ya da bitti: başlık "Fişi kontrol et", alttaki uyarı görünür.
    val scanning = effectiveScan is ReceiptScanState.Loading || effectiveScan is ReceiptScanState.Success

    // Bir alanın güven durumu. Fiş yoksa (elle giriş, düzenleme) hiç etiket yok.
    // Fiş varsa: Claude "emin değilim" dediyse YA DA o alanı hiç okuyamadıysa (değer null) -> CHECK, yoksa SURE.
    // Kullanıcı o alanı düzenlediyse de etiket yok (NONE).
    fun confidenceOf(field: ReceiptField, wasRead: Boolean): FieldConfidence = when {
        receipt == null -> FieldConfidence.NONE
        editedMask and (1 shl field.ordinal) != 0 -> FieldConfidence.NONE
        field in receipt.uncertainFields || !wasRead -> FieldConfidence.CHECK
        else -> FieldConfidence.SURE
    }
    val storeConfidence = confidenceOf(ReceiptField.STORE, receipt?.storeName != null)
    val amountConfidence = confidenceOf(ReceiptField.TOTAL, receipt?.amountInKurus != null)
    val dateConfidence = confidenceOf(ReceiptField.DATE, receipt?.date != null)
    val categoryConfidence = confidenceOf(ReceiptField.CATEGORY, receipt?.category != null)

    // Claude'un tek bir nedeni (uncertaintyNote) var; bunu sadece sırayla ilk şüpheli alanın altında gösteriyoruz
    // (aynı cümleyi her sarı kartta tekrarlamak yorucu olurdu). Sıra ekrandaki sıra: tutar, mağaza, tarih, kategori.
    // firstOrNull: listedeki ilk eşleşeni verir, yoksa null.
    val note = receipt?.uncertaintyNote
    // Düzenlenip etiketi kalkan alan neden yazısını da götürür; yazı sıradaki hâlâ şüpheli alana geçer.
    val confidenceByField = mapOf(
        ReceiptField.TOTAL to amountConfidence,
        ReceiptField.STORE to storeConfidence,
        ReceiptField.DATE to dateConfidence,
        ReceiptField.CATEGORY to categoryConfidence,
    )
    val noteOwner = if (note == null) null else listOf(
        ReceiptField.TOTAL, ReceiptField.STORE, ReceiptField.DATE, ReceiptField.CATEGORY,
    ).filterNot { it == ReceiptField.DATE && receipt.dateLooksOld } // eski tarihin kendi açıklaması var (aşağıda)
        .firstOrNull { it in receipt.uncertainFields && confidenceByField[it] == FieldConfidence.CHECK }
    // Tarih çok eskiyse açıklamayı yapay zekâ değil biz yazıyoruz: "yılı ve ayı kontrol et".
    val dateNote = when {
        receipt?.dateLooksOld == true && dateConfidence == FieldConfidence.CHECK -> stringResource(R.string.form_old_date_note)
        noteOwner == ReceiptField.DATE -> note
        else -> null
    }

    // Ekran okuyucuya söylenecek güven yazıları (stateDescription). Görünen etiketlerle aynı metin.
    val sureText = stringResource(R.string.form_confident)
    val checkText = stringResource(R.string.form_check)
    fun stateTextOf(confidence: FieldConfidence): String? = when (confidence) {
        FieldConfidence.SURE -> sureText
        FieldConfidence.CHECK -> checkText
        FieldConfidence.NONE -> null
    }

    // imePadding: klavye açılınca içeriği klavyenin üstüne iter; böylece "Kaydet" ve alttaki alanlar klavyenin altında kalmaz.
    Column(modifier = modifier.fillMaxSize().imePadding()) {
        // --- Üst çubuk: ← ve başlık ---
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onCancel) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack, // AutoMirrored: sağdan sola dillerde ok kendiliğinden döner
                    contentDescription = stringResource(R.string.form_back_description),
                )
            }
            Text(
                text = stringResource(
                    when {
                        expenseToEdit != null -> R.string.form_title_edit // "Harcamayı düzenle"
                        scanning -> R.string.form_title_review            // "Fişi kontrol et"
                        else -> R.string.form_title_add                   // "Harcama ekle"
                    },
                ),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold, // tasarımdaki başlık kalın
            )
        }

        // --- Kaydırılabilir gövde ---
        // weight(1f): üst çubuk ve alt çubuktan arta kalan bütün yüksekliği alır; alt çubuk hep ekranın dibinde kalır.
        // verticalScroll: içerik sığmazsa (ör. telefon yan çevrilince) yukarı-aşağı kaydırılabilsin.
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Fiş okunuyor: dönen çember + "Fiş okunuyor…". Success'te banner, Idle ve Error'da hiçbir şey.
            // Error'u burada çizmiyoruz: MainActivity ScanErrorSheet açıyor; form boş ve kullanılabilir kalır.
            when (effectiveScan) {
                ReceiptScanState.Loading -> Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
                    Text(stringResource(R.string.scan_loading)) // "Fiş okunuyor…"
                }
                is ReceiptScanState.Success -> {
                    val appContext = LocalContext.current.applicationContext
                    ScanBanner(
                        imageUri = receiptImageUri,
                        loadBitmap = loadReceiptBitmap ?: { uri -> decodeReceiptThumbnail(appContext, uri) },
                    )
                }
                ReceiptScanState.Idle, is ReceiptScanState.Error -> Unit
            }

            // --- Tutar kartı ---
            // Not: tutarlar gizli olsa bile (göz ikonu, LocalAmountsHidden) form gerçek tutarı gösterir; bilerek
            // maskedAmount kullanmıyoruz. Düzenlemek için değeri görmek gerekir, "•••• ₺" düzenlenemez.
            val amountLabel = stringResource(R.string.form_amount_title)
            FieldCard(
                label = amountLabel,
                confidence = amountConfidence,
                modifier = Modifier.testTag(TAG_AMOUNT_CARD),
                note = if (noteOwner == ReceiptField.TOTAL) note else null,
            ) {
                // BasicTextField: süssüz yazı kutusu (çerçevesiz). Kartın kendisi çerçeveyi çiziyor.
                // textStyle: büyük, kalın, eşit genişlikli rakamlar (AmountTextStyle) -> alt alta tutarlar hizalı.
                // cursorBrush: imleç rengi (varsayılan siyah, koyu temada görünmezdi).
                // decorationBox: kutunun çevresine ek şeyler çizer. innerTextField() asıl yazı alanıdır;
                //   önce ₺ işaretini (uygulamanın her yerindeki "₺45,90" gibi, simge önde), boşken de "0,00" ipucunu gösteriyoruz.
                BasicTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        markEdited(ReceiptField.TOTAL)
                    },
                    singleLine = true,
                    // KeyboardType.Decimal: bu kutuya dokununca harfli klavye yerine rakam klavyesi açılsın.
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.headlineLarge.merge(AmountTextStyle).merge(
                        TextStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface),
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(TAG_AMOUNT_FIELD)
                        // Ekran okuyucu: kutunun adı (contentDescription) ve güven durumu (stateDescription).
                        .semantics {
                            contentDescription = amountLabel
                            stateTextOf(amountConfidence)?.let { stateDescription = it }
                        },
                    decorationBox = { innerTextField ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.form_currency_symbol), // "₺"
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(end = 4.dp),
                            )
                            // Row içindeki Box: ipucu yazısı ile gerçek yazı üst üste durur; yazı varsa ipucu çizilmez.
                            Box {
                                if (amountText.isEmpty()) {
                                    Text(
                                        text = formatAmountForInput(0L), // dile göre "0,00" / "0.00"
                                        style = MaterialTheme.typography.headlineLarge.merge(AmountTextStyle),
                                        color = MaterialTheme.extraColors.text2,
                                    )
                                }
                                innerTextField()
                            }
                        }
                    },
                )
                // Geçersiz tutar açıklaması kartın içinde, değerin hemen altında.
                if (showAmountError) {
                    Text(
                        text = stringResource(R.string.add_expense_amount_error), // "Geçerli bir tutar gir (ör. 125,50)"
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            // --- Mağaza kartı ---
            val storeLabel = stringResource(R.string.add_expense_store_label)
            FieldCard(
                label = storeLabel,
                confidence = storeConfidence,
                modifier = Modifier.testTag(TAG_STORE_CARD),
                note = if (noteOwner == ReceiptField.STORE) note else null,
            ) {
                BasicTextField(
                    value = storeName,
                    onValueChange = {
                        storeName = it
                        markEdited(ReceiptField.STORE)
                    },
                    singleLine = true, // tek satır: Enter alt satıra geçirmez
                    // SemiBold: tasarımda mağaza adı ve tarih kalın yazılır (etiketten ayrışsın).
                    textStyle = MaterialTheme.typography.titleLarge.merge(
                        TextStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold),
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(TAG_STORE_FIELD)
                        .semantics {
                            contentDescription = storeLabel
                            stateTextOf(storeConfidence)?.let { stateDescription = it }
                        },
                )
            }

            // --- Tarih kartı: bütün kart dokunulabilir, takvimi açar ---
            FieldCard(
                label = stringResource(R.string.add_expense_date_label), // "Tarih"
                confidence = dateConfidence,
                modifier = Modifier.testTag(TAG_DATE_CARD),
                note = dateNote,
                onClick = { showDatePicker = true },
            ) {
                Text(
                    text = formatFullDate(LocalDate.ofEpochDay(dateEpochDay)),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            // --- Not kartı (isteğe bağlı; yapay zekâ not bilgisi vermez, o yüzden etiketi yok) ---
            val noteLabel = stringResource(R.string.form_note_label)
            FieldCard(label = noteLabel, confidence = FieldConfidence.NONE) {
                BasicTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    textStyle = MaterialTheme.typography.bodyLarge.merge(
                        TextStyle(color = MaterialTheme.colorScheme.onSurface),
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(TAG_NOTE_FIELD)
                        .semantics { contentDescription = noteLabel },
                    decorationBox = { innerTextField ->
                        Box {
                            if (noteText.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.form_note_placeholder),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.extraColors.text2,
                                )
                            }
                            innerTextField()
                        }
                    },
                )
            }

            // --- Kategori çipleri ---
            // suggested: fişin önerdiği kategori (sadece Success'te ve Claude bir kategori verdiyse).
            CategoryPicker(
                selected = selectedCategory,
                suggested = receipt?.category,
                recent = recentCategories,
                categoryUncertain = categoryConfidence == FieldConfidence.CHECK,
                categoryNote = if (noteOwner == ReceiptField.CATEGORY) note else null,
                onSelect = {
                    selectedCategory = it
                    markEdited(ReceiptField.CATEGORY)
                },
                modifier = Modifier.testTag(TAG_CATEGORY_CARD),
            )
        }

        // --- Alt çubuk: sabit Vazgeç / Kaydet ---
        FormBottomBar(
            showAiDisclaimer = scanning,
            // isNotBlank: boş ya da sadece boşluk değil. &&: iki koşul da doğru olmalı.
            saveEnabled = storeName.isNotBlank() && amountInKurus != null,
            onCancel = onCancel,
            onSave = {
                // amountInKurus'un tipi Long? ama Expense düz Long istiyor.
                // if içinde Kotlin "burada null olamaz" diye anlar ve Long kabul eder (smart cast).
                if (amountInKurus != null) {
                    // ifBlank { null }: not boşsa ya da sadece boşluksa null (not yok) olarak kaydedilir.
                    val trimmedNote = noteText.trim().ifBlank { null }
                    // Harcama fişten mi geldi? Fiş başarıyla okunduysa YA DA düzenlenen harcama zaten fiştense.
                    // (Düzenlemede effectiveScan Idle olduğu için ilk koşul false, ikincisi eski değeri korur.)
                    val fromReceipt = effectiveScan is ReceiptScanState.Success || expenseToEdit?.fromReceipt == true
                    // İki durum var:
                    //  - Düzenleme: eski harcamanın KOPYASI (copy), sadece formdaki alanlar değiştirilerek.
                    //    id eskisinden aynen gelir; id aynı olduğu için Room hangi satırı güncelleyeceğini bilir (@Update).
                    //  - Yeni (expenseToEdit null, ?: sağ tarafı çalışır): sıfırdan bir Expense oluşturulur.
                    val expense = expenseToEdit?.copy(
                        storeName = storeName.trim(),
                        amountInKurus = amountInKurus,
                        date = LocalDate.ofEpochDay(dateEpochDay),
                        category = selectedCategory,
                        note = trimmedNote,
                        fromReceipt = fromReceipt,
                    ) ?: Expense(
                        // 0 = henüz numarası yok; Room kaydederken sıradaki numarayı verir (autoGenerate).
                        id = 0,
                        storeName = storeName.trim(), // baştaki/sondaki boşluklar kaydedilmesin
                        amountInKurus = amountInKurus,
                        date = LocalDate.ofEpochDay(dateEpochDay), // formdaki tarih (varsayılan bugün)
                        category = selectedCategory,
                        note = trimmedNote,
                        fromReceipt = fromReceipt,
                    )
                    onSave(expense)
                }
            },
        )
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
                        // "Tamam"a basmak = kullanıcı tarihe baktı ve onayladı (aynı gün kalsa bile): sarı etiket kalkar.
                        markEdited(ReceiptField.DATE)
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

// Fiş okunurken görünen hali: üst çubuğun altında dönen çember ve "Fiş okunuyor…".
@Preview(showBackground = true)
@Composable
private fun AddExpenseScreenLoadingPreview() {
    SmartExpenseTheme {
        AddExpenseScreen(onSave = { }, scanState = ReceiptScanState.Loading)
    }
}

// Fiş okunduktan sonraki hali: banner, "Emin" etiketleri ve tarihi sarı "Kontrol et" kartı.
@Preview(showBackground = true)
@Composable
private fun AddExpenseScreenScannedPreview() {
    SmartExpenseTheme {
        AddExpenseScreen(
            onSave = { },
            scanState = ReceiptScanState.Success(
                ScannedReceipt(
                    storeName = "Migros",
                    amountInKurus = 64_250,
                    date = LocalDate.of(2026, 11, 25),
                    category = Category.GROCERY,
                    uncertainFields = setOf(ReceiptField.DATE),
                    uncertaintyNote = "Fişteki tarih bulanık, ayı tahmin ettim.",
                ),
            ),
            recentCategories = listOf(Category.FOOD, Category.TRANSPORT),
        )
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
