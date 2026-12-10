# Upcoming Payments Implementation Plan

> **For agentic workers:** parallel agents, one per task, disjoint files. Agents compile only; controller runs all tests once at the end.

**Goal:** Home "Abonelikler" card with upcoming payments, daily reminder notifications, installments, new categories.
**Architecture:** Pure calc in `data/subscriptions/UpcomingPayments.kt` (done, 7d3dc78) shared by Home UI and a WorkManager `CoroutineWorker`. Room v3→v4 adds `remainingInstallments`.
**Spec:** docs/superpowers/specs/2026-12-10-upcoming-payments-design.md

## Global Constraints
- No destructive migration. Strings in values/ + values-en/ (each task its own new strings file, except Task A). Deps via libs.versions.toml.
- Turkish header comments, English identifiers. minSdk 26; notification permission only on API 33+.
- Never touch settings.gradle.kts, web/, .claude/, docs/EDIT-GUIDE.md.

## Review Focus
- Day 31 in a 30-day month / February → last day (nextPaymentDate uses chargeDateIn).
- Year boundary (Dec 30 → Jan payment).
- Finished installments never charged, listed, notified, or totaled.
- Permission denied → no crash, no repeated prompts.
- Amounts hidden → notification text omits amount.

### Task A — Categories (owner files: data/model/Category.kt, ui/components/CategoryVisuals.kt, data/ask/*, ui/summary/AnalysisText.kt, res values(-en)/strings.xml, data/model/SubscriptionIcon.kt, strings_subscriptions.xml, SampleData.kt if needed)
Add RENT 🏠 Kira, LOAN 💳 Kredi ve taksit, INSURANCE 🛡️ Sigorta (before OTHER); distinct colors; question-parser keywords/prompt; per-category Analysis strings; SubscriptionIcon LOAN 💳, INSURANCE 🛡️ (before OTHER). Unit tests for parser/category mapping where tests exist.

### Task B — Data + notifications (owner: data/local/*, data/RoomSubscriptionRepository.kt, data/subscriptions/SubscriptionCharging.kt, AppContainer.kt, SmartExpenseApplication.kt, notifications/*, AndroidManifest.xml, libs.versions.toml, app/build.gradle.kts, MigrationTest, unit tests)
MIGRATION_3_4; chargeDue skips finished, decrements remaining; UpcomingPaymentsTest; WorkManager daily worker at ~10:00 (chargeDue + notify via paymentsToNotify, once per day via DataStore/SharedPreferences marker, amounts hidden respected); channel; POST_NOTIFICATIONS in manifest; public `fun hasNotificationPermission(context)`.

### Task C — UI (owner: ui/home/*, ui/subscriptions/*, MainActivity.kt nav/permission request, ui/expenses/* only for opening Abonelikler view, new strings_home_subscriptions.xml)
Home card per spec (top 3, tags Bugün/Yarın/N gün sonra/date, "N taksit kaldı", empty invitation, Tümü › opens Expenses→Abonelikler); editor "Kalan taksit sayısı" optional field; list shows "N taksit kaldı"/"Tamamlandı"; monthly total excludes finished; request POST_NOTIFICATIONS once after first save (API 33+). Device test for home card.
