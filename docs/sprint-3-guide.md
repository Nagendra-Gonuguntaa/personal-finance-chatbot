# Sprint 3 guide

Sprint Goal: everything so far works in a browser, along with questions about all bills and deleting one.

## What was built, and why

| Step | What was done | Why | What else was possible |
|---|---|---|---|
| 1. Questions about all bills | `AllBillsQuestion` works out the days, and `BillsDue` lists the bills and adds them up | Every step is plain Java, so totals are exact and cost no Gemini requests | Letting the AI recognise these questions. It would understand more wordings, but would use a request and could change the scores of the 35 questions. |
| 2. Delete a bill | One SQL statement in `BillRepository` | The database removes the bill's text pieces with it, so none can be forgotten | Deleting from both tables in Java |
| 3. Web API | `BillController` has four addresses, listed below | The page needs a way to call `BillService` | Pages built on the server with Thymeleaf. An API keeps the page and the logic apart. |
| 4. Error messages | `ErrorMessages` turns each failure into a sentence for the user | One place decides what is shown, and bill text can't leak through an error | A try/catch in every method |
| 5. The page | Three files in `static/`: HTML, CSS and JavaScript | It needs no build tools, and you can read all of it | React. Worth it for many screens, but this is one. |
| 6. A stand-in for Gemini | `StandInAi`, used by the tests and by `spring-boot:test-run` | Everything can be tried without a key or the daily limit | Calling Gemini in tests, which is slow, limited and different every time |

## One question, from click to answer

You type "What is due this month?" and press Ask.

1. **`app.js`** sends `POST /api/questions` with the question as JSON.
2. **`BillController`** checks that it isn't empty or too long, then calls `BillService.answer`. The terminal calls the same
   method, so both give the same answers.
3. **`AllBillsQuestion`** finds "this month" and turns it into 1 to 31 December.
4. **`BillsDue`** goes through every stored bill, keeps those due on these days, sorts them and adds them up.
5. **`BillController`** turns the `Answer` into JSON, and `app.js` puts it on the page.

If step 3 doesn't recognise the question, it goes to the AI and RAG exactly as in Sprint 2.

| Request | What it does | Success |
|---|---|---|
| `GET /api/bills` | Lists the bills | 200 |
| `POST /api/bills` | Adds a file | 201, created |
| `DELETE /api/bills/{id}` | Deletes a bill | 204, nothing to send back |
| `POST /api/questions` | Answers a question | 200 |

Read the code in this order: `BillController`, `AllBillsQuestion`, `BillsDue`, `ErrorMessages`, `app.js`, `WebPageTest`.

## Ideas worth being able to explain

- **Why isn't RAG used for totals?** RAG returns the three closest passages. A total needs every matching bill, and nothing would
  show that one was missed.
- **How does Java know that a question is about all bills?** It must know every word. "How much do I owe this month?" passes.
  "How much do I owe for electricity this month?" has two words it doesn't know, so the AI gets it. A strict rule sometimes
  misses a question it could have answered, but it doesn't answer the wrong one.
- **An answer says what it is unsure of.** It gives the dates it took "this week" to mean, names bills with no due date or
  amount, and says that it doesn't know what has been paid. It counts a bill that was added twice once.
- **Deletion has three parts.** The details go from the `bill` table. The text pieces go through `on delete cascade` in
  `schema.sql`. The page also removes answers that used the bill, because they repeat its details. The uploaded file was
  never kept: it is read in memory and dropped.
- **Why `textContent` and not `innerHTML`?** A bill's text comes from someone else. With `innerHTML`, a bill with a `<script>` or
  similar in it could run code on the page. This is called cross-site scripting (XSS). `textContent` shows it as plain letters.
  The `Content-Security-Policy` line in `index.html` is a second barrier.
- **Why does only this computer have access?** There is no login. `server.address: 127.0.0.1` refuses other computers, including
  those on the same Wi-Fi. A live site would have to change this on purpose.
- **Status codes carry meaning.** 422 means that the file arrived but isn't a usable bill. 502 means that a service behind this
  one, here Gemini, failed. The page only shows the message, but other programs rely on the code.
- **Two kinds of web test.** `ErrorMessagesTest` starts only the web layer, with a fake `BillService`, so it can make it fail on
  demand. `WebPageTest` starts the whole app and replaces only Gemini and today's date.

## What the scoring found

The 35 questions were scored once on 26 December 2026, with this sprint's code and the fix that makes the chatbot less
cautious (pull request 4) together. Runs 1 and 2 are the same fix without this sprint's code.

| | Run 1 | Run 2 | Run 3, with Sprint 3 | Target |
|---|---|---|---|---|
| Details read from PDFs | 42 of 44 | 42 of 44 | 42 of 44 | 40 |
| Details read from photos | 15 of 16 | 15 of 16 | 15 of 16 | 15 |
| Search found the passage | 9 of 10 | 9 of 10 | **8 of 10** | 9 |
| Right answers | 18 of 20 | 19 of 20 | **17 of 20** | 18 |
| Says so when no bill has the answer | 15 of 15 | 15 of 15 | 15 of 15 | 15 |

Run 3 missed two targets by one. Two of its three misses had also happened in runs 1 or 2. The new one was "How much interest
does the water company charge on late payments?", where it said that no bill fits.

**Did this sprint cause it?** Probably not. What is sent to Gemini was compared with and without this sprint: the prompts, the
JSON schemas and the AI library are identical. Asked three more times on the page, with five bills stored instead of twelve,
the same question was answered correctly each time. Gemini's answers vary between runs, and this score is close enough to its
target to fall on either side.

The lesson is to be suspicious of a pass as well. Two good runs made the fix look finished, and the third shows it isn't.

## Try it yourself

1. Run `./mvnw spring-boot:test-run` and open http://localhost:8080. This uses the stand-in, so it needs no key. It only knows the
   sample bills, and its wording is much plainer than Gemini's.
2. Add `mobile-phone.pdf` and `internet.pdf`, then ask "What is due in December 2026?".
3. Press F12, open the Network tab and ask again. You can see the request and the JSON that comes back.
4. Make "What is due this year?" work. You need one more pattern in `AllBillsQuestion`, one more `case`, and a line in
   `AllBillsQuestionTest`. Write the test line first and watch it fail.

## Limits to know about

- **Only these periods are understood:** today, tomorrow, this or next week or month, the next so many days, and a named month.
  Weeks start on Monday.
- **It doesn't know what is paid.** "How much do I owe?" means "what is due".
- **The terminal can't delete.** Deletion is on the page only. Run the terminal with `--spring.profiles.active=terminal`.
- **Only one copy can run at a time**, because the database file is locked while it is open.
- **The chat isn't saved.** Reloading the page clears it, but keeps the bills.
- **When Gemini's limit is used up, the error takes a while.** It took 24 seconds in a test, because Spring AI tries again
  several times first.

## Finishing the sprint

1. All tests pass: `./mvnw test`.
2. The scoring run has been repeated with Gemini. This is done, but two scores dropped by one, as described above.
3. The page has been checked with Gemini in a browser, not only with the stand-in. This is done, and every answer was right.
4. NG has reviewed the code.
