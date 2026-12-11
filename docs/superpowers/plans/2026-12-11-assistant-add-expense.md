# Asistanda harcama ekleme: uygulama planı

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Kullanıcı asistana "dün Migros'a 250 TL ekle" yazınca sohbette bir öneri kartı çıksın; Kaydet harcamayı yazsın (Geri al ile), Düzenle harcama formunu dolu açsın.

**Architecture:** Mevcut hat (soru → Claude → `SpendingQuery` → ViewModel) korunur. Claude yalnızca yeni `ADD_EXPENSE` türünde alanları doldurur; kod doğrular (`buildExpenseDraft`), ViewModel öneri balonunu yönetir, yazma yalnızca kullanıcı Kaydet'e basınca `ExpenseRepository` üzerinden olur.

**Tech Stack:** Kotlin, Jetpack Compose, Room, Jackson (JSON), Anthropic Java SDK, JUnit4 (`app/src/test`).

**Spec:** `docs/superpowers/specs/2026-12-11-assistant-add-expense-design.md`

## Global Constraints

- Tanımlayıcı ve dosya adları İngilizce; kullanıcıya görünen metin yalnızca `res/values/strings_assistant.xml` (tr) ve `res/values-en/strings_assistant.xml` (en) içinde, kodda gömülü metin yok.
- Para her yerde kuruş (`Long`); `Double` yok.
- Claude'a yalnızca soru cümlesi ve bugünün tarihi gider; harcama verisi gitmez.
- Bağımlılık sürümleri yalnızca `gradle/libs.versions.toml` içinde.
- Her dosya başındaki "Ne yapar / Kullandığı dosyalar / Kullananlar" yorum bloğu bu projenin kuralı: yeni dosyalara da yazılır, değişen dosyalarda güncellenir.
- Kullanıcı sıfırdan öğreniyor: her adımda yeni Kotlin/Android kavramı kısaca açıklanır, dosyaların birbirini nasıl çağırdığı söylenir.
- Dokunulmayacak: `settings.gradle.kts`, `web/`, `.claude/`, `docs/EDIT-GUIDE.md`, `SmartExpense-logo.zip`. `git add -A` kullanma; yalnızca değiştirdiğin dosyaları ekle.
- Derleme için terminalde `JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"` ayarla.

## Review Focus

1. Tutarsız cümle ("kahve ekle"): kart çıkmaz, "ne kadardı?" benzeri yönlendirme çıkar (Task 3, 4).
2. Tutar sıfır ya da negatif, ya da tarih bugünden sonra ("yarın"): kart çıkmaz (Task 3).
3. Kaydet'e art arda iki kez basmak: tek kayıt oluşur (Task 4).
4. Kaydedilmiş karta tekrar Kaydet ya da Geri alınmış karta Geri al: işlem yapılmaz (Task 4).
5. Eski soru türleri (TOTAL, COMPARE vb.) ve `UNSUPPORTED` aynen çalışmaya devam eder (Task 1, 4).

---

### Task 1: Sorgu modeli ve JSON okuyucu

**Files:**
- Modify: `app/src/main/java/com/eren/smartexpense/data/ask/SpendingQuery.kt`
- Modify: `app/src/main/java/com/eren/smartexpense/data/ask/SpendingQueryParser.kt`
- Modify: `app/src/main/java/com/eren/smartexpense/data/ask/SpendingAnswer.kt` (yalnızca `when` dalı)
- Test: `app/src/test/java/com/eren/smartexpense/data/ask/SpendingQueryParserTest.kt`

**Interfaces:**
- Produces: `QueryType.ADD_EXPENSE`; `SpendingQuery` yeni alanlar `amountInKurus: Long? = null`, `note: String? = null`, `needsClarification: Boolean = false`.
- Produces: `parseSpendingQueryJson` bu üç alanı okur. `amountInKurus` yalnızca JSON tam sayısıysa ve > 0 ise dolu, değilse null. `needsClarification` yalnızca JSON boolean `true` ise true.

