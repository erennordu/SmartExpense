# Receipt Scanning Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The user picks or takes a receipt photo from the home "+" menu. Claude reads the store, total, date and category. The add-expense form opens pre-filled for the user to check and save.

**Architecture:**
- **Data layer** (`data/receipt/`): image → JPEG bytes (`ImageLoader`), bytes → Claude call (`ClaudeReceiptScanner` behind the `ReceiptScanner` interface), Claude's JSON → `ScannedReceipt` (`parseReceiptJson`).
- **ViewModel** (`ReceiptScanViewModel`): exposes the scan as a `StateFlow<ReceiptScanState>`.
- **Form** (`AddExpenseScreen`): reads that state and fills its fields once.
- **Wiring** (`MainActivity`): the "+" button opens a bottom sheet with camera / gallery / manual.

**Tech Stack:** Kotlin, Jetpack Compose + Material 3, official Anthropic Java SDK (`com.anthropic:anthropic-java`), Jackson (comes with the SDK), Activity Result API (`TakePicture`, `PickVisualMedia`), FileProvider.

**Spec:** `docs/superpowers/specs/2026-12-04-receipt-scan-design.md`

## Global Constraints

- **Language and text:**
  - Variable, function, class and file names are in English.
  - Every user-visible text goes in `res/values/strings.xml`.
  - Folder and file names use no Turkish characters and no spaces.
- **Dependencies:** added through `gradle/libs.versions.toml` (Version Catalog). Versions are never written directly in `build.gradle.kts`. `minSdk` stays 26.
- **API key:**
  - Read only from `local.properties` (or a `-PANTHROPIC_API_KEY=` Gradle property for testing) into `BuildConfig.ANTHROPIC_API_KEY`.
  - Never written in code and never committed. Empty string when missing.
- **Claude request:**
  - Model `claude-opus-5-5`. Effort `LOW`. No `budget_tokens` and no disabled thinking (both return 400 on this model).
  - Check `stopReason` before reading the content.
  - Structured output (JSON schema). No assistant prefill.
- **Comments:** every new file starts with the project's Turkish header block (Ne yapar / Ne işe yarar / Kullandığı dosyalar / Bu dosyayı kullanan). Comments explain *why* for a beginner.
- **Teaching:**
  - Stop after each task.
  - Explain in Turkish what each file does and how the files call each other.
  - Build and test before every commit.
  - One commit per task on branch `receipt-scan`.
- **User data:** never uninstall or clear the app on the emulator. Data stays sdfsdf ₺123,00 + Kahve ₺75,50.

## Review Focus

1. **Rotation after auto-fill:** turning the phone after the form was filled from a scan must keep the user's edits. Claude's values must not be applied a second time. → Task 5 test `rotation_keeps_user_edit_after_scan`.
2. **Huge camera photos (12+ MP):** decoding the full image can crash with OutOfMemory. Decode with `inSampleSize` first, then scale. → Task 3 `calculateInSampleSize` unit test.
3. **No internet / wrong key:** the user sees a short Turkish message and can still type the expense by hand, with no crash. → Task 4 `scanErrorMessage` tests.
4. **Claude writes the total in Turkish style** (`"1.250,00"`) or with a currency sign, despite the instruction: parse what is parseable and return null otherwise. → Task 2 tests.
5. **Stale scan result:** after a scan, choosing "Elle gir" must open an empty form, not the old receipt. → Task 6 resets state; checked on the emulator.

---

### Task 1: Setup — internet permission, SDK, API key in BuildConfig

**Files:**
- Modify: `gradle/libs.versions.toml` (`anthropic = "3.3.0"`, library `anthropic-java = { group = "com.anthropic", name = "anthropic-java", version.ref = "anthropic" }`)
- Modify: `app/build.gradle.kts`
  - `buildFeatures { buildConfig = true }`
  - `defaultConfig { buildConfigField("String", "ANTHROPIC_API_KEY", "\"$key\"") }`, where `key = findProperty("ANTHROPIC_API_KEY") ?: local.properties["ANTHROPIC_API_KEY"] ?: ""`
  - `implementation(libs.anthropic.java)`
- Modify: `app/src/main/AndroidManifest.xml` (`<uses-permission android:name="android.permission.INTERNET" />`)

**Interfaces:**
- Produces: `BuildConfig.ANTHROPIC_API_KEY: String` (empty now).

