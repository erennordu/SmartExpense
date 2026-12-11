# Navbar and home polish: implementation plan (design included)

> **For agentic workers:** Use superpowers:executing-plans. Work in a git worktree on branch `navbar-polish` cut from `main`. Steps use `- [ ]`.

**Goal:** Give the bottom bar a floating capsule with a center scan button and a tab-switch animation. Remove the row headers on the home page, and replace the home card open/close animation with a staggered one.

**Architecture:** Compose UI only. No data, ViewModel or Room changes.
- The Material `NavigationBar` and the `ScanReceiptButton` FAB in `MainActivity.kt` are replaced by one custom composable, `AppBottomBar`, in a new file `ui/components/AppBottomBar.kt`.
- The home row headers (`HomeRowHeader`) are removed, and the row toggle arrow moves into the right-hand card of each row.

**Tech stack:** Kotlin, Jetpack Compose, Material 3, Compose animation (`animateDpAsState`, `spring`, `Animatable`, `AnimatedVisibility` / `animateEnterExit`).

## Design (approved by the user on 2026-12-12 from mockups)

### 1. Home page: no row headers
- Delete the "Para durumu" and "Düzenli ödemeler" labels and the thin divider line. The `HomeRowHeader` row is gone.
- The four cards stay in a 2×2 grid with 8 dp gaps, and the gap between the two rows becomes 8 dp.
- The row toggle arrow moves to the **top-right corner of the right-hand card** of each row:
  - top row: the "🎯 Bütçe" card
  - bottom row: the "🔁 Abonelikler" card
- The arrow is a small tinted chip (primaryContainer-ish background, primary color "▾", radius 8 dp). The touch target is at least 48 dp, so wrap it in `IconButton` or use `minimumInteractiveComponentSize`.
- Tapping the arrow toggles that row's two cards, like today. Tapping anywhere else on a card opens the card's page, like today.
- The card title must not run under the arrow: give the right card's title row end padding.
- Keep the test tags `home_top_row_toggle` and `home_bottom_row_toggle` on the arrow buttons.
- Keep the content descriptions. They now include the row name, which TalkBack loses with the header gone. New strings in TR and EN: "Para durumu kartlarını aç/kapat" and "Düzenli ödeme kartlarını aç/kapat". The old `home_row_top_label` and `home_row_bottom_label` may be reused inside them or deleted.
- Large font (fontScale ≥ 1.3, single column): the arrow sits on the second card of each row (Bütçe, Abonelikler). The behaviour is the same.
- Row state persistence (DataStore), the urgent yellow dot and the masked amounts are unchanged.

### 2. Card open/close animation: "B · Kademeli" (staggered)
This replaces the current 200 ms `expandVertically + fadeIn` in `HomeCardShell`.
- **Closing:**
  1. The detail lines fade out and slide about 10 dp to the left, one after another, bottom line first, with a 45 ms stagger. Each line takes about 200 ms.
  2. After about 200 ms the card height shrinks to the title-only height over 380 ms, with `FastOutSlowInEasing`.
- **Opening:**
  1. The card height grows first, over 380 ms.
  2. Starting at about 180 ms, the lines fade in and slide in from about −10 dp, one after another, top line first, with a 55 ms stagger.
- **Arrow:** it rotates 180° over 350 ms with ease-in-out. While the row is closed, its chip background is slightly brighter.
- **Implementation hint:** keep `AnimatedVisibility` for the height. Give each direct detail line its own enter/exit with a delay by index, via `Modifier.animateEnterExit` in `AnimatedVisibilityScope` or a small `StaggeredLine(index)` wrapper. Update the callers in `HomeScreen.kt` / `HomeIncomeCard.kt` / `HomeBudgetCard.kt` and the others so that each line is wrapped.
- The system "remove animations" setting must still work. Compose scales durations by the animator scale, so do not hard-code around it.

