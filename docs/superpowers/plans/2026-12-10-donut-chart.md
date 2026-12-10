# Donut Chart Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Tappable animated donut chart of category shares at the top of the Analiz screen.
**Architecture:** Pure-Kotlin slice math (`DonutMath.kt`, unit-tested) + stateless composable `SpendingDonutCard` drawn with Compose `Canvas`, inserted into `SummaryScreen`'s LazyColumn.
**Tech Stack:** Kotlin, Jetpack Compose (Canvas, Animatable/animateFloatAsState, pointerInput), JUnit.
**Spec:** docs/superpowers/specs/2026-12-10-donut-chart-design.md

## Global Constraints
- No new dependencies. Strings in values/ + values-en/. English identifiers, Turkish header comments.
- Colors from `categoryColor(category)`. Amounts through `maskedAmount`.

## Review Focus
- Month with only previous-month spending (total 0) → no card, no crash (divide by zero).
- Single category = 100% → full ring, tap works.
- Tiny slice (<1%) still selectable via list row.
- Month change while a slice is selected → selection resets.
- Amounts hidden → no real amount in center text or content descriptions.

### Task 1: Slice math
**Files:** Create `app/src/main/java/com/eren/smartexpense/ui/summary/DonutMath.kt`; Test `app/src/test/java/com/eren/smartexpense/ui/summary/DonutMathTest.kt`
**Produces:** `data class DonutSlice(val category: Category, val amountInKurus: Long, val startAngle: Float, val sweepAngle: Float)`; `fun donutSlices(categories: List<CategoryTotal>): List<DonutSlice>` (only amount>0, order kept, start at -90°, sweeps sum to 360); `fun sliceIndexAt(slices: List<DonutSlice>, angleDegrees: Float): Int` (angle measured like Canvas: 0° = 3 o'clock, clockwise; returns -1 if none); `fun touchAngle(dx: Float, dy: Float): Float` (atan2 → degrees in [-90, 270)).
- [ ] Tests: empty/zero-total → empty list; zero-amount category excluded; two slices 75/25 → sweeps 270/90, starts -90/180; one slice → 360; sliceIndexAt at -89° → 0, at 200° → 1; touchAngle(0,-1) = -90, (1,0)=0, (0,1)=90, (-1,0)=180.
- [ ] Run `./gradlew -q testDebugUnitTest --tests "*DonutMathTest*"` → FAIL, implement, → PASS. Commit.

### Task 2: Composable + wiring
**Files:** Create `ui/summary/SpendingDonutCard.kt`; Modify `ui/summary/SummaryScreen.kt` (new item after TitleRow when `summary.totalInKurus > 0`); strings `analysis_donut_title` (Harcama dağılımı / Spending breakdown), `analysis_donut_total` (Toplam / Total), `analysis_donut_share` (%%%1$d pay / %1$d%% of total), `analysis_donut_row_description` ("%1$s, yüzde %2$d, %3$s"); Test `androidTest/.../ui/summary/SpendingDonutCardTest.kt`.
**Consumes:** Task 1 API.
- `SpendingDonutCard(summary: MonthlySummary, modifier)`: `var selected by rememberSaveable(summary.month) { mutableIntStateOf(-1) }`; grow animation `Animatable(0f)` keyed on month (700 ms); per-slice stroke width/alpha via `animateFloatAsState` (300 ms; 26dp→34dp, alpha 1→0.35); Canvas `drawArc` with `Stroke`, `pointerInput(detectTapGestures)` → touchAngle + radius check (inside ring band ± margin) → toggle; center texts via Box overlay; legend rows clickable with semantics contentDescription; selected row background `primary.copy(alpha=.10f)`.
- [ ] Device test: center shows "Toplam" initially; clicking a legend row shows that category name in center (testTag "donut_center_title"); clicking again returns to "Toplam".
- [ ] Build `./gradlew -q assembleDebug assembleDebugAndroidTest lintDebug`; commit.

### Task 3: Verify
- [ ] Full unit + device suite, lint 0; emulator screenshot of Analiz with donut and a tapped slice (don't edit real data).
