package dev.billchat;

import java.util.List;

/**
 * Turns text into embeddings: lists of numbers where texts with similar meanings get similar numbers. It is separate
 * from BillAi because the model that embeds and the model that chats can be changed independently.
 */
public interface TextEmbedder {

    /** One embedding for each passage, in the same order. */
    List<float[]> embedPassages(String biller, List<String> passages);

    float[] embedQuestion(String question);
}
