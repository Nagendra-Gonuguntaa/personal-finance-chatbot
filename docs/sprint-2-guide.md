# Sprint 2 guide

Sprint Goal: a photo of an invented bill gives correct answers, including one from its small print.

## What was built, and why

| Step | What was done | Why | What else was possible |
|---|---|---|---|
| 1. Harder test bills | Four photos that can be read, one that can't, and a three-page PDF with two pages of terms | Photos are tilted, unevenly lit and grainy, and one is sideways, as phone photos are. The long bill gives the search something to get wrong. | Reusing the ten tidy PDFs, which would have proved little |
| 2. Read a JPEG | Gemini looks at the photo and copies out its text | It needs no extra software and copes with tilt. Afterwards a photo is handled exactly like a PDF. | OCR software such as Tesseract. It keeps the photo on your computer but has to be installed, and tilted photos need straightening first. |
| 3. Mask account numbers | `AccountMasker` hides all but the last four digits | RAG has to store the bill's text, so this privacy rule from the plan now matters | Storing everything |
| 4. Chunk | `TextChunker` cuts the text into pieces of up to 300 characters | See below | Whole pages, or single sentences |
| 5. Embed and store | Each piece becomes 768 numbers, saved in H2 beside its text | Pieces with similar meanings get similar numbers | A vector database, such as PostgreSQL with pgvector |
| 6. Retrieve | `PassageSearch` returns the three pieces closest to the question | The model reads only what matters | Keyword search, which can miss "overdue charge" when you ask about a "late fee" |
| 7. Generate | Gemini answers from those pieces and must quote the words it used | A quote can be checked, and a bare answer can't | Trusting the answer |
| 8. Score | 35 questions with known answers | One good demonstration doesn't show how often it is right | Trying a few by hand |

## RAG in one example

"What is the late fee on my phone bill?"

1. **Route.** The model says this is about Pebble Mobile, and that it isn't one of the four stored details.
2. **Pick the bill.** `BillLookup` chooses the Pebble Mobile bill, in plain Java as before.
3. **Retrieve.** The question is embedded and compared with every piece of that bill. The piece with "a late fee of $8.50 is
   added" comes first.
4. **Generate.** The model gets the question and three pieces, and returns an answer and a quote.
5. **Check.** `PassageAnswerChecker` confirms that the quote is really on the bill and that every number in the answer is in it.

Steps 3 and 4 are the R and the G of retrieval-augmented generation. Steps 1, 2 and 5 are what make it dependable here.

Read the code in this order: `BillService`, `BillTextReader`, `TextChunker`, `PassageSearch`, `PassageAnswerChecker`,
`Evaluation`.

## Ideas worth being able to explain

- **Why chunk at all?** An embedding is one summary of a whole piece. For a full page, the late fee is averaged away among
  everything else. A few words alone lose their context. Each piece also repeats the last line of the one before, so a rule
  that runs over two lines is whole somewhere.
- **Cosine similarity** compares the direction of two lists of numbers and ignores their length. The calculation is ten lines in
  `PassageSearch`.
- **Why no vector database?** A bill has tens of pieces at most, so comparing them all is instant and exact. A vector database
  is for so many pieces that you accept an approximate search to stay fast. Adding one here would be harder to explain than to
  leave out.
- **Does a one-page bill need RAG?** Not really. Its whole text would fit in the prompt. RAG pays off for the three-page bill
  and longer ones. Expect an interviewer to ask, and say so.
- **Questions and passages are embedded differently.** "What is the late fee?" and "$8.50 is added" look nothing alike, so the
  model is told which one is a question. `gemini-embedding-2` does this with a prefix in the text. Spring AI has a `task-type`
  setting for it, but version 2.1.1 never sends it to Gemini. That is in its source code, and nothing warns you.
- **A quote is a check you can code.** The model may word things freely, but Java can test whether a quote is on the bill. If it
  isn't, the user sees "I couldn't find that".

## What the scoring found

The first run answered all 20 answerable questions correctly but invented answers to 2 of the 5 that no bill can answer:

- "When is my car loan due?" got the due date of an electricity bill.
- "How much did I pay the gym last year?" got this month's fee.

A demonstration of good questions would never have shown this. In both cases the later checks passed, because the value was a
real one from the table. The mistake was in the routing step before it.

