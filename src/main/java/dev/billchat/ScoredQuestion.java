package dev.billchat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** One line of questions.txt: a question, and what a right answer looks like. */
record ScoredQuestion(Kind kind, String question, String fileName, String mustContain) {

    enum Kind { TABLE, SEARCH, NONE }

    static List<ScoredQuestion> load(Path file) throws IOException {
        return Files.readAllLines(file).stream()
                .filter(line -> !line.isBlank() && !line.startsWith("#"))
                .map(line -> line.split("\\|", -1))
                .map(cell -> new ScoredQuestion(Kind.valueOf(cell[0].strip()), cell[1].strip(), cell[2].strip(),
                        cell[3].strip()))
                .toList();
    }

    /** Right facts from the right bill, or an admission that no bill has the answer. */
    boolean isAnsweredBy(Answer answer) {
        return kind == Kind.NONE
                ? !answer.found()
                : fileName.equals(answer.fileName()) && answer.text().contains(mustContain);
    }

    /** Where the search ranked the passage with the answer: 1 is best, 0 means it was missed. */
    int rankIn(Answer answer) {
        for (int i = 0; i < answer.searched().size() && fileName.equals(answer.fileName()); i++) {
            if (answer.searched().get(i).contains(mustContain)) {
                return i + 1;
            }
        }
        return 0;
    }
}
