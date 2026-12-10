# HCI Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make SmartExpense look and behave like the HCI design (8 screens), including its new features.

**Architecture:**
- **Task 1 (foundation)** runs alone on branch `hci-design`. It builds everything shared:
  - the theme tokens and the shared composables
  - settings storage (DataStore) and the Room migration that adds `fromReceipt`
  - the bottom navigation, the snackbar, amount hiding
  - one *route* composable per screen, with a FINAL signature. Each one starts as a stub or wrapper around the current screen.
- **Tasks 2–7** then run in parallel, each in its own git worktree. Each task only rewrites the inside of its own route and package, so the merges do not conflict.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, Navigation Compose, Room, Jetpack DataStore Preferences (new), Anthropic Java SDK, JUnit4, Compose UI test.

**Spec:** `docs/superpowers/specs/2026-12-09-hci-design-design.md`. The visual references, which every task must look at, are:
- `design/hci/mockup.html` (the CSS has exact sizes, radii and spacing)
- `design/screenshots/hci/<N>_<name>_light_notes.png` and `…_dark.png`

## Global Constraints
- **Project conventions:**
  - Package `com.eren.smartexpense`, minSdk 26.
  - English identifiers. No Turkish characters or spaces in file names.
- **Strings:**
  - Every user-visible text goes in string resources, in Turkish in `values/` and in English in `values-en/`. Lint MissingTranslation must stay at 0 errors.
  - In Tasks 2–7, new strings go ONLY in your own `res/values/strings_<area>.xml` and `res/values-en/strings_<area>.xml`.
  - Do not edit `strings.xml`. You may *reference* existing strings.
- **Dependencies:** only via `gradle/libs.versions.toml`. The only new dependency is `androidx.datastore:datastore-preferences`, and only in Task 1.
- **Money:**
  - Money is always `Long` kuruş.
  - Every amount shown on screen goes through `AmountText` or `maskedAmount()`, so the eye toggle hides it.
- **Theme:** colours come only from `MaterialTheme.colorScheme` or `MaterialTheme.extraColors`. Never hard-code a colour in a screen; the only exception is the category colours from `categoryColor()`.
- **Teaching project:**
  - Every new file starts with the Turkish header block: `Ne yapar:` / `Ne işe yarar:` / `Kullandığı dosyalar:` / `Bu dosyayı kullananlar:`.
  - Use short, TRUE Turkish comments for new concepts. A false comment is a defect.
  - Update the header lists of every file you touch.
  - Never write `/*` inside comments.
- **Do not touch:** `settings.gradle.kts`, `web/`, `.claude/`, `docs/EDIT-GUIDE.md`, `.superpowers/` or `docs/superpowers/`.
- **Git and devices:**
  - Stage files by explicit path.
  - No adb or emulator use.
  - Commit messages are in Turkish and end with a blank line, then `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **Build:**
  - Run `export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"`.
  - Verify with `./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest lintDebug`, and `grep -c 'severity="Error"' app/build/reports/lint-results-debug.xml` must print 0.
  - Worktrees: first run `cp /c/Users/Eren/AndroidStudioProjects/SmartExpense/local.properties .` (it is git-ignored).
- **Amount text:** `maskedAmount()`, `AmountText` and `formatAmount()` output ALREADY contains the currency sign ("₺810,00" or "•••• ₺").
  - String templates take the amount as `%1$s`, with NO extra ₺. Plan wording like "Bütçe X ₺" means X is that whole string.
  - Keep the app-wide `formatAmount`; do not invent another money format.
- **androidTests and strings:** read expected UI strings from the activity that hosts the composition (`createAndroidComposeRule<ComponentActivity>()` → `composeTestRule.activity.getString(...)`), never from `InstrumentationRegistry...targetContext`. The user's per-app language (currently Türkçe) differs from the emulator's en-US.
- **androidTests and the snackbar:** tests that need the app snackbar must provide their own `SnackbarHostState` + `SnackbarHost` via `LocalAppSnackbar`. The default has no host, so `showSnackbar` would suspend forever.
- **`showUndo` scope:** call it in a scope that survives tab switches, e.g. the ViewModel's `viewModelScope`. A route-local `rememberCoroutineScope` is cancelled when the user changes tab.
- **File ownership (Tasks 2–7):** modify only the files listed in your task. If you need a change in a shared file (Task 1's files, `MainActivity.kt`, another task's package), do NOT make it. Report it as a concern instead.