- [ ] **Step 1:** Make the changes above, then Gradle sync.
- [ ] **Step 2:** Run `./gradlew assembleDebug`. Expected: BUILD SUCCESSFUL. If the build reports duplicate `META-INF` files, add `packaging { resources { excludes += ... } }`.
- [ ] **Step 3:** Check that `app/build/generated/source/buildConfig/debug/com/eren/smartexpense/BuildConfig.java` contains `ANTHROPIC_API_KEY = ""`. Use grep; never print a real key.
- [ ] **Step 4:** Run `./gradlew test`. Expected: 21 tests green.
- [ ] **Step 5:** Commit: "Fiş okuma hazırlığı: internet izni, Claude SDK, API anahtarı BuildConfig'te".

### Task 2: Parse Claude's answer (TDD)

**Files:**
- Create: `app/src/main/java/com/eren/smartexpense/data/receipt/ScannedReceipt.kt`
- Create: `app/src/main/java/com/eren/smartexpense/data/receipt/ReceiptParser.kt`
- Test: `app/src/test/java/com/eren/smartexpense/data/receipt/ReceiptParserTest.kt`

**Interfaces:**
- Consumes: `parseAmountToKurus(text: String): Long?` from `ui/util/Formatters.kt`; `Category` enum.
- Produces:
  - `data class ScannedReceipt(val storeName: String?, val amountInKurus: Long?, val date: LocalDate?, val category: Category?)`
  - `fun parseReceiptJson(json: String): ScannedReceipt?`: null when the text is not a JSON object.
  - Expected JSON keys: `storeName`, `total`, `date` (`YYYY-MM-DD`), `category` (a `Category` name). Every value may be null.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun `tam fiş okunur`() = assertEquals(
    ScannedReceipt("Migros", 24_590L, LocalDate.of(2026, 12, 3), Category.GROCERY),
    parseReceiptJson("""{"storeName":"Migros","total":"245.90","date":"2026-12-03","category":"GROCERY"}"""))
@Test fun `null alanlar null kalır`() = assertEquals(
    ScannedReceipt(null, null, null, null),
    parseReceiptJson("""{"storeName":null,"total":null,"date":null,"category":null}"""))
@Test fun `bozuk değerler null olur, bilinmeyen kategori OTHER olur`() = assertEquals(
    ScannedReceipt(null, null, null, Category.OTHER),
    parseReceiptJson("""{"storeName":"   ","total":"abc","date":"03.12.2026","category":"PETS"}"""))
@Test fun `Türkçe yazılmış toplam da okunur`() {
    assertEquals(125_000L, parseReceiptJson("""{"total":"1.250,00"}""")?.amountInKurus)
    assertEquals(4_590L, parseReceiptJson("""{"total":"₺45,90"}""")?.amountInKurus)
    assertNull(parseReceiptJson("""{"total":"0"}""")?.amountInKurus)
}
@Test fun `mağaza adının boşlukları atılır`() =
    assertEquals("A101", parseReceiptJson("""{"storeName":"  A101 "}""")?.storeName)
