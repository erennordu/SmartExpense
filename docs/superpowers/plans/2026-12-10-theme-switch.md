# Uygulama içi tema seçimi: uygulama planı

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Kullanıcı ana sayfadaki dişliden açık, koyu ya da "telefonun ayarı" temasını seçebilsin. Seçim kalıcı olsun.

**Architecture:**
- Seçim, `SettingsRepository`'deki DataStore'da `ThemeMode` olarak saklanır.
- MainActivity seçimi okuyup `SmartExpenseTheme(darkTheme = …)` içine ve sistem çubuklarının stiline uygular.
- Dişli, `LanguageDialog` ile aynı tarzdaki yeni `SettingsDialog` ve `ThemeDialog` pencerelerini açar.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, DataStore Preferences, JUnit4, Compose UI Test.

**Spec:** `docs/superpowers/specs/2026-12-10-theme-switch-design.md`

## Global Constraints
- **Renkler:** Theme.kt'deki HCI renkleri değişmez. Yeni renk ya da yeni ekran tasarımı eklenmez.
- **Metinler:** Kullanıcıya görünen her metin hem `res/values/` (TR) hem de `res/values-en/` (EN) içinde olur. Koda gömülü metin yazılmaz.
- **Kod dili:** Tanımlayıcılar İngilizce. Her yeni dosyanın başında Türkçe açıklama bloğu olur: Ne yapar / Ne işe yarar / Kullandığı dosyalar / Bu dosyayı kullananlar.
- **Varsayılan:** `SYSTEM`. Kayıtta bilinmeyen ya da boş bir değer varsa `SYSTEM` sayılır.
- **DataStore anahtarı:** `"theme_mode"`. Değer, enum'un adı (`name`) olarak yazı tipinde saklanır.
- **Ayarlar okunurken:** `settings` henüz `null` ise tema telefona uyar (`isSystemInDarkTheme()`).
- **Dokunulmayacaklar:** `settings.gradle.kts`, `web/`, `.claude/`, `docs/EDIT-GUIDE.md`. Bunlar değişmez ve commit edilmez.
- **Emülatör:** Uygulama silinmez, `pm clear` çalıştırılmaz. Mevcut harcamalar korunur (toplam ₺324,00).
- **Dal ve commit:** Çalışma `theme-switch` dalında yapılır. Commit mesajları şu satırla biter: `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **Komutlar:** Önce `export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"`.
  - Birim testleri: `./gradlew testDebugUnitTest`
  - Tam kontrol: `./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest lintDebug installDebug installDebugAndroidTest`
  - Cihaz testleri: `adb shell am instrument -w com.eren.smartexpense.test/androidx.test.runner.AndroidJUnitRunner`
  - adb'nin yeri: `"$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe"`

## Review Focus
1. **Telefon ile uygulama farklı moddayken sistem çubukları:** Telefon açık modda ve uygulamada Koyu seçiliyse (ya da tersi), saat ve pil ikonları arka planda okunabilir kalmalı. Bunu Task 3'teki emülatör kontrolü yakalar.
2. **Kayıtta bozuk ya da eski bir değer:** Örneğin `"dark"` (küçük harf) ya da `"BLUE"` yazılıysa uygulama çökmemeli, SYSTEM sayılmalı. Bunu Task 1'deki `themeModeFromStored` testleri yakalar.
3. **Dil değişince Activity yeniden kurulur:** Tema seçimi bundan sonra da korunmalı, çünkü DataStore'dan tekrar okunuyor. Bunu Task 3'teki emülatör kontrolü yakalar.
4. **Zaten seçili olan seçeneğe dokunmak:** Pencere kapanmalı, hiçbir şey bozulmamalı. Bunu Task 2'deki `ThemeDialog` testi yakalar (seçili satıra tıklayınca `onSelect` yine o değerle çağrılır).
5. **Ekran döndürme sırasında açık pencere:** Pencereyi açık tutan durumlar `rememberSaveable` ile tutulmalı, böylece döndürünce pencere kaybolmaz. Bunu Task 3 kod incelemesi ve emülatör kontrolü yakalar.

---

### Task 1: ThemeMode, kaydetme ve okuma