## Review Focus
1. **Existing user data survives the 1→2 migration** (e.g. "Migros ₺125,50 / sdfsdf / Kahve"), with `fromReceipt=false`. Covered by a migration test in Task 1.
2. **The eye toggle hides EVERY amount on every screen**, including the amounts inside sentences (the Analysis summary and the Assistant answers). Each screen task asserts that a known amount is absent when `LocalAmountsHidden` is true.
3. **No budget set / a budget of 0 / spending over budget:**
   - no budget shows "Bütçe belirle"
   - over budget shows a full red bar and "X ₺ aştın", with no negative "left"
   - no division by zero
   - covered by Task 2 tests
4. **Months with no previous-month data:**
   - the chips show no percent (the percent is null)
   - `topChanges` excludes zero-change categories
   - empty months show the empty state, not a broken chart
   - covered by Task 1 and Task 4 tests
5. **Undo races:**
   - GERİ AL after a delete restores the exact same expense (same id, date and fromReceipt)
   - a second delete while the snackbar is visible does not lose the first item's undo
   - covered by a Task 3 test

---

### Task 1: Foundation (runs alone, before everything else)

**Files:**
- Modify:
  - `gradle/libs.versions.toml` and `app/build.gradle.kts` (DataStore Preferences, latest stable)
  - `ui/theme/Color.kt`, `ui/theme/Theme.kt`, `ui/theme/Type.kt`
  - `data/model/Expense.kt`, `data/local/ExpenseDatabase.kt`, `data/ExpenseRepository.kt`, `AppContainer.kt`
  - `ui/summary/MonthlySummary.kt`
  - `ui/scan/ReceiptScanState.kt`, `ui/scan/ReceiptScanViewModel.kt`
  - `MainActivity.kt`
- Delete: `ui/summary/CategoryColors.kt`. Move `categoryColor` into components and update its users.
- Create:
  - `data/settings/SettingsRepository.kt`
  - `ui/components/CategoryVisuals.kt`, `ui/components/AmountText.kt`, `ui/components/ChangeChip.kt`, `ui/components/AppSnackbar.kt`
  - route stubs: `ui/home/HomeRoute.kt`, `ui/expenses/ExpensesRoute.kt`, `ui/summary/AnalysisRoute.kt`, `ui/ask/AskRoute.kt`, `ui/addexpense/ExpenseFormRoute.kt`
  - state stubs: `ui/states/StateViews.kt`, `ui/states/CameraIntroScreen.kt`, `ui/states/ScanErrorSheet.kt`
  - `res/values/strings_app.xml` and `res/values-en/strings_app.xml`
- Test:
  - `test/.../ui/summary/MonthlySummaryTest.kt` (add cases)
  - `test/.../ui/components/ChangeChipTextTest.kt`
  - `androidTest/.../data/local/MigrationTest.kt`
  - update any existing tests that break

