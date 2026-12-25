package dev.billchat;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** One example or more for each rule in DetailsChecker. */
class DetailsCheckerTest {

    private static final String TEXT = "CLEARBROOK WATER\nPLEASE PAY $1,250.00\nPayment due 08 Jan 2027";
    private final DetailsChecker checker = new DetailsChecker();

    private BillDetails check(String biller, String amount, String billDate, String dueDate) {
        return checker.check(new RawDetails(biller, amount, billDate, dueDate), TEXT);
    }

    @Test
    void keepsFourGoodDetails() {
        assertThat(check("Clearbrook Water", "1250.00", "2026-12-08", "2027-01-08")).isEqualTo(new BillDetails(
                "Clearbrook Water", new BigDecimal("1250.00"), LocalDate.of(2026, 12, 8), LocalDate.of(2027, 1, 8)));
    }

    @Test
    void removesSpacesAroundTheBiller() {
        assertThat(check("  Clearbrook Water ", "1", "", "").biller()).isEqualTo("Clearbrook Water");
    }

    @Test
    void dropsABillerThatIsNotOnTheBill() {
        assertThat(check("Harbour Light Electricity", "1", "", "").biller()).isNull();
    }

    @Test
    void acceptsADollarSignAndCommas() {
        assertThat(check("", "$1,250.00", "", "").amount()).isEqualByComparingTo("1250.00");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  ", "free", "0", "0.00", "-5.00", "12.50 or 13.00"})
    void dropsAnAmountThatIsNotAPositiveNumber(String amount) {
        assertThat(check("", amount, "", "").amount()).isNull();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  ", "soon", "2026-02-30", "08/01/2027"})
    void dropsADateThatIsNotReal(String date) {
        BillDetails details = check("", "", date, date);
        assertThat(details.billDate()).isNull();
        assertThat(details.dueDate()).isNull();
    }

    @Test
    void dropsADueDateBeforeTheBillDate() {
        BillDetails details = check("", "", "2026-12-08", "2026-12-07");
        assertThat(details.billDate()).isEqualTo("2026-12-08");
        assertThat(details.dueDate()).isNull();
    }

    @Test
    void allowsABillDueOnTheDayItIsIssued() {
        assertThat(check("", "", "2026-12-08", "2026-12-08").dueDate()).isEqualTo("2026-12-08");
    }

    @Test
    void keepsADueDateWhenTheBillDateIsMissing() {
        assertThat(check("", "", "", "2027-01-08").dueDate()).isEqualTo("2027-01-08");
    }

    @Test
    @DisplayName("one bad detail does not affect the others")
    void judgesEachDetailAlone() {
        BillDetails details = check(null, "free", "2026-12-08", "2027-01-08");
        assertThat(details.biller()).isNull();
        assertThat(details.amount()).isNull();
        assertThat(details.dueDate()).isEqualTo("2027-01-08");
    }
}