@Test fun `JSON olmayan cevap null döner`() = assertNull(parseReceiptJson("Merhaba, fişi okuyamadım"))
```

- [ ] **Step 2:** Add `ScannedReceipt` and a stub `parseReceiptJson` that returns null. Run `./gradlew test --tests '*ReceiptParserTest'`. Expected: FAIL (5 of 6 red).
- [ ] **Step 3:** Implement `parseReceiptJson` with Jackson `ObjectMapper().readTree`.
  - Missing keys are treated like null.
  - For the total, remove `₺`, `TL` and spaces, then call `parseAmountToKurus`.
  - Parse the date with `LocalDate.parse` inside `runCatching`.
  - Find the category with `Category.entries.find { it.name == value } ?: Category.OTHER`; a null value stays null.
- [ ] **Step 4:** Run the same command. Expected: 6/6 PASS. All tests green: 27.
- [ ] **Step 5:** Commit: "Fiş cevabı çözümleyici: Claude'un JSON'u -> ScannedReceipt (6 test)".

### Task 3: Claude call, image preparation, AppContainer

**Files:**
- Create: `data/receipt/ReceiptScanner.kt`, `data/receipt/ClaudeReceiptScanner.kt`, `data/receipt/ImageLoader.kt` (all under `app/src/main/java/com/eren/smartexpense/`)
- Modify: `AppContainer.kt`
- Test: `app/src/test/java/com/eren/smartexpense/data/receipt/ClaudeReceiptScannerTest.kt`, `ImageLoaderTest.kt`

**Interfaces:**
- Consumes: `parseReceiptJson`, `ScannedReceipt` (Task 2); `BuildConfig.ANTHROPIC_API_KEY` (Task 1).
- Produces:
  - `interface ReceiptScanner { suspend fun scan(jpeg: ByteArray): ScannedReceipt }`
  - `sealed class ReceiptScanException : Exception()`, with subclasses `NoApiKey`, `InvalidKey`, `Network`, `Unreadable`.
  - `class ClaudeReceiptScanner(apiKey: String) : ReceiptScanner`
  - `class ImageLoader(context: Context) { fun loadJpeg(uri: Uri): ByteArray }`
  - top-level `fun calculateInSampleSize(width: Int, height: Int, maxEdge: Int = 1568): Int` (largest power of 2 that keeps the long edge ≥ maxEdge)
  - `AppContainer.receiptScanner: ReceiptScanner`, `AppContainer.imageLoader: ImageLoader`

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test(expected = ReceiptScanException.NoApiKey::class)
fun `anahtar boşsa internete çıkmadan NoApiKey`() { runBlocking { ClaudeReceiptScanner("").scan(byteArrayOf(1)) } }
@Test fun `küçük resim küçültülmez`() = assertEquals(1, calculateInSampleSize(1000, 800))
@Test fun `12 MP fotoğraf 2 kat küçültülür`() = assertEquals(2, calculateInSampleSize(4000, 3000))
@Test fun `çok büyük fotoğraf 4 kat küçültülür`() = assertEquals(4, calculateInSampleSize(8000, 6000))
```

- [ ] **Step 2:** Add stubs. Run `./gradlew test`. Expected: the new tests FAIL.
- [ ] **Step 3:** Implement.
  - **`ClaudeReceiptScanner.scan`:**
    - Throw `NoApiKey` when the key is blank.
    - On `Dispatchers.IO`, build `AnthropicOkHttpClient.builder().apiKey(apiKey).build()`. Create it lazily, once per instance.
    - `MessageCreateParams`: model `"claude-opus-5-5"`, `maxTokens(4000L)`, `outputConfig` with effort `LOW` and a JSON-schema format. Schema: object with `storeName`, `total`, `date`, `category`; each is `["string","null"]`; `category` is an enum of `Category` names plus null; `required` lists all four; `additionalProperties: false`.
    - User message: image block (base64 JPEG) + Turkish instruction. The instruction asks for the total as digits with a dot decimal, the date as YYYY-MM-DD, null when unreadable, and a category from the list.
    - If `stopReason` is refusal, throw `Unreadable`. Otherwise join the text blocks and pass them to `parseReceiptJson`; null → `Unreadable`.
    - Map exceptions: `UnauthorizedException` / `PermissionDeniedException` → `InvalidKey`; `AnthropicIoException` → `Network`; other `AnthropicServiceException` → `Unreadable`.
    - Confirm the exact SDK names (image block, JSON format) by compiling.
    - Add server-side `fallbacks` if the Java builder exposes it.
  - **`ImageLoader.loadJpeg`:** read bounds (`inJustDecodeBounds`), decode with `calculateInSampleSize`, scale so the long edge is ≤1568 px, then `compress(JPEG, 85)`.
  - **`AppContainer`:** `by lazy { ClaudeReceiptScanner(BuildConfig.ANTHROPIC_API_KEY) }` and `by lazy { ImageLoader(context) }`.
- [ ] **Step 4:** Run `./gradlew test assembleDebug`. Expected: all green (31). BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit: "Claude ile fiş okuma: ReceiptScanner, ClaudeReceiptScanner, ImageLoader".

### Task 4: Scan ViewModel

**Files:**
- Create: `ui/scan/ReceiptScanState.kt`, `ui/scan/ReceiptScanViewModel.kt` (under `app/src/main/java/com/eren/smartexpense/`)
- Modify: `res/values/strings.xml`. New strings:

  | Name | Text |
  |---|---|
  | `scan_loading` | "Fiş okunuyor…" |
  | `scan_error_no_key` | "Claude API anahtarı henüz eklenmedi. Harcamayı elle girebilirsin." |
  | `scan_error_invalid_key` | "Claude API anahtarı geçersiz." |
  | `scan_error_network` | "İnternet bağlantısı yok. Tekrar dene ya da elle gir." |
  | `scan_error_unreadable` | "Fiş okunamadı. Bilgileri elle girebilirsin." |

