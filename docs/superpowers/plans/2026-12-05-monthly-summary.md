# Monthly Summary + Month Comparison Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A new "Özet" (Summary) screen showing one month's spending by category with a donut chart, plus a comparison with the previous month per category.

**Architecture:** Pure Kotlin calculation (`buildMonthlySummary`) in `ui/summary/`, unit-tested. `SummaryViewModel` combines the repository's expense Flow with a selected-month StateFlow. `SummaryScreen` (Compose) draws a month switcher, total, a Canvas donut chart and a category list. Opened from a chart icon on the home screen via a new NavHost route.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, Navigation Compose, Room Flow, java.time.YearMonth (minSdk 26 → native), JUnit4, Compose UI test.

**Spec:** This document (Design section below). Approved by the user on 2026-12-05 ("şimdilik seninkini yap"); the final visual design will be redone later from the user's own design.

## Design (approved)

```
 ←  Özet
 ‹   Aralık 2026   ›          ← arrows: previous / next month (next disabled at current month)
 Toplam: ₺2.450,00   (Geçen aya göre +₺320,00 ↑)      ← comparison line added in Task 2
      [ donut chart ]
 ● Market     ₺1.200,00  %49   +₺250,00 ↑ (red)      ← difference column added in Task 2
 ● Yemek        ₺800,00  %33    −₺80,00 ↓ (green)
 ● Ulaşım       ₺450,00  %18    Yeni
```

- Donut chart drawn with Compose `Canvas` (no chart library, no new dependency).
- Empty month: "Bu ay harcama yok" text instead of the chart and list.
- Task 1 = summary + chart. Task 2 = comparison with previous month, built on Task 1.

