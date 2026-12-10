# Borçlarım (Debts) — Design

Date: 2026-12-11 · Status: approved by patron (manager mode) · Branch: `debts`

## Intent and why
Today taksit/kredi live inside the subscription form ("Aylık tutar" + optional "Kalan taksit sayısı").
Users get confused: for a phone bought in 12 installments they think of the **total price**, not the
monthly amount, and "kalan taksit" is ambiguous. Credit card statements don't fit at all.
Goal: a separate **Borçlarım** area where a user can enter any debt easily and understand at a glance
what they owe.

## Goals
- New **Borçlarım** page, first item in the ☰ drawer menu.
- Three debt kinds, chosen **before** the form: **Taksitli alışveriş**, **Kredi**, **Kart ekstresi**.
  Each kind has its own simple form with plain-language questions and a live summary sentence.
- New **Borçlarım** card on Home, directly below the Abonelikler card.
- Debts appear in payment reminders (notifications).
- Existing installment subscriptions move to Borçlarım automatically (no data loss).
- Subscriptions become pure recurring payments (installment field removed from that form).
- TR + EN strings for everything.

## Non-goals
- No interest / APR calculation, no bank integration, no payoff planner.
- Card statement has **no amount** and is never charged (see anti-goal).
- No per-debt custom category or icon picker.

## Anti-goals
- **Double counting:** a card statement must never create an expense (purchases are already entered
  one by one). Installment purchase shows a note: "Toplamı ayrıca harcama olarak girme".
- Losing or changing existing user data during migration.

## Approaches considered
1. Same Abonelikler page, two sections — keeps one screen, but debts still feel like subscriptions.
2. **Separate Borçlarım page in the menu + home card — chosen by patron** for a clear mental split.
3. Only relabel the existing form — rejected: cannot express card statements or total-price purchases.

Storage (my call): **extend the existing `subscriptions` table** with a `kind` column instead of a new
table. Reason: charging, upcoming-payment math, reminders and "delete all data" already work on this
table; a second table would duplicate all of it. Cost if wrong: the class name `Subscription` also
holds debts (documented in header comments).

## Data model
`Subscription` gains:
- `kind: PaymentKind` — enum `SUBSCRIPTION, INSTALLMENT_PURCHASE, LOAN, CARD_STATEMENT`, default `SUBSCRIPTION`.
  Stored as text (Room `Converters`), unknown text → `SUBSCRIPTION`.
- `totalInstallments: Int?` — only for `INSTALLMENT_PURCHASE` (to show "4/12").
- `totalPriceInKurus: Long?` — only for `INSTALLMENT_PURCHASE` (exact edit prefill).

Existing fields keep their meaning: `amountInKurus` = monthly amount (0 for card statement),
`dayOfMonth` = payment day / statement due day, `remainingInstallments` (null only for subscriptions
and card statements), `lastChargedMonth`.

Room version 4 → 5, `MIGRATION_4_5`:
- `ALTER TABLE subscriptions ADD COLUMN kind TEXT NOT NULL DEFAULT 'SUBSCRIPTION'`
- `ALTER TABLE subscriptions ADD COLUMN totalInstallments INTEGER` (nullable)
- `ALTER TABLE subscriptions ADD COLUMN totalPriceInKurus INTEGER` (nullable)
- `UPDATE subscriptions SET kind = 'LOAN' WHERE remainingInstallments IS NOT NULL`
Migration test required (rows kept, legacy installment row becomes LOAN).

## Behaviour per kind
| Kind | User enters | Stored | Charged monthly as expense? |
|---|---|---|---|
| Taksitli alışveriş | Ne aldın?, toplam fiyat, kaç taksit (1..999), kaç taksitini ödedin (0..total-1), ödeme günü | amount = round-half-up(total / count) kuruş; total = count; remaining = count − paid | Yes, category `LOAN`, until finished |
| Kredi | Kredinin adı, aylık taksit, kaç taksit kaldı (1..999), ödeme günü | amount, remaining | Yes, category `LOAN`, until finished |
| Kart ekstresi | Kartın adı, son ödeme günü | amount = 0, remaining = null | **Never** |

- `isDue` returns false for `CARD_STATEMENT`.
- "Kaç taksitini ödedin" helper: "Bu ayki taksiti ödediysen onu da say; yeni aldıysan 0 yaz."
  Existing rule `initialLastChargedMonth` still applies (if payment day already passed this month, this
  month counts as done) — consistent with the helper text.
- Finished debts (remaining 0) show "Tamamlandı", sorted to the bottom, excluded from totals/upcoming.

## Forms (validation)
- Save is disabled while invalid; an invalid field shows a short error under it
  (e.g. "Ödediğin taksit, toplam taksitten az olmalı", "Tutar 0'dan büyük olmalı", "Gün 1-31 olmalı").
