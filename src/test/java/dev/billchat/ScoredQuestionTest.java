package dev.billchat;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.billchat.ScoredQuestion.Kind;

class ScoredQuestionTest {

    private static final ScoredQuestion LATE_FEE = new ScoredQuestion(Kind.SEARCH, "Late fee?", "phone.pdf", "$8.50");

    private static Answer answer(String text, String file, String... searched) {
        Bill bill = new Bill(1, file, new BillDetails("Biller", null, null, null));
        return new Answer(text, true, List.of(bill), null, List.of(searched));
    }

    @Test
    void loadsTheWholeQuestionSet() throws IOException {
        List<ScoredQuestion> questions = ScoredQuestion.load(Path.of("sample-bills/questions.txt"));
        assertThat(questions).filteredOn(q -> q.kind() == Kind.TABLE).hasSize(10);
        assertThat(questions).filteredOn(q -> q.kind() == Kind.SEARCH).hasSize(10);
        assertThat(questions).filteredOn(q -> q.kind() == Kind.NONE).hasSize(15);
    }

    @Test
    void needsTheRightFactFromTheRightBill() {
        assertThat(LATE_FEE.isAnsweredBy(answer("It's $8.50.", "phone.pdf"))).isTrue();
        assertThat(LATE_FEE.isAnsweredBy(answer("It's $9.00.", "phone.pdf"))).isFalse();
        assertThat(LATE_FEE.isAnsweredBy(answer("It's $8.50.", "gas.pdf"))).isFalse();
    }

    @Test
    void ranksThePassageThatHoldsTheAnswer() {
        assertThat(LATE_FEE.rankIn(answer("", "phone.pdf", "Pay by Friday", "A fee of $8.50"))).isEqualTo(2);
        assertThat(LATE_FEE.rankIn(answer("", "phone.pdf", "Pay by Friday"))).isZero();
    }

    @Test
    void anUnanswerableQuestionIsRightOnlyWhenTheBotSaysSo() {
        ScoredQuestion loan = new ScoredQuestion(Kind.NONE, "Car loan?", "", "");
        assertThat(loan.isAnsweredBy(Answer.noBill("none"))).isTrue();
        assertThat(loan.isAnsweredBy(answer("Friday", "gas.pdf"))).isFalse();
    }
}