## Global Constraints
- Package `com.eren.smartexpense`, minSdk 26. Identifiers in English. Folder/file names: no Turkish characters, no spaces.
- Every user-visible text goes into `app/src/main/res/values/strings.xml` (Turkish). Nothing hard-coded in Kotlin.
- No new dependencies. If one were ever needed: via `gradle/libs.versions.toml` only.
- Teaching project: every new file starts with the project's Turkish header comment block (`Ne yapar:` / `Ne işe yarar:` / `Kullandığı dosyalar:` / `Bu dosyayı kullananlar:`), and Turkish inline comments explain each new Kotlin/Compose concept the first time it appears (as existing files like `HomeViewModel.kt` and `AddExpenseScreen.kt` do). When you change an existing file, update its header lists.
- Money is always `Long` kuruş; format with existing `formatAmount(kurus)` in `ui/util/Formatters.kt`.
- Never edit, stage or commit: `settings.gradle.kts`, `web/`, `.claude/`, `docs/EDIT-GUIDE.md`. Stage files by explicit path, never `git add -A`/`.`.
- Never uninstall the app or run `pm clear` (user's data on the emulator must stay).
- Commit messages in Turkish, ending with the line: `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`
- Build env (Git Bash): `export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"`. Verify with `./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest lintDebug`.

## Review Focus
1. Month boundaries: an expense on the 1st and on the last day of the month (incl. Feb 29 2028) belongs to that month only.
2. Empty current month but non-empty previous month (Task 2): list still shows categories with ₺0,00 and "−₺X ↓"; donut hidden or empty-state shown correctly.
3. Percentages: rounding must not crash or show >100; a month with one category shows %100.
4. Next-month arrow cannot go past the current month; rotation keeps the selected month (selected month lives in the ViewModel).
5. Dark theme: category colors and red/green difference colors readable on dark background.

---

### Task 1: Monthly summary screen with donut chart

**Files:**
- Create: `app/src/main/java/com/eren/smartexpense/ui/summary/MonthlySummary.kt`
- Create: `app/src/main/java/com/eren/smartexpense/ui/summary/CategoryColors.kt`
- Create: `app/src/main/java/com/eren/smartexpense/ui/summary/SummaryViewModel.kt`
- Create: `app/src/main/java/com/eren/smartexpense/ui/summary/SummaryScreen.kt`
- Create: `app/src/main/res/drawable/ic_pie_chart.xml` (Material "pie_chart" vector, 24dp, like existing `ic_photo_camera.xml`)
- Modify: `app/src/main/java/com/eren/smartexpense/ui/util/Formatters.kt` (add `formatMonthYear`)
- Modify: `app/src/main/java/com/eren/smartexpense/MainActivity.kt` (route `Routes.SUMMARY = "summary"`, icon button on home, summary composable)
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/com/eren/smartexpense/ui/summary/MonthlySummaryTest.kt`
- Test: `app/src/test/java/com/eren/smartexpense/ui/util/FormattersTest.kt` (add cases)
- Test: `app/src/androidTest/java/com/eren/smartexpense/ui/summary/SummaryScreenTest.kt`

**Interfaces (produces — Task 2 extends these):**
```kotlin
data class CategoryTotal(val category: Category, val amountInKurus: Long, val percent: Int)
data class MonthlySummary(val month: YearMonth, val totalInKurus: Long, val categories: List<CategoryTotal>)
fun buildMonthlySummary(expenses: List<Expense>, month: YearMonth): MonthlySummary
fun categoryColor(category: Category): Color          // fixed palette, one distinct color per Category
fun formatMonthYear(month: YearMonth): String          // "Aralık 2026" (Turkish month name, capitalized)
data class SummaryUiState(val summary: MonthlySummary, val canGoNext: Boolean, val isLoading: Boolean = true)
class SummaryViewModel(repository: ExpenseRepository, today: () -> LocalDate = LocalDate::now) {
    val uiState: StateFlow<SummaryUiState>; fun previousMonth(); fun nextMonth()
    companion object { val Factory: ViewModelProvider.Factory }   // same pattern as HomeViewModel.Factory
}
@Composable fun SummaryScreen(uiState: SummaryUiState, onPreviousMonth: () -> Unit, onNextMonth: () -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier)
```
Rules for `buildMonthlySummary`: only expenses with `YearMonth.from(date) == month`; one `CategoryTotal` per category with amount > 0; sorted by amount descending (ties: `Category` enum order); `percent` = round(amount * 100 / total) as Int (0..100); `totalInKurus` = sum.

- [ ] **Step 1: Write failing unit tests** in `MonthlySummaryTest.kt` (use a local `expense(amountKurus, date, category)` helper):
  - `only expenses of the given month are counted`: 2026-11-30 (10000), 2026-12-01 (2000), 2026-12-31 (3000), 2027-01-01 (5000) → month 2026-12 total 5000.
  - `amounts are summed per category and sorted descending`: GROCERY 1000+500, FOOD 2000, TRANSPORT 300 → order FOOD(2000), GROCERY(1500), TRANSPORT(300).
  - `percent is rounded share of total`: GROCERY 1, FOOD 2 → 33 and 67.
  - `single category is 100 percent`.
  - `empty month gives zero total and no categories`.
  - `leap day belongs to february`: 2028-02-29 counted in 2028-02, not 2028-03.
  - In `FormattersTest`: `formatMonthYear(YearMonth.of(2026, 12)) == "Aralık 2026"`, `formatMonthYear(YearMonth.of(2027, 1)) == "Ocak 2027"`.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests '*MonthlySummaryTest' --tests '*FormattersTest'` → Expected: compile FAIL (functions missing).
- [ ] **Step 3: Implement** `MonthlySummary.kt` and `formatMonthYear` (use `DateTimeFormatter.ofPattern("LLLL yyyy", Locale("tr"))` or equivalent, then capitalize first letter with Turkish locale).
- [ ] **Step 4: Run** same command → Expected: PASS.
- [ ] **Step 5: Implement** `CategoryColors.kt`, `SummaryViewModel.kt`:
  - `selectedMonth` is a private `MutableStateFlow<YearMonth>` starting at `YearMonth.from(today())`.
  - `uiState = combine(repository.expenses, selectedMonth) { … }.stateIn(viewModelScope, WhileSubscribed(5_000), initial)`.
  - `canGoNext = selectedMonth < YearMonth.from(today())`; `nextMonth()` does nothing when `!canGoNext`.
- [ ] **Step 6: Implement** `SummaryScreen.kt`:
  - `Scaffold` with `TopAppBar`: title "Özet", back arrow `Icons.AutoMirrored.Filled.ArrowBack` (or `Icons.Default.ArrowBack` if AutoMirrored isn't in material-icons-core) calling `onBack`.
  - Month row: ‹ IconButton (previous), `formatMonthYear` text, › IconButton (next, `enabled = canGoNext`). Use `Icons.AutoMirrored.Filled.KeyboardArrowLeft/Right` or core equivalents.
  - Total text "Toplam: ₺…" (string resource with `%1$s`).
  - If categories are empty: "Bu ay harcama yok". Else a private `DonutChart(categories, modifier.size(200.dp))` composable drawing `drawArc` segments with `Stroke(width)`, sweep = 360 * amount / total, colors from `categoryColor`, then a list: row with a color dot (`Box` + `CircleShape`), `stringResource(category.labelRes)`, `formatAmount`, "%{percent}".
  - Content-descriptions from strings (back, previous month, next month, chart).
- [ ] **Step 7: Wire navigation** in `MainActivity.kt`: `Routes.SUMMARY`; on the home Scaffold add a `topBar` with a `TopAppBar` (title = app name string) whose action is an `IconButton` with `painterResource(R.drawable.ic_pie_chart)`, content-description "Aylık özet", navigating to SUMMARY (guard `currentDestination?.route == Routes.HOME`, same as other buttons). In `composable(Routes.SUMMARY)`: `val summaryViewModel: SummaryViewModel = viewModel(factory = SummaryViewModel.Factory)` (inside this composable is fine — it is scoped to the back-stack entry), collect with `collectAsStateWithLifecycle`, `onBack = { navController.popBackStack() }`. Check `HomeScreen` doesn't already draw its own title that would duplicate; if it does, remove the duplicate there and fix `HomeScreenTest` accordingly.
- [ ] **Step 8: Compose test** `SummaryScreenTest.kt` (pattern of existing `AddExpenseScreenTest`): build a `SummaryUiState` directly:
  - `shows total and category rows`: GROCERY 150000 + FOOD 50000 → "Toplam: ₺2.000,00" (use `formatAmount` to build expected), "Market", "%75", "Yemek", "%25" displayed.
  - `empty month shows empty message`.
  - `next arrow disabled when canGoNext is false` (`assertIsNotEnabled`).
- [ ] **Step 9: Verify** `./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest lintDebug` → all green, lint 0 errors.
- [ ] **Step 10: Commit** (explicit paths) — message e.g. `Aylık özet ekranı: ay seçici, kategori toplamları ve halka grafik`.

### Task 2: Comparison with the previous month

**Files:**
- Modify: `ui/summary/MonthlySummary.kt`, `ui/summary/SummaryScreen.kt`, `ui/util/Formatters.kt`, `res/values/strings.xml`, `ui/theme/Color.kt` (green colors)
- Test: `MonthlySummaryTest.kt`, `FormattersTest.kt`, `SummaryScreenTest.kt` (add cases)

**Interfaces (changes Task 1's types):**
```kotlin
data class CategoryTotal(val category: Category, val amountInKurus: Long, val percent: Int, val previousAmountInKurus: Long) {
    val differenceInKurus: Long get() = amountInKurus - previousAmountInKurus
    val isNew: Boolean get() = previousAmountInKurus == 0L && amountInKurus > 0L
}
data class MonthlySummary(val month: YearMonth, val totalInKurus: Long, val categories: List<CategoryTotal>, val previousTotalInKurus: Long) {
    val totalDifferenceInKurus: Long get() = totalInKurus - previousTotalInKurus
}
fun formatDifference(differenceInKurus: Long): String   // +₺320,00 / −₺80,00 (U+2212 minus) / ₺0,00
```
Rules: previous month = `month.minusMonths(1)`. `categories` now includes every category with current > 0 **or** previous > 0. Sort: current amount desc, then previous amount desc, then enum order. `percent` stays share of the current total (0 when current total is 0). The donut uses only categories with `amountInKurus > 0`.

- [ ] **Step 1: Failing unit tests:**
  - `previous month amounts are attached per category`: Nov GROCERY 1000, Dec GROCERY 1500 → GROCERY previous 1000, difference +500, isNew false.
  - `category only in current month is new`.
  - `category only in previous month is listed with zero current`: Nov FOOD 800, Dec nothing for FOOD → FOOD row amount 0, difference −800, percent 0.
  - `january compares with december of previous year`.
  - `total difference`: previousTotal and totalDifference correct; empty current month with non-empty previous → total 0, categories non-empty.
  - `formatDifference`: 32000 → "+₺320,00", -8000 → "−₺80,00", 0 → "₺0,00" (build expected strings via `formatAmount` to avoid locale-space surprises).
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests '*MonthlySummaryTest' --tests '*FormattersTest'` → FAIL.
- [ ] **Step 3: Implement** the type changes and `formatDifference`; fix Task 1 tests/usages for the new constructor params.
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: UI:**
  - Under the total: "Geçen aya göre %1$s" + arrow ↑/↓ (no arrow when 0), shown only if `previousTotalInKurus > 0 || totalInKurus > 0`.
  - In each category row, right side: "Yeni" if `isNew`, else `formatDifference` + "↑"/"↓" (none when 0).
  - Colors: increase = `MaterialTheme.colorScheme.error`; decrease = a green from `Color.kt` — light `Color(0xFF2E7D32)`, dark `Color(0xFF81C784)`, picked with `isSystemInDarkTheme()`; zero/new = `onSurfaceVariant`.
  - Empty state: "Bu ay harcama yok" is shown instead of the donut only; the comparison list still appears when previous-month categories exist.
- [ ] **Step 6: Compose tests:** `shows increase and new labels` (GROCERY prev 1000 → 1500 shows formatDifference(500)+" ↑" text or contains; TRANSPORT new shows "Yeni"); `empty current month still lists previous categories` (FOOD prev 800 → shows "Bu ay harcama yok" and "Yemek").
- [ ] **Step 7: Verify** `./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest lintDebug` → green.
- [ ] **Step 8: Commit** — e.g. `Özet ekranına geçen ayla karşılaştırma eklendi`.
