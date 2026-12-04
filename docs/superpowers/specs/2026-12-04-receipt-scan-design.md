# Plan: Receipt scanning with the Claude API

## Context
Roadmap feature: read store name, amount, date (and category) from a receipt photo using the
Claude API. The user will get an API key only **at the end of the project**, so all code is built
now and works without a key (it shows a clear "API anahtarı henüz eklenmedi" message). Getting the
key and the first real receipt test is the last step, done together with the user.

User decisions:
- Photos come from **both camera and gallery**.
- Tapping the home "+" button opens a choice: **Fotoğraf çek / Galeriden seç / Elle gir**.
  "Elle gir" behaves as today (empty form).

Teaching (CLAUDE.md + the "karışık tempo" choice): Claude API is a new concept, so we work in
small steps. I write the code, explain in Turkish what each file does and how the files call
each other, then stop after each step for the user. Small learnable bits are left to the user.

## Design (approach: scan from the "+" menu, then prefill the existing form)
Reason: it reuses `AddExpenseScreen` (already supports prefilling) and the user checks the result
before saving. Claude can misread, so nothing is saved automatically.

Flow:
`+` → bottom sheet (3 choices) → camera/gallery returns image `Uri` →
`ReceiptScanViewModel.scan(uri)` → navigate to `add_expense` → form shows "Fiş okunuyor…" →
on success the fields fill in (store, amount, date, category) → user checks → **Kaydet**.
On error: a message shows and the form stays empty for manual entry.

### New / changed files
**Setup**
- `AndroidManifest.xml`: `INTERNET` permission; `FileProvider` for camera photos + `res/xml/file_paths.xml` (cache dir).
- `gradle/libs.versions.toml` + `app/build.gradle.kts`: `com.anthropic:anthropic-java` (official SDK; Kotlin uses the Java SDK). `buildFeatures { buildConfig = true }`. Read `ANTHROPIC_API_KEY` from `local.properties` into `BuildConfig.ANTHROPIC_API_KEY` (empty string if missing; never committed).

**Data layer: `data/receipt/`**
- `ScannedReceipt.kt`: `data class ScannedReceipt(storeName: String?, amountInKurus: Long?, date: LocalDate?, category: Category?)`. Every field is nullable because Claude may not find it.
- `ReceiptParser.kt`: pure Kotlin. Turns Claude's JSON text into `ScannedReceipt`. Total string → kuruş (BigDecimal, same rules as `parseAmountToKurus`), `"YYYY-MM-DD"` → `LocalDate`, category name → `Category` (unknown → `OTHER`). Bad or missing fields become null, with no crash. **Unit tested (TDD).**
- `ReceiptScanner.kt`: `interface ReceiptScanner { suspend fun scan(jpeg: ByteArray): ScannedReceipt }`, plus a small sealed error type (`NoApiKey`, `InvalidKey`, `Network`, `Unreadable`).
- `ClaudeReceiptScanner.kt`: the SDK call on `Dispatchers.IO`.
  - Throws `NoApiKey` if the key is blank, before any network call.
  - Model `claude-opus-5-5`. Effort `LOW` (simple extraction). `maxTokens` ~4000 (thinking counts against it).
  - Request: image block (base64 JPEG) + short Turkish instruction.
  - **Structured output** (JSON schema via `OutputConfig` format) so the reply always has `storeName`, `total`, `date`, `category`.
  - Checks `stopReason` (refusal → `Unreadable`). Server-side `fallbacks: "default"` will be added if the Java builder exposes it; the user will be told.
  - Maps SDK exceptions to the sealed errors (auth → `InvalidKey`, IO → `Network`).
  - Exact SDK class names (image block, schema format) are confirmed by compiling, per the skill.
- `ImageLoader.kt`: `Uri` → JPEG `ByteArray`, downscaled to a long edge of ≤1568px (keeps the request small and cheap) via `BitmapFactory` `inSampleSize` + `compress(JPEG, 85)`.
- `AppContainer.kt`: `receiptScanner` and `imageLoader` (`by lazy`), same pattern as `expenseRepository`.

