package dev.billchat;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class AllBillsQuestionTest {

    /** A Friday. */
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 25);
    private final AllBillsQuestion questions = new AllBillsQuestion();

    @ParameterizedTest
    @CsvSource({
            "What is due this week?,                   2026-12-21, 2026-12-27",
            "How much do I owe this month?,            2026-12-01, 2026-12-31",
            "What’s due today?,                        2026-12-25, 2026-12-25",
            "Is anything due tomorrow?,                2026-12-26, 2026-12-26",
            "Which bills are coming up next week?,     2026-12-28, 2027-01-03",
            "What do I have to pay next month?,        2027-01-01, 2027-01-31",
            "Show me all my bills in the next 10 days, 2026-12-25, 2027-01-04",
            "What will I owe in January?,              2027-01-01, 2027-01-31",
            "What is due in December?,                 2026-12-01, 2026-12-31",
            "How many bills are due in March 2026?,    2026-03-01, 2026-03-31",
    })
    void worksOutTheDays(String question, LocalDate first, LocalDate last) {
        assertThat(questions.periodIn(question, TODAY)).get()
                .extracting(Period::first, Period::last).containsExactly(first, last);
    }

    @ParameterizedTest
    @ValueSource(strings = {"How much do I owe in total?", "When are my bills due?", "What's coming up?"})
    void withoutAPeriodItMeansFromTodayOn(String question) {
        assertThat(questions.periodIn(question, TODAY)).contains(new Period("from today on", TODAY, null));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "How much do I owe for electricity this month?",
            "When is my bill due?",
            "How much did I pay this month?",
            "What isn't due this week?",
            "What is the late fee?",
            "What happened this week?",
            "",
    })
    void leavesOtherQuestionsToTheAi(String question) {
        assertThat(questions.periodIn(question, TODAY)).isEmpty();
    }

    @Test
    void catchesNoneOfTheScoredQuestions() throws IOException {
        assertThat(ScoredQuestion.load(Path.of("sample-bills/questions.txt")))
                .noneMatch(scored -> questions.periodIn(scored.question(), TODAY).isPresent());
    }

    @Test
    void aWeekCanCrossTheNewYear() {
        assertThat(questions.periodIn("What is due this week?", LocalDate.of(2027, 1, 1)))
                .contains(new Period("this week", LocalDate.of(2026, 12, 28), LocalDate.of(2027, 1, 3)));
    }
}
