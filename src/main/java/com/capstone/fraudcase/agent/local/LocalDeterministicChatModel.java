package com.capstone.fraudcase.agent.local;

import com.capstone.fraudcase.agent.RuleEvaluator;
import com.capstone.fraudcase.agent.RuleEvaluator.FactsDigest;
import com.capstone.fraudcase.agent.RuleEvaluator.RuleOutcome;
import com.capstone.fraudcase.domain.FraudCaseRecommendation;
import com.capstone.fraudcase.domain.Enums.ProcessingMode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Offline {@link ChatModel} for the capstone lab (no external credentials).
 *
 * Analysis prompts embed a {@code <fact-json>} block holding the serialised
 * {@link FactsDigest}; this model evaluates the same deterministic rules a
 * real LLM is asked to apply, then emits the structured contract as JSON.
 * Chat prompts (no fact block) return a bounded, case-scoped acknowledgement
 * that reflects the conversation messages supplied by the memory advisor.
 *
 * This exercises the full Spring AI plumbing — ChatClient, advisors,
 * structured output parsing and validation — while keeping demos and tests
 * reproducible. Set {@code capstone.llm.provider=openai} with the
 * {@code openai} profile to use a real model instead.
 */
public class LocalDeterministicChatModel implements ChatModel {

    public static final String MODEL_ID = "local-deterministic-v1";
    private static final ObjectMapper MAPPER = JsonMapper.builder()
            .addModule(new JavaTimeModule()).build();

    @Override
    public ChatResponse call(Prompt prompt) {
        String content = prompt.getContents();
        if (content.contains("<fact-json>")) {
            return response(analysisJson(content));
        }
        return response(chatReply(prompt));
    }

    private String analysisJson(String content) {
        int start = content.lastIndexOf("<fact-json>") + "<fact-json>".length();
        int end = content.indexOf("</fact-json>", start);
        String json = content.substring(start, end > start ? end : content.length());
        try {
            FactsDigest digest = MAPPER.readValue(json, FactsDigest.class);
            RuleOutcome outcome = RuleEvaluator.evaluate(digest);
            FraudCaseRecommendation rec = new FraudCaseRecommendation(
                    digest.caseId(),
                    outcome.classification(),
                    outcome.riskLevel(),
                    outcome.route(),
                    outcome.confidence(),
                    true,
                    outcome.evidenceSummary(),
                    RuleEvaluator.citationsOf(digest.policyChunks()),
                    outcome.missingInformation(),
                    List.of(),
                    List.of(),
                    outcome.rationale(),
                    ProcessingMode.LLM,
                    outcome.contradictions(),
                    outcome.plan());
            return MAPPER.writeValueAsString(rec);
        } catch (Exception e) {
            // Surface a parse-level failure so the retry/validation path is exercised.
            return "{\"error\":\"local model could not evaluate facts: "
                    + String.valueOf(e.getMessage()).replace("\"", "'")
                            .replace("\n", " ").replace("\r", " ") + "\"}";
        }
    }

    private String chatReply(Prompt prompt) {
        List<String> userMessages = prompt.getInstructions().stream()
                .filter(UserMessage.class::isInstance)
                .map(m -> ((UserMessage) m).getText())
                .collect(Collectors.toList());
        String last = userMessages.isEmpty() ? "" : userMessages.get(userMessages.size() - 1);
        String prior = userMessages.size() > 1
                ? userMessages.subList(0, userMessages.size() - 1).stream()
                    .map(s -> s.length() > 80 ? s.substring(0, 80) : s)
                    .collect(Collectors.joining(" | "))
                : "none";
        return "Case-scoped assistant note (model " + MODEL_ID + "). "
                + "Latest analyst message: \"" + last + "\". "
                + "Earlier messages in this case conversation: " + prior + ". "
                + "This remains advisory; a human reviewer owns the disposition.";
    }

    private ChatResponse response(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))),
                ChatResponseMetadata.builder().model(MODEL_ID).build());
    }
}
