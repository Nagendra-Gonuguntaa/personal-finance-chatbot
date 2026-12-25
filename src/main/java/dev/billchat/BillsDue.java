package dev.billchat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

/**
 * Lists the bills due in a period, earliest first, and adds them up.
 *
 * <p>The search used for small print returns the closest matches, not all of them, so a total built on it could miss a
 * bill without anyone noticing. This goes through every stored bill instead.
 *
 * <p>Anything that makes the total less certain is said in the answer: a bill added twice, a missing amount or due
 * date, and a date that has passed, because the chatbot doesn't know what has been paid.
 */
@Component
public class BillsDue {

    public Answer answer(List<Bill> stored, Period period, LocalDate today) {
        List<Bill> dated = stored.stream()
                .filter(bill -> bill.details().dueDate() != null)
                .sorted(Comparator.comparing(bill -> bill.details().dueDate()))
                .toList();
        List<Bill> matching = dated.stream().filter(bill -> period.contains(bill.details().dueDate())).toList();
        List<Bill> due = withoutCopies(matching);
        String text = due.isEmpty() ? nothingDue(period) : listed(due, period);

        List<Bill> behind = new ArrayList<>(matching);
        if (due.isEmpty()) {
            dated.stream().filter(bill -> !bill.details().dueDate().isBefore(today)).findFirst().ifPresent(behind::add);
            text += behind.isEmpty() ? "" : " The next one is " + line(behind.getFirst()) + ".";
        }
        List<Bill> undated = withoutCopies(stored.stream().filter(bill -> bill.details().dueDate() == null).toList());
        behind.addAll(undated);
        if (period.last() == null && dated.stream().anyMatch(bill -> bill.details().dueDate().isBefore(today))) {
            text += "\nI left out bills due before today, because I don't know which ones you've paid.";
        }
        return Answer.fromTable(text + notes(matching, due, undated, today), true, behind);
    }

    private static String nothingDue(Period period) {
        return "No bills are due " + period.name() + days(period) + ".";
    }

    private static String listed(List<Bill> due, Period period) {
        BigDecimal total = due.stream().map(bill -> bill.details().amount()).filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        String count = due.size() == 1 ? "1 bill is due " : due.size() + " bills are due ";
        String sum = total.signum() == 0 ? "" : ", " + Detail.format(total) + " in total";
        return count + period.name() + days(period) + sum + ":\n"
                + due.stream().map(bill -> "• " + line(bill)).collect(Collectors.joining("\n"));
    }

    private static String line(Bill bill) {
        String amount = Detail.AMOUNT.valueFrom(bill.details());
        return name(bill) + ": " + (amount == null ? "amount not found" : amount) + ", due "
                + Detail.DUE_DATE.valueFrom(bill.details());
    }

    private static String notes(List<Bill> matching, List<Bill> due, List<Bill> undated, LocalDate today) {
        List<String> notes = new ArrayList<>();
        if (due.stream().anyMatch(bill -> bill.details().dueDate().isBefore(today))) {
            notes.add("Some of these dates have passed. I don't know which bills you've paid.");
        }
        if (due.size() < matching.size()) {
            notes.add("I counted bills with the same biller, amount and due date once.");
        }
        List<Bill> unpriced = due.stream().filter(bill -> bill.details().amount() == null).toList();
        if (!unpriced.isEmpty()) {
            notes.add("The total leaves out " + names(unpriced) + ", because I found no amount.");
        }
        if (!undated.isEmpty()) {
            notes.add("I left out " + names(undated) + ", because I found no due date.");
        }
        return notes.isEmpty() ? "" : "\n" + String.join("\n", notes);
    }

    /** The same bill can be stored twice, such as once as a PDF and once as a photo. */
    private static List<Bill> withoutCopies(List<Bill> bills) {
        List<Bill> kept = new ArrayList<>();
        for (Bill bill : bills) {
            if (kept.stream().noneMatch(other -> isCopy(bill.details(), other.details()))) {
                kept.add(bill);
            }
        }
        return kept;
    }

    private static boolean isCopy(BillDetails a, BillDetails b) {
        return a.biller() != null && a.biller().equalsIgnoreCase(b.biller())
                && a.amount() != null && b.amount() != null && a.amount().compareTo(b.amount()) == 0
                && Objects.equals(a.dueDate(), b.dueDate());
    }

    /** The dates that "this week" was taken to mean, so that a misunderstanding shows. */
    private static String days(Period period) {
        if (period.last() == null) {
            return "";
        }
        String last = Detail.format(period.last());
        return period.first().equals(period.last()) ? " (" + last + ")"
                : " (" + Detail.format(period.first()) + " to " + last + ")";
    }

    private static String names(List<Bill> bills) {
        return bills.stream().map(BillsDue::name).collect(Collectors.joining(", "));
    }

    private static String name(Bill bill) {
        return bill.details().biller() == null ? bill.fileName() : bill.details().biller();
    }
}