- Test: `app/src/test/java/com/eren/smartexpense/ui/scan/ScanErrorMessageTest.kt`

**Interfaces:**
- Consumes: `ReceiptScanner`, `ReceiptScanException`, `ImageLoader`, `ScannedReceipt`.
- Produces:
  - `sealed interface ReceiptScanState` with `data object Idle`, `data object Loading`, `data class Success(val receipt: ScannedReceipt)`, `data class Error(@StringRes val messageRes: Int)`
  - `fun scanErrorMessage(error: Throwable): Int` (string resource id)
  - `class ReceiptScanViewModel(scanner, imageLoader)` with `val state: StateFlow<ReceiptScanState>`, `fun scan(uri: Uri)`, `fun reset()`, `companion val Factory`

- [ ] **Step 1: Write the failing test** `scanErrorMessage`, mapping each error to its string:
  - `NoApiKey()` → `R.string.scan_error_no_key`
  - `InvalidKey()` → `R.string.scan_error_invalid_key`
  - `Network()` → `R.string.scan_error_network`
  - `Unreadable()` → `R.string.scan_error_unreadable`
  - `IllegalStateException()` → `R.string.scan_error_unreadable`
- [ ] **Step 2:** Run `./gradlew test`. Expected: FAIL.
- [ ] **Step 3:** Implement.
  - `scan(uri)`: set `Loading`, then `viewModelScope.launch`. Load bytes on `Dispatchers.IO`, call `scanner.scan`, emit `Success` or `Error(scanErrorMessage(e))`. Rethrow `CancellationException`.
  - `Factory`: same pattern as `HomeViewModel.Factory`, reading `application.container`.
- [ ] **Step 4:** Run `./gradlew test`. Expected: all green (32).
- [ ] **Step 5:** Commit: "Fiş tarama ViewModel'i: Idle/Loading/Success/Error durumları".

### Task 5: Form — date field, scan state, auto-fill

**Files:**
- Modify: `ui/addexpense/AddExpenseScreen.kt`
- Modify: `ui/util/Formatters.kt`: add `fun formatFullDate(date: LocalDate): String`, pattern `"d MMMM yyyy"`, Turkish (`2026-12-03` → `"3 Aralık 2026"`)
- Modify: `res/values/strings.xml` (`add_expense_date_label` = "Tarih", `date_picker_ok` = "Tamam", `date_picker_cancel` = "Vazgeç")
- Test: `FormattersTest.kt` (+1); new `app/src/androidTest/java/com/eren/smartexpense/ui/addexpense/AddExpenseScreenTest.kt`

**Interfaces:**
- Consumes: `ReceiptScanState` (Task 4), `formatAmountForInput`.
- Produces: `AddExpenseScreen(onSave, modifier, expenseToEdit: Expense? = null, scanState: ReceiptScanState = ReceiptScanState.Idle)`

- [ ] **Step 1: Write the failing tests.**
  - Unit test: `formatFullDate(LocalDate.of(2026, 12, 3)) == "3 Aralık 2026"`.
  - Compose tests, each wrapped in `SmartExpenseTheme`:
    - `success_fills_fields`: `Success(ScannedReceipt("Migros", 24_590, 2026-12-03, GROCERY))` → texts "Migros", "245,90", "3 Aralık 2026" are shown, and Save is enabled.
    - `loading_shows_message`: `Loading` → "Fiş okunuyor…" is shown.
    - `error_shows_message`: `Error(R.string.scan_error_no_key)` → the message is shown.
    - `rotation_keeps_user_edit_after_scan`: use `StateRestorationTester`. Fill from `Success`, change the store to "Şok", call `emulateSavedInstanceStateRestore()`. The store is still "Şok".