### 3. Bottom bar: "C · Ortada tarama" (floating capsule)
- **Shape:** a floating capsule 60 dp high, with 12 dp horizontal and 12 dp bottom margin above the system navigation inset.
  - Fully rounded, filled with the `surface` colour plus a 1 dp `outlineVariant` border.
  - It replaces `AppNavigationBar` (the Material `NavigationBar`) and its top divider.
- **Layout:** five slots: Ana sayfa · Harcamalar · [center button] · Analiz · Asistan. The center slot is about 76 dp wide; the four tabs share the rest equally.
- **Tabs:**
  - Emoji icon (same `Tab.emoji` as today) above a label (labelSmall, `maxLines = 1`).
  - "Harcamalar" will not fit. Add a new short label string, `nav_expenses_short` = "Harcama" (TR) / "Expenses" (EN), and use it only in the bar. Screen titles keep `nav_expenses`.
  - Selected tab: the label is primary-coloured and semibold, and the icon is at full opacity.
  - Unselected tab: the label is onSurfaceVariant and the icon is dimmed (about 0.65 alpha).
- **Center button:**
  - A primary-coloured circle 62 dp across with a 5 dp ring in the background colour. It is lifted so its centre sits on the capsule's top edge (about −30 dp).
  - Icon: **a scan frame**, four rounded corner brackets plus one horizontal line in the middle, in the onPrimary colour. Build it as an `ImageVector` (`ui/components/ScanFrameIcon.kt`) from the 24×24 path:
    - corners: `M4 8V5a1 1 0 0 1 1-1h3`, `M16 4h3a1 1 0 0 1 1 1v3`, `M20 16v3a1 1 0 0 1-1 1h-3`, `M8 20H5a1 1 0 0 1-1-1v-3`
    - middle line: `M8 12h8`
    - stroke width 2.2, round caps and joins
  - On tap it opens the same add sheet the FAB opens today (`showAddSheet = true`): Fotoğraf çek / Galeriden seç / Elle gir.
  - Content description: `scan_fab` ("Fiş tara").
  - It is visible on all four tabs, including the empty home state; the empty state's own "İlk fişini tara" button stays.
  - When pressed, it scales to 0.9.
