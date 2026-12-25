package dev.billchat;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

/**
 * An answer exactly as the AI returned it. The quote is the part of the passage it says it used, and nothing here has
 * been checked yet. The quote comes first so that the AI finds its evidence before it answers.
 */
@JsonPropertyOrder({"quote", "found", "answer"})
public record PassageAnswer(String quote, boolean found, String answer) {
}
