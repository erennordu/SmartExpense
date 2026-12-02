# Room Rehberi — SmartExpense'e veritabanı nasıl eklendi?

> Yazıldığı tarih: 2 Aralık 2026 · Dal (branch): `room`
> Bu dosyayı baştan sona sırayla oku. Her bölümde **hangi dosyadayız**, o dosya **neyi çağırıyor**, **kim onu çağırıyor** yazıyor.
> Kodun kendisini de yanında aç: her dosyanın başındaki açıklama bloğu ve satır yorumları bu rehberle aynı dili konuşuyor.

---

## İçindekiler

0. [Neden Room'a ihtiyacımız vardı?](#0-neden-rooma-ihtiyacımız-vardı)
1. [Büyük resim: hangi dosya kimi çağırıyor?](#1-büyük-resim)
2. [Temel kavramlar sözlüğü](#2-temel-kavramlar-sözlüğü)
3. [Adım 1 — Kütüphaneleri eklemek (Gradle dosyaları)](#3-adım-1--kütüphaneleri-eklemek)
4. [Adım 2 — Expense'i tablo yapmak (`Expense.kt`)](#4-adım-2--expensei-tablo-yapmak)
5. [Adım 3 — Tarihi saklamak (`Converters.kt`)](#5-adım-3--tarihi-saklamak)
6. [Adım 4 — Tabloyla konuşmak (`ExpenseDao.kt`)](#6-adım-4--tabloyla-konuşmak)
7. [Adım 5 — Veritabanını tarif etmek ve açmak (`ExpenseDatabase.kt`)](#7-adım-5--veritabanını-tarif-etmek-ve-açmak)
8. [Adım 6 — Repository katmanı (`ExpenseRepository.kt`)](#8-adım-6--repository-katmanı)
9. [Adım 7 — Tek kopyaları saklamak (`SmartExpenseApplication.kt` + `AppContainer.kt` + Manifest)](#9-adım-7--tek-kopyaları-saklamak)
10. [Adım 8 — ViewModel'i Room'a bağlamak (`HomeViewModel.kt`)](#10-adım-8--viewmodeli-rooma-bağlamak)
11. [Adım 9 — MainActivity ve ekranlardaki küçük değişiklikler](#11-adım-9--mainactivity-ve-ekranlar)
12. [Baştan sona 3 senaryo (en önemli bölüm)](#12-baştan-sona-3-senaryo)
13. [Testler](#13-testler)
14. [KSP'nin ürettiği gizli kodlar](#14-kspnin-ürettiği-gizli-kodlar)
15. [Sık yapılan hatalar ve anlamları](#15-sık-yapılan-hatalar)
16. [Kendini dene (alıştırmalar)](#16-kendini-dene)
17. [Git: bu iş hangi commit'lerde yapıldı?](#17-git-commitler)

---

## 0. Neden Room'a ihtiyacımız vardı?

Room'dan önce harcama listesi `HomeViewModel` içindeki bir `MutableStateFlow` kutusunda duruyordu. Bu kutu **telefonun belleğinde (RAM)** yaşar:

| Ne oldu? | Room'dan önce | Room'dan sonra |
|---|---|---|
| Telefon yan çevrildi | Liste kalıyordu (ViewModel silinmez) | Liste kalıyor |
| Uygulama kapatıldı (force stop, telefon kapanması, Android'in uygulamayı öldürmesi) | **Liste siliniyordu**, tekrar açınca 6 sahte harcama geri geliyordu | **Liste kalıyor**, çünkü telefonun hafızasındaki (diskteki) bir dosyada duruyor |

RAM = elektrik gidince silinen hızlı bellek. Disk = kalıcı depolama (fotoğrafların durduğu yer).
**Veritabanı**, verileri diskte düzenli bir şekilde (tablolar hâlinde) tutan bir dosyadır. Android'in içinde hazır bir veritabanı motoru var: **SQLite**.

SQLite ile doğrudan konuşmak zor: SQL komutlarını yazı olarak yazmak, gelen sonuçları satır satır okuyup Kotlin nesnelerine çevirmek, hepsini arka planda yapmak gerekir. **Room**, Google'ın SQLite'ın üstüne koyduğu bir kütüphanedir ve bu sıkıcı işlerin hepsini bizim yerimize yapar:

- `Expense` nesnesini tabloya satır olarak yazar, okurken tekrar `Expense` nesnesine çevirir
- SQL sorgularımızı **derleme sırasında** kontrol eder (yanlış sütun adı yazarsak uygulama daha çalışmadan hata verir)
- Tablo değişince bize haber verir (`Flow`) — ekran kendiliğinden güncellenir

---

## 1. Büyük resim

Room'dan sonra projedeki katmanlar:

```
┌───────────────────────────── UI (ekranlar) ─────────────────────────────┐
│  MainActivity.kt ── HomeScreen.kt                                       │
│        │         └─ AddExpenseScreen.kt                                 │
└────────┼────────────────────────────────────────────────────────────────┘
         │ viewModel(factory = HomeViewModel.Factory)
         ▼
┌───────────────────────────── ViewModel ─────────────────────────────────┐
│  HomeViewModel.kt  (uiState, addExpense)   +  HomeUiState.kt            │
└────────┬────────────────────────────────────────────────────────────────┘
         │ repository.expenses / repository.addExpense()
         ▼
┌───────────────────────────── Repository ────────────────────────────────┐
│  data/ExpenseRepository.kt                                              │
└────────┬────────────────────────────────────────────────────────────────┘
         │ dao.getAll() / dao.insert()
         ▼
┌───────────────────────────── Room (data/local/) ────────────────────────┐
│  ExpenseDao.kt   ◄── ExpenseDatabase.kt ──► Converters.kt               │
│                          │ entities = [Expense]                         │
│                          ▼                                              │
│                  data/model/Expense.kt (@Entity → "expenses" tablosu)   │
└────────┬────────────────────────────────────────────────────────────────┘
         ▼
   Telefondaki dosya: /data/data/com.eren.smartexpense/databases/smart_expense.db

Kim kimi oluşturuyor? (bağlayıcılar)
   AndroidManifest.xml ──(android:name)──► SmartExpenseApplication.kt
   SmartExpenseApplication.onCreate() ──► AppContainer(this)
   AppContainer ──► ExpenseDatabase.getDatabase()  +  ExpenseRepository(dao)
   HomeViewModel.Factory ──► application.container.expenseRepository ──► HomeViewModel(repository)
```

**Okları şöyle oku:** "üstteki, alttakini çağırır". Hiçbir alt katman üsttekini tanımaz: `ExpenseDao` ViewModel'in varlığından habersizdir, `ExpenseRepository` ekranları bilmez. Bu sayede bir katmanı değiştirince diğerleri bozulmaz.

### Dosya listesi: Room için ne eklendi, ne değişti?

| Dosya | Yeni mi? | Klasör | Görevi tek cümlede |
|---|---|---|---|
| `gradle/libs.versions.toml` | değişti | `gradle/` | Room ve KSP'nin sürümleri ve adları |
| `build.gradle.kts` (proje) | değişti | kök | KSP eklentisini projeye tanıtır |
| `app/build.gradle.kts` | değişti | `app/` | KSP'yi uygular, Room kütüphanelerini ekler |
| `Expense.kt` | değişti | `data/model/` | `@Entity`: sınıf → tablo |
| `Converters.kt` | **yeni** | `data/local/` | `LocalDate` ↔ yazı |
| `ExpenseDao.kt` | **yeni** | `data/local/` | Tabloya ekle / tablodan oku |
| `ExpenseDatabase.kt` | **yeni** | `data/local/` | Veritabanının tarifi ve açılması |
| `ExpenseRepository.kt` | **yeni** | `data/` | ViewModel'in tek veri kapısı |
| `AppContainer.kt` | **yeni** | kök paket | Veritabanı + Repository'nin tek kopyası |
| `SmartExpenseApplication.kt` | **yeni** | kök paket | Uygulama başlarken AppContainer'ı kurar |
| `AndroidManifest.xml` | değişti | `src/main/` | `android:name=".SmartExpenseApplication"` |
| `HomeViewModel.kt` | **baştan yazıldı** | `ui/home/` | Veriyi Repository'den dinler, Factory |
| `MainActivity.kt` | değişti | kök paket | `viewModel(factory = ...)` |
| `HomeScreen.kt` | değişti | `ui/home/` | Boş liste yazısı + boş Preview |
| `strings.xml` | değişti | `res/values/` | `home_empty_list` |
| `AddExpenseScreen.kt`, `SampleData.kt` | yorumlar | | id ve SampleData'nın yeni rolü |
| `ConvertersTest.kt` | **yeni** | `test/.../data/local/` | Birim testi (bilgisayarda) |
| `ExpenseDaoTest.kt` | **yeni** | `androidTest/.../data/local/` | Cihaz testi (emülatörde) |

---

## 2. Temel kavramlar sözlüğü

Rehberde bu kelimeler çok geçecek. Takılırsan buraya dön.

| Kavram | Ne demek? | Projede nerede? |
|---|---|---|
| **Tablo** | Excel sayfası gibi: sütunlar (alanlar) ve satırlar (kayıtlar) | `expenses` tablosu: sütunlar `id, storeName, amountInKurus, date, category, note` |
| **SQL** | Veritabanıyla konuşma dili. `SELECT * FROM expenses` = "expenses tablosundaki her şeyi getir" | `ExpenseDao.kt` içindeki `@Query` |
| **Entity** | Room'da "tablo olan sınıf". Bir nesne = bir satır | `Expense.kt` (`@Entity`) |
| **Primary key (birincil anahtar)** | Her satırın eşi olmayan kimlik numarası | `Expense.id` (`@PrimaryKey`) |
| **DAO** | Data Access Object. Tabloya yapılabilecek işlemlerin listesi | `ExpenseDao.kt` |
| **Database** | Bütün tabloları ve DAO'ları bir araya getiren sınıf | `ExpenseDatabase.kt` |
| **TypeConverter** | Room'un tanımadığı bir tipi tanıdığı bir tipe çeviren fonksiyon | `Converters.kt` |
| **Annotation (etiket)** | `@` ile başlayan işaretler. Koda "bilgi" ekler; araçlar bu bilgiyi okur | `@Entity`, `@Dao`, `@Query`, `@Insert`, `@Database`... |
| **KSP** | Kotlin Symbol Processing. **Derleme sırasında** etiketleri okuyup bizim yerimize kod yazan araç | `app/build.gradle.kts` → `ksp(libs.androidx.room.compiler)` |
| **interface / abstract** | Gövdesi olmayan fonksiyonlar. "Ne yapılacak" yazılı, "nasıl" yazılmamış | `ExpenseDao` (interface), `ExpenseDatabase` (abstract class) |
| **Coroutine** | Ekranı dondurmadan arka planda bekleyebilen hafif iş parçası | `viewModelScope.launch { ... }` |
| **suspend** | "Bu fonksiyon bekleyebilir" etiketi. Sadece coroutine içinden çağrılır | `ExpenseDao.insert`, `ExpenseRepository.addExpense` |
| **Flow** | Zamanla birden fazla değer gönderen akış (bir musluk gibi) | `ExpenseDao.getAll(): Flow<List<Expense>>` |
| **StateFlow** | Her zaman bir "şu anki değeri" olan Flow. Ekran bunu dinler | `HomeViewModel.uiState` |
| **map** (Flow'da) | Akıştan gelen her değeri başka bir şeye dönüştürür | `List<Expense>` → `HomeUiState` |
| **stateIn** | Flow'u StateFlow'a çevirir | `HomeViewModel.uiState` |
| **viewModelScope** | ViewModel'e bağlı coroutine alanı; ViewModel silinince içindeki işler durur | `HomeViewModel` |
| **Repository** | ViewModel ile veri kaynakları arasındaki aracı katman | `ExpenseRepository.kt` |
| **Application sınıfı** | Uygulamanın kendisi. Her ekrandan önce oluşur, uygulama kapanana kadar yaşar | `SmartExpenseApplication.kt` |
| **Dependency injection** | Bir sınıfın ihtiyacını kendisi oluşturmaması, dışarıdan (constructor'dan) alması | `ExpenseRepository(dao)`, `HomeViewModel(repository)` |
| **Factory** | "Bu nesneyi şöyle oluştur" tarifi | `HomeViewModel.Factory` |
| **Singleton (tek kopya)** | Uygulamada sadece bir tane olması gereken nesne | `ExpenseDatabase.instance`, `AppContainer` |
| **by lazy** | Değeri ilk kullanıldığında hesapla, sonra hep aynısını ver | `AppContainer` içindeki `database` ve `expenseRepository` |

---

## 3. Adım 1 — Kütüphaneleri eklemek

**Çalıştığımız dosyalar:** `gradle/libs.versions.toml`, `build.gradle.kts` (proje kökünde), `app/build.gradle.kts`
**Commit:** `b96ee2b Room 2.8.5 ve KSP 2.3.14 eklendi`

Room iki parçadan oluşur:
1. **Çalışma zamanı kütüphaneleri** (`room-runtime`, `room-ktx`): uygulamayla birlikte telefona giden kod.
2. **Derleyici** (`room-compiler`): sadece bilgisayarda, derleme sırasında çalışır. Bizim yazdığımız `@Dao` ve `@Database` etiketlerini okuyup asıl kodu üretir. Bu derleyiciyi **KSP** adlı araç çalıştırır.

### 3.1 `gradle/libs.versions.toml` (Version Catalog)

```toml
[versions]
room = "2.8.5"
ksp = "2.3.14"

[libraries]
androidx-room-runtime  = { group = "androidx.room", name = "room-runtime",  version.ref = "room" }
androidx-room-ktx      = { group = "androidx.room", name = "room-ktx",      version.ref = "room" }
androidx-room-compiler = { group = "androidx.room", name = "room-compiler", version.ref = "room" }

[plugins]
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
```

- `version.ref = "room"`: üç kütüphane aynı sürüm değişkenini kullanıyor. Room'u güncellerken tek satırı değiştirmek yeter.
- `[plugins]` bölümü: KSP bir kütüphane değil, Gradle'ın kendisine eklenen bir **eklenti** (plugin). Eklentiler derleme sürecini değiştirir.
- `room-ktx`: "Kotlin extensions". `suspend` fonksiyonları ve `Flow` dönüşünü Room'da kullanabilmemizi sağlar.

### 3.2 `build.gradle.kts` (proje kökü)

```kotlin
plugins {
    ...
    alias(libs.plugins.ksp) apply false
}
```
`apply false` = "bu eklentiyi projede **tanıt** ama burada **uygulama**". Asıl uygulama `app` modülünde yapılıyor. (İleride birden fazla modül olursa hepsi aynı sürümü kullansın diye bu düzen.)

### 3.3 `app/build.gradle.kts`

```kotlin
plugins {
    ...
    alias(libs.plugins.ksp)          // KSP'yi bu modülde çalıştır
}

dependencies {
    implementation(libs.androidx.room.runtime)  // telefona giden Room kodu
    implementation(libs.androidx.room.ktx)      // suspend + Flow desteği
    ksp(libs.androidx.room.compiler)            // derlemede kod üretici
}
```

- `implementation(...)`: "bu kütüphane uygulamanın içine girsin".
- `ksp(...)`: "bu kütüphaneyi KSP derleme sırasında çalıştırsın, uygulamanın içine koyma".
- Toml'daki `androidx-room-runtime` adı Gradle'da `libs.androidx.room.runtime` olur (`-` → `.`).

> **Hatırlatma:** Gradle dosyası değişince Android Studio'da sağ üstte **Sync Now** çıkar. Basmazsan Android Studio yeni kütüphaneleri tanımaz ve kodda yanlış kırmızı hatalar gösterir (komut satırından derleme yine çalışır).

---

## 4. Adım 2 — Expense'i tablo yapmak

**Çalıştığımız dosya:** `app/src/main/java/com/eren/smartexpense/data/model/Expense.kt`
**Commit:** `6bee8de Expense Room tablosu oldu, tarih çevirici ve testleri eklendi`

```kotlin
@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val storeName: String,
    val amountInKurus: Long,
    val date: LocalDate,
    val category: Category,
    val note: String? = null,
)
```

### Ne değişti?
Sadece iki etiket ve `id`'ye varsayılan değer eklendi. Sınıfın şekli aynı kaldı, bu yüzden onu kullanan ekranların hiçbiri değişmedi.

### Satır satır
- **`@Entity(tableName = "expenses")`** → Room'a: "Bu sınıftan bir tablo yap, adı `expenses` olsun." Her alan bir sütun olur:

  | id | storeName | amountInKurus | date | category | note |
  |---|---|---|---|---|---|
  | 1 | Kahve | 7550 | 2026-12-02 | GROCERY | NULL |
  | 2 | Otobus | 2000 | 2026-12-02 | TRANSPORT | NULL |

- **`@PrimaryKey`** → `id` sütunu her satırın kimliği. İki satırın id'si aynı olamaz.
- **`autoGenerate = true`** → id'yi Room verir. Biz `id = 0` ile gönderiyoruz, Room "0 = henüz numarası yok" anlar ve sıradaki numarayı (1, 2, 3...) koyar.
- **`val id: Long = 0`** → varsayılan değer. Yeni harcama oluştururken `id` yazmak zorunda kalmayalım diye.
- **`category: Category`** → `Category` bir `enum`. Room enum'ları **kendiliğinden** yazıya çevirir (`GROCERY`), bunun için çevirici yazmadık.
- **`date: LocalDate`** → Room bunu **tanımıyor**. Çeviriciyi bir sonraki adımda yazdık.
- **`note: String?`** → `?` olduğu için sütun boş (`NULL`) olabilir.

### Bu dosyayı kim kullanıyor?
`ExpenseDatabase.kt` (`entities = [Expense::class]`), `ExpenseDao.kt`, `ExpenseRepository.kt`, `HomeViewModel.kt`, `HomeScreen.kt`, `AddExpenseScreen.kt`, `SampleData.kt`.

---

## 5. Adım 3 — Tarihi saklamak

**Çalıştığımız dosya:** `app/src/main/java/com/eren/smartexpense/data/local/Converters.kt`
**Commit:** `6bee8de`

### Problem
SQLite sadece 4 şey saklayabilir: tam sayı, ondalıklı sayı, yazı, byte dizisi. `LocalDate` bunlardan biri değil. Converters olmadan derleme şu hatayı verir:
`Cannot figure out how to save this field into database.`

### Çözüm
```kotlin
class Converters {
    @TypeConverter
    fun fromDate(date: LocalDate): String = date.toString()      // LocalDate → "2026-12-02"

    @TypeConverter
    fun toDate(text: String): LocalDate = LocalDate.parse(text)  // "2026-12-02" → LocalDate
}
```

- **`@TypeConverter`** → KSP'ye "bu bir çevirici" der. Room parametre ve dönüş tiplerine bakarak hangisini ne zaman kullanacağını kendisi bulur:
  - Kaydederken elinde `LocalDate` var, `String` lazım → `fromDate`
  - Okurken elinde `String` var, `LocalDate` lazım → `toDate`
- **Biz bu fonksiyonları hiçbir yerde elle çağırmıyoruz.** Room'un ürettiği kod çağırıyor.

### Neden "2026-12-02" biçimi?
Bu biçim (ISO 8601) yazı olarak alfabetik sıralanınca tarih sırasına da girer: `"2026-11-30" < "2026-12-01"`. DAO'daki `ORDER BY date DESC` bu sayede doğru çalışıyor. "02.12.2026" gibi bir biçim seçseydik sıralama bozulurdu (`"30.11"` > `"01.12"`).

### Bu dosya nasıl devreye giriyor?
Sadece sınıfı yazmak yetmez; Room'a "bu çeviricileri kullan" demek gerekir. Bunu `ExpenseDatabase.kt`'deki `@TypeConverters(Converters::class)` yapıyor (Bölüm 7).

---

## 6. Adım 4 — Tabloyla konuşmak

**Çalıştığımız dosya:** `app/src/main/java/com/eren/smartexpense/data/local/ExpenseDao.kt`
**Commit:** `e70fb9a ExpenseDao ve ExpenseDatabase eklendi`

```kotlin
@Dao
interface ExpenseDao {

    @Query("SELECT * FROM expenses ORDER BY date DESC, id DESC")
    fun getAll(): Flow<List<Expense>>

    @Insert
    suspend fun insert(expense: Expense): Long
}
```

### Neden `interface`? Gövdeler nerede?
Fonksiyonların gövdesi yok, çünkü onları **KSP yazıyor**. Biz sadece "ne istediğimizi" söylüyoruz:
- `getAll` için SQL'i biz verdik (`@Query`).
- `insert` için SQL'i bile vermedik; `@Insert` görünce Room `INSERT INTO expenses (...) VALUES (...)` komutunu kendisi yazıyor.

Derleme sırasında KSP `ExpenseDao_Impl` adında bir sınıf üretir. Bu sınıf `ExpenseDao`'yu uygular ve gerçek SQLite kodunu içerir (Bölüm 14).

### `getAll()` — okumak
- **SQL:** `SELECT * FROM expenses` → bütün satırlar, bütün sütunlar. `ORDER BY date DESC` → en yeni tarih önce (DESC = azalan). `, id DESC` → aynı gündeki harcamalarda en son eklenen önce (büyük id = daha sonra eklenmiş).
- **Derleme zamanı kontrolü:** `FROM expense` (s'siz) yazsaydık derleme şu hatayı verirdi: `There is a problem with the query: no such table: expense`. Hata telefonda çökme olarak değil, daha bilgisayarda yakalanıyor.
- **Dönüş tipi `Flow<List<Expense>>`:** Tek seferlik bir liste değil. Room bu sorguyu **izler**: `expenses` tablosuna bir şey eklenince/silinince sorguyu kendiliğinden tekrar çalıştırır ve yeni listeyi Flow'dan gönderir.
- **Neden `suspend` değil?** Çünkü fonksiyon hemen bir Flow nesnesi döndürür (musluğu verir); veriler zamanla akar. Beklenecek bir şey yok.

### `insert()` — yazmak
- **`suspend`**: Diske yazmak birkaç milisaniye sürebilir. Bu sırada ana iş parçacığı (ekranı çizen) beklerse uygulama takılır. `suspend` sayesinde Room yazma işini kendi arka plan iş parçacığında yapar, ekran donmaz.
- **Room kuralı:** Room, ana iş parçacığından (main thread) veritabanına erişmeye **izin vermez** ve uygulamayı çökertir. `suspend` ve `Flow` bunu kendiliğinden doğru yapar.
- **Dönüş `Long`**: Room'un yeni satıra verdiği id. Uygulamada kullanmıyoruz ama testte işe yarıyor.

### Kim kullanıyor?
- `ExpenseDatabase.kt` → `abstract fun expenseDao(): ExpenseDao` ile bu DAO'yu dışarı verir.
- `ExpenseRepository.kt` → constructor'dan alır, `getAll()` ve `insert()` çağırır.
- `ExpenseDaoTest.kt` → test eder.

---

## 7. Adım 5 — Veritabanını tarif etmek ve açmak

**Çalıştığımız dosya:** `app/src/main/java/com/eren/smartexpense/data/local/ExpenseDatabase.kt`
**Commit:** `e70fb9a`

```kotlin
@Database(entities = [Expense::class], version = 1, exportSchema = false)
@TypeConverters(Converters::class)
abstract class ExpenseDatabase : RoomDatabase() {

    abstract fun expenseDao(): ExpenseDao

    companion object {
        @Volatile
        private var instance: ExpenseDatabase? = null

        fun getDatabase(context: Context): ExpenseDatabase {
            return instance ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    ExpenseDatabase::class.java,
                    "smart_expense.db",
                )
                    .build()
                    .also { instance = it }
            }
        }
    }
}
```

### Etiketler
- **`@Database(...)`** → Room'un giriş kapısı. KSP burayı görünce:
  - `entities` listesindeki her sınıf için tablo oluşturma SQL'ini (`CREATE TABLE expenses ...`) üretir,
  - içindeki her `abstract fun xxxDao()` için ilgili `_Impl` sınıfını bağlar,
  - hepsini birlikte kontrol eder (DAO'daki SQL'de geçen tablo gerçekten `entities` içinde mi?).
- **`entities = [Expense::class]`** → bu veritabanında tek tablo var. İleride örn. `Budget` tablosu eklersek: `[Expense::class, Budget::class]`.
- **`version = 1`** → tablo yapısının sürümü. **Önemli:** Uygulama kullanıcılara gittikten sonra `Expense`'e yeni bir alan eklersek, telefonlardaki eski tablo yeni koda uymaz. O zaman `version = 2` yapıp bir **migration** (eski tabloyu yeni şekle çeviren SQL) yazmak gerekir. Şu an geliştirme aşamasındayız; yapıyı değiştirirsen en kolayı uygulamayı emülatörden silip yeniden kurmak.
- **`exportSchema = false`** → tablo yapısını ayrıca JSON dosyasına yazma. (Migration'ları test etmek için ileride `true` yapılabilir.)
- **`@TypeConverters(Converters::class)`** → (sonu **s**'li) Bölüm 5'teki çeviricileri bu veritabanına tanıtır.

### Sınıf
- **`abstract class ... : RoomDatabase()`** → Room'un hazır `RoomDatabase` sınıfından kalıtım alıyor (tıpkı `MainActivity : ComponentActivity()` gibi). `abstract` çünkü `expenseDao()`'nun gövdesi yok; KSP `ExpenseDatabase_Impl` sınıfını üretip gövdeyi oraya yazıyor.

### `companion object` ve tek kopya (singleton)
Veritabanını açmak pahalıdır (dosyayı açmak, tabloları kontrol etmek). Ayrıca aynı dosyayı iki ayrı nesneyle açmak veri karışıklığına yol açabilir. Bu yüzden uygulamada **tek bir** `ExpenseDatabase` olmalı.

- **`companion object`** → sınıfın nesnesini oluşturmadan çağrılabilen kısım: `ExpenseDatabase.getDatabase(context)`.
- **`private var instance: ExpenseDatabase? = null`** → açılmış veritabanını saklayan değişken. Başta `null`.
- **`instance ?: synchronized(this) { ... }`** → Elvis operatörü:
  - `instance` doluysa → onu döndür (veritabanı zaten açık).
  - `null`'sa → süslü parantezdekini çalıştır: aç, sakla, döndür.
- **`synchronized(this)`** → iki iş parçacığı aynı anda `getDatabase` çağırırsa ikisinin birden veritabanı açmasını engeller; sırayla girerler.
- **`@Volatile`** → farklı iş parçacıklarının `instance`'ın her zaman en güncel değerini görmesini sağlar.

### `Room.databaseBuilder(...)`
- `context.applicationContext` → Android'e "dosyayı bu uygulamanın klasörüne yaz" demek için. `applicationContext` kullanıyoruz çünkü bir ekranın (Activity) context'ini tutarsak, o ekran kapandığında bellekten silinemez (bellek sızıntısı).
- `ExpenseDatabase::class.java` → hangi veritabanı sınıfı (Room buna bakıp `_Impl`'i bulur).
- `"smart_expense.db"` → telefondaki dosya adı. Emülatörde doğruladık:
  ```
  /data/data/com.eren.smartexpense/databases/
      smart_expense.db       ← asıl veritabanı
      smart_expense.db-shm   ← SQLite'ın yardımcı dosyaları (WAL modu)
      smart_expense.db-wal
  ```
- `.build()` → veritabanı nesnesini oluşturur. (Dosya aslında ilk sorguda açılır.)
- `.also { instance = it }` → oluşanı `instance`'a koy, sonra aynısını döndür.

### Kim kullanıyor?
- `AppContainer.kt` → `ExpenseDatabase.getDatabase(context)`.
- `ExpenseDaoTest.kt` → `Room.inMemoryDatabaseBuilder(...)` ile **dosyaya değil belleğe** bir kopya açar.

---

## 8. Adım 6 — Repository katmanı

**Çalıştığımız dosya:** `app/src/main/java/com/eren/smartexpense/data/ExpenseRepository.kt`
**Commit:** `110a992 ExpenseRepository, AppContainer ve SmartExpenseApplication eklendi`

```kotlin
class ExpenseRepository(private val dao: ExpenseDao) {

    val expenses: Flow<List<Expense>> = dao.getAll()

    suspend fun addExpense(expense: Expense) {
        dao.insert(expense)
    }
}
```

### "Sadece DAO'yu çağırıyor, neden var?"
Şu an gerçekten basit bir aracı. Ama projenin hedefleri düşünülünce önemi ortaya çıkıyor:
- **Fiş okuma (Claude API)** gelince: fotoğraf → Claude → `Expense` → veritabanı. Bu akış Repository'de (ya da onun çağırdığı yerde) olacak; ViewModel yine sadece `repository.addExpense()` diyecek.
- **Sunucu** (CLAUDE.md'deki güvenlik notu: API anahtarı ileride bir sunucunun arkasına taşınacak) gelirse yine sadece bu katman değişir.

Yani ViewModel "veri nereden geliyor?" sorusunu hiç bilmiyor. MVVM'deki kural: **UI → ViewModel → Repository → veri kaynağı**.

### Satır satır
- **`(private val dao: ExpenseDao)`** → Repository DAO'yu **kendisi oluşturmuyor**, dışarıdan alıyor. Buna *dependency injection* (bağımlılık enjeksiyonu) denir. Testte sahte bir DAO verebilmek için faydalı.
- **`val expenses = dao.getAll()`** → DAO'nun canlı akışını olduğu gibi dışarı veriyor.
- **`suspend fun addExpense`** → içinde `suspend` olan `dao.insert`'i çağırdığı için kendisi de `suspend` olmak **zorunda**. (Kural: suspend fonksiyonu sadece suspend fonksiyon ya da coroutine çağırabilir.)

### Kim oluşturuyor, kim kullanıyor?
- Oluşturan: `AppContainer.kt` → `ExpenseRepository(database.expenseDao())`
- Kullanan: `HomeViewModel.kt` → `repository.expenses`, `repository.addExpense(...)`

---

## 9. Adım 7 — Tek kopyaları saklamak

**Çalıştığımız dosyalar:** `SmartExpenseApplication.kt`, `AppContainer.kt` (ikisi de `com/eren/smartexpense/` kök paketinde), `AndroidManifest.xml`
**Commit:** `110a992`

### Problem
`HomeViewModel` bir `ExpenseRepository` istiyor. Repository bir `ExpenseDao` istiyor. DAO veritabanından geliyor. Veritabanını açmak için `Context` lazım. Bu zinciri **kim** ve **nerede** kuracak? Ve hepsinin **tek kopya** olması lazım.

Ekranlar (Activity) iyi bir yer değil: telefon yan çevrilince yok olup yeniden oluşuyorlar. Uygulama boyunca yaşayan bir yer lazım → **Application sınıfı**.

### 9.1 `SmartExpenseApplication.kt`

```kotlin
class SmartExpenseApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
```

- **`: Application()`** → Android'in hazır `Application` sınıfı. Android, uygulama işlemini başlatırken **her ekrandan önce** bunun bir nesnesini oluşturur ve `onCreate()`'ini çağırır. Uygulama kapanana kadar yaşar.
- **`lateinit var`** → "değerini şimdi değil sonra vereceğim, ama kullanmadan önce kesin vereceğim." `onCreate`'ten önce context hazır olmadığı için değeri hemen veremiyoruz.
- **`private set`** → dışarıdan okunabilir (`application.container`), ama sadece bu sınıf değiştirebilir.
- **`AppContainer(this)`** → `this` = bu Application nesnesi. `Application` aynı zamanda bir `Context` olduğu için veritabanı için gereken context'i böyle veriyoruz.

### 9.2 `AndroidManifest.xml`

```xml
<application
    android:name=".SmartExpenseApplication"
    ...>
```
**Bu satır olmazsa** Android kendi standart `Application` sınıfını kullanır, bizim `SmartExpenseApplication`'ımız hiç oluşmaz. Sonra `HomeViewModel.Factory` içindeki `as SmartExpenseApplication` dönüşümü uygulamayı **çökertir** (`ClassCastException`).
`.SmartExpenseApplication` başındaki nokta = paket adının kısaltması (`com.eren.smartexpense.SmartExpenseApplication`).

### 9.3 `AppContainer.kt`

```kotlin
class AppContainer(context: Context) {

    private val database: ExpenseDatabase by lazy {
        ExpenseDatabase.getDatabase(context)
    }

    val expenseRepository: ExpenseRepository by lazy {
        ExpenseRepository(database.expenseDao())
    }
}
```

- **Container (kap)** = uygulamanın "parça deposu". Kim neye ihtiyaç duyuyorsa buradan alır. "Kim kimi oluşturuyor?" sorusunun cevabı tek yerde durur.
- **`by lazy { ... }`** → süslü parantezin içi, değişkene **ilk erişildiğinde** bir kez çalışır; sonuç saklanır, sonraki erişimlerde aynı nesne verilir. Böylece:
  - Uygulama açılırken veritabanı hemen açılmaz (açılış hızlanır).
  - Kaç kez `container.expenseRepository` dersen de hep **aynı** Repository gelir.
- **`private val database`** → veritabanını dışarı açmıyoruz. Dışarıdakiler sadece Repository'yi görüyor (katman kuralı: ViewModel veritabanına doğrudan dokunmasın).

> **İleri not:** Büyük projelerde bu "container" işini **Hilt** adlı bir kütüphane otomatik yapar. Biz önce elle yaparak mantığını öğreniyoruz. Hilt'e geçince yapacağı şey tam olarak bu.

---

## 10. Adım 8 — ViewModel'i Room'a bağlamak

**Çalıştığımız dosya:** `app/src/main/java/com/eren/smartexpense/ui/home/HomeViewModel.kt`
**Commit:** `864ab5f HomeViewModel Room'a bağlandı, boş liste mesajı ve DAO testi eklendi`

### Önce / sonra

**ÖNCE** (liste ViewModel'in elindeydi, kendisi değiştiriyordu):
```kotlin
class HomeViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState(SampleData.expenses, ...))
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    fun addExpense(expense: Expense) {
        _uiState.update { current ->
            val nextId = (current.expenses.maxOfOrNull { it.id } ?: 0L) + 1
            ...
        }
    }
}
```

**SONRA** (liste veritabanının elinde; ViewModel sadece dinliyor ve iletiyor):
```kotlin
class HomeViewModel(private val repository: ExpenseRepository) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = repository.expenses
        .map { expenses ->
            HomeUiState(
                expenses = expenses,
                totalInKurus = expenses.sumOf { it.amountInKurus },
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState(),
        )

    fun addExpense(expense: Expense) {
        viewModelScope.launch {
            repository.addExpense(expense)
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as SmartExpenseApplication
                HomeViewModel(application.container.expenseRepository)
            }
        }
    }
}
```

### En önemli fikir: "Tek doğruluk kaynağı"
Önce verinin sahibi ViewModel'di. Artık **verinin sahibi veritabanı**. ViewModel listeyi elle değiştirmiyor (`MutableStateFlow`, `update`, `nextId` gitti). Akış şöyle:

```
addExpense → veritabanına yaz → Room "tablo değişti" der → getAll() yeni listeyi gönderir → map → uiState → ekran
```
Ekranın gördüğü liste her zaman veritabanındakinin aynısı. İkisinin birbirinden farklı olma ihtimali yok.

### `uiState` parça parça
1. **`repository.expenses`** → `Flow<List<Expense>>` (Room'dan gelen canlı akış).
2. **`.map { expenses -> HomeUiState(...) }`** → akıştan gelen **her** yeni liste için bir `HomeUiState` paketi yap. Toplam (`sumOf`) burada hesaplanıyor; ekran hesap yapmıyor (bu kural değişmedi).
   Sonuç: `Flow<HomeUiState>`.
3. **`.stateIn(...)`** → `Flow`'u `StateFlow`'a çevir. Neden gerekli?
   - `StateFlow`'un her zaman bir **şu anki değeri** vardır. Compose bir ekran çizerken "şu an ne göstereyim?" sorusuna hemen cevap ister.
   - Birden fazla dinleyici aynı sorguyu paylaşır (her dinleyici için ayrı veritabanı sorgusu açılmaz).
   - Üç parametresi:
     - **`scope = viewModelScope`** → akışı ViewModel'in coroutine alanında çalıştır. ViewModel silinince (uygulamadan çıkınca) dinleme de durur.
     - **`started = SharingStarted.WhileSubscribed(5_000)`** → "biri dinlediği sürece veritabanını dinle; son dinleyici gidince 5 saniye bekle, sonra dur." Telefon yan çevrilirken ekran yaklaşık 1 saniye dinlemeyi bırakır; 5 saniyelik bekleme sayesinde sorgu boşuna kapanıp açılmaz. Uygulama arka plana atılınca da 5 sn sonra veritabanı dinlemesi durur (pil tasarrufu).
     - **`initialValue = HomeUiState()`** → veritabanından ilk liste gelene kadar (birkaç milisaniye) gösterilecek boş paket.

### `addExpense` parça parça
- **`viewModelScope.launch { ... }`** → yeni bir coroutine başlat. `repository.addExpense` `suspend` olduğu için normal bir fonksiyondan doğrudan çağrılamaz; bir coroutine içinde olmak gerekir. `launch` "başlat ve bekleme, devam et" demek: `addExpense` hemen biter, kayıt arka planda olur.
- `id = 0` ile gelen harcamaya Room numara verir (`autoGenerate`). `nextId` hesabına artık gerek yok.
- Listeyle hiç uğraşmıyoruz. Yazma bitince Room `getAll()` akışından yeni listeyi kendisi gönderiyor.

### `Factory` — neden gerekli?
`MainActivity`'deki `viewModel()` fonksiyonu ViewModel'i **kendisi** oluşturur. Parametresiz ViewModel'i oluşturmayı bilir (`HomeViewModel()`), ama `HomeViewModel(repository)` için repository'yi nereden bulacağını bilmez. Factory bu tarifi veriyor:

- **`viewModelFactory { initializer { ... } }`** → tarif yazmanın kısa yolu (lifecycle kütüphanesinden).
- **`initializer { ... }`** içi ViewModel **ilk kez** istendiğinde çalışır. Telefon yan çevrilince çalışmaz, çünkü eski ViewModel geri verilir.
- **`this[APPLICATION_KEY]`** → çalışan uygulamanın `Application` nesnesi (Android bunu Factory'ye veriyor).
- **`as SmartExpenseApplication`** → "bu bizim sınıfımız" diye tipini belirtiyoruz. Manifest'teki `android:name` sayesinde gerçekten öyle.
- **`application.container.expenseRepository`** → AppContainer'daki tek Repository.
- **`companion object`** → `HomeViewModel.Factory` diye nesne oluşturmadan ulaşabilmek için.

---

## 11. Adım 9 — MainActivity ve ekranlar

**Commit:** `864ab5f`

### `MainActivity.kt`
Tek gerçek değişiklik:
```kotlin
// Önce:
val homeViewModel: HomeViewModel = viewModel()
// Sonra:
val homeViewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory)
```
Geri kalan her şey (NavHost, `collectAsStateWithLifecycle`, `onSave` → `homeViewModel.addExpense(expense)` → `popBackStack()`) **aynı kaldı**. Katmanlı mimarinin faydası bu: veri kaynağı tamamen değişti ama ekran tarafı neredeyse hiç değişmedi.

### `HomeScreen.kt` + `strings.xml`
Room'dan önce uygulama hep 6 sahte harcamayla açılıyordu. Artık ilk açılışta veritabanı **boş**. Boş ekran "bozuk mu?" düşündürmesin diye:
```kotlin
if (uiState.expenses.isEmpty()) {
    item {
        Text(text = stringResource(R.string.home_empty_list), ...)
    }
}
```
`strings.xml`: `home_empty_list` = "Henüz harcama yok. Eklemek için sağ alttaki + butonuna dokun."
Ayrıca boş durumu tasarımda görmek için `HomeScreenEmptyPreview` eklendi.

### `SampleData.kt`
Artık uygulamada kullanılmıyor, **sadece Preview** için duruyor. Preview bilgisayarda (Android Studio'da) çizilir, telefonda çalışmaz. Bu yüzden veritabanına ulaşamaz ve gösterecek bir listeye ihtiyacı vardır.

### `AddExpenseScreen.kt`
Kod değişmedi; sadece `id = 0` yanındaki yorum güncellendi: numarayı artık Room veriyor.

---

## 12. Baştan sona 3 senaryo

Bu bölümü yavaş oku. Her satır "hangi dosyada, ne oluyor".

### Senaryo A — Uygulama ilk kez açılıyor (veritabanı yok)

```
 1. [Android]                   Simgeye dokunuldu. Manifest okunur.
 2. [AndroidManifest.xml]       android:name=".SmartExpenseApplication" → bu sınıftan nesne oluşturulur
 3. [SmartExpenseApplication]   onCreate() → container = AppContainer(this)
 4. [AppContainer]              Nesne oluşur. database ve expenseRepository by lazy → HENÜZ hiçbir şey açılmaz
 5. [AndroidManifest.xml]       LAUNCHER intent-filter → MainActivity başlatılır
 6. [MainActivity]              onCreate() → setContent { }
 7. [MainActivity]              viewModel(factory = HomeViewModel.Factory)
 8. [HomeViewModel.Factory]     initializer çalışır → this[APPLICATION_KEY] as SmartExpenseApplication
 9. [AppContainer]              container.expenseRepository'ye İLK erişim → lazy bloğu çalışır:
                                  → database'e ilk erişim → ExpenseDatabase.getDatabase(context)
10. [ExpenseDatabase]           instance == null → Room.databaseBuilder(...).build() → instance'a kaydedilir
                                  → ExpenseRepository(database.expenseDao())
11. [ExpenseRepository]         expenses = dao.getAll()  (henüz sorgu çalışmadı, sadece Flow hazır)
12. [HomeViewModel]             HomeViewModel(repository) oluşur → uiState tanımlanır (stateIn)
13. [MainActivity]              homeViewModel.uiState.collectAsStateWithLifecycle() → İLK DİNLEYİCİ geldi
14. [HomeViewModel]             WhileSubscribed: dinleyici var → akış başlar. O ana kadar ekran initialValue
                                (boş HomeUiState) görür
15. [Room / ExpenseDao_Impl]    smart_expense.db dosyası yok → oluşturulur → CREATE TABLE expenses (...)
                                → SELECT * FROM expenses ORDER BY date DESC, id DESC → boş liste []
16. [HomeViewModel]             map → HomeUiState(expenses = [], totalInKurus = 0) → uiState güncellenir
17. [MainActivity]              uiState değişti → NavHost → composable("home") → HomeScreen(uiState)
18. [HomeScreen]                Toplam ₺0,00 + "Henüz harcama yok. Eklemek için ..." yazısı
```

### Senaryo B — Harcama ekleniyor ("Kahve", 75,50, Market)

```
 1. [MainActivity]          "+" FAB onClick → navController.navigate("add_expense")
 2. [AddExpenseScreen]      Form çizilir. Kullanıcı yazar (rememberSaveable), Formatters.parseAmountToKurus("75,50") = 7550
 3. [AddExpenseScreen]      "Kaydet" → onSave(Expense(id = 0, storeName = "Kahve", amountInKurus = 7550,
                            date = LocalDate.now(), category = GROCERY))
 4. [MainActivity]          onSave lambdası → homeViewModel.addExpense(expense) → navController.popBackStack()
 5. [HomeViewModel]         addExpense → viewModelScope.launch { repository.addExpense(expense) }
                            (launch hemen döner; popBackStack ile ana sayfaya dönülür)
 6. [ExpenseRepository]     addExpense → dao.insert(expense)   (suspend: arka planda)
 7. [ExpenseDao_Impl]       Room'un arka plan iş parçacığında:
                            → date için Converters.fromDate(2026-12-02) = "2026-12-02"
                            → category enum → "GROCERY"
                            → INSERT INTO expenses (id, storeName, ...) VALUES (0→otomatik, 'Kahve', 7550, '2026-12-02', 'GROCERY', NULL)
                            → yeni id = 1
 8. [Room]                  "expenses tablosu değişti" → bu tabloyu izleyen getAll() sorgusu YENİDEN çalışır
 9. [ExpenseDao_Impl]       SELECT ... → satır okunur → Converters.toDate("2026-12-02") → Expense(id=1, ...)
                            → Flow'dan yeni liste gönderilir: [Kahve]
10. [HomeViewModel]         map → HomeUiState([Kahve], 7550) → uiState
11. [MainActivity]          collectAsStateWithLifecycle yeni değeri alır → yeniden çizim
12. [HomeScreen]            Toplam ₺75,50 · "Kahve — Market · 2 Aralık — ₺75,50"
```

> Fark ettin mi? 5. adımdan sonra **hiçbir kodumuz "listeyi güncelle" demiyor**. Güncellemeyi Room'un `Flow`'u tetikliyor.

### Senaryo C — Uygulama kapatılıp tekrar açılıyor

```
1. [Android]     Uygulama öldürüldü: RAM'deki her şey (Application, AppContainer, ViewModel, uiState) silindi.
                 Diskteki smart_expense.db dosyası DURUYOR.
2. Senaryo A'nın 1–14. adımları aynen tekrar eder.
3. [Room]        15. adımda dosya VAR → tablo oluşturulmaz → SELECT → [Kahve] gelir
4. [HomeScreen]  Kahve ₺75,50 görünür.
```
Emülatörde bunu doğruladık: "Kahve" ekle → force-stop → aç → Kahve orada. Sonra "Otobus" ekle → yan çevir → force-stop → aç → ikisi de orada, toplam ₺95,50.

### Senaryo D (bonus) — Telefon yan çevriliyor
```
MainActivity yıkılır ve yeniden kurulur
  → viewModel(factory = ...) → ESKİ HomeViewModel geri verilir (Factory'nin initializer'ı ÇALIŞMAZ)
  → collectAsStateWithLifecycle: ~1 sn dinleyici yok → WhileSubscribed(5_000) sayesinde akış durmaz
  → uiState zaten son değeri tutuyor → ekran hemen dolu çizilir (veritabanına tekrar sorulmaz)
```

---

## 13. Testler

### 13.1 Birim testi — `app/src/test/java/com/eren/smartexpense/data/local/ConvertersTest.kt`
Bilgisayarda çalışır (Android gerekmez), çok hızlıdır.
- `tarih yıl-ay-gün yazısına çevrilir` → `fromDate(2026-12-02) == "2026-12-02"`
- `yazı tekrar tarihe çevrilir` → `toDate("2026-12-02") == 2026-12-02`
- `gidip geri gelen tarih değişmez` → artık yıl `2024-02-29` ile gidiş-dönüş

Çalıştırma: `./gradlew test` ya da Android Studio'da sınıf adının yanındaki yeşil ▶.

### 13.2 Cihaz testi — `app/src/androidTest/java/com/eren/smartexpense/data/local/ExpenseDaoTest.kt`
Room, Android'in SQLite'ını kullandığı için bu test **emülatörde** çalışır.

```kotlin
@Before
fun createDatabase() {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    database = Room.inMemoryDatabaseBuilder(context, ExpenseDatabase::class.java).build()
    dao = database.expenseDao()
}

@After
fun closeDatabase() { database.close() }
```
- **`@Before` / `@After`** → her testten önce/sonra çalışır. Her test temiz bir veritabanıyla başlar.
- **`inMemoryDatabaseBuilder`** → dosyaya değil **RAM'e** yazan veritabanı. Hızlıdır ve telefondaki gerçek `smart_expense.db`'ye dokunmaz.
- **`runBlocking { ... }`** → test fonksiyonu normal bir fonksiyon; içinde `suspend` çağırabilmek için bir coroutine başlatır ve bitmesini bekler. **Sadece testte** kullanılır (uygulamada ekranı dondurur).
- **`dao.getAll().first()`** → canlı akıştan ilk listeyi al ve dinlemeyi bırak.

Üç test:
1. `eklenen_harcama_geri_okunur` → ekle, oku, `expense.copy(id = newId)` ile **birebir aynı** mı (tarih çevirici dahil)?
2. `her_harcamaya_farkli_id_verilir` → aynı harcamayı iki kez ekle; id'ler farklı mı (`autoGenerate`)?
3. `liste_en_yeni_tarih_ustte_gelir` → 30 Kasım, 2 Aralık, 1 Aralık ekle; sonuç `["Yeni", "Orta", "Eski"]` mi (`ORDER BY`)?

Çalıştırma (emülatör açıkken):
- Android Studio: `ExpenseDaoTest` dosyasını aç → sınıf adının yanındaki yeşil ▶ → Run.
- Komut satırı: `./gradlew connectedDebugAndroidTest`

> **Not:** Bu oturumda `connectedDebugAndroidTest` komutu, test aracının internetten (Maven Central) indirmesi gereken bir dosyayı indiremediği için çalışmadı (ağ sorunu, kod sorunu değil). Testleri `adb shell am instrument ...` ile doğrudan emülatörde çalıştırdık: **OK (3 tests)**. Android Studio'dan yeşil ▶ ile çalıştırırsan internet bağlantısı varsa normal çalışır.

### Sonuçlar (2 Aralık 2026)
| Test | Sonuç |
|---|---|
| FormattersTest (6) | ✅ |
| ConvertersTest (3) | ✅ |
| ExampleUnitTest (1) | ✅ |
| ExpenseDaoTest (3, emülatör) | ✅ |
| Elle: ekle → force-stop → aç | ✅ veri duruyor |
| Elle: yan çevir | ✅ liste ve toplam duruyor |

---

## 14. KSP'nin ürettiği gizli kodlar

"İçini KSP yazıyor" dedik. Görmek istersen (derledikten sonra):

```
app/build/generated/ksp/debug/kotlin/com/eren/smartexpense/data/local/
    ExpenseDao_Impl.kt
    ExpenseDatabase_Impl.kt
```
Android Studio'da sol paneli **Project** görünümüne alıp `app/build/generated/ksp/...` klasörüne gidebilirsin.

- **`ExpenseDatabase_Impl`** → `CREATE TABLE IF NOT EXISTS expenses (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, storeName TEXT NOT NULL, ...)` gibi SQL'ler ve `expenseDao()`'nun gövdesi (`ExpenseDao_Impl` nesnesi döndürür).
- **`ExpenseDao_Impl`** → `insert` için `INSERT INTO expenses ...`, `getAll` için sorgu + "expenses tablosu değişince tekrar çalıştır" ayarı, her satırı okuyup `Expense(...)` oluşturan kod ve `Converters` çağrıları.

**Bu dosyalara elle dokunma**: her derlemede silinip yeniden üretilirler. `build/` klasörü zaten `.gitignore`'da.

---

## 15. Sık yapılan hatalar

| Hata mesajı (özet) | Sebebi | Çözüm |
|---|---|---|
| `Cannot figure out how to save this field into database` | Room bir alanın tipini tanımıyor (ör. `LocalDate`) | `@TypeConverter` yaz + `@TypeConverters(...)` ile veritabanına tanıt |
| `There is a problem with the query: no such table: ...` | `@Query`'de tablo adı yanlış | `@Entity(tableName = ...)` ile aynı adı yaz |
| `Cannot access database on the main thread` | DAO fonksiyonu `suspend` değil ve ana iş parçacığından çağrıldı | DAO'da `suspend` ya da `Flow` kullan; `viewModelScope.launch` içinden çağır |
| `Room cannot verify the data integrity... changed schema but forgot to update the version number` | `Expense`'e alan ekledin/çıkardın ama telefonda eski tablo var | Geliştirmede: uygulamayı emülatörden sil, tekrar kur. Yayından sonra: `version`'ı artır + migration yaz |
| `ClassCastException: android.app.Application cannot be cast to SmartExpenseApplication` | Manifest'te `android:name=".SmartExpenseApplication"` yok | Manifest'e ekle |
| `Cannot create an instance of class HomeViewModel` | `viewModel()`'e `factory` verilmedi | `viewModel(factory = HomeViewModel.Factory)` |
| `Plugin [id: 'com.google.devtools.ksp'] was not found` | Gradle eklentiyi indiremedi (ağ/önbellek) | İnterneti kontrol et; `./gradlew help --refresh-dependencies` |
| Android Studio'da kırmızı ama derleme çalışıyor | Gradle Sync yapılmadı | Sağ üstte **Sync Now** |

---

## 16. Kendini dene

Önce kendin dene, takılırsan dosyalardaki yorumlara bak. (Bunları `room` dalında değil, yeni bir dalda yapman iyi olur.)

1. **Kolay — sorguyu oku:** `ExpenseDao.kt`'deki `ORDER BY date DESC, id DESC` satırını `ORDER BY amountInKurus DESC` yap. Uygulamayı çalıştır. Liste neye göre sıralandı? Sonra eski hâline döndür.
2. **Orta — yeni sorgu:** `ExpenseDao`'ya toplamı veritabanına hesaplatan bir fonksiyon ekle:
   ```kotlin
   @Query("SELECT SUM(amountInKurus) FROM expenses")
   fun getTotal(): Flow<Long?>
   ```
   Neden `Long?` (sonunda `?`)? İpucu: tablo boşken `SUM` ne döndürür?
3. **Orta — silme:** `ExpenseDao`'ya `@Delete suspend fun delete(expense: Expense)` ekle → `ExpenseRepository`'ye `deleteExpense` → `HomeViewModel`'e `deleteExpense` (`viewModelScope.launch` ile). Ekrana dokunmadan önce bunu `ExpenseDaoTest`'e bir testle dene.
4. **Zor — kategoriye göre filtre:** `@Query("SELECT * FROM expenses WHERE category = :category")` — `:category` parametre demek. Fonksiyonun imzasını sen yaz.
5. **Düşünme sorusu:** `HomeViewModel`'de `stateIn` yerine `MutableStateFlow` kullanıp her `addExpense`'ten sonra listeyi elle güncelleseydik ne gibi bir sorun çıkabilirdi? (İpucu: "tek doğruluk kaynağı".)

---

## 17. Git commit'ler

Hepsi `room` dalında (`main`'e henüz birleştirilmedi, GitHub'a henüz gönderilmedi):

```
864ab5f HomeViewModel Room'a bağlandı, boş liste mesajı ve DAO testi eklendi
110a992 ExpenseRepository, AppContainer ve SmartExpenseApplication eklendi
e70fb9a ExpenseDao ve ExpenseDatabase eklendi
6bee8de Expense Room tablosu oldu, tarih çevirici ve testleri eklendi   ← sen yaptın
b96ee2b Room 2.8.5 ve KSP 2.3.14 eklendi
00a1498 MainActivity'deki setContentx yazım hatası düzeltildi           ← main burada
```
(+ bu rehber ve ARCHITECTURE.md güncellemesinin commit'i)

Her commit'i tek tek incelemek için: `git show e70fb9a` (çıkmak için `q`).
Sıradaki Git dersi (G4): `room` dalını `main`'e birleştirmek (`git switch main` → `git merge room`) ve GitHub'a göndermek (`git push`).
