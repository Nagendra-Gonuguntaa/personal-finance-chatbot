# Bill chatbot

Add a bill as a PDF, then ask about it in plain English:

```
you> When is my electricity bill due?
bot> The due date on your Harbour Light Electricity bill is 4 January 2027.
(From electricity-2026-12.pdf)
```

**Use invented bills only.** The app has no login or encryption, and Google may use text sent to Gemini's free tier.

## Run it

You need Java 21 and a free key from [Google AI Studio](https://aistudio.google.com/app/apikey).

```
export GEMINI_API_KEY=your-key          # Windows PowerShell: $env:GEMINI_API_KEY="your-key"
./mvnw package                          # builds and runs the tests
java -jar target/bill-chatbot-0.1.0-SNAPSHOT.jar
```

Then type `add sample-bills/water.pdf` and ask a question. `help` lists the commands.

## Score it

```
java -jar target/bill-chatbot-0.1.0-SNAPSHOT.jar --billchat.mode=eval
```

This reads the 10 invented bills in `sample-bills` and compares the 40 details with `known-answers.csv`.
The target is 36. On 25 December 2026 it scored 38 with `gemini-3.5-flash-lite`. Both misses were billers returned in
capitals, as printed in the bill's heading.

## How it works

1. `PdfTextReader` gets the text out of the PDF and refuses files it can't use.
2. `BillAi` asks the model for the biller, amount, bill date and due date.
3. `DetailsChecker` drops any detail that breaks a rule. Missing details are shown as "not found", never guessed.
4. `BillRepository` stores the details in a local H2 database. The PDF and its text are not kept.
5. For a question, the model works out which bill and which detail is meant. `BillLookup` finds the bill in plain Java.
6. The model words the answer. If its wording doesn't contain the exact stored value, the app gives the plain fact.

Built with Spring Boot, Spring AI, PDFBox and H2. The model is set in `application.yml`.
`tools/make_bills.py` regenerates the sample bills.
