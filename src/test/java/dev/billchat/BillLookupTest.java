package dev.billchat;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** One example or more for each rule in BillLookup. */
class BillLookupTest {

    private static final Bill NOVEMBER = bill(1, "Harbour Light Electricity", "2026-12-03");
    private static final Bill DECEMBER = bill(2, "Harbour Light Electricity", "2027-01-04");
    private static final Bill JANUARY = bill(3, "Harbour Light Electricity", "2027-02-03");
    private static final Bill NO_DUE_DATE = bill(4, "Harbour Light Electricity", null);
    private static final Bill GYM = bill(5, "Ironwood Gym", null);
    private static final Bill NO_BILLER = bill(6, null, "2026-12-26");

    private final BillLookup lookup = new BillLookup();

    private static Bill bill(long id, String biller, String dueDate) {
        return new Bill(id, id + ".pdf", new BillDetails(biller, BigDecimal.TEN, null,
                dueDate == null ? null : LocalDate.parse(dueDate)));
    }

    private Bill find(String biller, String today, Bill... bills) {
        return lookup.find(List.of(bills), biller, LocalDate.parse(today)).orElse(null);
    }

    @Test
    void choosesTheNextBillToPay() {
        assertThat(find("Harbour Light Electricity", "2026-12-25", JANUARY, NOVEMBER, DECEMBER)).isEqualTo(DECEMBER);
    }

    @Test
    void aBillDueTodayStillCounts() {
        assertThat(find("Harbour Light Electricity", "2027-01-04", NOVEMBER, DECEMBER, JANUARY)).isEqualTo(DECEMBER);
    }

    @Test
    void choosesTheLatestWhenAllAreInThePast() {
        assertThat(find("Harbour Light Electricity", "2027-06-01", JANUARY, NOVEMBER, DECEMBER)).isEqualTo(JANUARY);
    }

    @Test
    void ignoresCapitals() {
        assertThat(find("harbour light ELECTRICITY", "2026-12-25", DECEMBER)).isEqualTo(DECEMBER);
    }

    @Test
    void prefersABillWithADueDateEvenAPastOne() {
        assertThat(find("Harbour Light Electricity", "2027-06-01", NO_DUE_DATE, NOVEMBER)).isEqualTo(NOVEMBER);
    }

    @Test
    void returnsABillWithoutADueDateWhenItIsTheOnlyOne() {
        assertThat(find("Ironwood Gym", "2026-12-25", DECEMBER, GYM)).isEqualTo(GYM);
    }

    @Test
    void findsNothingForAnUnknownBiller() {
        assertThat(find("Pebble Mobile", "2026-12-25", DECEMBER, GYM, NO_BILLER)).isNull();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void findsNothingWithoutAName(String biller) {
        assertThat(find(biller, "2026-12-25", DECEMBER, NO_BILLER)).isNull();
    }
}
