package dev.billchat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class PassageSearchTest {

    private final TextEmbedder embedder = mock(TextEmbedder.class);
    private final PassageSearch search = new PassageSearch(new TextChunker(), embedder);

    private static Chunk chunk(String text, float... embedding) {
        return new Chunk(0, text, embedding);
    }

    @Test
    void returnsTheClosestPassagesFirst() {
        given(embedder.embedQuestion("late fee?")).willReturn(new float[] {1, 0});
        assertThat(search.find("late fee?", List.of(chunk("opposite", -1, 0), chunk("unrelated", 0, 1),
                chunk("same", 2, 0), chunk("close", 1, 1)))).containsExactly("same", "close", "unrelated");
    }

    @Test
    void pairsEachPieceWithItsOwnEmbedding() {
        given(embedder.embedPassages(any(), any())).willReturn(List.of(new float[] {1}, new float[] {2}));
        String first = "a".repeat(200);
        String second = "b".repeat(200);
        List<Chunk> chunks = search.index("Water", first + "\n" + second);
        assertThat(chunks).extracting(Chunk::text).containsExactly(first, second);
        assertThat(chunks).extracting(chunk -> chunk.embedding()[0]).containsExactly(1f, 2f);
    }

    @Test
    void findsTheBillWithTheSingleBestPiece() {
        given(embedder.embedQuestion("late fee?")).willReturn(new float[] {1, 0});
        Bill phone = new Bill(1, "phone.pdf", null);
        Bill gym = new Bill(2, "gym.pdf", null);
        Bill empty = new Bill(3, "old.pdf", null);
        assertThat(search.closestBill("late fee?", Map.of(
                phone, List.of(chunk("unrelated", 0, 1), chunk("same", 1, 0)),
                gym, List.of(chunk("close", 1, 1), chunk("close", 1, 1)),
                empty, List.of()))).contains(phone);
        assertThat(search.closestBill("late fee?", Map.of(empty, List.of()))).isEmpty();
    }

    @Test
    void measuresDirectionAndNotLength() {
        assertThat(PassageSearch.similarity(new float[] {1, 2}, new float[] {10, 20})).isCloseTo(1, within(1e-6));
        assertThat(PassageSearch.similarity(new float[] {1, 0}, new float[] {0, 5})).isZero();
    }

    @Test
    void refusesToCompareEmbeddingsOfDifferentSizes() {
        assertThatThrownBy(() -> PassageSearch.similarity(new float[] {1}, new float[] {1, 2}))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
