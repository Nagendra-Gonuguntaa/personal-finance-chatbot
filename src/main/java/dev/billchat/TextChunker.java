package dev.billchat;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

/**
 * Cuts a bill's text into small pieces for the search.
 *
 * <p>An embedding is one summary of a whole piece. If the piece is a full page, the late fee is lost among everything
 * else, and if it is a few words, it loses its context. A few lines is a middle way. Lines are never cut in half, and
 * each piece repeats the last line of the one before, so a rule that runs over two lines is whole in at least one.
 */
@Component
public class TextChunker {

    static final int MAX_LENGTH = 300;

    public List<String> split(String text) {
        List<String> chunks = new ArrayList<>();
        List<String> current = new ArrayList<>();
        for (String line : text.lines().map(String::strip).filter(line -> !line.isEmpty()).toList()) {
            if (!current.isEmpty() && !fits(current, line)) {
                chunks.add(String.join("\n", current));
                current = new ArrayList<>(List.of(current.getLast()));
                if (!fits(current, line)) {
                    current.clear();
                }
            }
            current.add(line);
        }
        if (!current.isEmpty()) {
            chunks.add(String.join("\n", current));
        }
        return chunks;
    }

    private static boolean fits(List<String> lines, String next) {
        return String.join("\n", lines).length() + 1 + next.length() <= MAX_LENGTH;
    }
}