**Files:**
- Create: `app/src/main/java/com/eren/smartexpense/data/settings/ThemeMode.kt`
- Modify: `app/src/main/java/com/eren/smartexpense/data/settings/SettingsRepository.kt`
  - `AppSettings` içine `themeMode` alanı
  - `Keys` içine `THEME_MODE` anahtarı
  - `settings` akışındaki `map`
  - yeni `setThemeMode` fonksiyonu
- Modify: `app/src/main/java/com/eren/smartexpense/MainViewModel.kt` (yeni `setThemeMode`)
- Test: `app/src/test/java/com/eren/smartexpense/data/settings/ThemeModeTest.kt`

**Interfaces:**
- Produces:
  - `enum class ThemeMode { SYSTEM, LIGHT, DARK }`
  - `fun themeModeFromStored(value: String?): ThemeMode`
  - `fun ThemeMode.isDark(systemIsDark: Boolean): Boolean`
  - `AppSettings.themeMode: ThemeMode` (varsayılanı `ThemeMode.SYSTEM`)
  - `suspend fun SettingsRepository.setThemeMode(mode: ThemeMode)`
  - `fun MainViewModel.setThemeMode(mode: ThemeMode)` (`viewModelScope.launch` içinde çağırır; `setCameraIntroSeen` ile aynı kalıp)

- [ ] **Step 0:** `main`'den `theme-switch` dalını aç. Spec ve plan dosyalarını commit et: `docs: tema seçimi tasarımı ve planı`.
- [ ] **Step 1: Önce başarısız olacak testleri yaz.** `ThemeModeTest`:
  - `themeModeFromStored("LIGHT") == LIGHT`
  - `themeModeFromStored("DARK") == DARK`
  - `themeModeFromStored("SYSTEM") == SYSTEM`
  - `themeModeFromStored(null) == SYSTEM`
  - `themeModeFromStored("") == SYSTEM`
  - `themeModeFromStored("dark") == SYSTEM` (büyük-küçük harf eşleşmesi kesin olmalı)
  - `themeModeFromStored("BLUE") == SYSTEM`
  - `SYSTEM.isDark(true) == true`, `SYSTEM.isDark(false) == false`
  - `LIGHT.isDark(true) == false`
  - `DARK.isDark(false) == true`
- [ ] **Step 2: Testi çalıştır ve kırmızı olduğunu gör.** `./gradlew testDebugUnitTest --tests "*ThemeModeTest*"`. Beklenen: FAIL, çünkü fonksiyonlar henüz yok (derleme hatası).
- [ ] **Step 3: ThemeMode.kt'yi yaz.** Bu dosyayla `themeModeFromStored` (`entries.firstOrNull { it.name == value } ?: SYSTEM`) ve `isDark` gelir.
- [ ] **Step 4: Testi tekrar çalıştır.** Beklenen: PASS.
- [ ] **Step 5: SettingsRepository ve MainViewModel'i güncelle.** Anahtar şöyle: `stringPreferencesKey("theme_mode")`. `map` içinde `themeMode = themeModeFromStored(prefs[Keys.THEME_MODE])` yazılır. `setThemeMode` ise `prefs[Keys.THEME_MODE] = mode.name` yazar. MainViewModel'e `setThemeMode` eklenir. Dosya başlarındaki Türkçe açıklama blokları da güncellenir.
- [ ] **Step 6:** `./gradlew testDebugUnitTest assembleDebug` çalıştır. Beklenen: BUILD SUCCESSFUL, bütün birim testleri yeşil.
- [ ] **Step 7: Commit.** Mesaj: `Tema seçimi: ThemeMode ve ayarlarda saklama`.

### Task 2: Ayarlar ve Görünüm pencereleri

**Files:**
- Create: `app/src/main/java/com/eren/smartexpense/ui/settings/ThemeDialog.kt`
- Create: `app/src/main/java/com/eren/smartexpense/ui/settings/SettingsDialog.kt`
- Modify: `app/src/main/java/com/eren/smartexpense/ui/language/LanguageDialog.kt`
  - `LanguageOption.labelRes()` görünürlüğü `private` iken `internal` olur. Sebebi: SettingsDialog'daki Dil satırı da bu fonksiyonu kullanacak.
