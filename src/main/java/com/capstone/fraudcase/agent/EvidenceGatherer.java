package com.capstone.fraudcase.agent;

import com.capstone.fraudcase.domain.FraudCaseContext;
import com.capstone.fraudcase.domain.FraudCaseContext.TransactionFact;
import com.capstone.fraudcase.domain.InvestigationEvidence;
import com.capstone.fraudcase.domain.InvestigationEvidence.ToolExecution;
import com.capstone.fraudcase.knowledge.PolicyKnowledgeService;
import com.capstone.fraudcase.tools.EvidenceTools;
import com.capstone.fraudcase.tools.ToolBroker;
import com.capstone.fraudcase.tools.ToolResults.PolicyChunk;
import com.capstone.fraudcase.tools.ToolResults.PolicyEvidence;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Deterministic "act/observe" phase shared by every processor: calls the
 * allow-listed tools through the {@link ToolBroker} (each call is traced and
 * persisted), then retrieves policy context. The model is never needed here.
 */
@Component
public class EvidenceGatherer {

    private final EvidenceTools tools;
    private final ToolBroker broker;
    private final PolicyKnowledgeService knowledge;

    public EvidenceGatherer(EvidenceTools tools, ToolBroker broker,
                            PolicyKnowledgeService knowledge) {
        this.tools = tools;
        this.broker = broker;
        this.knowledge = knowledge;
    }

    public InvestigationEvidence gather(FraudCaseContext ctx) {
        List<ToolExecution> executions = new ArrayList<>();

        for (TransactionFact t : ctx.transactions()) {
            executions.add(broker.call(ctx.caseId(), "getTransactionDetails",
                    Map.of("transactionId", t.transactionId()),
                    () -> tools.getTransactionDetails(t.transactionId(), t.merchant(),
                            t.amount(), t.currency().name(), t.channel(), t.timestamp())));
        }

        executions.add(broker.call(ctx.caseId(), "getCustomerRiskSignals",
                Map.of("customerRef", ctx.customerRef()),
                () -> tools.getCustomerRiskSignals(ctx.customerRef(),
                        ctx.accountAgeBand() == null ? "UNKNOWN" : ctx.accountAgeBand().name())));

        String firstTxn = ctx.transactions().isEmpty() ? "none"
                : ctx.transactions().get(0).transactionId();
        executions.add(broker.call(ctx.caseId(), "checkDeviceAndGeoSignals",
                Map.of("customerRef", ctx.customerRef(), "transactionId", firstTxn),
                () -> tools.checkDeviceAndGeoSignals(ctx.customerRef(), firstTxn)));

        ctx.transactions().stream().map(TransactionFact::merchant).distinct()
                .forEach(m -> executions.add(broker.call(ctx.caseId(), "getMerchantRiskSignals",
                        Map.of("merchant", m),
                        () -> tools.getMerchantRiskSignals(m))));

        executions.add(broker.call(ctx.caseId(), "getPriorDisputes",
                Map.of("customerRef", ctx.customerRef()),
                () -> tools.getPriorDisputes(ctx.customerRef())));

        String policyQuery = buildPolicyQuery(ctx);
        ToolExecution policyExec = broker.call(ctx.caseId(), "retrievePolicyEvidence",
                Map.of("query", policyQuery),
                () -> new PolicyEvidence(knowledge.search(policyQuery),
                        "vector-store:simple"));
        executions.add(policyExec);

        List<PolicyChunk> chunks = policyExec.result() instanceof PolicyEvidence pe
                ? pe.chunks() : List.of();
        return new InvestigationEvidence(List.copyOf(executions), chunks);
    }

    /** Query tuned to the dispute taxonomy; keeps retrieval grounded. */
    static String buildPolicyQuery(FraudCaseContext ctx) {
        String issue = ctx.claim() != null && ctx.claim().claimedIssue() != null
                ? ctx.claim().claimedIssue().name() : "UNKNOWN";
        String stance = Boolean.FALSE.equals(ctx.claim() != null ? ctx.claim().recognisesMerchant() : null)
                ? "unrecognised unauthorised card-not-present fraud escalation"
                : "recognised merchant billing fulfilment cancellation dispute";
        String merchants = ctx.transactions().stream()
                .map(TransactionFact::merchant).distinct()
                .reduce((a, b) -> a + " " + b).orElse("");
        return issue + " " + stance + " " + merchants
                + " dispute procedure evidence routing SLA prioritisation";
    }
}
