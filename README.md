# SmartExpense

Fişten harcama okuyan, abonelik / borç / gelir takibi yapan ve harcamalar hakkındaki soruları cevaplayan bir Android uygulaması.

**Kotlin · Jetpack Compose · Material 3 · MVVM · Room · DataStore · WorkManager · Claude API** · `minSdk 26` · `targetSdk 37` · Türkçe / English

> Aynı zamanda bir öğrenme projesi: kod dosyalarının başında "ne yapar, kimi kullanır, kim kullanır" açıklamaları bulunur.

<p>
  <img src="design/screenshots/navbar-yeni.png" width="200" alt="Ana sayfa">
  <img src="design/screenshots/donut-toplam.png" width="200" alt="Analiz">
  <img src="design/screenshots/borc-liste.png" width="200" alt="Borçlarım">
  <img src="design/screenshots/ayarlar.png" width="200" alt="Ayarlar">
</p>

<sub>Ekran görüntüleri geliştirme sırasında alındı; güncel sürümde ikonlar ve bazı ayrıntılar farklı olabilir.</sub>

## İçindekiler

- [Özellikler](#özellikler)
- [Tasarım ilkeleri](#tasarım-ilkeleri)
- [Mimari](#mimari)
- [Veri modeli](#veri-modeli)
- [Yapay zekâ entegrasyonu](#yapay-zekâ-entegrasyonu)
- [Zamana bağlı işler](#zamana-bağlı-işler)
- [Kurulum](#kurulum)
- [Testler](#testler)
- [Güvenlik ve gizlilik](#güvenlik-ve-gizlilik)
- [Bilinen sınırlar ve yol haritası](#bilinen-sınırlar-ve-yol-haritası)

## Özellikler

| Alan | Neler yapıyor |
|---|---|
| Fiş tarama | Kamera ya da galeriden mağaza, tutar, tarih ve kategori okur. Emin olmadığı alanları işaretler. İnternet yoksa "Sonra oku" |
| Harcamalar | Güne göre gruplu liste, kategori filtresi, Türkçe karaktere duyarsız arama, geri alınabilir silme |
| Analiz | Aylık dağılım (halka grafik), geçen aya göre kategori bazında değişim |
| Asistan | "Bu ay markete ne kadar harcadım?" gibi sorular; "Dün Migros'a 250 TL ekle" ile onaylı kayıt |
| Ödemeler | Abonelik, taksitli alışveriş, kredi, kart ekstresi; günü gelince otomatik harcama kaydı ve bildirim |
| Gelirler | Tek seferlik ve düzenli gelir, "maaşın yattı mı?" onayı, ay sonu tahmini |
| Bütçe | Aylık bütçe ve kullanım çubuğu |
| Diğer | CSV dışa aktarma, tutarları gizleme, açık / koyu tema, vurgu rengi, uygulama içi dil seçimi |

## Tasarım ilkeleri

| Karar | Gerekçe | Bedeli |
|---|---|---|
| Para `Long` kuruş olarak tutulur | Kayan nokta yuvarlama hatası olmaz | Giriş ve gösterimde dönüşüm gerekir |
| Model **anlar**, uygulama **hesaplar** | Toplamlar deterministik ve test edilebilir; harcama listesi soru için dışarı gönderilmez | Yalnızca tanımlı sorgu türleri cevaplanır |
| Model çıktısı JSON şemasına bağlı ve ayrıca doğrulanır | Bozuk alan `null` olur, uygulama çökmez | Şema ve parser birlikte güncellenmeli |
| Yapay zekâ ile yazma işlemi kullanıcı onayından geçer | Yanlış okuma sessizce kayda dönüşmez | Fazladan bir dokunuş |
| Elle yazılmış DI (`AppContainer`) | Tek modüllü projede Hilt'e gerek yok, bağımlılık zinciri okunabilir | Proje büyürse bakım yükü artar |
| Hesaplar UI'dan ayrı saf fonksiyonlar | Emülatörsüz birim testi | Daha fazla dosya |

## Mimari

Tek modül (`:app`), tek `Activity`, MVVM ve tek yönlü veri akışı.

```mermaid
flowchart TD
    Screen["Screen (Compose)<br/>sadece çizer"] -- olay --> Route["Route"]
    Route -- durum --> Screen
    Route --> VM["ViewModel<br/>StateFlow"]
    VM --> Logic["Saf mantık<br/>özet, borç, gelir, sorgu"]
    VM --> Repo["Repository'ler"]
    Repo --> Room[("Room<br/>smart_expense.db")]
    Repo --> DS[("DataStore<br/>ayarlar")]
    VM --> AI["ReceiptScanner / QuestionParser<br/>(arayüz)"]
    AI --> Claude(["Claude API"])
    Worker["WorkManager<br/>günlük iş"] --> Repo
```

- **Route / Screen ayrımı:** `Route` ViewModel'i bağlar, `Screen` yalnızca parametre alır. Bu sayede ekranlar sahte veriyle test edilebilir.
- **Reaktif akış:** Room `Flow` döndürür; tablo değişince ilgili ekranlar kendiliğinden güncellenir.
- **Arayüz arkasında dış servis:** Testlerde Claude yerine sahte uygulama verilebilir.
- **Bağımlılık kurulumu:** `SmartExpenseApplication → AppContainer`, nesneler `by lazy` ile bir kez oluşur.

### Klasör yapısı

```
app/src/main/java/com/eren/smartexpense/
├── MainActivity.kt          navigasyon iskeleti (NavHost, alt çubuk)
├── MainViewModel.kt         uygulama düzeyi işlemler
├── AppContainer.kt          bağımlılıklar
├── data/
│   ├── model/               Room entity'leri ve enum'lar
│   ├── local/               DAO'lar, veritabanı, migration'lar
│   ├── receipt/             görüntü küçültme, fiş okuma, parser
│   ├── ask/                 soru → sorgu → cevap
│   ├── subscriptions/       ödeme günü ve borç hesapları
│   ├── income/              gelir ve ay sonu hesapları
│   ├── settings/            DataStore
│   └── export/              CSV
├── notifications/           hatırlatma işi ve bildirimler
└── ui/                      her ekran kendi klasöründe
```

Ayrıntılar: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), [docs/ROOM-GUIDE.md](docs/ROOM-GUIDE.md), [docs/RECEIPT-GUIDE.md](docs/RECEIPT-GUIDE.md). Bu belgeler son eklenen özelliklerin gerisinde kalmış olabilir; doğru kaynak koddur.

## Veri modeli

Veritabanı sürümü **7**.

| Tablo | İçerik | Önemli alanlar |
|---|---|---|
| `expenses` | Harcamalar | `amountInKurus`, `date`, `category`, `fromReceipt`, `subscriptionId` |
| `subscriptions` | Abonelik ve borçlar | `kind`, `dayOfMonth`, `lastChargedMonth`, `remainingInstallments` |
| `incomes` | Gerçekleşen gelirler | `amountInKurus`, `date`, `recurringId`, `isExtra` |
| `recurring_incomes` | Düzenli gelir şablonları | `dayOfMonth`, `lastAddedMonth`, `snoozedUntil` |

| Sürüm | Değişiklik |
|---|---|
| 1 → 2 | `expenses.fromReceipt` |
| 2 → 3 | `subscriptions` tablosu, `expenses.subscriptionId` |
| 3 → 4 | Kalan taksit sayısı |
| 4 → 5 | Ödeme türü, toplam taksit ve toplam fiyat |
| 5 → 6 | Gelir tabloları |
| 6 → 7 | Gelir erteleme, ek ödeme işareti |

Şema değiştirirken:
- Sürümü artır, `Migration` yaz, `addMigrations(...)` listesine ekle ve `MigrationTest`'i güncelle.
- Enum sabitleri adlarıyla saklanır; yeniden adlandırmak eski kayıtları bozar.

## Yapay zekâ entegrasyonu

Resmi `anthropic-java` SDK'sı kullanılır.

| İş | Model | Giden veri | Dönen |
|---|---|---|---|
| Fiş okuma | `claude-opus-5-5` | JPEG (uzun kenar en çok 1568 px, kalite 85) ve talimat | Alanlar, belirsiz alan listesi, okunamama nedeni |
| Soru / komut | `claude-haiku-5-5` | Soru metni, bugünün tarihi, talimat | `SpendingQuery` |

```mermaid
sequenceDiagram
    participant K as Kullanıcı
    participant A as Uygulama
    participant C as Claude
    participant DB as Room
    K->>A: "Bu ay markete ne kadar harcadım?"
    A->>C: soru + bugünün tarihi
    C-->>A: {type: TOTAL, category: GROCERY, from, to}
    A->>DB: harcamaları oku
    A->>A: answerQuery (kuruş hesabı)
    A-->>K: cevap
```

Desteklenen türler: toplam, dönem karşılaştırma, en çok harcanan kategori, en pahalı harcama, harcama ekleme. Kapsam dışı sorular `UNSUPPORTED` döner.

Hatalar dört türe indirgenir: `NoApiKey`, `InvalidKey`, `Network`, `Unreadable`. İstek zaman aşımı 60 saniyedir.

## Zamana bağlı işler

- **Otomatik ödeme:** Uygulama açılışında ve günlük WorkManager işinde `chargeDue` çalışır. Harcama ekleme ve abonelik güncelleme aynı transaction içindedir; `lastChargedMonth` aynı ayın tekrar işlenmesini önler.
- **Kısa aylar:** 31'i seçilen ödeme, ayın son gününe çekilir.
- **Kart ekstresi:** Yalnızca hatırlatılır, harcama olarak eklenmez (çift sayımı önlemek için).
- **Düzenli gelir:** Sessizce eklenmez, kullanıcıya sorulur.
- **Hatırlatma:** Varsayılan saat 10:00. WorkManager kesin zaman garantisi vermez.

## Kurulum

**Gereksinimler:** Android SDK 37 ve güncel bir Android Studio (AGP 9.4.1). Gradle 9.6.0 wrapper ile gelir.

```bash
git clone https://github.com/erennordu/SmartExpense.git
cd SmartExpense
```

API anahtarını kök dizindeki `local.properties` dosyasına ekleyin (git'e gitmez):

```properties
ANTHROPIC_API_KEY=sk-ant-...
```

```bash
./gradlew assembleDebug    # derle
./gradlew installDebug     # bağlı cihaza kur
```

Anahtar olmadan da uygulama çalışır; yalnızca fiş okuma ve Asistan devre dışı kalır.

## Testler

```bash
./gradlew test                   # birim testleri (JVM)
./gradlew connectedAndroidTest   # cihaz / emülatör testleri
```

| Küme | Test dosyası | `@Test` sayısı | Kapsam |
|---|---|---|---|
| `src/test` | 41 | 365 | Parser'lar, para ve tarih hesapları, ViewModel'ler |
| `src/androidTest` | 29 | 202 | Compose ekranları, DAO'lar, migration, worker |

## Güvenlik ve gizlilik

> **Uyarı:** API anahtarı derleme sırasında `BuildConfig` içine yazılır ve APK'dan çıkarılabilir. Anahtarlı bir APK'yı **dağıtmayın**. Yayından önce istekler bir backend üzerinden geçmeli.

- Veriler cihazda tutulur. Android yedeklemesi açıksa veritabanı da yedeğe dahildir.
- Fiş fotoğrafı ve asistana yazılan metin Anthropic'e gönderilir.
- Kamera izni istenmez; sistemin kamera uygulaması `FileProvider` ile kullanılır.
- Politikalar: [`legal/`](legal/)

## Bilinen sınırlar ve yol haritası

- [ ] API anahtarını backend arkasına taşımak (kimlik doğrulama ve istek sınırı ile)
- [ ] `chargeDue`'da "vadesi geldi mi" kontrolü transaction dışında; açılış ve worker aynı anda çalışırsa çift kayıt riski var
- [ ] `chargeDue` yalnızca içinde bulunulan ayı işler; iş hiç çalışmadan geçen aylar eklenmez
- [ ] Room `exportSchema = false`; şema geçmişini sürüm kontrolüne almak
- [ ] CI (build + test) kurmak
- [ ] Lisans ekranı tüm kütüphaneleri Apache 2.0 gösteriyor; `anthropic-java` MIT lisanslı

## Geliştirme kuralları

- Kod adları İngilizce; kullanıcı metinleri `res/values*/strings*.xml` içinde.
- Sürümler yalnızca `gradle/libs.versions.toml` içinde.
- Anahtar ve sırlar git'e eklenmez.

## Geliştirici

**Eren Ordu** · [@erennordu](https://github.com/erennordu)
