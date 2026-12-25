package dev.billchat;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/** Reads the answer key for the sample bills. */
final class KnownAnswers {

    private KnownAnswers() {
    }

    static Map<String, BillDetails> load(Path csv) throws IOException {
        Map<String, BillDetails> answers = new LinkedHashMap<>();
        for (String line : Files.readAllLines(csv).stream().skip(1).toList()) {
            // The invented names have no commas, so a plain split is enough. -1 keeps an empty last column.
            String[] cell = line.split(",", -1);
            answers.put(cell[0], new BillDetails(cell[1], new BigDecimal(cell[2]), date(cell[3]), date(cell[4])));
        }
        return answers;
    }

    private static LocalDate date(String text) {
        return text.isEmpty() ? null : LocalDate.parse(text);
    }
}
