package dev.billchat;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

/**
 * What the AI understood from a question.
 *
 * <p>The order of the fields matters. The AI writes them one after another and each steers the next, so it first says
 * what the question is about, such as "car loan", and only then chooses a biller. Without the annotation they are sent
 * in alphabetical order. The bill number then came first, and having picked a bill, the AI filled in its biller even
 * for a question about something else.
 *
 * @param subject    what the question is about, in its own words
 * @param period     the time the question names, such as "November" or "last year", or blank
 * @param biller     blank when no stored bill fits
 * @param billNumber which of a biller's bills it means, when the question names a period
 */
@JsonPropertyOrder({"subject", "period", "biller", "billNumber", "detail"})
public record QuestionRoute(String subject, String period, String biller, @Nullable Long billNumber, Detail detail) {
}
