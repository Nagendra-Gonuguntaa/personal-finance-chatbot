package dev.billchat;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import dev.billchat.ScoredQuestion.Kind;

/**
 * Scores the chatbot on the sample bills. The AI's wording changes from run to run, so instead of comparing whole
 * answers it checks that each one has the right facts from the right bill.
 */
public class Evaluation {

    private static final List<Detail> DETAILS =
            List.of(Detail.BILLER, Detail.AMOUNT, Detail.BILL_DATE, Detail.DUE_DATE);

    private final BillService service;
    private final Duration pause;
    private final PrintStream out;

    public Evaluation(BillService service, Duration pause, PrintStream out) {
        this.service = service;
        this.pause = pause;
        this.out = out;
    }

    /** How many were right out of how many, and how many are needed. */
    record Score(int right, int total, int target) {
    }

    public Map<String, Score> run(Path folder) throws IOException, InterruptedException {
        Map<String, Score> scores = new LinkedHashMap<>();
        out.println("Details from PDFs");
        scores.put("Details from PDFs", scoreDetails(folder));
        out.println("\nDetails from photos");
        scores.put("Details from photos", scoreDetails(folder.resolve("photos")));
        out.println("\nUnreadable photo");
        scores.put("Unreadable photo refused", scoreUnreadable(folder.resolve("photos/unreadable.jpg")));
        out.println("\nQuestions");
        scoreQuestions(ScoredQuestion.load(folder.resolve("questions.txt")), scores);
        out.println("\nScores");
        scores.forEach((name, score) -> out.printf("  %-26s %d of %d (target %d)%s%n", name, score.right(),
                score.total(), score.target(), score.right() < score.target() ? "  MISSED" : ""));
        return scores;
    }

    /** A detail that is missing from the bill counts as right when it is "not found". Nine in ten must be right. */
    private Score scoreDetails(Path folder) throws IOException, InterruptedException {
        Map<String, BillDetails> answers = KnownAnswers.load(folder.resolve("known-answers.csv"));
        int right = 0;
        for (Map.Entry<String, BillDetails> answer : answers.entrySet()) {
            BillDetails read = read(folder.resolve(answer.getKey()), answer.getValue().biller());
            int rightHere = 0;
            StringBuilder misses = new StringBuilder();
            for (Detail detail : DETAILS) {
                String expected = detail.valueFrom(answer.getValue());
                String actual = detail.valueFrom(read);
                if (Objects.equals(expected, actual)) {
                    rightHere++;
                } else {
                    misses.append(String.format("%n    %s: expected %s, got %s", detail.label(), expected, actual));
                }
            }
            right += rightHere;
            out.printf("  %-26s %d/4%s%n", answer.getKey(), rightHere, misses);
            Thread.sleep(pause);
        }
        int total = answers.size() * DETAILS.size();
        return new Score(right, total, (int) Math.ceil(total * 0.9));
    }

    /**
     * Every PDF is added, so that the questions have bills to search. A photo is only added when there is no PDF from
     * that biller, because two copies of one bill would make "the right bill" unclear.
     */
    private BillDetails read(Path file, String biller) {
        boolean isPhoto = file.toString().endsWith(".jpg");
        boolean known = service.all().stream().anyMatch(bill -> biller.equalsIgnoreCase(bill.details().biller()));
        return isPhoto && known ? service.readDetails(file) : service.add(file).details();
    }

    private Score scoreUnreadable(Path photo) throws InterruptedException {
        int refused = 0;
        try {
            out.println("  wrongly read as " + service.readDetails(photo));
        } catch (BillFileException e) {
            refused = 1;
            out.println("  refused, and a better photo asked for");
        }
        Thread.sleep(pause);
        return new Score(refused, 1, 1);
    }

    private void scoreQuestions(List<ScoredQuestion> questions, Map<String, Score> scores)
            throws InterruptedException {
        int searches = 0;
        int passagesFound = 0;
        int answerable = 0;
        int answersRight = 0;
        int admitted = 0;
        for (ScoredQuestion question : questions) {
            Answer answer = service.answer(question.question());
            boolean right = question.isAnsweredBy(answer);
            String rank = "";
            if (question.kind() == Kind.SEARCH) {
                searches++;
                passagesFound += question.rankIn(answer) > 0 ? 1 : 0;
                rank = " [passage rank " + (question.rankIn(answer) > 0 ? question.rankIn(answer) : "missed") + "]";
            }
            if (question.kind() == Kind.NONE) {
                admitted += right ? 1 : 0;
            } else {
                answerable++;
                answersRight += right ? 1 : 0;
            }
            out.printf("  %-5s %-6s %s%s%n        %s (%s)%n", right ? "right" : "WRONG", question.kind(),
                    question.question(), rank, answer.text(), answer.fileName());
            Thread.sleep(pause);
        }
        int unanswerable = questions.size() - answerable;
        scores.put("Search found the passage", new Score(passagesFound, searches, (int) Math.ceil(searches * 0.9)));
        scores.put("Right answers", new Score(answersRight, answerable, (int) Math.ceil(answerable * 0.9)));
        scores.put("Admits it doesn't know", new Score(admitted, unanswerable, unanswerable));
    }
}
