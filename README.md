<p align="center">
  <img src="docs/logo/logo-ikon-512.png" width="96" alt="SmartExpense logosu">
</p>

<h1 align="center">SmartExpense</h1>

<p align="center">
  <b>Yapay zekâ destekli kişisel harcama asistanı</b><br>
  Fişin fotoğrafını çek, gerisini SmartExpense halletsin: mağazayı, tutarı ve tarihi okur, harcamayı kategorisine koyar,<br>
  ay sonunda cebinde ne kalacağını gösterir ve harcamalarınla ilgili sorularını doğal dilde cevaplar.
</p>

<p align="center">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white">
  <img alt="Material 3" src="https://img.shields.io/badge/Material%203-757575?logo=materialdesign&logoColor=white">
  <img alt="Claude API" src="https://img.shields.io/badge/Claude%20API-D97757?logo=anthropic&logoColor=white">
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white">
  <img alt="Lisans: MIT" src="https://img.shields.io/badge/Lisans-MIT-blue">
</p>

<p align="center">
  <img src="docs/screenshots/home.png" width="200" alt="Ana sayfa">
  <img src="docs/screenshots/analysis.png" width="200" alt="Analiz">
  <img src="docs/screenshots/income-expense.png" width="200" alt="Gelir – Gider">
  <img src="docs/screenshots/assistant.png" width="200" alt="Asistan">
</p>

---

## İçindekiler

