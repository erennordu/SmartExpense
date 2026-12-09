# Ask Questions Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A chat screen where the user types an amount question in Turkish. Claude turns the question into a JSON query and the app calculates the exact answer from Room.

**Architecture:**
- `data/ask/`:
  - `SpendingQuery` and its JSON parser.
  - `answerQuery`, a pure Kotlin calculation.
  - `QuestionParser`, an interface, with `ClaudeQuestionParser`, the Claude call that copies the setup of `ClaudeReceiptScanner`.
- `ui/ask/`:
  - `ChatMessage`
  - `AskViewModel`, which takes a parser and the expenses Flow
  - `AskScreen`, the chat UI with the answer text built from strings.xml templates
- The screen is opened from a chat icon in the home TopAppBar, route `"ask"`.

**Tech Stack:** Kotlin, Compose Material 3, Navigation Compose, Room Flow, Anthropic Java SDK 3.3.0 (already a dependency), Jackson (comes with the SDK), JUnit4, Compose UI test.

**Spec:** `docs/superpowers/specs/2026-12-09-ask-questions-design.md` (approved by the user 2026-12-09).

## Global Constraints
- **Code and resources:**
  - Package `com.eren.smartexpense`, minSdk 26. Identifiers in English. File and folder names have no Turkish characters and no spaces.
  - Every user-visible text goes in `app/src/main/res/values/strings.xml`, in Turkish. Nothing is hard-coded in Kotlin.
  - No new dependencies.
- **Teaching comments** (this is a teaching project):
  - Every new file starts with the Turkish header block (`Ne yapar:` / `Ne işe yarar:` / `Kullandığı dosyalar:` / `Bu dosyayı kullananlar:`).
  - True Turkish inline comments explain each new concept the first time it appears. A false comment is a defect.
  - Update the header lists of every file you change.
- **Money and privacy:**
  - Money is `Long` kuruş, formatted with `formatAmount` / `formatDifference` from `ui/util/Formatters.kt`.
  - Claude never calculates money. The expense list is never sent to Claude: only the question text and today's date.
- **API key:**
  - The key is read only from `BuildConfig.ANTHROPIC_API_KEY`. It is never written into code, tests or commits.
  - With an empty key, no network call is made.
- **Protected paths:**
  - Never edit, stage or commit: `settings.gradle.kts`, `web/`, `.claude/`, `docs/EDIT-GUIDE.md`, `.superpowers/`, `docs/superpowers/`.
  - Stage by explicit path only.
- **Device:** implementers run no device or emulator commands. Never uninstall the app or run `pm clear`.
- **Commits:** the message is in Turkish and ends with a blank line, then `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **Build:**
  - Environment (Git Bash): `export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"`.
  - Verify with `./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest lintDebug`. All green, lint 0 errors.

## Review Focus
1. **Inclusive date bounds.** An expense on `from` and on `to` is counted. A null bound means unbounded.
2. **Store matching.** It is case-insensitive in the Turkish locale: "migros" matches "MİGROS JET" and "Migros".
3. **Empty results.** A filter with no expenses gives ₺0,00 and 0 harcama, with no crash. TOP_* with no expenses gives a "harcama bulunamadı" answer.
4. **Untrusted Claude output.**
   - Bad JSON or an unknown `type` becomes the Unreadable error.
   - A nonsense or out-of-range date becomes null.
   - `from > to` must not crash. Swap the two, or treat it as empty.
5. **No key.** Sending a question shows "API anahtarı henüz eklenmedi" in the answer bubble. Rotation keeps the chat. Double-tapping "Gönder" does not send twice while a question is in flight.

---

### Task 1: Query model, JSON parser and answer calculation (pure Kotlin)

**Files:**
- Create: `app/src/main/java/com/eren/smartexpense/data/ask/SpendingQuery.kt`
- Create: `app/src/main/java/com/eren/smartexpense/data/ask/SpendingQueryParser.kt`
- Create: `app/src/main/java/com/eren/smartexpense/data/ask/SpendingAnswer.kt`
- Test: `app/src/test/java/com/eren/smartexpense/data/ask/SpendingQueryParserTest.kt`
- Test: `app/src/test/java/com/eren/smartexpense/data/ask/SpendingAnswerTest.kt`