**Produces (FINAL signatures; Tasks 2–7 rely on them exactly):**
```kotlin
// ui/theme
data class ExtraColors(val text2: Color, val up: Color, val upContainer: Color, val down: Color, val downContainer: Color,
    val warn: Color, val warnContainer: Color, val warnBorder: Color, val ai: Color, val aiContainer: Color)
val MaterialTheme.extraColors: ExtraColors  // @Composable @ReadOnlyComposable getter
val AmountTextStyle: TextStyle  // fontFeatureSettings = "tnum" (tabular digits), merged into typography where amounts are shown
// SmartExpenseTheme(darkTheme: Boolean = isSystemInDarkTheme(), content) — dynamicColor removed; HCI tokens (spec "Colours")

// ui/components/CategoryVisuals.kt
fun Category.emoji(): String           // GROCERY 🛒, FOOD 🍽️, TRANSPORT 🚌, BILLS 🧾, SHOPPING 🛍️, HEALTH 💊, ENTERTAINMENT 🎬, OTHER 📦
fun categoryColor(category: Category): Color   // Okabe–Ito: #009E73 GROCERY, #E69F00 FOOD, #56B4E9 TRANSPORT, #CC79A7 SHOPPING, #0072B2 BILLS, #D55E00 HEALTH, #F0E442 ENTERTAINMENT, #999999 OTHER
@Composable fun CategoryIcon(category: Category, modifier: Modifier = Modifier, size: Dp = 48.dp)  // emoji in rounded square tinted categoryColor at 18% alpha

// ui/components/AmountText.kt
val LocalAmountsHidden: ProvidableCompositionLocal<Boolean>   // default false
@Composable fun maskedAmount(amountInKurus: Long): String       // formatAmount(...) or "•••• ₺" when hidden
@Composable fun AmountText(amountInKurus: Long, modifier: Modifier = Modifier, style: TextStyle = LocalTextStyle.current, color: Color = Color.Unspecified, fontWeight: FontWeight? = null)

// ui/components/ChangeChip.kt
fun changeChipText(differenceInKurus: Long, percent: Int?, formattedAmount: String, percentTemplate: String): String
    // "▲ 810 ₺ · %33" / "▼ 660 ₺ · %25" / "= 0 ₺"; percent null -> no " · %" part. percentTemplate from strings ("%%%1$d" tr, "%1$d%%" en)
@Composable fun ChangeChip(differenceInKurus: Long, percent: Int?, modifier: Modifier = Modifier, suffix: String? = null)
    // up = extraColors.up/upContainer, down = down/downContainer, zero = surfaceVariant; amount part masked when hidden; suffix e.g. "Ekim'e göre"

// ui/components/AppSnackbar.kt
val LocalAppSnackbar: ProvidableCompositionLocal<SnackbarHostState>
suspend fun SnackbarHostState.showUndo(message: String, undoLabel: String): Boolean  // true if GERİ AL pressed; dismisses current snackbar first

// ui/summary/MonthlySummary.kt (existing model + new)
fun changePercent(current: Long, previous: Long): Int?   // null if previous == 0; else round(|current-previous|*100/previous)
fun topChanges(summary: MonthlySummary, n: Int): List<CategoryTotal>  // drop differenceInKurus == 0; sort |difference| desc, then amount desc, then ordinal; take n

// data
data class Expense(..., val fromReceipt: Boolean = false)  // Room v2, MIGRATION_1_2 = "ALTER TABLE expenses ADD COLUMN fromReceipt INTEGER NOT NULL DEFAULT 0" (use the real table name)
class ExpenseRepository { suspend fun addExpense(expense: Expense): Long; suspend fun restoreExpense(expense: Expense) /* insert keeping id */; existing delete/update/flow unchanged }
data class AppSettings(val monthlyBudgetInKurus: Long? = null, val amountsHidden: Boolean = false, val cameraIntroSeen: Boolean = false, val pendingReceiptUri: String? = null)
class SettingsRepository(context: Context) { val settings: Flow<AppSettings>; suspend fun setMonthlyBudget(kurus: Long?); suspend fun setAmountsHidden(hidden: Boolean); suspend fun setCameraIntroSeen(); suspend fun setPendingReceipt(uri: String?) }
// AppContainer.settingsRepository by lazy

// ui/scan
enum class ScanErrorKind { NO_API_KEY, INVALID_KEY, NETWORK, UNREADABLE }
// ReceiptScanState.Error(@StringRes messageRes: Int, kind: ScanErrorKind)

// Route stubs (bodies = today's screens/wrappers; owners rewrite the inside, never the signature)
@Composable fun HomeRoute(onOpenAnalysis: () -> Unit, onOpenExpenses: () -> Unit, onOpenSettings: () -> Unit,
    onEditExpense: (Long) -> Unit, onScanReceipt: () -> Unit, onAddManually: () -> Unit, onReadPendingReceipt: () -> Unit)
@Composable fun ExpensesRoute(onEditExpense: (Long) -> Unit, onScanReceipt: () -> Unit, onAddManually: () -> Unit)
@Composable fun AnalysisRoute()
@Composable fun AskRoute()
@Composable fun ExpenseFormRoute(existing: Expense?, scanState: ReceiptScanState, recentCategories: List<Category>,
    onSave: (Expense) -> Unit, onCancel: () -> Unit)   // form builds the Expense (fromReceipt = scan Success || existing?.fromReceipt == true)
@Composable fun EmptyStateView(emoji: String, title: String, message: String, primaryLabel: String, onPrimary: () -> Unit,
    secondaryLabel: String? = null, onSecondary: (() -> Unit)? = null, footer: String? = null, modifier: Modifier = Modifier)
@Composable fun CameraIntroScreen(onOpenCamera: () -> Unit, onNotNow: () -> Unit, onPickGallery: () -> Unit, onManual: () -> Unit)
@Composable fun ScanErrorSheet(kind: ScanErrorKind, onRetake: () -> Unit, onManual: () -> Unit, onLater: (() -> Unit)?, onDismiss: () -> Unit)
    // onLater non-null only for NETWORK
```

