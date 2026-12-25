package dev.billchat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** What a question is asking for. OTHER covers everything the table cannot answer. */
public enum Detail {
    BILLER("biller"), AMOUNT("amount"), BILL_DATE("bill date"), DUE_DATE("due date"), OTHER("other");

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);

    private final String label;

    Detail(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** The value as a person would read it, or null when the bill does not show it. */
    public String valueFrom(BillDetails details) {
        return switch (this) {
            case BILLER -> details.biller();
            case AMOUNT -> format(details.amount());
            case BILL_DATE -> format(details.billDate());
            case DUE_DATE -> format(details.dueDate());
            case OTHER -> null;
        };
    }

    private static String format(BigDecimal amount) {
        return amount == null ? null : String.format(Locale.ENGLISH, "$%,.2f", amount);
    }

    private static String format(LocalDate date) {
        return date == null ? null : DAY.format(date);
    }
}
