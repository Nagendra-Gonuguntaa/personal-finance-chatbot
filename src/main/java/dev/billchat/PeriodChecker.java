package dev.billchat;

import java.time.LocalDate;
import java.time.Month;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

/**
 * Stops one month's amount being given for another. Asked for June's phone bill when only December's is stored, the AI
 * sometimes settled for December's.
 *
 * <p>It only judges months and years, such as "June" or "March 2025". Any other period, such as "last winter", passes.
 */
@Component
public class PeriodChecker {

    private static final Pattern YEAR = Pattern.compile("\\b20\\d{2}\\b");

    /** False when the period names a month or year in which the bill was neither issued nor due. */
    public boolean fits(String period, BillDetails details) {
        if (period == null) {
            return true;
        }
        List<String> words = Arrays.asList(period.toLowerCase(Locale.ENGLISH).split("[^a-z]+"));
        List<Month> months = Arrays.stream(Month.values())
                .filter(month -> words.contains(month.name().toLowerCase(Locale.ENGLISH))).toList();
        List<Integer> years = YEAR.matcher(period).results().map(match -> Integer.valueOf(match.group())).toList();
        if (months.isEmpty() && years.isEmpty()) {
            return true;
        }
        return Stream.of(details.billDate(), details.dueDate()).filter(Objects::nonNull)
                .anyMatch(date -> matches(date, months, years));
    }

    private static boolean matches(LocalDate date, List<Month> months, List<Integer> years) {
        return (months.isEmpty() || months.contains(date.getMonth()))
                && (years.isEmpty() || years.contains(date.getYear()));
    }
}
