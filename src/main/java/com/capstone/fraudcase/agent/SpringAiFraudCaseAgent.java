package com.capstone.fraudcase.agent;

import com.capstone.fraudcase.agent.RuleEvaluator.FactsDigest;
import com.capstone.fraudcase.agent.RuleEvaluator.RuleOutcome;
import com.capstone.fraudcase.application.AuditService;
import com.capstone.fraudcase.application.FraudCaseProcessor;
import com.capstone.fraudcase.application.RecommendationValidator;
import com.capstone.fraudcase.config.CapstoneProperties;
import com.capstone.fraudcase.domain.FraudCaseContext;
import com.capstone.fraudcase.domain.FraudCaseRecommendation;
import com.capstone.fraudcase.domain.InvestigationEvidence;
import com.capstone.fraudcase.domain.Enums.ActorType;
import com.capstone.fraudcase.domain.Enums.AuditEventType;
import com.capstone.fraudcase.domain.Enums.Classification;
import com.capstone.fraudcase.domain.Enums.ProcessingMode;
import com.capstone.fraudcase.domain.Enums.RecommendedRoute;
import com.capstone.fraudcase.domain.Enums.RiskLevel;
import com.capstone.fraudcase.domain.InvestigationEvidence.ToolExecution;
import com.capstone.fraudcase.tools.EvidenceTools;
import com.capstone.fraudcase.tools.ToolBroker;
import com.capstone.fraudcase.tools.ToolResults.PolicyChunk;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * LLM-assisted processor on the Spring AI baseline: ChatClient + prompt
 * templates + grounded facts digest + structured output validation with
 * bounded retry and a deterministic manual-review fallback.
 *
 * Tool evidence is gathered by the orchestrator through {@link ToolBroker}
 * (allow-listed, traced) before the model is called — model access to tools
 * is brokered rather than direct, matching least-privilege expectations for
 * a BFS lab.
 */
@Component
public class SpringAiFraudCaseAgent implements FraudCaseProcessor {

    private static final Logger log = LoggerFactory.getLogger(SpringAiFraudCaseAgent.class);

    private final EvidenceGatherer gatherer;
    private final EvidenceTools tools;
    private final ToolBroker broker;
    private final ChatClient chatClient;
    private final ObjectMapper objectMapper;
    private final RecommendationValidator validator;
    private final CapstoneProperties properties;
    private final AuditService auditService;
    private final String systemPrompt;
    private final String userTemplate;

    public SpringAiFraudCaseAgent(EvidenceGatherer gatherer, EvidenceTools tools,
                                  ToolBroker broker, ChatClient.Builder chatClientBuilder,
                                  ObjectMapper objectMapper, RecommendationValidator validator,
                                  CapstoneProperties properties, AuditService auditService,
                                  @Value("classpath:prompts/system-prompt.txt") Resource systemResource,
                                  @Value("classpath:prompts/user-prompt.txt") Resource userResource)
            throws java.io.IOException {
        this.gatherer = gatherer;
        this.tools = tools;
        this.broker = broker;
        this.chatClient = chatClientBuilder.build();
        this.objectMapper = objectMapper;
        this.validator = validator;
        this.properties = properties;
        this.auditService = auditService;
        this.systemPrompt = systemResource.getContentAsString(StandardCharsets.UTF_8);
        this.userTemplate = userResource.getContentAsString(StandardCharsets.UTF_8);
    }

    @Override
    public ProcessingMode mode() { return ProcessingMode.LLM; }

    @Override
    public ProcessorResult analyze(FraudCaseContext ctx) {
        // 1. Plan + act/observe: collect tool evidence and policy context.
        InvestigationEvidence evidence = gatherer.gather(ctx);
        FactsDigest digest = FactsDigest.from(ctx, evidence);
        auditService.record(AuditEventType.POLICY_RETRIEVED, ActorType.AGENT, ctx.caseId(),
                Map.of("chunks", digest.policyChunks().size(),
                        "sources", digest.policyChunks().stream()
                                .map(PolicyChunk::chunkId).toList()));

        // 2. Reason: prompt the model with grounded facts only.
        String userPrompt = renderUserPrompt(ctx, digest);
        String lastError = null;
        String lastRaw = null;
        int maxAttempts = Math.max(1, properties.getMaxModelAttempts());

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            String prompt = lastError == null ? userPrompt
                    : userPrompt + "\n\nREPAIR NOTE: your previous response failed validation: "
                            + lastError + ". Respond with valid JSON only.";
            try {
                lastRaw = chatClient.prompt()
                        .system(systemPrompt)
                        .user(prompt)
                        .call()
                        .content();
                FraudCaseRecommendation parsed = parse(lastRaw, ctx, digest);
                List<String> violations = validator.validate(parsed);
                if (violations.isEmpty()) {
                    return complete(ctx, parsed, evidence, lastRaw);
                }
                lastError = String.join("; ", violations);
                log.warn("case {} recommendation validation failed (attempt {}): {}",
                        ctx.caseId(), attempt, lastError);
            } catch (Exception e) {
                lastError = e.getClass().getSimpleName() + ": " + e.getMessage();
                log.warn("case {} model call/parse failed (attempt {}): {}",
                        ctx.caseId(), attempt, lastError);
            }
        }

