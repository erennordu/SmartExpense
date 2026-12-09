# Multi-language Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Turkish + English UI that follows the phone language, with an in-app language picker (AppCompat per-app locales).

**Architecture:**
- Task 1 adds `values-en/strings.xml`.
- Task 1 makes `ui/util/Formatters.kt` format with the app language (tr-TR or English) at call time.
- Task 1 makes the device tests language-independent.
- Task 2 adds AppCompat:
  - an `AppCompatActivity` and an AppCompat DayNight theme
  - `locales_config.xml`, plus the `autoStoreLocales` service in the manifest
  - a ⋮ menu with a language dialog on home, backed by pure helpers for option ↔ locale mapping

**Tech Stack:** Kotlin, Compose Material 3, AndroidX AppCompat (new, via the version catalog), JUnit4, Compose UI test.

**Spec:** `docs/superpowers/specs/2026-12-09-multi-language-design.md`.

## Global Constraints
- **Code style:**
  - Package `com.eren.smartexpense`, minSdk 26.
  - English identifiers. No Turkish characters or spaces in file names.
- **Strings:**
  - Every user-visible text lives in strings resources.
  - Turkish is the default (`values/`). English goes in `values-en/`.
  - Every string in `values/` must have an English translation, except strings marked `translatable="false"`.
- **Dependencies:** only via `gradle/libs.versions.toml`. The only new dependency allowed is `androidx.appcompat:appcompat`, in Task 2.
- **Teaching project:**
  - New files start with the Turkish header block (`Ne yapar:` / `Ne işe yarar:` / `Kullandığı dosyalar:` / `Bu dosyayı kullananlar:`).
  - Use TRUE Turkish inline comments for new concepts. A false comment is a defect.
  - Update the header lists of any file you touch.
  - Never write `/*` inside comments.
- **Money:** always `Long` kuruş. The currency symbol is ₺ in both languages.
- **Do not touch:**
  - Never edit, stage or commit `settings.gradle.kts`, `web/`, `.claude/`, `docs/EDIT-GUIDE.md`, `.superpowers/` or `docs/superpowers/`.
  - Stage files by explicit path.
- **No device commands for implementers:** no emulator use, no uninstall, no `pm clear`.
- **Commits:** the message is in Turkish, followed by a blank line and then `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **Build:**
  - Run `export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"`.
  - Verify with `./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest lintDebug`. Lint must report 0 errors: `grep -c 'severity="Error"' app/build/reports/lint-results-debug.xml`.

## Review Focus
1. **Translation coverage:** every string has an English translation. Placeholders (`%1$s`, `%1$d`, plurals) match in number and type between the languages. A mismatch crashes at runtime.
2. **Formatting locale:** an unsupported phone language (e.g. German) falls back to Turkish formatting. That matches the Turkish texts, so the two never mix.
3. **Locale-independent unit tests:** the JVM default here is tr-TR, but the tests must also pass with an en-US default.
4. **Device tests on the en-US emulator:** no test may assert a hard-coded Turkish UI string.
5. **Theme switch:**
   - No white startup flash in dark mode.
   - Compose `MaterialTheme` unaffected.
   - The language change recreates the activity cleanly: the chat and summary state may reset, but nothing crashes.

---

### Task 1: English strings, locale-aware formatting, language-independent tests

**Files:**
- Create: `app/src/main/res/values-en/strings.xml`
- Modify: `app/src/main/java/com/eren/smartexpense/ui/util/Formatters.kt`
- Modify: `app/src/test/java/com/eren/smartexpense/ui/util/FormattersTest.kt`
- Modify: every androidTest that asserts a Turkish UI literal:
  - `ui/addexpense/AddExpenseScreenTest.kt`
  - `ui/ask/AskScreenTest.kt`
  - `ui/home/HomeScreenTest.kt`
  - `ui/summary/SummaryScreenTest.kt`
  - `ExpenseDaoTest` is data only, so check it but it most likely needs no change.

**Interfaces (produces):**
```kotlin
fun appLocale(): Locale   // English (Locale.ENGLISH or "en") when Locale.getDefault().language == "en", else tr-TR
fun formatAmount(amountInKurus: Long, locale: Locale = appLocale()): String        // tr: "₺847,50"  en: "₺847.50", "₺1,250.50"
fun formatDayMonth(date: LocalDate, locale: Locale = appLocale()): String          // tr: "21 Kasım"  en: "21 November"
fun formatFullDate(date: LocalDate, locale: Locale = appLocale()): String          // tr: "3 Aralık 2026"  en: "3 December 2026"
fun formatMonthYear(month: YearMonth, locale: Locale = appLocale()): String        // tr: "Aralık 2026"  en: "December 2026"
fun formatDifference(differenceInKurus: Long, locale: Locale = appLocale()): String // sign rules unchanged
```

**Rules:**
- **Keep unchanged:** `parseAmountToKurus`, `isAmountIncomplete` and `formatAmountForInput`. The input rules stay as they are.
- **No cached formatter values:** formatters are built per call, or cached per locale, because the language can change while the app runs.
- **Currency:** the symbol is always "₺". The grouping and decimal separators follow the locale.
- **Translation tone:** English should be natural and short.
  - Category labels: Grocery, Food & Drink, Transport, Bills, Shopping, Health, Entertainment, Other.
  - Keep the meaning of the answer templates in `ui/ask` intact, including the placeholder order.
  - Strings that are not text (e.g. arrows inside templates) must keep their placeholders.

