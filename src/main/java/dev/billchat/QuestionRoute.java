package dev.billchat;

/** What the AI understood from a question: whose bill, and which detail. A blank biller means no stored bill fits. */
public record QuestionRoute(String biller, Detail detail) {
}