- Live summary (green box):
  - Purchase: "Ayda ₺2.000 ödeyeceksin. 9 taksit kaldı, son taksit Eylül 2027."
  - Loan: "Ayda ₺3.250, toplam kalan borç ₺29.250. Son taksit Eylül 2027."
  - Card: "Her ayın 20'sinden önce sana hatırlatacağız."
- Notes (amber box): purchase → don't enter the total as an expense; card → why no amount.
- Editing: tap a debt → same form for its kind, prefilled; Delete with confirm (past expenses stay).
  For a purchase being edited, "kaç taksitini ödedin" is prefilled as total − remaining.
- Rotation-safe (`rememberSaveable`). Amount parsing reuses `parseAmountToKurus` / `formatAmountForInput`.
- Hidden-amounts setting (göz ikonu) masks amounts on the page and card like elsewhere.

## Borçlarım page
- Top bar "Borçlarım" with back; summary: "Toplam kalan borç ₺X" (sum of amount × remaining over
  unfinished purchase+loan) and "Ayda ₺Y" (sum of monthly amounts of unfinished purchase+loan).
- List rows: kind emoji (🛍️ purchase, 🏦 loan, 💳 card), name, detail line
  (purchase "₺2.000/ay · 4/12 taksit · her ayın 15'i"; loan "₺3.250/ay · 9 taksit kaldı · her ayın 1'i";
  card "Son ödeme her ayın 20'si"), finished → "Tamamlandı".
- Empty state: invitation text + "Borç ekle".
- FAB "Borç ekle" → kind chooser (bottom sheet or dialog with three described options) → that kind's form.

## Home card
Below Abonelikler card. Title "Borçlarım" + "Tümü ›" (opens Borçlarım). Line
"Kalan borç ₺X · ayda ₺Y"; "Yaklaşan ödemeler" up to 3 nearest unfinished debts incl. card statements
(card shows no amount, label "Ekstre son ödeme"); today/tomorrow tag uses the warning color.
Empty: short invitation + "Borç ekle" (same pattern as the Abonelikler empty card).
The Abonelikler card and Subscriptions page show only `kind == SUBSCRIPTION`.

## Navigation
- `AppMenuItem.DEBTS` first in the drawer (emoji 💳, "Borçlarım") → route `debts`.
- Home card "Tümü ›" → same route.

## Notifications
The daily reminder worker includes debts. Card statement texts are specific:
title "%1$s ekstresinin son ödeme günü %2$d gün sonra" / "…bugün", text "Ödemeyi unutma." —
never "harcamalarına eklendi". Loans/purchases use the existing payment texts.

## Testing
- Unit: amount split (rounding), totals, `isDue` false for card, upcoming includes card,
  migration SQL (instrumented MigrationTest 4→5), form validation helpers (pure functions).
- Compose: kind chooser opens the right form; purchase form summary + validation; card form has no
  amount; Borçlarım list + empty state; home card shows debts; subscriptions list excludes debts.
- Full unit + device suite + lint at the end; emulator check without touching the user's real expenses.

## Rulings after builder check (my calls)
1. **Counting rule (loan and purchase):** "kalan" = installments not yet paid; "ödediğin" = already paid.
   The app's existing day rule decides this month: if the payment day has already passed this month,
   this month counts as paid (`initialLastChargedMonth`) and is not charged; otherwise it is charged on
   the day. Helper texts say exactly this:
   loan "Ödeme günü bu ay geçtiyse bu ayki taksiti sayma"; purchase "Ödeme günü bu ay geçtiyse bu ayki
   taksiti de say; yeni aldıysan 0 yaz". "Son taksit" month = first unpaid month + (remaining − 1),
   where first unpaid month = this month if `lastChargedMonth` ≠ this month, else next month.
   Known edge (accepted): paying early before the payment day still gets charged that day.
2. **Editing keeps** `id` and `lastChargedMonth`; the entered remaining replaces the stored one.
3. **Migrated rows keep** their `category` and `icon`; charging always uses the row's stored category.
   New debts get category `LOAN`. Debt forms don't show a category picker.
4. **Purchase total stored:** add `totalPriceInKurus: Long?` (purchase only) in `MIGRATION_4_5`, used to
   prefill "Toplam fiyat" exactly on edit. Totals still use amount × remaining.
5. Loans and legacy rows never show "n/m"; only purchases with `totalInstallments` do. Legacy rows with
   remaining 0 show "Tamamlandı".
6. Repository keeps one flow of all rows; filtering by `kind` happens in ViewModels / UI-state builders.
   `chargeDue`, the reminder worker and "delete all data" operate on all rows.

## Left to the builder
Exact composable/file split, bottom sheet vs dialog for the chooser, copy polish within the tone above.