**MainActivity wiring (Task 1 owns it):**
- **Scaffold:**
  - `NavigationBar` with 4 items: 🏠 Ana sayfa → `home`, 🧾 Harcamalar → `expenses`, 📊 Analiz → `analysis`, ✨ Asistan → `ask`. They use emoji icons as in HCI. Show the bar only on these 4 routes.
  - A `SnackbarHost(LocalAppSnackbar)`.
  - An `ExtendedFloatingActionButton` "📷 Fiş tara", only on `home` and `expenses`, which opens the existing choice sheet.
  - Use `launchSingleTop` + `popUpTo(home){saveState}` / `restoreState` for the tab navigation.
- **Providers:** provide `LocalAmountsHidden` from `settings.amountsHidden` and `LocalAppSnackbar`.
- **Settings:** `onOpenSettings` shows the existing `LanguageDialog`. The ⋮ menu and the old top-bar chat and pie icons are removed.
- **Camera:** the "Take photo" choice checks `cameraIntroSeen`. If it is false, navigate to `camera_intro`. `onOpenCamera` sets the flag and launches the camera; the gallery and manual choices route the same way as the sheet does.
- **Saving:**
  - `onSave` (new): `id = addExpense(...)`, then pop to the previous tab and show the undo snackbar ("<store> harcaması kaydedildi" · "GERİ AL"); undo deletes it.
  - `onSave` (edit): update, then pop.
  - Reset the scan state after saving.
- **Scan errors:**
  - When `scanState` is `Error`, show `ScanErrorSheet` over the form.
  - Retake: relaunch the camera.
  - Manual: dismiss the sheet and keep the empty form.
  - Later (only for NETWORK): call `setPendingReceipt(uri)` and pop.
  - `onReadPendingReceipt`: scan the pending uri, then clear it.
- **Recent categories:** `recentCategories` = the distinct categories of the 5 most recent expenses.
- **Routes:**
  - `analysis` replaces `summary`. Keep a `summary` alias only if a test needs it; otherwise remove it.
  - `edit_expense/{id}` resolves `existing` from the repository flow.

- [ ] **Step 1:** Write the failing unit tests:
  - `changePercent(3260_00, 2450_00) == 33`
  - `changePercent(100, 0) == null`
  - `topChanges` on a summary with FOOD +81000, SHOPPING −66000, TRANSPORT −36000, GROCERY +34000 and BILLS 0, with n=3, gives `[FOOD, SHOPPING, TRANSPORT]`, and with n=10 excludes BILLS
  - `changeChipText(81000, 33, "810 ₺", "%%%1\$d") == "▲ 810 ₺ · %33"`
  - `changeChipText(-66000, null, "660 ₺", "%%%1\$d") == "▼ 660 ₺"`
  - `changeChipText(0, null, "0 ₺", …) == "= 0 ₺"`

  Run `./gradlew testDebugUnitTest`. Expected: a compile failure or FAIL.
- [ ] **Step 2:** Implement the pure functions. Run again. Expected: PASS.
- [ ] **Step 3:** Write the androidTest `MigrationTest.migrate1to2_keepsRows`:
  - create a v1 SQLite file with raw SQL, with the exact v1 table definition copied from the current Room-generated schema
  - insert a row
  - open it with Room using `MIGRATION_1_2`
  - assert the row's fields are unchanged and `fromReceipt == false`

  Then implement the migration (version = 2, `addMigrations(MIGRATION_1_2)`, NO destructive fallback). The test is compile-only here, because the controller runs it on the device.
