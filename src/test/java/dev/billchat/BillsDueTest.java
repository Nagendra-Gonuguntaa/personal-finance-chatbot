package dev.billchat;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

class BillsDueTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 25);
    private static final Period THIS_WEEK = new Period("this week", LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 27));
    private static final Period THIS_MONTH =
            new Period("this month", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));
    private static final Period FROM_TODAY = new Period("from today on", TODAY, null);

    private static final Bill INTERNET = bill(1, "Copperline Internet", "59.99", LocalDate.of(2026, 12, 31));
    private static final Bill PHONE = bill(2, "Pebble Mobile", "42.00", LocalDate.of(2026, 12, 28));
    private static final Bill POWER = bill(3, "Harbour Light Electricity", "84.20", LocalDate.of(2026, 12, 3));
    private static final Bill GYM = bill(4, "Ironwood Gym", "39.00", null);

    private final BillsDue billsDue = new BillsDue();

    private static Bill bill(long id, String biller, String amount, LocalDate dueDate) {
        return new Bill(id, "file-" + id + ".pdf",
                new BillDetails(biller, amount == null ? null : new BigDecimal(amount), null, dueDate));
    }

    @Test
    void listsTheEarliestFirstAndAddsThemUp() {
        Answer answer = billsDue.answer(List.of(INTERNET, PHONE), THIS_MONTH, TODAY);
        assertThat(answer.text()).isEqualTo("""
                2 bills are due this month (1 December 2026 to 31 December 2026), $101.99 in total:
                • Pebble Mobile: $42.00, due 28 December 2026
                • Copperline Internet: $59.99, due 31 December 2026""");
        assertThat(answer.bills()).containsExactly(PHONE, INTERNET);
        assertThat(answer.found()).isTrue();
    }

    @Test
    void namesTheNextBillWhenNothingIsDue() {
        Answer answer = billsDue.answer(List.of(POWER, INTERNET, PHONE), THIS_WEEK, TODAY);
        assertThat(answer.text()).isEqualTo("No bills are due this week (21 December 2026 to 27 December 2026)."
                + " The next one is Pebble Mobile: $42.00, due 28 December 2026.");
        assertThat(answer.bills()).containsExactly(PHONE);
    }

    @Test
    void saysThatItCannotTellWhatIsPaid() {
        assertThat(billsDue.answer(List.of(POWER, PHONE), THIS_MONTH, TODAY).text())
                .contains("$126.20 in total", "I don't know which bills you've paid");
        assertThat(billsDue.answer(List.of(POWER, PHONE), FROM_TODAY, TODAY).text())
                .contains("$42.00 in total", "I left out bills due before today").doesNotContain("Harbour");
    }

    @Test
    void countsABillThatWasAddedTwiceOnce() {
        Bill photo = bill(9, "PEBBLE MOBILE", "42", PHONE.details().dueDate());
        Answer answer = billsDue.answer(List.of(PHONE, photo), THIS_MONTH, TODAY);
        assertThat(answer.text()).contains("1 bill is due", "$42.00 in total", "due date once");
        // Both are behind the answer, so deleting either one removes it from the page.
        assertThat(answer.bills()).containsExactly(PHONE, photo);
    }

    @Test
    void saysWhatItHadToLeaveOut() {
        Bill unpriced = bill(5, "Emberway Gas", null, LocalDate.of(2026, 12, 30));
        assertThat(billsDue.answer(List.of(PHONE, GYM, unpriced), THIS_MONTH, TODAY).text())
                .contains("$42.00 in total", "Emberway Gas: amount not found", "The total leaves out Emberway Gas",
                        "I left out Ironwood Gym, because I found no due date");
    }

    @Test
    void usesTheFileNameWhenTheBillerIsMissing() {
        assertThat(billsDue.answer(List.of(bill(6, null, "10.00", TODAY)), THIS_WEEK, TODAY).text())
                .contains("• file-6.pdf: $10.00");
    }
}