- [ ] **Step 1: Failing testler.** `SpendingQueryParserTest` içine: `parses add expense with amount store and date` (type ADD_EXPENSE, store "Migros", from "2026-12-10", amountInKurus 25000 → alanlar dolu), `add expense with non integer amount gets null amount`, `add expense with negative amount gets null amount`, `needsClarification true is read`, `existing total query keeps needsClarification false and null amount`.
- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests "*SpendingQueryParserTest"` → derleme hatası/FAIL beklenir.
- [ ] **Step 3:** `QueryType`'a `ADD_EXPENSE` ekle; `SpendingQuery`'ye üç alan; `parseSpendingQueryJson` içinde `tree.get("amountInKurus")?.takeIf { it.isIntegralNumber && it.asLong() > 0 }`. `answerQuery`'de `QueryType.ADD_EXPENSE -> SpendingAnswer.Unsupported` (hesap yolu bu türü işlemez; ViewModel Task 4'te araya girer).
- [ ] **Step 4:** Aynı komut → PASS. Tüm ask testleri: `--tests "*data.ask*"` → PASS (regresyon).
- [ ] **Step 5: Commit** (`SpendingQuery.kt`, `SpendingQueryParser.kt`, `SpendingAnswer.kt`, test) — `feat: ADD_EXPENSE query type and fields`.

### Task 2: Claude talimatı ve şema

**Files:**
- Modify: `app/src/main/java/com/eren/smartexpense/data/ask/ClaudeQuestionParser.kt` (`buildQuestionInstruction`, `buildOutputFormat`)
- Test: `app/src/test/java/com/eren/smartexpense/data/ask/ClaudeQuestionParserTest.kt`

**Interfaces:**
- Consumes: Task 1'in alanları.
- Produces: şema üç yeni zorunlu alan taşır: `amountInKurus` (`integer` ya da `null`), `note` (`string` ya da `null`), `needsClarification` (`boolean`). Talimatta `ADD_EXPENSE` türü anlatılır.

- [ ] **Step 1: Failing test:** `instruction describes ADD_EXPENSE with kurus and clarification rules` — `buildQuestionInstruction("kahve ekle", today)` çıktısı `ADD_EXPENSE`, `amountInKurus` ve `needsClarification` içerir.
- [ ] **Step 2:** testi çalıştır → FAIL.
- [ ] **Step 3:** Talimata `ADD_EXPENSE` maddesi ekle. İçerik: "ekle / kaydet / girdim / harcadım" gibi KAYIT cümleleri; tutarı kuruş tam sayı yaz (250 TL = 25000); tarih belirtilmediyse `from` null; mağaza `store`; kategori listeden; tutar ya da mağaza yoksa `needsClarification` true; harcama toplamı soran cümleler hâlâ `TOTAL`. Örnek cümleler ver (biri tutarsız). `buildOutputFormat`'ta `fields` haritasına üç alan ekle (hepsi `required` kalır).
- [ ] **Step 4:** testi çalıştır → PASS.
- [ ] **Step 5: Commit** — `feat: teach Claude the ADD_EXPENSE query`.

### Task 3: Taslak doğrulama

**Files:**
- Create: `app/src/main/java/com/eren/smartexpense/data/ask/ExpenseDraft.kt`
- Test: `app/src/test/java/com/eren/smartexpense/data/ask/ExpenseDraftTest.kt`

**Interfaces:**
- Consumes: `SpendingQuery` (Task 1), `Category`, `Expense`.
- Produces:
  - `data class ExpenseDraft(val storeName: String, val amountInKurus: Long, val date: LocalDate, val category: Category, val note: String?)`
  - `sealed interface DraftResult { data class Ready(val draft: ExpenseDraft) : DraftResult; data object NeedsDetails : DraftResult }`
  - `fun buildExpenseDraft(query: SpendingQuery, today: LocalDate): DraftResult`
  - `fun ExpenseDraft.toExpense(): Expense` (id 0, `fromReceipt = false`, `subscriptionId = null`)
- Kurallar: `needsClarification` true, `amountInKurus` null, `store` boş → `NeedsDetails`; tarih = `query.from ?: today`; tarih `today`'den sonraysa `NeedsDetails`; kategori `query.category ?: Category.OTHER`.

- [ ] **Step 1: Failing testler:** `complete query becomes Ready`, `missing amount needs details`, `blank store needs details`, `needsClarification needs details`, `future date needs details`, `missing date defaults to today`, `missing category becomes OTHER`, `toExpense keeps kurus and is not from receipt`.
- [ ] **Step 2:** `--tests "*ExpenseDraftTest"` → FAIL.
- [ ] **Step 3:** `ExpenseDraft.kt`'yi yaz (dosya başı yorum bloğuyla).
- [ ] **Step 4:** → PASS.
- [ ] **Step 5: Commit** — `feat: validate expense drafts in code`.

### Task 4: ViewModel ve öneri durumu

**Files:**
- Modify: `app/src/main/java/com/eren/smartexpense/ui/ask/ChatMessage.kt`
- Modify: `app/src/main/java/com/eren/smartexpense/ui/ask/AskViewModel.kt`
- Modify: `gradle/libs.versions.toml` ve `app/build.gradle.kts` (yalnızca `kotlinx-coroutines-test` test bağımlılığı; sürüm mevcut coroutines sürümüyle aynı olmalı)
- Test: `app/src/test/java/com/eren/smartexpense/ui/ask/AskViewModelTest.kt`

**Interfaces:**
- Consumes: Task 3 (`buildExpenseDraft`, `toExpense`), `QuestionParser`, `answerQuery`.
- Produces:
  - `sealed interface SuggestionStatus { data object Pending; data class Saved(val expenseId: Long); data object Undone }`
  - `ChatMessage.ExpenseSuggestion(val id: Long, val draft: ExpenseDraft, val status: SuggestionStatus = Pending)`
  - `AskViewModel(parser, expenses, saveExpense: suspend (Expense) -> Long, deleteExpense: suspend (Expense) -> Unit, today: () -> LocalDate = { LocalDate.now() })`
  - `fun confirmSuggestion(messageId: Long)`, `fun undoSuggestion(messageId: Long)`
  - `ask`, `ADD_EXPENSE` gelince `buildExpenseDraft`: `Ready` → `ExpenseSuggestion`, `NeedsDetails` → `ChatMessage.Error(R.string.assistant_add_needs_details)`. `Factory` `saveExpense`/`deleteExpense`'i `application.container.expenseRepository`'den bağlar.
- Kural: `confirmSuggestion` yalnızca `Pending` ise yazar; `undoSuggestion` yalnızca `Saved` ise siler (silinen `Expense`, kaydedilen id ile kurulur).

- [ ] **Step 1: Failing testler** (sahte `QuestionParser`, sayaçlı sahte `saveExpense`): `add expense question produces a pending suggestion`, `needs details produces an error bubble`, `confirm saves once even if called twice`, `undo deletes the saved expense`, `undo on pending does nothing`, `total question still produces an answer`.
- [ ] **Step 2:** → FAIL (derlenmez).
- [ ] **Step 3:** `ChatMessage`'a tür ve durumu ekle; `AskViewModel` yeni kurucu parametreleri ve iki fonksiyon. Çift basma koruması `_uiState.update` içinde durum kontrolüyle (mevcut `isAsking` kalıbı gibi). `Dispatchers.setMain` test kurulumu.
- [ ] **Step 4:** `--tests "*AskViewModelTest"` ve `--tests "*ui.ask*"` → PASS.
- [ ] **Step 5: Commit** — `feat: suggestion state and confirm/undo in AskViewModel`.

### Task 5: Kart arayüzü, metinler ve "Düzenle" bağlantısı

**Files:**
- Modify: `app/src/main/java/com/eren/smartexpense/ui/ask/AskScreen.kt` (balon çizimi + yeni callback'ler)
- Modify: `app/src/main/java/com/eren/smartexpense/ui/ask/AskRoute.kt`
- Modify: `app/src/main/java/com/eren/smartexpense/ui/addexpense/AddExpenseScreen.kt` (yeni `prefill: Expense? = null` parametresi)
- Modify: `app/src/main/java/com/eren/smartexpense/MainActivity.kt` (ask → add_expense geçişi) ve `MainViewModel.kt` (taslağı taşıyan durum)
- Modify: `app/src/main/res/values/strings_assistant.xml`, `app/src/main/res/values-en/strings_assistant.xml`

**Interfaces:**
- Consumes: Task 4'ün `ChatMessage.ExpenseSuggestion`, `confirmSuggestion`, `undoSuggestion`.
- Produces: `AskScreen(..., onConfirmSuggestion: (Long) -> Unit, onUndoSuggestion: (Long) -> Unit, onEditSuggestion: (ExpenseDraft) -> Unit)`; `AskRoute(onEditExpense, onEditDraft: (ExpenseDraft) -> Unit)`; `AddExpenseScreen(..., prefill: Expense? = null)` yalnızca başlangıç değerlerini doldurur ve düzenleme modu AÇMAZ (id 0 güncelleme sanılmasın; yeni kayıt olarak kaydeder).
- Metin anahtarları (tr+en): `assistant_suggestion_title`, `assistant_suggestion_save`, `assistant_suggestion_edit`, `assistant_suggestion_saved`, `assistant_suggestion_undo`, `assistant_suggestion_undone`, `assistant_add_needs_details`. Kart satır etiketleri için mevcut mağaza/tutar/tarih/kategori metinleri varsa onlar kullanılır, yoksa yeni anahtar.

- [ ] **Step 1:** Metinleri iki dilde ekle (tasarımdaki örnekler: "Şunu kaydedeyim mi?", "Kaydet", "Düzenle", "Kaydedildi", "Geri al", "Geri alındı", "Tutarı yazar mısın? Örneğin: dün Migros'a 250 TL ekle").
- [ ] **Step 2:** `AssistantBubbleContent`'te `ExpenseSuggestion` için kartı çiz (satırlar: mağaza, tutar `formatAmount`, tarih, kategori; düğmeler `Pending`'de Kaydet/Düzenle, `Saved`'de "Kaydedildi" + Geri al, `Undone`'da "Geri alındı"). `when` kapsayıcı olduğu için derleyici eksik dalı gösterir.
- [ ] **Step 3:** `AddExpenseScreen`'e `prefill` ekle (alan başlangıçları `expenseToEdit ?: prefill`); `MainViewModel`'e geçici taslak durumu; `MainActivity`'de `onEditDraft` taslağı ayarlayıp `add_expense` adresine gider ve form kaydedilince/iptal edilince taslağı temizler.
- [ ] **Step 4:** `./gradlew assembleDebug testDebugUnitTest` → derlenir, testler PASS.
- [ ] **Step 5: Commit** — `feat: expense suggestion card in the assistant`.

### Task 6: Emülatörde doğrulama

- [ ] **Step 1:** Uygulamayı emülatörde çalıştır (kullanıcı Android Studio'dan ▶; `local.properties`'te API anahtarı olmalı).
- [ ] **Step 2:** Şu cümleleri dene ve sonucu not et: "dün Migros'a 250 TL ekle" (kart: Migros, 250,00 TL, dünün tarihi, Market), "kahve ekle" (kart yok, yönlendirme), "yarın 100 TL benzin ekle" (kart yok), "bu ay markete ne kadar harcadım?" (eski cevap aynen), Kaydet → harcama listesinde göründü mü, Geri al → kayboldu mu, Düzenle → form dolu açıldı ve kaydedince tek kayıt.
- [ ] **Step 3:** Haiku yetmezse (tutar ya da tarih yanlış çıkıyorsa) `ClaudeQuestionParser` model adını `claude-sonnet-5-5` yap ve aynı cümleleri tekrar dene; sonuç ve model kararı kullanıcıya bildirilir.
- [ ] **Step 4:** `./gradlew test assembleDebug` → temiz. Commit (yalnızca bu planın dosyaları).