- [ ] **Step 4:** Implement the DataStore `SettingsRepository`, the theme, the components, the route stubs (wrapping the current screens so the app still works) and the MainActivity wiring above.
  - All new strings go in `strings_app.xml`, in TR and EN:
    - the tab labels
    - "Fiş tara"
    - the "harcaması kaydedildi" / "silindi" templates
    - "GERİ AL"
    - the settings content description
  - Update the existing androidTests that break because a route or signature changed. Keep their intent.
- [ ] **Step 5:** Run the full verify command. Expected: BUILD SUCCESSFUL and lint 0.
- [ ] **Step 6:** Commit, with a message like "HCI temel: renkler, alt sekmeler, ortak parçalar, ayarlar deposu, fromReceipt göçü".

---

### Task 2: Home (HCI screen 1, plus 7 when empty)
**Files:**
- Own: `ui/home/*` (HomeRoute.kt, HomeScreen.kt, HomeViewModel.kt, HomeUiState.kt, plus new files there)
- `res/values*/strings_home.xml`
- `androidTest/.../ui/home/HomeScreenTest.kt`
- `test/.../ui/home/*`

**Consumes:** Task 1 signatures (`HomeRoute` is final), `SettingsRepository`, `buildMonthlySummary`, `topChanges`, `changePercent`, `AmountText`, `ChangeChip`, `CategoryIcon`, `EmptyStateView`.

**Build (match `1_home_*.png` and the mockup):**
- **Top row:**
  - a month chip "Aralık 2026 ▾" (current month; tapping it can open a simple month picker, or it can stay display-only — your call, note it)
  - an eye toggle (`setAmountsHidden`)
  - a gear (`onOpenSettings`)
- **Total card:**
  - "Bu ay harcadığın"
  - the big total (`AmountText`, displaySmall/bold, tabular)
  - a `ChangeChip` with the suffix "<prevMonth>'e göre", using the month name from `formatMonthYear`'s month part
  - **Budget bar:**
    - "Bütçe X ₺ · %N kullanıldı" on the left and "Y ₺ kaldı" on the right
    - when over budget: the bar is full in `extraColors.up` and the right side reads "Z ₺ aştın"
    - when there is no budget: a "Bütçe belirle" text button
    - tapping the budget area opens a dialog with an amount field (`parseAmountToKurus`), Kaydet, Vazgeç and "Bütçeyi kaldır"
- **"En çok değişen" + "Analiz ›" (`onOpenAnalysis`):**
  - the `topChanges(n=3)` rows: icon, category name, this month's amount, and a `ChangeChip`
  - hide the section when the list is empty
- **"Son harcamalar" + "Tümü ›" (`onOpenExpenses`):**
  - the latest expense row; tapping it calls `onEditExpense`
  - the date says "Bugün" or "Dün" when it applies
- **Pending receipt:** if `pendingReceiptUri != null`, a small card "📷 Okunmayı bekleyen 1 fiş · Şimdi oku" → `onReadPendingReceipt`.
- **No expenses this month:** `EmptyStateView("🧾", "Bu ay henüz harcama yok", "İlk fişini tara; tutarı, tarihi ve mağazayı senin için okuyalım.", "📷 İlk fişini tara", onScanReceipt, "✍️ Elle ekle", onAddManually, footer = "🔒 Fiş fotoğrafı yalnızca okumak için gönderilir.")`.
- **Testable logic:** keep it in a pure function, e.g. `budgetProgress(spent, budget): BudgetProgress(percentUsed: Int, leftInKurus: Long, overInKurus: Long, fraction: Float)`.

- [ ] **Step 1:** Failing unit tests for `budgetProgress`:
  - (15300_00, 18000_00) gives 85%, left 2700_00, over 0, fraction 0.85
  - (20000_00, 18000_00) gives over 2000_00, left 0, fraction 1f
  - a budget of 0 or null returns no division and is handled as "no budget"

  Then implement and make them pass.
- [ ] **Step 2:** Build the UI.
- [ ] **Step 3:** Compose tests in HomeScreenTest. Test the stateless HomeScreen with fake state:
  - the total and the budget texts show
  - "Bütçe belirle" shows when the budget is null
  - the over-budget text shows
  - the empty state shows when there are no expenses
  - with `LocalAmountsHidden` = true, "324,00" is not found