**UI**
- `ui/scan/ReceiptScanState.kt`: `Idle | Loading | Success(ScannedReceipt) | Error(@StringRes msg)`.
- `ui/scan/ReceiptScanViewModel.kt`:
  - `StateFlow<ReceiptScanState>`.
  - `scan(uri)`: `viewModelScope.launch` → imageLoader → scanner, then maps errors to strings.
  - `reset()`.
  - `Factory` follows the same pattern as `HomeViewModel.Factory`.
- `ui/addexpense/AddExpenseScreen.kt`:
  - New param `scanState: ReceiptScanState = Idle`.
  - Loading: progress row with "Fiş okunuyor…".
  - Success: `LaunchedEffect` fills the fields once (amount via the existing `formatAmountForInput`).
  - Error: error text.
  - **New date field**: read-only text field + Material3 `DatePickerDialog`, saved with `rememberSaveable` as epochDay. Used on save instead of `LocalDate.now()`; edit mode shows the expense's date.
- `MainActivity.kt`:
  - Create `scanViewModel`.
  - Home FAB opens a `ModalBottomSheet` with 3 choices.
  - Gallery: `rememberLauncherForActivityResult(PickVisualMedia())` (no permission needed).
  - Camera: `TakePicture()` with a FileProvider `Uri`.
  - On a picked image: `scanViewModel.scan(uri)`, then navigate to `ADD_EXPENSE`.
  - Pass `scanState` to the form; call `reset()` on save and on back.
- `res/values/strings.xml`: all new texts (menu items, loading, error messages, date label).

## Steps (stop after each step for the user)
- **Branch:** `receipt-scan` from `main`, one commit per step.
- **Every step:** build + tests before committing, then a detailed Turkish explanation of what each file does and how they connect.

1. **Setup:** INTERNET permission, SDK dependency, BuildConfig key reading (the key stays empty).
2. **Parser (TDD):** `ScannedReceipt` + `ReceiptParser` + `ReceiptParserTest` (red → green).
3. **Claude call:** `ReceiptScanner`, `ClaudeReceiptScanner`, `ImageLoader`, `AppContainer`.
4. **ViewModel:** `ReceiptScanState` + `ReceiptScanViewModel`.
5. **Form:** date field + scan state display + auto-fill. Compose test: `Success` fills the fields, `Error` shows the message.
6. **"+" menu:** bottom sheet, camera (FileProvider) + gallery, MainActivity wiring.
7. **Verify + docs:** emulator checks (below), `docs/ARCHITECTURE.md`, short `docs/RECEIPT-GUIDE.md` for the user.
8. **Later, together (end of project):** get the key at console.anthropic.com, put it in `local.properties`, scan a real receipt.
   - Reminder from CLAUDE.md: a key inside an APK is readable, so it must move behind a backend before publishing.

## Verification
- `./gradlew test assembleDebug lintDebug assembleDebugAndroidTest`: ReceiptParserTest + existing 21 unit tests green, lint 0 errors.
- Device tests via `adb shell am instrument -w com.eren.smartexpense.test/androidx.test.runner.AndroidJUnitRunner`: existing 8 + new form tests green.
- Emulator:
  - "+" shows 3 choices.
  - "Elle gir" opens the empty form; save still works.
  - Date picker changes the saved date.
  - "Galeriden seç": push a sample receipt image (`adb push` + media scan), pick it → "API anahtarı henüz eklenmedi" and the form stays usable.
  - "Fotoğraf çek": the emulator's virtual camera returns a photo → same flow.
  - Optional proof that the SDK works on Android: build once with a deliberately invalid key passed as a Gradle property (not written to `local.properties`). Expect "API anahtarı geçersiz", which shows the request reached Anthropic.
- User data must stay intact: sdfsdf + Kahve = ₺198,50. Delete any test entries.