**Interfaces (produces):**
```kotlin
enum class QueryType { TOTAL, COMPARE, TOP_CATEGORY, TOP_EXPENSE, UNSUPPORTED }
data class SpendingQuery(
    val type: QueryType,
    val category: Category? = null,
    val store: String? = null,
    val from: LocalDate? = null,
    val to: LocalDate? = null,
    val compareFrom: LocalDate? = null,
    val compareTo: LocalDate? = null,
)
fun parseSpendingQueryJson(json: String): SpendingQuery?   // null = bad JSON or unknown/missing type

sealed interface SpendingAnswer {
    data class Total(val query: SpendingQuery, val amountInKurus: Long, val count: Int) : SpendingAnswer
    data class Compare(val query: SpendingQuery, val amountInKurus: Long, val count: Int,
                       val compareAmountInKurus: Long, val compareCount: Int) : SpendingAnswer {
        val differenceInKurus: Long get() = amountInKurus - compareAmountInKurus
    }
    data class TopCategory(val query: SpendingQuery, val category: Category?, val amountInKurus: Long) : SpendingAnswer  // category null = no expenses
    data class TopExpense(val query: SpendingQuery, val expense: Expense?) : SpendingAnswer                           // null = no expenses
    data object Unsupported : SpendingAnswer
}
fun answerQuery(query: SpendingQuery, expenses: List<Expense>): SpendingAnswer
```

**Rules:**
- **Parser:**
  - Use Jackson's `ObjectMapper.readTree`, the same pattern as `data/receipt/ReceiptParser.kt`.
  - Trim each text field. A blank text becomes null.
  - An unknown category name becomes null. This is not OTHER: the user didn't ask for "Diğer".
  - A date is kept only if it parses and lies between 2000-01-01 and 2100-12-31.
  - If `from > to`, swap the two. Do the same for `compareFrom` and `compareTo`.
- **Filter:**
  - An expense matches when all of these hold: the category is null or equal, the store is null or the expense's `storeName` contains it (both lowercased with `Locale.forLanguageTag("tr")`), and `from <= date <= to` for each bound that is non-null.
  - COMPARE uses the same category and store filter on `compareFrom..compareTo`.
- **TOP_CATEGORY:** the highest sum in the filtered range. Ties go to `Category` enum order. The category filter is ignored for this type.
- **TOP_EXPENSE:** the highest `amountInKurus`. Ties go to the newest date, then the highest id.
- **UNSUPPORTED** → `SpendingAnswer.Unsupported`.

- [ ] **Step 1: Write the failing tests.**
  - `SpendingQueryParserTest`:
    - `full TOTAL query is parsed`: `{"type":"TOTAL","category":"GROCERY","store":null,"from":"2026-12-01","to":"2026-12-31","compareFrom":null,"compareTo":null}` → the matching SpendingQuery.
    - `bad json returns null`: `"merhaba"` → null.
    - `unknown type returns null`.
    - `unknown category becomes null`.
    - `blank store becomes null`: `"  "` → null.
    - `nonsense date becomes null`: `"0026-01-01"` and `"abc"` → null.
    - `reversed range is swapped`: from 2026-12-31, to 2026-12-01 → from 12-01, to 12-31.
  - `SpendingAnswerTest`, using an `expense(amount, date, category, store)` helper:
    - `total counts inclusive bounds`: 12-01 and 12-31 are in, 11-30 and 2027-01-01 are out.
    - `null bounds mean all time`.
    - `store match ignores case in Turkish`: store "MİGROS JET" and query "migros" → matched.
    - `empty result is zero`: `Total(…, 0, 0)`.
    - `compare gives both periods and difference`.
    - `top category picks highest sum and ignores category filter`.
    - `top category with no expenses is null`.
    - `top expense picks most expensive`.
    - `unsupported`.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests '*SpendingQueryParserTest' --tests '*SpendingAnswerTest'`. Expected: compile FAIL.
- [ ] **Step 3: Implement** the three files.
- [ ] **Step 4: Run the same command.** Expected: PASS. Then run the full verify command.
- [ ] **Step 5: Commit**, for example: `Soru sorma: sorgu modeli, JSON çözücü ve cevap hesabı`.

### Task 2: Claude question parser

**Files:**
- Create: `app/src/main/java/com/eren/smartexpense/data/ask/QuestionParser.kt`
- Create: `app/src/main/java/com/eren/smartexpense/data/ask/ClaudeQuestionParser.kt`
- Modify: `app/src/main/java/com/eren/smartexpense/AppContainer.kt`. Add `val questionParser: QuestionParser by lazy { ClaudeQuestionParser(BuildConfig.ANTHROPIC_API_KEY) }`.
- Test: `app/src/test/java/com/eren/smartexpense/data/ask/ClaudeQuestionParserTest.kt`

**Interfaces:**
- Consumes: `SpendingQuery` and `parseSpendingQueryJson` from Task 1. Also `ReceiptScanException` (NoApiKey, InvalidKey, Network, Unreadable) from `data/receipt/ReceiptScanner.kt`.
- **Ruling:** reuse `ReceiptScanException` as-is. Do not rename or extract it; this keeps the diff small. Add a comment explaining that the same 4 error kinds apply to every Claude call.
- Produces:
```kotlin
interface QuestionParser { suspend fun parse(question: String): SpendingQuery }   // throws ReceiptScanException
class ClaudeQuestionParser(private val apiKey: String, private val today: () -> LocalDate = LocalDate::now) : QuestionParser
internal fun buildQuestionInstruction(question: String, today: LocalDate): String
```

**Rules:**
- **Copy `ClaudeReceiptScanner` exactly for these parts:**
  - `AnthropicOkHttpClient` built lazily with a 60 s timeout.
  - A blank key → `NoApiKey` before any network call.
  - The request runs in `withContext(Dispatchers.IO)`.
  - Model `claude-opus-5-5`, `maxTokens(2000L)`, `OutputConfig.Effort.LOW`.
  - A JSON schema format built with `putAdditionalProperty`, the same style as `buildOutputFormat`.
  - `StopReason.REFUSAL` or `MAX_TOKENS` → `Unreadable`.
  - Join the text blocks.
  - Map exceptions the same way: 401/403 → InvalidKey, IO → Network, other service errors → Unreadable.
  - A parse result of null → Unreadable.
- **Request content:** a single text block (no image), containing `buildQuestionInstruction(question, today())`.
- **Schema:**
  - Every field is required. `type` is an enum of the 5 names.
  - `category` is an enum of the `Category` names plus null.
  - `store`, `from`, `to`, `compareFrom`, `compareTo` are `["string","null"]`.
  - `additionalProperties: false`.
- **Instruction:** Turkish. It must contain:
  - today's date in ISO form and its weekday
  - the meaning of each type, with one example question per type
  - that weeks start on Monday
  - that "bu ay" means the 1st of this month to today
  - that `from`/`to` are inclusive YYYY-MM-DD
  - for COMPARE: `from..to` is the asked period and `compareFrom..compareTo` is the one it is compared with (e.g. last month)
  - the category list with the Turkish meaning of each (GROCERY=Market, FOOD=Yeme-İçme, …)
  - "if the question is not about spending amounts, or asks for advice or prediction, use UNSUPPORTED"
  - the user's question, at the end, clearly delimited

- [ ] **Step 1: Write the failing tests.**
  - `blank key throws NoApiKey without network`.
  - `whitespace key throws NoApiKey`.
  - `instruction contains today and the question`: `buildQuestionInstruction("Bu ay markete ne kadar?", LocalDate.of(2026,12,9))` contains `"2026-12-09"` and the question text.
  - `instruction lists every category name`.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests '*ClaudeQuestionParserTest'`. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run the full verify command.** Expected: green.
