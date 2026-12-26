# Bill chatbot

Add a bill as a PDF or a JPEG photo on a small web page, then ask about it in plain English. You can ask about one bill, its
small print or all your bills together:

```
you> When do I have to pay the dentist by?
bot> You have to pay the Willowmere Dental bill by 13 January 2027.
(From dentist.jpg)

you> What does the dentist charge if I miss a visit?
bot> Missed visits are charged at $45.00 unless you tell us 24 hours before.
(From dentist.jpg: "Missed visits are charged at $45.00 unless you tell us 24 hours before.")

you> What is due in January?
bot> 1 bill is due in January (1 January 2027 to 31 January 2027), $165.50 in total:
• Willowmere Dental: $165.50, due 13 January 2027
(From dentist.jpg)
```

![The web page, with the bills on the left and the chat on the right](docs/web-page.png)

**Use invented bills only.** The app has no login or encryption, and Google may use what is sent to Gemini's free tier.

## Run it

You need Java 21 and a free key from [Google AI Studio](https://aistudio.google.com/app/apikey).

```
export GEMINI_API_KEY=your-key          # Windows PowerShell: $env:GEMINI_API_KEY="your-key"
./mvnw package                          # builds and runs the tests
java -jar target/bill-chatbot-0.1.0-SNAPSHOT.jar
```

Then open http://localhost:8080, add `sample-bills/photos/dentist.jpg` and ask a question. Only your own computer can open the
page.

To chat in the terminal instead, add `--spring.profiles.active=terminal` to the last command. `help` lists the commands.

**Without a key:** `./mvnw spring-boot:test-run` starts the same page with a stand-in for Gemini. It only knows the sample bills.

If you used the Sprint 1 version, delete the `data` folder and add your bills again so that their text can be searched.

## Score it

```
java -jar target/bill-chatbot-0.1.0-SNAPSHOT.jar --spring.profiles.active=eval
```

This reads the invented bills in `sample-bills`, asks the 35 questions in `questions.txt` and compares everything with known
answers. It uses a temporary database, so your own bills aren't touched. It takes about 7 minutes, because the free tier
allowed 15 chat requests a minute when this was written. It also allowed 500 a day, enough for about five runs.

Three runs on 26 December 2026 with `gemini-3.5-flash-lite` and `gemini-embedding-2`:

| What is scored | Run 1 | Run 2 | Run 3 | Target |
|---|---|---|---|---|
| Details read from PDFs | 42 of 44 | 42 of 44 | 42 of 44 | 40 |
| Details read from photos | 15 of 16 | 15 of 16 | 15 of 16 | 15 |
| Unreadable photo refused | 1 of 1 | 1 of 1 | 1 of 1 | 1 |
| Search found the passage | 9 of 10 | 9 of 10 | **8 of 10** | 9 |
| Right answers from the right bill | 18 of 20 | 19 of 20 | **17 of 20** | 18 |
| Says so when no bill has the answer | 15 of 15 | 15 of 15 | 15 of 15 | 15 |

These runs are from before the search across all billers was added, and it has not been fully scored yet. Run 3 missed two
targets by one. It also included the Sprint 3 code, which leaves the prompts unchanged. Every wrong answer was a "couldn't find that" or
"I don't have a bill", not a wrong fact. The [Sprint 2 guide](docs/sprint-2-guide.md) explains the trade-off between caution and answering.

## How it works

![From a bill to a checked answer](docs/how-the-chatbot-works.png)

**Adding a bill**

1. `BillTextReader` gets the text: PDFBox for a PDF, Gemini for a photo. `AccountMasker` hides account numbers.
2. The model picks out the biller, amount, bill date and due date. `DetailsChecker` drops any that break a rule, and a missing
   detail is shown as "not found", never guessed.
3. `TextChunker` cuts the text into small pieces, and each one is embedded.
4. `BillRepository` stores the details and the pieces in a local H2 database. The file itself is not kept.

**Answering a question about all bills**

`AllBillsQuestion` recognises questions such as "What is due this week?" and works out the dates. `BillsDue` then lists and adds
up every matching bill. This is plain Java, so no bill is missed and Gemini isn't used.

**Answering any other question**

1. The model works out which bill and which detail is meant. `BillLookup` finds the bill in plain Java. If the question is
   about small print and names no bill, the closest match across all billers is tried.
2. The four main details come from the table, so they are exact.
3. Anything else goes through RAG. `PassageSearch` finds the three closest pieces, and the model answers from those alone.
4. The answer is checked. An exact value must appear unchanged, and a RAG answer needs a quote that is really on the bill.

**Deleting a bill**

This removes its details and its text from the database, and the answers that used it from the page.

Built with Spring Boot, Spring AI, PDFBox and H2. The page is plain HTML, CSS and JavaScript. The models are set in `application.yml`.
`tools/make_bills.py` regenerates the sample bills. The [sprint guides](docs) explain each decision.
