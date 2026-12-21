package com.capstone.fraudcase.agent.local;

import org.springframework.ai.document.Document;
import org.springframework.ai.chat.metadata.EmptyUsage;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.embedding.EmbeddingResponseMetadata;

import java.util.ArrayList;
import java.util.List;

/**
 * Offline, deterministic embedding model for the capstone lab. Produces
 * normalised term-frequency vectors over a fixed hash space, so cosine
 * similarity in {@code SimpleVectorStore} remains meaningful without any
 * external model or credentials. Activate a real embedding model with the
 * {@code openai} Spring profile.
 */
public class LocalDeterministicEmbeddingModel implements EmbeddingModel {

    public static final int DIMENSIONS = 384;

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<Embedding> embeddings = new ArrayList<>();
        int i = 0;
        for (String text : request.getInstructions()) {
            embeddings.add(new Embedding(embed(text), i++));
        }
        return new EmbeddingResponse(embeddings,
                new EmbeddingResponseMetadata("local-hash-embed-v1", new EmptyUsage()));
    }

    @Override
    public float[] embed(Document document) {
        return embed(document.getText());
    }

    @Override
    public float[] embed(String text) {
        float[] vector = new float[DIMENSIONS];
        if (text == null) return vector;
        for (String token : text.toLowerCase().split("[^a-z0-9]+")) {
            if (token.isEmpty()) continue;
            int bucket = Math.floorMod(token.hashCode(), DIMENSIONS);
            vector[bucket] += 1.0f;
        }
        double norm = 0;
        for (float v : vector) norm += v * v;
        norm = Math.sqrt(norm);
        if (norm > 0) {
            for (int i = 0; i < vector.length; i++) vector[i] /= (float) norm;
        }
        return vector;
    }

    @Override
    public int dimensions() {
        return DIMENSIONS;
    }
}