- [ ] **Step 5: Commit**, for example: `Soru sorma: Claude ile soruyu sorguya çevirme`.

### Task 3: Chat screen, ViewModel and navigation

**Files:**
- Create: `app/src/main/java/com/eren/smartexpense/ui/ask/ChatMessage.kt`
- Create: `app/src/main/java/com/eren/smartexpense/ui/ask/AskViewModel.kt`
- Create: `app/src/main/java/com/eren/smartexpense/ui/ask/AskScreen.kt`
- Create: `app/src/main/java/com/eren/smartexpense/ui/ask/AnswerText.kt`. Composable text building plus a pure `describePeriod` helper.
- Create: `app/src/main/res/drawable/ic_chat.xml`. A Material "chat" vector, 24dp.
- Modify: `MainActivity.kt`:
  - `Routes.ASK = "ask"`.
  - A chat `IconButton` in the home TopAppBar, next to the 🥧 button, guarded the same way.
  - `composable(Routes.ASK)` with a guarded `onBack`, same as SUMMARY.
- Modify: `strings.xml`.
- Test: `app/src/test/java/com/eren/smartexpense/ui/ask/DescribePeriodTest.kt`
- Test: `app/src/androidTest/java/com/eren/smartexpense/ui/ask/AskScreenTest.kt`

**Interfaces:**
- Consumes: `QuestionParser`, `answerQuery`, `SpendingAnswer`, `scanErrorMessage` (`ui/scan/ReceiptScanViewModel.kt`), and `ExpenseRepository.expenses`.
- Produces:
```kotlin
sealed interface ChatMessage {
    data class Question(val text: String) : ChatMessage
    data object Thinking : ChatMessage
    data class Answer(val answer: SpendingAnswer) : ChatMessage
    data class Error(@StringRes val messageRes: Int) : ChatMessage
}
data class AskUiState(val messages: List<ChatMessage> = emptyList(), val isAsking: Boolean = false)
class AskViewModel(private val parser: QuestionParser, private val expenses: Flow<List<Expense>>) : ViewModel() {
    val uiState: StateFlow<AskUiState>
    fun ask(question: String)   // ignored if blank or isAsking
    companion object { val Factory: ViewModelProvider.Factory }   // container.questionParser + container.expenseRepository.expenses
}
@Composable fun AskScreen(uiState: AskUiState, onAsk: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier)

sealed interface PeriodText {
    data object AllTime : PeriodText
    data class Month(val month: YearMonth) : PeriodText
    data class Range(val from: LocalDate?, val to: LocalDate?) : PeriodText
}
fun describePeriod(from: LocalDate?, to: LocalDate?): PeriodText
```

