package dev.billchat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

/**
 * Decides whether an answer from the bill's text can be shown.
 *
 * <ol>
 * <li>The quote must really be in one of the passages, ignoring capitals and spacing. Otherwise it was made up, and
 * the answer counts as not found.
 * <li>Every number in the answer must be in the quote or the question. Otherwise the quote is shown on its own.
 * </ol>
 *
 * It can't catch a true quote that answers a different question. Only scoring against known answers finds that.
 */
@Component
public class PassageAnswerChecker {

    private static final Pattern NUMBER = Pattern.compile("\\d[\\d,]*(\\.\\d+)?");

    /** The text to show, or null when the answer can't be trusted. */
    public String check(PassageAnswer raw, String question, List<String> passages) {
        if (raw == null || !raw.found() || raw.answer() == null || raw.answer().isBlank()
                || raw.quote() == null || raw.quote().isBlank()) {
            return null;
        }
        String quote = tidy(raw.quote());
        if (passages.stream().noneMatch(passage -> tidy(passage).contains(quote))) {
            return null;
        }
        boolean numbersMatch = numbers(raw.quote() + " " + question).containsAll(numbers(raw.answer()));
        return numbersMatch ? raw.answer().strip() : "The bill says: " + raw.quote().strip();
    }

    private static String tidy(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").strip();
    }

    /** As values, so that "$6,000" and "6000.00" count as the same number. */
    private static Set<BigDecimal> numbers(String text) {
        return NUMBER.matcher(text).results()
                .map(match -> new BigDecimal(match.group().replace(",", "")).stripTrailingZeros())
                .collect(Collectors.toSet());
    }
}
