# SmartExpense — Mimari Notları

> Son güncelleme: 4 Aralık 2026 (Room + silme + düzenleme + fiş okuma)
> Bu dosya projenin **şu anki** halini anlatır. Kod değiştikçe burası da güncellenmeli.

---

## 1. Kısaca

SmartExpense harcamaları listeleyen, toplamı gösteren ve yeni harcama eklemeye izin veren bir Android uygulaması.
Kotlin + Jetpack Compose + Material 3 ile yazılıyor ve **MVVM** mimarisini kullanıyor.

Şu an çalışanlar:
- Ana sayfa: selam, toplam harcama, harcama kartları listesi
- "+" butonu → harcama ekleme formu (mağaza, tutar, kategori)
- Form doğrulama: boş mağaza / geçersiz tutar kaydedilemez, tutarda kırmızı hata mesajı
- Ekran döndürülünce ne liste ne de yarım doldurulmuş form kaybolur
- **Harcamalar telefondaki veritabanında (Room, `smart_expense.db`) saklanır**: uygulama kapatılıp açılınca geri gelir
- Liste boşken "Henüz harcama yok..." yazısı
- Harcama silme: kartın sağındaki çöp kutusu → "Harcama silinsin mi?" onay penceresi → Sil
- Harcama düzenleme: karta dokun → form dolu açılır ("Harcamayı Düzenle") → Kaydet
- **Fiş okuma:** "+" → alttan menü (Fotoğraf çek / Galeriden seç / Elle gir). Fotoğraf Claude API'ye gönderilir, mağaza/tutar/tarih/kategori forma kendiliğinden dolar. Formda tarih seçici de var. API anahtarı henüz eklenmediği için şu an "anahtar eklenmedi" uyarısı görünür; harcama elle girilebilir.

Henüz olmayanlar: grafikler, aylık karşılaştırma, doğal dilde soru.

Room'un bütün detayları: **[ROOM-GUIDE.md](ROOM-GUIDE.md)**
Fiş okumanın bütün detayları: **[RECEIPT-GUIDE.md](RECEIPT-GUIDE.md)**

---

## 2. Katmanlar (MVVM)

```
┌──────────────────────────────────────────────────────────────────┐
│ UI (görünüm)        HomeScreen.kt, AddExpenseScreen.kt           │  sadece çizer
│                     MainActivity.kt (ekranları birbirine bağlar)  │
├──────────────────────────────────────────────────────────────────┤
│ ViewModel           HomeViewModel.kt  +  HomeUiState.kt          │  veriyi tutar, hesaplar
│                     ReceiptScanViewModel.kt + ReceiptScanState.kt│  fiş okuma durumu
├──────────────────────────────────────────────────────────────────┤
│ Repository          ExpenseRepository.kt                         │  verinin nereden geldiğini gizler
├──────────────────────────────────────────────────────────────────┤
│ Veri kaynağı (Room) ExpenseDao.kt, ExpenseDatabase.kt,           │  telefondaki smart_expense.db
│                     Converters.kt                                │
│ Veri kaynağı (Claude) ReceiptScanner.kt (sözleşme),              │  internet: Claude API
│                     ClaudeReceiptScanner.kt, ImageLoader.kt,     │
│                     ReceiptParser.kt, ScannedReceipt.kt          │
│ Model               Expense.kt (@Entity = tablo), Category.kt    │
└──────────────────────────────────────────────────────────────────┘
        Bağlayıcılar: SmartExpenseApplication.kt → AppContainer.kt (veritabanı, repository, fiş okuyucu ve ImageLoader'ın tek kopyası)
        Yardımcılar:  Formatters.kt (para/tarih çevirileri)
        Tema:         Theme.kt, Color.kt, Type.kt
```

**Altın kural — tek yönlü veri akışı:**
- **Veri aşağı iner:** ViewModel → MainActivity → ekran
- **Olay yukarı çıkar:** ekran (buton, yazı kutusu) → callback → MainActivity → ViewModel
- Ekranlar veriyi **kendileri değiştirmez**, sadece "şu oldu" diye haber verir.

---

## 3. Klasör yapısı