- [ ] **Step 1: Write the failing tests.**
  - In `FormattersTest`, pin `Locale.setDefault(Locale.forLanguageTag("tr-TR"))` in `@Before` and restore the original in `@After`. Then add:
    - `amount in English uses dot decimals and comma grouping`: `formatAmount(125050, Locale.ENGLISH)` gives `"₺1,250.50"`.
    - `month name in English`: `formatMonthYear(YearMonth.of(2026,12), Locale.ENGLISH)` gives `"December 2026"`.
    - `full date in English`: `formatFullDate(LocalDate.of(2026,12,3), Locale.ENGLISH)` gives `"3 December 2026"`.
    - `difference in English`: `formatDifference(-8000, Locale.ENGLISH)` gives `"−₺80.00"`.
    - `appLocale falls back to Turkish for unsupported language`: set the default to `de-DE`, then `appLocale().language == "tr"`.
    - `appLocale is English for English`.
  - Existing Turkish expectations must stay unchanged.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests '*FormattersTest'`. Expected: it fails to compile or the tests fail.
- [ ] **Step 3: Implement Formatters.** Then check every call site. They compile unchanged thanks to the defaults.
- [ ] **Step 4: Run** the same command. Expected: PASS.
- [ ] **Step 5: Create `values-en/strings.xml`** with every translatable string.
- [ ] **Step 6: Make the androidTests language-independent.**
  - Replace each Turkish UI literal with `InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.x, …)`, or with `composeTestRule.activity.getString`.
  - Expected amounts and dates must come from the formatter functions.
  - Data literals such as store names stay as they are.
- [ ] **Step 7: Run the full verify command.** Expected: green and lint 0 errors. A `MissingTranslation` error means a string is missing.
- [ ] **Step 8: Commit.** Example message: `Çoklu dil: İngilizce çeviriler, dile göre biçimlendirme, dilden bağımsız testler`.

### Task 2: AppCompat per-app locales and the language picker

**Files:**
- Modify: `gradle/libs.versions.toml` and `app/build.gradle.kts`. Add `androidx.appcompat:appcompat`, using the latest stable version that works with the project's AGP and compileSdk.
- Modify: `app/src/main/AndroidManifest.xml`:
  - `android:localeConfig="@xml/locales_config"` on `<application>`.
  - The service `androidx.appcompat.app.AppLocalesMetadataHolderService` with `android:enabled="false"`, `android:exported="false"` and meta-data `autoStoreLocales=true`, as in the AndroidX docs.
- Create: `app/src/main/res/xml/locales_config.xml`, listing `tr` and `en`.
- Create: `app/src/main/res/resources.properties` with `unqualifiedResLocale=tr`. This is needed so AGP knows the default language.
- Modify: `app/src/main/res/values/themes.xml` and `values-night/themes.xml`:
  - The parent becomes `Theme.AppCompat.DayNight.NoActionBar`.
  - The night window background stays dark. Keep or adjust the values-night override so that no white flash appears.
- Modify: `MainActivity.kt`:
  - The base class becomes `AppCompatActivity`.
  - The home TopAppBar gets a ⋮ `IconButton` (`Icons.Default.MoreVert`, from core) that opens a `DropdownMenu` with a "Dil" item. The item shows the language dialog.
- Create: `app/src/main/java/com/eren/smartexpense/ui/language/LanguageOption.kt`
- Create: `app/src/main/java/com/eren/smartexpense/ui/language/LanguageDialog.kt`
- Modify: `strings.xml` in both languages. Add a language-names rule: "Türkçe" and "English" are each written in their own language and marked `translatable="false"`, or given the same text in both files.
- Test: `app/src/test/java/com/eren/smartexpense/ui/language/LanguageOptionTest.kt`
- Test: `app/src/androidTest/java/com/eren/smartexpense/ui/language/LanguageDialogTest.kt`

**Interfaces:**
```kotlin
enum class LanguageOption(val tag: String) { SYSTEM(""), TURKISH("tr"), ENGLISH("en") }
fun languageOptionFromTags(tags: String): LanguageOption   // AppCompatDelegate.getApplicationLocales().toLanguageTags(): "" -> SYSTEM, "tr"/"tr-TR" -> TURKISH, "en"/"en-US" -> ENGLISH, anything else -> SYSTEM
@Composable fun LanguageDialog(current: LanguageOption, onSelect: (LanguageOption) -> Unit, onDismiss: () -> Unit)
```

**Rules:**
- Selecting an option calls `AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(option.tag))`. An empty tag means follow the phone.
- Selecting the option that is already current does nothing.
- The dialog shows the three options as radio rows: "Telefonun dili" / "Phone language", then "Türkçe", then "English", with the current one selected. It also has a Cancel button.
- In `MainActivity.onCreate`, keep `enableEdgeToEdge()` and the Compose `setContent` exactly as they are.

- [ ] **Step 1: Write the failing `LanguageOptionTest`:**
  - `""` → SYSTEM
  - `"tr"` → TURKISH
  - `"tr-TR"` → TURKISH
  - `"en-US"` → ENGLISH
  - `"de"` → SYSTEM
  - `"en,tr"` → ENGLISH (the first tag wins)
- [ ] **Step 2: Run it.** Expected: FAIL. Implement `LanguageOption`. Expected: PASS.
- [ ] **Step 3: Add the dependency, the manifest entries, `locales_config`, `resources.properties`, the themes and `AppCompatActivity`.**
- [ ] **Step 4: Add `LanguageDialog` and the ⋮ menu wiring.**
- [ ] **Step 5: Write `LanguageDialogTest`:**
  - `shows three options with current selected`
  - `selecting an option calls onSelect`
  - `cancel calls onDismiss`
- [ ] **Step 6: Run the full verify command.** Expected: green and lint 0 errors.
- [ ] **Step 7: Commit.** Example message: `Çoklu dil: uygulama içi dil seçici ve AppCompat dil desteği`.
