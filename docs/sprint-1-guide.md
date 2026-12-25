# Sprint 1 guide

Sprint Goal: add one PDF bill and get a correct answer about its due date.

## What was built, and why

| Step | What was done | Why | What else was possible |
|---|---|---|---|
| 1. Sample bills | 10 invented PDFs in five layouts, plus `known-answers.csv` | You can't tell whether reading works without knowing the right answers first. The bills include traps: old balances, a minimum payment, cut-off dates and one bill with no due date. | Real bills, but the privacy rules forbid them for now |
| 2. Get the text | PDFBox pulls out the text in page order | It is free, runs locally and is exact when a PDF holds real text | Sending the whole PDF to the model, which uses more of the free allowance |
| 3. Pick out details | Gemini returns JSON that fits the `RawDetails` record | Every company words its bills differently ("Pay by", "Payment due"), so fixed search patterns would break on each new layout | Search patterns per company |
| 4. Check details | `DetailsChecker` drops anything that fails a rule | A model can be wrong and sound sure. Ordinary code is the safety net. | Trusting the model |
| 5. Store | One row per bill in H2 | H2 needs no installation. Only the four details are kept, following the "keep only what is needed" rule. | PostgreSQL, worth considering in Sprint 2 when RAG needs a search index |
| 6. Answer | The model picks the bill and the detail, Java looks up the value, and the model words it | The date always comes from the table, so the model never has to remember it | Letting the model answer from the whole bill |

Three ideas are worth being able to explain in an interview:

- **The AI sits behind an interface.** `BillAi` has three methods. Tests replace it with a stand-in, so they are fast, free and
  give the same result every time.
- **Raw and checked data have different types.** `RawDetails` is all text. `BillDetails` has real dates and amounts. The compiler
  stops anyone from storing details that skipped the checks.
- **The answer is checked too.** If the model's sentence doesn't contain the stored date, `BillService` shows the plain fact.

Read the code in this order: `BillService`, `SpringAiBillAi`, `PdfTextReader`, `ChatWindow`.

## The two core classes

The tests for both were written first and failed until the classes existed. This is **test-driven development**: a failing
test states what the code must do, and you write code until it passes.

### `DetailsChecker`: which details can be trusted

`check` tests each detail in its own small method. Each method returns the clean value, or null for "not found", so one bad
detail can't spoil the others.

- **Biller.** The name must appear in the bill's own text. This catches a company the model made up. Both sides are turned to
  lower case first, because some bills print the name in capitals.
- **Amount.** A pattern accepts an optional `$`, digits, commas and up to two decimals. Anything else, such as "free" or
  "-5.00", doesn't match. It uses `BigDecimal` because `double` can't hold most decimal amounts exactly: `0.1 + 0.2` gives
  `0.30000000000000004`.
- **Dates.** `LocalDate.parse` does the work. It accepts only yyyy-MM-dd and throws for 30 February, and the catch turns that
  into null.
- **The two dates together.** This comes after both are parsed. A due date before the bill date is dropped, and the same day
  is allowed.

What it can't catch: a real date copied from the wrong place, such as a cut-off date. It passes every rule here, and only
scoring against known answers finds it.

### `BillLookup`: which bill a question means

`find` narrows the list in steps:

1. Keep only this biller's bills. `equalsIgnoreCase` is called on the asked-for name because a stored biller can be null, and
   calling a method on null would crash.
2. Keep those with a due date, and sort them with the earliest first.
3. Take the first one that is not before today. "Not before" includes a bill due today, which "after" would miss.
4. If all have passed, take the last in the list, which is the most recent.
5. If none has a due date, return the first bill, so the chatbot can say that it shows no due date.

It returns `Optional<Bill>`, so the caller has to deal with "no bill found". `today` is passed in instead of calling
`LocalDate.now()` inside the method. Otherwise the tests would pass this month and fail the next.

**To check your understanding:** on 25 December 2026, with the November and December electricity bills stored, which one does
`find` return, and which step decides it? Then change `isBefore` to `isAfter` without the `!` and see which test fails.

## Finishing the sprint

1. All tests pass: `./mvnw test`.
2. The scoring run gets at least 36 of 40.
3. The demonstration works: add `electricity-2026-12.pdf`, then ask when the electricity bill is due.
4. NG has reviewed the rest of the code.
