package com.capstone.fraudcase.agent;

import com.capstone.fraudcase.agent.RuleEvaluator.FactsDigest;
import com.capstone.fraudcase.agent.RuleEvaluator.RuleOutcome;
import com.capstone.fraudcase.application.FraudCaseProcessor;
import com.capstone.fraudcase.domain.FraudCaseContext;
import com.capstone.fraudcase.domain.FraudCaseRecommendation;
import com.capstone.fraudcase.domain.InvestigationEvidence;
import com.capstone.fraudcase.domain.Enums.ProcessingMode;
import com.capstone.fraudcase.domain.InvestigationEvidence.ToolExecution;
import com.capstone.fraudcase.tools.EvidenceTools;
import com.capstone.fraudcase.tools.ToolBroker;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Deterministic processor — no model dependency. Same input always produces
 * the same recommendation, with the rule IDs that fired recorded.
 */
@Component
public class RulesFraudCaseAgent implements FraudCaseProcessor {

    private final EvidenceGatherer gatherer;
    private final EvidenceTools tools;
    private final ToolBroker broker;

    public RulesFraudCaseAgent(EvidenceGatherer gatherer, EvidenceTools tools, ToolBroker broker) {
        this.gatherer = gatherer;
        this.tools = tools;
        this.broker = broker;
    }

    @Override
    public ProcessingMode mode() { return ProcessingMode.RULES; }

    @Override
    public ProcessorResult analyze(FraudCaseContext ctx) {
        InvestigationEvidence evidence = gatherer.gather(ctx);
        FactsDigest digest = FactsDigest.from(ctx, evidence);
        RuleOutcome outcome = RuleEvaluator.evaluate(digest);

        List<String> traceIds = new ArrayList<>(evidence.traceIds());
        ToolExecution sla = broker.call(ctx.caseId(), "calculateCaseSla",
                Map.of("route", outcome.route().name(), "risk", outcome.riskLevel().name()),
                () -> tools.calculateCaseSla(outcome.route().name(),
                        outcome.riskLevel().name(), ctx.channel().name()));
        traceIds.add(sla.traceId());

        FraudCaseRecommendation rec = new FraudCaseRecommendation(
                ctx.caseId(),
                outcome.classification(),
                outcome.riskLevel(),
                outcome.route(),
                outcome.confidence(),
                true,
                outcome.evidenceSummary(),
                RuleEvaluator.citationsOf(digest.policyChunks()),
                outcome.missingInformation(),
                outcome.rulesFired(),
                traceIds,
                outcome.rationale(),
                ProcessingMode.RULES,
                outcome.contradictions(),
                outcome.plan());
        return new ProcessorResult(rec, evidence, null, "rules-v1");
    }
}
