package dev.billchat;

import java.util.List;

/**
 * A reply to a question, with the evidence for it.
 *
 * @param found    false when the bills don't hold the answer
 * @param bills    the bills it rests on: none when no bill fits, and several for a question about all of them
 * @param quote    the words on the bill that it rests on, or null when it came from the table
 * @param searched the passages that the search returned, best match first
 */
public record Answer(String text, boolean found, List<Bill> bills, String quote, List<String> searched) {

    static Answer noBill(String text) {
        return new Answer(text, false, List.of(), null, List.of());
    }

    static Answer fromTable(String text, boolean found, Bill bill) {
        return fromTable(text, found, List.of(bill));
    }

    static Answer fromTable(String text, boolean found, List<Bill> bills) {
        return new Answer(text, found, bills, null, List.of());
    }

    static Answer notInText(String text, Bill bill, List<String> searched) {
        return new Answer(text, false, List.of(bill), null, searched);
    }

    /** The file it came from, or null unless exactly one bill is behind it. */
    String fileName() {
        return bills.size() == 1 ? bills.getFirst().fileName() : null;
    }
}
