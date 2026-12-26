# Bill chatbot

Add a bill as a PDF or a JPEG photo, then ask about it in plain English. You can ask about one bill, its small print or all your
bills together. Built with Java 21, Spring Boot, Spring AI and Google's Gemini.

![A 49-second recording: a PDF and a photo are added, four questions are answered, and a bill is deleted](docs/demo.gif)

This is a real recording with the real Gemini, at normal speed. Only the captions and the mouse pointer were added.

**What it shows**

- **Exact facts don't depend on the AI's memory.** Dates and amounts are stored in a database table when a bill is added, and
  answers are checked against it.
- **Small print uses RAG.** The answer comes with a quote, and Java checks that the quote is really on the bill.
- **Totals are plain Java.** RAG returns the closest matches, not every match, so a total could miss a bill.
- **It says when it doesn't know.** Asked about a car loan that isn't there, it doesn't guess.
- **It is scored, not just demonstrated.** 35 questions with known answers are run against the real model.

## Scores

Three runs on 26 December 2026 with `gemini-3.5-flash-lite` and `gemini-embedding-2`:

<!-- scores:start -->
| What is scored | Run 1 | Run 2 | Run 3 | Target |
|---|---|---|---|---|
| Details read from PDFs | 42 of 44 | 42 of 44 | 42 of 44 | 40 |
| Details read from photos | 15 of 16 | 15 of 16 | 15 of 16 | 15 |
| Unreadable photo refused | 1 of 1 | 1 of 1 | 1 of 1 | 1 |
| Search found the passage | 9 of 10 | 9 of 10 | **8 of 10** | 9 |
| Right answers from the right bill | 18 of 20 | 19 of 20 | **17 of 20** | 18 |
| Says so when no bill has the answer | 15 of 15 | 15 of 15 | 15 of 15 | 15 |

These runs are from before the search across all billers was added, and it has not been fully scored yet. Run 3 missed two
targets by one. Every wrong answer was a "couldn't find that" or "I don't have a bill", not a wrong fact.
<!-- scores:end -->

The bills are invented and tidy, and some of the questions helped to shape the fixes, so expect lower scores on real bills. The
[Sprint 2 guide](docs/sprint-2-guide.md) describes what the scoring found, including a fix that failed.

## Run it

**Without a key.** You need Java 21. This starts the page with a stand-in for Gemini that only knows the sample bills:

```
git clone https://github.com/Nagendra-Gonuguntaa/personal-finance-chatbot.git
cd personal-finance-chatbot
./mvnw spring-boot:test-run             # Windows: .\mvnw.cmd spring-boot:test-run
```

Open http://localhost:8080, add `sample-bills/mobile-phone.pdf` and ask "When is my phone bill due?" Press Ctrl+C to stop it.

**With the real Gemini.** Get a free key from [Google AI Studio](https://aistudio.google.com/app/apikey), then:

```
export GEMINI_API_KEY=your-key          # Windows PowerShell: $env:GEMINI_API_KEY="your-key"
./mvnw package                          # Windows: .\mvnw.cmd package. Builds and runs the 171 tests
java -jar target/bill-chatbot-0.1.0-SNAPSHOT.jar
```

**Use invented bills only.** The app has no login or encryption, and Google may use what is sent to Gemini's free tier. Only your
own computer can open the page.

| To do this | Add this to the last command |
|---|---|
| Chat in the terminal. `help` lists the commands. | `--spring.profiles.active=terminal` |
| Score it. This takes about 7 minutes, and your own bills aren't touched. | `--spring.profiles.active=eval` |

The free tier allowed 15 chat requests a minute and 500 a day when this was written. A scoring run uses about 90.

## How it works

```mermaid
flowchart TB
    subgraph add["Adding a bill"]
        pdf["PDF<br>read by PDFBox"] --> mask["Hide account<br>numbers"]
        photo["JPEG photo<br>read by Gemini"]:::ai --> mask
        mask --> pick["Pick out biller,<br>amount and dates"]:::ai --> check["Check them<br>with Java rules"] --> table[("Details table")]
        mask --> chunk["Cut into pieces<br>and embed"]:::ai --> index[("Text pieces")]
    end
    subgraph ask["Asking a question"]
        question["Your question"] --> all{"About all bills?"}
        all -- yes --> total["List and add up<br>in Java"] --> answer["Answer, naming<br>its bills"]
        all -- no --> route["Which bill,<br>which detail?"]:::ai
        route -- "date or amount" --> exact["Look it up,<br>then word it"]:::ai --> verify["Check the value<br>or the quote"]
        route -- "small print" --> rag["Find 3 pieces and<br>answer from them"]:::ai --> verify --> answer
    end
    table -.-> total
    table -.-> exact
    index -.-> rag
    classDef ai fill:#cfe4ff,stroke:#1f6fd1,color:#10243d
```

Blue steps call Gemini. The rest is plain Java.

| Step | Code to read |
|---|---|
| The whole flow | `BillService` |
| Get the text and hide account numbers | `BillTextReader`, `AccountMasker` |
| Reject details that break a rule. A missing one is shown as "not found", never guessed | `DetailsChecker` |
| Cut up the text and find the closest pieces | `TextChunker`, `PassageSearch` |
| Choose the bill that a question means | `BillLookup` |
| Recognise and answer questions about all bills | `AllBillsQuestion`, `BillsDue` |
| Check that a quote is really on the bill | `PassageAnswerChecker` |
| Prompts and calls to Gemini | `SpringAiBillAi` |
| Score the sample bills and questions | `Evaluation` |

Bills are kept in a local H2 database. The uploaded file isn't kept, and deleting a bill removes its details and text. The page is
plain HTML, CSS and JavaScript.

## Limits

- **There is no live site.** [Google's terms](https://ai.google.dev/gemini-api/terms) require the paid tier for an app offered to
  users in the UK, Switzerland or the European Economic Area. This project stays free, so it has a recording instead.
- **A misread photo can go unnoticed.** For a PDF, details are checked against text that Java read. For a photo, Gemini read the
  text too.
- **It doesn't know what has been paid.** "What do I owe?" means "what is due".
- **Only some periods work for all bills:** today, tomorrow, this or next week or month, the next so many days, or a named month.

## How it was built

In four short sprints. Each guide explains the decisions, the alternatives and what went wrong:
[1. PDF bills](docs/sprint-1-guide.md), [2. Photos, RAG and scoring](docs/sprint-2-guide.md),
[3. Web page](docs/sprint-3-guide.md), [4. Finishing](docs/sprint-4-guide.md). `tools/make_bills.py` makes the sample bills.