- [ ] **Step 4:** Full verify, then commit.

### Task 3: Expenses (HCI screen 4, new)
**Files:**
- Own: `ui/expenses/*` (ExpensesRoute.kt + new ExpensesScreen.kt, ExpensesViewModel.kt, grouping logic)
- `res/values*/strings_expenses.xml`
- `test/.../ui/expenses/*`
- `androidTest/.../ui/expenses/ExpensesScreenTest.kt`

**Consumes:** `ExpenseRepository` (flow, `deleteExpense`, `restoreExpense`), `LocalAppSnackbar.showUndo`, `AmountText`, `CategoryIcon`, `EmptyStateView`.

**Build (match `4_expenses_undo_*.png`):**
- **Header:** the title "Harcamalar" and a search icon. The search icon expands a search field that filters by store or note, case-insensitive with Turkish `ı/i` normalisation.
- **Filter chips:** "Tümü" plus one chip per category, horizontally scrollable, with an emoji and a name. Selecting one filters the list.
- **List grouped by day, newest first:**
  - headers "BUGÜN · 25 KASIM", "DÜN · 24 KASIM", then "23 KASIM"
  - the year is added only when it is not the current year
  - the headers are uppercased with the app locale
- **Rows:**
  - `CategoryIcon`, the store, then "Kategori" or "Kategori · ✨ fişten" when `fromReceipt`
  - the amount right-aligned and tabular
  - a visible ⋮ menu: Düzenle → `onEditExpense(id)`, Sil → delete, then `showUndo("<store> silindi", "GERİ AL")`; on true, `restoreExpense`
- **Empty list:**
  - with no expenses at all: `EmptyStateView` with scan and manual
  - with no results for the filter or search: a simple "Sonuç yok" text
- **Pure functions:** `groupByDay(expenses, today): List<DayGroup(date, label kind TODAY/YESTERDAY/OTHER, items)>` and `filterExpenses(expenses, category?, query)`.

- [ ] **Step 1:** Failing unit tests:
  - grouping gives today/yesterday/older, in order
  - the filter by category works
  - query "MIGROS" matches "Migros"; query "ı" behaves like "i"

  Then implement and make them pass.
- [ ] **Step 2:** Build the UI and the ViewModel. The delete undo must keep its own copy of the deleted Expense, so a second delete does not lose the first item's undo.
- [ ] **Step 3:** Compose tests:
  - the rows are grouped under day headers
  - ⋮ → Sil calls the delete callback
  - selecting a category chip filters the list
  - with amounts hidden, the amounts are not shown
- [ ] **Step 4:** Full verify, then commit.

### Task 4: Analysis (HCI screen 5)
**Files:**
- Own: `ui/summary/*` except `MonthlySummary.kt` (frozen after Task 1)
- `res/values*/strings_analysis.xml`
- `androidTest/.../ui/summary/SummaryScreenTest.kt`
- new `test/.../ui/summary/AnalysisTextTest.kt`

**Consumes:** `buildMonthlySummary`, `topChanges`, `changePercent`, `categoryColor`, `ChangeChip`, `maskedAmount`, `AmountText`, `EmptyStateView`.

**Build (match `5_analysis_*.png`):**
- **Title row:** "Analiz" with "◀ Aralık ▶". It is a month navigator, and "next" is disabled at the current month (keep the existing ViewModel logic).
- **Summary card**, one paragraph built from string templates, with amounts via `maskedAmount`:
  - "Aralık'ta X ₺ harcadın, Kasım'dan ▲ Y ₺ (%N) fazla."
  - "K kategori arttı, M kategori azaldı."
  - "En büyük artış Yeme-İçme'de."
  - Handle these cases: no previous data; equal totals; only decreases.
- **"En çok değişen 4 kategori":**
  - a legend: "■ Aralık" and "▨ Kasım (taralı)"
  - per category: an icon, the name and a `ChangeChip`
  - two horizontal bars, labelled with the month short names: this month filled in `categoryColor`, last month drawn with diagonal hatching in `onSurfaceVariant`
  - the bars are scaled to the max of all values shown, the axis starts at 0, and the amount label sits right of each bar
- **"Tüm kategoriler (N) ›"** expands to all categories in the same bar style.
- **Empty month:** an `EmptyStateView`-like message, with no chart.
- Remove the donut chart.

