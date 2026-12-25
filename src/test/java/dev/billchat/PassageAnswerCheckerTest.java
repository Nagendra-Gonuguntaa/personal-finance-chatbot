package dev.billchat;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class PassageAnswerCheckerTest {

    private static final List<String> PASSAGES =
            List.of("Pay by Dec 28, 2026", "A late fee of $8.50\nis added after 5 days. The limit is $6,000.00.");
    private final PassageAnswerChecker checker = new PassageAnswerChecker();

    private String check(boolean found, String answer, String quote) {
        return checker.check(new PassageAnswer(quote, found, answer), "What is the late fee?", PASSAGES);
    }

    @Test
    void acceptsAnAnswerBackedByItsQuote() {
        assertThat(check(true, "The late fee is $8.50.", "a late fee of $8.50 is added"))
                .isEqualTo("The late fee is $8.50.");
    }

    @Test
    void rejectsAQuoteThatIsNotOnTheBill() {
        assertThat(check(true, "The late fee is $9.", "a late fee of $9 is added")).isNull();
    }

    @Test
    void showsTheQuoteWhenTheAnswerHasAnotherNumber() {
        assertThat(check(true, "The late fee is $85.", "late fee of $8.50"))
                .isEqualTo("The bill says: late fee of $8.50");
    }

    @Test
    void comparesNumbersByValue() {
        assertThat(check(true, "Up to $6000.", "The limit is $6,000.00.")).isEqualTo("Up to $6000.");
    }

    @Test
    void acceptsNumbersFromTheQuestion() {
        assertThat(checker.check(new PassageAnswer("late fee of $8.50", true, "Yes, 10 days late costs $8.50."),
                "Is there a fee if I pay 10 days late?", PASSAGES)).startsWith("Yes");
    }

    @Test
    void treatsAMissingAnswerOrQuoteAsNotFound() {
        assertThat(check(false, "It is $8.50.", "late fee of $8.50")).isNull();
        assertThat(check(true, "It is $8.50.", " ")).isNull();
        assertThat(check(true, null, "late fee of $8.50")).isNull();
        assertThat(checker.check(null, "?", PASSAGES)).isNull();
    }
}
