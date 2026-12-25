package dev.billchat;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

class TextChunkerTest {

    private final TextChunker chunker = new TextChunker();

    @Test
    void keepsAShortBillInOnePieceAndDropsBlankLines() {
        assertThat(chunker.split("Water\n\n  Total $5  \n")).containsExactly("Water\nTotal $5");
    }

    @Test
    void losesNoLineAndRepeatsTheLastOneInTheNextPiece() {
        List<String> lines = IntStream.range(0, 40).mapToObj(i -> "This is line number " + i + " of the bill").toList();
        List<String> chunks = chunker.split(String.join("\n", lines));

        assertThat(chunks).hasSizeGreaterThan(3).allMatch(chunk -> chunk.length() <= TextChunker.MAX_LENGTH);
        assertThat(chunks.stream().flatMap(String::lines).distinct().toList()).isEqualTo(lines);
        for (int i = 1; i < chunks.size(); i++) {
            assertThat(chunks.get(i).lines().findFirst()).isEqualTo(chunks.get(i - 1).lines().reduce((a, b) -> b));
        }
    }

    @Test
    void neverCutsALongLine() {
        String longLine = "x".repeat(TextChunker.MAX_LENGTH + 50);
        assertThat(chunker.split("before\n" + longLine + "\nafter")).containsExactly("before", longLine, "after");
    }

    @Test
    void returnsNothingForBlankText() {
        assertThat(chunker.split(" \n ")).isEmpty();
    }
}
