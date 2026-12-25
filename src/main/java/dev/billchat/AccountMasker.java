package dev.billchat;

import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

/**
 * Hides all but the last four digits of account numbers, before the text is stored or sent to be embedded.
 *
 * <p>A number is hidden when it has at least 5 digits and follows a word such as "account", or when it has at least 8
 * digits anywhere. Dates and amounts stay readable. The long-number rule also hides phone numbers, which is the price
 * of being careful. Names and addresses are not hidden.
 */
@Component
public class AccountMasker {

    private static final String ISO_DATE = "\\d{4}-\\d{2}-\\d{2}";
    /** Digits that may be grouped with spaces or hyphens. It stops before a date and never starts inside one. */
    private static final String DIGITS =
            "(?<!\\d)(?<!\\d-)(?!" + ISO_DATE + ")\\d(?:(?![ -]?" + ISO_DATE + ")[ -]?\\d)+";
    private static final Pattern AFTER_A_LABEL = Pattern.compile(
            "(?i)\\b(?:account|acct|customer|member|card|policy|ref|reference)\\b\\D{0,25}?(" + DIGITS + ")");
    private static final Pattern ANYWHERE = Pattern.compile("(" + DIGITS + ")");

    public String mask(String text) {
        return mask(mask(text, AFTER_A_LABEL, 5), ANYWHERE, 8);
    }

    private static String mask(String text, Pattern pattern, int fewestDigits) {
        return pattern.matcher(text).replaceAll(match ->
                Matcher.quoteReplacement(before(match) + hide(match.group(1), fewestDigits)));
    }

    private static String before(MatchResult match) {
        return match.group().substring(0, match.start(1) - match.start());
    }

    private static String hide(String number, int fewestDigits) {
        int digits = countDigits(number);
        if (digits < fewestDigits) {
            return number;
        }
        int toHide = digits - 4;
        StringBuilder hidden = new StringBuilder();
        for (char c : number.toCharArray()) {
            hidden.append(Character.isDigit(c) && toHide-- > 0 ? '*' : c);
        }
        return hidden.toString();
    }

    private static int countDigits(String text) {
        return (int) text.chars().filter(Character::isDigit).count();
    }
}