- **Remove** `ScanReceiptButton` and the Scaffold `floatingActionButton` from `MainActivity`. Other screens keep their own FABs; Debts and Income use their own `ExtendedFloatingActionButton`, so do not touch them.
- **Tab switch animation:**
  - A rounded "pill" (secondary/primaryContainer tint, about 46 dp high, radius 23 dp) sits behind the selected tab. It slides to the new tab with `spring(dampingRatio ≈ 0.6, stiffness ≈ Spring.StiffnessMediumLow)`; animate its x offset and width with `animateDpAsState`.
  - The newly selected icon does a small bounce: scale 1 → 1.25 → 1 and translationY 0 → −3 dp → 0 over about 350 ms (`Animatable`, keyed on the selected route).
  - The label colour animates with `animateColorAsState` over about 250 ms.
  - Switching between the four tab screens crossfades over about 180 ms (`fadeIn` / `fadeOut` as the tab destinations' enter/exit transitions). Sub-pages keep their existing slide-in.
- **Accessibility:** each tab is `Role.Tab` with `selected` semantics and its full label (`nav_expenses` for TalkBack, not the short label). The center button is `Role.Button`.
- **Snackbar:** it still shows directly above the bar, as today, and must not be covered by the raised center button. Leave enough gap.
- **Content padding:** nothing floats over the content any more except the raised half of the center button, so `FabContentBottomPadding` (`ui/components/FabSpacing.kt`) drops from 104 dp to about 40 dp. Check that the last expense row on Home and Harcamalar is fully visible and tappable above the bar. Update the comment on that constant.

## Global constraints
- Strings go in `values/` (TR) and `values-en/` (EN). No hard-coded user-visible text.
- Identifiers are in English; header and explanatory comments are in Turkish, matching the existing files.
- **Do not touch** `settings.gradle.kts`, `web/`, `.claude/`, `docs/EDIT-GUIDE.md`, `SmartExpense-logo.zip` or `local.properties`. Stage files explicitly. The commit trailer is `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **Emulator:**
  - Never uninstall the app. Never run `pm clear` or `connectedDebugAndroidTest` (it uninstalls and wipes the DB).
  - Install with `adb install -r`, and run device tests with `adb shell am instrument -w com.eren.smartexpense.test/androidx.test.runner.AndroidJUnitRunner`.
  - adb is at `/c/Users/Eren/AppData/Local/Android/Sdk/platform-tools/adb.exe`.
  - Never open, edit or delete the user's real expenses (Migros ₺125,50 and Kahve ₺75,50).
- **Build:** `JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"`. Gate: `./gradlew -q testDebugUnitTest assembleDebug lintDebug assembleDebugAndroidTest`, which must exit 0.

## Review focus
1. The arrow touch target overlaps the card's own click: tapping the arrow must only toggle, never open the page.
2. Rapid double taps on the arrow mid-animation must not leave half-visible lines or a wrong final height.
3. On a small phone (360 dp wide) with Turkish labels, no tab label is cut off or wraps.
4. The snackbar ("… silindi · GERİ AL") stays readable and tappable above the bar, and is not hidden behind the raised circle.
5. Large font (fontScale 1.3+) and TalkBack: each arrow says which row it toggles, and the tabs read their full names.

## Tasks

### Task 1: Home row headers out, arrow into the right card, staggered animation
**Files:**
- `ui/home/HomeCardParts.kt`: `HomeCardShell` gets an optional `toggle: (@Composable () -> Unit)?` slot at the top-right, plus the staggered details. `HomeRowHeader` is removed.
- `ui/home/HomeScreen.kt`: `HomeGrid`.
- The home card files that pass `details`.
- `res/values*/strings_home.xml`

- [ ] Update or add the Compose UI tests in `app/src/androidTest/.../ui/home/`:
  - The `home_top_row_toggle` button exists inside the Bütçe card.
  - Tapping it hides the Bütçe and Gelir–Gider details and does NOT navigate.
  - Tapping it again shows them.
  - The text "Para durumu" no longer exists on the home page.
  - Adapt the existing tests that referenced the header.
- [ ] Implement as in Design §1 and §2.
- [ ] Gate passes; run the device home tests with `am instrument -e class ...`. Commit.

### Task 2: Floating bottom bar with the center scan button and the tab animation
**Files:**
- Create `ui/components/AppBottomBar.kt` and `ui/components/ScanFrameIcon.kt`.
- Modify `MainActivity.kt`: replace `AppNavigationBar` and `ScanReceiptButton`, remove the Scaffold FAB, and add the tab fade transitions.
- Modify `ui/components/FabSpacing.kt`.
- Add the strings `nav_expenses_short` in TR and EN.

- [ ] Compose UI tests:
  - The bar shows four tabs and a center button described "Fiş tara".
  - Tapping the center button opens the add sheet (Fotoğraf çek / Galeriden seç / Elle gir visible).
  - Tapping "Analiz" selects it (the `selected` semantics move).
  - Adapt the existing tests that found the FAB by `scan_fab` text.
- [ ] Implement as in Design §3.
- [ ] Gate passes. Run the full device suite via `am instrument`. Commit.

### Task 3: Verify on the emulator and take screenshots
- [ ] On the emulator (not with real data edits), check:
  - Home open and closed, both rows.
  - Arrow taps.
  - Tab switching (watch the pill slide and the icon bounce).
  - Center button → sheet.
  - Harcamalar: the last row is visible above the bar.
  - A delete-undo snackbar shows above the bar. Undo it right away; delete ONLY a test row you created and then remove.
- [ ] Save `design/screenshots/navbar-yeni.png` (home open) and `design/screenshots/ana-sayfa-kapali-yeni.png` (both rows closed), then commit them.
- [ ] Report the commit hashes, the gate exit code and the device test count. **Do not push or merge.**
