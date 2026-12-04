# Fiş Okuma Rehberi — SmartExpense fişten harcamayı nasıl okuyor?

> Yazıldığı tarih: 4 Aralık 2026 · Dal (branch): `receipt-scan`
> Bu dosyayı baştan sona sırayla oku. Her bölümde **hangi dosyadayız**, o dosya **neyi çağırıyor**, **kim onu çağırıyor** yazıyor.
> Kodun kendisini de yanında aç: her dosyanın başındaki açıklama bloğu ve satır yorumları bu rehberle aynı dili konuşuyor.

---

## İçindekiler

1. [Bu özellik ne yapıyor?](#1-bu-özellik-ne-yapıyor)
2. [Baştan sona akış: "+" a basmaktan dolu forma](#2-baştan-sona-akış)
3. [Dosya dosya anlatım](#3-dosya-dosya-anlatım)
4. [Hata mesajları ve ne zaman çıktıkları](#4-hata-mesajları)
5. [Testler ve neyi kanıtlıyorlar](#5-testler)
6. [Anahtarı ekleme (projenin sonunda, birlikte)](#6-anahtarı-ekleme)
7. [Güvenlik uyarısı](#7-güvenlik-uyarısı)
8. [Sözlük](#8-sözlük)

---

## 1. Bu özellik ne yapıyor?

Eskiden bir harcama eklemek için mağaza adını, tutarı ve kategoriyi elle yazıyordun. Şimdi:

1. Ana sayfada **"+"** a basıyorsun, altta 3 seçenekli bir menü açılıyor: **Fotoğraf çek**, **Galeriden seç**, **Elle gir**.
2. Fotoğraf seçersen (ya da çekersen) uygulama fotoğrafı **Claude'a** (Anthropic'in yapay zekâsı) gönderiyor.
3. Claude fişe bakıp **mağaza adını, toplam tutarı, tarihi ve kategoriyi** okuyor.
4. Harcama formu açılıyor ve bu bilgiler **kendiliğinden doluyor**. Sen kontrol ediyorsun, gerekirse düzeltiyorsun, **Kaydet**'e basıyorsun.

Önemli: Claude'un okuduğu şey **öneridir**. Form her zaman senin elinde; yanlış okunan bir alanı düzeltebilirsin. Okuyamadığı alan boş kalır (tahmin etmez).

Şu an **gerçek bir API anahtarı eklenmedi**. Bu yüzden fotoğraf seçince form açılıyor ve üstünde "Claude API anahtarı henüz eklenmedi. Harcamayı elle girebilirsin." yazıyor. Uygulama çökmüyor, her şey elle girmeye devam ediyor. Anahtarı projenin sonunda birlikte ekleyeceğiz (bölüm 6).

Bu arada forma bir **tarih seçici** de eklendi: tarih kutusuna dokununca takvim açılıyor (fiş dünden kalma olabilir).

---

## 2. Baştan sona akış

Aşağıda "+" a bastığın andan formun dolmasına kadar sırayla ne oluyor. Her satır "**dosya** şunu çağırır → **sonraki dosya** şunu yapar" biçiminde.

### 2.1 Galeriden seç

```
1.  MainActivity.kt            "+" butonunun onClick'i showAddSheet = true yapar
                               → ModalBottomSheet (alttan açılan menü) çizilir
2.  MainActivity.kt            "Galeriden seç" satırına dokunulunca menüyü kapatır ve
                               galleryLauncher.launch(PickVisualMedia.ImageOnly) çağırır
3.  Android sistemi            Kendi fotoğraf seçicisini açar. Sen bir fotoğraf seçersin.
                               Sistem bize o fotoğrafın adresini (Uri) geri verir
4.  MainActivity.kt            galleryLauncher'ın sonuç lambdası çalışır → startScanAndOpenForm(uri)
5.  MainActivity.kt            ÖNCE scanViewModel.scan(uri) çağırır
                               SONRA navController.navigate("add_expense") ile formu açar
6.  ReceiptScanViewModel.kt    scan(): state = Loading yapar, viewModelScope.launch ile bir coroutine başlatır
7.  ReceiptScanViewModel.kt    withContext(Dispatchers.IO) { imageLoader.loadJpeg(uri) } çağırır
8.  ImageLoader.kt             loadJpeg(): fotoğrafı açar, küçültür, JPEG baytlarına çevirir ve geri verir
9.  ReceiptScanViewModel.kt    scanner.scan(jpeg) çağırır (scanner aslında ClaudeReceiptScanner)
10. ClaudeReceiptScanner.kt    scan(): anahtar boşsa NoApiKey fırlatır ve biter.
                               Doluysa baytları base64'e çevirir, istek paketini kurar,
                               Anthropic SDK ile Claude'a gönderir ve cevabı bekler
11. ReceiptParser.kt           ClaudeReceiptScanner, cevap metnini parseReceiptJson'a verir;
                               o da JSON'u ScannedReceipt paketine çevirir
12. ReceiptScanViewModel.kt    Başarılıysa state = Success(receipt),
                               hata olduysa state = Error(scanErrorMessage(e)) yapar
13. AddExpenseScreen.kt        scanState değişti: Loading ise "Fiş okunuyor…" gösterir,
                               Error ise kırmızı mesaj gösterir,
                               Success ise LaunchedEffect kutuları doldurur
14. Sen                        Bilgileri kontrol eder, "Kaydet"e basarsın
15. MainActivity.kt            onSave: homeViewModel.addExpense(expense) + scanViewModel.reset() + popBackStack()
16. HomeViewModel.kt → ExpenseRepository.kt → ExpenseDao.kt   Room'a yazılır (ROOM-GUIDE.md'deki yol)
```

**5. adımda sıra neden önemli?** Form açılırken ViewModel çoktan `Loading` durumunda olmalı. Tersini yapsak form bir an `Idle` ile açılır, sonra `Loading`'e geçerdi: ekranda gereksiz bir titreme olurdu.

### 2.2 Fotoğraf çek

Adım 1 aynı. Sonra:

```
2.  MainActivity.kt   "Fotoğraf çek": cache klasöründe receipts/receipt.jpg dosyasını hazırlar
                      → FileProvider.getUriForFile(...) o dosya için content:// adresi üretir
                      → cameraUriString'e yazar (rememberSaveable: Activity ölürse kaybolmasın)
                      → cameraLauncher.launch(uri) ile kamerayı açar
3.  Android kamerası  Fotoğrafı çeker ve bizim verdiğimiz adrese yazar
4.  MainActivity.kt   cameraLauncher'ın sonucu "true" (kaydedildi) ise → startScanAndOpenForm(uri)
5-16.                 Galeri akışıyla aynı
```

Telefonda kamera uygulaması yoksa `launch` hata fırlatır; `try/catch` bunu yakalar ve "Kamera uygulaması bulunamadı" uyarısı (Toast) gösterir, uygulama çökmez.

### 2.3 Elle gir

```
1.  MainActivity.kt   "Elle gir": menüyü kapatır, scanViewModel.reset() çağırır
                      (önceki taramadan kalan sonuç forma dolmasın diye)
2.  MainActivity.kt   navController.navigate("add_expense") → boş form açılır
```

### 2.4 Kim kimi tanıyor? (bağlantı haritası)

```
AndroidManifest.xml ── INTERNET izni, FileProvider ── file_paths.xml
        │
SmartExpenseApplication ─ kurar ─► AppContainer
                                     ├─ receiptScanner = ClaudeReceiptScanner(BuildConfig.ANTHROPIC_API_KEY)
                                     └─ imageLoader    = ImageLoader(context)
                                              │ (ReceiptScanViewModel.Factory buradan alır)
                                              ▼
MainActivity ── scan(uri) ──► ReceiptScanViewModel ──► ImageLoader        (fotoğraf → JPEG)
     │                              │            └──► ReceiptScanner (arayüz)
     │                              │                      ▲ uygular
     │ scanState                    │ state          ClaudeReceiptScanner ──► Claude API (internet)
     ▼                              ▼                      │ cevap metni
AddExpenseScreen ◄── ReceiptScanState                ReceiptParser ──► ScannedReceipt
```

Kural: **ekranlar (AddExpenseScreen) internet ya da Claude'dan habersizdir.** Sadece `ReceiptScanState` görürler. `ReceiptScanViewModel` de Claude'u bilmez; sadece `ReceiptScanner` sözleşmesini bilir. Claude'u ileride başka bir şeyle değiştirsek bile sadece `ClaudeReceiptScanner` ve `AppContainer` değişir.

---

## 3. Dosya dosya anlatım

Her dosya için: **Ne yapar · Neden böyle · Kim çağırır · Neyi çağırır.**

### 3.1 `app/build.gradle.kts` ve `local.properties` — anahtarın yolu

- **Ne yapar:** Derleme sırasında Claude API anahtarını bulur ve otomatik üretilen `BuildConfig` sınıfına `ANTHROPIC_API_KEY` adıyla koyar. Sırayla bakar: (1) komut satırında `-PANTHROPIC_API_KEY=...` verildi mi, (2) `local.properties` içinde `ANTHROPIC_API_KEY=...` satırı var mı, (3) hiçbiri yoksa boş yazı `""`.
- **Neden böyle:** Anahtar **asla** koda yazılmaz ve git'e girmez (CLAUDE.md kuralı). `local.properties` zaten `.gitignore`'da. Anahtar yoksa derleme hata vermesin diye varsayılan boş yazı; uygulama o zaman "anahtar eklenmedi" der.
- **Kim çağırır:** Gradle, her derlemede.
- **Neyi çağırır:** `rootProject.file("local.properties")` dosyasını okur. Ürettiği `BuildConfig`'i `AppContainer.kt` kullanır.
- Aynı dosyada `buildConfig = true` ayarı var (yeni Android sürümlerinde `BuildConfig` üretimi varsayılan olarak kapalı) ve `implementation(libs.anthropic.java)` ile Claude kütüphanesi eklenmiş. Sürüm numarası `gradle/libs.versions.toml`'da (kural: sürümler sadece orada).

### 3.2 `AndroidManifest.xml` ve `res/xml/file_paths.xml`

- **Ne yapar:** Manifest'e iki şey eklendi: `INTERNET` izni (Claude'a istek gidebilsin) ve bir `FileProvider` (kamera fotoğrafı için güvenli geçici kapı). `file_paths.xml`, bu kapının hangi klasörü paylaşabileceğini söyler: sadece uygulamanın cache klasöründeki `receipts/`.
- **Neden böyle:** `INTERNET` "normal" izindir, kullanıcıya sorulmaz. `CAMERA` iznini bilerek **istemiyoruz**: fotoğrafı bizim uygulamamız değil sistemin kamera uygulaması çekiyor. Kamera uygulaması bizim klasörümüze doğrudan yazamaz (her uygulamanın dosyaları başkasına kapalıdır), o yüzden FileProvider gerekli.
- **Kim çağırır:** Android sistemi (Manifest'i), `MainActivity` (`FileProvider.getUriForFile`).
- **Neyi çağırır:** `androidx.core.content.FileProvider` sınıfı, `file_paths.xml`.

### 3.3 `data/receipt/ScannedReceipt.kt` — okunan fişin paketi

- **Ne yapar:** Dört alanlı `data class`: `storeName`, `amountInKurus`, `date`, `category`. Hepsi `?` ile işaretli: **null olabilir**.
- **Neden böyle:** Claude bir alanı okuyamayabilir (bulanık tarih gibi). Her alan ayrı ayrı "yok" olabilsin ki okunabilenler forma yazılsın, okunamayanlar boş kalsın. Tutar `Expense`'teki gibi **kuruş cinsinden `Long`** (para için `Double` kullanmıyoruz).
- **Kim çağırır / kullanır:** `ReceiptParser` üretir, `ClaudeReceiptScanner` döndürür, `ReceiptScanState.Success` taşır, `AddExpenseScreen` okur.
- **Neyi çağırır:** `Category` ve `LocalDate` tiplerini kullanır; kod çağırmaz.

### 3.4 `data/receipt/ReceiptScanner.kt` — sözleşme ve hata türleri

- **Ne yapar:** İki şey tanımlar. (a) `interface ReceiptScanner` içinde tek fonksiyon: `suspend fun scan(jpeg: ByteArray): ScannedReceipt`. Gövdesi yok; sadece "fiş okuyan şey şunu yapabilmeli" der. (b) `sealed class ReceiptScanException` ve 4 alt türü: `NoApiKey`, `InvalidKey`, `Network`, `Unreadable`.
- **Neden böyle:** `interface` sayesinde ViewModel "Claude" yazan bir sınıfa değil "okuyucu" sözleşmesine bağlı. Testte sahte okuyucu verilebilir, ileride başka bir yapay zekâya geçilebilir. Hataları dört türe indirmemizin sebebi, kullanıcıya gösterilecek mesajların da dört tane olması (bölüm 4). `sealed` olduğu için Kotlin dört türü de bilir: `scanErrorMessage` içindeki iç `when` (`else` kolu yok) bu dört türü sayar; yeni bir tür ekleyip oraya yazmazsak **derleyici hata verir**.
- **Kim çağırır:** `ReceiptScanViewModel` (`scanner.scan(...)` ve hataları yakalarken), `AppContainer` (tipi olarak).
- **Neyi çağırır:** Hiçbir şey çağırmaz, sadece tanım.

### 3.5 `data/receipt/ClaudeReceiptScanner.kt` — Claude'a istek atan sınıf

- **Ne yapar:** `ReceiptScanner` sözleşmesinin gerçek uygulaması (`: ReceiptScanner`). `scan(jpeg)` şunları sırayla yapar:
  1. Anahtar boşsa (`isBlank`) hiç internete çıkmadan `NoApiKey` fırlatır.
  2. `withContext(Dispatchers.IO)` ile arka plana geçer (bekleme ekranı dondurmasın).
  3. `buildParams`: isteği kurar. Fotoğraf `base64` metnine çevrilip bir **resim bloğu** olur; yanına Türkçe bir **talimat metni** konur ("mağaza adı, toplam, tarih, kategori oku; emin olmadığın alan için null ver; tutarı '1250.90' biçiminde yaz; tarihi YYYY-MM-DD yaz; bugünün tarihi şu, iki haneli yılları ona göre tamamla"). Model `claude-opus-5-5`, `effort = LOW`, `maxTokens = 4000`.
  4. `buildOutputFormat`: Claude'un cevabının **JSON şemasını** verir (dört alan, hepsi "yazı ya da null"; kategori sadece `Category` adlarından biri ya da null). Sunucu cevabı bu şemaya uymaya zorlar (model normal bitirdiğinde; reddetme ve uzunluk sınırı ayrıca kontrol edilir).
  5. `client.messages().create(params)` ile gönderir ve cevabı bekler.
  6. Önce **durma nedenine** bakar: Claude cevap vermeyi reddettiyse (`REFUSAL`) ya da cevap uzunluk sınırında kesildiyse (`MAX_TOKENS`) okunacak tam bir JSON yoktur → `Unreadable`.
  7. Cevap metnini `parseReceiptJson`'a verir; `null` dönerse `Unreadable`.
  8. Hataları çevirir: 401/403 → `InvalidKey`, `AnthropicIoException` (internet yok) → `Network`, diğer sunucu hataları → `Unreadable`.
- **Neden böyle:** `effort LOW`: fiş okumak basit, uzun düşünmeye gerek yok; daha hızlı ve ucuz. Bu modelde `budget_tokens` kullanılmaz, düşünme miktarı `effort` ile ayarlanır. JSON şeması sayesinde model normal bitirdiğinde cevap düzgün bir JSON gelir, bozuk metinle uğraşmayız. İstemci `by lazy`: HTTP bağlantı havuzu ilk istekte bir kez kurulur. İstemciye **60 saniyelik zaman aşımı** (`timeout`) konur: yoksa kötü internette dönen çember dakikalarca sürebilirdi.
- **Kim çağırır:** `AppContainer` onu oluşturur; `ReceiptScanViewModel` `scan`'i çağırır.
- **Neyi çağırır:** Anthropic Java SDK (`AnthropicOkHttpClient`, `MessageCreateParams`...), `parseReceiptJson` (ReceiptParser.kt), `Category.entries` (şema için), `ReceiptScanException` türleri.

### 3.6 `data/receipt/ReceiptParser.kt` — JSON'u pakete çeviren

- **Ne yapar:** `parseReceiptJson(json: String): ScannedReceipt?` fonksiyonu. Claude'un cevabı bir **JSON metnidir**: `{"storeName":"Migros","total":"245.90","date":"2026-12-03","category":"GROCERY"}`. Fonksiyon bunu **Jackson** ile okur ve alanları tek tek çevirir:
  - mağaza: boşlukları atılmış yazı (boşsa null)
  - tutar: "₺", "TL" ve boşlukları atar, sonra formdaki `parseAmountToKurus` ile **kuruşa** çevirir (böylece "1.250,00" da "1250.00" da doğru okunur; "abc" ya da "0" null olur)
  - tarih: `LocalDate.parse`; biçim yanlışsa null
  - kategori: adı `Category` içinde bulur; **listede olmayan bir ad gelirse `OTHER` ("Diğer")**
  - JSON olmayan ya da `{ }` olmayan bir yazı gelirse tümüyle `null` döner.
- **Neden böyle:** Bu fonksiyon internete ve Android'e bağlı değil, **saf bir hesap**; bu yüzden 7 birim testiyle bilgisayarda hızlıca denenebilir. `runCatching` ile bozuk veri çökme yerine `null` olur. Tutar kuralını yeniden yazmak yerine `parseAmountToKurus`'u kullanmak, formla aynı kuralı garanti eder.
- **Kim çağırır:** `ClaudeReceiptScanner` ve `ReceiptParserTest`.
- **Neyi çağırır:** Jackson (`ObjectMapper.readTree`), `parseAmountToKurus` (Formatters.kt), `Category.entries`, `LocalDate.parse`.

### 3.7 `data/receipt/ImageLoader.kt` — fotoğrafı göndermeye hazırlayan

- **Ne yapar:** `loadJpeg(uri): ByteArray`. Dört aşama: (1) `inJustDecodeBounds` ile sadece **boyutları** oku (dev fotoğrafı boşuna belleğe almamak için); (2) `calculateInSampleSize` ile bulunan katsayıyla **küçülterek** aç; (3) uzun kenar hâlâ 1568'den büyükse oranı bozmadan tam 1568'e indir; (4) **JPEG, kalite 85** olarak sıkıştırıp baytları ver.
- **Neden böyle:** Telefon fotoğrafları 12 MP ve 5-10 MB olabilir. 1568 piksel bir **maliyet ve hız** tercihidir: küçük resim daha az token (daha ucuz) ve daha hızlı yükleme demektir, fiş yazısını okumaya da yeter. Bu model daha büyük resimleri de okuyabilir; küçük yazılı fişlerde okuma kötüyse `MAX_EDGE`'i artırmayı birlikte deneriz. Küçültmeyi **açarken** yapmak (inSampleSize) belleği korur: 12 MP bir fotoğrafı tam açmak telefonu zorlar. `calculateInSampleSize` ayrı ve saf bir fonksiyon, yani Android olmadan test edilebiliyor.
- **Kim çağırır:** `ReceiptScanViewModel` (`Dispatchers.IO` içinde, çünkü dosya okumak yavaştır). Nesneyi `AppContainer` kurar (`Context` verir).
- **Neyi çağırır:** `context.contentResolver.openInputStream(uri)`, `BitmapFactory`, `Bitmap.createScaledBitmap`, `Bitmap.compress`.

### 3.8 `AppContainer.kt` — iki yeni tek kopya

- **Ne yapar:** Eskiden veritabanı ve repository'yi tutuyordu; şimdi ayrıca `receiptScanner` (= `ClaudeReceiptScanner(BuildConfig.ANTHROPIC_API_KEY)`) ve `imageLoader` (= `ImageLoader(context)`) tutar. Hepsi `by lazy`: ilk istenince kurulur.
- **Neden böyle:** `receiptScanner`'ın tipi sınıf değil **sözleşme** (`ReceiptScanner`): kullanan taraf Claude'u bilmez. Anahtarın koda girdiği tek yer burası, o da `BuildConfig` üzerinden.
- **Kim çağırır:** `ReceiptScanViewModel.Factory` (Application üzerinden).
- **Neyi çağırır:** `ClaudeReceiptScanner`, `ImageLoader`, `BuildConfig`.

### 3.9 `ui/scan/ReceiptScanState.kt` — durum listesi

- **Ne yapar:** `sealed interface` ile fiş okumanın dört olası durumunu tanımlar: `Idle` (bir şey yok), `Loading` (okunuyor), `Success(receipt)` (okundu), `Error(messageRes)` (hata, mesajın numarasıyla).
- **Neden böyle:** Ekran sadece "şu an hangi durumdayız?" sorusuna cevap verir; internetin nasıl çalıştığını bilmez. `Error` metni değil, `strings.xml` kaynağının **numarasını** (`@StringRes Int`) taşır: böylece ViewModel `Context`'e ihtiyaç duymaz, dil değişirse ekran doğru metni kendisi getirir.
- **Kim çağırır / kullanır:** `ReceiptScanViewModel` üretir, `MainActivity` toplar (`collectAsStateWithLifecycle`), `AddExpenseScreen` çizer.
- **Neyi çağırır:** `ScannedReceipt` tipini taşır.

### 3.10 `ui/scan/ReceiptScanViewModel.kt` — taramayı yöneten

- **Ne yapar:**
  - `state: StateFlow<ReceiptScanState>`: ekranın dinlediği durum (dışarıya sadece-okunur açılır; değiştirmek için `_state` var, o `private`).
  - `scan(uri)`: önce `Loading` yazar, **önceki iş hâlâ sürüyorsa iptal eder** (`scanJob?.cancel()`), sonra yeni bir coroutine başlatır: `imageLoader.loadJpeg` (IO'da) → `scanner.scan` → `Success`. Hata olursa `Error(scanErrorMessage(e))`.
  - `reset()`: çalışan işi iptal edip `Idle`'a döner.
  - `scanErrorMessage(error)`: sınıfın dışında duran saf fonksiyon; hata türünü `R.string.scan_error_...` numarasına çevirir.
  - `Factory`: `viewModel()` parametreli ViewModel'i kendisi kuramaz; tarifi burada verilir (`HomeViewModel.Factory` ile aynı kalıp).
- **Neden böyle:** `scanJob` iptali iki sorunu çözer: kullanıcı fotoğraf seçip geri dönüp "Elle gir"e basarsa eski iş sonradan bitip boş formu doldurmasın; iki tarama art arda başlarsa yavaş kalan ilki ikincinin sonucunu ezmesin. `CancellationException`'ı yakalayıp tekrar fırlatırız: iptal bir "hata" değil, coroutine'in normal durma yoludur; yutarsak iptal sistemi bozulur. ViewModel olduğu için döndürmede **silinmez**, yani tarama bitmeden telefonu çevirsen de sonuç kaybolmaz. Ama ViewModel **işlem ölümünden** (process death) sağ çıkmaz: Android uygulamayı tarama sürerken arka planda öldürürse ViewModel sıfırdan kurulur ve form boş açılır, sonuç gelmez.
- **Kim çağırır:** `MainActivity` (`scan`, `reset`, `state`).
- **Neyi çağırır:** `ImageLoader.loadJpeg`, `ReceiptScanner.scan`, `ReceiptScanException` türleri, `AppContainer` (Factory'de).

### 3.11 `ui/addexpense/AddExpenseScreen.kt` — forma eklenenler

- **Ne yapar:** Üç yeni şey:
  1. **`scanState` parametresi** (varsayılan `Idle`, yani eski kullanımlar bozulmaz). `Loading`'de "Fiş okunuyor…" ve dönen bir halka; `Error`'da kırmızı mesaj gösterir.
  2. **`LaunchedEffect(scanState)`**: `Success` gelince fişteki **null olmayan** alanları kutulara yazar (`storeName`, `amountText`, `dateEpochDay`, `selectedCategory`). Mağaza ve tutar sadece kutu hâlâ **boşsa** yazılır: kullanıcı "Fiş okunuyor…" sürerken kendisi yazdıysa ezilmez. `scanApplied` bayrağı bunu **bir kez** yapar.
  3. **Tarih alanı**: salt okunur bir kutu; üstüne görünmez bir `Box` konup dokunma onu yakalar; `DatePickerDialog` takvimi açar. Tarih `LocalDate` yerine **gün numarası** (`toEpochDay`, `Long`) olarak `rememberSaveable`'da tutulur, çünkü `LocalDate` Bundle'a giremez. Takvim UTC milisaniye ister; iki yönde de **UTC** kullanılır, yoksa bazı saat dilimlerinde seçilen gün bir kayardı.
- **Neden böyle:** `scanApplied` olmasa telefon yan çevrilince ekran baştan kurulur, `LaunchedEffect` yine `Success` görür ve **senin düzelttiğin** mağaza adını fişteki eski adla ezerdi. Bayrak `rememberSaveable` olduğu için döndürmeden sağ çıkar (bunu `AddExpenseScreenTest.rotation_keeps_user_edit_after_scan` kanıtlıyor).
- **Kim çağırır:** `MainActivity` (`scanState` ve `onSave` verir).
- **Neyi çağırır:** `ReceiptScanState`, `ScannedReceipt`, `formatFullDate` ve `formatAmountForInput` (Formatters.kt), `strings.xml`.

### 3.12 `MainActivity.kt` — hepsini bağlayan

- **Ne yapar:**
  - İkinci bir ViewModel ister: `ReceiptScanViewModel` (NavHost'un **dışında**, ana sayfa taramayı başlatıyor, form sonucu gösteriyor; ikisi aynı kopyayı görmeli).
  - "+" artık doğrudan forma gitmez: `ModalBottomSheet` içinde 3 satır açar.
  - `galleryLauncher` (`PickVisualMedia`) ve `cameraLauncher` (`TakePicture`): `rememberLauncherForActivityResult` ile kurulur.
  - Ortak `startScanAndOpenForm(uri)`: önce `scan`, sonra forma git.
  - Forma `scanState` verir; geri tuşu için `BackHandler { scanViewModel.reset(); popBackStack() }`; "Kaydet"te `scanViewModel.reset()`.
- **Neden böyle:** `cameraUriString` `rememberSaveable`'da yazı olarak tutulur: kamera açıkken sistem uygulamamızı öldürüp yeniden kurabilir; "fotoğrafı nereye çekmiştik?" bilgisi kaybolmasın. `reset()` çağrıları, eski fişin bilgisi bir sonraki "Elle gir"de forma dolmasın diye. `navController.currentDestination?.route` kontrolleri çift dokunmada formun iki kez açılmasını önler.
- **Kim çağırır:** Android sistemi (Manifest'teki `MainActivity`).
- **Neyi çağırır:** `HomeViewModel`, `ReceiptScanViewModel`, `HomeScreen`, `AddExpenseScreen`, `FileProvider`, `strings.xml`, `file_paths.xml`.

### 3.13 `ui/util/Formatters.kt`, `strings.xml`, ikonlar

- `Formatters.kt`'ye `formatFullDate(date)` eklendi: `2026-12-03` → `"3 Aralık 2026"` (tarih kutusunda gösterilir; 1 yeni birim testi).
- `strings.xml`'e eklenenler: `add_menu_...` (menü), `add_expense_date_label`, `date_picker_...`, `scan_loading` ve dört `scan_error_...`. **Ekranda görünen her yazı orada**, koda gömülü değil.
- `res/drawable/ic_photo_camera.xml` ve `ic_photo_library.xml`: menüdeki iki ikon (vektör çizim).

---

## 4. Hata mesajları

Dört özel hata + "beklenmeyen" bir yedek var. Hepsi formun üstünde **kırmızı** yazı olarak görünür; harcamayı her durumda elle girmeye devam edebilirsin.

| Mesaj | Hangi hata | Ne zaman çıkar |
|---|---|---|
| "Claude API anahtarı henüz eklenmedi. Harcamayı elle girebilirsin." | `NoApiKey` | `local.properties`'te anahtar yok. İnternete hiç çıkılmaz. **Şu an görünen bu.** |
| "Claude API anahtarı geçersiz." | `InvalidKey` | Anthropic isteği reddetti (401 anahtar yanlış, 403 izin yok). Bu, isteğin gerçekten Anthropic'e ulaştığını da kanıtlar |
| "İnternet bağlantısı yok. Tekrar dene ya da elle gir." | `Network` | İstek gidemedi: internet yok / bağlantı koptu (`AnthropicIoException`) |
| "Fiş okunamadı. Bilgileri elle girebilirsin." | `Unreadable` | Claude cevap vermeyi reddetti, cevap JSON değildi, sunucu başka bir hata verdi ya da fotoğraf açılamadı |

"Beklenmeyen hata" (örneğin fotoğraf dosyası bozuk): `scanErrorMessage`'ın `ReceiptScanException` olmayan hatalar için olan en dış `else` kolu, yine "Fiş okunamadı" mesajını verir.

---

## 5. Testler

### Birim testleri (bilgisayarda, hızlı) — toplam 42, hepsi geçiyor

| Sınıf | Test | Neyi kanıtlıyor |
|---|---|---|
| `ReceiptParserTest` | 10 | Tam fiş doğru çevriliyor; bozuk tarih/tutar `null` oluyor; bilinmeyen kategori `OTHER`; Türkçe yazılmış tutar ("1.250,00" ve "₺45,90") okunuyor, "0" `null` oluyor; çok eski ("0026-12-03") ya da bir yıl sonraki tarih `null` oluyor, bugün ve yarın kabul ediliyor; mağaza adının boşlukları atılıyor; JSON olmayan cevap çökmüyor, `null` dönüyor |
| `ImageLoaderTest` | 3 | `calculateInSampleSize`: küçük fotoğraf küçülmüyor (1), 12 MP → 2, çok büyük → 4 |
| `ClaudeReceiptScannerTest` | 2 | Anahtar boşsa ya da sadece boşluksa internete çıkmadan `NoApiKey` fırlıyor |
| `ScanErrorMessageTest` | 5 | 4 hata türü ve beklenmeyen hata doğru mesaj numarasına çevriliyor |
| `FormattersTest` | 18 | (eskiden 17) `formatFullDate` eklendi |
| `ConvertersTest`, `ExampleUnitTest` | 3 + 1 | Eskiden vardı |

Gerçek Claude isteği testte **denenmez**: anahtar ve internet ister.

### Cihaz testleri (emülatörde) — toplam 13, hepsi geçiyor

| Sınıf | Test | Neyi kanıtlıyor |
|---|---|---|
| `AddExpenseScreenTest` | 5 | `Success` kutuları dolduruyor · `Loading` "Fiş okunuyor…" gösteriyor · `Error` mesaj gösteriyor · telefon döndürülünce senin düzelttiğin mağaza adı fişle ezilmiyor · okunurken yazdığın mağaza adı ezilmiyor, boş tutar doluyor |
| `ExpenseDaoTest` | 5 | Room (eskiden) |
| `HomeScreenTest` | 2 | Ana sayfa boş durum yazısı (eskiden) |
| `ExampleInstrumentedTest` | 1 | Hazır örnek |

Ayrıca el ile denendi: geçersiz bir anahtarla (`-PANTHROPIC_API_KEY=...` komut satırından, **hiçbir dosyaya yazılmadan**) galeriden fotoğraf seçilince "Claude API anahtarı geçersiz." çıktı. Yani istek **Anthropic'e ulaşıyor ve reddediliyor**. Anahtarsız derlemede de "anahtar henüz eklenmedi" mesajı geri geldi.

---

## 6. Anahtarı ekleme

Projenin sonunda birlikte yapacağız. Adımlar:

1. **console.anthropic.com** adresine git, hesabınla gir (kullanım ücretlidir; fiş başına küçük bir tutar).
2. **API Keys** bölümünden **Create Key** de, bir ad ver, anahtarı kopyala. Anahtar bir daha gösterilmez.
3. Projenin kök klasöründeki **`local.properties`** dosyasını aç (Android Studio'da *Project* görünümünde en altta). Yeni bir satır ekle:
   ```
   ANTHROPIC_API_KEY=...
   ```
   (`...` yerine kendi anahtarın gelir; tırnak ya da boşluk koyma.) Bu dosya `.gitignore`'da, git'e gitmez.
4. **Sync Now** yap (Gradle senkronizasyonu), sonra uygulamayı yeniden çalıştır (Run). `BuildConfig` derleme sırasında üretildiği için anahtarı ancak yeniden derleyince görür.
5. Uygulamada "+" → "Galeriden seç" → **gerçek bir fiş fotoğrafı** seç. Birkaç saniye "Fiş okunuyor…" yazar, sonra form dolar.
6. Doğru okunmayan bir şey olursa not al: talimat metnini (`buildInstruction`) birlikte iyileştiririz.

### İlk gerçek denemede bir şey ters giderse

Her fotoğrafta (net olsa bile) "Fiş okunamadı" çıkıyorsa ilk şüpheli cevap **JSON şeması**dır (`buildOutputFormat` içindeki `type: ["string","null"]` yazımı). Sunucu şemayı kabul etmezse istek 400 ile döner ve bu, bozuk fotoğraftan ayırt edilemez. Bunu gerçek anahtarla birlikte bakıp çözeceğiz.

---

## 7. Güvenlik uyarısı

**APK'nın içindeki anahtar herkes tarafından okunabilir.** `BuildConfig` değeri derlenmiş uygulamanın içine yazılır; uygulamayı indiren biri APK'yı açıp anahtarı çıkarabilir ve senin hesabından kullanabilir (faturayı sen ödersin).

- Geliştirme sırasında, sadece kendi telefonunda/emülatörde denerken sorun yok.
- **Uygulamayı yayınlamadan (Play Store, başkasına APK verme) önce** anahtar bir **backend'in (sunucunun)** arkasına taşınmalı: uygulama fotoğrafı kendi sunucuna gönderir, sunucu anahtarla Claude'u çağırır, sonucu uygulamaya döner. Anahtar sunucuda kalır, telefona hiç inmez.
- Anahtarı **asla** koda, `strings.xml`'e, git'e, ekran görüntüsüne ya da sohbete yazma.

---

## 8. Sözlük

| Terim | Ne demek? |
|---|---|
| **JSON** | Veriyi metin olarak yazma biçimi: `{"ad": "Migros", "tutar": "245.90"}`. Süslü parantez bir paket, `"anahtar": değer` çiftleri alanlar. Claude'un cevabı bu biçimde gelir; iki program arasında veri taşımak için en yaygın dildir |
| **Jackson** | JSON okuyan/yazan Java/Kotlin kütüphanesi. `ReceiptParser` onunla JSON metnini alanlara ayırır. Anthropic kütüphanesiyle birlikte gelir |
| **SDK** | "Software Development Kit": birinin hazır yazdığı, bir hizmeti kolayca kullanmamızı sağlayan kütüphane. Anthropic SDK'sı internet isteğinin ayrıntılarını (adres, başlıklar, JSON) bizim yerimize halleder |
| **OkHttp** | Android/Java'da internet bağlantısı kuran kütüphane. Anthropic SDK'sı isteği onunla gönderir |
| **API key (API anahtarı)** | Anthropic'in "bu istek kimin hesabından" diye baktığı gizli şifre. Anahtarı olan, senin parananla Claude kullanabilir |
| **BuildConfig** | Derleme sırasında Gradle'ın otomatik yazdığı bir sınıf. Anahtar gibi derleme anı değerleri `BuildConfig.ANTHROPIC_API_KEY` diye koddan okunur |
| **local.properties** | Projenin kökündeki, sadece senin bilgisayarına ait ayar dosyası (`ad=değer` satırları). `.gitignore`'da olduğu için git'e gitmez; gizli değerlerin evi |
| **interface (arayüz/sözleşme)** | "Bu sınıf şunları yapabilmeli" diyen ama nasıl yapıldığını söylemeyen tanım. `ReceiptScanner` böyle; `ClaudeReceiptScanner` onu gerçekten yapan sınıf |
| **suspend** | "Bu fonksiyon zaman alabilir, beklerken diğer işleri engellemem" işareti. Sadece coroutine içinden ya da başka bir `suspend` fonksiyondan çağrılabilir |
| **coroutine** | Kotlin'in hafif arka plan işi. `viewModelScope.launch { }` ile başlatılır; beklerken ekranı dondurmaz |
| **Dispatchers.IO** | "Bu işi bekleme/dosya/internet işleri için ayrılmış iş parçacığı havuzunda çalıştır" demek. Ana iş parçacığı ekranı çizer; onu bekleten bir iş uygulamayı dondurur |
| **sealed class / sealed interface** | Alt türleri sadece aynı dosyada yazılabilen kapalı bir liste. Kotlin bütün türleri bildiği için `else` kolu olmayan bir `when` içinde birini unutursak derleyici hata verir (`scanErrorMessage`'ın `ReceiptScanException` üzerindeki iç `when`'i) |
| **exception / try-catch** | Exception: "bir şey ters gitti" diye fırlatılan (`throw`) nesne. `try { ... } catch (e: Tür) { ... }`: dene, o türde hata çıkarsa çökmeden yakala ve ne yapacağına karar ver |
| **base64** | Bayt dizisini (fotoğraf gibi) sadece harf/rakamdan oluşan metne çevirme yöntemi. Böylece fotoğraf bir JSON isteğinin içinde gidebilir |
| **structured output / JSON schema** | Claude'dan "cevabını şu şekle uygun JSON olarak ver" demek. Şema (schema) şeklin tarifidir: hangi alanlar var, tipleri ne. Cevap bu şekle uymaya zorlandığı için ayrıştırması kolay olur |
| **effort** | Claude'un bir işe ne kadar "düşünme emeği" harcayacağı ayarı (LOW/MEDIUM/HIGH). Fiş için LOW: hızlı ve ucuz |
| **StateFlow** | İçinde hep bir değer tutan ve değişince dinleyenlere haber veren akış. `ReceiptScanViewModel.state` böyle; ekran onu dinler |
| **ViewModel** | Ekranın verisini ve işini tutan, ekran döndürülünce **silinmeyen** sınıf |
| **LaunchedEffect** | Compose'da "bu değer değişince bir kez şu kodu çalıştır" bloğu. Çizimin kendisi yan etki yapmasın diye (kutuları doldurmak gibi işler) burada yapılır |
| **rememberSaveable** | Compose'da bir değeri hem hatırlayan hem ekran döndürülünce/Activity yeniden kurulunca geri getiren araç. Sadece basit türleri (yazı, sayı, bool) saklar |
| **FileProvider** | Uygulamamızın bir dosyasını başka bir uygulamaya (kameraya) **geçici ve kontrollü** açan Android kapısı. Doğrudan dosya yolu yerine `content://` adresi verir |
| **content:// Uri** | Bir dosyanın ya da içeriğin "adresi" (Uri). `content://` ile başlayanlar doğrudan dosya yolu değil, Android'in bir sağlayıcı (provider) üzerinden verdiği güvenli adrestir |
| **ActivityResult launcher** | "Başka bir ekranı/uygulamayı aç, işi bitince sonucu bana geri ver" mekanizması. `rememberLauncherForActivityResult` ile kurulur |
| **PickVisualMedia** | Sistemin hazır fotoğraf seçicisi. İzin istemez; sadece kullanıcının seçtiği fotoğrafın adresini verir |
| **TakePicture** | Sistemin kamera uygulamasını açıp fotoğrafı bizim verdiğimiz adrese yazdıran hazır sözleşme. Biz kamerayı değil sistem çeker, bu yüzden `CAMERA` izni gerekmez |
| **inSampleSize** | `BitmapFactory`'ye "fotoğrafı N kat küçülterek aç" demenin yolu. N, 2'nin kuvveti olur (1, 2, 4, 8...). Belleği korur |
| **ModalBottomSheet** | Ekranın altından kayarak açılan, dışına dokununca kapanan menü ("+" menüsü) |
| **DatePicker** | Takvimden gün seçtiren hazır Material bileşeni |
| **UTC** | Dünya ortak saati (saat dilimi farkı yok). Takvim tarihi "UTC gece yarısı milisaniyesi" olarak ister/verir; iki yönde de UTC kullanınca seçtiğin gün saat dilimi yüzünden bir kaymaz |
| **Uri** | Bir kaynağın (fotoğraf, dosya) adresi |
| **ByteArray** | Baytların (0-255 arası sayılar) dizisi. Bir JPEG dosyasının ham hali |

---

*Bu rehber, kodla birlikte güncel tutulmalı: bir dosya değişirse ilgili bölümü de değiştir.*