- Modify: `app/src/main/res/values/strings.xml` ve `app/src/main/res/values-en/strings.xml`
- Test:
  - `app/src/androidTest/java/com/eren/smartexpense/ui/settings/ThemeDialogTest.kt`
  - `app/src/androidTest/java/com/eren/smartexpense/ui/settings/SettingsDialogTest.kt`

**Interfaces:**
- Consumes: `ThemeMode` (Task 1), `LanguageOption`, `labelRes()`
- Produces:
  - `@Composable fun ThemeDialog(current: ThemeMode, onSelect: (ThemeMode) -> Unit, onDismiss: () -> Unit)`
  - `@Composable fun SettingsDialog(currentLanguage: LanguageOption, currentTheme: ThemeMode, onOpenLanguage: () -> Unit, onOpenTheme: () -> Unit, onDismiss: () -> Unit)`

**Metinler (TR / EN):**

| Anahtar | TR | EN |
|---|---|---|
| `settings_dialog_title` | Ayarlar | Settings |
| `settings_dialog_close` | Kapat | Close |
| `theme_dialog_title` | Görünüm | Appearance |
| `theme_option_system` | Telefonun ayarı | Phone setting |
| `theme_option_light` | Açık | Light |
| `theme_option_dark` | Koyu | Dark |

Dil satırının başlığı için mevcut `language_dialog_title` kullanılır. ThemeDialog'daki İptal düğmesi için de mevcut `language_dialog_cancel` kullanılır.

**Görünüm:**
- **ThemeDialog:** `LanguageDialog` ile birebir aynı yapıda. `AlertDialog` içinde üç satır olur; her satır `selectable` + `Role.RadioButton`, satırdaki `RadioButton`'un kendi `onClick`'i `null`. Tek düğme olan "İptal" `confirmButton` yuvasına konur.
- **SettingsDialog:** `AlertDialog` içinde iki tıklanabilir satır olur. Solda başlık (Dil / Görünüm) durur, sağda o anki seçim `onSurfaceVariant` renginde yazar. Tek düğme "Kapat" `confirmButton` yuvasına konur.

- [ ] **Step 1: Önce başarısız olacak testleri yaz.** İki test dosyası da `LanguageDialogTest` gibi kurulur: `createAndroidComposeRule<ComponentActivity>()`, metinler `composeRule.activity`'den okunur.
  - **ThemeDialogTest:**
    - `shows_three_options_with_current_selected`: current = DARK iken Koyu satırı seçili, Açık ve Telefonun ayarı satırları seçili değil.
    - `clicking_option_reports_it`: Açık'a tıklayınca `onSelect(LIGHT)` çağrılır.
    - `clicking_current_option_reports_it`: Koyu seçiliyken Koyu'ya tıklayınca `onSelect(DARK)` çağrılır.
    - `cancel_dismisses`: İptal'e basınca `onDismiss` çağrılır.
  - **SettingsDialogTest:**
    - `shows_rows_with_current_values`: currentLanguage = TURKISH, currentTheme = DARK iken "Dil", "Türkçe", "Görünüm" ve "Koyu" metinleri ekranda görünür.
    - `language_row_opens_language`: Dil satırına tıklayınca `onOpenLanguage` çağrılır.
    - `theme_row_opens_theme`: Görünüm satırına tıklayınca `onOpenTheme` çağrılır.
    - `close_dismisses`: Kapat'a basınca `onDismiss` çağrılır.
- [ ] **Step 2:** `./gradlew assembleDebugAndroidTest` çalıştır. Beklenen: FAIL, çünkü `ThemeDialog` ve `SettingsDialog` henüz yok (derleme hatası).
- [ ] **Step 3:** Metinleri ve iki pencere dosyasını yaz. `labelRes`'i `internal` yap.
- [ ] **Step 4:** Tam kontrol komutunu ve cihaz testlerini çalıştır. Beklenen:
  - Lint 0 hata: `grep -c 'severity="Error"' app/build/reports/lint-results-debug.xml` komutu `0` vermeli.
  - Cihaz testlerinin sonunda `OK`, yeni 8 test dahil.
- [ ] **Step 5: Commit.** Mesaj: `Tema seçimi: Ayarlar ve Görünüm pencereleri`.

### Task 3: MainActivity'ye bağlama, sistem çubukları, emülatörde deneme