        // 3. Safe fallback: deterministic rules outcome, clearly labelled.
        auditService.record(AuditEventType.ANALYSIS_FALLBACK, ActorType.AGENT, ctx.caseId(),
                Map.of("reason", String.valueOf(lastError), "attempts", maxAttempts));
        RuleOutcome fallback = RuleEvaluator.evaluate(digest);
        FraudCaseRecommendation rec = new FraudCaseRecommendation(
                ctx.caseId(),
                fallback.classification() == null ? Classification.INSUFFICIENT_EVIDENCE
                        : fallback.classification(),
                fallback.riskLevel() == null ? RiskLevel.MEDIUM : fallback.riskLevel(),
                fallback.route() == null ? RecommendedRoute.MANUAL_REVIEW : fallback.route(),
                Math.min(fallback.confidence(), 0.5),
                true,
                fallback.evidenceSummary(),
                RuleEvaluator.citationsOf(digest.policyChunks()),
                mergeMissing(fallback.missingInformation(),
                        "model output invalid after " + maxAttempts + " attempts; deterministic fallback applied"),
                List.of(),
                List.copyOf(evidence.traceIds()),
                "[model fallback] " + fallback.rationale(),
                ProcessingMode.LLM,
                fallback.contradictions(),
                fallback.plan());
        return new ProcessorResult(rec, evidence, lastRaw, modelId());
    }

    private ProcessorResult complete(FraudCaseContext ctx, FraudCaseRecommendation rec,
                                     InvestigationEvidence evidence, String raw) {
        // SLA is a downstream tool call once the route is known.
        List<String> traceIds = new ArrayList<>(evidence.traceIds());
        ToolExecution sla = broker.call(ctx.caseId(), "calculateCaseSla",
                Map.of("route", rec.recommendedRoute().name(), "risk", rec.riskLevel().name()),
                () -> tools.calculateCaseSla(rec.recommendedRoute().name(),
                        rec.riskLevel().name(), ctx.channel().name()));
        traceIds.add(sla.traceId());

        List<FraudCaseRecommendation.PolicyCitation> citations =
                rec.policyCitations() == null || rec.policyCitations().isEmpty()
                        ? RuleEvaluator.citationsOf(evidence.policyChunks())
                        : rec.policyCitations();

        return new ProcessorResult(new FraudCaseRecommendation(
                ctx.caseId(), rec.classification(), rec.riskLevel(), rec.recommendedRoute(),
                rec.confidence(), true, rec.evidenceSummary(), citations,
                rec.missingInformation(), rec.rulesFired(), traceIds, rec.rationale(),
                ProcessingMode.LLM, rec.contradictions(), rec.plan()),
                evidence, raw, modelId());
    }

    private FraudCaseRecommendation parse(String content, FraudCaseContext ctx,
                                          FactsDigest digest) throws Exception {
        String json = stripFences(content);
        return objectMapper.readValue(json, FraudCaseRecommendation.class);
    }

    private String renderUserPrompt(FraudCaseContext ctx, FactsDigest digest) {
        String policyContext = digest.policyChunks().isEmpty()
                ? "(no policy passage met the similarity threshold — abstain from citing procedures)"
                : digest.policyChunks().stream()
                        .map(c -> "[%s | %s | score=%.3f]\n%s".formatted(
                                c.chunkId(), c.section(),
                                c.score() == null ? 0 : c.score(), c.text()))
                        .collect(Collectors.joining("\n\n"));
        String factsJson;
        try {
            factsJson = objectMapper.writeValueAsString(digest);
        } catch (Exception e) {
            factsJson = "{}";
        }
        String caseSummary = "caseId=%s; channel=%s; customer=%s (%s); claim=%s; statement=%s"
                .formatted(ctx.caseId(), ctx.channel(), ctx.customerRef(),
                        ctx.accountAgeBand(),
                        ctx.claim() != null ? ctx.claim().claimedIssue() : null,
                        ctx.statement());
        return userTemplate
                .replace("{caseSummary}", caseSummary)
                .replace("{policyContext}", policyContext)
                .replace("{factJson}", factsJson);
    }

    private static String stripFences(String content) {
        if (content == null) return "";
        String c = content.trim();
        if (c.startsWith("```")) {
            c = c.replaceFirst("^```(json)?\\s*", "").replaceFirst("```\\s*$", "");
        }
        int start = c.indexOf('{');
        int end = c.lastIndexOf('}');
        return start >= 0 && end > start ? c.substring(start, end + 1) : c;
    }

    private static List<String> mergeMissing(List<String> base, String extra) {
        List<String> out = new ArrayList<>(base == null ? List.of() : base);
        out.add(extra);
        return out;
    }

    private String modelId() {
        return "spring-ai/" + properties.getPromptVersion();
    }
}
