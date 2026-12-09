# HCI redesign: design

Date: 2026-12-09.
- The user chose the HCI design: `design/hci/mockup.html`, with screenshots in `design/screenshots/hci/`, a copy on the Desktop, and `SmartExpense_HCI_ekranlar`. All new features are included.
- Execution as the user asked: one foundation agent first, then 6 agents in parallel (one per page). I manage, review and merge.
- The user delegated every decision ("sana bıraktım müdür"), so all choices below are my calls.

## Intent
The app should look and behave like the HCI design, where every screen is justified by an HCI principle:
- Nielsen
- Fitts
- Hick/Miller
- WCAG
- "undo instead of confirm"

Success means the app on the emulator matches the HCI screenshots in layout, colour, wording and behaviour, in both light and dark themes and in both languages, with all tests green.

## Goals
1. **Visual system:** the HCI colour tokens and typography, with tabular numerals for amounts. The light and dark palettes come from the mockup CSS (listed below).
2. **Bottom navigation:** four tabs (Ana sayfa / Harcamalar / Analiz / Asistan), plus a large "📷 Fiş tara" extended FAB on Home and Expenses that opens the existing camera/gallery/manual sheet.
3. **Home (screen 1):**
   - a month chip
   - the big month total, with a ▲/▼ chip versus the previous month
   - a **monthly budget** bar showing "used %" and "left"
   - an **eye toggle** that hides amounts
   - a gear that opens settings (the language dialog for now)
   - the "En çok değişen" top 3 categories, with an "Analiz ›" link
   - the last expense, with a "Tümü ›" link
4. **Expenses (screen 4, new):**
   - grouped by day ("BUGÜN · 25 KASIM", "DÜN · …", "23 KASIM")
   - category filter chips and search
   - a visible ⋮ menu per row (Düzenle / Sil)
   - a snackbar with **GERİ AL** after save and after delete
   - a "✨ fişten" marker on rows that came from a scan
5. **Analysis (screen 5):**
   - a one-paragraph text summary
   - the "En çok değişen 4 kategori", each with horizontal bars for this month (filled) and the previous month (hatched), a direct value label and a ▲/▼ chip
   - "Tüm kategoriler (N) ›" to expand to all categories
   - ◀ Month ▶ navigation
   - no pie chart
6. **Assistant (screen 6):** the existing chat restyled to the HCI look.
7. **Receipt review / form (screen 3):**
   - the "✨ Yapay zekâ fişi okudu" banner
   - one card per field, each with "✓ Emin" or "⚠ Kontrol et" plus a reason; uncertain cards are yellow
   - category chips with the "✨ önerilen" suggestion and recently used categories first
   - a fixed bottom bar with Vazgeç and Kaydet, and the "Yapay zekâ hata yapabilir…" note
   - the same screen restyled for manual add and edit
8. **Camera intro (screen 2):** a one-time explanation before the first camera use (what is sent, why), with "Devam" and "Şimdi değil".
9. **Empty state (screen 7) and error state (screen 8):** reusable composables used by Home and Expenses when there is no data, and by scan/ask failures.

## Non-goals
- No backend.
- No Room schema change, unless one is needed for the "fişten" marker (see Decisions).
- No change to the Claude ask prompt logic.

## Anti-goals
- Breaking existing behaviour:
  - add, edit and delete
  - scan without a key, which shows a message
  - ask
  - language switching
  - the dark-mode launch without a white flash
- Losing user data.
- Text that appears in only one language.

## Approaches considered
- **A. One agent builds everything sequentially:** no conflicts, but slow, and the user explicitly wanted 6 parallel agents.
- **B. Six agents in parallel on the same checkout:** they would overwrite shared files (`strings.xml`, `Theme`, `MainActivity`). Rejected.
- **C. (chosen) Foundation first, then six parallel agents in separate git worktrees, each with strict file ownership.** The foundation creates everything shared, including stubs for things one screen agent builds and another calls. I merge the branches one by one.

