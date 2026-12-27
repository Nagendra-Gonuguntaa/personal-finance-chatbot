# Sprint 4 guide

Sprint Goal: someone who finds the repository understands the project in a minute and can run it in five.

## What was done, and why

| Step | What was done | Why | What else was possible |
|---|---|---|---|
| 1. Final tests | All 171 tests run on `main` after Sprints 2 and 3 were merged | Each branch passed alone, but only the merged code is what people get | Trusting the earlier runs |
| 2. Choose how to show it | A recording in the README, and steps to run it | Gemini's free tier can't be used for a public app with UK or EU visitors | Paying for Gemini, or moving to another model and scoring it again |
| 3. Record the demo | A script drives the real page with the real Gemini | Every step could be rehearsed first with the stand-in, without using Gemini requests | Recording a screen by hand |
| 4. README | Recording and scores first, then how to run it, then how it works | Most visitors read only the top | Starting with setup steps |
| 5. New diagram | Drawn from text in the README | The old picture, from the planning stage, said that photos are read by OCR and didn't show that Gemini does it | Correcting the picture. Text can be changed in the same commit as the code. |

## What the demo shows

It lasts 49 seconds. `internet.pdf` and `mobile-phone.pdf` are added before it starts.

| What happens | What it proves |
|---|---|
| Add `electricity-2026-12.pdf` | Four details are read from a PDF |
| Add `dentist.jpg` | A tilted photo works too |
| "When is my electricity bill due?" | An exact date from the table |
| "What does the dentist charge if I miss a visit?" | RAG on small print, with a quote |
| "What is due this month?" | A total across bills, worked out in Java |
| "When is my car loan due?" | It refuses to guess |
| Delete the phone bill | Its details go, and so does the answer that used them |

It is one unedited take at normal speed. Only the captions and the pointer were added. A demo is picked to go well, though, so it
shows what the app can do and not how often. The scores are for that.

## Presenting it yourself

- **In one sentence:** "It answers questions about bills. Exact facts come from a database, small print comes from RAG, and
  code checks what the AI writes."
- **What went wrong?** The first version invented answers to 2 of 5 questions that no bill could answer. The cause was a JSON schema
  that forced the model to name a bill. The [Sprint 2 guide](sprint-2-guide.md) has the whole story.
- **How good is it?** Give the scores with their weakness: 35 questions on invented bills, and results that vary between runs.
- **Why isn't it live?** Google's terms, and no login or encryption yet. Say what you would add first.
- **What next?** Logins and encryption, then a check on photos that doesn't rely on the same model, then more questions that
  weren't used to make fixes.

## Finishing the sprint

1. All tests pass on `main`: 171 of 171.
2. The demo is recorded with the real Gemini, and its four answers are right.
3. The final scores are in the README. Both runs on 27 December 2026 met every target.
4. NG has reviewed the README and can explain each line of "What it shows".
