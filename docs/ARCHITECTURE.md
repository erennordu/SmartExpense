# SmartExpense — Mimari Notları

> Son güncelleme: 10 Aralık 2026 (HCI tasarımı: 4 sekme, bütçe, tutar gizleme, geri al, fiş kontrol formu)
> Bu dosya projenin **şu anki** halini anlatır. Kod değiştikçe burası da güncellenmeli.

---

## 1. Kısaca

SmartExpense, harcamaları kaydeden, fişleri yapay zekâyla (Claude) okuyan, aylık analiz yapan ve
harcamalarla ilgili sorulara cevap veren bir Android uygulaması.
Kotlin + Jetpack Compose + Material 3 ile yazılıyor ve **MVVM** mimarisini kullanıyor.

Şu an çalışanlar (alt çubukta 4 sekme):

- **Ana sayfa:**
  - Bu ayın toplamı ve geçen aya göre ▲/▼ çipi.
  - Bütçe çubuğu: "Bütçe belirle"; bütçe aşılınca kırmızı olur.
  - "En çok değişenler" (en fazla 3 kategori) ve son 3 harcama.
  - "Sonra oku" denmiş bir fiş varsa bekleyen fiş kartı.
  - Bu ay hiç harcama yoksa boş durum ekranı.
- **Harcamalar:**
  - Güne göre gruplu liste: "BUGÜN · 10 ARALIK", "DÜN · 9 ARALIK".
  - Kategori çipleriyle süzme, mağaza ya da notta arama.
  - Her satırda ⋮ menüsü (Düzenle / Sil). Silince "GERİ AL" çıkar.
- **Analiz:**
  - ◀ ▶ ile ay gezgini ve yazılı özet paragrafı.
  - Her kategori için iki çubuk: bu ay dolu, geçen ay taralı.
  - "Tüm kategoriler" düğmesi.
- **Asistan:** "Bu ay markete ne kadar harcadım?" gibi sorular sorulur.
  - Claude soruyu **anlar**, tutarı **uygulama hesaplar**.
  - Öneri çipleri var.
