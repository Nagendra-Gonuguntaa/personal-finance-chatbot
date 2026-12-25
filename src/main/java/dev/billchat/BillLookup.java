package dev.billchat;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

/**
 * Finds the one bill that a question is about.
 *
 * <p>There can be several bills from one biller, such as electricity for November and December. "When is my
 * electricity bill due?" almost always means the next one to pay.
 *
 * <ol>
 * <li>Only look at bills from this biller, ignoring capitals.
 * <li>Choose the earliest due date that is today or later.
 * <li>If every due date has passed, choose the latest one.
 * <li>A bill without a due date is chosen only when no bill from this biller has one.
 * <li>If the biller has no bills, or the name is null or blank, return Optional.empty().
 * </ol>
 */
@Component
public class BillLookup {

    public Optional<Bill> find(List<Bill> bills, String biller, LocalDate today) {
        if (biller == null || biller.isBlank()) {
            return Optional.empty();
        }
        // Called on the asked-for name, which is never null here. A stored biller can be null.
        List<Bill> fromBiller = bills.stream()
                .filter(bill -> biller.strip().equalsIgnoreCase(bill.details().biller()))
                .toList();
        List<Bill> earliestDueFirst = fromBiller.stream()
                .filter(bill -> bill.details().dueDate() != null)
                .sorted(Comparator.comparing(bill -> bill.details().dueDate()))
                .toList();
        if (earliestDueFirst.isEmpty()) {
            return fromBiller.stream().findFirst();
        }
        return earliestDueFirst.stream()
                .filter(bill -> !bill.details().dueDate().isBefore(today))
                .findFirst()
                .or(() -> Optional.of(earliestDueFirst.getLast()));
    }
}
