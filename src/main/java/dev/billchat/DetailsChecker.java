package dev.billchat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

/**
 * Decides which of the AI's details can be trusted.
 *
 * <p>An AI can return a date that doesn't exist or a biller that isn't on the bill, and it will sound just as sure as
 * when it is right. These rules stop such a detail before it is stored.
 *
 * <ol>
 * <li>Biller: remove spaces at the ends. Keep it only if it appears in the bill's text, ignoring capitals.
 * <li>Amount: allow a leading $ and commas, so "$1,250.00" becomes 1250.00. Keep it only if it is above zero.
 * <li>Dates: must be real dates written as yyyy-MM-dd. "2026-02-30" is not a real date.
 * <li>A due date before the bill date can't be right, so drop the due date and keep the bill date.
 * </ol>
 *
 * A detail that fails its rule becomes null, meaning "not found". One bad detail does not affect the others.
 */
@Component
public class DetailsChecker {

    private static final Pattern AMOUNT = Pattern.compile("\\$?\\d[\\d,]*(\\.\\d{1,2})?");

    public BillDetails check(RawDetails raw, String billText) {
        LocalDate billDate = checkDate(raw.billDate());
        LocalDate dueDate = checkDate(raw.dueDate());
        if (billDate != null && dueDate != null && dueDate.isBefore(billDate)) {
            dueDate = null;
        }
        return new BillDetails(checkBiller(raw.biller(), billText), checkAmount(raw.amount()), billDate, dueDate);
    }

    private static String checkBiller(String biller, String billText) {
        if (biller == null || biller.isBlank()) {
            return null;
        }
        String name = biller.strip();
        boolean onTheBill = billText.toLowerCase(Locale.ROOT).contains(name.toLowerCase(Locale.ROOT));
        return onTheBill ? name : null;
    }

    private static BigDecimal checkAmount(String amount) {
        if (amount == null || !AMOUNT.matcher(amount.strip()).matches()) {
            return null;
        }
        BigDecimal value = new BigDecimal(amount.strip().replace("$", "").replace(",", ""));
        return value.signum() > 0 ? value : null;
    }

    private static LocalDate checkDate(String date) {
        if (date == null) {
            return null;
        }
        try {
            return LocalDate.parse(date.strip());
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
