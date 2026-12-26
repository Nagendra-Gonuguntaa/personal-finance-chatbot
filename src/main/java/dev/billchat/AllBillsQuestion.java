package dev.billchat;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

/**
 * Recognises a question about every bill, such as "What is due this week?", and works out which days it means.
 *
 * <p>No AI is involved, so the days are always right and the answer costs no requests. The risk is catching a question
 * that is really about one bill, such as "How much do I owe for electricity this month?". So every word has to be one
 * that this class knows. A single unknown word, here "for" and "electricity", leaves the question to the AI.
 *
 * <ol>
 * <li>Take out the period. A week runs from Monday to Sunday. Without a period, it means from today on.
 * <li>The rest must be about paying: "due", "owe", "pay" or "coming up", or "bills" when there is a period.
 * <li>Every remaining word must be an ordinary question word.
 * </ol>
 */
@Component
public class AllBillsQuestion {

    private static final Set<String> ABOUT_PAYING = Set.of("due", "owe", "pay", "upcoming", "coming");
    private static final Set<String> ORDINARY = Set.of("what", "what's", "whats", "which", "when", "how", "much", "many", "is", "are", "do", "i",
            "will", "have", "need", "to", "be", "all", "of", "my", "the", "bills", "payments", "everything", "anything",
            "any", "there", "in", "total", "altogether", "up", "show", "list", "me", "and", "please");

    private static final String MONTHS = String.join("|",
            Arrays.stream(Month.values()).map(month -> month.name().toLowerCase(Locale.ENGLISH)).toList());
    private static final Pattern NAMED_DAYS = Pattern.compile("\\b(today|tomorrow|(this|next) (week|month))\\b");
    private static final Pattern NEXT_DAYS = Pattern.compile("\\b(?:in |over |within )?(?:the )?next (\\d{1,3}) days\\b");
    private static final Pattern MONTH = Pattern.compile("\\bin (" + MONTHS + ")(?: (20\\d{2}))?\\b");

    /** The days asked about, or empty when this isn't clearly a question about every bill. */
    public Optional<Period> periodIn(String question, LocalDate today) {
        String asked = question.toLowerCase(Locale.ENGLISH).replace('’', '\'').replaceAll("[^a-z0-9']+", " ").strip();
        Period period = null;
        for (Pattern pattern : List.of(NAMED_DAYS, NEXT_DAYS, MONTH)) {
            Matcher matcher = pattern.matcher(asked);
            if (matcher.find()) {
                period = toPeriod(pattern, matcher.toMatchResult(), today);
                asked = matcher.replaceFirst(" ");
                break;
            }
        }
        Set<String> words = new HashSet<>(List.of(asked.strip().split(" +")));
        boolean aboutPaying = words.stream().anyMatch(ABOUT_PAYING::contains)
                || (period != null && words.contains("bills"));
        boolean onlyKnownWords = words.stream().allMatch(word -> ORDINARY.contains(word) || ABOUT_PAYING.contains(word));
        if (!aboutPaying || !onlyKnownWords) {
            return Optional.empty();
        }
        return Optional.of(period == null ? new Period("from today on", today, null) : period);
    }

    private static Period toPeriod(Pattern pattern, MatchResult match, LocalDate today) {
        if (pattern == NEXT_DAYS) {
            int days = Integer.parseInt(match.group(1));
            return new Period("in the next " + days + " days", today, today.plusDays(days));
        }
        if (pattern == MONTH) {
            Month month = Month.valueOf(match.group(1).toUpperCase(Locale.ENGLISH));
            YearMonth meant = match.group(2) == null ? nearest(month, today)
                    : YearMonth.of(Integer.parseInt(match.group(2)), month);
            return month("in " + month.getDisplayName(TextStyle.FULL, Locale.ENGLISH), meant);
        }
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return switch (match.group()) {
            case "today" -> new Period("today", today, today);
            case "tomorrow" -> new Period("tomorrow", today.plusDays(1), today.plusDays(1));
            case "this week" -> new Period("this week", monday, monday.plusDays(6));
            case "next week" -> new Period("next week", monday.plusWeeks(1), monday.plusDays(13));
            case "this month" -> month("this month", YearMonth.from(today));
            default -> month("next month", YearMonth.from(today).plusMonths(1));
        };
    }

    private static Period month(String name, YearMonth month) {
        return new Period(name, month.atDay(1), month.atEndOfMonth());
    }

    /** "Due in January" asked in December means next month, not last January. */
    private static YearMonth nearest(Month month, LocalDate today) {
        YearMonth thisYear = YearMonth.of(today.getYear(), month);
        return thisYear.isBefore(YearMonth.from(today)) ? thisYear.plusYears(1) : thisYear;
    }
}
