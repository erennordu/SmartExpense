# Ask Questions (natural-language amount questions): design

Date: 2026-12-09. Status: waiting for the user's approval.

## Intent
The user asks about their spending in their own words, for example "Bu ay markete ne kadar harcadım?",
and gets an exact answer. This is a CLAUDE.md goal: "Doğal dilde soru sorma".

## Goals
- Answer amount questions filtered by category, store and date range. Every answer also shows how many
  expenses it covers.
- Also answer comparison questions ("Geçen aya göre markete fazla mı harcadım?") and "most" questions
  ("En çok neye harcadım?", "En pahalı alışverişim hangisiydi?").
- Use a chat screen: questions and answers pile up one under the other.

## Non-goals
- No advice or prediction questions ("Nasıl tasarruf ederim?"). These get a polite "henüz cevaplayamıyorum" answer.
- The chat history is not saved. It survives screen rotation (it lives in the ViewModel) and is lost when
  the app is closed.
- No real API test now. The user gets the key at the end of the project. Until then the screen shows
  "API anahtarı henüz eklenmedi".

## Anti-goals
- Claude must never calculate money. Every number comes from Kotlin code working on the Room data.
- The expense list is never sent to Claude. Only the question and today's date are sent.

## Approaches (the user chose A)
- **A. Claude turns the question into a JSON query; the app calculates.** Exact numbers, cheap, private.
  It answers only what the query shape can express. **Chosen.**
- B. Send all expenses to Claude and let Claude answer. Flexible, but the arithmetic can be wrong, it gets
  more expensive as expenses grow, and the whole history leaves the phone.
- C. Keyword rules without AI. Free, but brittle with free wording, and it misses the CLAUDE.md goal.

## How it works
1. Home TopAppBar: a new chat icon next to 🥧 opens the route `"ask"`.
2. `AskScreen` is a chat list (LazyColumn of bubbles) with a text field and a "Gönder" button at the bottom.
3. `AskViewModel.ask(text)`:
   1. Add the user bubble and a "Düşünüyorum…" bubble.
   2. Call `QuestionParser` (Claude) to get a `SpendingQuery`.
   3. Run `answerQuery(query, expenses)` in pure Kotlin.
   4. Replace the thinking bubble with the answer, or with an error message.
4. The Claude request uses the same setup as `ClaudeReceiptScanner`:
   - Anthropic Java SDK, model `claude-opus-5-5`, effort LOW, a 60 s timeout.
   - A JSON schema forces the reply shape.
   - The Turkish instruction includes today's date (needed for "geçen hafta" and similar) and the
     category list.
5. Query shape (JSON schema, every field required, nullable fields allowed to be null):
   ```json
   { "type": "TOTAL | COMPARE | TOP_CATEGORY | TOP_EXPENSE | UNSUPPORTED",
     "category": "GROCERY … OTHER | null", "store": "string | null",
     "from": "YYYY-MM-DD | null", "to": "YYYY-MM-DD | null",
     "compareFrom": "YYYY-MM-DD | null", "compareTo": "YYYY-MM-DD | null" }
   ```
   - `TOTAL`: the sum and count for the filter. A null date means "all time". The answer is phrased by date
     range, category and store.
   - `COMPARE`: the period `from..to` against the period `compareFrom..compareTo`, with the same
     category/store filter. The answer gives both sums and the difference, using `formatDifference`.
   - `TOP_CATEGORY`: the category with the highest sum in the range.
   - `TOP_EXPENSE`: the single most expensive expense in the range.
   - `UNSUPPORTED`: the polite "bu tür soruları henüz cevaplayamıyorum" answer.
6. Store matching: case-insensitive "contains" using the Turkish locale. For example "migros" matches
   "Migros Jet".
7. Errors reuse the receipt scanner's kinds: no key, invalid key, network, and unreadable (for this screen
   the message is "soruyu anlayamadım").
8. Every answer sentence is a `strings.xml` template with placeholders. No text is hard-coded.

## What is the builder's call
- File and class names, inside a new `ui/ask/` and `data/ask/` structure.
- How the error type is shared with the receipt scanner: reuse it, or extract a common type.
- The exact Turkish answer sentences, which must stay natural and short.
- The bubble styling, using the Material 3 defaults. The final visual design will be redone later from
  the user's own design.

## Testing
- Unit (TDD):
  - The JSON → `SpendingQuery` parser, including bad JSON, an unknown type, and a nonsense date.
  - `answerQuery` for every type: boundaries, empty results, store matching, a COMPARE across months.
- Compose test: the chat screen shows the bubbles; the loading and error bubbles.
- On the emulator: the screen opens, a question shows "anahtar eklenmedi", rotation keeps the history.
