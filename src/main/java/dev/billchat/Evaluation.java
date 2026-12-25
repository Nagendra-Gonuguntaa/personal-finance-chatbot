package dev.billchat;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Scores how well the four details are read from the sample bills, against the answer key. */
public class Evaluation {

    static final int TARGET = 36;
    private static final List<Detail> SCORED =
            List.of(Detail.BILLER, Detail.AMOUNT, Detail.BILL_DATE, Detail.DUE_DATE);

    private final BillService service;
    private final Duration pause;
    private final PrintStream out;

    public Evaluation(BillService service, Duration pause, PrintStream out) {
        this.service = service;
        this.pause = pause;
        this.out = out;
    }

    /** Returns how many details were right. A detail that is missing from the bill counts when it is "not found". */
    public int run(Path folder) throws IOException, InterruptedException {
        Map<String, BillDetails> answers = KnownAnswers.load(folder.resolve("known-answers.csv"));
        int right = 0;
        for (Map.Entry<String, BillDetails> answer : answers.entrySet()) {
            BillDetails read = service.readDetails(folder.resolve(answer.getKey()));
            int rightHere = 0;
            StringBuilder misses = new StringBuilder();
            for (Detail detail : SCORED) {
                String expected = detail.valueFrom(answer.getValue());
                String actual = detail.valueFrom(read);
                if (Objects.equals(expected, actual)) {
                    rightHere++;
                } else {
                    misses.append(String.format("%n    %s: expected %s, got %s", detail.label(), expected, actual));
                }
            }
            right += rightHere;
            out.printf("%-26s %d/4%s%n", answer.getKey(), rightHere, misses);
            Thread.sleep(pause);
        }
        out.printf("Details read correctly: %d of %d (target %d)%n", right, answers.size() * SCORED.size(), TARGET);
        return right;
    }
}