## Decisions (my calls)
- **Colours:**
  - Fixed brand colours with `dynamicColor = false`.
  - Tokens from the mockup, light / dark:
    - bg #F6F7FA / #121212
    - surface #FFFFFF / #1E1F24
    - surfaceVariant #EDEFF4 / #2A2B31
    - text #1A1C22 / #E6E7EB
    - text2 #545A68 / #A9ADB8
    - outline #DADDE5 / #34363D
    - primary #2457D6 / #9DB5FF
    - onPrimary #FFFFFF / #0E1A3D
    - primaryContainer #E3EAFB / #26304D
    - up (increase, red) #C62828 / #FF8A80, upContainer #FDECEA / #3B2220
    - down (decrease, green) #1B7F3B / #81D99A, downContainer #E6F4EA / #1C3324
    - warn #7A4D00 / #FFD27A, warnContainer #FFF1CC / #3A3018, warnBorder #E0A800 / #C99A2E
    - ai #6B4BD8 / #C3B2FF, aiContainer #EFEAFD / #2C2645
  - The tokens that don't fit the Material scheme are exposed through `MaterialTheme.extraColors` (a CompositionLocal).
- **Category look:**
  - Each category has an emoji icon in a tinted rounded square, with the colour from the Okabe–Ito palette:
    - GROCERY 🛒
    - FOOD 🍽️
    - TRANSPORT 🚌
    - BILLS 🧾
    - SHOPPING 🛍️
    - HEALTH 💊
    - ENTERTAINMENT 🎬
    - OTHER 📦
  - This lives in one shared place.
- **Amount hiding:**
  - A global `amountsHidden` setting, provided by a CompositionLocal.
  - Every amount on every screen is drawn with a shared `AmountText`, which shows "•••• ₺" when hidden.
  - The setting persists.
- **Settings storage:** a `SettingsRepository` on Jetpack DataStore Preferences, a new dependency added by the foundation. It holds:
  - `monthlyBudgetInKurus: Long?`
  - `amountsHidden: Boolean`
  - `cameraIntroSeen: Boolean`
- **Budget entry:** tapping the budget area on Home opens a dialog with an amount field that uses `parseAmountToKurus`. When there is no budget, Home shows "Bütçe belirle".
- **Undo:**
  - Delete shows a snackbar "<store> silindi · GERİ AL"; GERİ AL re-inserts the same expense.
  - Save (add) shows a snackbar "<store> harcaması kaydedildi · GERİ AL"; GERİ AL deletes it.
  - The snackbar host is app-level (`LocalAppSnackbar`), and the FAB moves above it, which Scaffold does.
- **"✨ fişten" marker:** this needs to know an expense came from a scan.
  - The foundation adds `fromReceipt: Boolean = false` to `Expense`, with Room migration v→v+1 (`ALTER TABLE ADD COLUMN … DEFAULT 0`) and a migration test.
  - This is the only schema change, and existing data must survive.
- **Confidence:**
  - Claude's receipt schema adds `uncertainFields` (an array of "storeName" / "total" / "date" / "category") and `uncertaintyNote` (a short Turkish reason).
  - `ScannedReceipt` carries these values.
  - A missing value counts as certain.
- **Top changes:** a pure function `topChanges(summary, n)` that sorts categories by the absolute difference against last month. It lives in the shared summary model (foundation) because both Home (n=3) and Analysis (n=4) use it.
- **Strings:**
  - Each agent puts its new strings in its own file, `res/values/strings_<area>.xml` plus `res/values-en/strings_<area>.xml`.
  - Nobody edits the existing `strings.xml` in the parallel phase.
  - Strings that end up unused get cleaned up by the manager afterwards.
- **Settings entry:** a gear in the Home top bar replaces the ⋮ menu and opens the existing language dialog.
- **Navigation:**
  - Routes are `home`, `expenses`, `analysis` (the old `summary` screen) and `ask`, plus `add_expense`, `edit_expense/{id}` and `camera_intro`.
  - The bottom bar shows only on the four tab routes.
  - The old home icons for chat and the pie chart are removed, because the tabs replace them.

## Done when
- The unit tests, device tests and lint all pass with 0 errors.
- The existing user data survives the migration.
- Each screen matches its HCI screenshot on the emulator in light and dark themes and in Turkish and English.
