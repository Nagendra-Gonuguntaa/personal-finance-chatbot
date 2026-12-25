package dev.billchat;

import java.util.List;

/**
 * A reply to a question, with the evidence for it.
 *
 * @param found    false when the bills don't hold the answer
 * @param fileName the bill it is about, or null when no bill fits
 * @param quote    the words on the bill that it rests on, or null when it came from the table
 * @param searched the passages that the search returned, best match first
 */
public record Answer(String text, boolean found, String fileName, String quote, List<String> searched) {

    static Answer noBill(String text) {
        return new Answer(text, false, null, null, List.of());
    }

    static Answer fromTable(String text, boolean found, String fileName) {
        return new Answer(text, found, fileName, null, List.of());
    }

    static Answer notInText(String text, String fileName, List<String> searched) {
        return new Answer(text, false, fileName, null, searched);
    }
}
