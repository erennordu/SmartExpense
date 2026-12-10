# Menu, Settings, Notification settings, About and Onboarding Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the home ⚙️ dialog with a right-side drawer menu that opens full Settings, Notification settings, About (+ licenses, legal links) screens, add a 5-option accent color, user-chosen reminder time/days, and a 4-page first-run onboarding.

**Architecture:** Task 0 (controller) lays the foundation: new DataStore keys, `AccentColor` wired into `SmartExpenseTheme`, the drawer, NavHost routes, and **stub screens with final signatures** already wired in `MainActivity`. Tasks 1–4 then run in parallel worktrees; each fills in only its own files (disjoint ownership) and never edits `MainActivity.kt`. Task 5 integrates and verifies. Task 6 (publishing legal pages) waits for the patron's OK.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, Navigation Compose, DataStore Preferences, WorkManager 2.10.5, Room (no schema change), `HorizontalPager` (compose foundation).

**Spec:** `docs/superpowers/specs/2026-12-11-menu-settings-onboarding-design.md`

## Global Constraints
- Every user-visible string in `res/values/<file>.xml` (TR) **and** `res/values-en/<file>.xml` (EN); each task uses only its own strings file (listed per task).
- English identifiers; every new Kotlin file starts with a Turkish header comment block (what it does, who calls it, what it calls), like existing files.
- Dependencies only via `gradle/libs.versions.toml`.
- Never touch or commit `settings.gradle.kts`, `web/`, `.claude/`, `docs/EDIT-GUIDE.md`, `SmartExpense-logo.zip`.
- Room schema unchanged (DB stays version 4).
- Contact e-mail: `erennordu77@gmail.com`. Developer name: `Eren Ordu`.
- Legal URL base: `https://erennordu.github.io/SmartExpense/` with files `privacy-tr.html`, `privacy-en.html`, `terms-tr.html`, `terms-en.html`.
- Accent default = `BLUE` (today's `#2457D6` / dark `#9DB5FF`); options in UI order: PURPLE, BLUE, GREEN, ORANGE, PINK. Category colors (`CategoryVisuals.kt`) never change.
- Reminder defaults: enabled, 10:00, 3 days before, on due day = true. Days-before choices: 1, 2, 3, 5, 7.
- Agents: build only (`./gradlew -q compileDebugKotlin compileDebugAndroidTestKotlin` + their unit tests). Never install on / touch the emulator. Commit to their own branch.

## Review Focus
1. Changing the app language from the Settings screen recreates the Activity: the user must land back on Settings (NavHost back stack restored), not crash or jump to Home. → Task 5 emulator check.
2. Accent colors in dark theme: text on `primary` buttons must stay readable (≥4.5:1). → Task 0 unit test `accentPalette_onPrimaryContrastAtLeast4_5`.
3. Changing the reminder time on a day the reminder already went out must not send a second one. → Task 2 test `worker_secondRunSameDay_postsNothing`.
4. Rotating the phone mid-onboarding keeps the current page. → Task 4 uses `rememberPagerState` (saveable); test `onboarding_skipCallsFinish` plus Task 5 check.
5. CSV export with zero expenses produces a header-only file, not a crash; Turkish characters survive in Excel. → Task 1 test `csv_empty_hasHeaderOnly` and `csv_startsWithUtf8Bom`.

---

### Task 0: Foundation (controller does this on branch `menu-settings`)

**Files:**
- Create: `data/settings/AccentColor.kt`, `ui/menu/AppMenuDrawer.kt`, `res/values(-en)/strings_menu.xml`
- Create stubs (one `@Composable` each, `Text("TODO")` body + Scaffold with back arrow): `ui/settings/SettingsScreen.kt`, `ui/notifications/NotificationSettingsScreen.kt`, `ui/about/AboutScreen.kt`, `ui/about/LicensesScreen.kt`, `ui/onboarding/OnboardingScreen.kt`; stub `data/export/CsvExport.kt`
- Modify: `data/settings/SettingsRepository.kt`, `ui/theme/Color.kt`, `ui/theme/Theme.kt`, `ui/home/HomeScreen.kt` (⚙️ → ☰, `BudgetDialog` private → internal), `MainActivity.kt`, `MainViewModel.kt`, `data/ExpenseRepository.kt`, `data/local/ExpenseDao.kt`, `data/SubscriptionRepository.kt`, `data/RoomSubscriptionRepository.kt` (+ its DAO), `notifications/SubscriptionReminderWorker.kt` (signature only)
- Delete: `ui/settings/SettingsDialog.kt` (its strings stay if reused)
- Test: `app/src/test/.../data/settings/AccentColorTest.kt`

**Produces (exact interfaces Tasks 1–4 rely on):**
```kotlin
enum class AccentColor { PURPLE, BLUE, GREEN, ORANGE, PINK }
fun accentFromStored(stored: String?): AccentColor           // null/unknown -> BLUE
data class AccentPalette(val primary: Color, val onPrimary: Color, val primaryContainer: Color, val onPrimaryContainer: Color)
fun accentPalette(accent: AccentColor, dark: Boolean): AccentPalette
fun AccentColor.swatch(): Color                               // the light primary, for the picker dot

// AppSettings gains (defaults):
accentColor = AccentColor.BLUE, remindersEnabled = true, reminderHour = 10, reminderMinute = 0,
remindDaysBefore = 3, remindOnDueDay = true, onboardingSeen = false
// DataStore keys: accent_color, reminders_enabled, reminder_hour, reminder_minute, remind_days_before, remind_on_due_day, onboarding_seen
// SettingsRepository setters:
suspend fun setAccentColor(accent: AccentColor); suspend fun setRemindersEnabled(enabled: Boolean)
suspend fun setReminderTime(hour: Int, minute: Int); suspend fun setRemindDaysBefore(days: Int)
suspend fun setRemindOnDueDay(enabled: Boolean); suspend fun setOnboardingSeen(seen: Boolean)

fun SmartExpenseTheme(darkTheme: Boolean = isSystemInDarkTheme(), accent: AccentColor = AccentColor.BLUE, content: @Composable () -> Unit)

// Repos (Room @Query("DELETE FROM expenses") / ("DELETE FROM subscriptions")):
ExpenseRepository.deleteAll(); SubscriptionRepository.deleteAll()

// Stubs Tasks fill in (signatures are final; MainActivity already calls them):
@Composable fun SettingsScreen(settings: AppSettings, currentLanguage: LanguageOption, onBack: () -> Unit,
    onPickTheme: (ThemeMode) -> Unit, onPickAccent: (AccentColor) -> Unit, onPickLanguage: (LanguageOption) -> Unit,
    onSaveBudget: (Long?) -> Unit, onSetAmountsHidden: (Boolean) -> Unit,
    onExportCsv: (Uri) -> Unit, onDeleteAllData: () -> Unit, onShowOnboarding: () -> Unit)
@Composable fun NotificationSettingsScreen(settings: AppSettings, onBack: () -> Unit,
    onSetEnabled: (Boolean) -> Unit, onSetTime: (hour: Int, minute: Int) -> Unit,
    onSetDaysBefore: (Int) -> Unit, onSetOnDueDay: (Boolean) -> Unit)
@Composable fun AboutScreen(onBack: () -> Unit, onOpenLicenses: () -> Unit)
@Composable fun LicensesScreen(onBack: () -> Unit)
@Composable fun OnboardingScreen(onFinish: () -> Unit)
fun writeExpensesCsv(resolver: ContentResolver, uri: Uri, expenses: List<Expense>)   // stub: TODO()
fun scheduleDailyReminders(context: Context, hour: Int = 10, minute: Int = 0, replaceExisting: Boolean = false)
// MainViewModel gains: setAccentColor, setRemindersEnabled, setReminderTime, setRemindDaysBefore,
// setRemindOnDueDay, setOnboardingSeen, setMonthlyBudget (if missing), exportCsv(resolver, uri), deleteAllData()
```
Routes (in `MainActivity.Routes`): `settings`, `notification_settings`, `about`, `licenses`, `onboarding`. Screens enter with `slideInHorizontally { it }` and exit with `slideOutHorizontally { it }`.
When `settings.onboardingSeen == false`, `MainActivity` shows `OnboardingScreen` instead of the NavHost (the splash already waits for settings, so no flash). `onFinish` → `setOnboardingSeen(true)`; from the `onboarding` route, `onFinish` also pops back.
`onSetTime` in MainActivity → `viewModel.setReminderTime(h, m)` then `scheduleDailyReminders(context, h, m, replaceExisting = true)`.
Drawer: `ModalNavigationDrawer` inside `CompositionLocalProvider(LocalLayoutDirection provides Rtl)`; the drawer sheet and the app content each re-provide `Ltr`. Header: logo, "SmartExpense", `"Sürüm ${BuildConfig.VERSION_NAME}"`. Items: ⚙️ Ayarlar, 🔔 Bildirimler, ℹ️ Hakkında, 📖 Tanıtımı tekrar göster. Enable `buildConfig = true` only if not already on.

- [ ] **Step 1: Write failing test `AccentColorTest`**: `accentFromStored(null) == BLUE`, `accentFromStored("nonsense") == BLUE`, `accentFromStored("GREEN") == GREEN`, `accentPalette(BLUE, false).primary == Color(0xFF2457D6)`, `accentPalette(BLUE, true).primary == Color(0xFF9DB5FF)`, and `accentPalette_onPrimaryContrastAtLeast4_5`: for every accent and both modes, WCAG contrast(primary, onPrimary) ≥ 4.5 (compute with `androidx.core.graphics.ColorUtils.calculateContrast` or a local luminance helper).
- [ ] **Step 2:** Run `./gradlew -q testDebugUnitTest --tests "*AccentColorTest"` → FAIL (unresolved reference).
- [ ] **Step 3:** Implement everything in "Produces" above; pick non-BLUE tones that pass the contrast test.
- [ ] **Step 4:** Run the same test → PASS; `./gradlew -q compileDebugKotlin compileDebugAndroidTestKotlin` → no errors (fix any existing tests that referenced `onOpenSettings`/`SettingsDialog`).
- [ ] **Step 5:** Commit "Menü ve ayarlar: temel (vurgu rengi, çekmece, sayfa adresleri)".

---

### Task 1: Settings screen + CSV export (agent, branch `ms-settings`)

**Owns:** `ui/settings/SettingsScreen.kt`, `data/export/CsvExport.kt`, `res/values(-en)/strings_settings_screen.xml`, tests below. May read but not edit `ThemeDialog`, `LanguageDialog`, `HomeScreen.BudgetDialog`.
**Consumes:** Task 0 `SettingsScreen` signature, `AccentColor`, `swatch()`, `writeExpensesCsv` signature.

Behaviour: sections Görünüm (Tema row → `ThemeDialog`; Vurgu rengi row of 5 dots, selected has a ✓ ring, content descriptions = color names), Dil (row → `LanguageDialog`), Para (Aylık bütçe row → `BudgetDialog`; Tutarları gizle `Switch`), Veri (Dışa aktar → `rememberLauncherForActivityResult(CreateDocument("text/csv"))` with name `smartexpense-YYYY-MM-DD.csv` → `onExportCsv(uri)`; Tüm verileri sil → red confirm `AlertDialog` "Bu işlem geri alınamaz" → `onDeleteAllData()`), Diğer (Tanıtımı tekrar göster). After export show a snackbar "Dışa aktarıldı".
CSV: pure `fun expensesToCsv(expenses: List<Expense>): String` — UTF-8 BOM `﻿`, separator `;`, header `Tarih;Mağaza;Kategori;Tutar;Abonelik`, date `yyyy-MM-dd`, amount `125,50`, category = enum name, Abonelik `evet`/`hayır`, fields containing `;` `"` or newline are quoted with `"` doubled. `writeExpensesCsv` writes it via `resolver.openOutputStream(uri)`.

- [ ] **Step 1: Failing unit tests `CsvExportTest`**: `csv_empty_hasHeaderOnly` (== BOM + header + `\n`), `csv_startsWithUtf8Bom`, `csv_formatsRow` (Migros, 12550 kuruş, 2026-12-08, GROCERY, no sub → `2026-12-08;Migros;GROCERY;125,50;hayır`), `csv_quotesSemicolonAndQuote` (store `A;"B"` → `"A;""B"""`).
- [ ] **Step 2:** Run `./gradlew -q testDebugUnitTest --tests "*CsvExportTest"` → FAIL.
- [ ] **Step 3:** Implement `expensesToCsv`, `writeExpensesCsv`, then `SettingsScreen`.
- [ ] **Step 4:** Tests PASS; write device test `SettingsScreenTest` (compile only): tapping the GREEN dot calls `onPickAccent(GREEN)`; delete row shows the confirm dialog and only confirm calls `onDeleteAllData`. Compile `compileDebugAndroidTestKotlin`.
- [ ] **Step 5:** Commit "Ayarlar sayfası ve CSV dışa aktarma".

---

### Task 2: Notification settings + configurable reminders (agent, branch `ms-notifications`)

**Owns:** `ui/notifications/NotificationSettingsScreen.kt`, `notifications/*`, `data/subscriptions/UpcomingPayments.kt`, `res/values(-en)/strings_notification_settings.xml`, `UpcomingPaymentsTest`, `SubscriptionReminderWorkerTest`.
**Consumes:** Task 0 settings fields and `NotificationSettingsScreen` / `scheduleDailyReminders` signatures.

- Replace `REMIND_DAYS_BEFORE` with `fun paymentsToNotify(subscriptions: List<Subscription>, today: LocalDate, daysBefore: Int, onDueDay: Boolean): List<UpcomingPayment>` (daysLeft == daysBefore, or daysLeft == 0 when onDueDay). Update every caller (grep).
- `internal fun minutesUntilNextReminder(now: LocalDateTime, hour: Int, minute: Int): Long` (next occurrence strictly after `now`; equal time → +24h).
- `scheduleDailyReminders(..., replaceExisting)` uses `CANCEL_AND_REENQUEUE` when true, `KEEP` otherwise. Task 2 also owns `SmartExpenseApplication.kt`: on start it reads the stored hour/minute (in a coroutine) and calls `scheduleDailyReminders(context, hour, minute, replaceExisting = false)`.
- Worker: reads `settingsRepository.settings.first()`; if `!remindersEnabled` → `Result.success()` without posting and without writing `last_notified_date`; else uses `remindDaysBefore` / `remindOnDueDay`. Same-day guard (`last_notified_date`) unchanged.
- Screen: top warning card when `!hasNotificationPermission(context)` (re-checked on `ON_RESUME`), tap → `Settings.ACTION_APP_NOTIFICATION_SETTINGS` with `EXTRA_APP_PACKAGE`; Switch Abonelik hatırlatmaları; Hatırlatma saati row → Material3 `TimePicker` in a dialog (24h); Kaç gün önce row → dialog of radio rows 1,2,3,5,7; Ödeme günü de hatırlat Switch. Rows below the switch are disabled when reminders are off.

- [ ] **Step 1: Failing tests in `UpcomingPaymentsTest`**: `notify_oneDayBefore_andDueDay` (today 12th, subs due 12th and 13th, daysBefore=1, onDueDay=true → both), `notify_dueDayOff_excludesToday` (onDueDay=false → only the 13th), `notify_sevenDaysBefore`. New `ReminderTimeTest`: `minutesUntil_laterToday` (09:00 → 10:00 = 60), `minutesUntil_alreadyPassed` (10:30 → 08:15 next day = 1305), `minutesUntil_exactlyNow` (10:00 → 10:00 = 1440).
- [ ] **Step 2:** Run `./gradlew -q testDebugUnitTest --tests "*UpcomingPaymentsTest" --tests "*ReminderTimeTest"` → FAIL.
- [ ] **Step 3:** Implement functions, worker change, scheduling, screen.
- [ ] **Step 4:** Tests PASS. Add to `SubscriptionReminderWorkerTest` (compile only): `worker_secondRunSameDay_postsNothing` (run twice with prefs cleared once → second returns success and `last_notified_date` unchanged) and `worker_disabled_doesNotMarkDay` (set `remindersEnabled=false` via `SettingsRepository`, run, assert `last_notified_date` absent; restore setting in `finally`). Compile androidTest.
- [ ] **Step 5:** Commit "Bildirim ayarları: saat, kaç gün önce, ödeme günü".

---

### Task 3: About, licenses, legal pages (agent, branch `ms-about`)

**Owns:** `ui/about/*`, new `ui/about/LegalLinks.kt`, `legal/*.html` (repo root), `res/values(-en)/strings_about.xml`, tests below.
**Consumes:** Task 0 `AboutScreen` / `LicensesScreen` signatures.

- `LegalLinks.kt`: `const val LEGAL_BASE_URL = "https://erennordu.github.io/SmartExpense/"`, `const val CONTACT_EMAIL = "erennordu77@gmail.com"`, `fun privacyUrl(languageTag: String): String` / `fun termsUrl(languageTag: String)` (tag starting `tr` → `-tr.html`, anything else → `-en.html`), `fun playStoreUri(packageName)` = `market://details?id=…`, web fallback `https://play.google.com/store/apps/details?id=…`.
- About: logo, name, `"Sürüm %1$s (%2$d)"` from `BuildConfig`, "Geliştirici: Eren Ordu", rows Gizlilik politikası ↗, Kullanım koşulları ↗ (ACTION_VIEW), Geri bildirim gönder (ACTION_SENDTO `mailto:`, subject "SmartExpense geri bildirim (sürüm X)"), Uygulamayı puanla (market URI, catch `ActivityNotFoundException` → web URL), Açık kaynak lisansları ›. All intents guarded so a missing app never crashes (show a snackbar instead).
- Licenses: hand-written list of libraries actually in `libs.versions.toml` (name + license, e.g. "Room — Apache License 2.0", "Anthropic Java SDK — MIT"); verify each license against the library's repo/README, not memory.
- `legal/`: `index.html` (links to the four), `privacy-tr.html`, `privacy-en.html`, `terms-tr.html`, `terms-en.html`: plain, mobile-friendly, self-contained HTML (inline CSS, no external requests). Privacy content per the spec §5 (data stays on device; receipt photo goes to Anthropic for reading; no ads/tracking/analytics; contact e-mail; effective date 11 Aralık 2026; KVKK-aware wording). Terms: as-is service, AI reading may be wrong, user checks amounts, contact.

- [ ] **Step 1: Failing unit test `LegalLinksTest`**: `privacyUrl("tr-TR")` ends with `privacy-tr.html`; `privacyUrl("en")` → `privacy-en.html`; `termsUrl("de")` → `terms-en.html`; all start with `LEGAL_BASE_URL`.
- [ ] **Step 2:** Run `./gradlew -q testDebugUnitTest --tests "*LegalLinksTest"` → FAIL.
- [ ] **Step 3:** Implement `LegalLinks.kt`, screens, HTML files.
- [ ] **Step 4:** Test PASS. Device test `AboutScreenTest` (compile only): shows `BuildConfig.VERSION_NAME` and "Eren Ordu"; tapping licenses row calls `onOpenLicenses`. Compile androidTest.
- [ ] **Step 5:** Commit "Hakkında, lisanslar ve gizlilik/koşul sayfaları".

---

### Task 4: Onboarding (agent, branch `ms-onboarding`)

**Owns:** `ui/onboarding/*`, `res/values(-en)/strings_onboarding.xml`, `OnboardingScreenTest`.
**Consumes:** Task 0 `OnboardingScreen(onFinish)`; existing `hasNotificationPermission(context)`.

Per spec §6: `HorizontalPager` (4 pages, `rememberPagerState`), "Atla" top-right on pages 1–3 → `onFinish`, dot indicator (active dot wider, `primary` color), page 4 replaces dots with a full-width "Başla" button → `onFinish`. Each page: big emoji (🧾 📊 🔔 ✨, ~72sp) in a `primaryContainer` circle, title, one sentence, mini animated card (looping with `rememberInfiniteTransition`, ~2.4s; respect reduced motion: if animator duration scale is 0 show the end state). Page 3 button "Bildirimlere izin ver": API ≥ 33 uses `rememberLauncherForActivityResult(RequestPermission())` for `POST_NOTIFICATIONS`; when granted or API < 33 it shows "✓ Bildirimler açık" (disabled). Copy (TR): "Fişini çek, gerisini biz yapalım" / "Mağaza, tutar ve tarih kendiliğinden dolar." · "Harcamaların kendiliğinden ayrılsın" / "Kategorini ve bütçeni tek bakışta gör." · "Aboneliklerini unutma" / "Ödemeden önce haber verelim." · "Sor, cevaplasın" / "\"Bu ay markete ne kadar harcadım?\"". EN equivalents.

- [ ] **Step 1: Failing device tests `OnboardingScreenTest`** (compose rule): `onboarding_skipCallsFinish`; `onboarding_lastPageShowsStart` (swipe left 3×, "Başla" displayed, click → finish called once); `onboarding_firstPageTitleShown`.
- [ ] **Step 2:** `./gradlew -q compileDebugAndroidTestKotlin` → FAIL (stub has no such nodes is a runtime failure; compile must succeed — the controller runs these on the device in Task 5).
- [ ] **Step 3:** Implement the screen.
- [ ] **Step 4:** `./gradlew -q compileDebugKotlin compileDebugAndroidTestKotlin` → no errors.
- [ ] **Step 5:** Commit "İlk açılış tanıtımı".

---

### Task 5: Integrate and verify (controller)

- [ ] Merge `ms-settings`, `ms-notifications`, `ms-about`, `ms-onboarding` into `menu-settings`; resolve conflicts (should be none: disjoint files).
- [ ] Run `./gradlew -q testDebugUnitTest assembleDebug assembleDebugAndroidTest lintDebug installDebug installDebugAndroidTest`; lint errors = 0; device suite all green.
- [ ] Emulator (TR+EN, light+dark, never touching real expenses, never "Tüm verileri sil"): onboarding shows once, rotate mid-way keeps page, skip works; ☰ opens drawer from the right; each item opens its page; accent GREEN changes FAB/tab, back to BLUE; language switch from Settings returns to Settings; time change to a minute later reschedules (`dumpsys jobscheduler`), notifications page warning appears when permission revoked; About shows version and "Eren Ordu"; legal links open the browser (404 expected until Task 6, note it).
- [ ] Final whole-branch review, fix Critical/Important, commit. Screenshots to `design/screenshots/`.

### Task 6: Publish legal pages (controller, ONLY after the patron says yes)
- [ ] Create orphan branch `gh-pages` containing only the `legal/` files at its root; push; enable GitHub Pages from `gh-pages` (repo Settings → Pages, done by the patron or via `gh` if available); open each URL and confirm 200.
