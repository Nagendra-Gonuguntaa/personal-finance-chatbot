package dev.billchat;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** Starts the whole application once, so this also proves that the parts fit together. */
@SpringBootTest
@ActiveProfiles("test")
class BillRepositoryTest {

    @Autowired
    BillRepository bills;

    @Test
    void returnsWhatWasSavedIncludingMissingDetails() {
        Bill full = bills.save("a.pdf", new BillDetails("Clearbrook Water", new BigDecimal("131.70"),
                LocalDate.of(2026, 12, 8), LocalDate.of(2027, 1, 8)));
        Bill empty = bills.save("b.pdf", new BillDetails(null, null, null, null));
        assertThat(bills.findAll()).containsExactly(full, empty);
    }
}
