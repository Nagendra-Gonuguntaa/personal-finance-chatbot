package dev.billchat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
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
                LocalDate.of(2026, 12, 8), LocalDate.of(2027, 1, 8)), List.of());
        Bill empty = bills.save("b.pdf", new BillDetails(null, null, null, null), List.of());
        assertThat(bills.findAll()).contains(full, empty);
    }

    @Test
    void returnsTheChunksOfOneBillInOrder() {
        BillDetails details = new BillDetails("Pebble Mobile", null, null, null);
        Bill phone = bills.save("c.pdf", details,
                List.of(new Chunk(0, "first", new float[] {0.25f, -1.5f}), new Chunk(1, "second", new float[] {3, 4})));
        bills.save("d.pdf", details, List.of(new Chunk(0, "other bill", new float[] {9, 9})));

        List<Chunk> chunks = bills.chunksOf(phone.id());

        assertThat(chunks).extracting(Chunk::text).containsExactly("first", "second");
        assertThat(chunks.getFirst().embedding()).containsExactly(0.25f, -1.5f);
    }

    @Test
    void deletesABillWithItsTextAndLeavesTheOthers() {
        BillDetails details = new BillDetails("Pebble Mobile", null, null, null);
        Bill gone = bills.save("f.pdf", details, List.of(new Chunk(0, "gone", new float[] {1})));
        Bill kept = bills.save("g.pdf", details, List.of(new Chunk(0, "kept", new float[] {1})));

        assertThat(bills.delete(gone.id())).isTrue();

        assertThat(bills.findAll()).contains(kept).doesNotContain(gone);
        assertThat(bills.chunksOf(gone.id())).isEmpty();
        assertThat(bills.chunksOf(kept.id())).hasSize(1);
        assertThat(bills.delete(gone.id())).isFalse();
    }

    @Test
    void storesNothingWhenAChunkCannotBeSaved() {
        int before = bills.findAll().size();
        Chunk chunk = new Chunk(0, "same place twice", new float[] {1});
        assertThatThrownBy(() -> bills.save("e.pdf", new BillDetails("Gym", null, null, null), List.of(chunk, chunk)))
                .isInstanceOf(DataAccessException.class);
        assertThat(bills.findAll()).hasSize(before);
    }
}
