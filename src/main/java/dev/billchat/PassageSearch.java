package dev.billchat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

/**
 * The retrieval half of RAG: finds the pieces of a bill whose meaning is closest to a question.
 *
 * <p>It compares the question with every piece of the bill. A bill has tens of pieces at most, so this takes well under
 * a millisecond and is exact. A vector database earns its place when there are far more pieces to compare.
 */
@Component
public class PassageSearch {

    static final int RESULTS = 3;

    private final TextChunker chunker;
    private final TextEmbedder embedder;

    public PassageSearch(TextChunker chunker, TextEmbedder embedder) {
        this.chunker = chunker;
        this.embedder = embedder;
    }

    /** Prepares a bill's text for searching. */
    public List<Chunk> index(String biller, String text) {
        List<String> pieces = chunker.split(text);
        List<float[]> embeddings = embedder.embedPassages(biller, pieces);
        List<Chunk> chunks = new ArrayList<>();
        for (int i = 0; i < pieces.size(); i++) {
            chunks.add(new Chunk(i, pieces.get(i), embeddings.get(i)));
        }
        return chunks;
    }

    /** The best matching pieces, closest first. */
    public List<String> find(String question, List<Chunk> chunks) {
        float[] asked = embedder.embedQuestion(question);
        return chunks.stream()
                .sorted(Comparator.comparingDouble((Chunk chunk) -> similarity(asked, chunk.embedding())).reversed())
                .limit(RESULTS)
                .map(Chunk::text)
                .toList();
    }

    /** The bill with the piece that best matches the question, for when nothing else says which bill is meant. */
    public Optional<Bill> closestBill(String question, Map<Bill, List<Chunk>> chunksByBill) {
        float[] asked = embedder.embedQuestion(question);
        return chunksByBill.entrySet().stream()
                .filter(entry -> !entry.getValue().isEmpty())
                .max(Comparator.comparingDouble(entry -> entry.getValue().stream()
                        .mapToDouble(chunk -> similarity(asked, chunk.embedding())).max().orElseThrow()))
                .map(Map.Entry::getKey);
    }

    /** Cosine similarity: 1 when two embeddings point the same way, near 0 when they are unrelated. */
    static double similarity(float[] a, float[] b) {
        if (a.length != b.length) {
            throw new IllegalArgumentException("These embeddings come from different models or settings");
        }
        double dot = 0;
        double lengthA = 0;
        double lengthB = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            lengthA += a[i] * a[i];
            lengthB += b[i] * b[i];
        }
        return dot / Math.sqrt(lengthA * lengthB);
    }
}