- [ ] **Step 1:** Failing unit tests for a pure `analysisSummaryParts(summary)`, which returns the counts (increased/decreased), the biggest increase category or null, and the total difference. Then implement and make them pass.
- [ ] **Step 2:** Build the UI.
- [ ] **Step 3:** Update SummaryScreenTest:
  - the summary text shows
  - 4 category rows show; "Tüm kategoriler" expands to all
  - the next arrow is disabled at the current month
  - with amounts hidden, no amount text appears

  Remove the donut-specific tests.
- [ ] **Step 4:** Full verify, then commit.

### Task 5: Assistant (HCI screen 6)
**Files:**
- Own: `ui/ask/*` (AskRoute.kt, AskScreen.kt, AnswerText.kt, ChatMessage.kt, AskViewModel.kt)
- `res/values*/strings_assistant.xml`
- `androidTest/.../ui/ask/AskScreenTest.kt`
- `test/.../ui/ask/*`

**Consumes:** `maskedAmount`, `AmountText`, `extraColors.ai` / `aiContainer`.

**Build:** first read `6_assistant_*.png` and the mockup's assistant section, and match them.
- **Header:** the title "Asistan" with a ✨ accent.
- **Bubbles:** user bubbles use primaryContainer; assistant bubbles use aiContainer with a ✨ marker.
- **Suggestion chips:** tapping one sends that question. This fixes the earlier deferred "examples not tappable".
- **Input:** the input bar at the bottom.
- **Answer emphasis:** the amounts in answers are emphasised, as in the mockup. They go through `maskedAmount`, because `AnswerText` builds the sentences.
- Keep all the existing behaviour and tests' intent: errors, rotation, the IME.

- [ ] **Step 1:** Failing test: tapping a suggestion chip calls `onSend` with that text. Then implement.
- [ ] **Step 2:** Restyle.
- [ ] **Step 3:** Compose test: with amounts hidden, an answer shows "••••" and not the number.
- [ ] **Step 4:** Full verify, then commit.

### Task 6: Receipt review / expense form (HCI screen 3) + confidence
**Files:**
- Own:
  - `ui/addexpense/*` (ExpenseFormRoute.kt, AddExpenseScreen.kt, plus new files)
  - `data/receipt/ScannedReceipt.kt`, `ReceiptParser.kt`, `ClaudeReceiptScanner.kt`
- `res/values*/strings_form.xml`
- `androidTest/.../ui/addexpense/AddExpenseScreenTest.kt`
- `test/.../data/receipt/*`

**Consumes:** `ExpenseFormRoute` (final signature), `ReceiptScanState`, `CategoryIcon`, `extraColors.warn*` / `ai*`, `formatAmountForInput`, `parseAmountToKurus`.

**Confidence data:**
- `ScannedReceipt` gains `uncertainFields: Set<ReceiptField>` (enum STORE, TOTAL, DATE, CATEGORY) and `uncertaintyNote: String?`.
- The Claude JSON schema adds `uncertainFields` (an array of the enum values "storeName", "total", "date", "category") and `uncertaintyNote` (a string or null). The instruction tells Claude to list a field when it guessed or the text was unclear, and to write one short Turkish reason.
- The parser ignores unknown values. When the field is missing, the set is empty.

**Build (match `3_receipt_review_*.png`):**
- **Top bar:** "← Fişi kontrol et" (scan), "Harcama ekle" (manual) or "Harcamayı düzenle" (edit).
- **Scan banner:** shown on scan Success, in aiContainer, with a 🧾 thumbnail placeholder and "✨ Yapay zekâ fişi okudu. Kaydetmeden önce sarı alanlara bak."
- **Field cards:** Tutar (big, tabular), Mağaza, Tarih (opens the date picker) and Not.
- **Confidence on scan Success:**
  - certain fields show "✓ Emin" in `extraColors.down`
  - uncertain fields are yellow cards (warnContainer, a warnBorder border) with "⚠ Kontrol et" and the reason (`uncertaintyNote`) under the value
- **Category chips:**
  - the suggested category first, with a "✨ önerilen" label next to the "Kategori" title
  - then `recentCategories`, then "Diğer ▾", which opens the rest
  - the selected chip shows ✓
