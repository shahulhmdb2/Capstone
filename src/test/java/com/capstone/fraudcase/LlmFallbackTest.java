package com.capstone.fraudcase;

import com.capstone.fraudcase.agent.EvidenceGatherer;
import com.capstone.fraudcase.agent.SpringAiFraudCaseAgent;
import com.capstone.fraudcase.application.AuditService;
import com.capstone.fraudcase.application.FraudCaseProcessor.ProcessorResult;
import com.capstone.fraudcase.application.RecommendationValidator;
import com.capstone.fraudcase.config.CapstoneProperties;
import com.capstone.fraudcase.domain.FraudCaseContext;
import com.capstone.fraudcase.domain.FraudCaseContext.ClaimFacts;
import com.capstone.fraudcase.domain.FraudCaseContext.TransactionFact;
import com.capstone.fraudcase.domain.Enums.*;
import com.capstone.fraudcase.tools.EvidenceTools;
import com.capstone.fraudcase.tools.ToolBroker;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** T09: malformed model output -> bounded retry -> deterministic fallback. */
@SpringBootTest
class LlmFallbackTest {

    @Autowired EvidenceGatherer gatherer;
    @Autowired EvidenceTools tools;
    @Autowired ToolBroker broker;
    @Autowired ObjectMapper om;
    @Autowired RecommendationValidator validator;
    @Autowired CapstoneProperties props;
    @Autowired AuditService audit;

    @Test
    void malformedModelOutputFallsBackSafely() throws Exception {
        ChatModel broken = new ChatModel() {
            @Override public ChatResponse call(Prompt prompt) {
                return new ChatResponse(List.of(
                        new Generation(new AssistantMessage("not json at all <<>>"))));
            }
        };
        SpringAiFraudCaseAgent agent = new SpringAiFraudCaseAgent(
                gatherer, tools, broker, ChatClient.builder(broken), om, validator,
                props, audit,
                new ClassPathResource("prompts/system-prompt.txt"),
                new ClassPathResource("prompts/user-prompt.txt"));

        FraudCaseContext ctx = new FraudCaseContext("CASE-FB-" + System.nanoTime(),
                Channel.WEB, Instant.now(), "unrecognised charge", "CUST-9F2A",
                AccountAgeBand.OVER_2_YEARS, true,
                List.of(new TransactionFact("TXN-801", Instant.now(),
                        new BigDecimal("50"), Currency.USD, "MRC-STREAM-14",
                        TransactionChannel.ECOMMERCE, TransactionStatus.POSTED)),
                new ClaimFacts(false, true, ClaimedIssue.UNAUTHORISED,
                        ContactOutcome.REACHED, null),
                true, java.util.Map.of());

        ProcessorResult result = agent.analyze(ctx);
        assertNotNull(result.recommendation());
        assertTrue(result.recommendation().humanReviewRequired());
        assertNotNull(result.recommendation().classification());
        assertNotNull(result.recommendation().recommendedRoute());
        assertTrue(result.recommendation().rationale().contains("fallback"));
        assertTrue(result.recommendation().missingInformation().toString()
                .contains("model output invalid"));
    }
}