```
SmartExpense/
├─ CLAUDE.md                     proje kuralları ve çalışma şekli
├─ docs/
│   ├─ ARCHITECTURE.md           bu dosya
│   ├─ ROOM-GUIDE.md             Room'un baştan sona anlatımı
│   ├─ RECEIPT-GUIDE.md          fiş okumanın baştan sona anlatımı
│   └─ SmartExpense-Test-1.pdf   öğrenme testi
├─ gradle/
│   └─ libs.versions.toml        Version Catalog: bütün kütüphaneler ve sürümleri
└─ app/
    ├─ build.gradle.kts          uygulamanın ayarları ve kullandığı kütüphaneler
    └─ src/
        ├─ main/                 uygulamanın kendisi (telefona giden kod)
        │   ├─ AndroidManifest.xml
        │   ├─ java/com/eren/smartexpense/
        │   │   ├─ MainActivity.kt
        │   │   ├─ SmartExpenseApplication.kt
        │   │   ├─ AppContainer.kt
        │   │   ├─ data/
        │   │   │   ├─ ExpenseRepository.kt
        │   │   │   ├─ SampleData.kt          (sadece Preview için)
        │   │   │   ├─ receipt/
        │   │   │   │   ├─ ReceiptScanner.kt        (sözleşme + 4 hata türü)
        │   │   │   │   ├─ ClaudeReceiptScanner.kt  (Claude API'ye istek)
        │   │   │   │   ├─ ImageLoader.kt           (fotoğrafı küçültüp JPEG yapar)
        │   │   │   │   ├─ ReceiptParser.kt         (Claude'un JSON'u -> ScannedReceipt)
        │   │   │   │   └─ ScannedReceipt.kt        (okunan fiş paketi)
        │   │   │   ├─ local/
        │   │   │   │   ├─ ExpenseDao.kt
        │   │   │   │   ├─ ExpenseDatabase.kt
        │   │   │   │   └─ Converters.kt
        │   │   │   └─ model/
        │   │   │       ├─ Expense.kt
        │   │   │       └─ Category.kt
        │   │   └─ ui/
        │   │       ├─ home/
        │   │       │   ├─ HomeScreen.kt
        │   │       │   ├─ HomeUiState.kt
        │   │       │   └─ HomeViewModel.kt
        │   │       ├─ addexpense/
        │   │       │   └─ AddExpenseScreen.kt
        │   │       ├─ scan/
        │   │       │   ├─ ReceiptScanState.kt
        │   │       │   └─ ReceiptScanViewModel.kt
        │   │       ├─ language/
        │   │       │   ├─ LanguageOption.kt   dil seçenekleri (Telefonun dili / Türkçe / English)
        │   │       │   └─ LanguageDialog.kt   ⋮ menüsünden açılan dil penceresi
        │   │       ├─ util/
        │   │       │   └─ Formatters.kt
        │   │       └─ theme/
        │   │           ├─ Theme.kt
        │   │           ├─ Color.kt
        │   │           └─ Type.kt
        │   └─ res/
        │       ├─ drawable/
        │       │   ├─ ic_photo_camera.xml   "+" menüsündeki kamera ikonu
        │       │   └─ ic_photo_library.xml  "+" menüsündeki galeri ikonu
        │       ├─ xml/
        │       │   ├─ file_paths.xml        FileProvider'ın paylaşabileceği klasör (kamera)
        │       │   └─ locales_config.xml    desteklenen diller (tr, en); telefon Ayarları'ndaki dil ekranı okur
        │       ├─ values/
        │       │   ├─ strings.xml   ekrandaki bütün metinler
        │       │   ├─ colors.xml
        │       │   └─ themes.xml    pencere teması (AppCompat DayNight; açık ve koyu mod tek dosyada)
        │       └─ values-en/
        │           └─ strings.xml   ekrandaki metinlerin İngilizcesi
        ├─ test/                 birim testleri (bilgisayarda çalışır, hızlı)
        │   └─ java/com/eren/smartexpense/
        │       ├─ ExampleUnitTest.kt
        │       ├─ data/local/ConvertersTest.kt
        │       ├─ data/receipt/ReceiptParserTest.kt
        │       ├─ data/receipt/ImageLoaderTest.kt
        │       ├─ data/receipt/ClaudeReceiptScannerTest.kt
        │       ├─ ui/scan/ScanErrorMessageTest.kt
        │       └─ ui/util/FormattersTest.kt
        └─ androidTest/          telefonda/emülatörde çalışan testler
            └─ java/com/eren/smartexpense/
                ├─ ExampleInstrumentedTest.kt
                ├─ data/local/ExpenseDaoTest.kt
                ├─ ui/addexpense/AddExpenseScreenTest.kt
                └─ ui/home/HomeScreenTest.kt
```

**Klasör kuralı:** `data/` = veri ve modeller, `ui/` = ekranlar. Her ekranın kendi klasörü var (`ui/home/`, `ui/addexpense/`, fiş okuma durumu için `ui/scan/`); Claude ile ilgili veri kodu `data/receipt/` içinde.
**Test ayna kuralı:** test dosyası, test ettiği dosyayla **aynı paket yolunda** durur ve adının sonuna `Test` eklenir.

---

## 4. Dosyalar: ne yapar, kimi kullanır, kim kullanır

### Giriş kapısı

