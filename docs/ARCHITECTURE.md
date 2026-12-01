# SmartExpense — Mimari Notları

> Son güncelleme: 28 Kasım 2026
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

Henüz olmayanlar: kalıcı kayıt (Room), Repository, fiş okuma (Claude API), grafikler, aylık karşılaştırma.

---

## 2. Katmanlar (MVVM)

```
┌──────────────────────────────────────────────────────────────────┐
│ UI (görünüm)        HomeScreen.kt, AddExpenseScreen.kt           │  sadece çizer
│                     MainActivity.kt (ekranları birbirine bağlar)  │
├──────────────────────────────────────────────────────────────────┤
│ ViewModel           HomeViewModel.kt  +  HomeUiState.kt          │  veriyi tutar, hesaplar
├──────────────────────────────────────────────────────────────────┤
│ Repository          (henüz yok — Room ile gelecek)               │  verinin nereden geldiğini gizler
├──────────────────────────────────────────────────────────────────┤
│ Veri kaynağı        SampleData.kt (geçici, sahte veri)           │  ileride: Room veritabanı
│ Model               Expense.kt, Category.kt                      │
└──────────────────────────────────────────────────────────────────┘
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
        │   │   ├─ data/
        │   │   │   ├─ SampleData.kt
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
        │   │       ├─ util/
        │   │       │   └─ Formatters.kt
        │   │       └─ theme/
        │   │           ├─ Theme.kt
        │   │           ├─ Color.kt
        │   │           └─ Type.kt
        │   └─ res/values/
        │       ├─ strings.xml   ekrandaki bütün metinler
        │       ├─ colors.xml
        │       └─ themes.xml
        ├─ test/                 birim testleri (bilgisayarda çalışır, hızlı)
        │   └─ java/com/eren/smartexpense/
        │       ├─ ExampleUnitTest.kt
        │       └─ ui/util/FormattersTest.kt
        └─ androidTest/          telefonda/emülatörde çalışan testler
            └─ java/com/eren/smartexpense/ExampleInstrumentedTest.kt
```

**Klasör kuralı:** `data/` = veri ve modeller, `ui/` = ekranlar. Her ekranın kendi klasörü var (`ui/home/`, `ui/addexpense/`).
**Test ayna kuralı:** test dosyası, test ettiği dosyayla **aynı paket yolunda** durur ve adının sonuna `Test` eklenir.

---

## 4. Dosyalar: ne yapar, kimi kullanır, kim kullanır

### Giriş kapısı

| Dosya | Ne yapar | Kullandığı | Kullanan |
|---|---|---|---|
| `AndroidManifest.xml` | Uygulamayı Android'e tanıtır: adı, simgesi, açılınca hangi Activity çalışacak | `strings.xml` (app_name), `MainActivity` | Android sistemi |
| `MainActivity.kt` | Temayı kurar, ViewModel'i ister, `NavHost` ile iki ekranı bağlar. "+" → forma git, "Kaydet" → ViewModel'e ekle + geri dön | `HomeViewModel`, `HomeScreen`, `AddExpenseScreen`, `SmartExpenseTheme`, `strings.xml`, navigation + icons kütüphaneleri | `AndroidManifest.xml` |

### Model (verinin şekli)

| Dosya | Ne yapar | Kullandığı | Kullanan |
|---|---|---|---|
| `data/model/Expense.kt` | Tek bir harcama: `id`, `storeName`, `amountInKurus` (Long), `date` (LocalDate), `category`, `note?` | `Category` | Hemen her dosya |
| `data/model/Category.kt` | 8 sabit kategori (`enum`). Her birinin adı `labelRes` ile `strings.xml`'den gelir | `strings.xml` (category_...) | `Expense`, `SampleData`, `HomeScreen`, `AddExpenseScreen` |

### Veri kaynağı

| Dosya | Ne yapar | Kullandığı | Kullanan |
|---|---|---|---|
| `data/SampleData.kt` | 6 sahte harcama (`object`). Tarihler bugüne göre hesaplanır. **Geçici**, Room gelince gidecek | `Expense`, `Category` | `HomeViewModel` (başlangıç verisi), `HomeScreen` (sadece Preview) |

### ViewModel

| Dosya | Ne yapar | Kullandığı | Kullanan |
|---|---|---|---|
| `ui/home/HomeUiState.kt` | Ana sayfanın "tepsisi": `expenses` + `totalInKurus`. Sadece veri taşır (`data class`) | `Expense` | `HomeViewModel`, `HomeScreen`, `MainActivity` |
| `ui/home/HomeViewModel.kt` | Listeyi ve toplamı tutar. `uiState: StateFlow<HomeUiState>` ile dışarı açar. `addExpense()` yeni harcamaya id verir, listeye ekler, toplamı yeniden hesaplar | `SampleData`, `HomeUiState`, `Expense` | `MainActivity` (`viewModel()` ile) |

### Ekranlar (UI)

| Dosya | Ne yapar | Kullandığı | Kullanan |
|---|---|---|---|
| `ui/home/HomeScreen.kt` | Ana sayfayı çizer: `HomeHeader` (selam + toplam) ve her harcama için `ExpenseItem` kartı. **Hesap yapmaz** | `HomeUiState`, `Expense`, `Formatters`, `strings.xml` | `MainActivity` ("home" adresi) |
| `ui/addexpense/AddExpenseScreen.kt` | Formu çizer: mağaza, tutar, kategori çipleri, "Kaydet". Yazılanları `rememberSaveable` ile tutar. Kaydet'te `onSave(Expense)` ile dışarı haber verir. **Harcamanın nereye gittiğini bilmez** | `Expense`, `Category`, `Formatters` (`parseAmountToKurus`), `strings.xml` | `MainActivity` ("add_expense" adresi) |