**The first fix failed.** The prompt was changed so that the model writes down what the question is about before it picks a
biller, because it writes fields in order and each one steers the next. Five new unanswerable questions were added, since
testing a fix only on the questions that failed proves little. It got 6 of 10.

**The real cause was in the request, not the prompt.** Printing the JSON schema that Spring AI sends showed two things:

- The fields were in alphabetical order, so the bill number came first and the subject last.
- The bill number was marked as required, so the model always had to name a bill, even for a car loan. It then filled in
  that bill's biller to match.

**The second fix** is in `QuestionRoute`. `@JsonPropertyOrder` puts the subject first, and `@Nullable` lets the model leave the
bill number out. It also returns the period that the question names, and Java ignores a bill number when there isn't one. Five
more new questions were added, and it got 14 of 15.

**The last one was fixed in Java.** Asked for June's phone bill, it gave December's amount. `PeriodChecker` now compares the
month in the question with the dates on the bill. A rule that code can check is better than one more line in a prompt.

| | First version | First fix | Second fix | With Java check | Less cautious (final) |
|---|---|---|---|---|---|
| Says so when no bill has the answer | 3 of 5 | 6 of 10 | 14 of 15 | 15 and 15 of 15 | 15, 15 and 15 of 15 |
| Right answers | 20 of 20 | 20 of 20 | 19 of 20 | 18 and 18 of 20 | 18, 19 and 17 of 20 |
| Search found the passage | 10 of 10 | 10 of 10 | 9 of 10 | 9 and 8 of 10 | 9, 9 and 8 of 10 |

The version with the Java check was scored twice and the final one three times. The last run also included the Sprint 3 code,
which leaves the prompts unchanged.

**The price was caution.** After the Java check, the chatbot sometimes said that no bill fits when one does, and one run missed
the search target of 9. The prompt told the model to choose no biller "if you are unsure", so it did. The final version drops
those words and says that a question may name something the company's service includes. The first two runs then met every target, but the third missed search and right answers by one
each.

So there is no clear gain: the scores before and after overlap. "How much of each vet claim do I pay myself?" doesn't name the pet plan, and
it is still missed in every run. For bills, "I don't have that" is a safer mistake than a wrong due date, but it is still a
mistake. Tightening one score and loosening another is normal, and is why both are measured.

**A better fix than another prompt.** The router has to pick a bill from billers' names alone, and nothing in "Quillhaven Pet
Plan" mentions vet claims. The text of the bill does. So when a question is about small print and the router picks no bill,
`PassageSearch.closestBill` compares the question with each biller's current bill and tries the closest one. This is what RAG
is good at.

Two rules keep it honest. A due date or an amount is never given for a bill found this way, only small print with a checked
quote. The answering step is also told whose bill it is reading, so it can refuse to give a phone bill's late fee for a car
loan.

On 12 trial questions, all 5 with an answer were right, including vet claims, and all 7 without one were refused. This is a
small trial, not a full scoring run, and the table above is from before this change.

Two lessons:

- When a prompt change doesn't work, look at exactly what is sent before you reword it again.
- The same questions scored differently in two runs of the same code. One run is not enough to compare two versions.

## Limits to know about

- **A photo's text is not double-checked.** In a PDF, a misread biller is caught because it isn't in the text. For a photo, the
  text itself comes from the model, so a digit misread there passes every check. Only the scoring would show it.
- **Names and addresses are stored.** Only account numbers are masked. The stored text isn't encrypted.
- **A photo is sent to Google whole**, including its account number and any location the phone saved in the file. Another
  reason to use invented bills only.
- **One bill at a time.** "What is due this week?" is Sprint 3.
- **The questions helped to shape the fixes**, so the scores are likely to be a little better than on fresh questions. All the
  bills are invented and tidy, and the photos are made by a script.
- **The free tier runs out.** It allowed 500 chat requests a day, and a scoring run uses about 90.

## Try it yourself

Change one number, run the scoring again and explain the result. This is the quickest way to understand RAG.

1. In `PassageSearch`, set `RESULTS` to 1. Which scores change?
2. In `TextChunker`, set `MAX_LENGTH` to 3000, so that a whole bill is one piece. The search score becomes meaningless. Why?

## Finishing the sprint

1. All tests pass: `./mvnw test`.
2. The scoring run meets its targets. Two of the three final runs did, and the third missed two targets by one.
3. The demonstration works: add `sample-bills/photos/dentist.jpg`, then ask when it is due and what a missed visit costs.
4. NG has reviewed the code.