- **Bottom bar:**
  - fixed: "Vazgeç" (outlined, `onCancel`) and "✓ Kaydet" (filled, wider, 52dp tall)
  - above it, in a small font: "Yapay zekâ hata yapabilir. Her alana dokunup düzeltebilirsin." (only when scanning)
- **Loading:** keep the existing loading state ("Fiş okunuyor…").
- **Validation:** keep the existing validation and error texts.
- **onSave:** build the Expense with `fromReceipt` = (scanState is Success) || existing?.fromReceipt == true.

- [ ] **Step 1:** Failing parser tests:
  - `"uncertainFields":["date"]` → {DATE}
  - an unknown value is ignored
  - when the field is missing, the set is empty
  - `uncertaintyNote` is parsed

  Then implement the parser and the schema. Add a ClaudeReceiptScannerTest that checks the schema contains "uncertainFields", if the existing tests check the schema.
- [ ] **Step 2:** Build the UI.
- [ ] **Step 3:** Compose tests:
  - with a Success that has DATE uncertain, "Kontrol et" and the note show, and "Emin" shows for the amount
  - Kaydet calls `onSave` with `fromReceipt == true`
  - in manual mode there is no banner and no Emin/Kontrol labels

  Keep the existing form tests passing.
- [ ] **Step 4:** Full verify, then commit.

### Task 7: Camera intro, empty state, scan error sheet (HCI screens 2, 7, 8)
**Files:**
- Own: `ui/states/*` (StateViews.kt, CameraIntroScreen.kt, ScanErrorSheet.kt)
- `res/values*/strings_states.xml`
- `androidTest/.../ui/states/StatesTest.kt`

**Consumes:** the Task 1 signatures (final), `ScanErrorKind`, `extraColors`.

**Build:**
- **`EmptyStateView`** (screen 7):
  - a large tinted circle with the emoji
  - the bold title, centered, then the centered message in text2
  - the primary filled button (full width, 56dp), then the secondary outlined button
  - the optional footer in a small font
- **`CameraIntroScreen`** (screen 2):
  - ✕ in the top-left → `onNotNow`
  - a 📷 circle
  - the title "Fişini okuyabilmemiz için kameraya ihtiyacımız var"
  - three benefit rows (✅ … kendiliğinden dolar …; 🔒 … yalnızca fişi okumak için …; ↩️ … istediğin zaman …), with the key words in bold via an annotated string
  - the primary button "Kamerayı aç" (`onOpenCamera`). Ruling: the app uses the system camera app and asks for no runtime permission, so the button must not say "izin ver". The third row says the user can stop using the camera any time, not that they can revoke a permission.
  - an equal-size outlined "Şimdi değil"
  - "Kamerasız da devam edebilirsin" with text buttons "🖼️ Galeriden seç" (`onPickGallery`) and "✍️ Elle gir" (`onManual`)
- **`ScanErrorSheet`** (screen 8), a ModalBottomSheet:
  - a ⚠ in a warnContainer square, a title and a reason per kind:
    - UNREADABLE: "Fiş okunamadı" / "Fotoğraf net değil ya da fiş tam görünmüyor."
    - NETWORK: "Bağlantı yok" / "İnternete bağlanınca okuyabiliriz."
    - NO_API_KEY: "Fiş okuma henüz hazır değil" / "Claude API anahtarı eklenmedi."
    - INVALID_KEY: "Fiş okuma şu an çalışmıyor" / "API anahtarı geçersiz."
  - for UNREADABLE, a tips card with 💡 rows: Işığı artır ya da flaşı aç; Fişi düz bir zemine koy; Fişin tamamı çerçevede olsun
  - the primary "📷 Tekrar çek", then a row with "✍️ Elle gir" and "🕘 Sonra oku" (only when `onLater` != null)
  - no technical language

- [ ] **Step 1:** Compose tests:
  - EmptyStateView's buttons call their callbacks
  - CameraIntro's 4 actions call their callbacks
  - ScanErrorSheet: NETWORK shows "Sonra oku"; UNREADABLE does not, and shows the 3 tips

  They fail against the stubs.
- [ ] **Step 2:** Implement until they pass.
- [ ] **Step 3:** Full verify, then commit.
