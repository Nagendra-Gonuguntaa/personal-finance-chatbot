package dev.billchat;

import java.util.List;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Component;

/**
 * Embeds with the model named in application.yml.
 *
 * <p>A question and the sentence that answers it are worded differently, so the model is told which is which. For
 * gemini-embedding-2 that is done with these prefixes in the text. It has no task setting.
 */
@Component
class SpringAiTextEmbedder implements TextEmbedder {

    private final EmbeddingModel model;

    SpringAiTextEmbedder(EmbeddingModel model) {
        this.model = model;
    }

    @Override
    public List<float[]> embedPassages(String biller, List<String> passages) {
        String title = biller == null ? "none" : biller;
        List<float[]> embeddings = model.embed(
                passages.stream().map(passage -> "title: " + title + " | text: " + passage).toList());
        if (embeddings.size() != passages.size()) {
            throw new IllegalStateException("Expected " + passages.size() + " embeddings, got " + embeddings.size());
        }
        return embeddings;
    }

    @Override
    public float[] embedQuestion(String question) {
        return model.embed("task: question answering | query: " + question);
    }
}