### Yardımcılar ve tema

| Dosya | Ne yapar | Kullanan |
|---|---|---|
| `ui/util/Formatters.kt` | `formatAmount(84750)` → `"₺847,50"` · `formatDayMonth(tarih)` → `"21 Kasım"` · `parseAmountToKurus("50,25")` → `5025` (geçersizse `null`). Projedeki başka dosyaya bağlı değil | `HomeScreen`, `AddExpenseScreen`, `FormattersTest` |
| `ui/theme/Theme.kt` | `SmartExpenseTheme`: açık/koyu tema, Android 12+ için duvar kâğıdından renk | `MainActivity`, Preview'lar |
| `ui/theme/Color.kt`, `Type.kt` | Renkler ve yazı tipleri | `Theme.kt` |
| `res/values/strings.xml` | Ekrandaki **bütün** metinler (`home_...`, `add_expense_...`, `category_...`) | Ekranlar, `Category`, `Manifest` |

---

## 5. Akışlar (adım adım ne oluyor?)

### 5.1 Uygulama açılınca
```
Android → AndroidManifest.xml → MainActivity.onCreate()
  → setContent { }
     → viewModel()              HomeViewModel oluşturulur → _uiState = SampleData + toplam
     → collectAsStateWithLifecycle()   uiState dinlenmeye başlar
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
6. HomeViewModel     nextId = en büyük id + 1 → copy(id) → yeni liste + yeni toplam → _uiState.update
7. MainActivity      navController.popBackStack() → back stack: [home]
8. HomeScreen        uiState değişti → Compose yeniden çizer → yeni kart en üstte, toplam arttı
```
Telefonun **geri tuşu** 7. adımı kaydetmeden yapar (back stack'ten formu kaldırır).

### 5.3 Ekran döndürülünce
```
Activity yıkılır ve baştan kurulur
  ├─ HomeViewModel        → SİLİNMEZ (Activity'nin dışında yaşar) → liste ve toplam kalır
  ├─ rememberSaveable     → Bundle'a konmuştu → form alanları geri gelir
  ├─ NavController        → kendini kaydeder → hangi ekrandaysan orada kalırsın
  └─ düz remember         → SİLİNİR (projede artık kullanıcı verisi için kullanılmıyor)
```

### 5.4 Uygulama tamamen kapanınca
Her şey silinir. Tekrar açılınca liste `SampleData`'dan başlar. **Bunu Room çözecek.**

---

## 6. Durum (state) nerede yaşıyor?

| Durum | Nerede | Neden orada |
|---|---|---|
| Harcama listesi + toplam | `HomeViewModel._uiState` (`MutableStateFlow`) | Uygulamanın verisi; birden fazla ekran kullanıyor; döndürmede kalmalı |
| Formdaki mağaza / tutar / kategori | `AddExpenseScreen` içinde `rememberSaveable` | Sadece formu ilgilendiren geçici durum; döndürmede kalmalı |
| Hangi ekrandayız | `NavController` (back stack) | Navigation kütüphanesinin işi |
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
| junit | 4.13.2 | Birim testleri |

Uygulama ayarları (`app/build.gradle.kts`): paket `com.eren.smartexpense`, **minSdk 26** (Android 8.0), targetSdk 37.

**Yeni kütüphane ekleme sırası:** `libs.versions.toml` (`[versions]` + `[libraries]`) → `app/build.gradle.kts` (`implementation(libs.xxx)`) → Gradle Sync. Addaki `-` işaretleri Gradle'da `.` olur.

---

## 9. Testler

| Dosya | Ne test ediyor |
|---|---|
| `test/.../ui/util/FormattersTest.kt` | `parseAmountToKurus`: tam sayı, virgül, nokta, harf, sıfır/eksi, yuvarlama (6 test) |
| `test/.../ExampleUnitTest.kt` | Hazır gelen örnek (2 + 2 = 4) |
| `androidTest/.../ExampleInstrumentedTest.kt` | Hazır gelen örnek (paket adı kontrolü, emülatör ister) |

Çalıştırma: `./gradlew test` ya da sınıfın yanındaki yeşil ▶.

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
| 1 | **Room + Repository** | `data/` altına `Entity`, `Dao`, `Database`, `ExpenseRepository`. `HomeViewModel` SampleData yerine Repository'den okuyacak; id'leri Room verecek (`nextId` hesabı gidecek). Harcamalar kalıcı olacak |
| 2 | Harcama silme / düzenleme | Yeni ViewModel fonksiyonları, kartlara tıklama |
| 3 | Fişten okuma (Claude API) | Kamera/galeri, ağ isteği, anahtar `local.properties`'te |
| 4 | Aylık özet, grafikler, geçen ayla kategori karşılaştırması | Yeni ekran(lar) ve ViewModel(ler) |
| 5 | Doğal dilde soru ("Bu ay markete ne kadar harcadım?") | Claude API + veritabanı sorguları |
| 6 | Çoklu dil, karanlık tema ayarı | `values-en/strings.xml` vb. |

**Bilinen geçici şeyler:** `SampleData` (Room gelince gider) · harcama tarihi formda hep "bugün" · `HomeScreenPreview`'daki toplam elle yazılmış (`228_665`).