| Dosya | Ne yapar | Kullandığı | Kullanan |
|---|---|---|---|
| `AndroidManifest.xml` | Uygulamayı Android'e tanıtır: adı, simgesi, Application sınıfı (`android:name`), açılınca hangi Activity çalışacak. `INTERNET` izni (Claude'a istek için) ve `FileProvider` (kamera fotoğrafı için; `CAMERA` izni istenmez) burada | `strings.xml` (app_name), `SmartExpenseApplication`, `MainActivity`, `file_paths.xml` | Android sistemi |
| `SmartExpenseApplication.kt` | Uygulama başlarken (her ekrandan önce) oluşur, `onCreate`'te `AppContainer`'ı kurar | `AppContainer` | `AndroidManifest.xml`, `HomeViewModel.Factory` |
| `AppContainer.kt` | Veritabanını, `ExpenseRepository`'yi, `receiptScanner` (`ClaudeReceiptScanner(BuildConfig.ANTHROPIC_API_KEY)`) ve `imageLoader`'ı `by lazy` ile bir kez oluşturup saklar | `ExpenseDatabase`, `ExpenseRepository`, `ClaudeReceiptScanner`, `ImageLoader`, `BuildConfig` | `SmartExpenseApplication`, `ReceiptScanViewModel.Factory` |
| `MainActivity.kt` | Temayı kurar, iki ViewModel'i (`HomeViewModel`, `ReceiptScanViewModel`) Factory'leriyle ister, `NavHost` ile üç adresi bağlar ("home", "add_expense", "edit_expense/{expenseId}"). "+" → alttan menü (`ModalBottomSheet`): Fotoğraf çek (`TakePicture` + `FileProvider`) / Galeriden seç (`PickVisualMedia`) / Elle gir. Fotoğraf hazır olunca `scanViewModel.scan(uri)` + forma git. Karta dokun → dolu forma git, "Kaydet" → ViewModel'e ekle/güncelle + geri dön | `HomeViewModel`, `ReceiptScanViewModel`, `file_paths.xml`, `HomeScreen`, `AddExpenseScreen`, `SmartExpenseTheme`, `strings.xml`, navigation + icons kütüphaneleri | `AndroidManifest.xml` |

### Model (verinin şekli)

| Dosya | Ne yapar | Kullandığı | Kullanan |
|---|---|---|---|
| `data/model/Expense.kt` | `@Entity(tableName = "expenses")`: hem harcamanın şekli hem veritabanı tablosu. `id` (`@PrimaryKey(autoGenerate = true)`), `storeName`, `amountInKurus` (Long), `date` (LocalDate), `category`, `note?` | `Category` | Hemen her dosya |
| `data/model/Category.kt` | 8 sabit kategori (`enum`). Her birinin adı `labelRes` ile `strings.xml`'den gelir | `strings.xml` (category_...) | `Expense`, `SampleData`, `HomeScreen`, `AddExpenseScreen` |

### Veri kaynağı