- **📷 Fiş tara** (Ana sayfa ve Harcamalar'da) açılınca üç seçenek çıkar: Fotoğraf çek / Galeriden seç / Elle gir.
  - Kamera ilk kez açılmadan önce bir tanıtım ekranı gösterilir.
  - Okunan fiş "Fişi kontrol et" formuna dolar. Claude'un emin olmadığı alanlar sarı "⚠ Kontrol et", emin olduğu alanlar "✓ Emin" olur.
  - Okuma başarısız olursa hata sayfası açılır: Tekrar çek / Elle gir / Sonra oku (sadece internet yokken).
- **Göz düğmesi:** Bütün ekranlardaki tutarları "•••• ₺" yapar. Ekran okuyucu bunu "Tutar gizli" diye okur.
- **Kaydetme:** "Kaydedildi · GERİ AL" bildirimi çıkar. Düzenleme sonrası bildirim "… güncellendi" olur.
- **Görünüm ve dil:**
  - Açık ve koyu tema (HCI renkleri). Dişli → Görünüm'den Telefonun ayarı / Açık / Koyu seçilir; seçim DataStore'da saklanır.
  - Türkçe ve İngilizce; dil, dişli → Dil'den değiştirilir.
- **Kalıcılık:** Harcamalar telefondaki veritabanında (Room, `smart_expense.db`) durur. Küçük ayarlar (bütçe, tutar gizleme...) DataStore'da durur.

Bekleyen tek şey: **gerçek API anahtarı.** Anahtar yokken fiş okuma ve Asistan "API anahtarı henüz eklenmedi" der. Harcama yine elle girilebilir.

Ayrıntılı rehberler:
- Room: **[ROOM-GUIDE.md](ROOM-GUIDE.md)**
- Fiş okuma: **[RECEIPT-GUIDE.md](RECEIPT-GUIDE.md)**
- HCI tasarım kararları: [superpowers/specs/2026-12-09-hci-design-design.md](superpowers/specs/2026-12-09-hci-design-design.md)

---

## 2. Katmanlar (MVVM)

```
┌──────────────────────────────────────────────────────────────────────────┐
│ İskelet        MainActivity.kt: sekmeler, NavHost, "Fiş tara", snackbar    │  ekranları birbirine bağlar
├──────────────────────────────────────────────────────────────────────────┤
│ Route          HomeRoute, ExpensesRoute, AnalysisRoute, AskRoute,         │  ekranın ViewModel'ini bulur,
│                ExpenseFormRoute                                           │  durumu ekrana verir
├──────────────────────────────────────────────────────────────────────────┤
│ Ekran (UI)     HomeScreen, ExpensesScreen, SummaryScreen, AskScreen,      │  sadece çizer, "şu oldu" der
│                AddExpenseScreen, CameraIntroScreen, ScanErrorSheet        │
│ Ortak parçalar ui/components/ (AmountText, ChangeChip, CategoryIcon...)   │
├──────────────────────────────────────────────────────────────────────────┤
│ ViewModel      MainViewModel, HomeViewModel, ExpensesViewModel,           │  veriyi tutar, hesaplatır
│                SummaryViewModel, AskViewModel, ReceiptScanViewModel       │
│ Saf mantık     HomeUiState, MonthlySummary, AnalysisText, ExpensesLogic,  │  ekransız hesaplar (birim testli)
│                SpendingAnswer                                             │
├──────────────────────────────────────────────────────────────────────────┤
│ Repository     ExpenseRepository (harcamalar), SettingsRepository (ayarlar)│  verinin nereden geldiğini gizler
├──────────────────────────────────────────────────────────────────────────┤
│ Veri kaynağı   Room: ExpenseDao, ExpenseDatabase, Converters              │  telefondaki smart_expense.db
│                DataStore: "settings" dosyası                              │  telefondaki küçük ayar dosyası
│                Claude: ClaudeReceiptScanner, ClaudeQuestionParser         │  internet: Claude API
│ Model          Expense (@Entity = tablo), Category                       │
└──────────────────────────────────────────────────────────────────────────┘
   Bağlayıcılar: SmartExpenseApplication → AppContainer (her şeyin tek kopyası)
   Yardımcılar:  Formatters.kt (para/tarih), SearchText.kt (Türkçe arama)
   Tema:         Theme.kt (+ ExtraColors), Color.kt, Type.kt
```

**Yeni olan "Route" katmanı nedir?**
Her sekmenin iki dosyası var: `XxxRoute.kt` ve `XxxScreen.kt`.
- **Route:** ViewModel'i bulur, durumunu dinler ve ekrana verir.
- **Screen:** Sadece gelen veriyi çizer.

Böylece `MainActivity` hiçbir ekranın ViewModel'ini tanımak zorunda kalmaz; sadece `HomeRoute(...)` çağırır.
Screen'ler de ViewModel'siz oldukları için testte ve Preview'da sahte veriyle kolayca çizilir.

**Altın kural — tek yönlü veri akışı:**
- **Veri aşağı iner:** ViewModel → Route → Screen
- **Olay yukarı çıkar:** Screen (buton, yazı kutusu) → callback → Route → ViewModel ya da MainActivity (gezinme)
- Ekranlar veriyi **kendileri değiştirmez**, sadece "şu oldu" diye haber verir.

**İki bilgi bütün ekranlara "havadan" dağıtılır (CompositionLocal):**
- `LocalAmountsHidden`: tutarlar gizli mi.
- `LocalAppSnackbar`: ortak bildirim şeridi.

CompositionLocal, bir değeri parametre parametre taşımadan alt ekranların hepsine ulaştırmanın Compose yoludur.
`MainActivity` bu iki değeri en üstte verir; örneğin `AmountText` "gizli mi?" bilgisini `LocalAmountsHidden.current` ile okur.

---

## 3. Klasör yapısı

```
SmartExpense/
├─ CLAUDE.md                     proje kuralları ve çalışma şekli
├─ design/hci/mockup.html        HCI tasarım taslağı (ekranların hedef görünüşü)
├─ docs/
│   ├─ ARCHITECTURE.md           bu dosya
│   ├─ ROOM-GUIDE.md             Room'un baştan sona anlatımı
│   ├─ RECEIPT-GUIDE.md          fiş okumanın baştan sona anlatımı
│   └─ superpowers/              tasarım belgeleri (specs/) ve uygulama planları (plans/)
├─ gradle/libs.versions.toml     Version Catalog: bütün kütüphaneler ve sürümleri
└─ app/
    ├─ build.gradle.kts          uygulamanın ayarları, kütüphaneleri, API anahtarının okunması
    └─ src/
        ├─ main/java/com/eren/smartexpense/
        │   ├─ MainActivity.kt            iskelet: sekmeler, NavHost, fiş tarama akışı
        │   ├─ MainViewModel.kt           uygulama düzeyi işler: ekle/güncelle/sil, ayarlar
        │   ├─ SmartExpenseApplication.kt
        │   ├─ AppContainer.kt
        │   ├─ data/
        │   │   ├─ ExpenseRepository.kt
        │   │   ├─ SearchText.kt          Türkçe ı/i kuralıyla arama metni
        │   │   ├─ SampleData.kt          (sadece Preview için)
        │   │   ├─ model/                 Expense.kt, Category.kt
        │   │   ├─ local/                 ExpenseDao.kt, ExpenseDatabase.kt, Converters.kt
        │   │   ├─ settings/              SettingsRepository.kt (DataStore)
        │   │   ├─ receipt/               ReceiptScanner, ClaudeReceiptScanner, ImageLoader,
        │   │   │                         ReceiptParser, ScannedReceipt
        │   │   └─ ask/                   QuestionParser, ClaudeQuestionParser, SpendingQuery,
        │   │                             SpendingQueryParser, SpendingAnswer
        │   └─ ui/
        │       ├─ home/                  HomeRoute, HomeScreen, HomeUiState, HomeViewModel
        │       ├─ expenses/              ExpensesRoute, ExpensesScreen, ExpensesLogic, ExpensesViewModel
        │       ├─ summary/               AnalysisRoute, SummaryScreen, SummaryViewModel,
        │       │                         MonthlySummary, AnalysisText
        │       ├─ ask/                   AskRoute, AskScreen, AskViewModel, ChatMessage, AnswerText
        │       ├─ addexpense/            ExpenseFormRoute, AddExpenseScreen, ExpenseFormParts
        │       ├─ scan/                  ReceiptScanState, ReceiptScanViewModel
        │       ├─ states/                CameraIntroScreen, ScanErrorSheet, StateViews (boş durum)
        │       ├─ components/            AmountText, AppSnackbar, CategoryVisuals, ChangeChip, FabSpacing
        │       ├─ language/              LanguageOption, LanguageDialog
        │       ├─ settings/              SettingsDialog (dişli), ThemeDialog (Görünüm)
        │       ├─ util/                  Formatters.kt
        │       └─ theme/                 Theme.kt, Color.kt, Type.kt
        ├─ main/res/
        │   ├─ values/                    Türkçe metinler, ekran ekran ayrı dosyalarda (aşağıda)
        │   ├─ values-en/                 aynı dosyaların İngilizcesi (aynı name'ler)
        │   ├─ drawable/                  ic_photo_camera, ic_photo_library (+ uygulama simgesi)
        │   └─ xml/                       file_paths.xml (kamera), locales_config.xml (diller)
        ├─ test/                          birim testleri (bilgisayarda, hızlı): 24 sınıf
        └─ androidTest/                   cihaz testleri (emülatörde): 12 sınıf
```

**Metin dosyaları:** Metinler ekran ekran ayrıldı; böylece iki kişi (ya da iki ajan) aynı dosyayı aynı anda değiştirmez.
Hepsi tek bir `R.string` içinde birleşir; hangi dosyada durduğu kodu etkilemez. Her dosyanın `values-en/` içinde aynı adlı bir İngilizce eşi var.

| Dosya | İçindeki metinler |
|---|---|
| `strings.xml` | Ortak metinler: kategori adları, eski özelliklerin metinleri, hata mesajları |
| `strings_app.xml` | Sekme adları, "Fiş tara", snackbar'lar, tutar gizli açıklaması |
| `strings_home.xml` | Ana sayfa, bütçe penceresi |
| `strings_expenses.xml` | Harcamalar ekranı |
| `strings_analysis.xml` | Analiz ekranı ve özet cümleleri |
| `strings_assistant.xml` | Asistan ekranı |
| `strings_form.xml` | Fişi kontrol et / harcama formu |
| `strings_states.xml` | Boş durum, kamera tanıtımı, hata sayfası |

**Klasör kuralı:** `data/` = veri ve modeller, `ui/` = ekranlar. Her ekranın kendi klasörü var.
Birden fazla ekranın kullandığı küçük parçalar `ui/components/` klasöründe durur.

**Test ayna kuralı:** Test dosyası, test ettiği dosyayla **aynı paket yolunda** durur ve adının sonuna `Test` eklenir.

---

## 4. Dosyalar: ne yapar, kimi kullanır, kim kullanır

> Her kod dosyasının başında da aynı bilgiler daha ayrıntılı yazılı.
> Bir dosyayı açınca ilk 30 satıra bak: *Ne yapar / Ne işe yarar / Kullandığı dosyalar / Bu dosyayı kullananlar*.

### 4.1 Giriş kapısı ve iskelet

| Dosya | Ne yapar | Kullandığı | Kullanan |
|---|---|---|---|
| `AndroidManifest.xml` | Uygulamayı Android'e tanıtır: Application sınıfı, açılış Activity'si, `INTERNET` izni, kamera için `FileProvider`, dil listesi (`localeConfig`) | `SmartExpenseApplication`, `MainActivity`, `file_paths.xml`, `locales_config.xml` | Android sistemi |
| `SmartExpenseApplication.kt` | Uygulama başlarken, her ekrandan önce oluşur ve `AppContainer`'ı kurar | `AppContainer` | Manifest; ViewModel Factory'leri (`APPLICATION_KEY` ile) |
| `AppContainer.kt` | Tek kopyası olması gereken her şeyi `by lazy` ile bir kez oluşturur: `database`, `expenseRepository`, `settingsRepository`, `receiptScanner`, `imageLoader`, `questionParser` | `ExpenseDatabase`, iki Repository, `ClaudeReceiptScanner`, `ClaudeQuestionParser`, `ImageLoader`, `BuildConfig` | Bütün ViewModel Factory'leri |
| `MainActivity.kt` | **İskelet.** Bkz. aşağıdaki liste | `MainViewModel`, `ReceiptScanViewModel`, 5 Route, `CameraIntroScreen`, `ScanErrorSheet`, `SettingsDialog`, `ThemeDialog`, `LanguageDialog`, `AmountText`, `AppSnackbar`, tema | Manifest |
| `MainViewModel.kt` | Uygulama düzeyindeki işler. Bkz. aşağıdaki liste | `ExpenseRepository`, `SettingsRepository` | `MainActivity`, `RecentCategoriesTest` |

**`MainActivity.kt` ne yapar:**
- `Scaffold` kurar: alt çubuk (4 sekme), "📷 Fiş tara" butonu ve snackbar.
- `NavHost` ile adresleri bağlar:
  - Sekmeler: `home`, `expenses`, `analysis`, `ask`.
  - Diğerleri: `add_expense`, `edit_expense/{expenseId}`, `camera_intro`.
- Fiş tarama alt menüsünü, kamerayı ve galeriyi yönetir.
- Kaydet/düzenle sonrası snackbar'ı gösterir.
- `LocalAmountsHidden` ve `LocalAppSnackbar` değerlerini verir.

**`MainViewModel.kt` ne yapar:**
- `expenses` (düzenlenecek harcamayı bulmak için), `recentCategories` (son 5 harcamanın kategorileri) ve `settings` akışlarını sunar.
- `addExpense` kaydeder ve yeni id'yi döndürür; "GERİ AL" bu id'yi kullanır.
- `updateExpense`, `deleteExpense`, `setCameraIntroSeen` ve `setPendingReceipt` istekleri ilgili depoya iletir.

### 4.2 Model ve veri kaynakları

| Dosya | Ne yapar | Kullandığı | Kullanan |
|---|---|---|---|
| `data/model/Expense.kt` | `@Entity("expenses")`: harcamanın şekli ve veritabanı tablosu. Alanlar: `id`, `storeName`, `amountInKurus` (Long), `date` (LocalDate), `category`, `note?`, **`fromReceipt`** (fişten mi okundu; satırda "✨ fişten" yazar) | `Category` | Hemen her dosya |
| `data/model/Category.kt` | 8 sabit kategori (`enum`). Adı `labelRes` ile `strings.xml`'den gelir. Room sabitin **adını** ("GROCERY") saklar; adı değiştirmek eski kayıtları bozar | `strings.xml` | Neredeyse her ekran ve hesap |
| `data/local/ExpenseDao.kt` | `getAll(): Flow`, `insert`, **`insertOrIgnore`** ("GERİ AL": aynı id'yle geri koyar, varsa dokunmaz), `delete`, `update`. Gövdeyi KSP üretir | `Expense` | `ExpenseDatabase`, `ExpenseRepository` |
| `data/local/ExpenseDatabase.kt` | `@Database(version = 2)`. **`MIGRATION_1_2`**: eski veritabanına `fromReceipt INTEGER NOT NULL DEFAULT 0` sütununu ekler, eski satırlar korunur | `Expense`, `ExpenseDao`, `Converters` | `AppContainer`, `MigrationTest` |
| `data/local/Converters.kt` | `LocalDate` ↔ `"2026-12-02"` | — | `ExpenseDatabase` |
| `data/ExpenseRepository.kt` | Harcamaların tek kapısı: `expenses`, `addExpense` (id döner), `restoreExpense`, `deleteExpense`, `updateExpense` | `ExpenseDao` | `MainViewModel`, `HomeViewModel`, `ExpensesViewModel`, `SummaryViewModel`, `AskViewModel` |
| `data/settings/SettingsRepository.kt` | **DataStore Preferences** ile küçük ayarlar. Bkz. aşağıdaki liste | Jetpack DataStore | `MainViewModel`, `HomeViewModel` |
| `data/SearchText.kt` | `normalizeForSearch`: Türkçe kuralıyla küçültür ve "ı"yı "i" yapar; "MIGROS", "mıgros" ve "Migros" aynı aranır | `Locale` | `ExpensesLogic`, `SpendingAnswer` |
| `data/SampleData.kt` | 6 sahte harcama. **Sadece Preview için** | `Expense` | Preview'lar |

**`SettingsRepository.kt` hangi ayarları tutar:**
- `monthlyBudgetInKurus`: aylık bütçe.
- `amountsHidden`: tutarlar gizli mi.
- `cameraIntroSeen`: kamera tanıtımı görüldü mü.
- `pendingReceiptUri`: "Sonra oku" denen fişin adresi.
- `themeMode`: kullanıcının tema seçimi (Telefonun ayarı / Açık / Koyu); `MainActivity` bundan `darkTheme`'i hesaplar.

Hepsi tek bir `Flow<AppSettings>` olarak akar.

**DataStore nedir?** Telefonda küçük bir dosyada anahtar–değer çiftleri saklayan Jetpack kütüphanesi.
Tek bir değer için Room tablosu kurmak fazla olurdu; bu yüzden ayarlar burada durur. Okuma bir `Flow` olduğu için ayar değişince ekran kendiliğinden yenilenir.

### 4.3 Claude ile konuşan dosyalar

İkisi de aynı 4 hata türünü (`ReceiptScanException`) kullanır: `NoApiKey`, `InvalidKey`, `Network`, `Unreadable`.
Anahtar boşsa internete hiç çıkılmaz.

| Dosya | Ne yapar | Kullanan |
|---|---|---|
| `data/receipt/ReceiptScanner.kt` | Sözleşme (`scan(jpeg): ScannedReceipt`) ve 4 hata türü | `ClaudeReceiptScanner`, `ReceiptScanViewModel`, `QuestionParser` |
| `data/receipt/ClaudeReceiptScanner.kt` | Fotoğrafı Claude'a gönderir (model `claude-opus-5-5`, JSON şeması). Cevapta ayrıca **`uncertainFields`** (emin olunmayan alanlar) ve **`uncertaintyNote`** (kısa neden) istenir | `AppContainer` |
| `data/receipt/ReceiptParser.kt` | Claude'un JSON'unu `ScannedReceipt`'e çevirir. Bozuk alan `null` olur, uygulama çökmez | `ClaudeReceiptScanner` |
| `data/receipt/ScannedReceipt.kt` | Okunan fiş: mağaza, tutar, tarih, kategori (hepsi `null` olabilir) ve güven bilgisi (`uncertainFields`, `uncertaintyNote`) | Parser, form |
| `data/receipt/ImageLoader.kt` | Fotoğrafı uzun kenarı en çok 1568 piksel olacak şekilde küçültür ve JPEG yapar | `ReceiptScanViewModel` |
| `data/ask/QuestionParser.kt` | Sözleşme: "soruyu ver, `SpendingQuery` al" | `ClaudeQuestionParser`, `AskViewModel` |
| `data/ask/ClaudeQuestionParser.kt` | Soruyu ve bugünün tarihini Claude'a gönderir, filtreli sorgu ister. **Harcamaların Claude'a gitmez**, sadece soru metni gider | `AppContainer` |
| `data/ask/SpendingQuery.kt` | Sorunun makine hali: tür (`TOTAL`, karşılaştırma, en çok kategori…) + filtreler | Parser, `SpendingAnswer` |
| `data/ask/SpendingQueryParser.kt` | Claude'un JSON'unu `SpendingQuery`'ye çevirir; geçersiz filtre `null` olur | `ClaudeQuestionParser` |
| `data/ask/SpendingAnswer.kt` | `answerQuery`: sorgunun cevabını **gerçek harcamalardan, kuruş hesabıyla** bulur | `AskViewModel`, `AnswerText` |

### 4.4 Sekmeler (Route + ViewModel + Screen)

| Sekme | Dosyalar | Ne olur |
|---|---|---|
| **Ana sayfa** (`home`) | `HomeRoute` → `HomeViewModel` → `HomeUiState` (`buildHomeUiState`, `budgetProgress`) → `HomeScreen` | Bkz. aşağıdaki liste |
| **Harcamalar** (`expenses`) | `ExpensesRoute` → `ExpensesViewModel` → `ExpensesScreen`; saf mantık `ExpensesLogic` (`groupByDay`, `filterExpenses`) | Bkz. aşağıdaki liste |
| **Analiz** (`analysis`) | `AnalysisRoute` → `SummaryViewModel` → `SummaryScreen`; hesap `MonthlySummary` (`buildMonthlySummary`, `topChanges`, `changePercent`), cümle `AnalysisText` | Bkz. aşağıdaki liste |
| **Asistan** (`ask`) | `AskRoute` → `AskViewModel` → `AskScreen`; balonlar `ChatMessage`, cümle `AnswerText` | Bkz. aşağıdaki liste |

**Ana sayfa:**
- `HomeViewModel`, harcamaları ve ayarları `combine` ile birlikte dinler.
- Ekran öne gelince (`ON_RESUME`) bugünün tarihini yeniler; böylece ay değişimi yakalanır.
- Bütçe penceresi ve göz düğmesi `SettingsRepository`'ye yazar.

**Harcamalar:**
- Silmek `ExpensesViewModel.deleteExpense` ile olur: "X silindi · GERİ AL" çıkar, GERİ AL'a basılırsa `restoreExpense` aynı id'yle geri koyar.
- Bu bekleme işi `expensesUndoScope` içinde çalışır. Bu alan uygulama süreci boyunca yaşar, bu yüzden başka sekmeye geçince de geri alma çalışır.

**Analiz:**
- ◀ ▶ ile ay değişir (gelecek aya gidilemez).
- Bu ayın çubuğu dolu, geçen ayınki taralı çizilir.
- Gösterge nötr renkte, çünkü her kategorinin rengi farklı.

**Asistan:**
- Soru `ClaudeQuestionParser` ile anlaşılır, cevap `answerQuery` ile hesaplanır.
- "Düşünüyorum…" balonu cevapla ya da hatayla değiştirilir.
- Öneri çipine dokunmak o soruyu gönderir.

### 4.5 Form, fiş okuma ve durum ekranları

| Dosya | Ne yapar | Kullanan |
|---|---|---|
| `ui/addexpense/ExpenseFormRoute.kt` | Formun giriş noktası (ekle / fişten / düzenle). İmzası sabit; MainActivity buna güvenir | `MainActivity` |
| `ui/addexpense/AddExpenseScreen.kt` | **"Fişi kontrol et" formu.** Bkz. aşağıdaki liste | `ExpenseFormRoute` |
| `ui/addexpense/ExpenseFormParts.kt` | Formun parçaları: `ScanBanner`, `FieldCard` (güven etiketli kart), `CategoryPicker`, `FormBottomBar`; sıra hesabı `categoryChipOrder` | `AddExpenseScreen` |
| `ui/scan/ReceiptScanState.kt` | `Idle / Loading / Success(receipt) / Error(mesaj, ScanErrorKind)` | ViewModel, form, MainActivity |
| `ui/scan/ReceiptScanViewModel.kt` | `scan(uri)`: önce ImageLoader, sonra Claude, sonra durum. `scanErrorMessage` ve `scanErrorKind` hata türünü mesaja ve sayfa türüne çevirir. `lastUri`, "Sonra oku" için saklanır | `MainActivity` |
| `ui/states/CameraIntroScreen.kt` | Kamera ilk kez açılmadan önceki tanıtım (bir kez gösterilir). Bkz. aşağıdaki not | `MainActivity` (`camera_intro`) |
| `ui/states/ScanErrorSheet.kt` | Fiş okunamayınca alttan açılan sayfa. Hata türüne göre başlık ve sebep gösterir; düğmeler Tekrar çek / Elle gir / Sonra oku | `MainActivity` |
| `ui/states/StateViews.kt` | `EmptyStateView`: ortak boş durum ekranı (emoji, başlık, iki buton). Metni çağıran ekran verir | `HomeScreen`, `ExpensesScreen` |

**`AddExpenseScreen.kt` nasıl çalışır:**
- Aynı form üç modda çalışır: elle ekleme, fişten okuma ve düzenleme.
- Fişten gelen değerler kutulara **bir kez** dolar. Kullanıcının yazdığı bir şey ezilmez.
- Kullanıcı bir alanı düzeltince o alanın "⚠ Kontrol et" etiketi kalkar (`editedMask`).
- "Vazgeç" ve "Kaydet" ekranın altında sabit durur.
- Klavye açılınca içerik yukarı çıkar (`imePadding`).

**`CameraIntroScreen.kt` neden "İzin ver" demiyor:** Kamera, telefonun kendi kamera uygulamasıyla açılıyor ve uygulama izin istemiyor. Bu yüzden düğme "Kamerayı aç" diyor.

### 4.6 Ortak parçalar, yardımcılar, tema

| Dosya | Ne yapar | Kullanan |
|---|---|---|
| `ui/components/AmountText.kt` | `LocalAmountsHidden`; `maskedAmount` ("₺642,50" ya da "•••• ₺"); `AmountText` (eşit genişlikli rakamlar). **Ekranda tutar yazan her yer bunu kullanır** | Bütün ekranlar |
| `ui/components/AppSnackbar.kt` | `LocalAppSnackbar` ve `showUndo(...)`: "… · GERİ AL" gösterir, basıldıysa `true` döner | `MainActivity`, `ExpensesViewModel` |
| `ui/components/CategoryVisuals.kt` | `Category.emoji()`, `categoryColor` (renk körlüğüne uygun Okabe–Ito paleti), `CategoryIcon` | Ana sayfa, Harcamalar, Analiz, form |
| `ui/components/ChangeChip.kt` | "▲ ₺810,00 · %33" (kırmızı), "▼ …" (yeşil), "= ₺0,00" (gri); yazısını `changeChipText` kurar | Ana sayfa, Analiz |
| `ui/components/FabSpacing.kt` | "Fiş tara" butonunun altında kalan listelere bırakılan alt boşluk | Ana sayfa, Harcamalar |
| `ui/util/Formatters.kt` | Para ve tarih çevirileri. Bkz. aşağıdaki liste | Her yer |
| `ui/language/LanguageOption.kt`, `LanguageDialog.kt` | Dil seçenekleri (Telefonun dili / Türkçe / English) ve pencere | `MainActivity` (dişli) |
| `ui/settings/SettingsDialog.kt`, `ThemeDialog.kt`, `data/settings/ThemeMode.kt` | Dişlinin açtığı Ayarlar penceresi (Dil / Görünüm) ve tema seçimi (SYSTEM / LIGHT / DARK). `MainActivity` seçimi `SmartExpenseTheme(darkTheme)` ve sistem çubuğu stiline uygular | `MainActivity` (dişli) |
| `ui/theme/Color.kt` | HCI renk **jetonları** (açık ve koyu). Jeton, bir göreve verilmiş renktir: "ikinci yazı", "artış kırmızısı" gibi | `Theme.kt` |
| `ui/theme/Theme.kt` | `SmartExpenseTheme` ve **`ExtraColors`**: Material'da karşılığı olmayan renkler (artış, azalış, uyarı, yapay zekâ). Ekranlar bunlara `MaterialTheme.extraColors` ile ulaşır. Duvar kâğıdı rengi (dynamic color) kapalı; tasarım her telefonda aynı görünsün diye | Her ekran |
| `ui/theme/Type.kt` | Yazı stilleri ve `AmountTextStyle` (tutarlar için eşit genişlikli rakam) | Tema, `AmountText` |

**`Formatters.kt` içindeki fonksiyonlar:**
- `formatAmount(84750)` → `"₺847,50"`
- `parseAmountToKurus("1.250")` → `125000`
- `formatAmountForInput`
- `formatDayMonth`, `formatFullDate`, `formatMonthYear`
- `formatDifference`
- `appLocale` (uygulamanın dili)

---

## 5. Akışlar (adım adım ne oluyor?)

### 5.1 Uygulama açılınca
```
Android → AndroidManifest.xml
  → SmartExpenseApplication.onCreate()   AppContainer kurulur (her şey by lazy: henüz hiçbiri açılmaz)
  → MainActivity.onCreate() → setContent { }
     → viewModel(MainViewModel.Factory)  → expenseRepository (ilk erişimde smart_expense.db açılır,
                                            gerekirse MIGRATION_1_2 çalışır) + settingsRepository
     → settings ve expenses dinlenir
     → CompositionLocalProvider: LocalAmountsHidden = settings.amountsHidden, LocalAppSnackbar
     → SmartExpenseTheme → Scaffold (alt çubuk + Fiş tara + snackbar)
        → NavHost(startDestination = "home")
           → HomeRoute → viewModel(HomeViewModel.Factory)
                → combine(harcamalar, ayarlar, bugün) → buildHomeUiState → HomeScreen çizilir
```

### 5.2 Fişten harcama ekleme (kamera örneği)
```
1. HomeScreen            "📷 Fiş tara" → MainActivity: alttan 3 seçenekli menü
2. MainActivity          "Fotoğraf çek":
                           cameraIntroSeen değilse → navigate("camera_intro") → CameraIntroScreen
                           "Kamerayı aç" → mainViewModel.setCameraIntroSeen()
3. MainActivity          FileProvider ile cache/receipts/ içinde adres üretir → TakePicture
4. Android               telefonun kamera uygulaması açılır, çekilince Uri ile döner
5. MainActivity          scanViewModel.scan(uri) → navigate("add_expense")
6. ReceiptScanViewModel  Loading → ImageLoader.loadJpeg (küçült) → ClaudeReceiptScanner.scan
7. ReceiptParser         JSON → ScannedReceipt (alanlar + uncertainFields + uncertaintyNote)
8. ReceiptScanViewModel  Success(receipt)  (hata olursa Error(mesaj, ScanErrorKind))
9. AddExpenseScreen      kutular bir kez dolar; emin olunmayan alanlar sarı "⚠ Kontrol et"
                         (Error ise MainActivity formun üstünde ScanErrorSheet açar)
10. Kullanıcı            kontrol eder, düzeltir → "✓ Kaydet" → onSave(expense)  (form fromReceipt = true yazar)
11. MainActivity         mainViewModel.addExpense → yeni id → scanViewModel.reset() → popBackStack()
                         → snackbar "Migros harcaması kaydedildi · GERİ AL"
12. Room                 tablo değişti → bütün sekmelerin akışları yeni listeyi alır → ekranlar yenilenir
```
- "Galeriden seç": 2–4. adımlar yerine sistem fotoğraf seçici (`PickVisualMedia`) açılır, izin gerekmez.
- "Elle gir": `scanViewModel.reset()` çağrılır ve boş forma gidilir.

**"Sonra oku" akışı (internet yokken):**
1. Fişin adresi `SettingsRepository.pendingReceiptUri`'ye yazılır ve form kapanır.
2. Ana sayfada bekleyen fiş kartı çıkar. "Şimdi oku" aynı fotoğrafı tekrar okutur.
3. Kayıt **o fişten okunan harcama kaydedilince** silinir. Vazgeç / geri / hata durumunda kart geri gelir.

**API anahtarı nereden gelir?** `BuildConfig.ANTHROPIC_API_KEY`'den. `app/build.gradle.kts` derlerken onu şu sırayla arar:
1. `-PANTHROPIC_API_KEY=...`
2. `local.properties` içindeki `ANTHROPIC_API_KEY=...` satırı
3. İkisi de yoksa boş yazı

Anahtar boşsa `NoApiKey` hatası çıkar; uygulama çökmez.

### 5.3 Silme ve geri alma (Harcamalar sekmesi)
```
1. ExpensesScreen     satırdaki ⋮ → "Sil" → onDelete(expense)
2. ExpensesRoute      viewModel.deleteExpense(expense, snackbar)
3. ExpensesViewModel  expensesUndoScope.launch {
                        repository.deleteExpense(expense)             → satır kalkar
                        val undone = snackbar.showUndo("Migros silindi")  → bildirim bekler
                        if (undone) repository.restoreExpense(expense) → AYNI id ile geri gelir
                      }
```
**Neden ayrı bir alan (scope)?** `viewModelScope` ekran kapanınca iptal olur. Başka sekmeye geçince "GERİ AL" bekleyişi de ölürdü.
`expensesUndoScope` uygulama süreci boyunca yaşar, bu yüzden geri alma sekme değişiminden etkilenmez.

İkinci bir silme, ilk bildirimi kapatır. Ekran döndürülürse ya da dil değişirse açık bildirim kaybolur, ama harcama kaybolmaz.

### 5.4 Düzenleme
```
1. HomeScreen / ExpensesScreen   harcamaya dokun (ya da ⋮ → Düzenle) → onEdit(id)
2. MainActivity                  navigate("edit_expense/5") → NavHost {expenseId} = 5
3. MainActivity                  mainViewModel.expenses içinden id 5'i bulur → ExpenseFormRoute(existing = harcama)
4. AddExpenseScreen              "Harcamayı düzenle", kutular dolu (tutarlar gizli olsa da formda gerçek tutar görünür)
5. "Kaydet"                      mainViewModel.updateExpense(kopya) → popBackStack() → snackbar "Migros güncellendi"
```

### 5.5 Asistana soru sorma
```
1. AskScreen          yazı kutusu ya da öneri çipi → onSend("Bu ay markete ne kadar harcadım?")
2. AskViewModel       Question balonu + "Düşünüyorum…" balonu eklenir
3. ClaudeQuestionParser   soru + bugünün tarihi → Claude → JSON → SpendingQuery(TOTAL, GROCERY, 1–31 Aralık)
4. AskViewModel       repository.expenses'tan güncel liste → answerQuery(sorgu, liste) → SpendingAnswer.Total(₺…)
5. AnswerText         cevabı cümleye çevirir, tutarlar kalın → "Düşünüyorum…" balonunun yerine geçer
```

### 5.6 Ekran döndürülünce / uygulama kapanınca
- **Döndürme:**
  - ViewModel'ler kalır.
  - `rememberSaveable` ile tutulan form alanları geri gelir.
  - NavController hangi ekranda olduğunu hatırlar.
  - Açık snackbar kaybolur; bu bilerek kabul edildi.
- **Tamamen kapanma:**
  - ViewModel'ler ve ekran geçmişi silinir.
  - Harcamalar (`smart_expense.db`) ve ayarlar (DataStore dosyası) telefonda kalır.

---

## 6. Durum (state) nerede yaşıyor?

| Durum | Nerede | Neden orada |
|---|---|---|
| Harcamalar (asıl kaynak) | Room (`smart_expense.db`, `expenses` tablosu) | Uygulama kapanınca da kalmalı |
| Bütçe, tutarlar gizli mi, kamera tanıtımı görüldü mü, bekleyen fiş, tema seçimi | DataStore (`SettingsRepository`) | Tek değerler; kalıcı olmalı, tablo gerekmez |
| Ekrana hazır ana sayfa paketi | `HomeViewModel.uiState` | Harcama + ayar + bugünden hesaplanır |
| Seçili analiz ayı | `SummaryViewModel` | Döndürmede kalmalı |
| Sohbet balonları | `AskViewModel` | Döndürmede kalmalı; uygulama kapanınca silinmesi sorun değil |
| Fiş okuma durumu | `ReceiptScanViewModel.state` | MainActivity (başlatır) ve form (gösterir) aynı kopyayı görmeli |
| "GERİ AL" bekleyişi | `expensesUndoScope` (süreç ömürlü) | Sekme değişince ölmemeli |
| Harcamalar ekranında seçili kategori, arama yazısı | `ExpensesScreen` içinde `rememberSaveable` | Sadece o ekranın geçici durumu |
| Formdaki kutular, düzeltilen alanlar (`editedMask`), fiş uygulandı mı | `AddExpenseScreen` içinde `rememberSaveable` | Döndürmede kullanıcının düzeltmesi ezilmesin |
| Hangi ekrandayız | `NavController` | Navigation kütüphanesinin işi |
| Tutar geçerli mi, bütçe yüzdesi, yüzde değişim | **Saklanmaz**, her seferinde hesaplanır | Tek doğruluk kaynağı; saklanırsa çelişebilir |

**Kural:**
- Kullanıcının yazdığı geçici şey → `rememberSaveable`.
- Uygulamanın verisi → ViewModel. Kalıcı olacaksa Room ya da DataStore.
- Başka bir değerden hesaplanabilen şey → saklanmaz, hesaplanır.

---

## 7. Navigation

Adresler `MainActivity.kt` içinde tek yerde, `Routes` nesnesinde durur:

| Adres | Ne |
|---|---|
| `home`, `expenses`, `analysis`, `ask` | 4 sekme |
| `add_expense` | yeni harcama formu (boş ya da fişten dolan) |
| `edit_expense/{expenseId}` | düzenleme formu |
| `camera_intro` | kamera tanıtımı |

**Gezinme kuralları:**
- Sekmeye basınca `navigateToTab` çalışır: ana sayfanın üstündeki her şey kapanır, seçilen sekme açılır, sekmenin eski durumu geri gelir.
- Bir sekmede geri tuşu → Ana sayfa. Ana sayfada geri tuşu → uygulamadan çıkış.
- "Fiş tara" butonu sadece Ana sayfa ve Harcamalar'da görünür.
- Sekme olmayan bir adrese ya da Asistan'a geçince açık snackbar kapatılır.
- Çift dokunuş koruması: gezinme sadece bir sekmedeyken (`isOnTab()`) yapılır.

---

## 8. Kütüphaneler (`gradle/libs.versions.toml`)

| Kütüphane | Sürüm | Ne için |
|---|---|---|
| Android Gradle Plugin | 9.4.1 | Projeyi derleyen araç |
| Kotlin | 2.2.10 | Dil |
| Compose BOM | 2026.02.01 | Compose kütüphanelerinin uyumlu sürümleri |
| core-ktx | 1.19.1 | Android için Kotlin kolaylıkları |
| activity-compose | 1.13.0 | `setContent`, kamera/galeri başlatıcıları |
| appcompat | 1.7.1 | `AppCompatActivity` ve uygulama içi dil seçimi |
| lifecycle (runtime / viewmodel-compose / runtime-compose) | 2.11.0 | ViewModel, `collectAsStateWithLifecycle` |
| navigation-compose | 2.10.2 | `NavHost`, `NavController` |
| room-runtime / room-ktx / room-compiler (`ksp`) | 2.8.5 | Veritabanı |
| KSP | 2.3.14 | Room'un kodunu derlemede üretir |
| datastore-preferences | 1.3.0 | Küçük ayarlar (bütçe, tutar gizleme…) |
| anthropic-java | 3.3.0 | Claude API (içinde OkHttp ve Jackson gelir) |
| junit / androidx-junit / espresso | 4.13.2 / 1.3.0 / 3.7.0 | Testler |

Uygulama ayarları (`app/build.gradle.kts`): paket `com.eren.smartexpense`, **minSdk 26** (Android 8.0), targetSdk 37.

**Yeni kütüphane ekleme sırası:**
1. `libs.versions.toml` dosyasına `[versions]` ve `[libraries]` satırlarını ekle.
2. `app/build.gradle.kts` dosyasına `implementation(libs.xxx)` ekle.
3. Gradle Sync yap.

Addaki `-` işaretleri Gradle'da `.` olur.

---

## 9. Testler

| Tür | Sayı | Nerede çalışır |
|---|---|---|
| Birim testleri (`src/test`) | **210 test, 24 sınıf** | Bilgisayarda, saniyeler içinde |
| Cihaz testleri (`src/androidTest`) | **104 test, 12 sınıf** | Emülatörde (Room, Compose ekranları, migration) |

Son durum (10 Aralık 2026): hepsi geçiyor, `lintDebug` 0 hata.

**Önemli birim testleri:**
- `FormattersTest` (32), `MonthlySummaryTest` (20), `ReceiptParserTest` (17), `SpendingAnswerTest` (12)
- `AnalysisTextTest` (11), `ClaudeQuestionParserTest` (11), `BudgetProgressTest` (9)
- `PendingReceiptTest` (7), `ExpensesLogicTest` (6), `ExpensesViewModelTest` (4: silme ve geri alma)

**Cihaz testleri:**
- `AskScreenTest` (19), `AddExpenseScreenTest` (17), `HomeScreenTest` (9), `ExpensesScreenTest` (9)
- `StatesTest` (8), `SummaryScreenTest` (7), `ExpenseDaoTest` (6), `LanguageDialogTest` (3)
- `MigrationTest` (1): sürüm 1 veritabanı sürüm 2'ye geçince satırlar korunuyor mu?

**Cihaz testlerinde dikkat:** Beklenen metinler `composeTestRule.activity`'den okunur.
Sebep: uygulamanın dili (tr) ile emülatörün dili (en) farklı olabilir.

**Çalıştırma:**

Birim testleri:
```
./gradlew testDebugUnitTest
```

Cihaz testleri (emülatör açıkken), önce yükle:
```
./gradlew installDebug installDebugAndroidTest
```
Sonra çalıştır:
```
adb shell am instrument -w com.eren.smartexpense.test/androidx.test.runner.AndroidJUnitRunner
```
Bu ortamda `connectedDebugAndroidTest` çalışmıyor. İstersen sınıfın yanındaki yeşil ▶ ile de çalıştırabilirsin.

---

## 10. Proje kuralları (kısaca)

- Kod adları **İngilizce**; yorumlar Türkçe.
- Ekranda görünen her metin `res/values/strings*.xml` içinde (Türkçe) ve `values-en/` içinde (İngilizce); koda gömülmez.
- **Para:**
  - Her zaman **kuruş cinsinden `Long`**; `Double` kullanılmaz. Yazıdan çevirirken `BigDecimal`.
  - Ekranda tutar her zaman `AmountText` / `maskedAmount` ile yazılır; yoksa göz düğmesi o tutarı gizleyemez.
  - Biçim `"₺810,00"`: ₺ sayıdan önce gelir.
- **Renk:**
  - Renk koda yazılmaz; `MaterialTheme.colorScheme` ya da `MaterialTheme.extraColors` kullanılır.
  - Artış kırmızısı ve azalış yeşili her zaman ▲/▼ işaretiyle birlikte kullanılır (renk körlüğü için).
- Sürümler sadece `libs.versions.toml`'da.
- Her kod dosyasının başında açıklama bloğu var. **Kod değişince bu blok da güncellenir.**
- Claude API anahtarı asla koda ya da git'e girmez (`local.properties`); yayından önce bir sunucunun arkasına taşınmalı.

---

## 11. Yol haritası

| Sıra | Konu | Durum |
|---|---|---|
| ✅ 1 | Room + Repository | 2 Aralık 2026 · [ROOM-GUIDE.md](ROOM-GUIDE.md) |
| ✅ 2 | Silme, düzenleme | 2–3 Aralık 2026 |
| ✅ 3 | Fişten okuma (Claude API) | 4 Aralık 2026 · [RECEIPT-GUIDE.md](RECEIPT-GUIDE.md) |
| ✅ 4 | Aylık özet ve geçen ayla kategori karşılaştırması | Analiz sekmesi |
| ✅ 5 | Doğal dilde soru | Asistan sekmesi |
| ✅ 6 | Çoklu dil (tr/en), karanlık tema | Dişli → Dil; dişli → Görünüm (Telefonun ayarı / Açık / Koyu) |
| ✅ 7 | HCI tasarımı | 10 Aralık 2026, `main`'de (birleştirme commit'i `a4843ce`) |
| 8 | Gerçek API anahtarıyla fiş okuma ve Asistan denemesi | Anahtar alınınca `local.properties` dosyasına `ANTHROPIC_API_KEY=...` satırı yazılacak |
| 9 | Yayından önce anahtarı bir sunucunun arkasına taşımak | APK içindeki anahtar herkes tarafından okunabilir |

**Bilinen geçici şeyler:**
- Gerçek anahtarla fiş okuma ve Asistan henüz denenmedi.
- Ana sayfadaki ay yazısı sadece gösterim; ay değiştirmek için Analiz sekmesi kullanılır.
- Ekran döndürülünce açık "GERİ AL" bildirimi kaybolur.
- `SampleData` sadece Preview için.