**Rules:**
- **`ask(question)`:**
  1. Trim the question. Do nothing if it is blank or `isAsking` is true.
  2. Append `Question` and `Thinking`, and set `isAsking = true`.
  3. In `viewModelScope.launch`, run `parser.parse(question)` and then `answerQuery(query, expenses.first())`.
  4. Replace `Thinking` with `Answer`.
  5. On `ReceiptScanException` or any other exception, replace `Thinking` with `Error`. `NoApiKey`, `InvalidKey` and `Network` use their `scanErrorMessage` strings. Unreadable or anything else uses a new string, "Soruyu anlayamadım, başka şekilde sorar mısın?".
  6. Always rethrow `CancellationException`.
  7. Set `isAsking = false`.
- **`describePeriod`:**
  - Both null → `AllTime`.
  - `from` is the 1st of a month and `to` is the last day of the same month → `Month`.
  - Otherwise → `Range`.
- **Answer sentences** come from strings.xml templates, built in a `@Composable fun answerText(answer: SpendingAnswer): String`:
  - **Period:** "Aralık 2026'da" (use `formatMonthYear`) / "Şimdiye kadar" / "2 Aralık 2026 – 9 Aralık 2026 arasında" (use `formatFullDate`). An open-ended range: "… tarihinden beri" / "… tarihine kadar".
  - **Total:** "{period} {categoryLabel or 'toplam'}{store? ' ({store})'} için {amount} harcadın ({count} harcama)."
  - **Compare:** both amounts and `formatDifference`, plus ↑/↓.
  - **TopCategory:** "{period} en çok {categoryLabel} kategorisine {amount} harcadın.", or "harcama bulunamadı".
  - **TopExpense:** "{period} en pahalı harcaman: {storeName}, {amount} ({fullDate})."
  - **Unsupported:** "Bu tür soruları henüz cevaplayamıyorum. Harcama tutarlarıyla ilgili sorabilirsin."
  - Exact wording is the builder's call. It must be short and natural, with no hard-coded text.
- **Screen:**
  - A `Scaffold` with a `TopAppBar` titled "Soru sor", with a back arrow.
  - A `LazyColumn` of bubbles: questions right-aligned in `primaryContainer`, answers and errors left-aligned in `surfaceVariant`, errors in `colorScheme.error` text, `Thinking` as a small progress indicator plus "Düşünüyorum…".
  - Auto-scroll to the last message.
  - Bottom: an `OutlinedTextField` with the placeholder "Örn: Bu ay markete ne kadar harcadım?", and a send `IconButton` (`Icons.AutoMirrored.Filled.Send` if it exists in core, else a vector drawable). Send is disabled while the text is blank or `isAsking` is true. The field clears after sending. The keyboard's IME action Send also sends.
  - The typed text uses `rememberSaveable`.
  - An empty state, before any message, shows a hint text with 3 example questions.
  - Use `imePadding()` so the keyboard doesn't cover the input.
  - Content descriptions come from strings.

- [ ] **Step 1: Write the failing `DescribePeriodTest`.**
  - Both null → AllTime.
  - 2026-12-01..2026-12-31 → Month(2026-12).
  - 2028-02-01..2028-02-29 → Month.
  - 2026-12-01..2026-12-09 → Range.
  - from null, to set → Range.
- [ ] **Step 2: Run it.** Expected: FAIL. Implement `describePeriod`. Expected: PASS.
- [ ] **Step 3: Implement** ChatMessage, AskViewModel, AnswerText, AskScreen, the navigation and the strings.
- [ ] **Step 4: Write `AskScreenTest`**, building `AskUiState` directly:
  - `empty state shows example hint`
  - `question and total answer bubbles are shown`: the answer text contains `formatAmount(19850)` and "2 harcama"
  - `thinking bubble shows Düşünüyorum`
  - `error bubble shows message`
  - `send disabled while asking`
  - `typing and sending calls onAsk with text and clears field`
- [ ] **Step 5: Run the full verify command.** Expected: green.
- [ ] **Step 6: Commit**, for example: `Soru sorma: sohbet ekranı, ViewModel ve ana sayfa butonu`.
