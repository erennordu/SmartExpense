# HCI details (7 missing items) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add the 7 details from the HCI screenshots that the first HCI pass missed.

**Architecture:**
- Task 1 (foundation) changes every shared signature and the `MainActivity` wiring, and delivers item 7 in full.
- Tasks 2–5 then run in parallel worktrees. Each task owns its files.

**Tech Stack:** Kotlin, Jetpack Compose, Material 3, Room, Anthropic Java SDK.

**Spec:**
- Screenshots: `design/screenshots/hci/*_light_notes.png`. The same files are in `C:\Users\Eren\Desktop\SmartExpense_HCI_ekranlar\`.
- Mockup: `design/hci/mockup.html`.
- Earlier spec: `docs/superpowers/specs/2026-12-09-hci-design-design.md`.

The user's words: "tasarım sana attığım gibi olsun, herhangi farklı tasarım istemiyorum" and "önce beyaz temelli olanı yapsınlar, koyu moda ben deyince".

## Global Constraints
- **Match the light screenshot exactly:** layout, spacing, shapes, wording, emoji. Do not invent extra UI. Where the screenshot shows nothing (for example an expanded state), use the plainest solution built from existing components.
- **Light theme only, for now.** Use only existing theme tokens (`MaterialTheme.colorScheme.*`, `MaterialTheme.extraColors.*`, `categoryColor`). Add no new colours. Do no dark-mode tuning or checking; the user will ask for dark later.
- **Text:**
  - Every user-visible string goes in `res/values/strings_<area>.xml` (TR) and `res/values-en/strings_<area>.xml` (EN).
  - Identifiers are in English.
  - Do not edit `res/values/strings.xml`.
- **Amounts:**
  - Draw amounts only with `AmountText` / `maskedAmount`, so the eye toggle hides them.
  - The format stays "₺810,00" (`formatAmount`).
- **Comments:** Every touched file keeps its Turkish header block (Ne yapar / Ne işe yarar / Kullandığı dosyalar / Bu dosyayı kullananlar). Update that block when callers change. Comments are in Turkish and beginner-friendly (the user is learning).
- **Dependencies:** No new dependency. Versions live only in `gradle/libs.versions.toml`.
- **Off-limits:** Never touch `settings.gradle.kts`, `web/`, `.claude/` or `docs/EDIT-GUIDE.md`.
- **Tests and checks:**
  - androidTests read expected strings from `composeTestRule.activity`, not `targetContext`. The app locale is tr; the emulator is en-US.
  - Build:
    ```
    export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"; ./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest lintDebug
    ```
  - Must end with 0 lint errors:
    ```
    grep -c 'severity="Error"' app/build/reports/lint-results-debug.xml
    ```
- **Commits:** End each commit message with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

## Review Focus
1. **Hidden amounts:** Any new amount (basis list, inline bars) must show "•••• ₺" when amounts are hidden, with the TalkBack description "Tutar gizli".
2. **Empty basis:** An answer whose basis is empty (no matching expense) shows no "Dayandığı harcamalar (0)" row and no "Bu nasıl hesaplandı?" chip.
3. **Bad thumbnail:** If the receipt photo is missing or unreadable, the banner still shows, without an image, and nothing crashes. The photo is decoded off the main thread, small (≤ about 300 px).
4. **Old Claude reply:** A reply with no `unreadableReason`, or an unknown value, behaves exactly as today (generic text and tips).
5. **Highlight:** The highlight disappears when the snackbar ends. An edit, as opposed to an add, highlights nothing.

---

### Task 1: Foundation: wiring, shared types, and "Nasıl çalışır?" (item 7)

**Files:**
- Modify: `MainActivity.kt`, `ui/addexpense/ExpenseFormRoute.kt`, `ui/expenses/ExpensesRoute.kt`, `ui/ask/AskRoute.kt`, `ui/home/HomeRoute.kt`, `ui/home/HomeScreen.kt`, `ui/states/StateViews.kt`, `ui/states/ScanErrorSheet.kt` (signature only), `ui/scan/ReceiptScanState.kt`, `ui/scan/ReceiptScanViewModel.kt`, `data/receipt/ScannedReceipt.kt`, `data/receipt/ReceiptScanner.kt`, strings_home / strings_states.
- Test: `androidTest/.../ui/states/StatesTest.kt` and/or `HomeScreenTest.kt`.

**Produces (exact signatures later tasks rely on):**
- `enum class UnreadableReason { DARK, BLURRY, CROPPED, NOT_A_RECEIPT }` in `data/receipt/ScannedReceipt.kt`.
- `ScannedReceipt` gains `val unreadableReason: UnreadableReason? = null` as its last parameter, with a default.
- `ReceiptScanException.Unreadable(val reason: UnreadableReason? = null)`. Existing `Unreadable()` calls keep compiling.
- `ReceiptScanState.Error(@StringRes messageRes: Int, kind: ScanErrorKind, val reason: UnreadableReason? = null)`. `ReceiptScanViewModel` fills `reason` from the caught `Unreadable`.
- `ScanErrorSheet(kind, reason: UnreadableReason? = null, onRetake, onManual, onLater, onDismiss)`. The new parameter is accepted; Task 5 uses it. MainActivity passes `state.reason`.
- `ExpenseFormRoute(..., receiptImageUri: Uri? = null)`. MainActivity passes `scanViewModel.lastUri` while `scanState` is Loading/Success/Error and no expense is being edited; otherwise it passes null. The route forwards it to `AddExpenseScreen(receiptImageUri = …)`; add that parameter (default null, unused until Task 3).
- `ExpensesRoute(onEditExpense, onScanReceipt, onAddManually, highlightedExpenseId: Long? = null)`. The route passes it to `ExpensesScreen(highlightedExpenseId = …)`; add that parameter (default null, unused until Task 4).
  - MainActivity keeps `var highlightedExpenseId by remember { mutableStateOf<Long?>(null) }`.
  - After a successful **add** it is set to the new id. It returns to null when `showUndo` returns (undo or timeout). Edits never set it.
- `AskRoute(onEditExpense: (Long) -> Unit)`. MainActivity navigates to the edit route, as Home does. Task 2 uses this from the basis list.
- **Item 7, complete:**
  - `EmptyStateView` gains `footerLinkLabel: String? = null` and `onFooterLink: (() -> Unit)? = null`. The link is drawn centered under the footer as a primary-coloured text button, at least 48 dp tall.
  - Home's empty state passes "Nasıl çalışır?" / "How does it work?" (strings_home).
  - `HomeRoute` gains `onHowItWorks: () -> Unit`. MainActivity navigates to `camera_intro`, even if the intro was already seen. On that screen, "Şimdi değil" / ✕ simply goes back. "Kamerayı aç" behaves as today.
- [ ] Test: the empty Home shows the "Nasıl çalışır?" link, and clicking it calls `onHowItWorks`.
- [ ] Full build and lint (Global Constraints). Commit.

### Task 2: Assistant (items 1, 2, 3)

**Files (owned):** `data/ask/SpendingAnswer.kt`, `ui/ask/*`, `res/values*/strings_assistant.xml`, new `ui/components/ComparisonBars.kt`, `ui/summary/SummaryScreen.kt` (only to switch to the shared bars). Tests: `test/.../data/ask/SpendingAnswerTest.kt`, `androidTest/.../ui/ask/AskScreenTest.kt`, `SummaryScreenTest.kt` must stay green.

**Interfaces:**
- **Consumes** `AskRoute(onEditExpense)` from Task 1.
- **Produces:** every `SpendingAnswer` except `Unsupported` carries `basis: List<Expense>`, the expenses the number was computed from, newest first.
  - `Compare`: both periods, newest first.
  - `TopCategory`: every filtered expense in the period, not only the winning category.
  - `TopExpense`: every filtered expense.

**Item 1, "Dayandığı harcamalar (N)" (screenshot 6):**
- Inside each answer bubble with a non-empty basis, add a full-width rounded row on `surfaceVariant`: 📄, "Dayandığı harcamalar (N)", and › at the end.
- Tapping it opens a `ModalBottomSheet` titled "Dayandığı harcamalar (N)" with rows like the Harcamalar list: CategoryIcon, store, category · date, and an `AmountText` on the right.
- Tapping a row closes the sheet and calls `onEditExpense(id)`.

**Item 2, "Bu nasıl hesaplandı?":**
- When the last message is an Answer with a non-empty basis, the "Sonraki soru" chips start with "Bu nasıl hesaplandı?".
- Tapping it opens the same basis sheet for that last answer. It does NOT send a question to Claude.
- The existing example chips follow it.

**Item 3, inline bars:**
- For `Compare` answers, draw under the sentence two rows, as in screenshot 6:
  - Label, then the filled bar for this period, then the amount on the right.
  - Label, then the hatched bar for the compared period, then the amount.
- The bar colour is `categoryColor(category)` when the query has a category, otherwise `colorScheme.primary`.
- Labels:
  - A period that is exactly one month uses the month name (as Analysis does).
  - Any other period uses a short range text (reuse `describePeriod` / `periodText` helpers).
- Move the Analysis bar row (filled / hatched, shared scale, accessibility text) into `ui/components/ComparisonBars.kt`. Make `SummaryScreen` use it, so both screens are identical.

- [ ] Unit tests (RED first):
  - basis contents for Total, Compare, TopCategory and TopExpense, including empty.
  - device tests:
    - basis row shown with the right N;
    - hidden for empty basis;
    - sheet lists the expenses with masked amounts when hidden;
    - chip opens the sheet;
    - Compare shows two bars.
- [ ] Full build and lint. Commit.

### Task 3: Receipt thumbnail in the review banner (item 4)

**Files (owned):** `ui/addexpense/AddExpenseScreen.kt`, `ui/addexpense/ExpenseFormParts.kt`, `res/values*/strings_form.xml`. Test: `AddExpenseScreenTest.kt`.

**Consumes:** `AddExpenseScreen(receiptImageUri: Uri?)` from Task 1.

**What to build:**
- In `ScanBanner`, at the left, show the photo as in screenshot 3:
  - about 56×72 dp, rounded 8 dp, a 1 dp outline border;
  - `ContentScale.Crop`;
  - contentDescription "Fiş fotoğrafı".
- Then the existing ✨ text.
- Decode the image off the main thread (`produceState` + `Dispatchers.IO`) with a downsampled `BitmapFactory` decode to ≤ about 300 px. Reuse `calculateInSampleSize` from `ImageLoader.kt`, read-only.
- If the URI is null or decoding fails, show the banner without an image.
- Make the decoder injectable, or put it behind a small function, so the device test can pass a bitmap.

- [ ] Device tests: the thumbnail is shown when an image is given; the banner still shows with a null or broken URI.
- [ ] Full build and lint. Commit.

### Task 4: Highlight the newly saved row (item 5)

**Files (owned):** `ui/expenses/ExpensesScreen.kt`, `ui/expenses/ExpensesRoute.kt` (body only, keep Task 1's signature), `res/values*/strings_expenses.xml`. Test: `ExpensesScreenTest.kt`.

**Consumes:** `ExpensesScreen(highlightedExpenseId: Long?)` from Task 1.

**What to build:**
- The row whose id equals `highlightedExpenseId` gets a `primaryContainer` background in a rounded (12 dp) shape that spans the row with a small horizontal inset, exactly as in screenshot 4.
- Fade the colour in and out with `animateColorAsState`.
- If the row is not visible, scroll the list to it once (`LazyListState.animateScrollToItem`).

- [ ] Device tests: the highlighted row has the highlight (expose a semantics flag or test tag); other rows do not; null highlights nothing.
- [ ] Full build and lint. Commit.

### Task 5: Real reason on the "Fiş okunamadı" sheet (item 6)

**Files (owned):** `data/receipt/ClaudeReceiptScanner.kt`, `data/receipt/ReceiptParser.kt`, `ui/states/ScanErrorSheet.kt` (body), `res/values*/strings_states.xml`. Tests: `ReceiptParserTest.kt`, `ClaudeReceiptScannerTest.kt`, `StatesTest.kt`.

**Consumes:** `UnreadableReason`, `ScannedReceipt.unreadableReason`, `Unreadable(reason)` and `ScanErrorSheet(reason)` from Task 1.

**Claude side:**
- The JSON schema gains an optional `unreadableReason`, a string enum: DARK, BLURRY, CROPPED, NOT_A_RECEIPT, or null.
- The prompt says: if the receipt cannot be read, leave the fields null and set `unreadableReason` to the main cause.

**Parser:** reads the field; an unknown value becomes null.

**Scanner:** when `unreadableReason != null` and both store and total are null, it throws `Unreadable(reason)`.

**Sheet:**
- The subtitle comes from the reason:
  - DARK: "Fotoğraf çok karanlık görünüyor."
  - BLURRY: "Fotoğraf bulanık görünüyor."
  - CROPPED: "Fişin bir kısmı fotoğrafta görünmüyor."
  - NOT_A_RECEIPT: "Bu fotoğrafta bir fiş görünmüyor."
- The 💡 tip card holds 3 tips per reason. DARK uses exactly the screenshot 8 text: "Işığı artır ya da flaşı aç" / "Fişi düz bir zemine koy" / "Fişin tamamı çerçevede olsun". The other reasons get similar short, blame-free tips.
- A null reason keeps today's text and tips.

- [ ] Tests (RED first):
  - the parser reads each reason, and an unknown value becomes null;
  - the scanner turns a reason-only reply into `Unreadable(reason)`;
  - the device test shows the DARK subtitle and tips.
- [ ] Full build and lint. Commit.
