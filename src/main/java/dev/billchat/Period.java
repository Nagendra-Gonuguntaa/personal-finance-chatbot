package dev.billchat;

import java.time.LocalDate;

/**
 * A stretch of days that a question names, such as "this week".
 *
 * @param name  how to say it in an answer
 * @param first the first day in it
 * @param last  the last day in it, or null when it has no end
 */
public record Period(String name, LocalDate first, LocalDate last) {

    public boolean contains(LocalDate date) {
        return !date.isBefore(first) && (last == null || !date.isAfter(last));
    }
}