- [Neden SmartExpense?](#neden-smartexpense)
- [Uygulamada neler var?](#uygulamada-neler-var)
- [Yapay zekâ nasıl çalışıyor?](#yapay-zekâ-nasıl-çalışıyor)
- [Kullanılan teknolojiler](#kullanılan-teknolojiler)
- [Mimari](#mimari)
- [Kurulum](#kurulum)
- [Testler](#testler)
- [Güvenlik ve gizlilik](#güvenlik-ve-gizlilik)
- [Yol haritası](#yol-haritası)
- [Lisans](#lisans)

---

## Neden SmartExpense?

Harcama takip uygulamalarını çoğu insan birkaç gün sonra bırakır, çünkü her harcamayı elle yazmak yorucudur.
SmartExpense bu zahmeti azaltır:

- **Yazmak yerine fotoğraf çek.** Fişteki mağaza, tutar, tarih ve kategori otomatik doldurulur; sen sadece kontrol edip kaydedersin.
- **Grafiğe bakmak yerine sor.** "Bu ay markete ne kadar harcadım?" yaz, cevabı saniyeler içinde gelsin.
- **Ay sonunu önceden gör.** Gelirini ve düzenli ödemelerini bilir, ay sonunda cebinde ne kalacağını tahmin eder.

Bu proje aynı zamanda bir **öğrenme projesi**: Kotlin ve Android'i sıfırdan öğrenirken gerçek, uçtan uca çalışan bir uygulama
yazmak için geliştirildi. Kod dosyalarının başında "bu dosya ne yapar, kimi kullanır, kim tarafından kullanılır" açıklamaları bulunur.

---

## Uygulamada neler var?

### 🏠 Ana sayfa: Tek bakışta durum

<img src="docs/screenshots/home.png" width="230" align="right" alt="Ana sayfa">

Uygulamayı açtığında ayın özetini dört kartta görürsün:

- **Gelir – Gider:** Bu ay ne kadar geldi, ne kadar gitti ve kalan para. Ay sonu tahminini de gösterir.
- **Bütçe:** Aylık bütçenin yüzde kaçını kullandığını gösteren bir çubuk. Bütçeyi aşarsan ya da bir kategori sınırına yaklaşırsan kart uyarır.
- **Borçlarım:** Taksitler, krediler ve kart ekstreleri. Yaklaşan ödeme de burada görünür.
- **Abonelikler:** Netflix, Spotify, spor salonu gibi her ay tekrar eden ödemeler.

Kartlar satır satır açılıp kapanır; ayrıntıyı istemiyorsan sadece başlıkları görürsün.
Altında **son harcamalar** listelenir. Sağ üstteki göz simgesiyle tüm tutarları gizleyebilirsin. Bu, kalabalık bir yerde telefonu açtığında işe yarar.

Maaş günün geldiğinde ana sayfa **"Maaşın yattı mı?"** diye sorar: "Evet", "Farklı tutar" ya da "Henüz değil" diyerek gelirini tek dokunuşla onaylarsın.
Kira ya da fatura günü geldiğinde de aynı şekilde **"Ödendi mi?"** diye sorabilir.

<br clear="right">

### 📷 Harcama ekleme: Fiş tara ya da elle gir

<img src="docs/screenshots/add-sheet.png" width="230" align="right" alt="Harcama ekleme menüsü">

Alt çubuğun ortasındaki büyük düğmeye dokun. Üç seçenek çıkar:

1. **Fotoğraf çek:** Fişin fotoğrafını çekersin. Yapay zekâ mağaza adını, toplam tutarı, tarihi ve kategoriyi okur, formu doldurur.
   Emin olmadığı alanları işaretler, böylece neyi kontrol etmen gerektiğini bilirsin.
2. **Galeriden seç:** Daha önce çektiğin bir fiş fotoğrafını kullanırsın.
3. **Elle gir:** Tutar, mağaza, tarih ve kategoriyi kendin yazarsın. En son kullandığın kategoriler en başta durur.

Yapay zekânın okuduğu hiçbir şey sen onaylamadan kaydedilmez. İnternet yoksa fişi "sonra oku" diye kenara ayırabilirsin.

<br clear="right">

### 🧾 Harcamalar: Her şey tek listede

<img src="docs/screenshots/expenses.png" width="230" align="right" alt="Harcamalar">

- Harcamalar **güne göre gruplanır**: "Bugün · 12 Aralık", "8 Aralık"…
- Üstteki çiplerle **kategoriye göre süz**: Market, Yeme-İçme, Ulaşım, Faturalar ve diğerleri.
- **Ara:** "migros" yazsan da "MİGROS" yazsan da bulur (Türkçe karakterlere duyarsız arama).
- Bir harcamaya dokunup **düzenle**, menüden **sil**. Yanlışlıkla sildiysen "Geri al" ile geri getir.
- Üstteki **Abonelikler** sekmesinde düzenli ödemelerini yönetirsin. Ödeme günü gelince harcama kendiliğinden eklenir;
  istersen uygulama eklemeden önce sana sorar.

<br clear="right">

### 📊 Analiz: Para nereye gidiyor?

<img src="docs/screenshots/analysis.png" width="230" align="right" alt="Analiz">

- **Halka grafik**, bu ayki harcamalarını kategorilere böler. Her dilimin yüzdesi ve tutarı altında yazar.
- Üstteki oklarla **önceki aylara** gidebilirsin.
- **"En çok değişen kategoriler"** bölümü her kategoriyi geçen ayla karşılaştırır: hangi kategoride daha fazla, hangisinde daha az harcadığını
  kırmızı ve yeşil oklarla gösterir.

<br clear="right">

### 💰 Gelir – Gider: Gelen ve giden aynı sayfada

<p>
  <img src="docs/screenshots/income.png" width="230" alt="Gelir tarafı">
  <img src="docs/screenshots/income-expense.png" width="230" alt="Gider tarafı">
</p>

Üstteki **Gelir | Gider** seçimiyle iki tarafı değiştirirsin:

- **Gelir:** Maaş, burs, kira geliri gibi **düzenli gelirlerini** bir kez tanımlarsın; her ay günü gelince uygulama sorar.
  Prim, ikramiye gibi **tek seferlik gelirleri** de ekleyebilirsin.
- **Gider:** Bu ayın toplam gideri, gelirine oranı ve kalan para. Altında **kategorilere göre dağılım** çubukları ve
  bu ayın tüm giderleri yer alır. Bir gidere dokunursan düzenleme formu açılır.

### 🎯 Bütçe: Kategori kategori sınır koy

<img src="docs/screenshots/budget.png" width="230" align="right" alt="Bütçe">

- Aylık toplam bütçenin yanında **her kategoriye ayrı sınır** koyarsın: "Markete ayda en fazla ₺3.000".
- Sınır koyarken geçen ay o kategoriye ne kadar harcadığını görür, önerilen tutarlardan birini seçebilirsin.
- Sınırın **%80'ine** gelince ve sınırı aşınca uygulama uyarır.

<br clear="right">

### ✅ Bu ayın ödemeleri: Ne ödendi, ne kaldı?

<img src="docs/screenshots/payments.png" width="230" align="right" alt="Bu ayın ödemeleri">

- Kira, fatura, abonelik ve borçların **Bekleyenler**, **Yaklaşanlar** ve **Ödenenler** diye ayrılır; bu ay daha ne kadar ödeyeceğin en üstte yazar.
- Bir ödemede **"Bana sor"** açıksa harcama kendiliğinden eklenmez. "Ödedim", "Henüz değil" ya da "Bu ay ödeme yok" dersin.
- Elektrik, su gibi **tutarı her ay değişen** ödemelerde, öderken o ayın tutarını yazarsın.

<br clear="right">

### 🔔 Bildirimler: Uygulamayı açmadan haberin olsun

<img src="docs/screenshots/notifications.png" width="330" alt="Maaş, kira ve bütçe bildirimleri">

Maaş ve ödeme sorularını bildirimdeki düğmelerle, uygulamayı açmadan cevaplarsın.

| Bildirim | Ne zaman gelir? |
|---|---|
| Ödeme hatırlatması | Ödeme gününden önce; kaç gün önce ve saat kaçta olacağını sen seçersin |
| "Ödendi mi?" sorusu | "Bana sor" açık olan ödemelerin gününde |
| Geciken ödeme | "Ödedim" diyene kadar ilk hafta her gün, sonra haftada bir |
| Maaş günü | "Maaşın yattı mı?" sorusu |
| Bütçe uyarısı | Bir sınırın %80'ine gelince ve sınır aşılınca, birer kez |
| Ay sonu özeti | Ayda bir, bir önceki aya göre az mı çok mu harcadığın (başlangıçta kapalıdır) |

Her biri ayarlardan ayrı ayrı açılıp kapatılır. Tutarları gizlediysen bildirimlerde de tutar yazmaz.

### ✨ Asistan: Harcamalarına soru sor

<img src="docs/screenshots/assistant.png" width="230" align="right" alt="Asistan">

Harcamaların hakkında Türkçe ya da İngilizce, günlük dilde soru sorarsın:

- "Bu ay markete ne kadar harcadım?"
- "Geçen ay en çok hangi kategoriye harcadım?"
- "Bu ay geçen aya göre ne kadar fazla harcadım?"
- "En pahalı harcamam neydi?"

Asistan **harcama da ekleyebilir**: "Dün Migros'a 250 TL ekle" yazarsan bir öneri kartı çıkar. Sen "Kaydet" demeden hiçbir şey eklenmez.

<br clear="right">

### ⚙️ Diğer özellikler

| Özellik | Açıklama |
|---|---|
| Karanlık / açık tema | Sistem ayarını takip eder ya da elle seçilir; vurgu rengini değiştirebilirsin |
| Türkçe / English | Uygulama içinden dil değiştirme, telefonun dilinden bağımsız |
| Tutarları gizle | Ekrandaki tüm para tutarlarını tek dokunuşla maskeler |
| CSV dışa aktarma | Tüm harcamalarını Excel'de açılabilen bir dosyaya aktarır |
| Tanıtım ekranı | İlk açılışta uygulamayı dört sayfada tanıtır |
| Hareketli açılış logosu | Açılışta logodaki grafik çizilir (Android 12 ve sonrası) |

---

## Yapay zekâ nasıl çalışıyor?

Uygulama, Anthropic'in **Claude** modellerini resmi [`anthropic-java`](https://github.com/anthropics/anthropic-sdk-java) SDK'sı ile kullanır.

| İş | Model | Ne gönderilir? | Ne döner? |
|---|---|---|---|
| Fiş okuma | Claude Opus | Küçültülmüş fiş fotoğrafı (uzun kenar en fazla 1568 px) | Mağaza, tutar, tarih, kategori ve emin olunmayan alanlar |
| Soru / komut | Claude Haiku | Sadece soru metni ve bugünün tarihi | Yapılandırılmış bir sorgu (ör. "Market, bu ay, toplam") |

**Önemli tasarım kararı: model anlar, uygulama hesaplar.**
Asistana soru sorduğunda harcama listen yapay zekâya **gönderilmez**. Claude yalnızca sorunun ne istediğini anlar ve bunu yapılandırılmış bir sorguya
çevirir. Toplamı ise uygulama, telefondaki veritabanından kendisi hesaplar. Böylece:

- Harcama verilerin telefonda kalır.
- Rakamlar her zaman doğru ve tutarlıdır (yapay zekâ "tahmini" bir sayı uydurmaz).
- Hesaplar birim testleriyle doğrulanabilir.

```mermaid
sequenceDiagram
    participant K as Kullanıcı
    participant A as Uygulama
    participant C as Claude
    participant DB as Veritabanı (telefonda)
    K->>A: "Bu ay markete ne kadar harcadım?"
    A->>C: soru + bugünün tarihi
    C-->>A: {tür: TOPLAM, kategori: MARKET, tarih aralığı}
    A->>DB: bu aralıktaki market harcamalarını oku
    A->>A: toplamı hesapla (kuruş hassasiyetinde)
    A-->>K: "Bu ay markete ₺541,00 harcadın."
```

Modelin cevabı bir JSON şemasına bağlıdır ve uygulama tarafında ayrıca doğrulanır. Bozuk ya da eksik bir alan uygulamayı çökertmez, sadece boş kalır.

---

## Kullanılan teknolojiler

| Alan | Teknoloji |
|---|---|
| Dil | Kotlin |
| Arayüz | Jetpack Compose, Material 3 |
| Mimari | MVVM, tek yönlü veri akışı, Repository deseni |
| Asenkron işler | Kotlin Coroutines, Flow / StateFlow |
| Veritabanı | Room (8 sürüm, migration testleriyle) |
| Ayarlar | DataStore |
| Arka plan işleri | WorkManager (otomatik ödeme kaydı; ödeme, maaş, bütçe ve ay sonu bildirimleri) |
| Yapay zekâ | Claude API (`anthropic-java` SDK) |
| Test | JUnit, Compose UI Test, Room migration testleri |
| Bağımlılık yönetimi | Gradle Version Catalog (`libs.versions.toml`) |

---

## Mimari

Tek modül (`:app`), tek `Activity` ve MVVM. Veri her zaman tek yönde akar: ekran olayı ViewModel'e iletir, ViewModel yeni durumu yayınlar, ekran onu çizer.

```mermaid
flowchart TD
    Screen["Ekran (Compose)<br/>sadece çizer"] -- olay --> Route["Route"]
    Route -- durum --> Screen
    Route --> VM["ViewModel<br/>StateFlow"]
    VM --> Logic["Saf hesap fonksiyonları<br/>özet, gelir, borç, sorgu"]
    VM --> Repo["Repository'ler"]
    Repo --> Room[("Room<br/>veritabanı")]
    Repo --> DS[("DataStore<br/>ayarlar")]
    VM --> AI["Fiş okuyucu / Soru çözümleyici"]
    AI --> Claude(["Claude API"])
    Worker["WorkManager<br/>günlük iş"] --> Repo
```

**Öne çıkan kararlar:**

| Karar | Neden |
|---|---|
| Para `Long` olarak **kuruş** cinsinden tutulur | Ondalık sayılardaki yuvarlama hataları olmaz (₺0,1 + ₺0,2 her zaman ₺0,30) |
| Hesaplar arayüzden ayrı, saf fonksiyonlardır | Emülatör olmadan, saniyeler içinde test edilir |
| Ekranlar `Route` ve `Screen` diye ikiye ayrılır | `Screen` sadece veri alıp çizer; sahte veriyle kolayca test edilir |
| Yapay zekânın yazdığı her şey kullanıcı onayından geçer | Yanlış okunan bir fiş sessizce kayda dönüşmez |
| Bağımlılıklar elle kurulur (`AppContainer`) | Tek modüllü projede Hilt'e gerek yok; zincir okunabilir kalır |

### Klasör yapısı

```
app/src/main/java/com/eren/smartexpense/
├── MainActivity.kt        gezinme iskeleti ve alt çubuk
├── AppContainer.kt        bağımlılıkların kurulduğu yer
├── data/
│   ├── model/             veritabanı tabloları ve enum'lar
│   ├── local/             DAO'lar, veritabanı, migration'lar
│   ├── receipt/           fiş fotoğrafı küçültme, Claude ile okuma, cevabı çözümleme
│   ├── ask/               soru → sorgu → cevap
│   ├── subscriptions/     abonelik, taksit ve borç hesapları
│   ├── income/            gelir ve ay sonu tahmini
│   ├── settings/          DataStore ayarları
│   └── export/            CSV dışa aktarma
├── notifications/         günlük iş, bildirim kuralları ve bildirimler
└── ui/                    her ekran kendi klasöründe (home, expenses, budget, payments, income, ask…)
```

Daha fazla ayrıntı: [Mimari](docs/ARCHITECTURE.md) · [Room rehberi](docs/ROOM-GUIDE.md) · [Fiş okuma rehberi](docs/RECEIPT-GUIDE.md)

---

## Kurulum

**Gereksinimler:** Güncel bir Android Studio, Android SDK 37. Gradle, projeyle birlikte gelir (wrapper).

**1. Depoyu indir**

```bash
git clone https://github.com/erennordu/SmartExpense.git
cd SmartExpense
```

**2. Claude API anahtarını ekle**

[console.anthropic.com](https://console.anthropic.com) adresinden bir API anahtarı al ve projenin kök klasöründeki `local.properties`
dosyasına ekle (yoksa oluştur). Bu dosya `.gitignore` içindedir, GitHub'a gitmez:

```properties
ANTHROPIC_API_KEY=sk-ant-...
```

**3. Derle ve çalıştır**

Android Studio'da projeyi aç ve ▶ Run'a bas, ya da komut satırından:

```bash
./gradlew assembleDebug    # APK'yı derle
./gradlew installDebug     # bağlı telefona / emülatöre kur
```

---

## Testler

```bash
./gradlew test             # birim testleri (bilgisayarda çalışır, emülatör gerekmez)
```

| Test türü | Dosya | Test sayısı | Neyi kontrol eder? |
|---|---|---|---|
| Birim testleri (`src/test`) | 45 | 380 | Fiş ve soru çözümleyiciler, para ve tarih hesapları, bildirim kuralları, ViewModel'ler |
| Cihaz testleri (`src/androidTest`) | 36 | 226 | Compose ekranları, veritabanı sorguları, migration'lar, arka plan işleri |

Cihaz testleri bir emülatör ya da bağlı bir telefon gerektirir.

---

## Güvenlik ve gizlilik

- Tüm harcama verileri **telefonda**, yerel veritabanında tutulur. Bir sunucuya yüklenmez.
- Yapay zekâya yalnızca **fiş fotoğrafı** (fiş okurken) ve **soru metni** (asistanı kullanırken) gönderilir.
- Kamera izni istenmez; fotoğraf telefonun kendi kamera uygulamasıyla çekilir.
- API anahtarı derleme sırasında uygulamanın içine yazılır. Bu yüzden anahtarlı bir APK **paylaşılmamalıdır**.
  Mağazada yayınlamadan önce yapay zekâ istekleri bir sunucu (backend) üzerinden geçecek şekilde taşınacak.
- Gizlilik politikası ve kullanım koşulları: [`legal/`](legal/)

---

## Yol haritası

- [ ] API anahtarını bir sunucunun arkasına taşımak (yayın öncesi zorunlu)
- [x] Kategori bazında bütçeler
- [x] Ödeme onayı ve bu ayın ödemeleri sayfası
- [x] Maaş günü, bütçe ve ay sonu bildirimleri
- [ ] Hızlı giriş: son mağazalar, tek dokunuşla "Dün"
- [ ] Uygulama kilidi (parmak izi / PIN)
- [ ] Sesle harcama girişi
- [ ] GitHub Actions ile otomatik derleme ve test (CI)

---

## Lisans

Bu proje [MIT Lisansı](LICENSE) ile yayınlanmıştır. Kodu kullanabilir, değiştirebilir ve paylaşabilirsin; tek şart lisans metnini ve telif bilgisini korumaktır.

## Geliştirici

**Eren Ordu** · [@erennordu](https://github.com/erennordu)