| Dosya | Ne yapar | Kullandığı | Kullanan |
|---|---|---|---|
| `data/local/ExpenseDao.kt` | `@Dao` arayüzü: `getAll(): Flow<List<Expense>>` (en yeni üstte), `suspend insert(expense): Long`, `suspend delete(expense)`, `suspend update(expense)` (ikisi de id'ye göre). Gövdeyi KSP üretir | `Expense` | `ExpenseDatabase`, `ExpenseRepository`, `ExpenseDaoTest` |
| `data/local/ExpenseDatabase.kt` | `@Database(entities=[Expense], version=1)` + `@TypeConverters(Converters)`. `getDatabase(context)` tek kopyayı açar | `Expense`, `ExpenseDao`, `Converters` | `AppContainer`, `ExpenseDaoTest` |
| `data/local/Converters.kt` | `LocalDate` ↔ `"2026-12-02"` yazısı. Room kendisi çağırır | — | `ExpenseDatabase`, `ConvertersTest` |
| `data/ExpenseRepository.kt` | `expenses: Flow<List<Expense>>`, `suspend addExpense()`, `suspend deleteExpense()`, `suspend updateExpense()`. ViewModel'in tek veri kapısı | `ExpenseDao` | `AppContainer`, `HomeViewModel` |
| `data/SampleData.kt` | 6 sahte harcama (`object`). **Sadece Preview için** | `Expense`, `Category` | `HomeScreen` (Preview) |

### Fiş okuma veri katmanı (`data/receipt/`)

| Dosya | Ne yapar | Kullandığı | Kullanan |
|---|---|---|---|
| `data/receipt/ScannedReceipt.kt` | Okunan fişin paketi (`data class`): `storeName?`, `amountInKurus?`, `date?`, `category?`. Okunamayan alan `null` | `Category` | `ReceiptParser`, `ClaudeReceiptScanner`, `ReceiptScanState`, `AddExpenseScreen` |
| `data/receipt/ReceiptScanner.kt` | `interface ReceiptScanner { suspend fun scan(jpeg: ByteArray): ScannedReceipt }` sözleşmesi + `sealed class ReceiptScanException` (4 tür: `NoApiKey`, `InvalidKey`, `Network`, `Unreadable`) | `ScannedReceipt` | `ClaudeReceiptScanner`, `AppContainer`, `ReceiptScanViewModel` |
| `data/receipt/ClaudeReceiptScanner.kt` | Sözleşmenin gerçek uygulaması. Anahtar boşsa `NoApiKey`; değilse `Dispatchers.IO` içinde Anthropic Java SDK ile isteği gönderir (model `claude-opus-5-5`, effort LOW, JSON şeması, base64 JPEG + Türkçe talimat). SDK hatalarını 4 `ReceiptScanException`'dan birine çevirir | `ReceiptScanner`, `ReceiptParser`, `Category`, Anthropic SDK | `AppContainer` |
| `data/receipt/ReceiptParser.kt` | `parseReceiptJson(json, today): ScannedReceipt?`: Claude'un JSON metnini (Jackson ile) pakete çevirir; bozuk alan `null` olur, bilinmeyen kategori `OTHER`, 2000-01-01..yarın dışındaki tarih `null` | `parseAmountToKurus`, `Category`, `ScannedReceipt` | `ClaudeReceiptScanner`, `ReceiptParserTest` |
| `data/receipt/ImageLoader.kt` | `ImageLoader.loadJpeg(uri): ByteArray`: fotoğrafı Uri'den okur, uzun kenarı en çok 1568 piksele küçültür (maliyet/hız tercihi: daha az token, daha hızlı yükleme), JPEG'e (kalite 85) sıkıştırır. `calculateInSampleSize` saf hesap fonksiyonu | `Context.contentResolver` | `AppContainer`, `ReceiptScanViewModel`, `ImageLoaderTest` |

### ViewModel

| Dosya | Ne yapar | Kullandığı | Kullanan |
|---|---|---|---|
| `ui/home/HomeUiState.kt` | Ana sayfanın "tepsisi": `expenses` + `totalInKurus` + `isLoading` (veritabanı henüz cevap vermediyse `true`; varsayılanı `true`). Sadece veri taşır (`data class`) | `Expense` | `HomeViewModel`, `HomeScreen`, `MainActivity` |
| `ui/home/HomeViewModel.kt` | `repository.expenses.map { HomeUiState(..., isLoading = false) }.stateIn(...)` ile `uiState` üretir (toplam burada hesaplanır; `initialValue` "yükleniyor" paketi). `addExpense()` / `deleteExpense()` / `updateExpense()` → `viewModelScope.launch { repository.... }`. `Factory` Repository'yi Application'dan alır | `ExpenseRepository`, `HomeUiState`, `Expense`, `SmartExpenseApplication` | `MainActivity` (`viewModel(factory = HomeViewModel.Factory)`) |
| `ui/scan/ReceiptScanState.kt` | Fiş okumanın durumları (`sealed interface`): `Idle`, `Loading`, `Success(receipt)`, `Error(@StringRes messageRes)` | `ScannedReceipt` | `ReceiptScanViewModel`, `AddExpenseScreen`, `MainActivity` |
| `ui/scan/ReceiptScanViewModel.kt` | `state: StateFlow<ReceiptScanState>`. `scan(uri)`: Loading, sonra (`Dispatchers.IO`'da `imageLoader.loadJpeg`), sonra `scanner.scan`, sonra Success ya da Error. Eski işi iptal eder (`scanJob`). `reset()`: Idle'a döner. Üst seviye `scanErrorMessage(e)`: hata türü → `strings.xml` numarası. `Factory` her şeyi `AppContainer`'dan alır | `ReceiptScanner`, `ImageLoader`, `ReceiptScanState`, `ReceiptScanException`, `AppContainer` | `MainActivity`, `ScanErrorMessageTest` |

### Ekranlar (UI)

| Dosya | Ne yapar | Kullandığı | Kullanan |
|---|---|---|---|
| `ui/home/HomeScreen.kt` | Ana sayfayı çizer: `HomeHeader` (selam + toplam), liste boşsa yönlendirme yazısı (sadece yükleme bitince: `!isLoading`), her harcama için `ExpenseItem` kartı (çöp kutusu ikonlu), `DeleteExpenseDialog` onay penceresi. Silmeyi kendisi yapmaz, `onDeleteExpense(expense)` ile haber verir; karta dokununca `onExpenseClick(expense)` ile haber verir. **Hesap yapmaz** | `HomeUiState`, `Expense`, `Formatters`, `strings.xml` | `MainActivity` ("home" adresi) |
| `ui/addexpense/AddExpenseScreen.kt` | Formu çizer: mağaza, tutar, kategori çipleri, "Kaydet". Yazılanları `rememberSaveable` ile tutar. Kaydet'te `onSave(Expense)` ile dışarı haber verir. İçerik sığmazsa (yatay ekran) kaydırılabilir. `expenseToEdit` doluysa düzenleme modu: kutular dolu açılır, Kaydet'te `copy` ile aynı id'li (ve aynı tarihli) kopya üretilir. Tarih alanı (salt okunur kutu + `DatePickerDialog`, UTC çevirisiyle) ve `scanState` parametresi: `Loading`'de "Fiş okunuyor…", `Error`'da kırmızı mesaj, `Success`'te `LaunchedEffect` ile kutuları bir kez doldurur (`scanApplied` bayrağı). **Harcamanın nereye gittiğini bilmez** | `Expense`, `Category`, `ReceiptScanState`, `ScannedReceipt`, `Formatters` (`parseAmountToKurus`, `formatAmountForInput`, `formatFullDate`), `strings.xml` | `MainActivity` ("add_expense" ve "edit_expense/{expenseId}" adresleri) |

### Yardımcılar ve tema

| Dosya | Ne yapar | Kullanan |
|---|---|---|
| `ui/util/Formatters.kt` | `appLocale()`: biçim dili (MainActivity `setAppLocale` ile Android'in seçtiği metin dilini bildirir; yoksa telefon dili, desteklenmeyen dilde Türkçe) · `formatAmount(84750)` → `"₺847,50"` (İngilizcede `"₺847.50"`, `"₺1,250.50"`; ay adları da İngilizce) · `formatDayMonth(tarih)` → `"21 Kasım"` · `parseAmountToKurus("50,25")` → `5025` (geçersizse `null`; noktadan sonra tam 3 rakam binlik ayırıcıdır: `"1.250"` → `125000`) · `isAmountIncomplete("50,")` → `true` (yarım yazılmış, hata gösterilmez) · `formatAmountForInput(4590)` → `"45,90"` (İngilizcede `"45.90"`; form kutusu için; kuruştan sonra en fazla 2 rakam kabul edilir, `"1,250"` → `null`) · `formatFullDate(tarih)` → `"3 Aralık 2026"` (tarih alanı için). Projedeki başka dosyaya bağlı değil | `HomeScreen`, `AddExpenseScreen`, `FormattersTest` |
| `ui/theme/Theme.kt` | `SmartExpenseTheme`: açık/koyu tema, Android 12+ için duvar kâğıdından renk | `MainActivity`, Preview'lar |
| `ui/theme/Color.kt`, `Type.kt` | Renkler ve yazı tipleri | `Theme.kt` |
| `res/values/strings.xml` | Ekrandaki **bütün** metinler (`home_...`, `add_expense_...`, `category_...`, `add_menu_...`, `scan_...`, `date_picker_...`) | Ekranlar, `Category`, `Manifest` |
| `res/xml/file_paths.xml` | `FileProvider`'a "sadece cache içindeki `receipts/` klasörünü paylaş" der; kamera fotoğrafı oraya yazılır | `AndroidManifest.xml`, `MainActivity` |
| `res/drawable/ic_photo_camera.xml`, `ic_photo_library.xml` | "+" menüsündeki iki ikon (vektör çizim) | `MainActivity` |
| `res/values/themes.xml` | Pencere teması `Theme.SmartExpense`, tek tema: `Theme.AppCompat.DayNight.NoActionBar`. AppCompatActivity için AppCompat teması şart; DayNight açık/koyu pencere arka planını kendisi seçtiği için ayrı bir `values-night` dosyası yok ve karanlık modda açılışta beyaz parlama olmaz | `AndroidManifest.xml` |
| `res/values-en/strings.xml` | `strings.xml`'deki metinlerin İngilizce karşılıkları (aynı `name`'ler). Uygulama dili İngilizceyse Android önce burada arar | Ekranlar (kodda değişiklik yok) |
| `res/xml/locales_config.xml` | Desteklenen diller (`tr`, `en`); Android 13+ Ayarlar'daki uygulama dili ekranı bunu okur | `AndroidManifest.xml` (`android:localeConfig`) |
| `ui/language/LanguageOption.kt` | `enum` (SYSTEM / TURKISH / ENGLISH, her birinin `tag`'i) ve `languageOptionFromTags(yazı)`: Android'in dil etiketini ("tr-TR", "en,tr") seçeneğe çevirir | `LanguageDialog`, `MainActivity`, `LanguageOptionTest` |
| `ui/language/LanguageDialog.kt` | Radyo satırlı "Dil" penceresi. Dili kendisi değiştirmez; `onSelect(seçenek)` / `onDismiss()` ile haber verir. `LanguageOption` ve `strings.xml`'i kullanır | `MainActivity` (⋮ menüsü → "Dil") |

---

## 5. Akışlar (adım adım ne oluyor?)

### 5.1 Uygulama açılınca
```
Android → AndroidManifest.xml
  → SmartExpenseApplication.onCreate()   AppContainer kurulur (veritabanı henüz AÇILMAZ, by lazy)
  → MainActivity.onCreate()
  → setContent { }
     → viewModel(factory = HomeViewModel.Factory)
          → Factory: application.container.expenseRepository
               → (ilk erişim) ExpenseDatabase.getDatabase() → smart_expense.db açılır
          → HomeViewModel(repository) oluşturulur
     → collectAsStateWithLifecycle()   uiState dinlenmeye başlar (önce "yükleniyor" paketi: isLoading = true, "Henüz harcama yok" yazısı gösterilmez)
          → stateIn çalışır → dao.getAll() sorgusu → liste gelir → map → yeni HomeUiState → ekran çizilir
     → rememberNavController()  ekran geçmişi: boş
     → SmartExpenseTheme
        → NavHost(startDestination = "home")
           → composable("home") → Scaffold("+" butonu) → HomeScreen(uiState)
```

### 5.2 Harcama ekleme
```
1. MainActivity      "+" onClick → navController.navigate("add_expense")
2. NavHost           back stack: [home, add_expense] → AddExpenseScreen çizilir
3. AddExpenseScreen  kullanıcı yazar → rememberSaveable kutuları güncellenir
                     → parseAmountToKurus(amountText)  (Formatters.kt)
                     → enabled / isError / hata mesajı yeniden hesaplanır
4. AddExpenseScreen  "Kaydet" → onSave(Expense(id = 0, ...))
5. MainActivity      onSave lambdası → homeViewModel.addExpense(expense)
6. HomeViewModel     viewModelScope.launch { repository.addExpense(expense) }
7. ExpenseRepository dao.insert(expense) → Room arka planda tabloya yazar, id'yi verir
8. MainActivity      navController.popBackStack() → back stack: [home]
9. Room              "expenses tablosu değişti" → getAll() sorgusu yeniden çalışır → yeni liste akar
10. HomeViewModel    map → yeni HomeUiState (yeni toplam) → uiState
11. HomeScreen       uiState değişti → Compose yeniden çizer → yeni kart en üstte, toplam arttı
```
Telefonun **geri tuşu** 8. adımı kaydetmeden yapar (back stack'ten formu kaldırır).

### 5.2b Harcama silme
```
1. HomeScreen        ExpenseItem çöp kutusu → expenseIdToDelete = expense.id (rememberSaveable)
2. HomeScreen        DeleteExpenseDialog açılır: "Kahve (₺75,50) kalıcı olarak silinecek."
                     "Vazgeç" / dışına dokunma → expenseIdToDelete = null (hiçbir şey silinmez)
3. HomeScreen        "Sil" → onDeleteExpense(expense) → pencere kapanır
4. MainActivity      onDeleteExpense lambdası → homeViewModel.deleteExpense(expense)
5. HomeViewModel     viewModelScope.launch { repository.deleteExpense(expense) }
6. ExpenseRepository dao.delete(expense) → DELETE FROM expenses WHERE id = ?
7. Room              tablo değişti → getAll() yeni listeyi gönderir → uiState → kart kalkar, toplam düşer
```

### 5.2c Harcama düzenleme
```
1. HomeScreen        karta dokun → onExpenseClick(expense)
2. MainActivity      navController.navigate("edit_expense/5")   (Routes.editExpense(id))
3. NavHost           "edit_expense/{expenseId}" adresi eşleşir, {expenseId} = 5 (NavType.LongType)
4. MainActivity      uiState.expenses.find { it.id == 5 } → harcama bulunur
5. AddExpenseScreen  expenseToEdit = harcama → kutular dolu açılır, başlık "Harcamayı Düzenle"
6. AddExpenseScreen  "Kaydet" → expenseToEdit.copy(storeName, amountInKurus, category) → onSave(kopya)
7. MainActivity      homeViewModel.updateExpense(kopya) → popBackStack()
8. ExpenseRepository dao.update(kopya) → UPDATE expenses SET ... WHERE id = 5
9. Room              tablo değişti → getAll() yeni listeyi gönderir → kart yeni değerlerle çizilir
```

### 5.2d Fişten harcama ekleme (galeri örneği)
```
1. MainActivity          "+" → showAddSheet = true → ModalBottomSheet açılır
2. MainActivity          "Galeriden seç" → galleryLauncher.launch(PickVisualMedia.ImageOnly)
3. Android (sistem)      fotoğraf seçici açılır; seçilince Uri ile geri döner
4. MainActivity          startScanAndOpenForm(uri): ÖNCE scanViewModel.scan(uri), SONRA navigate("add_expense")
5. ReceiptScanViewModel  state = Loading → viewModelScope.launch { ... }
6. ImageLoader           (Dispatchers.IO) loadJpeg(uri): küçült + JPEG baytları
7. ClaudeReceiptScanner  scan(jpeg): anahtar boşsa NoApiKey; değilse SDK ile isteği gönderir (Dispatchers.IO)
8. ReceiptParser         parseReceiptJson(cevap) → ScannedReceipt
9. ReceiptScanViewModel  state = Success(receipt)   (hata olursa Error(scanErrorMessage(e)))
10. AddExpenseScreen     scanState değişti → LaunchedEffect: dolu alanlar kutulara yazılır (Error ise kırmızı mesaj)
11. Kullanıcı kontrol eder / düzeltir → "Kaydet" → 5.2'deki yol; ayrıca scanViewModel.reset()
```
"Fotoğraf çek": 2. adım yerine `FileProvider` ile `cache/receipts/receipt.jpg` için `content://` adresi üretilir ve `TakePicture` başlatılır; sonrası aynı. "Elle gir": `scanViewModel.reset()` + boş forma git.

Anahtar `BuildConfig.ANTHROPIC_API_KEY`'den gelir. `app/build.gradle.kts` onu derlerken şu sırayla bulur: `-PANTHROPIC_API_KEY=...` → `local.properties` içindeki `ANTHROPIC_API_KEY=...` satırı → boş yazı. Boşsa `NoApiKey` hatası ("anahtar henüz eklenmedi"), uygulama çökmez.

### 5.3 Ekran döndürülünce
```
Activity yıkılır ve baştan kurulur
  ├─ HomeViewModel        → SİLİNMEZ (Activity'nin dışında yaşar) → liste ve toplam kalır
  ├─ rememberSaveable     → Bundle'a konmuştu → form alanları geri gelir
  ├─ NavController        → kendini kaydeder → hangi ekrandaysan orada kalırsın
  └─ düz remember         → SİLİNİR (projede artık kullanıcı verisi için kullanılmıyor)
```

### 5.4 Uygulama tamamen kapanınca
ViewModel, form ve ekran geçmişi silinir. **Harcamalar silinmez**: telefondaki `smart_expense.db` dosyasında durur.
Tekrar açılınca 5.1'deki yol çalışır ve liste veritabanından gelir.

---

## 6. Durum (state) nerede yaşıyor?

| Durum | Nerede | Neden orada |
|---|---|---|
| Harcamalar (asıl kaynak) | Room veritabanı (`smart_expense.db`, `expenses` tablosu) | Uygulama kapanınca da kalmalı |
| Ekrana hazır liste + toplam | `HomeViewModel.uiState` (`stateIn` ile StateFlow) | Veritabanının ekrana hazırlanmış hali; döndürmede kalır |
| Formdaki mağaza / tutar / kategori | `AddExpenseScreen` içinde `rememberSaveable` | Sadece formu ilgilendiren geçici durum; döndürmede kalmalı |
| Silme penceresi hangi harcama için açık | `HomeScreen` içinde `rememberSaveable` (`expenseIdToDelete: Long?`) | Ekranın geçici durumu; Bundle Expense saklayamadığı için id tutuluyor |
| Hangi ekrandayız | `NavController` (back stack) | Navigation kütüphanesinin işi |
| Fiş okuma durumu (Idle/Loading/Success/Error) | `ReceiptScanViewModel.state` (`StateFlow`) | Ana sayfa (taramayı başlatır) ve form (sonucu gösterir) aynı kopyayı görmeli; döndürmede tarama kaybolmamalı |
| "Fiş sonucu forma uygulandı mı" bayrağı, seçili tarih (gün numarası), takvim açık mı | `AddExpenseScreen` içinde `rememberSaveable` | Döndürmede kullanıcının düzeltmesi fişteki eski bilgiyle ezilmesin |
| "+" menüsü açık mı, kamera fotoğrafının adresi | `MainActivity` içinde `rememberSaveable` | Kamera açıkken Activity ölüp yeniden kurulabilir |
| Tutar geçerli mi, hata var mı, buton açık mı | **Saklanmıyor**, her çizimde `amountText`'ten yeniden hesaplanıyor | Tek doğruluk kaynağı: `parseAmountToKurus`. Saklasaydık birbiriyle çelişebilirdi |

**Kural:** Kullanıcının yazdığı geçici şey → `rememberSaveable` · Uygulamanın verisi → ViewModel (kalıcı olacaksa Room) · Başka bir değerden hesaplanabilen şey → saklanmaz, hesaplanır.

---

## 7. Navigation

- Kütüphane: `navigation-compose` (string adresler kullanıyoruz)
- Adresler `MainActivity.kt` içinde tek yerde: `private object Routes { HOME = "home", ADD_EXPENSE = "add_expense" }`
- Her adresin **kendi `Scaffold`'u** var ("+" butonu sadece ana sayfada)
- `homeViewModel` NavHost'un **dışında** isteniyor → iki ekran aynı ViewModel'i paylaşıyor
- Çift dokunuş koruması: `navigate` ve `onSave`, `navController.currentDestination?.route` kontrolüyle sadece doğru ekrandayken çalışıyor

---

## 8. Kütüphaneler (`gradle/libs.versions.toml`)

| Kütüphane | Sürüm | Ne için |
|---|---|---|
| Android Gradle Plugin | 9.4.1 | Projeyi derleyen araç |
| Kotlin | 2.2.10 | Dil |
| Compose BOM | 2026.02.01 | Compose kütüphanelerinin uyumlu sürümlerini tek yerden belirler |
| compose-ui, material3, ui-tooling... | BOM'dan | Compose ve Material 3 bileşenleri |
| material-icons-core | BOM'dan (1.7.8) | `Icons.Default.Add` |
| core-ktx | 1.19.1 | Android için Kotlin kolaylıkları |
| activity-compose | 1.13.0 | `setContent` (Activity içinde Compose) |
| lifecycle-runtime-ktx / viewmodel-compose / runtime-compose | 2.11.0 | ViewModel, `viewModel()`, `collectAsStateWithLifecycle()` |
| navigation-compose | 2.10.2 | `NavHost`, `NavController` |
| room-runtime / room-ktx | 2.8.5 | Room veritabanı; ktx: `suspend` ve `Flow` desteği |
| room-compiler (`ksp`) | 2.8.5 | Derlemede DAO ve Database'in gövdelerini üretir |
| KSP eklentisi | 2.3.14 | Kod üretme aracı (room-compiler'ı çalıştırır) |
| anthropic-java | 3.3.0 | Claude API'ye istek (içinde OkHttp ve Jackson gelir) |
| junit | 4.13.2 | Birim testleri |

Uygulama ayarları (`app/build.gradle.kts`): paket `com.eren.smartexpense`, **minSdk 26** (Android 8.0), targetSdk 37.

**Yeni kütüphane ekleme sırası:** `libs.versions.toml` (`[versions]` + `[libraries]`) → `app/build.gradle.kts` (`implementation(libs.xxx)`) → Gradle Sync. Addaki `-` işaretleri Gradle'da `.` olur.

---

## 9. Testler

| Dosya | Ne test ediyor |
|---|---|
| `test/.../ui/util/FormattersTest.kt` | `parseAmountToKurus`: tam sayı, virgül, nokta, harf, sıfır/eksi, yuvarlama, 0 kuruşa yuvarlanan, çok büyük, bilimsel yazım, boşluk, binlik nokta (akıllı kural), yuvarlanınca sınır aşımı; `isAmountIncomplete`; `formatAmountForInput` ve gidiş-dönüş; `formatFullDate` (18 test) |
| `test/.../data/receipt/ReceiptParserTest.kt` | Claude'un JSON'u → `ScannedReceipt`: tam fiş, bozuk tarih, null alanlar, bozuk tutar + bilinmeyen kategori (`OTHER`), Türkçe yazılmış tutar, boşluk temizliği, JSON olmayan cevap, makul tarih aralığı dışı (çok eski, bir yıl sonra) null, bugün/yarın kabul (10 test) |
| `test/.../data/receipt/ImageLoaderTest.kt` | `calculateInSampleSize`: küçük resim küçülmez, 12 MP → 2, çok büyük → 4 (3 test) |
| `test/.../data/receipt/ClaudeReceiptScannerTest.kt` | Anahtar boş ya da sadece boşluksa internete çıkmadan `NoApiKey` (2 test). Gerçek istek anahtar ve internet ister, testte denenmez |
| `test/.../ui/scan/ScanErrorMessageTest.kt` | `scanErrorMessage`: 4 hata türü + beklenmeyen hata → doğru `strings.xml` mesajı (5 test) |
| `test/.../data/local/ConvertersTest.kt` | Tarih ↔ yazı çevirisi, artık yıl (3 test) |
| `test/.../ExampleUnitTest.kt` | Hazır gelen örnek (2 + 2 = 4) |
| `androidTest/.../data/local/ExpenseDaoTest.kt` | Bellekte (RAM) açılan gerçek Room ile: ekle-oku, farklı id, tarih sırası, silme, güncelleme (5 test, emülatör ister) |
| `androidTest/.../ui/addexpense/AddExpenseScreenTest.kt` | Compose testi: `Success` kutuları doldurur, `Loading` "Fiş okunuyor…" gösterir, `Error` mesajı gösterir, döndürmeden sonra kullanıcının düzeltmesi fişle ezilmez, okunurken yazılan mağaza adı ezilmez ama boş tutar dolar (5 test, emülatör ister) |
| `androidTest/.../ui/home/HomeScreenTest.kt` | Compose testi: yükleniyorken "Henüz harcama yok" yazısı görünmez, yükleme bitip liste boşsa görünür (2 test, emülatör ister) |
| `androidTest/.../ExampleInstrumentedTest.kt` | Hazır gelen örnek (paket adı kontrolü, emülatör ister) |

**Toplam:** 42 birim testi (7 sınıf), 13 cihaz testi (4 sınıf), hepsi geçiyor; `lintDebug` 0 hata.

Çalıştırma: birim testleri `./gradlew test`; cihaz testleri emülatör açıkken `./gradlew installDebug installDebugAndroidTest` sonra `adb shell am instrument -w com.eren.smartexpense.test/androidx.test.runner.AndroidJUnitRunner` (bu ortamda `connectedDebugAndroidTest` çalışmıyor); ya da sınıfın yanındaki yeşil ▶.

---

## 10. Proje kuralları (kısaca)

- Kod adları **İngilizce**; yorumlar Türkçe
- Ekranda görünen her metin `strings.xml`'de (koda gömülmez)
- Para her zaman **kuruş cinsinden `Long`**; `Double` kullanılmaz. Yazıdan çevirirken `BigDecimal`
- Sürümler sadece `libs.versions.toml`'da
- Her kod dosyasının başında açıklama bloğu var: *Ne yapar / Ne işe yarar / Kullandığı dosyalar / Bu dosyayı kullanan*. **Kod değişince bu blok da güncellenir.**
- Claude API anahtarı asla koda ya da git'e girmez (`local.properties`); yayından önce bir sunucunun arkasına taşınmalı

---

## 11. Yol haritası

| Sıra | Konu | Mimaride ne değişecek |
|---|---|---|
| ✅ 1 | **Room + Repository** | Tamamlandı (2 Aralık 2026). Ayrıntılar: [ROOM-GUIDE.md](ROOM-GUIDE.md) |
| ✅ 2a | Harcama silme | Tamamlandı (2 Aralık 2026): `@Delete` → Repository → ViewModel → çöp kutusu + onay penceresi |
| ✅ 2b | Harcama düzenleme | Tamamlandı (3 Aralık 2026): `@Update` → Repository → ViewModel → karta dokun → `edit_expense/{id}` → aynı form dolu açılır |
| ✅ 3 | Fişten okuma (Claude API) | Kod tamamlandı (4 Aralık 2026): kamera/galeri, ağ isteği, form doldurma, tarih seçici. **Bekleyen tek şey gerçek anahtar** (`local.properties`'e `ANTHROPIC_API_KEY=...`); geçersiz anahtarla isteğin Anthropic'e ulaştığı denendi. Ayrıntılar: [RECEIPT-GUIDE.md](RECEIPT-GUIDE.md) |
| 4 | Aylık özet, grafikler, geçen ayla kategori karşılaştırması | Yeni ekran(lar) ve ViewModel(ler) |
| 5 | Doğal dilde soru ("Bu ay markete ne kadar harcadım?") | Claude API + veritabanı sorguları |
| 6 | Çoklu dil, karanlık tema ayarı | `values-en/strings.xml` vb. |

**Bilinen geçici şeyler:** `SampleData` sadece Preview için · veritabanı `version = 1`, tabloya sütun eklenirse migration gerekecek · harcama tarihi formda varsayılan "bugün" (tarih seçiciyle değişir) · gerçek anahtarla fiş okuma henüz denenmedi · `HomeScreenPreview`'daki toplam elle yazılmış (`228_665`).
