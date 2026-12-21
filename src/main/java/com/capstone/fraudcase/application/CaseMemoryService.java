package com.capstone.fraudcase.application;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Case-scoped follow-up chat. The conversation ID is always the caseId, so
 * memory can never mix between cases.
 */
@Service
public class CaseMemoryService {

    private final ChatClient.Builder chatClientBuilder;
    private final ChatMemory chatMemory;

    public CaseMemoryService(ChatClient.Builder chatClientBuilder, ChatMemory chatMemory) {
        this.chatClientBuilder = chatClientBuilder;
        this.chatMemory = chatMemory;
    }

    public String chat(String caseId, String systemContext, String userMessage) {
        return chatClientBuilder.build()
                .prompt()
                .system(systemContext)
                .advisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, caseId))
                .user(userMessage)
                .call()
                .content();
    }

    public List<Message> history(String caseId) {
        return chatMemory.get(caseId);
    }

    public void clear(String caseId) {
        chatMemory.clear(caseId);
    }
}