**Files:**
- Modify: `app/src/main/java/com/eren/smartexpense/MainActivity.kt`
  - Bugün `enableEdgeToEdge()` satır 312'de, `SmartExpenseTheme {` satır 498'de.
  - `showLanguageDialog` satır 360'ta tanımlı; dişli satır 555'te; dil penceresi satır 726 civarında açılıyor.
  - Dosyanın başındaki Türkçe açıklama bloğu da güncellenir.
- Modify: `docs/ARCHITECTURE.md`. Varsa tema ve ayarlar bölümüne iki satır eklenir.

**Interfaces:**
- Consumes:
  - Task 1: `ThemeMode.isDark`, `AppSettings.themeMode`, `MainViewModel.setThemeMode`
  - Task 2: `SettingsDialog`, `ThemeDialog`

- [ ] **Step 1: Temayı seçime bağla.** `setContent` içinde şu hesaplanır:
  `val darkTheme = (settings?.themeMode ?: ThemeMode.SYSTEM).isDark(isSystemInDarkTheme())`
  Sonra `SmartExpenseTheme(darkTheme = darkTheme)` olarak verilir.
- [ ] **Step 2: Sistem çubuklarını seçime uydur.** `DisposableEffect(darkTheme)` içinde `enableEdgeToEdge` çağrılır. Hem `statusBarStyle` hem de `navigationBarStyle` için şu kullanılır:
  `SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme }`
  Burada `Color`, `android.graphics.Color`'dur. `onCreate` içindeki ilk `enableEdgeToEdge()` çağrısı yerinde kalır.
- [ ] **Step 3: Pencereleri bağla.**
  - Yeni durumlar `showSettingsDialog` ve `showThemeDialog` olur. İkisi de `rememberSaveable { mutableStateOf(false) }` ile tutulur.
  - Dişliye basınca (`onOpenSettings`) `showSettingsDialog = true` yapılır.
  - **SettingsDialog'dan:**
    - Dil satırı: Ayarlar penceresi kapanır, `showLanguageDialog = true` olur.
    - Görünüm satırı: Ayarlar penceresi kapanır, `showThemeDialog = true` olur.
  - **ThemeDialog'dan:**
    - Bir seçenek seçilince pencere kapanır. Seçilen, şu ankinden farklıysa `mainViewModel.setThemeMode(mode)` çağrılır.
    - İptal'e basınca sadece pencere kapanır.
  - SettingsDialog'a verilen değerler:
    - `currentLanguage`: dil penceresindekiyle aynı ifade, yani `languageOptionFromTags(AppCompatDelegate.getApplicationLocales().toLanguageTags())`.
    - `currentTheme`: `settings?.themeMode ?: ThemeMode.SYSTEM`.
- [ ] **Step 4:** Tam kontrolü ve cihaz testlerini çalıştır. Beklenen: GRADLE=0, lint 0 hata, cihaz testlerinde `OK`.
- [ ] **Step 5: Emülatörde dene.** Telefon koyu modda (`adb shell cmd uimode night yes`) iken:
  - Dişli → Görünüm → **Açık**. Bütün ekranlar açık temaya geçer, saat ve pil ikonları koyu renkte ve okunur durumda.
  - Uygulamayı kapatıp tekrar aç (`am force-stop` sonra başlat). Tema hâlâ Açık.
  - Dişli → Dil → English. Tema hâlâ Açık. Sonra dili Türkçe'ye geri al.
  - Görünüm penceresi açıkken ekranı döndür. Pencere açık kalır. Sonra döndürmeyi geri al (`user_rotation 0`).
  - **Koyu**'yu seç. Bütün ekranlar koyu temaya geçer.
  - **Telefonun ayarı**'nı seç, sonra telefonu açık moda al (`night no`). Uygulama açık temaya geçer. Sonra `night yes` ile telefonu koyu moda geri al.
  - Her durumun ekran görüntüsünü al. Toplam hâlâ ₺324,00 olmalı.
  - Son durum: Görünüm "Telefonun ayarı" ve telefon koyu modda.
- [ ] **Step 6: Commit.** Mesaj: `Tema seçimi: dişliden Ayarlar → Görünüm, sistem çubukları temaya uyuyor`.
- [ ] **Step 7:** Kullanıcıya göster. Merge ve push yapmadan önce kullanıcıya sor.
