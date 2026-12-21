package com.capstone.fraudcase.config;

import com.capstone.fraudcase.agent.local.LocalDeterministicChatModel;
import com.capstone.fraudcase.agent.local.LocalDeterministicEmbeddingModel;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * AI wiring. Default profile uses fully local, deterministic model beans so
 * the whole workflow runs without credentials. The {@code openai} profile
 * replaces them with the Spring AI OpenAI auto-configuration — see
 * application-openai.yml.
 */
@Configuration
public class AiConfig {

    @Bean
    @ConditionalOnProperty(name = "capstone.llm.provider", havingValue = "local", matchIfMissing = true)
    public ChatModel localDeterministicChatModel() {
        return new LocalDeterministicChatModel();
    }

    @Bean
    @ConditionalOnProperty(name = "capstone.llm.provider", havingValue = "local", matchIfMissing = true)
    public EmbeddingModel localDeterministicEmbeddingModel() {
        return new LocalDeterministicEmbeddingModel();
    }

    /** In-memory vector store; swap for Chroma via a future profile. */
    @Bean
    public VectorStore vectorStore(EmbeddingModel embeddingModel) {
        return SimpleVectorStore.builder(embeddingModel).build();
    }

    /** Message-window memory; conversation IDs are always the caseId. */
    @Bean
    public ChatMemory chatMemory(CapstoneProperties properties) {
        return MessageWindowChatMemory.builder()
                .chatMemoryRepository(new InMemoryChatMemoryRepository())
                .maxMessages(properties.getMemory().getMaxMessages())
                .build();
    }
}