- [ ] **Step 2:** Run the tests on the emulator. Unit: `./gradlew test`. Device: `installDebug installDebugAndroidTest` + `am instrument`. Expected: the new tests FAIL.
- [ ] **Step 3:** Implement.
  - **Date:** `dateEpochDay` in `rememberSaveable`; initial value `expenseToEdit?.date ?: today`. Show it in a read-only `OutlinedTextField`. A tap opens `DatePickerDialog` with UTC millis ↔ `LocalDate` conversion. Save uses this date for both a new expense and the `copy`.
  - **Scan:**
    - `scanApplied` in `rememberSaveable` (false).
    - `LaunchedEffect(scanState)`: when `Success` and `!scanApplied`, fill only the non-null fields (amount via `formatAmountForInput`), then set `scanApplied = true`.
    - `Loading` → `CircularProgressIndicator` + text.
    - `Error` → error-colored text.
- [ ] **Step 4:** Run the same commands. Expected: unit 33 green, device 12 green.
- [ ] **Step 5:** Commit: "Formda tarih seçici ve fiş okuma sonucu ile otomatik doldurma".

### Task 6: "+" menu, camera and gallery, wiring

**Files:**
- Modify: `MainActivity.kt`
- Modify: `app/src/main/AndroidManifest.xml`: `<provider androidx.core.content.FileProvider authorities="${applicationId}.fileprovider" exported="false" grantUriPermissions="true">`, with meta-data `@xml/file_paths`
- Create: `app/src/main/res/xml/file_paths.xml` (`<cache-path name="receipts" path="receipts/" />`)
- Modify: `res/values/strings.xml`. New strings:

  | Name | Text |
  |---|---|
  | `add_menu_camera` | "Fotoğraf çek" |
  | `add_menu_gallery` | "Galeriden seç" |
  | `add_menu_manual` | "Elle gir" |

**Interfaces:**
- Consumes: `ReceiptScanViewModel` (`state`, `scan`, `reset`, `Factory`); the new `AddExpenseScreen` signature.

- [ ] **Step 1:** Implement.
  - **ViewModel:** `scanViewModel = viewModel(factory = ReceiptScanViewModel.Factory)`; read its state with `collectAsStateWithLifecycle`.
  - **Sheet:** the FAB sets `showAddSheet = true` (`rememberSaveable`). A `ModalBottomSheet` lists 3 `ListItem`s with icons.
  - **Gallery:** `rememberLauncherForActivityResult(PickVisualMedia())`. On a non-null uri: `scanViewModel.scan(uri)`, then navigate to `ADD_EXPENSE`.
  - **Camera:** create `cacheDir/receipts/receipt.jpg` and get its uri with `FileProvider.getUriForFile`. Launch `TakePicture()`; on `true`, same as gallery.
  - **Elle gir:** `scanViewModel.reset()`, then navigate.
  - **Form:** the `ADD_EXPENSE` route passes `scanState` and calls `reset()` after save.
  - Keep the existing `currentDestination` double-tap guards.
- [ ] **Step 2:** Run `./gradlew assembleDebug lintDebug`. Expected: BUILD SUCCESSFUL, 0 errors.
- [ ] **Step 3:** Emulator check:
  - "+" shows 3 choices.
  - "Elle gir" opens an empty form; saving works.
  - "Galeriden seç" with a pushed sample image shows the no-key message, and the form is usable.
  - "Fotoğraf çek" with the virtual camera gives the same flow.
  - After a scan, "Elle gir" opens an empty form.
- [ ] **Step 4:** Commit: "Ana sayfadaki + menüsü: fotoğraf çek / galeriden seç / elle gir".

### Task 7: Final verification and docs

**Files:** `docs/ARCHITECTURE.md` (new files, flows, tests); create `docs/RECEIPT-GUIDE.md` (Turkish, beginner level: how the files call each other, the receipt flow end to end, how to add the key later).

- [ ] **Step 1:** Run `./gradlew test assembleDebug lintDebug assembleDebugAndroidTest`, then all device tests. Expected: all green, lint 0 errors.
- [ ] **Step 2:** Optional SDK proof. Build `installDebug -PANTHROPIC_API_KEY=invalid-test-key` and pick a sample receipt. Expected: "Claude API anahtarı geçersiz." This proves the request reached Anthropic. Then reinstall without the property.
- [ ] **Step 3:** Check the user data is ₺198,50 and delete test entries.
- [ ] **Step 4:** Commit the docs. Do not merge or push without the user.
- [ ] **Later, together:** get the key at console.anthropic.com, add `ANTHROPIC_API_KEY=...` to `local.properties`, scan a real receipt. Before publishing, move the key behind a backend.
